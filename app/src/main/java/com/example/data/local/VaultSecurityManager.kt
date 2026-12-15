package com.example.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.luminaPrefs: DataStore<Preferences> by preferencesDataStore(name = "lumina_prefs")

class VaultSecurityManager(private val context: Context) {

    private object Keys {
        val PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val FAILED_ATTEMPTS = intPreferencesKey("vault_failed_attempts")
        val LOCKOUT_UNTIL = longPreferencesKey("vault_lockout_until")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("vault_biometric_enabled")
    }

    val isPinConfigured: Flow<Boolean> = context.luminaPrefs.data.map { prefs ->
        !prefs[Keys.PIN_HASH].isNullOrEmpty() && !prefs[Keys.PIN_SALT].isNullOrEmpty()
    }

    val gridColumns: Flow<Int> = context.luminaPrefs.data.map { prefs ->
        (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(3, 5)
    }

    val lockoutUntilMillis: Flow<Long> = context.luminaPrefs.data.map { prefs ->
        prefs[Keys.LOCKOUT_UNTIL] ?: 0L
    }

    val isBiometricEnabled: Flow<Boolean> = context.luminaPrefs.data.map { prefs ->
        prefs[Keys.BIOMETRIC_ENABLED] ?: true
    }

    suspend fun setGridColumns(columns: Int) {
        context.luminaPrefs.edit { prefs ->
            prefs[Keys.GRID_COLUMNS] = columns.coerceIn(3, 5)
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.luminaPrefs.edit { prefs ->
            prefs[Keys.BIOMETRIC_ENABLED] = enabled
        }
    }

    suspend fun setupPin(pin: String): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hashPin(pin, salt)
        context.luminaPrefs.edit { prefs ->
            prefs[Keys.PIN_SALT] = Base64.encodeToString(salt, Base64.NO_WRAP)
            prefs[Keys.PIN_HASH] = Base64.encodeToString(hash, Base64.NO_WRAP)
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
        return true
    }

    suspend fun changePin(currentPin: String, newPin: String): PinVerifyResult {
        val verification = verifyPin(currentPin)
        if (verification != PinVerifyResult.Success) return verification
        setupPin(newPin)
        return PinVerifyResult.Success
    }

    suspend fun resetPinAfterDeviceAuth(newPin: String): Boolean {
        return setupPin(newPin)
    }

    sealed interface PinVerifyResult {
        data object Success : PinVerifyResult
        data class Invalid(val remainingAttempts: Int) : PinVerifyResult
        data class LockedOut(val remainingSeconds: Long) : PinVerifyResult
    }

    suspend fun verifyPin(pin: String): PinVerifyResult {
        val prefs = context.luminaPrefs.data.first()
        val now = System.currentTimeMillis()
        val lockoutUntil = prefs[Keys.LOCKOUT_UNTIL] ?: 0L
        if (lockoutUntil > now) {
            val remainingSec = ((lockoutUntil - now + 999L) / 1000L).coerceAtLeast(1L)
            return PinVerifyResult.LockedOut(remainingSec)
        }

        val saltB64 = prefs[Keys.PIN_SALT] ?: return PinVerifyResult.Invalid(5)
        val expectedHashB64 = prefs[Keys.PIN_HASH] ?: return PinVerifyResult.Invalid(5)

        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expectedHash = Base64.decode(expectedHashB64, Base64.NO_WRAP)
        val candidateHash = hashPin(pin, salt)

        return if (MessageDigest.isEqual(expectedHash, candidateHash)) {
            context.luminaPrefs.edit { editPrefs ->
                editPrefs[Keys.FAILED_ATTEMPTS] = 0
                editPrefs[Keys.LOCKOUT_UNTIL] = 0L
            }
            PinVerifyResult.Success
        } else {
            val attempts = (prefs[Keys.FAILED_ATTEMPTS] ?: 0) + 1
            if (attempts >= 5) {
                val lockUntil = now + 30_000L
                context.luminaPrefs.edit { editPrefs ->
                    editPrefs[Keys.FAILED_ATTEMPTS] = 0
                    editPrefs[Keys.LOCKOUT_UNTIL] = lockUntil
                }
                PinVerifyResult.LockedOut(30L)
            } else {
                context.luminaPrefs.edit { editPrefs ->
                    editPrefs[Keys.FAILED_ATTEMPTS] = attempts
                }
                PinVerifyResult.Invalid(5 - attempts)
            }
        }
    }

    private fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(pin.toByteArray(Charsets.UTF_8))
        var result = digest.digest()
        repeat(1000) {
            digest.reset()
            digest.update(salt)
            result = digest.digest(result)
        }
        return result
    }
}
