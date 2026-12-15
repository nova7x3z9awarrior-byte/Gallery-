package com.example.data.repository

import android.app.RecoverableSecurityException
import android.app.WallpaperManager
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.database.ContentObserver
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.example.data.local.CustomAlbumEntity
import com.example.data.local.CustomAlbumEntryEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.GalleryDao
import com.example.data.local.VaultEncryptionManager
import com.example.data.local.VaultItemEntity
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.VaultMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface DeleteOutcome {
    data object Deleted : DeleteOutcome
    data class RequiresConfirmation(val intentSender: IntentSender) : DeleteOutcome
    data class Failed(val message: String) : DeleteOutcome
}

data class HideOutcome(
    val vaultId: Long,
    val filePath: String
)

class MediaStoreRepository(
    private val context: Context,
    private val galleryDao: GalleryDao
) {
    private val contentResolver: ContentResolver = context.contentResolver
    private val vaultDir: File = File(context.filesDir, "vault").apply {
        if (!exists()) mkdirs()
    }

    fun observeFavoriteKeys(): Flow<Set<String>> =
        galleryDao.observeFavoriteKeys().map { it.toSet() }

    fun observeCustomAlbums(): Flow<List<CustomAlbumEntity>> =
        galleryDao.observeCustomAlbums()

    fun observeCustomAlbumEntries(): Flow<List<CustomAlbumEntryEntity>> =
        galleryDao.observeCustomAlbumEntries()

    fun observeVaultItems(): Flow<List<VaultMediaItem>> =
        galleryDao.observeVaultItems().map { entities ->
            val missingIds = ArrayList<Long>()
            val valid = entities.mapNotNull { entity ->
                val file = resolveSafeVaultFile(entity.fileName)
                if (file != null && file.exists()) {
                    VaultMediaItem(
                        id = entity.id,
                        filePath = file.absolutePath,
                        originalDisplayName = entity.originalDisplayName,
                        mimeType = entity.mimeType,
                        isVideo = entity.isVideo,
                        durationMillis = entity.durationMillis,
                        sizeBytes = entity.sizeBytes,
                        width = entity.width,
                        height = entity.height,
                        hiddenAt = entity.hiddenAt,
                        isEncrypted = entity.isEncrypted
                    )
                } else {
                    missingIds.add(entity.id)
                    null
                }
            }
            if (missingIds.isNotEmpty()) {
                runCatching { galleryDao.deleteVaultItems(missingIds) }
            }
            valid
        }

    fun observeMediaChanges(): Flow<Unit> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        try {
            contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
            contentResolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
        } catch (_: SecurityException) {
            // Ignored if permission not granted yet
        }
        awaitClose {
            contentResolver.unregisterContentObserver(observer)
        }
    }

    suspend fun loadAllMedia(favoriteKeys: Set<String>): List<MediaItem> = coroutineScope {
        val imagesDeferred = async(Dispatchers.IO) { queryImages(favoriteKeys, trashedOnly = false) }
        val videosDeferred = async(Dispatchers.IO) { queryVideos(favoriteKeys, trashedOnly = false) }
        (imagesDeferred.await() + videosDeferred.await())
            .sortedByDescending { it.effectiveTimestampMillis }
    }

    suspend fun loadTrashedMedia(favoriteKeys: Set<String>): List<MediaItem> = coroutineScope {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return@coroutineScope emptyList()
        val imagesDeferred = async(Dispatchers.IO) { queryImages(favoriteKeys, trashedOnly = true) }
        val videosDeferred = async(Dispatchers.IO) { queryVideos(favoriteKeys, trashedOnly = true) }
        (imagesDeferred.await() + videosDeferred.await())
            .sortedByDescending { it.effectiveTimestampMillis }
    }

    private fun queryImages(favoriteKeys: Set<String>, trashedOnly: Boolean): List<MediaItem> {
        val items = ArrayList<MediaItem>(256)
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Images.Media._ID)
            add(MediaStore.Images.Media.DISPLAY_NAME)
            add(MediaStore.Images.Media.MIME_TYPE)
            add(MediaStore.Images.Media.DATE_ADDED)
            add(MediaStore.Images.Media.DATE_TAKEN)
            add(MediaStore.Images.Media.SIZE)
            add(MediaStore.Images.Media.WIDTH)
            add(MediaStore.Images.Media.HEIGHT)
            add(MediaStore.Images.Media.BUCKET_ID)
            add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Images.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val cursor = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && trashedOnly) {
                val bundle = Bundle().apply {
                    putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
                    putStringArray(
                        ContentResolver.QUERY_ARG_SORT_COLUMNS,
                        arrayOf(MediaStore.Images.Media.DATE_ADDED)
                    )
                    putInt(
                        ContentResolver.QUERY_ARG_SORT_DIRECTION,
                        ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                    )
                }
                contentResolver.query(collection, projection, bundle, null)
            } else {
                contentResolver.query(
                    collection,
                    projection,
                    "${MediaStore.Images.Media.SIZE} > 0",
                    null,
                    "${MediaStore.Images.Media.DATE_ADDED} DESC"
                )
            }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

        cursor?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = c.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
            val mimeCol = c.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
            val dateAddedCol = c.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
            val dateTakenCol = c.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
            val sizeCol = c.getColumnIndex(MediaStore.Images.Media.SIZE)
            val widthCol = c.getColumnIndex(MediaStore.Images.Media.WIDTH)
            val heightCol = c.getColumnIndex(MediaStore.Images.Media.HEIGHT)
            val bucketIdCol = c.getColumnIndex(MediaStore.Images.Media.BUCKET_ID)
            val bucketNameCol = c.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            } else -1

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                if (size <= 0L) continue
                val displayName = if (nameCol >= 0) c.getString(nameCol) ?: "Photo" else "Photo"
                val mimeType = if (mimeCol >= 0) c.getString(mimeCol) ?: "image/jpeg" else "image/jpeg"
                val dateAdded = if (dateAddedCol >= 0) c.getLong(dateAddedCol) else 0L
                val dateTaken = if (dateTakenCol >= 0) c.getLong(dateTakenCol) else 0L
                val width = if (widthCol >= 0) c.getInt(widthCol) else 0
                val height = if (heightCol >= 0) c.getInt(heightCol) else 0
                val bucketId = if (bucketIdCol >= 0) c.getLong(bucketIdCol) else 0L
                val bucketName = (if (bucketNameCol >= 0) c.getString(bucketNameCol) else null)
                    ?.takeIf { it.isNotBlank() } ?: "Pictures"
                val relativePath = if (relPathCol >= 0) c.getString(relPathCol) ?: "" else ""

                val isGif = mimeType.equals("image/gif", ignoreCase = true) ||
                    displayName.endsWith(".gif", ignoreCase = true)
                val isScreenshot = bucketName.contains("screenshot", ignoreCase = true) ||
                    relativePath.contains("screenshot", ignoreCase = true)
                val mediaKey = "${MediaType.IMAGE.name}_$id"

                items.add(
                    MediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        displayName = displayName,
                        mimeType = mimeType,
                        mediaType = MediaType.IMAGE,
                        dateAddedSeconds = dateAdded,
                        dateTakenMillis = dateTaken,
                        durationMillis = 0L,
                        sizeBytes = size,
                        width = width,
                        height = height,
                        bucketId = bucketId,
                        bucketName = bucketName,
                        relativePath = relativePath,
                        isGif = isGif,
                        isScreenshot = isScreenshot,
                        isScreenRecording = false,
                        isFavorite = favoriteKeys.contains(mediaKey),
                        isTrashed = trashedOnly
                    )
                )
            }
        }
        return items
    }

    private fun queryVideos(favoriteKeys: Set<String>, trashedOnly: Boolean): List<MediaItem> {
        val items = ArrayList<MediaItem>(128)
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.DATE_TAKEN)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.BUCKET_ID)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val cursor = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && trashedOnly) {
                val bundle = Bundle().apply {
                    putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
                    putStringArray(
                        ContentResolver.QUERY_ARG_SORT_COLUMNS,
                        arrayOf(MediaStore.Video.Media.DATE_ADDED)
                    )
                    putInt(
                        ContentResolver.QUERY_ARG_SORT_DIRECTION,
                        ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                    )
                }
                contentResolver.query(collection, projection, bundle, null)
            } else {
                contentResolver.query(
                    collection,
                    projection,
                    "${MediaStore.Video.Media.SIZE} > 0",
                    null,
                    "${MediaStore.Video.Media.DATE_ADDED} DESC"
                )
            }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

        cursor?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = c.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
            val mimeCol = c.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
            val dateAddedCol = c.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
            val dateTakenCol = c.getColumnIndex(MediaStore.Video.Media.DATE_TAKEN)
            val durationCol = c.getColumnIndex(MediaStore.Video.Media.DURATION)
            val sizeCol = c.getColumnIndex(MediaStore.Video.Media.SIZE)
            val widthCol = c.getColumnIndex(MediaStore.Video.Media.WIDTH)
            val heightCol = c.getColumnIndex(MediaStore.Video.Media.HEIGHT)
            val bucketIdCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
            val bucketNameCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
            } else -1

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                if (size <= 0L) continue
                val displayName = if (nameCol >= 0) c.getString(nameCol) ?: "Video" else "Video"
                val mimeType = if (mimeCol >= 0) c.getString(mimeCol) ?: "video/mp4" else "video/mp4"
                val dateAdded = if (dateAddedCol >= 0) c.getLong(dateAddedCol) else 0L
                val dateTaken = if (dateTakenCol >= 0) c.getLong(dateTakenCol) else 0L
                val duration = if (durationCol >= 0) c.getLong(durationCol) else 0L
                val width = if (widthCol >= 0) c.getInt(widthCol) else 0
                val height = if (heightCol >= 0) c.getInt(heightCol) else 0
                val bucketId = if (bucketIdCol >= 0) c.getLong(bucketIdCol) else 0L
                val bucketName = (if (bucketNameCol >= 0) c.getString(bucketNameCol) else null)
                    ?.takeIf { it.isNotBlank() } ?: "Videos"
                val relativePath = if (relPathCol >= 0) c.getString(relPathCol) ?: "" else ""

                val lowerBucket = bucketName.lowercase()
                val lowerPath = relativePath.lowercase()
                val lowerName = displayName.lowercase()
                val isScreenRecording = (lowerBucket.contains("screen") && lowerBucket.contains("record")) ||
                    (lowerPath.contains("screen") && lowerPath.contains("record")) ||
                    lowerName.startsWith("screenrecording") ||
                    lowerName.startsWith("screen_recording")
                val mediaKey = "${MediaType.VIDEO.name}_$id"

                items.add(
                    MediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        displayName = displayName,
                        mimeType = mimeType,
                        mediaType = MediaType.VIDEO,
                        dateAddedSeconds = dateAdded,
                        dateTakenMillis = dateTaken,
                        durationMillis = duration,
                        sizeBytes = size,
                        width = width,
                        height = height,
                        bucketId = bucketId,
                        bucketName = bucketName,
                        relativePath = relativePath,
                        isGif = false,
                        isScreenshot = false,
                        isScreenRecording = isScreenRecording,
                        isFavorite = favoriteKeys.contains(mediaKey),
                        isTrashed = trashedOnly
                    )
                )
            }
        }
        return items
    }

    suspend fun toggleFavorite(mediaKey: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            galleryDao.removeFavorite(mediaKey)
        } else {
            galleryDao.addFavorite(FavoriteEntity(mediaKey = mediaKey))
        }
    }

    suspend fun setFavorites(mediaKeys: List<String>, favorite: Boolean) {
        if (mediaKeys.isEmpty()) return
        if (favorite) {
            mediaKeys.forEach { galleryDao.addFavorite(FavoriteEntity(mediaKey = it)) }
        } else {
            galleryDao.removeFavorites(mediaKeys)
        }
    }

    suspend fun createCustomAlbum(name: String, initialMediaKeys: List<String> = emptyList()): Long {
        val safeName = sanitizeSegment(name).ifBlank { "New Album" }
        val albumId = galleryDao.insertCustomAlbum(CustomAlbumEntity(name = safeName))
        initialMediaKeys.forEach { key ->
            galleryDao.insertAlbumEntry(CustomAlbumEntryEntity(albumId = albumId, mediaKey = key))
        }
        return albumId
    }

    suspend fun renameCustomAlbum(albumId: Long, newName: String) {
        val safeName = sanitizeSegment(newName).ifBlank { return }
        galleryDao.renameCustomAlbum(albumId, safeName)
    }

    suspend fun addMediaToCustomAlbum(albumId: Long, mediaKeys: List<String>) {
        mediaKeys.forEach { key ->
            galleryDao.insertAlbumEntry(CustomAlbumEntryEntity(albumId = albumId, mediaKey = key))
        }
    }

    suspend fun removeMediaFromCustomAlbum(albumId: Long, mediaKeys: List<String>) {
        if (mediaKeys.isEmpty()) return
        galleryDao.removeEntriesFromAlbum(albumId, mediaKeys)
    }

    suspend fun deleteCustomAlbum(albumId: Long) {
        galleryDao.deleteEntriesForAlbum(albumId)
        galleryDao.deleteCustomAlbum(albumId)
    }

    suspend fun copyMediaToAlbum(
        item: MediaItem,
        targetAlbumName: String,
        targetRelativePath: String = ""
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val safeAlbum = sanitizeSegment(targetAlbumName).ifBlank { "My Gallery" }
            val safeName = sanitizeFilename(item.displayName, if (item.mediaType == MediaType.VIDEO) "mp4" else "jpg")
            val resolvedRelativePath = resolveTargetRelativePath(
                albumFolder = safeAlbum,
                existingRelativePath = targetRelativePath,
                isVideo = item.mediaType == MediaType.VIDEO
            )
            copyUriToMediaStore(
                sourceUri = item.uri,
                displayName = safeName,
                mimeType = item.mimeType,
                isVideo = item.mediaType == MediaType.VIDEO,
                relativePath = resolvedRelativePath,
                legacyBaseDir = legacyDirForRelativePath(resolvedRelativePath, item.mediaType == MediaType.VIDEO),
                legacySubFolder = legacySubFolderForRelativePath(resolvedRelativePath, safeAlbum)
            )
        }
    }

    suspend fun hideToVault(item: MediaItem): Result<HideOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val safeFileName = "${UUID.randomUUID()}.lum"
            val destFile = resolveSafeVaultFile(safeFileName)
                ?: throw SecurityException("Invalid vault path")

            val plainSize = contentResolver.openInputStream(item.uri)?.use { input ->
                VaultEncryptionManager.encryptStreamToFile(
                    input = input,
                    destFile = destFile,
                    expectedPlainSize = item.sizeBytes
                )
            } ?: throw IllegalStateException("Unable to read media file")

            val vaultId = galleryDao.insertVaultItem(
                VaultItemEntity(
                    fileName = safeFileName,
                    originalDisplayName = sanitizeFilename(
                        item.displayName,
                        if (item.mediaType == MediaType.VIDEO) "mp4" else "jpg"
                    ),
                    mimeType = item.mimeType,
                    isVideo = item.mediaType == MediaType.VIDEO,
                    durationMillis = item.durationMillis,
                    sizeBytes = plainSize.coerceAtLeast(item.sizeBytes),
                    width = item.width,
                    height = item.height,
                    isEncrypted = true
                )
            )
            HideOutcome(vaultId = vaultId, filePath = destFile.absolutePath)
        }
    }

    suspend fun removeVaultRecordAndFile(vaultItemId: Long, filePath: String) = withContext(Dispatchers.IO) {
        galleryDao.deleteVaultItem(vaultItemId)
        runCatching {
            val file = File(filePath)
            if (file.canonicalPath.startsWith(vaultDir.canonicalPath) && file.exists()) {
                file.delete()
            }
        }
    }

    suspend fun unhideFromVault(vaultItem: VaultMediaItem): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = File(vaultItem.filePath)
            if (!sourceFile.canonicalPath.startsWith(vaultDir.canonicalPath) || !sourceFile.exists()) {
                throw IllegalStateException("Vault file not found")
            }
            val destUri = copyVaultFileToMediaStore(
                sourceFile = sourceFile,
                isEncrypted = vaultItem.isEncrypted,
                displayName = sanitizeFilename(
                    vaultItem.originalDisplayName,
                    if (vaultItem.isVideo) "mp4" else "jpg"
                ),
                mimeType = vaultItem.mimeType,
                isVideo = vaultItem.isVideo,
                albumFolder = "My Gallery Restored"
            )
            galleryDao.deleteVaultItem(vaultItem.id)
            sourceFile.delete()
            destUri
        }
    }

    suspend fun requestTrashMedia(uris: List<Uri>, trash: Boolean): DeleteOutcome = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext DeleteOutcome.Deleted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val pendingIntent = MediaStore.createTrashRequest(contentResolver, uris, trash)
            DeleteOutcome.RequiresConfirmation(pendingIntent.intentSender)
        } else {
            requestPermanentDelete(uris)
        }
    }

    suspend fun requestPermanentDelete(uris: List<Uri>): DeleteOutcome = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext DeleteOutcome.Deleted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val pendingIntent = MediaStore.createDeleteRequest(contentResolver, uris)
            DeleteOutcome.RequiresConfirmation(pendingIntent.intentSender)
        } else {
            try {
                var deletedCount = 0
                uris.forEach { uri ->
                    deletedCount += contentResolver.delete(uri, null, null)
                }
                if (deletedCount > 0) DeleteOutcome.Deleted
                else DeleteOutcome.Failed("Unable to delete selected item")
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                    DeleteOutcome.RequiresConfirmation(e.userAction.actionIntent.intentSender)
                } else {
                    DeleteOutcome.Failed(e.message ?: "Permission required to delete")
                }
            }
        }
    }

    fun buildShareIntent(items: List<MediaItem>): Intent? {
        if (items.isEmpty()) return null
        val uris = ArrayList(items.map { it.uri })
        val hasVideo = items.any { it.mediaType == MediaType.VIDEO }
        val hasImage = items.any { it.mediaType == MediaType.IMAGE }
        val mime = when {
            hasVideo && hasImage -> "*/*"
            hasVideo -> "video/*"
            else -> "image/*"
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().mimeType.ifBlank { mime }
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        return Intent.createChooser(intent, "Share media")
    }

    fun buildWallpaperIntent(uri: Uri): Intent {
        return try {
            WallpaperManager.getInstance(context).getCropAndSetWallpaperIntent(uri)
        } catch (_: Exception) {
            Intent(Intent.ACTION_ATTACH_DATA).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                setDataAndType(uri, "image/*")
                putExtra("mimeType", "image/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    private fun resolveTargetRelativePath(
        albumFolder: String,
        existingRelativePath: String,
        isVideo: Boolean
    ): String {
        val trimmed = existingRelativePath.trim().trimEnd('/')
        if (trimmed.isNotEmpty()) {
            // Ensure path is valid for MediaStore Images/Video top-level directories
            val root = trimmed.substringBefore('/')
            val validRoots = if (isVideo) {
                setOf(Environment.DIRECTORY_MOVIES, Environment.DIRECTORY_DCIM, Environment.DIRECTORY_DOWNLOADS)
            } else {
                setOf(Environment.DIRECTORY_PICTURES, Environment.DIRECTORY_DCIM, Environment.DIRECTORY_DOWNLOADS)
            }
            if (root in validRoots) return trimmed
        }
        return when {
            albumFolder.equals("Camera", ignoreCase = true) -> "${Environment.DIRECTORY_DCIM}/Camera"
            albumFolder.equals("Download", ignoreCase = true) ||
                albumFolder.equals("Downloads", ignoreCase = true) -> Environment.DIRECTORY_DOWNLOADS
            albumFolder.equals("Screenshots", ignoreCase = true) ->
                if (isVideo) "${Environment.DIRECTORY_MOVIES}/Screenshots" else "${Environment.DIRECTORY_PICTURES}/Screenshots"
            isVideo -> "${Environment.DIRECTORY_MOVIES}/$albumFolder"
            else -> "${Environment.DIRECTORY_PICTURES}/$albumFolder"
        }
    }

    private fun legacyDirForRelativePath(relativePath: String, isVideo: Boolean): String {
        val root = relativePath.substringBefore('/')
        return when (root) {
            Environment.DIRECTORY_DCIM -> Environment.DIRECTORY_DCIM
            Environment.DIRECTORY_DOWNLOADS -> Environment.DIRECTORY_DOWNLOADS
            Environment.DIRECTORY_MOVIES -> Environment.DIRECTORY_MOVIES
            Environment.DIRECTORY_PICTURES -> Environment.DIRECTORY_PICTURES
            else -> if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        }
    }

    private fun legacySubFolderForRelativePath(relativePath: String, fallback: String): String {
        val after = relativePath.substringAfter('/', "")
        return after.ifBlank { fallback }
    }

    @Suppress("DEPRECATION")
    private fun copyUriToMediaStore(
        sourceUri: Uri,
        displayName: String,
        mimeType: String,
        isVideo: Boolean,
        relativePath: String,
        legacyBaseDir: String,
        legacySubFolder: String
    ): Uri {
        val collection = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val destUri = contentResolver.insert(collection, values)
                ?: throw IllegalStateException("Failed to create MediaStore entry")
            try {
                contentResolver.openInputStream(sourceUri)?.use { input ->
                    contentResolver.openOutputStream(destUri)?.use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    } ?: throw IllegalStateException("Unable to open destination stream")
                } ?: throw IllegalStateException("Unable to read source media")

                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                contentResolver.update(destUri, doneValues, null, null)
                return destUri
            } catch (e: Exception) {
                contentResolver.delete(destUri, null, null)
                throw e
            }
        } else {
            val rootDir = Environment.getExternalStoragePublicDirectory(legacyBaseDir)
            val targetDir = if (legacySubFolder == legacyBaseDir) rootDir else File(rootDir, legacySubFolder)
            if (!targetDir.exists()) targetDir.mkdirs()
            val destFile = uniqueLegacyFile(targetDir, displayName)
            contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: throw IllegalStateException("Unable to read source media")
            MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf(mimeType), null)
            return Uri.fromFile(destFile)
        }
    }

    @Suppress("DEPRECATION")
    private fun copyVaultFileToMediaStore(
        sourceFile: File,
        isEncrypted: Boolean,
        displayName: String,
        mimeType: String,
        isVideo: Boolean,
        albumFolder: String
    ): Uri {
        val collection = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val baseDir = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$baseDir/$albumFolder")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val destUri = contentResolver.insert(collection, values)
                ?: throw IllegalStateException("Failed to create MediaStore entry")
            try {
                contentResolver.openOutputStream(destUri)?.use { output ->
                    VaultEncryptionManager.decryptFileToStream(sourceFile, output, isEncrypted)
                } ?: throw IllegalStateException("Unable to open destination stream")
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                contentResolver.update(destUri, doneValues, null, null)
                return destUri
            } catch (e: Exception) {
                contentResolver.delete(destUri, null, null)
                throw e
            }
        } else {
            val rootDir = Environment.getExternalStoragePublicDirectory(baseDir)
            val targetDir = File(rootDir, albumFolder).apply { if (!exists()) mkdirs() }
            val destFile = uniqueLegacyFile(targetDir, displayName)
            destFile.outputStream().use { output ->
                VaultEncryptionManager.decryptFileToStream(sourceFile, output, isEncrypted)
            }
            MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf(mimeType), null)
            return Uri.fromFile(destFile)
        }
    }

    private fun uniqueLegacyFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var index = 1
        while (candidate.exists()) {
            val nextName = if (ext.isNotEmpty()) "${base}_$index.$ext" else "${base}_$index"
            candidate = File(dir, nextName)
            index++
        }
        return candidate
    }

    private fun resolveSafeVaultFile(fileName: String): File? {
        val cleanName = fileName.substringAfterLast('/').substringAfterLast('\\')
        if (cleanName.isBlank() || cleanName.contains("..")) return null
        val file = File(vaultDir, cleanName)
        return if (file.canonicalPath.startsWith(vaultDir.canonicalPath)) file else null
    }

    private fun sanitizeSegment(input: String): String {
        return input.replace(Regex("[^a-zA-Z0-9 _-]"), "").trim().take(40)
    }

    private fun sanitizeFilename(input: String, fallbackExt: String): String {
        val clean = input.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
            .trim()
        return if (clean.isBlank()) "MyGallery_${System.currentTimeMillis()}.$fallbackExt" else clean.take(100)
    }
}
