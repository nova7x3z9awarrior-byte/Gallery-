package com.example.data.local

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import coil.ImageLoader
import coil.decode.DataSource as CoilDataSource
import coil.decode.ImageSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import okio.Buffer
import java.io.File
import java.io.IOException

@OptIn(UnstableApi::class)
class EncryptedVaultDataSource(
    private val file: File
) : BaseDataSource(/* isNetwork = */ false) {

    class Factory(private val file: File) : DataSource.Factory {
        override fun createDataSource(): DataSource = EncryptedVaultDataSource(file)
    }

    private var decryptor: VaultEncryptionManager.RandomAccessDecryptor? = null
    private var currentUri: Uri? = null
    private var readPosition: Long = 0L
    private var bytesRemaining: Long = 0L
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        currentUri = dataSpec.uri
        transferInitializing(dataSpec)

        val localDecryptor = try {
            VaultEncryptionManager.RandomAccessDecryptor(file)
        } catch (e: Exception) {
            throw IOException("Failed to open encrypted vault media", e)
        }
        decryptor = localDecryptor

        val totalLen = localDecryptor.plainLength
        readPosition = dataSpec.position
        if (readPosition > totalLen) {
            throw IOException("Seek position beyond EOF")
        }

        bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            dataSpec.length
        } else {
            totalLen - readPosition
        }

        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val d = decryptor ?: return C.RESULT_END_OF_INPUT
        val toRead = minOf(length.toLong(), bytesRemaining).toInt()
        val read = try {
            d.readAt(readPosition, buffer, offset, toRead)
        } catch (e: Exception) {
            throw IOException("Failed to decrypt vault chunk", e)
        }
        if (read <= 0) return C.RESULT_END_OF_INPUT

        readPosition += read
        bytesRemaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = currentUri

    override fun close() {
        currentUri = null
        try {
            decryptor?.close()
        } finally {
            decryptor = null
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }
}

class VaultMediaDataSource(file: File) : MediaDataSource() {
    private val decryptor = VaultEncryptionManager.RandomAccessDecryptor(file)

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position >= decryptor.plainLength) return -1
        return decryptor.readAt(position, buffer, offset, size)
    }

    override fun getSize(): Long = decryptor.plainLength

    override fun close() {
        decryptor.close()
    }
}

data class EncryptedVaultImageModel(
    val file: File,
    val isEncrypted: Boolean,
    val isVideo: Boolean,
    val mimeType: String
)

class VaultImageFetcher(
    private val model: EncryptedVaultImageModel,
    private val options: Options
) : Fetcher {

    class Factory : Fetcher.Factory<EncryptedVaultImageModel> {
        override fun create(
            data: EncryptedVaultImageModel,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = VaultImageFetcher(data, options)
    }

    override suspend fun fetch(): FetchResult {
        if (model.isVideo) {
            val retriever = MediaMetadataRetriever()
            var bitmap: Bitmap? = null
            try {
                if (model.isEncrypted) {
                    retriever.setDataSource(VaultMediaDataSource(model.file))
                } else {
                    retriever.setDataSource(model.file.absolutePath)
                }
                bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        0L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        480,
                        480
                    )
                } else {
                    retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
            } finally {
                runCatching { retriever.release() }
            }

            if (bitmap != null) {
                return DrawableResult(
                    drawable = BitmapDrawable(options.context.resources, bitmap),
                    isSampled = true,
                    dataSource = CoilDataSource.DISK
                )
            }
            throw IOException("Could not extract encrypted video frame")
        }

        val bytes = VaultEncryptionManager.decryptFileToBytes(
            sourceFile = model.file,
            isEncrypted = model.isEncrypted
        )
        val buffer = Buffer().write(bytes)
        return SourceResult(
            source = ImageSource(buffer, options.context),
            mimeType = model.mimeType.takeIf { it.isNotBlank() },
            dataSource = CoilDataSource.DISK
        )
    }
}
