package com.example.data.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class BackupFrequency(
    val id: String,
    val label: String,
    val description: String,
    val intervalHours: Long
) {
    DAILY("daily", "Daily", "Back up automatically every day", 24L),
    WEEKLY("weekly", "Weekly", "Back up automatically once a week (Recommended)", 24L * 7L),
    MONTHLY("monthly", "Monthly", "Back up automatically once a month", 24L * 30L),
    MANUAL("manual", "Only when I tap \"Back up\"", "Manual backups only", 0L);

    companion object {
        val DEFAULT: BackupFrequency = WEEKLY

        fun fromId(raw: String?): BackupFrequency =
            entries.firstOrNull { it.id == raw } ?: DEFAULT
    }
}

enum class BackupEncryptionMode(val id: String, val label: String) {
    NONE("none", "Off"),
    PASSWORD("password", "Password"),
    KEY_64("key64", "64-digit key");

    companion object {
        fun fromId(raw: String?): BackupEncryptionMode =
            entries.firstOrNull { it.id == raw } ?: NONE
    }
}

data class ChatBackupConfig(
    val userId: String = "",
    val frequency: BackupFrequency = BackupFrequency.DEFAULT,
    val wifiOnly: Boolean = true,
    val includeMedia: Boolean = true,
    val googleEmail: String? = null,
    val googleDisplayName: String? = null,
    val lastBackupAtMs: Long = 0L,
    val lastBackupSizeBytes: Long = 0L,
    val lastBackupConversationCount: Int = 0,
    val lastBackupMessageCount: Int = 0,
    val lastBackupMediaCount: Int = 0,
    val lastBackupFileId: String? = null,
    val remoteBackupAtMs: Long = 0L,
    val remoteBackupSizeBytes: Long = 0L,
    val remoteIsE2ee: Boolean = false,
    val e2eeEnabled: Boolean = false,
    val e2eeMode: BackupEncryptionMode = BackupEncryptionMode.NONE,
    val hasStoredE2eeSecret: Boolean = false,
    val lastError: String? = null,
    val hasPromptedSchedule: Boolean = false
)

/**
 * Persists per-account Google Drive backup schedule, account metadata, last backup stats,
 * and WhatsApp-style End-to-End Encrypted Backup settings.
 *
 * When the user enables E2EE backup with a password or 64-digit key, the secret is stored
 * strictly on-device encrypted under a hardware-backed Android Keystore AES-256-GCM key
 * (never sent to Supabase or Google Drive).
 */
object ChatBackupPreferences {
    private const val PREFS_NAME = "uchat_chat_backup_prefs_v1"
    private const val KEY_ACTIVE_UID = "active_backup_uid"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEYSTORE_ALIAS = "uchat_backup_secret_master_v1"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128

