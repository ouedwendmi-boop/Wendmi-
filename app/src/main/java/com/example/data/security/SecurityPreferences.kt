package com.example.data.security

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
import com.example.data.model.SpaceType
import com.example.data.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.wendmiPrefs: DataStore<Preferences> by preferencesDataStore(name = "wendmi_security_prefs")

data class AppPreferences(
    val hasPinConfigured: Boolean = false,
    val biometricEnabled: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val defaultSpace: SpaceType = SpaceType.PROFESSIONAL,
    val hideBalance: Boolean = false,
    val failedAttempts: Int = 0,
    val lockoutUntilMs: Long = 0L,
)

class SecurityPreferences(private val context: Context) {
    private object Keys {
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_ALGO = stringPreferencesKey("pin_algo")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val THEME_PREF = stringPreferencesKey("theme_pref")
        val DEFAULT_SPACE = stringPreferencesKey("default_space")
        val HIDE_BALANCE = booleanPreferencesKey("hide_balance")
        val FAILED_ATTEMPTS = intPreferencesKey("failed_attempts")
        val LOCKOUT_UNTIL_MS = longPreferencesKey("lockout_until_ms")
    }

    val preferencesFlow: Flow<AppPreferences> = context.wendmiPrefs.data.map { prefs ->
        AppPreferences(
            hasPinConfigured = !prefs[Keys.PIN_HASH].isNullOrEmpty() && !prefs[Keys.PIN_SALT].isNullOrEmpty(),
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            themePreference = ThemePreference.entries.find { it.name == prefs[Keys.THEME_PREF] }
                ?: ThemePreference.SYSTEM,
            defaultSpace = SpaceType.entries.find { it.name == prefs[Keys.DEFAULT_SPACE] }
                ?: SpaceType.PROFESSIONAL,
            hideBalance = prefs[Keys.HIDE_BALANCE] ?: false,
            failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockoutUntilMs = prefs[Keys.LOCKOUT_UNTIL_MS] ?: 0L,
        )
    }

    suspend fun hasPinConfigured(): Boolean {
        val prefs = context.wendmiPrefs.data.first()
        return !prefs[Keys.PIN_HASH].isNullOrEmpty() && !prefs[Keys.PIN_SALT].isNullOrEmpty()
    }

    suspend fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val (algo, hash) = deriveHash(pin, salt)
        context.wendmiPrefs.edit { prefs ->
            prefs[Keys.PIN_SALT] = Base64.encodeToString(salt, Base64.NO_WRAP)
            prefs[Keys.PIN_HASH] = Base64.encodeToString(hash, Base64.NO_WRAP)
            prefs[Keys.PIN_ALGO] = algo
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun verifyPin(pin: String): PinVerifyResult {
        val prefs = context.wendmiPrefs.data.first()
        val now = System.currentTimeMillis()
        val lockoutUntil = prefs[Keys.LOCKOUT_UNTIL_MS] ?: 0L
        if (lockoutUntil > now) {
            val remainingSec = ((lockoutUntil - now) / 1000L).coerceAtLeast(1L)
            return PinVerifyResult.LockedOut(remainingSec)
        }

        val saltStr = prefs[Keys.PIN_SALT] ?: return PinVerifyResult.NotConfigured
        val hashStr = prefs[Keys.PIN_HASH] ?: return PinVerifyResult.NotConfigured
        val algo = prefs[Keys.PIN_ALGO] ?: ALGO_PBKDF2_SHA256

        val salt = Base64.decode(saltStr, Base64.NO_WRAP)
        val expected = Base64.decode(hashStr, Base64.NO_WRAP)
        val actual = deriveHashWithAlgo(pin, salt, algo)

        return if (MessageDigest.isEqual(expected, actual)) {
            context.wendmiPrefs.edit { mutable ->
                mutable[Keys.FAILED_ATTEMPTS] = 0
                mutable[Keys.LOCKOUT_UNTIL_MS] = 0L
            }
            PinVerifyResult.Success
        } else {
            val newAttempts = (prefs[Keys.FAILED_ATTEMPTS] ?: 0) + 1
            val shouldLock = newAttempts >= MAX_ATTEMPTS
            val nextLockout = if (shouldLock) now + LOCKOUT_DURATION_MS else 0L
            context.wendmiPrefs.edit { mutable ->
                mutable[Keys.FAILED_ATTEMPTS] = if (shouldLock) 0 else newAttempts
                mutable[Keys.LOCKOUT_UNTIL_MS] = nextLockout
            }
            if (shouldLock) {
                PinVerifyResult.LockedOut(LOCKOUT_DURATION_MS / 1000L)
            } else {
                PinVerifyResult.Invalid(MAX_ATTEMPTS - newAttempts)
            }
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.wendmiPrefs.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.wendmiPrefs.edit { it[Keys.THEME_PREF] = theme.name }
    }

    suspend fun setDefaultSpace(space: SpaceType) {
        context.wendmiPrefs.edit { it[Keys.DEFAULT_SPACE] = space.name }
    }

    suspend fun setHideBalance(hidden: Boolean) {
        context.wendmiPrefs.edit { it[Keys.HIDE_BALANCE] = hidden }
    }

    private fun deriveHash(pin: String, salt: ByteArray): Pair<String, ByteArray> {
        return try {
            ALGO_PBKDF2_SHA256 to deriveHashWithAlgo(pin, salt, ALGO_PBKDF2_SHA256)
        } catch (_: Exception) {
            ALGO_PBKDF2_SHA1 to deriveHashWithAlgo(pin, salt, ALGO_PBKDF2_SHA1)
        }
    }

    private fun deriveHashWithAlgo(pin: String, salt: ByteArray, algo: String): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        return try {
            SecretKeyFactory.getInstance(algo).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        private const val ALGO_PBKDF2_SHA256 = "PBKDF2WithHmacSHA256"
        private const val ALGO_PBKDF2_SHA1 = "PBKDF2WithHmacSHA1"
        private const val PBKDF2_ITERATIONS = 60_000
        private const val MAX_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 30_000L
    }
}

sealed interface PinVerifyResult {
    data object Success : PinVerifyResult
    data object NotConfigured : PinVerifyResult
    data class Invalid(val remainingAttempts: Int) : PinVerifyResult
    data class LockedOut(val secondsRemaining: Long) : PinVerifyResult
}
