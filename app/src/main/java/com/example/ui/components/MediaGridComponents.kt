package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.MainTab
import com.example.data.model.MediaFilter
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleRed
import com.example.ui.theme.AppleRose
import com.example.ui.theme.BottomBarBlack
import com.example.ui.theme.FloatingPillBg
import com.example.ui.theme.FloatingPillSelected
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.TactileCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.FormatUtils

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaGridTile(
    item: MediaItem,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val request = remember(item.mediaKey, item.dateAddedSeconds) {
        buildGridThumbnailRequest(context, item)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val tileScale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.94f
            isSelected -> 0.96f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tile_scale"
    )

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = tileScale
                scaleY = tileScale
            }
            .background(TactileCard)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("media_tile_${item.mediaKey}")
    ) {
        AsyncImage(
            model = request,
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (item.mediaType == MediaType.VIDEO) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = FormatUtils.formatDuration(item.durationMillis),
                    color = TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else if (item.isGif) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "GIF",
                    color = TextPrimary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (item.isFavorite && !isSelectionMode) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = "Favorite",
                tint = TextPrimary.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(13.dp)
            )
        }

        if (isSelectionMode) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) AppleBlue else Color.Black.copy(alpha = 0.4f)
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (isSelected) AppleBlue else TextPrimary.copy(alpha = 0.85f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = TextPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingFilterPill(
    activeFilter: MediaFilter,
    onSelectFilter: (MediaFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(21.dp))
            .background(FloatingPillBg)
            .border(0.75.dp, Color(0xFF3E3E42), RoundedCornerShape(21.dp))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterPillSegment(
            label = "Photos",
            selected = activeFilter == MediaFilter.PHOTOS,
            onClick = { onSelectFilter(MediaFilter.PHOTOS) },
            tag = "filter_photos"
        )
        FilterPillSegment(
            label = "Videos",
            selected = activeFilter == MediaFilter.VIDEOS,
            onClick = { onSelectFilter(MediaFilter.VIDEOS) },
            tag = "filter_videos"
        )
        FilterPillSegment(
            label = "All",
            selected = activeFilter == MediaFilter.ALL,
            onClick = { onSelectFilter(MediaFilter.ALL) },
            tag = "filter_all"
        )
    }
}

@Composable
private fun FilterPillSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) FloatingPillSelected else Color.Transparent,
        animationSpec = tween(180),
        label = "pill_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) TextPrimary else Color(0xFFB8B8BE),
        animationSpec = tween(180),
        label = "pill_text"
    )

    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
fun FloatingSelectionActionBar(
    selectedCount: Int,
    allSelectedAreFavorite: Boolean,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToAlbum: () -> Unit,
    onHideToVault: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enabled = selectedCount > 0
    Row(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(FloatingPillBg)
            .border(0.75.dp, Color(0xFF3E3E42), RoundedCornerShape(25.dp))
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SelectionBarIcon(
            icon = Icons.Filled.Share,
            label = "Share",
            enabled = enabled,
            tint = TextPrimary,
            onClick = onShare,
            tag = "selection_share"
        )
        SelectionBarIcon(
            icon = if (allSelectedAreFavorite && enabled) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            label = if (allSelectedAreFavorite && enabled) "Unfavorite" else "Favorite",
            enabled = enabled,
            tint = if (allSelectedAreFavorite && enabled) AppleRose else TextPrimary,
            onClick = onToggleFavorite,
            tag = "selection_favorite"
        )
        SelectionBarIcon(
            icon = Icons.Filled.CreateNewFolder,
            label = "Album",
            enabled = enabled,
            tint = TextPrimary,
            onClick = onAddToAlbum,
            tag = "selection_album"
        )
        SelectionBarIcon(
            icon = Icons.Filled.Lock,
            label = "Hide to Vault",
            enabled = enabled,
            tint = TextPrimary,
            onClick = onHideToVault,
            tag = "selection_hide"
        )
        SelectionBarIcon(
            icon = Icons.Filled.DeleteOutline,
            label = "Delete",
            enabled = enabled,
            tint = AppleRed,
            onClick = onDelete,
            tag = "selection_delete"
        )
    }
}

@Composable
private fun SelectionBarIcon(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
fun LuminaBottomBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BottomBarBlack.copy(alpha = 0.96f))
    ) {
        HorizontalDivider(thickness = 0.6.dp, color = HairlineDivider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(60.dp)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomTabItem(
                label = "Photos",
                selected = activeTab == MainTab.PHOTOS,
                selectedIcon = ModernGalleryIcons.PhotosFilled,
                unselectedIcon = ModernGalleryIcons.PhotosOutlined,
                onClick = { onSelectTab(MainTab.PHOTOS) },
                tag = "tab_photos",
                modifier = Modifier.weight(1f)
            )
            BottomTabItem(
                label = "Albums",
                selected = activeTab == MainTab.ALBUMS,
                selectedIcon = ModernGalleryIcons.AlbumsFilled,
                unselectedIcon = ModernGalleryIcons.AlbumsOutlined,
                onClick = { onSelectTab(MainTab.ALBUMS) },
                tag = "tab_albums",
                modifier = Modifier.weight(1f)
            )
            BottomTabItem(
                label = "Memories",
                selected = activeTab == MainTab.MEMORIES,
                selectedIcon = ModernGalleryIcons.MemoriesFilled,
                unselectedIcon = ModernGalleryIcons.MemoriesOutlined,
                onClick = { onSelectTab(MainTab.MEMORIES) },
                tag = "tab_memories",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomTabItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val color by animateColorAsState(
        targetValue = if (selected) AppleBlue else TextSecondary,
        animationSpec = tween(180),
        label = "tab_color"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tab_icon_scale"
    )
    Column(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = color,
            modifier = Modifier
                .size(23.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}
