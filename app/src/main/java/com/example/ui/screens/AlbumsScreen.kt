package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GifBox
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.model.AlbumItem
import com.example.data.model.MediaTypeCategory
import com.example.data.model.MediaTypeCounts
import com.example.ui.components.ModernGalleryIcons
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleRed
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TactileCard
import com.example.ui.theme.TactileCardElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AlbumsScreen(
    albums: List<AlbumItem>,
    mediaTypeCounts: MediaTypeCounts,
    vaultCount: Int,
    trashedCount: Int,
    onOpenAlbum: (AlbumItem) -> Unit,
    onOpenAllAlbums: () -> Unit,
    onOpenCategory: (MediaTypeCategory, String) -> Unit,
    onCreateCustomAlbum: (String) -> Unit,
    onRenameCustomAlbum: (Long, String) -> Unit,
    onDeleteCustomAlbum: (Long) -> Unit,
    onOpenVault: () -> Unit,
    onOpenRecentlyDeleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingAlbum by remember { mutableStateOf<AlbumItem?>(null) }
    var deletingAlbum by remember { mutableStateOf<AlbumItem?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "albums_top_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("create_album_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Create album",
                        tint = TextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        item(key = "albums_title") {
            Text(
                text = "Albums",
                style = MaterialTheme.typography.displaySmall,
                color = TextPrimary,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        item(key = "my_albums_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAllAlbums)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("see_all_albums"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "My Albums",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "See all albums",
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        item(key = "my_albums_grid") {
            if (albums.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "No albums yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                LazyHorizontalGrid(
                    rows = GridCells.Fixed(if (albums.size > 3) 2 else 1),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (albums.size > 3) 316.dp else 158.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items = albums, key = { it.id }) { album ->
                        AlbumGridCard(
                            album = album,
                            onClick = { onOpenAlbum(album) },
                            onRename = { renamingAlbum = album },
                            onDelete = { deletingAlbum = album }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(
                thickness = 0.6.dp,
                color = HairlineDivider,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        item(key = "media_types_section") {
            SectionTitle("Media Types")
            MediaTypeRow(
                icon = Icons.Outlined.Videocam,
                title = "Videos",
                count = mediaTypeCounts.videos,
                onClick = { onOpenCategory(MediaTypeCategory.VIDEOS, "Videos") },
                tag = "category_videos"
            )
            MediaTypeRow(
                icon = Icons.Outlined.Screenshot,
                title = "Screenshots",
                count = mediaTypeCounts.screenshots,
                onClick = { onOpenCategory(MediaTypeCategory.SCREENSHOTS, "Screenshots") },
                tag = "category_screenshots"
            )
            MediaTypeRow(
                icon = Icons.Outlined.SmartDisplay,
                title = "Screen Recordings",
                count = mediaTypeCounts.screenRecordings,
                onClick = { onOpenCategory(MediaTypeCategory.SCREEN_RECORDINGS, "Screen Recordings") },
                tag = "category_screen_recordings"
            )
            MediaTypeRow(
                icon = Icons.Outlined.GifBox,
                title = "GIF",
                count = mediaTypeCounts.gifs,
                onClick = { onOpenCategory(MediaTypeCategory.GIF, "GIF") },
                tag = "category_gif"
            )
            MediaTypeRow(
                icon = Icons.Outlined.FavoriteBorder,
                title = "Favorites",
                count = mediaTypeCounts.favorites,
                onClick = { onOpenCategory(MediaTypeCategory.FAVORITES, "Favorites") },
                tag = "category_favorites"
            )
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(
                thickness = 0.6.dp,
                color = HairlineDivider,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        item(key = "more_albums_section") {
            SectionTitle("More Albums")
            MediaTypeRow(
                icon = Icons.Outlined.Lock,
                title = "Private Vault",
                count = vaultCount,
                onClick = onOpenVault,
                tag = "more_vault"
            )
            MediaTypeRow(
                icon = Icons.Outlined.DeleteOutline,
                title = "Recently Deleted",
                count = trashedCount,
                onClick = onOpenRecentlyDeleted,
                tag = "more_recently_deleted"
            )
        }
    }

    if (showCreateDialog) {
        CreateAlbumDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onCreateCustomAlbum(name)
                showCreateDialog = false
            }
        )
    }

    renamingAlbum?.let { target ->
        RenameAlbumDialog(
            initialName = target.name,
            onDismiss = { renamingAlbum = null },
            onConfirm = { newName ->
                target.customAlbumId?.let { onRenameCustomAlbum(it, newName) }
                renamingAlbum = null
            }
        )
    }

    deletingAlbum?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingAlbum = null },
            containerColor = TactileCard,
            title = { Text("Delete \"${target.name}\"?", color = TextPrimary) },
            text = {
                Text(
                    "Only this custom album will be removed. Your original photos and videos stay safe.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    target.customAlbumId?.let { onDeleteCustomAlbum(it) }
                    deletingAlbum = null
                }) {
                    Text("Delete", color = AppleRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingAlbum = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumGridCard(
    album: AlbumItem,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "album_card_scale"
    )

    Box {
        Column(
            modifier = Modifier
                .width(104.dp)
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                }
                .clip(RoundedCornerShape(10.dp))
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                    onLongClick = { if (album.isCustom) showMenu = true }
                )
                .testTag("album_card_${album.id}")
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(TactileCard),
                contentAlignment = Alignment.Center
            ) {
                if (album.coverUri != null) {
                    val request = remember(album.coverUri) {
                        ImageRequest.Builder(context)
                            .data(album.coverUri)
                            .size(280)
                            .precision(Precision.INEXACT)
                            .allowRgb565(true)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = album.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = ModernGalleryIcons.AlbumsOutlined,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = album.name,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = album.itemCount.toString(),
                color = TextSecondary,
                fontSize = 12.sp
            )
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            modifier = Modifier.background(TactileCardElevated)
        ) {
            DropdownMenuItem(
                text = { Text("Rename", color = TextPrimary) },
                onClick = {
                    showMenu = false
                    onRename()
                }
            )
            DropdownMenuItem(
                text = { Text("Delete Album", color = AppleRed) },
                onClick = {
                    showMenu = false
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = TextSecondary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp)
    )
}

@Composable
private fun MediaTypeRow(
    icon: ImageVector,
    title: String,
    count: Int,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextPrimary.copy(alpha = 0.9f),
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        if (count > 0) {
            Text(
                text = count.toString(),
                color = TextSecondary,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
fun CreateAlbumDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TactileCard,
        title = { Text("New Album", color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 40) name = it },
                placeholder = { Text("Album name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_album_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) {
                Text("Create", color = AppleBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
