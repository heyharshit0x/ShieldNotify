package com.shieldnotify.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Outcome of a PIN check. Deliberately explicit so callers can never treat an
 * unknown state as "unlocked".
 */
sealed interface PinVerification {
    data object Success : PinVerification
    data object NotSet : PinVerification
    data class Wrong(val attemptsLeft: Int) : PinVerification
    data class LockedOut(val remainingMillis: Long) : PinVerification
}

/**
 * Owns the ShieldNotify app PIN: an independent secret that replaces the
 * device credential. Only a salted PBKDF2-HMAC-SHA256 hash is ever stored.
 */
@Singleton
class PinManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        const val PIN_LENGTH = 4
        const val MAX_ATTEMPTS = 5
        private const val LOCKOUT_MILLIS = 30_000L
        private const val ITERATIONS = 120_000
        private const val KEY_BITS = 256
        private const val SALT_BYTES = 16

        private val PIN_HASH = stringPreferencesKey("app_pin_hash")
        private val PIN_SALT = stringPreferencesKey("app_pin_salt")
        private val FAILED_ATTEMPTS = intPreferencesKey("app_pin_failed_attempts")
        private val LOCKOUT_UNTIL = longPreferencesKey("app_pin_lockout_until")
    }

    val isPinSet: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[PIN_HASH] != null }

    suspend fun hasPin(): Boolean = context.dataStore.data.first()[PIN_HASH] != null

    suspend fun lockoutRemainingMillis(): Long {
        val until = context.dataStore.data.first()[LOCKOUT_UNTIL] ?: 0L
        return (until - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    /** Stores a new PIN. Returns false only if the platform crypto is unavailable. */
    suspend fun setPin(pin: String): Boolean {
        require(pin.length == PIN_LENGTH && pin.all { it.isDigit() }) {
            "PIN must be $PIN_LENGTH digits"
        }

        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt) ?: return false

        context.dataStore.edit { preferences ->
            preferences[PIN_HASH] = hash.toHex()
            preferences[PIN_SALT] = salt.toHex()
            preferences[FAILED_ATTEMPTS] = 0
            preferences[LOCKOUT_UNTIL] = 0L
        }
        return true
    }

    suspend fun verifyPin(pin: String): PinVerification {
        val preferences = context.dataStore.data.first()

        val storedHash = preferences[PIN_HASH]?.hexToBytes() ?: return PinVerification.NotSet
        val storedSalt = preferences[PIN_SALT]?.hexToBytes() ?: return PinVerification.NotSet

        val now = System.currentTimeMillis()
        val lockoutUntil = preferences[LOCKOUT_UNTIL] ?: 0L
        if (lockoutUntil > now) {
            return PinVerification.LockedOut(lockoutUntil - now)
        }

        val candidate = derive(pin, storedSalt) ?: return PinVerification.Wrong(MAX_ATTEMPTS - 1)
        if (MessageDigest.isEqual(candidate, storedHash)) {
            context.dataStore.edit { editable ->
                editable[FAILED_ATTEMPTS] = 0
                editable[LOCKOUT_UNTIL] = 0L
            }
            return PinVerification.Success
        }

        val attempts = (preferences[FAILED_ATTEMPTS] ?: 0) + 1
        if (attempts >= MAX_ATTEMPTS) {
            val until = now + LOCKOUT_MILLIS
            context.dataStore.edit { editable ->
                editable[FAILED_ATTEMPTS] = 0
                editable[LOCKOUT_UNTIL] = until
            }
            return PinVerification.LockedOut(LOCKOUT_MILLIS)
        }

        context.dataStore.edit { editable -> editable[FAILED_ATTEMPTS] = attempts }
        return PinVerification.Wrong(MAX_ATTEMPTS - attempts)
    }

    suspend fun clearPin() {
        context.dataStore.edit { preferences ->
            preferences.remove(PIN_HASH)
            preferences.remove(PIN_SALT)
            preferences[FAILED_ATTEMPTS] = 0
            preferences[LOCKOUT_UNTIL] = 0L
        }
    }

    private suspend fun derive(pin: String, salt: ByteArray): ByteArray? =
        withContext(Dispatchers.Default) {
            runCatching {
                val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .encoded
            }.getOrNull()
        }

    private fun ByteArray.toHex(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xFF) }

    private fun String.hexToBytes(): ByteArray =
        chunked(2).map { pair -> pair.toInt(16).toByte() }.toByteArray()
}
