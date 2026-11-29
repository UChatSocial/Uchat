package com.example.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ChatSwipeAction(val id: String, val label: String) {
    ARCHIVE("archive", "Archive"),
    DELETE("delete", "Delete"),
    PIN("pin", "Pin"),
    READ("read", "Read");

    companion object {
        fun fromId(raw: String?): ChatSwipeAction =
            entries.firstOrNull { it.id == raw } ?: ARCHIVE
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
 * chat list swipe gestures, birthday metadata, and automatic media download settings.
 */
object UChatUiPreferences {
    private const val PREFS_NAME = "uchat_ui_prefs_v1"

    private const val KEY_BUBBLE_CORNER_DP = "bubble_corner_dp"
    private const val KEY_SWIPE_ACTION = "chat_swipe_action"
    private const val KEY_BIRTHDAY = "user_birthday"
    private const val KEY_PROFILE_PHOTO_PRIVACY = "privacy_profile_photo"
    private const val KEY_BIRTHDAY_PRIVACY = "privacy_birthday"
    private const val KEY_AUTO_DL_MOBILE = "auto_dl_mobile"
    private const val KEY_AUTO_DL_WIFI = "auto_dl_wifi"
    private const val KEY_AUTO_DL_ROAMING = "auto_dl_roaming"
    private const val KEY_DATA_USAGE_BYTES = "network_data_usage_bytes"

    private val _bubbleCornerDp = MutableStateFlow(18)
    val bubbleCornerDp: StateFlow<Int> = _bubbleCornerDp.asStateFlow()

    private val _chatSwipeAction = MutableStateFlow(ChatSwipeAction.ARCHIVE)
    val chatSwipeAction: StateFlow<ChatSwipeAction> = _chatSwipeAction.asStateFlow()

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
        _chatSwipeAction.value = ChatSwipeAction.fromId(prefs.getString(KEY_SWIPE_ACTION, null))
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
