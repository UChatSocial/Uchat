package com.example.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ChatSwipeAction(val id: String, val label: String) {
    NONE("none", "No Action"),
    MUTE("mute", "Mute"),
    DELETE("delete", "Delete"),
    ARCHIVE("archive", "Archive"),
    PIN("pin", "Pin");

    companion object {
        fun fromId(raw: String?, default: ChatSwipeAction = ARCHIVE): ChatSwipeAction =
            entries.firstOrNull { it.id == raw } ?: default
    }
}

enum class PrivacyAudience(val id: String, val label: String) {
    EVERYBODY("everybody", "Everybody"),
    NOBODY("nobody", "Nobody");

    companion object {
        fun fromBool(visibleToEverybody: Boolean): PrivacyAudience =
            if (visibleToEverybody) EVERYBODY else NOBODY

        fun fromId(raw: String?): PrivacyAudience =
            entries.firstOrNull { it.id == raw } ?: EVERYBODY
    }
}

/**
 * Reactive local preferences manager for UChat UI customization, privacy extensions,
 * bidirectional chat list swipe gestures, QR card personalization, birthday metadata,
 * and automatic media download settings.
 */
object UChatUiPreferences {
    private const val PREFS_NAME = "uchat_ui_prefs_v1"

    private const val KEY_BUBBLE_CORNER_DP = "bubble_corner_dp"
    private const val KEY_SWIPE_ACTION = "chat_swipe_action"
    private const val KEY_SWIPE_ACTION_RTL = "chat_swipe_action_rtl"
    private const val KEY_QR_BG_INDEX = "qr_bg_index"
    private const val KEY_QR_EMOJIS = "qr_emojis"
    private const val KEY_QR_RECENT_EMOJIS = "qr_recent_emojis"
    private const val KEY_BIRTHDAY = "user_birthday"
    private const val KEY_PROFILE_PHOTO_PRIVACY = "privacy_profile_photo"
    private const val KEY_BIRTHDAY_PRIVACY = "privacy_birthday"
    private const val KEY_AUTO_DL_MOBILE = "auto_dl_mobile"
    private const val KEY_AUTO_DL_WIFI = "auto_dl_wifi"
    private const val KEY_AUTO_DL_ROAMING = "auto_dl_roaming"
    private const val KEY_DATA_USAGE_BYTES = "network_data_usage_bytes"

    private val _bubbleCornerDp = MutableStateFlow(18)
    val bubbleCornerDp: StateFlow<Int> = _bubbleCornerDp.asStateFlow()

    /** Left-to-Right swipe gesture action on chat list rows */
    private val _chatSwipeAction = MutableStateFlow(ChatSwipeAction.ARCHIVE)
    val chatSwipeAction: StateFlow<ChatSwipeAction> = _chatSwipeAction.asStateFlow()

    /** Right-to-Left swipe gesture action on chat list rows */
    private val _chatSwipeRightToLeftAction = MutableStateFlow(ChatSwipeAction.MUTE)
    val chatSwipeRightToLeftAction: StateFlow<ChatSwipeAction> = _chatSwipeRightToLeftAction.asStateFlow()

    private val _qrBackgroundIndex = MutableStateFlow(1)
    val qrBackgroundIndex: StateFlow<Int> = _qrBackgroundIndex.asStateFlow()

    private val _qrEmojis = MutableStateFlow<List<String>>(listOf("\uD83D\uDD25", "\uD83E\uDD84", "\u2764\uFE0F"))
    val qrEmojis: StateFlow<List<String>> = _qrEmojis.asStateFlow()

    private val _qrRecentEmojis = MutableStateFlow<List<String>>(
        listOf("\uD83D\uDE80", "\uD83D\uDCB8", "\uD83E\uDD29", "\uD83D\uDDFF", "\uD83D\uDC25", "\uD83E\uDD84", "\uD83D\uDE0E")
    )
    val qrRecentEmojis: StateFlow<List<String>> = _qrRecentEmojis.asStateFlow()

    private val _birthday = MutableStateFlow("")
    val birthday: StateFlow<String> = _birthday.asStateFlow()

    private val _profilePhotoPrivacy = MutableStateFlow(PrivacyAudience.EVERYBODY)
    val profilePhotoPrivacy: StateFlow<PrivacyAudience> = _profilePhotoPrivacy.asStateFlow()

    private val _birthdayPrivacy = MutableStateFlow(PrivacyAudience.EVERYBODY)
    val birthdayPrivacy: StateFlow<PrivacyAudience> = _birthdayPrivacy.asStateFlow()

    private val _autoDownloadMobile = MutableStateFlow(true)
    val autoDownloadMobile: StateFlow<Boolean> = _autoDownloadMobile.asStateFlow()

    private val _autoDownloadWifi = MutableStateFlow(true)
    val autoDownloadWifi: StateFlow<Boolean> = _autoDownloadWifi.asStateFlow()

    private val _autoDownloadRoaming = MutableStateFlow(false)
    val autoDownloadRoaming: StateFlow<Boolean> = _autoDownloadRoaming.asStateFlow()

