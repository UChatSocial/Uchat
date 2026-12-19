package com.example.data.model

import androidx.annotation.Keep
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class AppTimestamp(val epochMillis: Long) : Comparable<AppTimestamp> {
    val seconds: Long
        get() = epochMillis / 1000L

    fun toDate(): Date = Date(epochMillis)

    override fun compareTo(other: AppTimestamp): Int = epochMillis.compareTo(other.epochMillis)

    companion object {
        fun now(): AppTimestamp = AppTimestamp(System.currentTimeMillis())

        fun parseIso(raw: String?): AppTimestamp? {
            if (raw.isNullOrBlank() || raw == "null") return null
            val trimmed = raw.trim()
            // Normalize fractional seconds & timezone for SimpleDateFormat across API 24+
            val normalized = trimmed
                .replace(Regex("\\.(\\d{3})\\d+"), ".$1")
                .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
                .replace(Regex("Z$"), "+0000")
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                "yyyy-MM-dd'T'HH:mm:ssZ",
                "yyyy-MM-dd'T'HH:mm:ss.SSS",
                "yyyy-MM-dd'T'HH:mm:ss"
            )
            for (pattern in patterns) {
                try {
                    val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    val parsed = sdf.parse(normalized)
                    if (parsed != null) return AppTimestamp(parsed.time)
                } catch (_: Exception) {
                }
            }
            return trimmed.toLongOrNull()?.let { AppTimestamp(it) }
        }
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val displayName: String = "",
    val displayNameLower: String = "",
    val about: String = "Hey there! I am using UChat.",
    val avatarBase64: String? = null,
    val online: Boolean = false,
    val lastSeen: AppTimestamp? = null,
    val showLastSeen: Boolean = true,
    val showOnline: Boolean = true,
    val showAbout: Boolean = true,
    val showProfilePhoto: Boolean = true,
    val birthday: String = "",
    val showBirthday: Boolean = true,
    val readReceipts: Boolean = true,
    val discoverable: Boolean = true,
    val isAdmin: Boolean = false,
    val isAffiliate: Boolean = false,
    val isServiceAccount: Boolean = false,
    val noOneCanReply: Boolean = false,
    val isBlocked: Boolean = false,
    val e2eePublicKey: String? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    fun isAdminAccount(): Boolean =
        isAdmin || usernameLower.equals("uchat", ignoreCase = true) || username.equals("uchat", ignoreCase = true)

    fun isServiceNotificationAccount(): Boolean =
        isServiceAccount ||
            id.equals(SERVICE_NOTIFICATION_UID, ignoreCase = true) ||
            userId.equals(SERVICE_NOTIFICATION_UID, ignoreCase = true)

    fun hasVerifiedBadge(): Boolean =
        isAdminAccount() || isAffiliate || isServiceNotificationAccount()

    fun hasPrivilegedMessagingPerks(): Boolean =
        isAdminAccount() || isAffiliate

    fun blocksRepliesFromOthers(): Boolean =
        isServiceNotificationAccount() || isAdminAccount() || noOneCanReply

    fun hidesPresenceAndCalls(): Boolean =
        isAdminAccount() || isAffiliate || isServiceNotificationAccount()

    fun isCurrentlyOnline(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (hidesPresenceAndCalls()) return false
        if (!online || !showOnline) return false
        val lastSeenMs = lastSeen?.toDate()?.time ?: return true
        return (nowMillis - lastSeenMs) <= PRESENCE_STALE_MS
    }

    companion object {
        const val PRESENCE_STALE_MS = 120_000L
        const val SERVICE_NOTIFICATION_UID = "uchat_service_notification"
        const val SERVICE_NOTIFICATION_NAME = "Service Notification"
        const val SERVICE_NOTIFICATION_AVATAR_MARKER = "uchat://logo"
    }
}

