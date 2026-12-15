package com.example.data.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

enum class EditorFilter(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    NOIR("Noir"),
    WARM("Warm"),
    COOL("Cool"),
    MATTE("Matte")
}

enum class CropAspect(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    FREE("Free", null),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    SIXTEEN_NINE("16:9", 16f / 9f),
    NINE_SIXTEEN("9:16", 9f / 16f)
}

data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val isFull: Boolean
        get() = left <= 0.002f && top <= 0.002f && right >= 0.998f && bottom >= 0.998f

    companion object {
        val FULL = NormalizedCropRect(0f, 0f, 1f, 1f)
    }
}

data class EditParams(
    val rotationDegrees: Int = 0,
    val straightenDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val cropAspect: CropAspect = CropAspect.ORIGINAL,
    val cropRect: NormalizedCropRect = NormalizedCropRect.FULL,
    val filter: EditorFilter = EditorFilter.ORIGINAL,
    val brightness: Float = 0f, // -0.4f .. 0.4f
    val contrast: Float = 1f,   // 0.6f .. 1.5f
    val saturation: Float = 1f  // 0f .. 2f
)

object ImageEditorProcessor {

    suspend fun loadPreviewBitmap(context: Context, uri: Uri, maxDimension: Int = 1440): Bitmap? =
        withContext(Dispatchers.IO) {
            decodeSampledBitmap(context, uri, maxDimension)
        }

