package com.example

import com.example.data.editor.ImageEditorProcessor
import com.example.data.local.VaultEncryptionManager
import com.example.ui.util.FormatUtils
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.crypto.KeyGenerator

class ExampleUnitTest {
    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("00:45", FormatUtils.formatDuration(45_000L))
        assertEquals("02:05", FormatUtils.formatDuration(125_000L))
        assertEquals("1:01:05", FormatUtils.formatDuration(3_665_000L))
    }

    @Test
    fun formatFileSize_formatsBytesToGb() {
        assertEquals("0 B", FormatUtils.formatFileSize(0L))
        assertEquals("1.0 KB", FormatUtils.formatFileSize(1024L))
        assertEquals("2.5 MB", FormatUtils.formatFileSize((2.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun computeCenteredCropRect_centersAspectCorrectly() {
        val rect = ImageEditorProcessor.computeCenteredCropRect(1600, 900, 1f)
        assertTrue(rect.left > 0.2f && rect.right < 0.8f)
        assertEquals(0f, rect.top, 0.001f)
        assertEquals(1f, rect.bottom, 0.001f)
    }

    @Test
    fun vaultEncryption_roundTripAndRandomAccessSeek() {
        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        val key = keyGen.generateKey()

        // Payload spanning > 2 chunks (> 512 KB) to verify multi-chunk seeking
        val payload = ByteArray(600_000) { idx -> (idx % 251).toByte() }
        val tempFile = File.createTempFile("vault_test_", ".lum")
        try {
            VaultEncryptionManager.encryptStreamToFile(
                input = ByteArrayInputStream(payload),
                destFile = tempFile,
                expectedPlainSize = payload.size.toLong(),
                secretKeyProvider = { key }
            )

            val fullOut = ByteArrayOutputStream()
            VaultEncryptionManager.decryptFileToStream(
                sourceFile = tempFile,
                output = fullOut,
                isEncrypted = true,
                secretKeyProvider = { key }
            )
            assertArrayEquals(payload, fullOut.toByteArray())

            VaultEncryptionManager.RandomAccessDecryptor(tempFile, secretKeyProvider = { key }).use { dec ->
                assertEquals(payload.size.toLong(), dec.plainLength)
                val slice = ByteArray(1024)
                val read = dec.readAt(300_000L, slice, 0, slice.size)
                assertEquals(1024, read)
                assertArrayEquals(payload.copyOfRange(300_000, 301_024), slice)
            }
        } finally {
            tempFile.delete()
        }
    }
}