@Keep
data class UserSettings(
    val id: String = "",
    val accentHex: String = "#25D366",
    val wallpaperStyle: String = "doodle",
    val fontScale: Double = 1.0,
    val msgNotif: Boolean = true,
    val groupNotif: Boolean = true,
    val callNotif: Boolean = true,
    val soundEnabled: Boolean = true,
    val ringtoneName: String = "Default Ringtone",
    val ringtoneUri: String? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class ContactEntry(
    val id: String = "",
    val contactUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarBase64: String? = null,
    val createdAt: AppTimestamp? = null
)

@Keep
data class BlockedUser(
    val id: String = "",
    val blockedUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val createdAt: AppTimestamp? = null
)

@Keep
data class ChatPref(
    val id: String = "",
    val conversationId: String = "",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val muted: Boolean = false,
    val hidden: Boolean = false,
    val unreadCount: Long = 0L,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class FollowedChannel(
    val id: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val createdAt: AppTimestamp? = null
)

@Keep
data class Conversation(
    val id: String = "",
    val kind: String = "direct",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val title: String = "",
    val description: String = "",
    val avatarBase64: String? = null,
    val memberNames: Map<String, String> = emptyMap(),
    val memberUsernames: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageType: String = "text",
    val lastMessageSenderId: String = "",
    val lastMessageAt: AppTimestamp? = null,
    val typingUid: String? = null,
    val typingAt: AppTimestamp? = null,
    val createdBy: String = "",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    fun isSelfChat(myUid: String): Boolean =
        kind == "direct" && memberUids.size == 1 && memberUids.firstOrNull() == myUid

    fun peerUid(myUid: String): String? =
        if (kind == "direct") memberUids.firstOrNull { it != myUid } else null

    fun isServiceNotificationChat(myUid: String): Boolean =
        kind == "direct" && peerUid(myUid).equals(UserProfile.SERVICE_NOTIFICATION_UID, ignoreCase = true)

    fun isReadOnlyProtectedPeer(myUid: String, liveProfiles: Map<String, UserProfile> = emptyMap()): Boolean {
        if (kind != "direct" || isSelfChat(myUid)) return false
        if (isServiceNotificationChat(myUid)) return true
        val peer = peerUid(myUid) ?: return false
        val live = liveProfiles[peer]
        if (live?.blocksRepliesFromOthers() == true) return true
        val uname = (live?.username ?: memberUsernames[peer]).orEmpty().trim().removePrefix("@")
        return uname.equals("uchat", ignoreCase = true)
    }

    fun displayTitle(myUid: String, liveProfiles: Map<String, UserProfile> = emptyMap()): String {
        if (kind == "group") return title.ifBlank { "Group Chat" }
        if (isSelfChat(myUid)) return "Saved Messages (You)"
        val peer = peerUid(myUid) ?: return title.ifBlank { "Saved Messages (You)" }
        if (peer.equals(UserProfile.SERVICE_NOTIFICATION_UID, ignoreCase = true)) {
            return UserProfile.SERVICE_NOTIFICATION_NAME
        }
        val live = liveProfiles[peer]
        return live?.displayName?.takeIf { it.isNotBlank() }
            ?: memberNames[peer]?.takeIf { it.isNotBlank() }
            ?: live?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
            ?: memberUsernames[peer]?.takeIf { it.isNotBlank() }?.let { "@$it" }
            ?: "UChat User"
    }

    fun peerUsername(myUid: String, liveProfiles: Map<String, UserProfile> = emptyMap()): String {
        if (kind == "group") return "${memberUids.size} members"
        if (isSelfChat(myUid)) return "Message yourself"
        val peer = peerUid(myUid) ?: return "Message yourself"
        if (peer.equals(UserProfile.SERVICE_NOTIFICATION_UID, ignoreCase = true)) {
            return "Official UChat notification"
        }
        val live = liveProfiles[peer]
        if (live?.isServiceNotificationAccount() == true) return "Official UChat notification"
        return live?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
            ?: memberUsernames[peer]?.takeIf { it.isNotBlank() }?.let { "@$it" }
            ?: ""
    }
}

@Keep
data class ChatMessage(
    val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val messageType: String = "text",
    val text: String = "",
    val mediaBase64: String? = null,
    val localMediaPath: String? = null,
    val mediaName: String? = null,
    val mediaSizeBytes: Long? = null,
    val mediaDurationSec: Long? = null,
    val waveform: List<Long>? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val contactName: String? = null,
    val contactUsername: String? = null,
    val replyToId: String? = null,
    val replyToText: String? = null,
    val replyToSender: String? = null,
    val forwarded: Boolean = false,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val deliveredTo: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val starredBy: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val syncStatus: String = "sent",
    val mediaClearedLocally: Boolean = false,
    val seenAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

data class LocalMediaItem(
    val id: String,
    val messageId: String,
    val conversationId: String,
    val conversationTitle: String,
    val category: String,
    val fileName: String,
    val mimeType: String,
    val localPath: String,
    val sizeBytes: Long,
    val downloadedAtMs: Long,
    val fileExists: Boolean
)

data class ConversationStorageUsage(
    val conversationId: String,
    val title: String,
    val totalBytes: Long,
    val fileCount: Int,
    val items: List<LocalMediaItem>
)

data class LocalStorageSummary(
    val totalBytes: Long = 0L,
    val databaseBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val imagesBytes: Long = 0L,
    val imagesCount: Int = 0,
    val videosBytes: Long = 0L,
    val videosCount: Int = 0,
    val audioBytes: Long = 0L,
    val audioCount: Int = 0,
    val voiceBytes: Long = 0L,
    val voiceCount: Int = 0,
    val documentsBytes: Long = 0L,
    val documentsCount: Int = 0,
    val byConversation: List<ConversationStorageUsage> = emptyList(),
    val allItems: List<LocalMediaItem> = emptyList()
) {
    val totalMediaBytes: Long
        get() = imagesBytes + videosBytes + audioBytes + voiceBytes + documentsBytes
    val totalMediaCount: Int
        get() = imagesCount + videosCount + audioCount + voiceCount + documentsCount
}

@Keep
data class Channel(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val avatarBase64: String? = null,
    val followerCount: Long = 1L,
    val discoverable: Boolean = true,
    val isVerified: Boolean = false,
    val isOfficial: Boolean = false,
    val lastPostText: String = "",
    val lastPostAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class ChannelPost(
    val id: String = "",
    val channelId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val postType: String = "text",
    val text: String = "",
    val mediaBase64: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val discoverable: Boolean = true,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class CallRecord(
    val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerUsername: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val calleeUsername: String = "",
    val participantUids: List<String> = emptyList(),
    val callType: String = "audio",
    val status: String = "ringing",
    val sdpOffer: String? = null,
    val sdpAnswer: String? = null,
    val signalingEncrypted: Boolean = false,
    val durationSec: Long = 0L,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    fun peerName(myUid: String, liveProfiles: Map<String, UserProfile> = emptyMap()): String {
        val live = liveProfiles[peerUid(myUid)]
        return live?.displayName?.takeIf { it.isNotBlank() }
            ?: if (callerId == myUid) calleeName else callerName
    }

    fun peerUsername(myUid: String, liveProfiles: Map<String, UserProfile> = emptyMap()): String {
        val live = liveProfiles[peerUid(myUid)]
        return live?.username?.takeIf { it.isNotBlank() }
            ?: if (callerId == myUid) calleeUsername else callerUsername
    }

    fun peerUid(myUid: String): String =
        if (callerId == myUid) calleeId else callerId

    fun outgoing(myUid: String): Boolean = callerId == myUid

    fun activeCall(): Boolean = status == "ringing" || status == "connecting" || status == "connected"

    fun isBusySignal(): Boolean = status == "busy" || sdpAnswer == BUSY_SIGNAL_MARKER

    fun isStaleRinging(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (status != "ringing") return false
        val createdMs = createdAt?.epochMillis ?: return false
        val ageMs = nowMs - createdMs
        return ageMs > STALE_RINGING_CUTOFF_MS
    }

    companion object {
        /** Standard voice call ringing duration (45 seconds) before disconnecting as unanswered. */
        const val RING_TIMEOUT_MS = 45_000L
        /** Ignore ancient leftover ringing rows from crashed sessions (> 5 minutes old). */
        const val STALE_RINGING_CUTOFF_MS = 300_000L
        /** Marker stored in sdp_answer when callee auto-declines because they are busy in another call. */
        const val BUSY_SIGNAL_MARKER = "__UCHAT_CALL_BUSY__"
    }
}

@Keep
data class IceCandidateRecord(
    val id: String = "",
    val callId: String = "",
    val senderId: String = "",
    val participantUids: List<String> = emptyList(),
    val candidate: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val createdAt: AppTimestamp? = null
)

enum class MainTab {
    CHATS, CHANNELS, CALLS, SETTINGS
}

enum class ChatFilter {
    ALL, UNREAD, GROUPS, ARCHIVED
}

@Keep
data class LinkedDevice(
    val id: String,
    val deviceName: String,
    val deviceType: String = "web",
    val platform: String = "Web",
    val lastActiveAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null,
    val expiresAt: AppTimestamp? = null,
    val isCurrent: Boolean = false
)

data class ScannedQrLink(
    val code: String,
    val deviceName: String = "UChat Web Browser",
    val platform: String = "Web"
)

enum class AdminTab {
    DASHBOARD, SERVICE_CHANNELS, ALL_MEMBERS, MARKETPLACE, REPORTS
}

data class AdminDashboardStats(
    val totalUsers: Long = 0L,
    val activeUsers: Long = 0L,
    val createdLast24h: Long = 0L,
    val deactiveUsers: Long = 0L,
    val blockedUsers: Long = 0L,
    val affiliateUsers: Long = 0L,
    val reservedUsernames: Long = 0L,
    val officialChannels: Long = 0L,
    val nonAdminChannels: Long = 0L,
    val openReports: Long = 0L,
    val totalReports: Long = 0L,
    val storageUsedBytes: Long = 0L,
    val storageFileCount: Long = 0L,
    val databaseUsedBytes: Long = 0L,
    val inactiveOver7Days: Long = 0L
)

data class AdminReportRecord(
    val id: String,
    val reporterId: String,
    val reporterUsername: String = "",
    val reporterDisplayName: String = "",
    val reporterAvatarUrl: String? = null,
    val reporterAbout: String = "",
    val reporterIsAffiliate: Boolean = false,
    val reporterIsBlocked: Boolean = false,
    val reporterOnline: Boolean = false,
    val reporterLastSeen: AppTimestamp? = null,
    val reporterCreatedAt: AppTimestamp? = null,
    val targetUid: String? = null,
    val targetUsername: String? = null,
    val category: String = "general",
    val details: String = "",
    val status: String = "open",
    val createdAt: AppTimestamp? = null
) {
    val isResolved: Boolean get() = status.equals("resolved", ignoreCase = true)
}

data class AdminDeviceLoginRecord(
    val deviceName: String = "",
    val ipAddress: String = "",
    val location: String = "",
    val lastSeenAt: AppTimestamp? = null
)

data class AdminMemberRecord(
    val userId: String,
    val username: String,
    val usernameLower: String,
    val displayName: String,
    val email: String = "",
    val emailVerified: Boolean = false,
    val deviceName: String = "",
    val ipAddress: String = "",
    val location: String = "",
    val lastLoginAt: AppTimestamp? = null,
    val recentDevices: List<AdminDeviceLoginRecord> = emptyList(),
    val hasServerEmailField: Boolean = true,
    val hasServerDeviceFields: Boolean = true,
    val about: String = "",
    val avatarUrl: String? = null,
    val birthday: String = "",
    val online: Boolean = false,
    val lastSeen: AppTimestamp? = null,
    val discoverable: Boolean = true,
    val showLastSeen: Boolean = true,
    val showOnline: Boolean = true,
    val showAbout: Boolean = true,
    val showProfilePhoto: Boolean = true,
    val showBirthday: Boolean = true,
    val readReceipts: Boolean = true,
    val isAdmin: Boolean = false,
    val isAffiliate: Boolean = false,
    val isServiceAccount: Boolean = false,
    val noOneCanReply: Boolean = false,
    val isBlocked: Boolean = false,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    fun hasVerifiedBadge(): Boolean = isAdmin || isAffiliate || isServiceAccount

    fun isRecentlyActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (isBlocked) return false
        if (online) return true
        val seen = lastSeen?.epochMillis ?: return false
        return (nowMs - seen) <= 7L * 24L * 60L * 60L * 1000L
    }
}

data class ReservedUsernameRecord(
    val usernameLower: String,
    val category: String = "Reserved",
    val note: String = "",
    val reservedBy: String = "",
    val createdAt: AppTimestamp? = null
)

data class AdminTesterAccount(
    val userId: String,
    val username: String,
    val displayName: String,
    val inviteToken: String,
    val note: String = "",
    val customApkUrl: String = "",
    val effectiveApkUrl: String = "",
    val isDeviceBound: Boolean = false,
    val boundDeviceName: String = "",
    val boundAt: AppTimestamp? = null,
    val downloadCount: Int = 0,
    val lastDownloadedAt: AppTimestamp? = null,
    val loginCount: Int = 0,
    val lastLoginAt: AppTimestamp? = null,
    val blockedAttempts: Int = 0,
    val lastBlockedDevice: String = "",
    val lastBlockedAt: AppTimestamp? = null,
    val isRevoked: Boolean = false,
    val expiresAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null
) {
    val invitePageUrl: String
        get() = "https://uchatsocial.pages.dev/test/$inviteToken"
}

data class TesterApkReleaseConfig(
    val versionName: String = "",
    val downloadUrl: String = "",
    val releaseNotes: String = "",
    val updatedAt: AppTimestamp? = null
)

