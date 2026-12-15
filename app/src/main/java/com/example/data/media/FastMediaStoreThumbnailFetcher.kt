package com.example.data.media

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.MediaStore
import android.util.Size
import androidx.annotation.RequiresApi
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import coil.size.pxOrElse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Uses Android Q+ ContentResolver.loadThumbnail() for MediaStore images and videos
 * when decoding grid-sized thumbnails (<= 512px). This hits MediaStore's native
 * thumbnail cache directly for ultra-fast grid scrolling.
 */
@RequiresApi(Build.VERSION_CODES.Q)
class FastMediaStoreThumbnailFetcher(
    private val context: Context,
    private val uri: Uri,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val width = options.size.width.pxOrElse { return null }
        val height = options.size.height.pxOrElse { return null }
        if (width <= 0 || height <= 0 || maxOf(width, height) > MAX_THUMB_DIM_PX) {
            return null
        }

        val bitmap: Bitmap = suspendCancellableCoroutine<Bitmap?> { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            val result: Bitmap? = try {
                context.contentResolver.loadThumbnail(uri, Size(width, height), signal)
            } catch (canceled: OperationCanceledException) {
                throw CancellationException("Thumbnail load canceled", canceled)
            } catch (_: Throwable) {
                null
            }
            if (cont.isActive) {
                cont.resume(result)
            } else {
                result?.recycle()
            }
        } ?: return null

        return DrawableResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    class Factory(private val context: Context) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
            if (data.scheme != ContentResolver.SCHEME_CONTENT) return null
            if (data.authority != MediaStore.AUTHORITY) return null
            val w = options.size.width.pxOrElse { return null }
            val h = options.size.height.pxOrElse { return null }
            if (maxOf(w, h) > MAX_THUMB_DIM_PX) return null
            return FastMediaStoreThumbnailFetcher(context.applicationContext, data, options)
        }
    }

    private companion object {
        const val MAX_THUMB_DIM_PX = 512
    }
}
