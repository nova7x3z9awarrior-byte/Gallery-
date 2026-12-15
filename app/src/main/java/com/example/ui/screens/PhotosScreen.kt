package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DateSection
import com.example.data.model.MediaFilter
import com.example.data.model.MediaItem
import com.example.ui.components.FloatingFilterPill
import com.example.ui.components.FloatingSelectionActionBar
import com.example.ui.components.GridFastScroller
import com.example.ui.components.GridThumbnailPrefetcher
import com.example.ui.components.MediaGridTile
import com.example.ui.components.ModernGalleryIcons
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TactileCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PhotosScreen(
    sections: List<DateSection>,
    filteredItems: List<MediaItem>,
    searchQuery: String,
    isLoading: Boolean,
    isPartialAccess: Boolean,
    gridColumns: Int,
    activeFilter: MediaFilter,
    isSelectionMode: Boolean,
    selectedKeys: Set<String>,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (MediaFilter) -> Unit,
    onCycleGridColumns: () -> Unit,
    onToggleSelectionMode: () -> Unit,
    onSelectAll: () -> Unit,
    onManagePartialAccess: () -> Unit,
    onItemClick: (MediaItem) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    onShareSelected: () -> Unit,
    onToggleFavoriteSelected: () -> Unit,
    onAddSelectedToAlbum: () -> Unit,
    onHideSelectedToVault: () -> Unit,
    onDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()
    var isSearchExpanded by remember { mutableStateOf(searchQuery.isNotEmpty()) }

    // Precompute flat grid index -> section title for FastScroller bubble
    val indexToSectionTitle = remember(sections, isPartialAccess) {
        val list = ArrayList<Pair<Int, String>>()
        var offset = if (isPartialAccess) 3 else 2 // top_bar + header (+ partial banner)
        sections.forEach { section ->
            list.add(offset to section.title)
            offset += 1 + section.items.size
        }
        list
    }
    val totalGridItems = remember(sections, isPartialAccess) {
        (if (isPartialAccess) 3 else 2) + sections.sumOf { 1 + it.items.size }
    }

    val allSelectedFavorite = remember(selectedKeys, filteredItems) {
        selectedKeys.isNotEmpty() && filteredItems
            .filter { selectedKeys.contains(it.mediaKey) }
            .all { it.isFavorite }
    }

    GridThumbnailPrefetcher(
        gridState = gridState,
        items = filteredItems
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        if (isLoading && sections.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AppleBlue)
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(gridColumns),
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(bottom = 84.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item(key = "photos_top_bar", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSelectionMode) {
                            Text(
                                text = if (selectedKeys.isEmpty()) "Select Items" else "${selectedKeys.size} Selected",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (selectedKeys.size == filteredItems.size && filteredItems.isNotEmpty()) {
                                        "Deselect All"
                                    } else {
                                        "Select All"
                                    },
                                    color = AppleBlue,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onSelectAll)
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("select_all_button")
                                )
                                Text(
                                    text = "Cancel",
                                    color = AppleBlue,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onToggleSelectionMode)
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("cancel_selection_button")
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        isSearchExpanded = !isSearchExpanded
                                        if (!isSearchExpanded && searchQuery.isNotEmpty()) {
                                            onSearchQueryChange("")
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("search_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = "Search media",
                                        tint = if (isSearchExpanded) AppleBlue else TextSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onCycleGridColumns,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("grid_density_button")
                                ) {
                                    Icon(
                                        imageVector = ModernGalleryIcons.GridDensity,
                                        contentDescription = "Change grid columns",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onToggleSelectionMode,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("select_mode_button")
                                ) {
                                    Icon(
                                        imageVector = ModernGalleryIcons.SelectCircle,
                                        contentDescription = "Select items",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "photos_header", span = { GridItemSpan(maxLineSpan) }) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Photos",
                            style = MaterialTheme.typography.displaySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                        )
                        AnimatedVisibility(visible = isSearchExpanded && !isSelectionMode) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = {
                                    Text("Search by name, folder, or date...", color = TextSecondary, fontSize = 14.sp)
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Search, contentDescription = null, tint = TextSecondary)
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchQueryChange("") }) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Clear", tint = TextSecondary)
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = TactileCard,
                                    unfocusedContainerColor = TactileCard,
                                    focusedBorderColor = AppleBlue,
                                    unfocusedBorderColor = Color(0xFF2C2C2E),
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                                    .testTag("photos_search_input")
                            )
                        }
                    }
                }

                if (isPartialAccess) {
                    item(key = "partial_access_banner", span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TactileCard)
                                .clickable(onClick = onManagePartialAccess)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Limited photo access enabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "Manage",
                                style = MaterialTheme.typography.labelLarge,
                                color = AppleBlue
                            )
                        }
                    }
                }

                if (sections.isEmpty()) {
                    item(key = "empty_photos", span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 80.dp, start = 32.dp, end = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = ModernGalleryIcons.PhotosOutlined,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = when {
                                    searchQuery.isNotBlank() -> "No matches for \"$searchQuery\""
                                    activeFilter == MediaFilter.PHOTOS -> "No photos found"
                                    activeFilter == MediaFilter.VIDEOS -> "No videos found"
                                    else -> "No photos or videos yet"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) {
                                    "Try another filename, folder name, or month."
                                } else {
                                    "Capture or download media and it will appear here instantly."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    sections.forEach { section ->
                        item(
                            key = "section_${section.title}",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "section_header"
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary.copy(alpha = 0.9f),
                                modifier = Modifier.padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 16.dp,
                                    bottom = 8.dp
                                )
                            )
                        }

                        items(
                            items = section.items,
                            key = { it.mediaKey },
                            contentType = { "media_tile" }
                        ) { item ->
                            val isSelected = selectedKeys.contains(item.mediaKey)
                            MediaGridTile(
                                item = item,
                                isSelectionMode = isSelectionMode,
                                isSelected = isSelected,
                                onClick = { onItemClick(item) },
                                onLongClick = { onItemLongClick(item) }
                            )
                        }
                    }
                }
            }

            GridFastScroller(
                gridState = gridState,
                totalItemCount = totalGridItems,
                sectionLabelForIndex = { idx ->
                    indexToSectionTitle.lastOrNull { it.first <= idx }?.second ?: ""
                },
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            AnimatedContent(
                targetState = isSelectionMode,
                transitionSpec = { fadeIn(tween(170)) togetherWith fadeOut(tween(130)) },
                label = "bottom_pill_switch"
            ) { selecting ->
                if (selecting) {
                    FloatingSelectionActionBar(
                        selectedCount = selectedKeys.size,
                        allSelectedAreFavorite = allSelectedFavorite,
                        onShare = onShareSelected,
                        onToggleFavorite = onToggleFavoriteSelected,
                        onAddToAlbum = onAddSelectedToAlbum,
                        onHideToVault = onHideSelectedToVault,
                        onDelete = onDeleteSelected
                    )
                } else {
                    FloatingFilterPill(
                        activeFilter = activeFilter,
                        onSelectFilter = onSelectFilter
                    )
                }
            }
        }
    }
}
