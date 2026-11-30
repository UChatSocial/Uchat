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

/**
 * Local 4-digit PIN App Lock manager for UChat.
 * - Stores only a per-device random-salted SHA-256 hash (never plaintext PIN) with synchronous commit().
 * - Starts locked on every cold launch whenever App Lock is enabled and re-locks automatically when
 *   the app moves to background, requiring the 4-digit PIN (or fingerprint) on every entry.
 */
object AppLockManager {
    private const val PREFS_NAME = "uchat_app_lock_v1"
    private const val KEY_ENABLED = "app_lock_enabled"
    private const val KEY_PIN_SALT = "app_lock_pin_salt"
    private const val KEY_PIN_HASH = "app_lock_pin_hash"
    private const val KEY_BIOMETRIC_ENABLED = "app_lock_biometric_enabled"

    private val _isEnabled = MutableStateFlow(false)
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(true)
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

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
        if (!initialized) {
            initialized = true
            _isLocked.value = enabled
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

    fun unlock() {
        _isLocked.value = false
    }

    fun enableOrUpdatePin(context: Context, pin: String): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) return false
        val salt = generateSaltHex()
        val hash = sha256Hex("$salt:$pin")
        val saved = prefs(context).edit()
            .putBoolean(KEY_ENABLED, true)
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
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
        return runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val bm = context.getSystemService(BiometricManager::class.java) ?: return false
                    bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                        BiometricManager.BIOMETRIC_SUCCESS
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    val bm = context.getSystemService(BiometricManager::class.java) ?: return false
                    @Suppress("DEPRECATION")
                    bm.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
                }
                else -> false
            }
        }.getOrDefault(false)
    }

    private fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
