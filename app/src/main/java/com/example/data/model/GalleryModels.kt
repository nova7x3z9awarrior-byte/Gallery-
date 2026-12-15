package com.example.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable

enum class MediaType {
    IMAGE,
    VIDEO
}

enum class MediaFilter {
    PHOTOS,
    VIDEOS,
    ALL
}

enum class MainTab {
    PHOTOS,
    ALBUMS,
    MEMORIES
}

enum class MediaTypeCategory {
    VIDEOS,
    SCREENSHOTS,
    SCREEN_RECORDINGS,
    GIF,
    FAVORITES
}

@Immutable
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val dateAddedSeconds: Long,
    val dateTakenMillis: Long,
    val durationMillis: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val bucketId: Long,
    val bucketName: String,
    val relativePath: String,
    val isGif: Boolean,
    val isScreenshot: Boolean,
    val isScreenRecording: Boolean,
    val isFavorite: Boolean = false,
    val isTrashed: Boolean = false
) {
    val mediaKey: String
        get() = "${mediaType.name}_$id"

    val effectiveTimestampMillis: Long
        get() = if (dateTakenMillis > 0L) dateTakenMillis else dateAddedSeconds * 1000L
}

@Immutable
data class DateSection(
    val title: String,
    val items: List<MediaItem>
)

@Immutable
data class AlbumItem(
    val id: String,
    val name: String,
    val coverUri: Uri?,
    val itemCount: Int,
    val isCustom: Boolean = false,
    val customAlbumId: Long? = null,
    val bucketId: Long? = null,
    val relativePath: String = ""
)

sealed interface AlbumDestination {
    data class Folder(val name: String, val relativePath: String = "") : AlbumDestination
    data class Custom(val albumId: Long, val name: String) : AlbumDestination
}

@Immutable
data class MediaTypeCounts(
    val videos: Int = 0,
    val screenshots: Int = 0,
    val screenRecordings: Int = 0,
    val gifs: Int = 0,
    val favorites: Int = 0
)

@Immutable
data class MemoryHighlight(
    val id: String,
    val title: String,
    val subtitle: String,
    val coverUri: Uri,
    val items: List<MediaItem>
)

@Immutable
data class VaultMediaItem(
    val id: Long,
    val filePath: String,
    val originalDisplayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val durationMillis: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val hiddenAt: Long,
    val isEncrypted: Boolean = true
)