    private val _state = MutableStateFlow(ChatBackupConfig())
    val state: StateFlow<ChatBackupConfig> = _state.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun prefix(userId: String): String {
        val safe = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "default" }
        return "u_${safe}_"
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    private fun encryptWithKeystore(plain: String): String? = runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val packed = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, packed, 0, iv.size)
        System.arraycopy(ct, 0, packed, iv.size, ct.size)
        Base64.encodeToString(packed, Base64.NO_WRAP)
    }.getOrNull()

    private fun decryptWithKeystore(encoded: String): String? = runCatching {
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        if (packed.size <= GCM_IV_LEN) return null
        val iv = packed.copyOfRange(0, GCM_IV_LEN)
        val ct = packed.copyOfRange(GCM_IV_LEN, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ct), Charsets.UTF_8)
    }.getOrNull()

    fun getActiveUserId(context: Context): String =
        prefs(context).getString(KEY_ACTIVE_UID, "").orEmpty()

    fun loadForUser(context: Context, userId: String): ChatBackupConfig {
        val p = prefs(context)
        if (userId.isNotBlank()) {
            p.edit().putString(KEY_ACTIVE_UID, userId).apply()
        }
        val k = prefix(userId)
        val mode = BackupEncryptionMode.fromId(p.getString("${k}e2ee_mode", BackupEncryptionMode.NONE.id))
        val hasSecret = !p.getString("${k}e2ee_secret_enc", null).isNullOrBlank()
        val e2eeOn = p.getBoolean("${k}e2ee_enabled", false) && mode != BackupEncryptionMode.NONE
        val config = ChatBackupConfig(
            userId = userId,
            frequency = BackupFrequency.fromId(p.getString("${k}freq", BackupFrequency.DEFAULT.id)),
            wifiOnly = p.getBoolean("${k}wifi_only", true),
            includeMedia = p.getBoolean("${k}include_media", true),
            googleEmail = p.getString("${k}google_email", null)?.takeIf { it.isNotBlank() },
            googleDisplayName = p.getString("${k}google_name", null)?.takeIf { it.isNotBlank() },
            lastBackupAtMs = p.getLong("${k}last_at", 0L).coerceAtLeast(0L),
            lastBackupSizeBytes = p.getLong("${k}last_size", 0L).coerceAtLeast(0L),
            lastBackupConversationCount = p.getInt("${k}last_convs", 0).coerceAtLeast(0),
            lastBackupMessageCount = p.getInt("${k}last_msgs", 0).coerceAtLeast(0),
            lastBackupMediaCount = p.getInt("${k}last_media", 0).coerceAtLeast(0),
            lastBackupFileId = p.getString("${k}last_file_id", null)?.takeIf { it.isNotBlank() },
            remoteBackupAtMs = p.getLong("${k}remote_at", 0L).coerceAtLeast(0L),
            remoteBackupSizeBytes = p.getLong("${k}remote_size", 0L).coerceAtLeast(0L),
            remoteIsE2ee = p.getBoolean("${k}remote_e2ee", false),
            e2eeEnabled = e2eeOn,
            e2eeMode = if (e2eeOn) mode else BackupEncryptionMode.NONE,
            hasStoredE2eeSecret = e2eeOn && hasSecret,
            lastError = p.getString("${k}last_err", null)?.takeIf { it.isNotBlank() },
            hasPromptedSchedule = p.getBoolean("${k}prompted_sched", false)
        )
        _state.value = config
        return config
    }

    fun saveE2eeSettings(
        context: Context,
        userId: String,
        mode: BackupEncryptionMode,
        secret: String
    ): Boolean {
        val normalized = UChatBackupArchive.normalizeBackupSecret(secret)
        if (normalized.isBlank() || mode == BackupEncryptionMode.NONE) return false
        val encrypted = encryptWithKeystore(normalized) ?: return false
        val k = prefix(userId)
        prefs(context).edit()
            .putBoolean("${k}e2ee_enabled", true)
            .putString("${k}e2ee_mode", mode.id)
            .putString("${k}e2ee_secret_enc", encrypted)
            .apply()
        if (_state.value.userId == userId || _state.value.userId.isBlank()) {
            _state.value = loadForUser(context, userId)
        }
        return true
    }

    fun getStoredE2eeSecret(context: Context, userId: String): String? {
        val k = prefix(userId)
        val enc = prefs(context).getString("${k}e2ee_secret_enc", null)?.takeIf { it.isNotBlank() } ?: return null
        return decryptWithKeystore(enc)?.takeIf { it.isNotBlank() }
    }

    fun clearE2eeSettings(context: Context, userId: String) {
        val k = prefix(userId)
        prefs(context).edit()
            .putBoolean("${k}e2ee_enabled", false)
            .putString("${k}e2ee_mode", BackupEncryptionMode.NONE.id)
            .remove("${k}e2ee_secret_enc")
            .apply()
        if (_state.value.userId == userId || _state.value.userId.isBlank()) {
            _state.value = loadForUser(context, userId)
        }
    }

    fun setFrequency(context: Context, userId: String, frequency: BackupFrequency) {
        val k = prefix(userId)
        prefs(context).edit()
            .putString("${k}freq", frequency.id)
            .putBoolean("${k}prompted_sched", true)
            .apply()
        if (_state.value.userId == userId || _state.value.userId.isBlank()) {
            _state.value = loadForUser(context, userId)
        }
    }

    fun markSchedulePrompted(context: Context, userId: String) {
        val k = prefix(userId)
        prefs(context).edit().putBoolean("${k}prompted_sched", true).apply()
        if (_state.value.userId == userId || _state.value.userId.isBlank()) {
            _state.value = loadForUser(context, userId)
        }
    }

    fun setWifiOnly(context: Context, userId: String, wifiOnly: Boolean) {
        val k = prefix(userId)
        prefs(context).edit().putBoolean("${k}wifi_only", wifiOnly).apply()
        if (_state.value.userId == userId || _state.value.userId.isBlank()) {
            _state.value = loadForUser(context, userId)
        }
    }

    fun setIncludeMedia(context: Context, userId: String, includeMedia: Boolean) {
        val k = prefix(userId)
        prefs(context).edit().putBoolean("${k}include_media", includeMedia).apply()
        if (_state.value.userId == userId || _state.value.userId.isBlank()) {
            _state.value = loadForUser(context, userId)
        }
    }

    fun setGoogleAccount(context: Context, userId: String, email: String?, displayName: String?) {
        val k = prefix(userId)
        prefs(context).edit().apply {
            if (email.isNullOrBlank()) remove("${k}google_email") else putString("${k}google_email", email.trim())
            if (displayName.isNullOrBlank()) remove("${k}google_name") else putString("${k}google_name", displayName.trim())
        }.apply()
        if (_state.value.userId == userId || _state.value.userId.isBlank()) {
            _state.value = loadForUser(context, userId)
        }
    }

    fun disconnectGoogleAccount(context: Context, userId: String) {
        val k = prefix(userId)
        prefs(context).edit()
            .remove("${k}google_email")
            .remove("${k}google_name")
            .remove("${k}last_file_id")
            .remove("${k}remote_at")
            .remove("${k}remote_size")
            .remove("${k}remote_e2ee")
            .remove("${k}last_err")
            .apply()
        if (_state.value.userId == userId || _state.value.userId.isBlank()) {
            _state.value = loadForUser(context, userId)
        }
    }

    fun recordBackupSuccess(
        context: Context,
        userId: String,
        timestampMs: Long,
        sizeBytes: Long,
        conversationCount: Int,
        messageCount: Int,
        mediaCount: Int,
        driveFileId: String?,
        isE2eeEncrypted: Boolean = false
    ) {
        val k = prefix(userId)
        prefs(context).edit().apply {
            putLong("${k}last_at", timestampMs)
            putLong("${k}last_size", sizeBytes)
            putInt("${k}last_convs", conversationCount)
            putInt("${k}last_msgs", messageCount)
            putInt("${k}last_media", mediaCount)
            if (!driveFileId.isNullOrBlank()) {
                putString("${k}last_file_id", driveFileId)
                putLong("${k}remote_at", timestampMs)
                putLong("${k}remote_size", sizeBytes)
                putBoolean("${k}remote_e2ee", isE2eeEncrypted)
            }
            remove("${k}last_err")
        }.apply()
        if (_state.value.userId == userId || _state.value.userId.isBlank()) {
            _state.value = loadForUser(context, userId)
        }
    }

    fun updateRemoteBackupMeta(
        context: Context,
        userId: String,
        fileId: String?,
        remoteModifiedAtMs: Long,
        remoteSizeBytes: Long,
        remoteIsE2ee: Boolean = false
    ) {
        val k = prefix(userId)
        prefs(context).edit().apply {
            if (fileId.isNullOrBlank()) remove("${k}last_file_id") else putString("${k}last_file_id", fileId)
            putLong("${k}remote_at", remoteModifiedAtMs.coerceAtLeast(0L))
            putLong("${k}remote_size", remoteSizeBytes.coerceAtLeast(0L))
            putBoolean("${k}remote_e2ee", remoteIsE2ee)
        }.apply()
        if (_state.value.userId == userId || _state.value.userId.isBlank()) {
            _state.value = loadForUser(context, userId)
        }
    }

    fun recordBackupError(context: Context, userId: String, error: String?) {
        val k = prefix(userId)
        prefs(context).edit().apply {
            if (error.isNullOrBlank()) remove("${k}last_err") else putString("${k}last_err", error.take(200))
        }.apply()
        if (_state.value.userId == userId || _state.value.userId.isBlank()) {
            _state.value = loadForUser(context, userId)
        }
    }
}
