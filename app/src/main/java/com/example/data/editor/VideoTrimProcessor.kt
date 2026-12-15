package com.example.data.editor

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

object VideoTrimProcessor {

    @Suppress("DEPRECATION")
    suspend fun trimAndExportVideo(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        muteAudio: Boolean
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val fileName = "MyGallery_Trim_${System.currentTimeMillis()}.mp4"
            val tempOut = File(context.cacheDir, fileName)

            val extractor = MediaExtractor()
            var muxer: MediaMuxer? = null
            var muxerStarted = false
            try {
                resolver.openAssetFileDescriptor(sourceUri, "r")?.use { afd ->
                    extractor.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                } ?: extractor.setDataSource(context, sourceUri, null)

                val trackCount = extractor.trackCount
                muxer = MediaMuxer(tempOut.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

                val retriever = MediaMetadataRetriever()
                runCatching {
                    retriever.setDataSource(context, sourceUri)
                    val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull()
                    if (rotation != null) {
                        muxer.setOrientationHint(rotation)
                    }
                }
                runCatching { retriever.release() }

                val indexMap = HashMap<Int, Int>()
                var maxBufferSize = 1024 * 1024

                for (i in 0 until trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                    val isAudio = mime.startsWith("audio/")
                    val isVideo = mime.startsWith("video/")
                    if (isVideo || (isAudio && !muteAudio)) {
                        extractor.selectTrack(i)
                        val dstIndex = muxer.addTrack(format)
                        indexMap[i] = dstIndex
                        if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                            maxBufferSize = maxOf(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                        }
                    }
                }

                if (indexMap.isEmpty()) {
                    throw IllegalStateException("No compatible video tracks found")
                }

                val startUs = (startMs.coerceAtLeast(0L)) * 1000L
                val endUs = (endMs.coerceAtLeast(startMs + 500L)) * 1000L

                muxer.start()
                muxerStarted = true
                if (startUs > 0L) {
                    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                }

                val buffer = ByteBuffer.allocate(maxBufferSize)
                val bufferInfo = MediaCodec.BufferInfo()
                var baseTimeUs = -1L
                val lastPtsPerTrack = HashMap<Int, Long>()

                while (true) {
                    bufferInfo.offset = 0
                    bufferInfo.size = extractor.readSampleData(buffer, 0)
                    if (bufferInfo.size < 0) {
                        bufferInfo.size = 0
                        break
                    }
                    val sampleTimeUs = extractor.sampleTime
                    if (sampleTimeUs < 0L || sampleTimeUs > endUs) {
                        break
                    }

                    val trackIndex = extractor.sampleTrackIndex
                    val dstTrack = indexMap[trackIndex]
                    if (dstTrack != null) {
                        if (baseTimeUs < 0L) baseTimeUs = sampleTimeUs
                        val rawPts = (sampleTimeUs - baseTimeUs).coerceAtLeast(0L)
                        val prevPts = lastPtsPerTrack[dstTrack] ?: -1L
                        val safePts = maxOf(rawPts, prevPts + 1L)
                        lastPtsPerTrack[dstTrack] = safePts

                        bufferInfo.presentationTimeUs = safePts
                        bufferInfo.flags = extractor.sampleFlags
                        muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                    }
                    extractor.advance()
                }
                muxer.stop()
                muxerStarted = false
            } finally {
                if (muxerStarted) {
                    runCatching { muxer?.stop() }
                }
                runCatching { muxer?.release() }
                runCatching { extractor.release() }
            }

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/My Gallery Edited")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val destUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("Failed to create MediaStore destination")
                    try {
                        tempOut.inputStream().use { input ->
                            resolver.openOutputStream(destUri)?.use { output ->
                                input.copyTo(output, 32 * 1024)
                            } ?: throw IllegalStateException("Unable to open destination stream")
                        }
                        val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                        resolver.update(destUri, done, null, null)
                        destUri
                    } catch (e: Exception) {
                        resolver.delete(destUri, null, null)
                        throw e
                    }
                } else {
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                        "My Gallery Edited"
                    ).apply { if (!exists()) mkdirs() }
                    val destFile = File(dir, fileName)
                    tempOut.copyTo(destFile, overwrite = true)
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(destFile.absolutePath),
                        arrayOf("video/mp4"),
                        null
                    )
                    Uri.fromFile(destFile)
                }
            } finally {
                tempOut.delete()
            }
        }
    }
}
