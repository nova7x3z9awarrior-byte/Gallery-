package com.example.ui.screens

import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.ui.components.MediaGridTile
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleRed
import com.example.ui.theme.BottomBarBlack
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TactileCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun RecentlyDeletedScreen(
    trashedItems: List<MediaItem>,
    onBack: () -> Unit,
    onRestore: (List<MediaItem>) -> Unit,
    onDeleteForever: (List<MediaItem>) -> Unit
) {
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedKeys by remember(trashedItems) { mutableStateOf<Set<String>>(emptySet()) }
    var previewItem by remember { mutableStateOf<MediaItem?>(null) }
    var confirmPermanentTargets by remember { mutableStateOf<List<MediaItem>?>(null) }

    BackHandler {
        when {
            previewItem != null -> previewItem = null
            isSelectionMode -> {
                isSelectionMode = false
                selectedKeys = emptySet()
            }
            else -> onBack()
        }
    }

    previewItem?.let { item ->
        TrashedMediaPreview(
            item = item,
            onBack = { previewItem = null },
            onRestore = {
                previewItem = null
                onRestore(listOf(item))
            },
            onDeleteForever = {
                confirmPermanentTargets = listOf(item)
            }
        )
    } ?: Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (isSelectionMode) {
                        isSelectionMode = false
                        selectedKeys = emptySet()
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Recently Deleted", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(
                    text = if (selectedKeys.isEmpty()) "${trashedItems.size} items" else "${selectedKeys.size} selected",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (trashedItems.isNotEmpty()) {
                if (isSelectionMode) {
                    Text(
                        text = if (selectedKeys.size == trashedItems.size) "Deselect" else "Select All",
                        color = AppleBlue,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                selectedKeys = if (selectedKeys.size == trashedItems.size) {
                                    emptySet()
                                } else {
                                    trashedItems.map { it.mediaKey }.toSet()
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                } else {
                    IconButton(
                        onClick = { isSelectionMode = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckBox,
                            contentDescription = "Select items",
                            tint = TextPrimary
                        )
                    }
                }
            }
        }

        if (trashedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("No recently deleted items", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "System Recently Deleted requires Android 11 or higher. Deletions on this Android version are permanent.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(
                    items = trashedItems,
                    key = { it.mediaKey }
                ) { item ->
                    val isSelected = selectedKeys.contains(item.mediaKey)
                    MediaGridTile(
                        item = item,
                        isSelectionMode = isSelectionMode,
                        isSelected = isSelected,
                        onClick = {
                            if (isSelectionMode) {
                                selectedKeys = if (isSelected) selectedKeys - item.mediaKey else selectedKeys + item.mediaKey
                            } else {
                                previewItem = item
                            }
                        },
                        onLongClick = {
                            isSelectionMode = true
                            selectedKeys = selectedKeys + item.mediaKey
                        }
                    )
                }
            }

            val targetItems = if (selectedKeys.isEmpty()) {
                trashedItems
            } else {
                trashedItems.filter { selectedKeys.contains(it.mediaKey) }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BottomBarBlack)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        isSelectionMode = false
                        selectedKeys = emptySet()
                        onRestore(targetItems)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AppleBlue),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (selectedKeys.isEmpty()) "Restore All" else "Restore (${targetItems.size})")
                }
                Button(
                    onClick = { confirmPermanentTargets = targetItems },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AppleRed),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (selectedKeys.isEmpty()) "Delete All" else "Delete (${targetItems.size})")
                }
            }
        }
    }

    confirmPermanentTargets?.let { targets ->
        AlertDialog(
            onDismissRequest = { confirmPermanentTargets = null },
            containerColor = TactileCard,
            title = { Text("Delete Permanently?", color = TextPrimary) },
            text = {
                Text(
                    "Permanently delete ${targets.size} item(s)? This cannot be undone.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmPermanentTargets = null
                    previewItem = null
                    isSelectionMode = false
                    selectedKeys = emptySet()
                    onDeleteForever(targets)
                }) {
                    Text("Delete Forever", color = AppleRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmPermanentTargets = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TrashedMediaPreview(
    item: MediaItem,
    onBack: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val context = LocalContext.current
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
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (item.mediaType == MediaType.VIDEO) {
                val player = remember(item.uri) {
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
                DisposableEffect(player) {
                    onDispose { player.release() }
                }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = true
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            this.player = player
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(item.uri).size(2048).build(),
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BottomBarBlack)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onRestore,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = AppleBlue),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Restore")
            }
            Button(
                onClick = onDeleteForever,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = AppleRed),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Delete Forever")
            }
        }
    }
}
