package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.VaultSecurityManager
import com.example.ui.util.FormatUtils
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("My Gallery", appName)
    }

    @Test
    fun `format duration formats mm ss and hh mm ss`() {
        assertEquals("00:45", FormatUtils.formatDuration(45_000L))
        assertEquals("02:05", FormatUtils.formatDuration(125_000L))
        assertEquals("1:01:05", FormatUtils.formatDuration(3_665_000L))
    }

    @Test
    fun `vault pin hashes and enforces lockout`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = VaultSecurityManager(context)
        assertTrue(manager.setupPin("4829"))

        val ok = manager.verifyPin("4829")
        assertTrue(ok is VaultSecurityManager.PinVerifyResult.Success)

        repeat(4) { idx ->
            val bad = manager.verifyPin("0000")
            assertTrue(bad is VaultSecurityManager.PinVerifyResult.Invalid)
            assertEquals(4 - idx, (bad as VaultSecurityManager.PinVerifyResult.Invalid).remainingAttempts)
        }
        val locked = manager.verifyPin("0000")
        assertTrue(locked is VaultSecurityManager.PinVerifyResult.LockedOut)
    }
}
