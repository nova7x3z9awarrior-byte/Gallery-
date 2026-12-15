package com.example.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Chunked AES-256-GCM encryption for Private Vault files backed by AndroidKeyStore.
 * Supports O(1) random-access chunk decryption so videos can stream/seek without
 * ever writing unencrypted bytes to disk.
 *
 * File format (per chunk):
 * [4 bytes MAGIC "LUMV"] [4 bytes version=1] [4 bytes chunkPlainSize] [8 bytes totalPlainSize]
 * followed by repeated chunks:
 * [12 bytes GCM IV] [4 bytes cipherLen] [cipherLen bytes ciphertext+GCM tag]
 */
object VaultEncryptionManager {
    private const val KEY_ALIAS = "lumina_vault_aes_master_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val MAGIC = 0x4C554D56 // "LUMV"
    private const val FORMAT_VERSION = 1
    private const val DEFAULT_CHUNK_SIZE = 256 * 1024 // 256 KB
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val GCM_TAG_BYTES = 16
    private const val HEADER_SIZE = 20

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun encryptStreamToFile(
        input: InputStream,
        destFile: File,
        expectedPlainSize: Long = 0L,
        secretKeyProvider: () -> SecretKey = ::getOrCreateKey
    ): Long {
        val key = secretKeyProvider()
        val tempFile = File(destFile.parentFile, "${destFile.name}.tmp")
        var totalPlain = 0L

        try {
            RandomAccessFile(tempFile, "rw").use { raf ->
                raf.setLength(0L)
                // Reserve 20-byte header
                raf.write(ByteArray(HEADER_SIZE))

                val buffer = ByteArray(DEFAULT_CHUNK_SIZE)
                while (true) {
                    val read = readFullyChunk(input, buffer)
                    if (read <= 0) break
                    totalPlain += read

                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.ENCRYPT_MODE, key)
                    val iv = cipher.iv
                    val encrypted = cipher.doFinal(buffer, 0, read)

                    val frameHeader = ByteBuffer.allocate(GCM_IV_LEN + 4)
                    frameHeader.put(iv, 0, GCM_IV_LEN)
                    frameHeader.putInt(encrypted.size)
                    raf.write(frameHeader.array())
                    raf.write(encrypted)
                }

                // Write final header with exact plaintext byte length
                raf.seek(0L)
                val header = ByteBuffer.allocate(HEADER_SIZE)
                header.putInt(MAGIC)
                header.putInt(FORMAT_VERSION)
                header.putInt(DEFAULT_CHUNK_SIZE)
                header.putLong(totalPlain.coerceAtLeast(if (totalPlain == 0L) expectedPlainSize else totalPlain))
                raf.write(header.array())
            }

            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }
            return totalPlain
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    fun decryptFileToStream(
        sourceFile: File,
        output: OutputStream,
        isEncrypted: Boolean = true,
        secretKeyProvider: () -> SecretKey = ::getOrCreateKey
    ) {
        if (!isEncrypted) {
            sourceFile.inputStream().use { it.copyTo(output, 32 * 1024) }
            return
        }

        val key = secretKeyProvider()
        RandomAccessFile(sourceFile, "r").use { raf ->
            val header = readFileHeader(raf)
            if (header == null) {
                // Legacy unencrypted fallback
                raf.seek(0L)
                val buf = ByteArray(32 * 1024)
                while (true) {
                    val n = raf.read(buf)
                    if (n <= 0) break
                    output.write(buf, 0, n)
                }
                return
            }

            var remaining = header.totalPlainSize
            while (remaining > 0L) {
                val iv = ByteArray(GCM_IV_LEN)
                raf.readFully(iv)
                val cipherLen = raf.readInt()
                val cipherBytes = ByteArray(cipherLen)
                raf.readFully(cipherBytes)

                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                val plain = cipher.doFinal(cipherBytes)
                output.write(plain)
                remaining -= plain.size
            }
        }
    }

    fun decryptFileToBytes(
        sourceFile: File,
        isEncrypted: Boolean = true,
        secretKeyProvider: () -> SecretKey = ::getOrCreateKey
    ): ByteArray {
        val baos = ByteArrayOutputStream(sourceFile.length().toInt().coerceIn(4096, 16 * 1024 * 1024))
        decryptFileToStream(sourceFile, baos, isEncrypted, secretKeyProvider)
        return baos.toByteArray()
    }

    internal data class VaultFileHeader(
        val chunkPlainSize: Int,
        val totalPlainSize: Long
    )

    internal fun readFileHeader(raf: RandomAccessFile): VaultFileHeader? {
        if (raf.length() < HEADER_SIZE) return null
        raf.seek(0L)
        val bytes = ByteArray(HEADER_SIZE)
        raf.readFully(bytes)
        val buf = ByteBuffer.wrap(bytes)
        val magic = buf.int
        val version = buf.int
        val chunkSize = buf.int
        val totalPlain = buf.long
        if (magic != MAGIC || version != FORMAT_VERSION || chunkSize <= 0 || totalPlain < 0L) {
            return null
        }
        return VaultFileHeader(chunkSize, totalPlain)
    }

    internal class RandomAccessDecryptor(
        private val file: File,
        private val secretKeyProvider: () -> SecretKey = ::getOrCreateKey
    ) : AutoCloseable {
        private val raf = RandomAccessFile(file, "r")
        private val header: VaultFileHeader? = readFileHeader(raf)
        private val key: SecretKey? = if (header != null) secretKeyProvider() else null

        val isEncryptedFormat: Boolean = header != null
        val plainLength: Long = header?.totalPlainSize ?: raf.length()
        private val chunkPlainSize: Int = header?.chunkPlainSize ?: DEFAULT_CHUNK_SIZE
        private val encryptedChunkStride: Long =
            (GCM_IV_LEN + 4 + chunkPlainSize + GCM_TAG_BYTES).toLong()

        private var cachedChunkIndex: Long = -1L
        private var cachedChunkData: ByteArray = ByteArray(0)

        fun readAt(position: Long, dest: ByteArray, offset: Int, length: Int): Int {
            if (position >= plainLength || length <= 0) return -1
            if (!isEncryptedFormat) {
                raf.seek(position)
                return raf.read(dest, offset, length)
            }

            val chunkIdx = position / chunkPlainSize
            if (chunkIdx != cachedChunkIndex) {
                val fileOffset = HEADER_SIZE + chunkIdx * encryptedChunkStride
                raf.seek(fileOffset)
                val iv = ByteArray(GCM_IV_LEN)
                raf.readFully(iv)
                val cipherLen = raf.readInt()
                val cipherBytes = ByteArray(cipherLen)
                raf.readFully(cipherBytes)

                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                cachedChunkData = cipher.doFinal(cipherBytes)
                cachedChunkIndex = chunkIdx
            }

            val inChunkOffset = (position % chunkPlainSize).toInt()
            val available = (cachedChunkData.size - inChunkOffset).coerceAtMost(length)
            if (available <= 0) return -1
            System.arraycopy(cachedChunkData, inChunkOffset, dest, offset, available)
            return available
        }

        override fun close() {
            cachedChunkData = ByteArray(0)
            raf.close()
        }
    }

    private fun readFullyChunk(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val count = input.read(buffer, total, buffer.size - total)
            if (count == -1) break
            total += count
        }
        return total
    }
}
