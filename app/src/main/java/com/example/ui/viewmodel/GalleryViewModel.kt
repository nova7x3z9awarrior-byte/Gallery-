package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.content.IntentSender
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.editor.EditParams
import com.example.data.editor.ImageEditorProcessor
import com.example.data.editor.VideoTrimProcessor
import com.example.data.local.GalleryDatabase
import com.example.data.local.VaultSecurityManager
import com.example.data.model.AlbumDestination
import com.example.data.model.AlbumItem
import com.example.data.model.DateSection
import com.example.data.model.MainTab
import com.example.data.model.MediaFilter
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.MediaTypeCategory
import com.example.data.model.MediaTypeCounts
import com.example.data.model.MemoryHighlight
import com.example.data.model.VaultMediaItem
import com.example.data.repository.DeleteOutcome
import com.example.data.repository.MediaStoreRepository
import com.example.ui.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface GalleryUiState {
    data object Loading : GalleryUiState
    data object PermissionRequired : GalleryUiState
    data object Ready : GalleryUiState
}

sealed interface AlbumTarget {
    data class Bucket(val bucketId: Long, val title: String) : AlbumTarget
    data class Custom(val customAlbumId: Long, val title: String) : AlbumTarget
    data class Category(val category: MediaTypeCategory, val title: String) : AlbumTarget
}

sealed interface GalleryEvent {
    data class ShowMessage(val message: String) : GalleryEvent
    data class LaunchIntentSender(val intentSender: IntentSender) : GalleryEvent
    data class LaunchActivityIntent(val intent: Intent) : GalleryEvent
}