    private val _networkDataUsageBytes = MutableStateFlow(0L)
    val networkDataUsageBytes: StateFlow<Long> = _networkDataUsageBytes.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _bubbleCornerDp.value = prefs.getInt(KEY_BUBBLE_CORNER_DP, 18).coerceIn(4, 26)
        _chatSwipeAction.value = ChatSwipeAction.fromId(
            prefs.getString(KEY_SWIPE_ACTION, null),
            default = ChatSwipeAction.ARCHIVE
        )
        _chatSwipeRightToLeftAction.value = ChatSwipeAction.fromId(
            prefs.getString(KEY_SWIPE_ACTION_RTL, null),
            default = ChatSwipeAction.MUTE
        )
        _qrBackgroundIndex.value = prefs.getInt(KEY_QR_BG_INDEX, 1).coerceAtLeast(0)
        val savedQrEmojis = prefs.getString(KEY_QR_EMOJIS, null)
        if (savedQrEmojis != null) {
            _qrEmojis.value = savedQrEmojis.split("|").filter { it.isNotBlank() }
        }
        val savedRecents = prefs.getString(KEY_QR_RECENT_EMOJIS, null)
        if (!savedRecents.isNullOrBlank()) {
            _qrRecentEmojis.value = savedRecents.split("|").filter { it.isNotBlank() }
        }
        _birthday.value = prefs.getString(KEY_BIRTHDAY, "").orEmpty()
        _profilePhotoPrivacy.value = PrivacyAudience.fromId(prefs.getString(KEY_PROFILE_PHOTO_PRIVACY, null))
        _birthdayPrivacy.value = PrivacyAudience.fromId(prefs.getString(KEY_BIRTHDAY_PRIVACY, null))
        _autoDownloadMobile.value = prefs.getBoolean(KEY_AUTO_DL_MOBILE, true)
        _autoDownloadWifi.value = prefs.getBoolean(KEY_AUTO_DL_WIFI, true)
        _autoDownloadRoaming.value = prefs.getBoolean(KEY_AUTO_DL_ROAMING, false)
        _networkDataUsageBytes.value = prefs.getLong(KEY_DATA_USAGE_BYTES, 0L).coerceAtLeast(0L)
    }

    fun setBubbleCornerDp(context: Context, dp: Int) {
        val clamped = dp.coerceIn(4, 26)
        _bubbleCornerDp.value = clamped
        prefs(context).edit().putInt(KEY_BUBBLE_CORNER_DP, clamped).apply()
    }

    fun setChatSwipeAction(context: Context, action: ChatSwipeAction) {
        _chatSwipeAction.value = action
        prefs(context).edit().putString(KEY_SWIPE_ACTION, action.id).apply()
    }

    fun setChatSwipeRightToLeftAction(context: Context, action: ChatSwipeAction) {
        _chatSwipeRightToLeftAction.value = action
        prefs(context).edit().putString(KEY_SWIPE_ACTION_RTL, action.id).apply()
    }

    fun setQrBackgroundIndex(context: Context, index: Int) {
        val safe = index.coerceAtLeast(0)
        _qrBackgroundIndex.value = safe
        prefs(context).edit().putInt(KEY_QR_BG_INDEX, safe).apply()
    }

    fun setQrEmojis(context: Context, emojis: List<String>) {
        val cleaned = emojis.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(6)
        _qrEmojis.value = cleaned
        prefs(context).edit().putString(KEY_QR_EMOJIS, cleaned.joinToString("|")).apply()
    }

    fun recordQrRecentEmoji(context: Context, emoji: String) {
        val clean = emoji.trim()
        if (clean.isBlank()) return
        val next = (listOf(clean) + _qrRecentEmojis.value.filterNot { it == clean }).take(14)
        _qrRecentEmojis.value = next
        prefs(context).edit().putString(KEY_QR_RECENT_EMOJIS, next.joinToString("|")).apply()
    }

    fun setBirthday(context: Context, value: String) {
        val cleaned = value.trim().take(32)
        _birthday.value = cleaned
        prefs(context).edit().putString(KEY_BIRTHDAY, cleaned).apply()
    }

    fun setProfilePhotoPrivacy(context: Context, audience: PrivacyAudience) {
        _profilePhotoPrivacy.value = audience
        prefs(context).edit().putString(KEY_PROFILE_PHOTO_PRIVACY, audience.id).apply()
    }

    fun setBirthdayPrivacy(context: Context, audience: PrivacyAudience) {
        _birthdayPrivacy.value = audience
        prefs(context).edit().putString(KEY_BIRTHDAY_PRIVACY, audience.id).apply()
    }

    fun setAutoDownloadMobile(context: Context, enabled: Boolean) {
        _autoDownloadMobile.value = enabled
        prefs(context).edit().putBoolean(KEY_AUTO_DL_MOBILE, enabled).apply()
    }

    fun setAutoDownloadWifi(context: Context, enabled: Boolean) {
        _autoDownloadWifi.value = enabled
        prefs(context).edit().putBoolean(KEY_AUTO_DL_WIFI, enabled).apply()
    }

    fun setAutoDownloadRoaming(context: Context, enabled: Boolean) {
        _autoDownloadRoaming.value = enabled
        prefs(context).edit().putBoolean(KEY_AUTO_DL_ROAMING, enabled).apply()
    }

    fun addNetworkDataBytes(context: Context, bytes: Long) {
        if (bytes <= 0L) return
        val next = (_networkDataUsageBytes.value + bytes).coerceAtLeast(0L)
        _networkDataUsageBytes.value = next
        prefs(context).edit().putLong(KEY_DATA_USAGE_BYTES, next).apply()
    }

    fun resetNetworkDataBytes(context: Context) {
        _networkDataUsageBytes.value = 0L
        prefs(context).edit().putLong(KEY_DATA_USAGE_BYTES, 0L).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
