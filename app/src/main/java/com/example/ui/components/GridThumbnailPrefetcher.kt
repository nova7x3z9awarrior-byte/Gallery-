package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.model.MediaItem
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest

const val GRID_THUMBNAIL_PX = 320

fun buildGridThumbnailRequest(context: Context, item: MediaItem): ImageRequest {
    val cacheKey = "${item.mediaKey}_${item.dateAddedSeconds}_$GRID_THUMBNAIL_PX"
    return ImageRequest.Builder(context)
        .data(item.uri)
        .size(GRID_THUMBNAIL_PX)
        .precision(Precision.INEXACT)
        .allowRgb565(true)
        .memoryCacheKey(cacheKey)
        .diskCacheKey(cacheKey)
        .crossfade(false)
        .build()
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Composable
fun GridThumbnailPrefetcher(
    gridState: LazyGridState,
    items: List<MediaItem>,
    aheadCount: Int = 28,
    behindCount: Int = 8
) {
    val context = LocalContext.current
    val mediaIndexByKey = remember(items) {
        HashMap<String, Int>(items.size * 2).apply {
            items.forEachIndexed { index, mediaItem ->
                put(mediaItem.mediaKey, index)
            }
        }
    }

    LaunchedEffect(gridState, items) {
        if (items.isEmpty()) return@LaunchedEffect
        val recentPrefetched = LinkedHashSet<String>(128)
        val loader = context.imageLoader

        snapshotFlow {
            val visible = gridState.layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) {
                null
            } else {
                var minIdx = Int.MAX_VALUE
                var maxIdx = -1
                for (info in visible) {
                    val key = info.key as? String ?: continue
                    val idx = mediaIndexByKey[key] ?: continue
                    if (idx < minIdx) minIdx = idx
                    if (idx > maxIdx) maxIdx = idx
                }
                if (maxIdx >= 0 && minIdx <= maxIdx) {
                    minIdx to maxIdx
                } else {
                    null
                }
            }
        }
            .distinctUntilChanged()
            .mapLatest { bounds ->
                bounds ?: return@mapLatest
                val (minIdx, maxIdx) = bounds
                val aheadEnd = minOf(items.lastIndex, maxIdx + aheadCount)
                val behindStart = maxOf(0, minIdx - behindCount)

                for (i in (maxIdx + 1)..aheadEnd) {
                    val item = items[i]
                    val key = "${item.mediaKey}_${item.dateAddedSeconds}"
                    if (recentPrefetched.add(key)) {
                        loader.enqueue(buildGridThumbnailRequest(context, item))
                    }
                }
                for (i in (minIdx - 1) downTo behindStart) {
                    val item = items[i]
                    val key = "${item.mediaKey}_${item.dateAddedSeconds}"
                    if (recentPrefetched.add(key)) {
                        loader.enqueue(buildGridThumbnailRequest(context, item))
                    }
                }
                while (recentPrefetched.size > 240) {
                    val iter = recentPrefetched.iterator()
                    if (iter.hasNext()) {
                        iter.next()
                        iter.remove()
                    } else {
                        break
                    }
                }
            }
            .collect {}
    }
}