    fun applyGeometryToBitmap(
        source: Bitmap,
        rotationDegrees: Int,
        straightenDegrees: Float,
        flipHorizontal: Boolean
    ): Bitmap {
        if (rotationDegrees == 0 && straightenDegrees == 0f && !flipHorizontal) return source
        val matrix = Matrix().apply {
            if (flipHorizontal) {
                postScale(-1f, 1f, source.width / 2f, source.height / 2f)
            }
            val totalAngle = rotationDegrees.toFloat() + straightenDegrees
            if (totalAngle != 0f) {
                postRotate(totalAngle)
            }
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun computeCenteredCropRect(width: Int, height: Int, ratio: Float?): NormalizedCropRect {
        if (ratio == null || width <= 0 || height <= 0) return NormalizedCropRect.FULL
        val currentRatio = width.toFloat() / height.toFloat()
        return if (currentRatio > ratio) {
            val targetFracW = (ratio / currentRatio).coerceIn(0.1f, 1f)
            val margin = (1f - targetFracW) / 2f
            NormalizedCropRect(margin, 0f, 1f - margin, 1f)
        } else {
            val targetFracH = (currentRatio / ratio).coerceIn(0.1f, 1f)
            val margin = (1f - targetFracH) / 2f
            NormalizedCropRect(0f, margin, 1f, 1f - margin)
        }
    }

    fun buildColorMatrix(params: EditParams): ColorMatrix {
        val matrix = ColorMatrix()

        when (params.filter) {
            EditorFilter.ORIGINAL -> Unit
            EditorFilter.VIVID -> {
                val sat = ColorMatrix().apply { setSaturation(1.38f) }
                matrix.postConcat(sat)
                matrix.postConcat(contrastMatrix(1.08f))
            }
            EditorFilter.NOIR -> {
                val sat = ColorMatrix().apply { setSaturation(0f) }
                matrix.postConcat(sat)
                matrix.postConcat(contrastMatrix(1.22f))
            }
            EditorFilter.WARM -> {
                val warm = ColorMatrix(
                    floatArrayOf(
                        1.10f, 0f, 0f, 0f, 8f,
                        0f, 1.02f, 0f, 0f, 2f,
                        0f, 0f, 0.88f, 0f, -6f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                matrix.postConcat(warm)
            }
            EditorFilter.COOL -> {
                val cool = ColorMatrix(
                    floatArrayOf(
                        0.90f, 0f, 0f, 0f, -4f,
                        0f, 1.01f, 0f, 0f, 2f,
                        0f, 0f, 1.14f, 0f, 10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                matrix.postConcat(cool)
            }
            EditorFilter.MATTE -> {
                val sat = ColorMatrix().apply { setSaturation(0.85f) }
                matrix.postConcat(sat)
                val matte = ColorMatrix(
                    floatArrayOf(
                        0.92f, 0f, 0f, 0f, 16f,
                        0f, 0.92f, 0f, 0f, 16f,
                        0f, 0f, 0.92f, 0f, 18f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                matrix.postConcat(matte)
            }
        }

        if (params.saturation != 1f) {
            val sat = ColorMatrix().apply { setSaturation(params.saturation) }
            matrix.postConcat(sat)
        }

        if (params.contrast != 1f) {
            matrix.postConcat(contrastMatrix(params.contrast))
        }

        if (params.brightness != 0f) {
            val offset = params.brightness * 255f
            val bright = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, offset,
                    0f, 1f, 0f, 0f, offset,
                    0f, 0f, 1f, 0f, offset,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            matrix.postConcat(bright)
        }

        return matrix
    }

    suspend fun saveEditedCopy(
        context: Context,
        sourceUri: Uri,
        params: EditParams
    ): Result<Uri> = withContext(Dispatchers.Default) {
        runCatching {
            val baseBitmap = decodeSampledBitmap(context, sourceUri, 3200)
                ?: throw IllegalStateException("Could not decode photo for saving")

            // 1. Apply flip, 90-deg rotation, and straighten in the exact same order as preview
            val transformed = applyGeometryToBitmap(
                source = baseBitmap,
                rotationDegrees = params.rotationDegrees,
                straightenDegrees = params.straightenDegrees,
                flipHorizontal = params.flipHorizontal
            )
            if (transformed !== baseBitmap) {
                baseBitmap.recycle()
            }

            // 2. Apply normalized crop rectangle (WYSIWYG with interactive crop overlay)
            val cropped = applyNormalizedCrop(transformed, params.cropRect)
            if (cropped !== transformed) {
                transformed.recycle()
            }

            // 3. Apply color matrix
            val output = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(buildColorMatrix(params))
            }
            canvas.drawBitmap(cropped, 0f, 0f, paint)
            cropped.recycle()

            // 4. Save JPEG and trigger MediaScanner on legacy Android
            val fileName = "MyGallery_Edit_${System.currentTimeMillis()}.jpg"
            saveJpegToMediaStore(context, output, fileName).also {
                output.recycle()
            }
        }
    }

    private fun applyNormalizedCrop(bitmap: Bitmap, rect: NormalizedCropRect): Bitmap {
        if (rect.isFull) return bitmap
        val w = bitmap.width
        val h = bitmap.height
        val x = (rect.left.coerceIn(0f, 0.95f) * w).roundToInt().coerceIn(0, w - 1)
        val y = (rect.top.coerceIn(0f, 0.95f) * h).roundToInt().coerceIn(0, h - 1)
        val right = (rect.right.coerceIn(rect.left + 0.05f, 1f) * w).roundToInt().coerceIn(x + 1, w)
        val bottom = (rect.bottom.coerceIn(rect.top + 0.05f, 1f) * h).roundToInt().coerceIn(y + 1, h)
        return Bitmap.createBitmap(bitmap, x, y, (right - x).coerceAtLeast(1), (bottom - y).coerceAtLeast(1))
    }

    private fun contrastMatrix(contrast: Float): ColorMatrix {
        val translate = (-0.5f * contrast + 0.5f) * 255f
        return ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val resolver = context.contentResolver
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

        var inSampleSize = 1
        val largest = max(boundsOptions.outWidth, boundsOptions.outHeight)
        while (largest / inSampleSize > maxDim) {
            inSampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val orientation = resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        var needsTransform = true
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> needsTransform = false
        }
        if (!needsTransform) return raw

        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
            if (it !== raw) raw.recycle()
        }
    }

    @Suppress("DEPRECATION")
    private fun saveJpegToMediaStore(context: Context, bitmap: Bitmap, fileName: String): Uri {
        val resolver = context.contentResolver
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/My Gallery Edited")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val destUri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Failed to create MediaStore destination")
            try {
                resolver.openOutputStream(destUri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) {
                        throw IllegalStateException("Failed to compress JPEG")
                    }
                } ?: throw IllegalStateException("Unable to open output stream")

                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(destUri, done, null, null)
                return destUri
            } catch (e: Exception) {
                resolver.delete(destUri, null, null)
                throw e
            }
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "My Gallery Edited"
            ).apply { if (!exists()) mkdirs() }
            val file = File(dir, fileName)
            file.outputStream().use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) {
                    throw IllegalStateException("Failed to compress JPEG")
                }
            }
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/jpeg"), null)
            return Uri.fromFile(file)
        }
    }
}