@OptIn(FlowPreview::class)
class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val database = GalleryDatabase.getInstance(application)
    private val repository = MediaStoreRepository(application, database.galleryDao())
    val vaultSecurity = VaultSecurityManager(application)

    private val _uiState = MutableStateFlow<GalleryUiState>(GalleryUiState.Loading)
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private val _hasPermission = MutableStateFlow(false)
    private val _isPartialAccess = MutableStateFlow(false)
    val isPartialAccess: StateFlow<Boolean> = _isPartialAccess.asStateFlow()

    private val _activeTab = MutableStateFlow(MainTab.PHOTOS)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _activeFilter = MutableStateFlow(MediaFilter.ALL)
    val activeFilter: StateFlow<MediaFilter> = _activeFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _rawMedia = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _trashedMedia = MutableStateFlow<List<MediaItem>>(emptyList())

    private val favoriteKeys = repository.observeFavoriteKeys()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val customAlbums = repository.observeCustomAlbums()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val customAlbumEntries = repository.observeCustomAlbumEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultItems: StateFlow<List<VaultMediaItem>> = repository.observeVaultItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isVaultPinConfigured: StateFlow<Boolean> = vaultSecurity.isPinConfigured
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val gridColumns: StateFlow<Int> = vaultSecurity.gridColumns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 4)

    val allItems: StateFlow<List<MediaItem>> = combine(_rawMedia, favoriteKeys) { media, favs ->
        media.map { item -> item.copy(isFavorite = favs.contains(item.mediaKey)) }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedItems: StateFlow<List<MediaItem>> = combine(_trashedMedia, favoriteKeys) { media, favs ->
        media.map { item -> item.copy(isFavorite = favs.contains(item.mediaKey)) }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredItems: StateFlow<List<MediaItem>> = combine(
        allItems,
        _activeFilter,
        _searchQuery
    ) { items, filter, query ->
        val byType = when (filter) {
            MediaFilter.ALL -> items
            MediaFilter.PHOTOS -> items.filter { it.mediaType == MediaType.IMAGE }
            MediaFilter.VIDEOS -> items.filter { it.mediaType == MediaType.VIDEO }
        }
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            byType
        } else {
            val q = trimmed.lowercase()
            byType.filter { item ->
                item.displayName.lowercase().contains(q) ||
                    item.bucketName.lowercase().contains(q) ||
                    item.relativePath.lowercase().contains(q) ||
                    FormatUtils.formatMonthYear(item.effectiveTimestampMillis).lowercase().contains(q) ||
                    FormatUtils.formatSectionDate(item.effectiveTimestampMillis).lowercase().contains(q)
            }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dateSections: StateFlow<List<DateSection>> = filteredItems
        .combine(_activeFilter) { items, _ ->
            if (items.isEmpty()) return@combine emptyList()
            val grouped = LinkedHashMap<String, MutableList<MediaItem>>()
            items.forEach { item ->
                val label = FormatUtils.formatSectionDate(item.effectiveTimestampMillis)
                grouped.getOrPut(label) { ArrayList() }.add(item)
            }
            grouped.entries.map { DateSection(it.key, it.value) }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumItem>> = combine(
        allItems,
        customAlbums,
        customAlbumEntries
    ) { items, cAlbums, cEntries ->
        val itemMap = items.associateBy { it.mediaKey }

        val customList = cAlbums.map { album ->
            val keys = cEntries.filter { it.albumId == album.id }.map { it.mediaKey }
            val matched = keys.mapNotNull { itemMap[it] }
            AlbumItem(
                id = "custom_${album.id}",
                name = album.name,
                coverUri = matched.firstOrNull()?.uri,
                itemCount = matched.size,
                isCustom = true,
                customAlbumId = album.id
            )
        }

        val bucketGroups = items.groupBy { it.bucketId }
        val deviceList = bucketGroups.entries.mapNotNull { (bucketId, list) ->
            val first = list.firstOrNull() ?: return@mapNotNull null
            AlbumItem(
                id = "bucket_$bucketId",
                name = first.bucketName,
                coverUri = first.uri,
                itemCount = list.size,
                isCustom = false,
                bucketId = bucketId,
                relativePath = first.relativePath
            )
        }.sortedByDescending { it.itemCount }

        customList + deviceList
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mediaTypeCounts: StateFlow<MediaTypeCounts> = allItems
        .combine(favoriteKeys) { items, _ ->
            MediaTypeCounts(
                videos = items.count { it.mediaType == MediaType.VIDEO },
                screenshots = items.count { it.isScreenshot },
                screenRecordings = items.count { it.isScreenRecording },
                gifs = items.count { it.isGif },
                favorites = items.count { it.isFavorite }
            )
        }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MediaTypeCounts())

    val memories: StateFlow<List<MemoryHighlight>> = allItems
        .combine(favoriteKeys) { items, _ ->
            if (items.isEmpty()) return@combine emptyList()
            val highlights = ArrayList<MemoryHighlight>()

            val recent = items.take(24)
            if (recent.isNotEmpty()) {
                highlights.add(
                    MemoryHighlight(
                        id = "recent_highlights",
                        title = "Recent Highlights",
                        subtitle = "${recent.size} moments",
                        coverUri = recent.first().uri,
                        items = recent
                    )
                )
            }

            val favs = items.filter { it.isFavorite }
            if (favs.isNotEmpty()) {
                highlights.add(
                    MemoryHighlight(
                        id = "favorites_reel",
                        title = "Favorite Moments",
                        subtitle = "${favs.size} starred items",
                        coverUri = favs.first().uri,
                        items = favs
                    )
                )
            }

            val videos = items.filter { it.mediaType == MediaType.VIDEO }
            if (videos.isNotEmpty()) {
                highlights.add(
                    MemoryHighlight(
                        id = "video_reels",
                        title = "Video Reels",
                        subtitle = "${videos.size} clips",
                        coverUri = videos.first().uri,
                        items = videos
                    )
                )
            }

            val monthlyGroups = items.groupBy { FormatUtils.formatMonthYear(it.effectiveTimestampMillis) }
            monthlyGroups.entries.take(6).forEach { (month, list) ->
                if (list.size >= 3) {
                    highlights.add(
                        MemoryHighlight(
                            id = "month_$month",
                            title = month,
                            subtitle = "${list.size} photos & videos",
                            coverUri = list.first().uri,
                            items = list
                        )
                    )
                }
            }
            highlights
        }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isSelectionMode = MutableStateFlow(false)
    val isSelectionMode: StateFlow<Boolean> = _isSelectionMode.asStateFlow()

    private val _selectedKeys = MutableStateFlow<Set<String>>(emptySet())
    val selectedKeys: StateFlow<Set<String>> = _selectedKeys.asStateFlow()

    private val _isAllAlbumsOpen = MutableStateFlow(false)
    val isAllAlbumsOpen: StateFlow<Boolean> = _isAllAlbumsOpen.asStateFlow()

    private val _openAlbum = MutableStateFlow<AlbumTarget?>(null)
    val openAlbum: StateFlow<AlbumTarget?> = _openAlbum.asStateFlow()

    val openAlbumItems: StateFlow<List<MediaItem>> = combine(
        _openAlbum,
        allItems,
        customAlbumEntries
    ) { target, items, entries ->
        when (target) {
            null -> emptyList()
            is AlbumTarget.Bucket -> items.filter { it.bucketId == target.bucketId }
            is AlbumTarget.Custom -> {
                val keys = entries.filter { it.albumId == target.customAlbumId }
                    .map { it.mediaKey }
                    .toSet()
                items.filter { keys.contains(it.mediaKey) }
            }
            is AlbumTarget.Category -> when (target.category) {
                MediaTypeCategory.VIDEOS -> items.filter { it.mediaType == MediaType.VIDEO }
                MediaTypeCategory.SCREENSHOTS -> items.filter { it.isScreenshot }
                MediaTypeCategory.SCREEN_RECORDINGS -> items.filter { it.isScreenRecording }
                MediaTypeCategory.GIF -> items.filter { it.isGif }
                MediaTypeCategory.FAVORITES -> items.filter { it.isFavorite }
            }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _viewerItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val viewerItems: StateFlow<List<MediaItem>> = _viewerItems.asStateFlow()

    private val _viewerIndex = MutableStateFlow(0)
    val viewerIndex: StateFlow<Int> = _viewerIndex.asStateFlow()

    private val _isViewerOpen = MutableStateFlow(false)
    val isViewerOpen: StateFlow<Boolean> = _isViewerOpen.asStateFlow()

    private val _isViewerSlideshow = MutableStateFlow(false)
    val isViewerSlideshow: StateFlow<Boolean> = _isViewerSlideshow.asStateFlow()

    private val _editingItem = MutableStateFlow<MediaItem?>(null)
    val editingItem: StateFlow<MediaItem?> = _editingItem.asStateFlow()

    private val _editingVideoItem = MutableStateFlow<MediaItem?>(null)
    val editingVideoItem: StateFlow<MediaItem?> = _editingVideoItem.asStateFlow()

    private val _isVaultOpen = MutableStateFlow(false)
    val isVaultOpen: StateFlow<Boolean> = _isVaultOpen.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _isRecentlyDeletedOpen = MutableStateFlow(false)
    val isRecentlyDeletedOpen: StateFlow<Boolean> = _isRecentlyDeletedOpen.asStateFlow()

    private val _pendingLegacyDeleteItems = MutableStateFlow<List<MediaItem>?>(null)
    val pendingLegacyDeleteItems: StateFlow<List<MediaItem>?> = _pendingLegacyDeleteItems.asStateFlow()

    private val _events = MutableSharedFlow<GalleryEvent>()
    val events = _events.asSharedFlow()

    private var pendingHideVaultBatch: List<Pair<Long, String>> = emptyList()
    private var pendingMoveAlbumName: String? = null
    private var pendingActionType: PendingActionType? = null

    private enum class PendingActionType {
        TRASH,
        RESTORE,
        PERMANENT_DELETE,
        HIDE_DELETE_ORIGINAL,
        MOVE_DELETE_ORIGINAL
    }

    init {
        viewModelScope.launch {
            repository.observeMediaChanges()
                .debounce(350L)
                .collect {
                    if (_hasPermission.value) {
                        refreshMediaInternal()
                    }
                }
        }
    }

    fun onPermissionResult(granted: Boolean, partialAccess: Boolean) {
        _hasPermission.value = granted
        _isPartialAccess.value = partialAccess
        if (granted) {
            refreshMedia()
        } else {
            _uiState.value = GalleryUiState.PermissionRequired
        }
    }

    fun refreshMedia() {
        if (!_hasPermission.value) {
            _uiState.value = GalleryUiState.PermissionRequired
            return
        }
        viewModelScope.launch {
            if (_rawMedia.value.isEmpty()) {
                _uiState.value = GalleryUiState.Loading
            }
            refreshMediaInternal()
            _uiState.value = GalleryUiState.Ready
        }
    }

    private suspend fun refreshMediaInternal() {
        val favs = favoriteKeys.value
        val loaded = repository.loadAllMedia(favs)
        val trashed = repository.loadTrashedMedia(favs)
        _rawMedia.value = loaded
        _trashedMedia.value = trashed

        if (_isViewerOpen.value && _viewerItems.value.isNotEmpty()) {
            val loadedMap = loaded.associateBy { it.mediaKey }
            val updatedViewer = _viewerItems.value.mapNotNull { loadedMap[it.mediaKey] }
            if (updatedViewer.isEmpty()) {
                _isViewerOpen.value = false
                _viewerItems.value = emptyList()
            } else {
                _viewerItems.value = updatedViewer
                _viewerIndex.value = _viewerIndex.value.coerceIn(0, updatedViewer.lastIndex)
            }
        }
    }

    fun setActiveTab(tab: MainTab) {
        _activeTab.value = tab
        if (tab != MainTab.PHOTOS) {
            exitSelectionMode()
        }
    }

    fun setFilter(filter: MediaFilter) {
        _activeFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun cycleGridColumns() {
        viewModelScope.launch {
            val next = when (gridColumns.value) {
                3 -> 4
                4 -> 5
                else -> 3
            }
            vaultSecurity.setGridColumns(next)
        }
    }

    fun toggleSelectionMode() {
        if (_isSelectionMode.value) {
            exitSelectionMode()
        } else {
            _isSelectionMode.value = true
        }
    }

    fun exitSelectionMode() {
        _isSelectionMode.value = false
        _selectedKeys.value = emptySet()
    }

    fun toggleItemSelected(mediaKey: String) {
        val current = _selectedKeys.value.toMutableSet()
        if (!current.add(mediaKey)) {
            current.remove(mediaKey)
        }
        _selectedKeys.value = current
    }

    fun selectAllFiltered() {
        val allKeys = filteredItems.value.map { it.mediaKey }.toSet()
        _selectedKeys.value = if (_selectedKeys.value.size == allKeys.size && allKeys.isNotEmpty()) {
            emptySet()
        } else {
            allKeys
        }
    }

    fun startSelectionWith(mediaKey: String) {
        _isSelectionMode.value = true
        _selectedKeys.value = setOf(mediaKey)
    }

    fun openViewer(items: List<MediaItem>, index: Int, slideshow: Boolean = false) {
        if (items.isEmpty()) return
        _viewerItems.value = items
        _viewerIndex.value = index.coerceIn(0, items.lastIndex)
        _isViewerSlideshow.value = slideshow
        _isViewerOpen.value = true
    }

    fun updateViewerIndex(index: Int) {
        _viewerIndex.value = index
    }

    fun closeViewer() {
        _isViewerOpen.value = false
        _isViewerSlideshow.value = false
        _viewerItems.value = emptyList()
    }

    fun openAllAlbums() {
        _isAllAlbumsOpen.value = true
    }

    fun closeAllAlbums() {
        _isAllAlbumsOpen.value = false
    }

    fun openAlbum(target: AlbumTarget) {
        _openAlbum.value = target
    }

    fun closeAlbum() {
        _openAlbum.value = null
    }

    fun openEditor(item: MediaItem) {
        if (item.mediaType == MediaType.IMAGE) {
            _editingItem.value = item
        } else {
            _editingVideoItem.value = item
        }
    }

    fun closeEditor() {
        _editingItem.value = null
    }

    fun closeVideoEditor() {
        _editingVideoItem.value = null
    }

    fun saveEditedPhoto(item: MediaItem, params: EditParams, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = ImageEditorProcessor.saveEditedCopy(getApplication(), item.uri, params)
            result.onSuccess {
                refreshMediaInternal()
                _editingItem.value = null
                _events.emit(GalleryEvent.ShowMessage("Saved edited copy to My Gallery Edited"))
                onDone(true)
            }.onFailure { err ->
                _events.emit(GalleryEvent.ShowMessage(err.message ?: "Failed to save edited photo"))
                onDone(false)
            }
        }
    }

    fun saveEditedVideo(
        item: MediaItem,
        startMs: Long,
        endMs: Long,
        muteAudio: Boolean,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val result = VideoTrimProcessor.trimAndExportVideo(
                context = getApplication(),
                sourceUri = item.uri,
                startMs = startMs,
                endMs = endMs,
                muteAudio = muteAudio
            )
            result.onSuccess {
                refreshMediaInternal()
                _editingVideoItem.value = null
                _events.emit(GalleryEvent.ShowMessage("Saved trimmed video to My Gallery Edited"))
                onDone(true)
            }.onFailure { err ->
                _events.emit(GalleryEvent.ShowMessage(err.message ?: "Failed to trim video"))
                onDone(false)
            }
        }
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            repository.toggleFavorite(item.mediaKey, item.isFavorite)
        }
    }

    fun toggleFavoriteSelected() {
        val keys = _selectedKeys.value
        if (keys.isEmpty()) return
        val selectedItems = allItems.value.filter { keys.contains(it.mediaKey) }
        toggleFavoriteItems(selectedItems, !selectedItems.all { it.isFavorite })
        exitSelectionMode()
    }

    fun toggleFavoriteItems(items: List<MediaItem>, favorite: Boolean) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            repository.setFavorites(items.map { it.mediaKey }, favorite)
            val msg = if (favorite) {
                "Added ${items.size} item(s) to Favorites"
            } else {
                "Removed ${items.size} item(s) from Favorites"
            }
            _events.emit(GalleryEvent.ShowMessage(msg))
        }
    }

    fun shareItem(item: MediaItem) {
        shareItems(listOf(item))
    }

    fun shareSelected() {
        val keys = _selectedKeys.value
        val items = allItems.value.filter { keys.contains(it.mediaKey) }
        shareItems(items)
    }

    fun shareItems(items: List<MediaItem>) {
        val intent = repository.buildShareIntent(items) ?: return
        viewModelScope.launch {
            _events.emit(GalleryEvent.LaunchActivityIntent(intent))
        }
    }

    fun useAsWallpaper(item: MediaItem) {
        if (item.mediaType != MediaType.IMAGE) return
        viewModelScope.launch {
            val intent = repository.buildWallpaperIntent(item.uri)
            _events.emit(GalleryEvent.LaunchActivityIntent(intent))
        }
    }

    fun createCustomAlbum(name: String, mediaKeysToAdd: List<String> = emptyList()) {
        viewModelScope.launch {
            repository.createCustomAlbum(name, mediaKeysToAdd)
            _events.emit(GalleryEvent.ShowMessage("Album \"$name\" created"))
        }
    }

    fun renameCustomAlbum(albumId: Long, newName: String) {
        viewModelScope.launch {
            repository.renameCustomAlbum(albumId, newName)
            val current = _openAlbum.value
            if (current is AlbumTarget.Custom && current.customAlbumId == albumId) {
                _openAlbum.value = AlbumTarget.Custom(albumId, newName)
            }
            _events.emit(GalleryEvent.ShowMessage("Renamed to \"$newName\""))
        }
    }

    fun deleteCustomAlbum(albumId: Long) {
        viewModelScope.launch {
            repository.deleteCustomAlbum(albumId)
            val current = _openAlbum.value
            if (current is AlbumTarget.Custom && current.customAlbumId == albumId) {
                _openAlbum.value = null
            }
            _events.emit(GalleryEvent.ShowMessage("Custom album deleted"))
        }
    }

    fun addKeysToCustomAlbum(albumId: Long, albumName: String, keys: List<String>) {
        if (keys.isEmpty()) return
        viewModelScope.launch {
            repository.addMediaToCustomAlbum(albumId, keys)
            exitSelectionMode()
            _events.emit(GalleryEvent.ShowMessage("Added to \"$albumName\""))
        }
    }

    fun removeItemsFromCustomAlbum(albumId: Long, items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            repository.removeMediaFromCustomAlbum(albumId, items.map { it.mediaKey })
            _events.emit(GalleryEvent.ShowMessage("Removed ${items.size} item(s) from album"))
        }
    }

    fun copyMediaToDestination(item: MediaItem, destination: AlbumDestination) {
        viewModelScope.launch {
            when (destination) {
                is AlbumDestination.Custom -> {
                    repository.addMediaToCustomAlbum(destination.albumId, listOf(item.mediaKey))
                    _events.emit(GalleryEvent.ShowMessage("Added to \"${destination.name}\""))
                }
                is AlbumDestination.Folder -> {
                    repository.copyMediaToAlbum(item, destination.name, destination.relativePath)
                        .onSuccess {
                            refreshMediaInternal()
                            _events.emit(GalleryEvent.ShowMessage("Copied to \"${destination.name}\""))
                        }
                        .onFailure {
                            _events.emit(GalleryEvent.ShowMessage("Copy failed: ${it.message ?: "Unknown error"}"))
                        }
                }
            }
        }
    }

    fun moveMediaToDestination(item: MediaItem, destination: AlbumDestination) {
        if (destination !is AlbumDestination.Folder) {
            copyMediaToDestination(item, destination)
            return
        }
        viewModelScope.launch {
            val copyResult = repository.copyMediaToAlbum(item, destination.name, destination.relativePath)
            copyResult.onFailure {
                _events.emit(GalleryEvent.ShowMessage("Move failed: ${it.message ?: "Unknown error"}"))
                return@launch
            }
            when (val outcome = repository.requestPermanentDelete(listOf(item.uri))) {
                DeleteOutcome.Deleted -> {
                    refreshMediaInternal()
                    _events.emit(GalleryEvent.ShowMessage("Moved to \"${destination.name}\""))
                }
                is DeleteOutcome.RequiresConfirmation -> {
                    pendingMoveAlbumName = destination.name
                    pendingActionType = PendingActionType.MOVE_DELETE_ORIGINAL
                    _events.emit(GalleryEvent.LaunchIntentSender(outcome.intentSender))
                }
                is DeleteOutcome.Failed -> {
                    refreshMediaInternal()
                    _events.emit(GalleryEvent.ShowMessage("Copied to \"${destination.name}\" (original kept)"))
                }
            }
        }
    }

    fun deleteItemsToTrash(items: List<MediaItem>) {
        if (items.isEmpty()) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            _pendingLegacyDeleteItems.value = items
            return
        }
        executeTrashRequest(items)
    }

    fun dismissLegacyDeleteConfirmation() {
        _pendingLegacyDeleteItems.value = null
    }

    fun confirmLegacyDelete() {
        val items = _pendingLegacyDeleteItems.value ?: return
        _pendingLegacyDeleteItems.value = null
        executeTrashRequest(items)
    }

    private fun executeTrashRequest(items: List<MediaItem>) {
        viewModelScope.launch {
            when (val outcome = repository.requestTrashMedia(items.map { it.uri }, trash = true)) {
                DeleteOutcome.Deleted -> {
                    exitSelectionMode()
                    refreshMediaInternal()
                    _events.emit(GalleryEvent.ShowMessage("Deleted"))
                }
                is DeleteOutcome.RequiresConfirmation -> {
                    pendingActionType = PendingActionType.TRASH
                    _events.emit(GalleryEvent.LaunchIntentSender(outcome.intentSender))
                }
                is DeleteOutcome.Failed -> {
                    _events.emit(GalleryEvent.ShowMessage(outcome.message))
                }
            }
        }
    }

    fun deleteSelected() {
        val keys = _selectedKeys.value
        val items = allItems.value.filter { keys.contains(it.mediaKey) }
        deleteItemsToTrash(items)
    }

    fun restoreFromTrash(items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            when (val outcome = repository.requestTrashMedia(items.map { it.uri }, trash = false)) {
                DeleteOutcome.Deleted -> {
                    refreshMediaInternal()
                    _events.emit(GalleryEvent.ShowMessage("Restored"))
                }
                is DeleteOutcome.RequiresConfirmation -> {
                    pendingActionType = PendingActionType.RESTORE
                    _events.emit(GalleryEvent.LaunchIntentSender(outcome.intentSender))
                }
                is DeleteOutcome.Failed -> {
                    _events.emit(GalleryEvent.ShowMessage(outcome.message))
                }
            }
        }
    }

    fun permanentlyDelete(items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            when (val outcome = repository.requestPermanentDelete(items.map { it.uri })) {
                DeleteOutcome.Deleted -> {
                    refreshMediaInternal()
                    _events.emit(GalleryEvent.ShowMessage("Permanently deleted"))
                }
                is DeleteOutcome.RequiresConfirmation -> {
                    pendingActionType = PendingActionType.PERMANENT_DELETE
                    _events.emit(GalleryEvent.LaunchIntentSender(outcome.intentSender))
                }
                is DeleteOutcome.Failed -> {
                    _events.emit(GalleryEvent.ShowMessage(outcome.message))
                }
            }
        }
    }

    fun hideSelectedToVault() {
        val keys = _selectedKeys.value
        val items = allItems.value.filter { keys.contains(it.mediaKey) }
        exitSelectionMode()
        hideItemsToVault(items)
    }

    fun hideItemsToVault(items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val savedRecords = ArrayList<Pair<Long, String>>()
            val succeededItems = ArrayList<MediaItem>()

            for (item in items) {
                val res = repository.hideToVault(item)
                res.onSuccess { outcome ->
                    savedRecords.add(outcome.vaultId to outcome.filePath)
                    succeededItems.add(item)
                }
            }

            if (savedRecords.isEmpty()) {
                _events.emit(GalleryEvent.ShowMessage("Failed to encrypt item(s) for Private Vault"))
                return@launch
            }

            when (val outcome = repository.requestPermanentDelete(succeededItems.map { it.uri })) {
                DeleteOutcome.Deleted -> {
                    refreshMediaInternal()
                    _events.emit(GalleryEvent.ShowMessage("Encrypted & hidden ${savedRecords.size} item(s) in Vault"))
                }
                is DeleteOutcome.RequiresConfirmation -> {
                    pendingHideVaultBatch = savedRecords
                    pendingActionType = PendingActionType.HIDE_DELETE_ORIGINAL
                    _events.emit(GalleryEvent.LaunchIntentSender(outcome.intentSender))
                }
                is DeleteOutcome.Failed -> {
                    // Roll back vault copies so no duplicates remain unhidden
                    savedRecords.forEach { (id, path) ->
                        repository.removeVaultRecordAndFile(id, path)
                    }
                    _events.emit(GalleryEvent.ShowMessage("Could not remove original file: ${outcome.message}"))
                }
            }
        }
    }

    fun onIntentSenderResult(approved: Boolean) {
        val action = pendingActionType
        val vaultBatch = pendingHideVaultBatch
        val moveAlbum = pendingMoveAlbumName
        pendingActionType = null
        pendingHideVaultBatch = emptyList()
        pendingMoveAlbumName = null

        viewModelScope.launch {
            when (action) {
                PendingActionType.TRASH -> {
                    if (approved) {
                        exitSelectionMode()
                        refreshMediaInternal()
                        _events.emit(GalleryEvent.ShowMessage("Moved to Recently Deleted"))
                    }
                }
                PendingActionType.RESTORE -> {
                    if (approved) {
                        refreshMediaInternal()
                        _events.emit(GalleryEvent.ShowMessage("Restored to Photos"))
                    }
                }
                PendingActionType.PERMANENT_DELETE -> {
                    if (approved) {
                        exitSelectionMode()
                        refreshMediaInternal()
                        _events.emit(GalleryEvent.ShowMessage("Permanently deleted"))
                    }
                }
                PendingActionType.HIDE_DELETE_ORIGINAL -> {
                    if (approved) {
                        refreshMediaInternal()
                        _events.emit(GalleryEvent.ShowMessage("Encrypted & hidden in Private Vault"))
                    } else if (vaultBatch.isNotEmpty()) {
                        vaultBatch.forEach { (id, path) ->
                            repository.removeVaultRecordAndFile(id, path)
                        }
                        _events.emit(GalleryEvent.ShowMessage("Hide cancelled"))
                    }
                }
                PendingActionType.MOVE_DELETE_ORIGINAL -> {
                    refreshMediaInternal()
                    val msg = if (approved) {
                        "Moved to \"${moveAlbum ?: "Album"}\""
                    } else {
                        "Copied to \"${moveAlbum ?: "Album"}\" (original kept)"
                    }
                    _events.emit(GalleryEvent.ShowMessage(msg))
                }
                null -> {
                    if (approved) refreshMediaInternal()
                }
            }
        }
    }

    fun openVault() {
        _isVaultOpen.value = true
    }

    fun closeVault() {
        _isVaultOpen.value = false
        _isVaultUnlocked.value = false
    }

    fun lockVaultOnBackground() {
        _isVaultUnlocked.value = false
    }

    fun unlockVault() {
        _isVaultUnlocked.value = true
    }

    fun unhideVaultItems(items: List<VaultMediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            var restored = 0
            items.forEach { item ->
                if (repository.unhideFromVault(item).isSuccess) {
                    restored++
                }
            }
            if (restored > 0) {
                refreshMediaInternal()
                _events.emit(GalleryEvent.ShowMessage("Restored $restored item(s) to My Gallery Restored"))
            } else {
                _events.emit(GalleryEvent.ShowMessage("Failed to restore from Vault"))
            }
        }
    }

    fun deleteVaultItems(items: List<VaultMediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            items.forEach { item ->
                repository.removeVaultRecordAndFile(item.id, item.filePath)
            }
            _events.emit(GalleryEvent.ShowMessage("Permanently removed ${items.size} item(s) from Vault"))
        }
    }

    fun openRecentlyDeleted() {
        _isRecentlyDeletedOpen.value = true
        viewModelScope.launch {
            _trashedMedia.value = repository.loadTrashedMedia(favoriteKeys.value)
        }
    }

    fun closeRecentlyDeleted() {
        _isRecentlyDeletedOpen.value = false
    }
}
