package com.example.data.security

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom

enum class AppLockMode {
    UNLOCK,
    SETUP,
    CHANGE_PIN,
    DISABLE_VERIFY
}

enum class AppLockTimeout(
    val id: String,
    val durationMs: Long,
    val label: String
) {
    ONE_MIN("1m", 1L * 60_000L, "1 min"),
    TEN_MIN("10m", 10L * 60_000L, "10 min"),
    THIRTY_MIN("30m", 30L * 60_000L, "30 min"),
    ONE_HOUR("1h", 60L * 60_000L, "1 hour"),
    FIVE_HOURS("5h", 5L * 60L * 60_000L, "5 hours"),
    TWENTY_FOUR_HOURS("24h", 24L * 60L * 60_000L, "24 hours");

    companion object {
        fun fromId(raw: String?): AppLockTimeout =
            entries.firstOrNull { it.id == raw } ?: ONE_MIN
    }
}

/**
 * Local 4-digit PIN App Lock manager for UChat.
 * - Stores only a per-device random-salted SHA-256 hash (never plaintext PIN) with synchronous commit().
 * - Starts locked on every cold launch whenever App Lock is enabled.
 * - Respects the user's configured Auto-Lock timer (1 min default up to 24 hours) when returning from background.
 */
object AppLockManager {
    private const val PREFS_NAME = "uchat_app_lock_v1"
    private const val KEY_ENABLED = "app_lock_enabled"
    private const val KEY_PIN_SALT = "app_lock_pin_salt"
    private const val KEY_PIN_HASH = "app_lock_pin_hash"
    private const val KEY_BIOMETRIC_ENABLED = "app_lock_biometric_enabled"
    private const val KEY_AUTO_LOCK_TIMEOUT = "app_lock_auto_timeout"
    private const val KEY_BACKGROUNDED_AT_MS = "app_lock_backgrounded_at_ms"

    private val _isEnabled = MutableStateFlow(false)
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(true)
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _autoLockTimeout = MutableStateFlow(AppLockTimeout.ONE_MIN)
    val autoLockTimeout: StateFlow<AppLockTimeout> = _autoLockTimeout.asStateFlow()

    // Drives full-screen Setup / Change PIN / Disable Verify overlay above Bottom Nav
    private val _activeFlowMode = MutableStateFlow<AppLockMode?>(null)
    val activeFlowMode: StateFlow<AppLockMode?> = _activeFlowMode.asStateFlow()

    private var initialized = false

    fun init(context: Context) {
        val prefs = prefs(context)
        val enabled = prefs.getBoolean(KEY_ENABLED, false) &&
            !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()
        _isEnabled.value = enabled
        _biometricEnabled.value = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, true)
        _autoLockTimeout.value = AppLockTimeout.fromId(prefs.getString(KEY_AUTO_LOCK_TIMEOUT, null))
        if (!initialized) {
            initialized = true
            _isLocked.value = enabled
            prefs.edit().remove(KEY_BACKGROUNDED_AT_MS).apply()
        }
    }

    fun openFlow(mode: AppLockMode) {
        _activeFlowMode.value = mode
    }

    fun closeFlow() {
        _activeFlowMode.value = null
    }

    fun lockIfEnabled() {
        if (_isEnabled.value) {
            _isLocked.value = true
        }
    }

    fun onAppBackgrounded(context: Context) {
        if (!_isEnabled.value || _isLocked.value) return
        prefs(context).edit()
            .putLong(KEY_BACKGROUNDED_AT_MS, System.currentTimeMillis())
            .commit()
    }

    fun onAppForegrounded(context: Context) {
        if (!_isEnabled.value || _isLocked.value) return
        val p = prefs(context)
        val backgroundedAt = p.getLong(KEY_BACKGROUNDED_AT_MS, 0L)
        if (backgroundedAt > 0L) {
            val elapsed = System.currentTimeMillis() - backgroundedAt
            if (elapsed >= _autoLockTimeout.value.durationMs || elapsed < 0L) {
                _isLocked.value = true
            }
            p.edit().remove(KEY_BACKGROUNDED_AT_MS).apply()
        }
    }

    fun unlock() {
        _isLocked.value = false
    }

    fun setAutoLockTimeout(context: Context, timeout: AppLockTimeout) {
        _autoLockTimeout.value = timeout
        prefs(context).edit()
            .putString(KEY_AUTO_LOCK_TIMEOUT, timeout.id)
            .commit()
    }

    fun enableOrUpdatePin(context: Context, pin: String): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) return false
        val salt = generateSaltHex()
        val hash = sha256Hex("$salt:$pin")
        val saved = prefs(context).edit()
            .putBoolean(KEY_ENABLED, true)
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .remove(KEY_BACKGROUNDED_AT_MS)
            .commit()
        if (saved) {
            _isEnabled.value = true
            _isLocked.value = false
        }
        return saved
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) return false
        val p = prefs(context)
        val salt = p.getString(KEY_PIN_SALT, null) ?: return false
        val storedHash = p.getString(KEY_PIN_HASH, null) ?: return false
        val computed = sha256Hex("$salt:$pin")
        return MessageDigest.isEqual(
            storedHash.toByteArray(Charsets.UTF_8),
            computed.toByteArray(Charsets.UTF_8)
        )
    }

    fun disable(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_ENABLED, false)
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .remove(KEY_BACKGROUNDED_AT_MS)
            .commit()
        _isEnabled.value = false
        _isLocked.value = false
    }

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        _biometricEnabled.value = enabled
        prefs(context).edit()
            .putBoolean(KEY_BIOMETRIC_ENABLED, enabled)
            .commit()
    }

    fun isBiometricHardwareReady(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bm = context.getSystemService(BiometricManager::class.java)
                bm?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                    BiometricManager.BIOMETRIC_SUCCESS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val bm = context.getSystemService(BiometricManager::class.java)
                @Suppress("DEPRECATION")
                bm?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            } else {
                context.packageManager.hasSystemFeature("android.hardware.fingerprint")
            }
        }.getOrDefault(false)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
