package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaItem
import com.example.ui.components.FloatingSelectionActionBar
import com.example.ui.components.GridThumbnailPrefetcher
import com.example.ui.components.MediaGridTile
import com.example.ui.components.ModernGalleryIcons
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleRed
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TactileCard
import com.example.ui.theme.TactileCardElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AlbumDetailScreen(
    title: String,
    isCustomAlbum: Boolean,
    items: List<MediaItem>,
    gridColumns: Int,
    onBack: () -> Unit,
    onItemClick: (Int) -> Unit,
    onShareItems: (List<MediaItem>) -> Unit,
    onToggleFavoriteItems: (List<MediaItem>, Boolean) -> Unit,
    onAddItemsToAlbum: (List<MediaItem>) -> Unit,
    onHideItemsToVault: (List<MediaItem>) -> Unit,
    onDeleteItems: (List<MediaItem>) -> Unit,
    onRemoveFromCustomAlbum: (List<MediaItem>) -> Unit = {},
    onRenameCustomAlbum: (String) -> Unit = {},
    onDeleteCustomAlbum: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedKeys by remember(items) { mutableStateOf<Set<String>>(emptySet()) }
    var showAlbumMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteAlbumDialog by remember { mutableStateOf(false) }

    GridThumbnailPrefetcher(
        gridState = gridState,
        items = items
    )

    BackHandler {
        if (isSelectionMode) {
            isSelectionMode = false
            selectedKeys = emptySet()
        } else {
            onBack()
        }
    }

    val chosenItems = remember(items, selectedKeys) {
        items.filter { selectedKeys.contains(it.mediaKey) }
    }
    val allFav = chosenItems.isNotEmpty() && chosenItems.all { it.isFavorite }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("album_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSelectionMode) "${selectedKeys.size} Selected" else title,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${items.size} items",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                if (isSelectionMode) {
                    Text(
                        text = if (selectedKeys.size == items.size && items.isNotEmpty()) "Deselect" else "Select All",
                        color = AppleBlue,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                selectedKeys = if (selectedKeys.size == items.size) {
                                    emptySet()
                                } else {
                                    items.map { it.mediaKey }.toSet()
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                    if (isCustomAlbum && chosenItems.isNotEmpty()) {
                        Text(
                            text = "Remove",
                            color = AppleRed,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onRemoveFromCustomAlbum(chosenItems)
                                    isSelectionMode = false
                                    selectedKeys = emptySet()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                } else {
                    if (items.isNotEmpty()) {
                        IconButton(
                            onClick = { isSelectionMode = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = ModernGalleryIcons.SelectCircle,
                                contentDescription = "Select items",
                                tint = TextPrimary
                            )
                        }
                    }
                    if (isCustomAlbum) {
                        Box {
                            IconButton(
                                onClick = { showAlbumMenu = true },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "Custom album options",
                                    tint = TextPrimary
                                )
                            }
                            DropdownMenu(
                                expanded = showAlbumMenu,
                                onDismissRequest = { showAlbumMenu = false },
                                modifier = Modifier.background(TactileCardElevated)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Rename Album", color = TextPrimary) },
                                    onClick = {
                                        showAlbumMenu = false
                                        showRenameDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Album", color = AppleRed) },
                                    onClick = {
                                        showAlbumMenu = false
                                        showDeleteAlbumDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No items in $title",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(gridColumns),
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = if (isSelectionMode) 84.dp else 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(
                        items = items,
                        key = { _, item -> item.mediaKey }
                    ) { index, item ->
                        val isSelected = selectedKeys.contains(item.mediaKey)
                        MediaGridTile(
                            item = item,
                            isSelectionMode = isSelectionMode,
                            isSelected = isSelected,
                            onClick = {
                                if (isSelectionMode) {
                                    selectedKeys = if (isSelected) {
                                        selectedKeys - item.mediaKey
                                    } else {
                                        selectedKeys + item.mediaKey
                                    }
                                } else {
                                    onItemClick(index)
                                }
                            },
                            onLongClick = {
                                isSelectionMode = true
                                selectedKeys = selectedKeys + item.mediaKey
                            }
                        )
                    }
                }
            }
        }

        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp)
            ) {
                FloatingSelectionActionBar(
                    selectedCount = chosenItems.size,
                    allSelectedAreFavorite = allFav,
                    onShare = { onShareItems(chosenItems) },
                    onToggleFavorite = {
                        onToggleFavoriteItems(chosenItems, !allFav)
                        isSelectionMode = false
                        selectedKeys = emptySet()
                    },
                    onAddToAlbum = { onAddItemsToAlbum(chosenItems) },
                    onHideToVault = {
                        onHideItemsToVault(chosenItems)
                        isSelectionMode = false
                        selectedKeys = emptySet()
                    },
                    onDelete = {
                        onDeleteItems(chosenItems)
                        isSelectionMode = false
                        selectedKeys = emptySet()
                    }
                )
            }
        }
    }

    if (showRenameDialog) {
        RenameAlbumDialog(
            initialName = title,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onRenameCustomAlbum(newName)
                showRenameDialog = false
            }
        )
    }

    if (showDeleteAlbumDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAlbumDialog = false },
            containerColor = TactileCard,
            title = { Text("Delete \"$title\"?", color = TextPrimary) },
            text = {
                Text(
                    "Only this custom album will be deleted. Original photos and videos remain in your library.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteAlbumDialog = false
                    onDeleteCustomAlbum()
                }) {
                    Text("Delete", color = AppleRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAlbumDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}
