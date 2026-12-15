package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.example.data.model.AlbumDestination
import com.example.data.model.AlbumItem
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleRose
import com.example.ui.theme.BottomBarBlack
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TactileCard
import com.example.ui.theme.TactileCardElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class AlbumPickerAction {
    COPY,
    MOVE
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaViewerScreen(
    items: List<MediaItem>,
    initialIndex: Int,
    albums: List<AlbumItem>,
    isSlideshowInitial: Boolean = false,
    onIndexChanged: (Int) -> Unit,
    onBack: () -> Unit,
    onShare: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onEdit: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
    onCopyToDestination: (MediaItem, AlbumDestination) -> Unit,
    onMoveToDestination: (MediaItem, AlbumDestination) -> Unit,
    onHideToVault: (MediaItem) -> Unit,
    onUseAsWallpaper: (MediaItem) -> Unit
) {
    BackHandler(onBack = onBack)

    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val safeStart = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeStart, pageCount = { items.size })

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page -> onIndexChanged(page) }
    }

    val currentItem = items.getOrElse(pagerState.currentPage) { items.first() }
    var chromeVisible by remember { mutableStateOf(!isSlideshowInitial) }
    var isSlideshowActive by remember(isSlideshowInitial) { mutableStateOf(isSlideshowInitial) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var albumPickerAction by remember { mutableStateOf<AlbumPickerAction?>(null) }

    var isVideoPlaying by remember { mutableStateOf(true) }
    var isVideoMuted by remember { mutableStateOf(false) }
    var isVideoBuffering by remember { mutableStateOf(false) }
    var videoPositionMs by remember { mutableLongStateOf(0L) }
    var videoDurationMs by remember { mutableLongStateOf(0L) }
    var videoSeekRequestMs by remember { mutableStateOf<Long?>(null) }
    var videoError by remember { mutableStateOf<String?>(null) }
    var videoRetryToken by remember { mutableIntStateOf(0) }

    // Key on BOTH currentPage and currentItem.uri so deletions shifting an item into the same index reset state
    LaunchedEffect(pagerState.currentPage, currentItem.uri) {
        isVideoPlaying = true
        isVideoBuffering = currentItem.mediaType == MediaType.VIDEO
        videoPositionMs = 0L
        videoDurationMs = currentItem.durationMillis
        videoError = null
        videoRetryToken = 0
    }

    // Slideshow auto-advance for Memories
    LaunchedEffect(isSlideshowActive, pagerState.currentPage, currentItem.uri, items.size) {
        if (!isSlideshowActive || items.size <= 1) return@LaunchedEffect
        val waitMs = if (currentItem.mediaType == MediaType.VIDEO) {
            currentItem.durationMillis.coerceIn(3500L, 12000L)
        } else {
            3500L
        }
        delay(waitMs)
        val next = (pagerState.currentPage + 1) % items.size
        pagerState.animateScrollToPage(next)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { index -> items[index].mediaKey },
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val pageItem = items[page]
            val isActive = page == pagerState.currentPage
            if (pageItem.mediaType == MediaType.VIDEO) {
                VideoPlayerPage(
                    uri = pageItem.uri,
                    retryToken = if (isActive) videoRetryToken else 0,
                    isActive = isActive,
                    isPlaying = isVideoPlaying && isActive,
                    isMuted = isVideoMuted,
                    seekRequestMs = if (isActive) videoSeekRequestMs else null,
                    onSeekHandled = { videoSeekRequestMs = null },
                    onProgress = { pos, dur ->
                        if (isActive) {
                            videoPositionMs = pos
                            if (dur > 0L) videoDurationMs = dur
                        }
                    },
                    onPlayingChanged = { playing ->
                        if (isActive) isVideoPlaying = playing
                    },
                    onBufferingChanged = { buffering ->
                        if (isActive) isVideoBuffering = buffering
                    },
                    onError = { msg ->
                        if (isActive) {
                            isVideoBuffering = false
                            videoError = msg
                        }
                    },
                    onTap = { chromeVisible = !chromeVisible }
                )
            } else {
                ZoomablePhotoPage(
                    item = pageItem,
                    onTap = { chromeVisible = !chromeVisible }
                )
            }
        }

        if (currentItem.mediaType == MediaType.VIDEO && isVideoBuffering && videoError == null) {
            CircularProgressIndicator(
                color = AppleBlue,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (currentItem.mediaType == MediaType.VIDEO && videoError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xD91C1C1E))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(videoError ?: "Playback error", color = AppleRose, fontSize = 13.5.sp)
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = {
                    videoError = null
                    isVideoBuffering = true
                    videoRetryToken++
                }) {
                    Text("Retry", color = AppleBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Top Bar (Date + Time + Back + Slideshow + Info)
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("viewer_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = FormatUtils.formatViewerDate(currentItem.effectiveTimestampMillis),
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = FormatUtils.formatViewerTime(currentItem.effectiveTimestampMillis),
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }

                if (items.size > 1) {
                    IconButton(
                        onClick = { isSlideshowActive = !isSlideshowActive },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Slideshow,
                            contentDescription = if (isSlideshowActive) "Pause slideshow" else "Start slideshow",
                            tint = if (isSlideshowActive) AppleBlue else TextPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { showDetailsSheet = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("viewer_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Details",
                        tint = TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        // Bottom Controls
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (currentItem.mediaType == MediaType.VIDEO) {
                    CompactVideoScrubberBar(
                        isPlaying = isVideoPlaying,
                        isMuted = isVideoMuted,
                        positionMs = videoPositionMs,
                        durationMs = videoDurationMs.coerceAtLeast(1L),
                        onTogglePlay = { isVideoPlaying = !isVideoPlaying },
                        onToggleMute = { isVideoMuted = !isVideoMuted },
                        onSeek = { targetMs ->
                            videoPositionMs = targetMs
                            videoSeekRequestMs = targetMs
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BottomBarBlack.copy(alpha = 0.94f))
                ) {
                    HorizontalDivider(thickness = 0.5.dp, color = HairlineDivider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .height(54.dp)
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ViewerFooterItem(
                            icon = Icons.Outlined.Share,
                            label = "Share",
                            tint = TextPrimary,
                            onClick = { onShare(currentItem) },
                            tag = "viewer_share",
                            modifier = Modifier.weight(1f)
                        )
                        ViewerFooterItem(
                            icon = if (currentItem.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            label = "Favorite",
                            tint = if (currentItem.isFavorite) AppleRose else TextPrimary,
                            onClick = { onToggleFavorite(currentItem) },
                            tag = "viewer_favorite",
                            modifier = Modifier.weight(1f)
                        )
                        ViewerFooterItem(
                            icon = Icons.Outlined.Edit,
                            label = "Edit",
                            tint = TextPrimary,
                            onClick = { onEdit(currentItem) },
                            tag = "viewer_edit",
                            modifier = Modifier.weight(1f)
                        )
                        ViewerFooterItem(
                            icon = Icons.Outlined.DeleteOutline,
                            label = "Delete",
                            tint = TextPrimary,
                            onClick = { onDelete(currentItem) },
                            tag = "viewer_delete",
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            ViewerFooterItem(
                                icon = Icons.Filled.MoreVert,
                                label = "More",
                                tint = TextPrimary,
                                onClick = { showMoreMenu = true },
                                tag = "viewer_more",
                                modifier = Modifier.fillMaxWidth()
                            )

                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                modifier = Modifier
                                    .background(TactileCardElevated)
                                    .width(196.dp)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Copy", color = TextPrimary, fontSize = 15.sp) },
                                    onClick = {
                                        showMoreMenu = false
                                        albumPickerAction = AlbumPickerAction.COPY
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Move", color = TextPrimary, fontSize = 15.sp) },
                                    onClick = {
                                        showMoreMenu = false
                                        albumPickerAction = AlbumPickerAction.MOVE
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Hide", color = TextPrimary, fontSize = 15.sp) },
                                    onClick = {
                                        showMoreMenu = false
                                        onHideToVault(currentItem)
                                    }
                                )
                                if (currentItem.mediaType == MediaType.IMAGE) {
                                    DropdownMenuItem(
                                        text = { Text("Use as Wallpaper", color = TextPrimary, fontSize = 15.sp) },
                                        onClick = {
                                            showMoreMenu = false
                                            onUseAsWallpaper(currentItem)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Details", color = TextPrimary, fontSize = 15.sp) },
                                    onClick = {
                                        showMoreMenu = false
                                        showDetailsSheet = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDetailsSheet) {
        MediaDetailsBottomSheet(
            item = currentItem,
            onDismiss = { showDetailsSheet = false }
        )
    }

    albumPickerAction?.let { action ->
        AlbumDestinationDialog(
            title = if (action == AlbumPickerAction.COPY) "Copy to Album" else "Move to Album",
            albums = albums,
            includeCustomAlbums = action == AlbumPickerAction.COPY,
            onDismiss = { albumPickerAction = null },
            onSelectDestination = { destination ->
                albumPickerAction = null
                when (action) {
                    AlbumPickerAction.COPY -> onCopyToDestination(currentItem, destination)
                    AlbumPickerAction.MOVE -> onMoveToDestination(currentItem, destination)
                }
            }
        )
    }
}

@Composable
private fun ViewerFooterItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = if (tint == AppleRose) AppleRose else TextPrimary.copy(alpha = 0.9f),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactVideoScrubberBar(
    isPlaying: Boolean,
    isMuted: Boolean,
    positionMs: Long,
    durationMs: Long,
    onTogglePlay: () -> Unit,
    onToggleMute: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(progress) }

    LaunchedEffect(progress) {
        if (!isScrubbing) {
            scrubFraction = progress
        }
    }

    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xE81C1C1E))
            .border(0.75.dp, Color(0xFF333336), RoundedCornerShape(14.dp))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onTogglePlay,
            modifier = Modifier
                .size(48.dp)
                .testTag("video_play_pause")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = TextPrimary,
                modifier = Modifier.size(21.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Slider(
                value = if (isScrubbing) scrubFraction else progress,
                onValueChange = { value ->
                    isScrubbing = true
                    scrubFraction = value
                },
                onValueChangeFinished = {
                    isScrubbing = false
                    onSeek((scrubFraction * durationMs).toLong())
                },
                colors = SliderDefaults.colors(
                    thumbColor = TextPrimary,
                    activeTrackColor = TextPrimary,
                    inactiveTrackColor = Color(0xFF4A4A4F)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val shownPos = if (isScrubbing) (scrubFraction * durationMs).toLong() else positionMs
                Text(text = FormatUtils.formatDuration(shownPos), color = TextSecondary, fontSize = 10.sp)
                Text(text = FormatUtils.formatDuration(durationMs), color = TextSecondary, fontSize = 10.sp)
            }
        }

        IconButton(
            onClick = onToggleMute,
            modifier = Modifier
                .size(48.dp)
                .testTag("video_mute_toggle")
        ) {
            Icon(
                imageVector = if (isMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                contentDescription = if (isMuted) "Unmute" else "Mute",
                tint = TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ZoomablePhotoPage(
    item: MediaItem,
    onTap: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scaleAnim = remember(item.mediaKey) { Animatable(1f) }
    val offsetXAnim = remember(item.mediaKey) { Animatable(0f) }
    val offsetYAnim = remember(item.mediaKey) { Animatable(0f) }

    val request = remember(item.uri) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .size(Size.ORIGINAL)
            .crossfade(false)
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.mediaKey) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tapOffset ->
                        scope.launch {
                            if (scaleAnim.value > 1.1f) {
                                launch { scaleAnim.animateTo(1f, tween(220)) }
                                launch { offsetXAnim.animateTo(0f, tween(220)) }
                                launch { offsetYAnim.animateTo(0f, tween(220)) }
                            } else {
                                val targetScale = 2.6f
                                val centerX = size.width / 2f
                                val centerY = size.height / 2f
                                val maxOffsetX = (size.width * (targetScale - 1f)) / 2f
                                val maxOffsetY = (size.height * (targetScale - 1f)) / 2f
                                val targetX = ((centerX - tapOffset.x) * (targetScale - 1f))
                                    .coerceIn(-maxOffsetX, maxOffsetX)
                                val targetY = ((centerY - tapOffset.y) * (targetScale - 1f))
                                    .coerceIn(-maxOffsetY, maxOffsetY)
                                launch { scaleAnim.animateTo(targetScale, tween(220)) }
                                launch { offsetXAnim.animateTo(targetX, tween(220)) }
                                launch { offsetYAnim.animateTo(targetY, tween(220)) }
                            }
                        }
                    }
                )
            }
            .pointerInput(item.mediaKey) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val curScale = scaleAnim.value
                        if (pointerCount >= 2 || curScale > 1.02f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val newScale = (curScale * zoomChange).coerceIn(1f, 5f)
                            val maxOffsetX = (size.width * (newScale - 1f)) / 2f
                            val maxOffsetY = (size.height * (newScale - 1f)) / 2f

                            val nextOffset = if (newScale > 1.02f) {
                                val factor = if (curScale > 0f) newScale / curScale else 1f
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val focalShift = if (centroid != Offset.Unspecified) {
                                    (centroid - center) * (1f - factor)
                                } else {
                                    Offset.Zero
                                }
                                Offset(
                                    x = (offsetXAnim.value * factor + focalShift.x + panChange.x)
                                        .coerceIn(-maxOffsetX, maxOffsetX),
                                    y = (offsetYAnim.value * factor + focalShift.y + panChange.y)
                                        .coerceIn(-maxOffsetY, maxOffsetY)
                                )
                            } else {
                                Offset.Zero
                            }

                            scope.launch {
                                scaleAnim.snapTo(newScale)
                                offsetXAnim.snapTo(nextOffset.x)
                                offsetYAnim.snapTo(nextOffset.y)
                            }
                            if (pointerCount >= 2 || abs(panChange.x) > 0f || abs(panChange.y) > 0f) {
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = request,
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    translationX = offsetXAnim.value
                    translationY = offsetYAnim.value
                }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayerPage(
    uri: Uri,
    retryToken: Int,
    isActive: Boolean,
    isPlaying: Boolean,
    isMuted: Boolean,
    seekRequestMs: Long?,
    onSeekHandled: () -> Unit,
    onProgress: (Long, Long) -> Unit,
    onPlayingChanged: (Boolean) -> Unit,
    onBufferingChanged: (Boolean) -> Unit,
    onError: (String) -> Unit,
    onTap: () -> Unit
) {
    val context = LocalContext.current

    if (!isActive) {
        val thumbRequest = remember(uri) {
            ImageRequest.Builder(context)
                .data(uri)
                .size(1080)
                .crossfade(false)
                .build()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onTap),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = thumbRequest,
                contentDescription = "Video preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val exoPlayer = remember(uri, retryToken) {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(attrs, /* handleAudioFocus = */ true)
            setMediaItem(ExoMediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = isPlaying
            volume = if (isMuted) 0f else 1f
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        exoPlayer.playWhenReady = false
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                onBufferingChanged(playbackState == Player.STATE_BUFFERING)
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                onPlayingChanged(playWhenReady)
            }

            override fun onPlayerError(error: PlaybackException) {
                onError(error.localizedMessage ?: "Unable to play video")
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isPlaying) {
        exoPlayer.playWhenReady = isPlaying
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(seekRequestMs) {
        if (seekRequestMs != null) {
            exoPlayer.seekTo(seekRequestMs.coerceAtLeast(0L))
            onSeekHandled()
        }
    }

    LaunchedEffect(exoPlayer, isActive) {
        while (isActive) {
            val dur = exoPlayer.duration.takeIf { it > 0L } ?: 0L
            onProgress(exoPlayer.currentPosition.coerceAtLeast(0L), dur)
            delay(200L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onTap() })
            },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    player = exoPlayer
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaDetailsBottomSheet(
    item: MediaItem,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = TactileCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = "Details", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            DetailRow("File Name", item.displayName)
            DetailRow(
                "Date",
                "${FormatUtils.formatViewerDate(item.effectiveTimestampMillis)} • ${
                    FormatUtils.formatViewerTime(item.effectiveTimestampMillis)
                }"
            )
            if (item.width > 0 && item.height > 0) {
                DetailRow("Resolution", "${item.width} × ${item.height}")
            }
            DetailRow("Size", FormatUtils.formatFileSize(item.sizeBytes))
            DetailRow("Type", item.mimeType)
            if (item.mediaType == MediaType.VIDEO && item.durationMillis > 0L) {
                DetailRow("Duration", FormatUtils.formatDuration(item.durationMillis))
            }
            DetailRow("Album", item.bucketName)
            if (item.relativePath.isNotBlank()) {
                DetailRow("Path", item.relativePath)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = TextSecondary, fontSize = 13.5.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = value,
            color = TextPrimary,
            fontSize = 13.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AlbumDestinationDialog(
    title: String,
    albums: List<AlbumItem>,
    includeCustomAlbums: Boolean,
    onDismiss: () -> Unit,
    onSelectDestination: (AlbumDestination) -> Unit
) {
    var customName by remember { mutableStateOf("") }
    val filteredAlbums = remember(albums, includeCustomAlbums) {
        if (includeCustomAlbums) albums else albums.filter { !it.isCustom }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TactileCard,
        title = { Text(title, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = customName,
                    onValueChange = { if (it.length <= 40) customName = it },
                    placeholder = { Text("Or enter new folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    items(filteredAlbums, key = { it.id }) { album ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val dest = if (album.isCustom && album.customAlbumId != null) {
                                        AlbumDestination.Custom(album.customAlbumId, album.name)
                                    } else {
                                        AlbumDestination.Folder(album.name, album.relativePath)
                                    }
                                    onSelectDestination(dest)
                                }
                                .padding(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = album.name,
                                    color = TextPrimary,
                                    fontSize = 14.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (album.isCustom) {
                                    Text("Custom", color = AppleBlue, fontSize = 11.sp)
                                }
                            }
                            Text("${album.itemCount}", color = TextSecondary, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (customName.isNotBlank()) {
                        onSelectDestination(AlbumDestination.Folder(customName.trim()))
                    }
                },
                enabled = customName.isNotBlank()
            ) {
                Text("Confirm", color = AppleBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
