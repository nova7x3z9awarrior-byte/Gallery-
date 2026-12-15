package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AlbumItem
import com.example.data.model.MainTab
import com.example.ui.components.LuminaBottomBar
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.AllAlbumsScreen
import com.example.ui.screens.MediaViewerScreen
import com.example.ui.screens.MemoriesScreen
import com.example.ui.screens.PermissionScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.PhotosScreen
import com.example.ui.screens.RecentlyDeletedScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleRed
import com.example.ui.theme.LuminaGalleryTheme
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TactileCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AlbumTarget
import com.example.ui.viewmodel.GalleryEvent
import com.example.ui.viewmodel.GalleryUiState
import com.example.ui.viewmodel.GalleryViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            LuminaGalleryTheme {
                LuminaRoot()
            }
        }
    }
}

@Composable
private fun LuminaRoot(
    viewModel: GalleryViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val snackbarHostState = remember { SnackbarHostState() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isPartialAccess by viewModel.isPartialAccess.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val activeFilter by viewModel.activeFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val dateSections by viewModel.dateSections.collectAsStateWithLifecycle()
    val filteredItems by viewModel.filteredItems.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val mediaTypeCounts by viewModel.mediaTypeCounts.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val gridColumns by viewModel.gridColumns.collectAsStateWithLifecycle()

    val isSelectionMode by viewModel.isSelectionMode.collectAsStateWithLifecycle()
    val selectedKeys by viewModel.selectedKeys.collectAsStateWithLifecycle()

    val isAllAlbumsOpen by viewModel.isAllAlbumsOpen.collectAsStateWithLifecycle()
    val openAlbum by viewModel.openAlbum.collectAsStateWithLifecycle()
    val openAlbumItems by viewModel.openAlbumItems.collectAsStateWithLifecycle()
    val viewerItems by viewModel.viewerItems.collectAsStateWithLifecycle()
    val viewerIndex by viewModel.viewerIndex.collectAsStateWithLifecycle()
    val isViewerOpen by viewModel.isViewerOpen.collectAsStateWithLifecycle()
    val isViewerSlideshow by viewModel.isViewerSlideshow.collectAsStateWithLifecycle()
    val editingItem by viewModel.editingItem.collectAsStateWithLifecycle()
    val editingVideoItem by viewModel.editingVideoItem.collectAsStateWithLifecycle()

    val isVaultOpen by viewModel.isVaultOpen.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val isPinConfigured by viewModel.isVaultPinConfigured.collectAsStateWithLifecycle()
    val vaultItems by viewModel.vaultItems.collectAsStateWithLifecycle()

    val isRecentlyDeletedOpen by viewModel.isRecentlyDeletedOpen.collectAsStateWithLifecycle()
    val trashedItems by viewModel.trashedItems.collectAsStateWithLifecycle()
    val pendingLegacyDeleteItems by viewModel.pendingLegacyDeleteItems.collectAsStateWithLifecycle()

    var hasRequestedOnce by remember { mutableStateOf(false) }
    var permanentlyDenied by remember { mutableStateOf(false) }
    var addToAlbumKeys by remember { mutableStateOf<List<String>?>(null) }

    val requiredPermissions = remember { mediaPermissionsForCurrentSdk() }

    // Block screenshots & Android Recents thumbnails while Private Vault is open
    DisposableEffect(activity, isVaultOpen) {
        val window = activity?.window
        if (window != null) {
            if (isVaultOpen) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    fun syncPermissionState() {
        val status = evaluateMediaPermissions(context)
        viewModel.onPermissionResult(status.granted, status.partial)
        if (!status.granted && activity != null && hasRequestedOnce) {
            permanentlyDenied = requiredPermissions.any { perm ->
                ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasRequestedOnce = true
        syncPermissionState()
    }

    val intentSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onIntentSenderResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(Unit) {
        val initial = evaluateMediaPermissions(context)
        if (initial.granted) {
            viewModel.onPermissionResult(true, initial.partial)
        } else {
            hasRequestedOnce = true
            permissionLauncher.launch(requiredPermissions)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val status = evaluateMediaPermissions(context)
        viewModel.onPermissionResult(status.granted, status.partial)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.lockVaultOnBackground()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is GalleryEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is GalleryEvent.LaunchIntentSender -> {
                    val req = IntentSenderRequest.Builder(event.intentSender).build()
                    intentSenderLauncher.launch(req)
                }
                is GalleryEvent.LaunchActivityIntent -> {
                    runCatching { context.startActivity(event.intent) }
                }
            }
        }
    }

    Scaffold(
        containerColor = PureBlack,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            val showMainBottomBar = uiState == GalleryUiState.Ready &&
                !isAllAlbumsOpen &&
                openAlbum == null &&
                !isViewerOpen &&
                editingItem == null &&
                editingVideoItem == null &&
                !isVaultOpen &&
                !isRecentlyDeletedOpen
            if (showMainBottomBar) {
                LuminaBottomBar(
                    activeTab = activeTab,
                    onSelectTab = viewModel::setActiveTab
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PureBlack)
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            when (uiState) {
                GalleryUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AppleBlue)
                    }
                }

                GalleryUiState.PermissionRequired -> {
                    PermissionScreen(
                        permanentlyDenied = permanentlyDenied,
                        onRequestPermission = { permissionLauncher.launch(requiredPermissions) },
                        onOpenSettings = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                            context.startActivity(intent)
                        }
                    )
                }

                GalleryUiState.Ready -> {
                    Crossfade(
                        targetState = activeTab,
                        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                        label = "main_tab_crossfade"
                    ) { tab ->
                        when (tab) {
                        MainTab.PHOTOS -> {
                            PhotosScreen(
                                sections = dateSections,
                                filteredItems = filteredItems,
                                searchQuery = searchQuery,
                                isLoading = false,
                                isPartialAccess = isPartialAccess,
                                gridColumns = gridColumns,
                                activeFilter = activeFilter,
                                isSelectionMode = isSelectionMode,
                                selectedKeys = selectedKeys,
                                onSearchQueryChange = viewModel::setSearchQuery,
                                onSelectFilter = viewModel::setFilter,
                                onCycleGridColumns = viewModel::cycleGridColumns,
                                onToggleSelectionMode = viewModel::toggleSelectionMode,
                                onSelectAll = viewModel::selectAllFiltered,
                                onManagePartialAccess = { permissionLauncher.launch(requiredPermissions) },
                                onItemClick = { item ->
                                    if (isSelectionMode) {
                                        viewModel.toggleItemSelected(item.mediaKey)
                                    } else {
                                        val idx = filteredItems.indexOfFirst { it.mediaKey == item.mediaKey }
                                            .coerceAtLeast(0)
                                        viewModel.openViewer(filteredItems, idx)
                                    }
                                },
                                onItemLongClick = { item ->
                                    viewModel.startSelectionWith(item.mediaKey)
                                },
                                onShareSelected = viewModel::shareSelected,
                                onToggleFavoriteSelected = viewModel::toggleFavoriteSelected,
                                onAddSelectedToAlbum = { addToAlbumKeys = selectedKeys.toList() },
                                onHideSelectedToVault = viewModel::hideSelectedToVault,
                                onDeleteSelected = viewModel::deleteSelected
                            )
                        }

                        MainTab.ALBUMS -> {
                            AlbumsScreen(
                                albums = albums,
                                mediaTypeCounts = mediaTypeCounts,
                                vaultCount = vaultItems.size,
                                trashedCount = trashedItems.size,
                                onOpenAlbum = { album ->
                                    val customId = album.customAlbumId
                                    val bucketId = album.bucketId
                                    if (album.isCustom && customId != null) {
                                        viewModel.openAlbum(AlbumTarget.Custom(customId, album.name))
                                    } else if (bucketId != null) {
                                        viewModel.openAlbum(AlbumTarget.Bucket(bucketId, album.name))
                                    }
                                },
                                onOpenAllAlbums = viewModel::openAllAlbums,
                                onOpenCategory = { category, title ->
                                    viewModel.openAlbum(AlbumTarget.Category(category, title))
                                },
                                onCreateCustomAlbum = { name ->
                                    viewModel.createCustomAlbum(name)
                                },
                                onRenameCustomAlbum = viewModel::renameCustomAlbum,
                                onDeleteCustomAlbum = viewModel::deleteCustomAlbum,
                                onOpenVault = viewModel::openVault,
                                onOpenRecentlyDeleted = viewModel::openRecentlyDeleted
                            )
                        }

                        MainTab.MEMORIES -> {
                            MemoriesScreen(
                                memories = memories,
                                onOpenMemory = { memory ->
                                    viewModel.openViewer(memory.items, 0, slideshow = true)
                                }
                            )
                        }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = isAllAlbumsOpen,
                enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 12 },
                exit = fadeOut(tween(180))
            ) {
                AllAlbumsScreen(
                    albums = albums,
                    onBack = viewModel::closeAllAlbums,
                    onOpenAlbum = { album ->
                        val customId = album.customAlbumId
                        val bucketId = album.bucketId
                        if (album.isCustom && customId != null) {
                            viewModel.openAlbum(AlbumTarget.Custom(customId, album.name))
                        } else if (bucketId != null) {
                            viewModel.openAlbum(AlbumTarget.Bucket(bucketId, album.name))
                        }
                    },
                    onRenameCustomAlbum = viewModel::renameCustomAlbum,
                    onDeleteCustomAlbum = viewModel::deleteCustomAlbum
                )
            }

            AnimatedVisibility(
                visible = openAlbum != null,
                enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 12 },
                exit = fadeOut(tween(180))
            ) {
                openAlbum?.let { target ->
                    val title = when (target) {
                        is AlbumTarget.Bucket -> target.title
                        is AlbumTarget.Custom -> target.title
                        is AlbumTarget.Category -> target.title
                    }
                    val customId = (target as? AlbumTarget.Custom)?.customAlbumId
                    AlbumDetailScreen(
                        title = title,
                        isCustomAlbum = customId != null,
                        items = openAlbumItems,
                        gridColumns = gridColumns,
                        onBack = viewModel::closeAlbum,
                        onItemClick = { idx -> viewModel.openViewer(openAlbumItems, idx) },
                        onShareItems = viewModel::shareItems,
                        onToggleFavoriteItems = viewModel::toggleFavoriteItems,
                        onAddItemsToAlbum = { chosen -> addToAlbumKeys = chosen.map { it.mediaKey } },
                        onHideItemsToVault = viewModel::hideItemsToVault,
                        onDeleteItems = viewModel::deleteItemsToTrash,
                        onRemoveFromCustomAlbum = { chosen ->
                            customId?.let { viewModel.removeItemsFromCustomAlbum(it, chosen) }
                        },
                        onRenameCustomAlbum = { newName ->
                            customId?.let { viewModel.renameCustomAlbum(it, newName) }
                        },
                        onDeleteCustomAlbum = {
                            customId?.let { viewModel.deleteCustomAlbum(it) }
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = isRecentlyDeletedOpen,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(180))
            ) {
                RecentlyDeletedScreen(
                    trashedItems = trashedItems,
                    onBack = viewModel::closeRecentlyDeleted,
                    onRestore = viewModel::restoreFromTrash,
                    onDeleteForever = viewModel::permanentlyDelete
                )
            }

            AnimatedVisibility(
                visible = isVaultOpen,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(180))
            ) {
                VaultScreen(
                    isPinConfigured = isPinConfigured,
                    isUnlocked = isVaultUnlocked,
                    vaultItems = vaultItems,
                    vaultSecurity = viewModel.vaultSecurity,
                    onUnlock = viewModel::unlockVault,
                    onLockAndExit = viewModel::closeVault,
                    onUnhideItems = viewModel::unhideVaultItems,
                    onDeleteItems = viewModel::deleteVaultItems
                )
            }

            AnimatedVisibility(
                visible = isViewerOpen,
                enter = fadeIn(tween(180)) + scaleIn(tween(200, easing = FastOutSlowInEasing), initialScale = 0.94f),
                exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.96f)
            ) {
                MediaViewerScreen(
                    items = viewerItems,
                    initialIndex = viewerIndex,
                    albums = albums,
                    isSlideshowInitial = isViewerSlideshow,
                    onIndexChanged = viewModel::updateViewerIndex,
                    onBack = viewModel::closeViewer,
                    onShare = viewModel::shareItem,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onEdit = viewModel::openEditor,
                    onDelete = { item -> viewModel.deleteItemsToTrash(listOf(item)) },
                    onCopyToDestination = viewModel::copyMediaToDestination,
                    onMoveToDestination = viewModel::moveMediaToDestination,
                    onHideToVault = { item -> viewModel.hideItemsToVault(listOf(item)) },
                    onUseAsWallpaper = viewModel::useAsWallpaper
                )
            }

            AnimatedVisibility(
                visible = editingItem != null,
                enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 10 },
                exit = fadeOut(tween(160))
            ) {
                editingItem?.let { item ->
                    PhotoEditorScreen(
                        item = item,
                        onCancel = viewModel::closeEditor,
                        onSave = { params, onDone ->
                            viewModel.saveEditedPhoto(item, params, onDone)
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = editingVideoItem != null,
                enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 10 },
                exit = fadeOut(tween(160))
            ) {
                editingVideoItem?.let { item ->
                    VideoEditorScreen(
                        item = item,
                        onCancel = viewModel::closeVideoEditor,
                        onSave = { startMs, endMs, muteAudio, onDone ->
                            viewModel.saveEditedVideo(item, startMs, endMs, muteAudio, onDone)
                        }
                    )
                }
            }
        }
    }

    addToAlbumKeys?.let { targetKeys ->
        AddToCustomAlbumDialog(
            customAlbums = albums.filter { it.isCustom },
            onDismiss = { addToAlbumKeys = null },
            onSelectCustomAlbum = { album ->
                val id = album.customAlbumId ?: return@AddToCustomAlbumDialog
                viewModel.addKeysToCustomAlbum(id, album.name, targetKeys)
                addToAlbumKeys = null
            },
            onCreateAndAdd = { name ->
                viewModel.createCustomAlbum(name, targetKeys)
                viewModel.exitSelectionMode()
                addToAlbumKeys = null
            }
        )
    }

    pendingLegacyDeleteItems?.let { itemsToDelete ->
        AlertDialog(
            onDismissRequest = viewModel::dismissLegacyDeleteConfirmation,
            containerColor = TactileCard,
            title = { Text("Delete Permanently?", color = TextPrimary) },
            text = {
                Text(
                    "Delete ${itemsToDelete.size} item(s) permanently? On Android 10 and below, deleted items cannot be recovered from Trash.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmLegacyDelete) {
                    Text("Delete", color = AppleRed)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissLegacyDeleteConfirmation) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun AddToCustomAlbumDialog(
    customAlbums: List<AlbumItem>,
    onDismiss: () -> Unit,
    onSelectCustomAlbum: (AlbumItem) -> Unit,
    onCreateAndAdd: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TactileCard,
        title = { Text("Add to Album", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { if (it.length <= 40) newName = it },
                    placeholder = { Text("Create new album") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (customAlbums.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    ) {
                        items(customAlbums, key = { it.id }) { album ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectCustomAlbum(album) }
                                    .padding(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(album.name, color = TextPrimary)
                                Text("${album.itemCount}", color = TextSecondary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (newName.isNotBlank()) onCreateAndAdd(newName.trim()) },
                enabled = newName.isNotBlank()
            ) {
                Text("Create & Add", color = AppleBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

private data class PermissionStatus(
    val granted: Boolean,
    val partial: Boolean
)

private fun mediaPermissionsForCurrentSdk(): Array<String> {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
        else -> arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
    }
}

private fun evaluateMediaPermissions(context: Context): PermissionStatus {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            val fullImages = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED
            val fullVideos = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED
            val partial = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
            PermissionStatus(
                granted = fullImages || fullVideos || partial,
                partial = partial && !fullImages && !fullVideos
            )
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            val images = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED
            val videos = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED
            PermissionStatus(granted = images || videos, partial = false)
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
            val storage = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            PermissionStatus(granted = storage, partial = false)
        }
        else -> {
            val read = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            val write = ContextCompat.checkSelfPermission(
                context, Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            PermissionStatus(granted = read && write, partial = false)
        }
    }
}
