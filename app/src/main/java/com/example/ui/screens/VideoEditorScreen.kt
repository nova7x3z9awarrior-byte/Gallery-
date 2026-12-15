package com.example.ui.screens

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.MediaItem
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.BottomBarBlack
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TactileCardElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.FormatUtils
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
    item: MediaItem,
    onCancel: () -> Unit,
    onSave: (startMs: Long, endMs: Long, muteAudio: Boolean, onDone: (Boolean) -> Unit) -> Unit
) {
    BackHandler(onBack = onCancel)

    val context = LocalContext.current
    var totalDurationMs by remember(item.uri) { mutableLongStateOf(item.durationMillis.coerceAtLeast(1000L)) }
    var trimRange by remember(item.uri) { mutableStateOf(0f..totalDurationMs.toFloat()) }
    var muteAudio by remember(item.uri) { mutableStateOf(false) }
    var isPlaying by remember(item.uri) { mutableStateOf(true) }
    var currentPosMs by remember(item.uri) { mutableLongStateOf(0L) }
    var isSaving by remember { mutableStateOf(false) }

    val exoPlayer = remember(item.uri) {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(attrs, true)
            setMediaItem(ExoMediaItem.fromUri(item.uri))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val dur = exoPlayer.duration
                    if (dur > 0L && totalDurationMs <= 1000L) {
                        totalDurationMs = dur
                        trimRange = 0f..dur.toFloat()
                    }
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                isPlaying = playWhenReady
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(muteAudio) {
        exoPlayer.volume = if (muteAudio) 0f else 1f
    }

    LaunchedEffect(exoPlayer, trimRange) {
        while (true) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            currentPosMs = pos
            val start = trimRange.start.toLong()
            val end = trimRange.endInclusive.toLong()
            if (pos < start || pos > end) {
                exoPlayer.seekTo(start)
            }
            delay(150L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel, enabled = !isSaving) {
                Text("Cancel", color = TextSecondary, fontSize = 15.sp)
            }
            Text(
                text = "Trim Video",
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = {
                    isSaving = true
                    exoPlayer.playWhenReady = false
                    onSave(
                        trimRange.start.toLong(),
                        trimRange.endInclusive.toLong(),
                        muteAudio
                    ) { isSaving = false }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("video_editor_save")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = AppleBlue, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Save", color = AppleBlue, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp),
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
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BottomBarBlack)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        val next = !isPlaying
                        isPlaying = next
                        exoPlayer.playWhenReady = next
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = TextPrimary
                    )
                }
                Text(
                    text = "${FormatUtils.formatDuration(trimRange.start.toLong())} – ${
                        FormatUtils.formatDuration(trimRange.endInclusive.toLong())
                    } (Now ${FormatUtils.formatDuration(currentPosMs)})",
                    color = TextSecondary,
                    fontSize = 12.5.sp
                )
            }

            RangeSlider(
                value = trimRange,
                onValueChange = { range ->
                    val minSpan = 500f.coerceAtMost(totalDurationMs.toFloat())
                    if (range.endInclusive - range.start >= minSpan) {
                        trimRange = range
                    }
                },
                onValueChangeFinished = {
                    exoPlayer.seekTo(trimRange.start.toLong())
                },
                valueRange = 0f..totalDurationMs.toFloat().coerceAtLeast(1000f),
                colors = SliderDefaults.colors(
                    thumbColor = TextPrimary,
                    activeTrackColor = AppleBlue,
                    inactiveTrackColor = TactileCardElevated
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (muteAudio) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Mute Audio in Export", color = TextPrimary, fontSize = 14.sp)
                }
                Switch(
                    checked = muteAudio,
                    onCheckedChange = { muteAudio = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = TextPrimary, checkedTrackColor = AppleBlue)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
