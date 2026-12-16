package com.example.data.backup

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
    val lastError: String? = null,
    val hasPromptedSchedule: Boolean = false
)

/**
 * Persists per-account Google Drive backup schedule, account metadata, and last backup stats.
 * Defaults new accounts to Weekly auto-backups over Wi-Fi with media included.
 */
object ChatBackupPreferences {
    private const val PREFS_NAME = "uchat_chat_backup_prefs_v1"
    private const val KEY_ACTIVE_UID = "active_backup_uid"

    private val _state = MutableStateFlow(ChatBackupConfig())
    val state: StateFlow<ChatBackupConfig> = _state.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun prefix(userId: String): String {
        val safe = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "default" }
        return "u_${safe}_"
    }

    fun getActiveUserId(context: Context): String =
        prefs(context).getString(KEY_ACTIVE_UID, "").orEmpty()

    fun loadForUser(context: Context, userId: String): ChatBackupConfig {
        val p = prefs(context)
        if (userId.isNotBlank()) {
            p.edit().putString(KEY_ACTIVE_UID, userId).apply()
        }
        val k = prefix(userId)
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
            lastError = p.getString("${k}last_err", null)?.takeIf { it.isNotBlank() },
            hasPromptedSchedule = p.getBoolean("${k}prompted_sched", false)
        )
        _state.value = config
        return config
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
        driveFileId: String?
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
        remoteSizeBytes: Long
    ) {
        val k = prefix(userId)
        prefs(context).edit().apply {
            if (fileId.isNullOrBlank()) remove("${k}last_file_id") else putString("${k}last_file_id", fileId)
            putLong("${k}remote_at", remoteModifiedAtMs.coerceAtLeast(0L))
            putLong("${k}remote_size", remoteSizeBytes.coerceAtLeast(0L))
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
