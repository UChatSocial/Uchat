package com.example.data.repository

import com.example.data.model.AdminDashboardStats
import com.example.data.model.AdminDeviceLoginRecord
import com.example.data.model.AdminMemberRecord
import com.example.data.model.AdminReportRecord
import com.example.data.model.AdminTesterAccount
import com.example.data.model.AppTimestamp
import com.example.data.model.Channel
import com.example.data.model.ReservedUsernameRecord
import com.example.data.model.TesterApkReleaseConfig
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseClient.Companion.optNullableString
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

/**
 * Repository for UChat Admin Panel operations.
 * Every operation invokes a server-verified SECURITY DEFINER Postgres RPC that validates
 * the caller's session token, admin role (@UChat), and verified 6-digit admin passcode state.
 */
class AdminRepository(
    private val supabase: SupabaseClient
) {
    suspend fun verifyPasscode(passcode: String): Result<Boolean> {
        val clean = passcode.trim()
        if (!clean.matches(Regex("^[0-9]{6}$"))) {
            return Result.success(false)
        }
        return try {
            val payload = JSONObject().put("p_passcode", clean)
            val raw = supabase.restRpc("uchat_admin_verify_passcode", payload).trim()
            Result.success(raw.equals("true", ignoreCase = true))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchDashboardStats(): Result<AdminDashboardStats> {
        return try {
            val raw = supabase.restRpc("uchat_admin_dashboard_stats", JSONObject())
            val obj = JSONObject(raw)

            // Fetch live Cloudflare R2 storage usage first (falling back to Supabase Storage if unavailable)
            var dbBytes = obj.optLong("database_used_bytes", 0L)
            val r2Stats = supabase.fetchR2StorageUsage()
            var storageBytes: Long
            var storageFiles: Long
            if (r2Stats != null) {
                storageBytes = r2Stats.first
                storageFiles = r2Stats.second
            } else {
                storageBytes = obj.optLong("storage_used_bytes", -1L)
                storageFiles = obj.optLong("storage_file_count", -1L)
                if (storageBytes < 0L || storageFiles < 0L) {
                    val rpcStorage = runCatching {
                        val sRaw = supabase.restRpc("uchat_admin_storage_stats", JSONObject())
                        JSONObject(sRaw)
                    }.getOrNull()
                    if (rpcStorage != null) {
                        storageBytes = rpcStorage.optLong("storage_used_bytes", 0L).coerceAtLeast(0L)
                        storageFiles = rpcStorage.optLong("storage_file_count", 0L).coerceAtLeast(0L)
                        dbBytes = rpcStorage.optLong("database_used_bytes", dbBytes).coerceAtLeast(0L)
                    } else {
                        val (listedBytes, listedFiles) = supabase.listBucketStorageUsage()
                        storageBytes = listedBytes
                        storageFiles = listedFiles
                    }
                }
            }

            // Count non-admin channels directly so Admin Dashboard surfaces any unauthorized channel
            val nonAdminChannelCount = runCatching {
                val rows = supabase.restGet(
                    table = "channels",
                    queryParams = listOf("discoverable" to "eq.true", "limit" to "200")
                )
                var unauthorized = 0L
                for (i in 0 until rows.length()) {
                    val ch = rows.getJSONObject(i)
                    val isOfficial = ch.optBoolean("is_official", false)
                    val isVerified = ch.optBoolean("is_verified", false)
                    if (!isOfficial && !isVerified) unauthorized++
                }
                unauthorized
            }.getOrDefault(0L)

            val inactiveCount = obj.optLong("inactive_over_7_days", -1L).let { fromRpc ->
                if (fromRpc >= 0L) fromRpc
                else obj.optLong("deactive_users", 0L).minus(obj.optLong("blocked_users", 0L)).coerceAtLeast(0L)
            }

            Result.success(
                AdminDashboardStats(
                    totalUsers = obj.optLong("total_users", 0L),
                    activeUsers = obj.optLong("active_users", 0L),
                    createdLast24h = obj.optLong("created_last_24h", 0L),
                    deactiveUsers = obj.optLong("deactive_users", 0L),
                    blockedUsers = obj.optLong("blocked_users", 0L),
                    affiliateUsers = obj.optLong("affiliate_users", 0L),
                    reservedUsernames = obj.optLong("reserved_usernames", 0L),
                    officialChannels = obj.optLong("official_channels", 0L),
                    nonAdminChannels = nonAdminChannelCount,
                    openReports = obj.optLong("open_reports", 0L),
                    totalReports = obj.optLong("total_reports", 0L),
                    storageUsedBytes = storageBytes.coerceAtLeast(0L),
                    storageFileCount = storageFiles.coerceAtLeast(0L),
                    databaseUsedBytes = dbBytes.coerceAtLeast(0L),
                    inactiveOver7Days = inactiveCount
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAllMembers(): Result<List<AdminMemberRecord>> {
        return try {
            val raw = supabase.restRpc("uchat_admin_list_members", JSONObject())
            val arr = JSONArray(raw)
            val list = List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                val uid = obj.optString("id", "")
                val devicesArr = obj.optJSONArray("recent_devices")
                val recentDevices = if (devicesArr != null) {
                    buildList {
                        for (dIdx in 0 until devicesArr.length()) {
                            val dObj = devicesArr.optJSONObject(dIdx) ?: continue
                            add(
                                AdminDeviceLoginRecord(
                                    deviceName = optNullableString(dObj, "device_name").orEmpty().trim(),
                                    ipAddress = optNullableString(dObj, "ip_address").orEmpty().trim()
                                        .takeUnless { it.equals("Unavailable", ignoreCase = true) }.orEmpty(),
                                    location = optNullableString(dObj, "location").orEmpty().trim()
                                        .takeUnless { it.equals("Unavailable", ignoreCase = true) }.orEmpty(),
                                    lastSeenAt = AppTimestamp.parseIso(optNullableString(dObj, "last_seen_at"))
                                )
                            )
                        }
                    }
                } else {
                    emptyList()
                }
                val cleanIp = optNullableString(obj, "ip_address").orEmpty().trim()
                    .takeUnless { it.equals("Unavailable", ignoreCase = true) }.orEmpty()
                val cleanLocation = optNullableString(obj, "location").orEmpty().trim()
                    .takeUnless { it.equals("Unavailable", ignoreCase = true) }.orEmpty()
                AdminMemberRecord(
                    userId = uid,
                    username = obj.optString("username", ""),
                    usernameLower = obj.optString("username_lower", ""),
                    displayName = obj.optString("display_name", ""),
                    email = optNullableString(obj, "email").orEmpty().trim(),
                    emailVerified = obj.optBoolean("email_verified", false),
                    deviceName = optNullableString(obj, "device_name").orEmpty().trim(),
                    ipAddress = cleanIp,
                    location = cleanLocation,
                    lastLoginAt = AppTimestamp.parseIso(optNullableString(obj, "last_login_at")),
                    recentDevices = recentDevices,
                    hasServerEmailField = obj.has("email"),
                    hasServerDeviceFields = obj.has("ip_address") && obj.has("device_name") && obj.has("location"),
                    about = obj.optString("about", ""),
                    birthday = optNullableString(obj, "birthday").orEmpty(),
                    avatarUrl = optNullableString(obj, "avatar_url"),
                    online = obj.optBoolean("online", false),
                    lastSeen = AppTimestamp.parseIso(optNullableString(obj, "last_seen")),
                    isAdmin = obj.optBoolean("is_admin", false),
                    isAffiliate = obj.optBoolean("is_affiliate", false),
                    isServiceAccount = obj.optBoolean("is_service_account", false) || uid == com.example.data.model.UserProfile.SERVICE_NOTIFICATION_UID,
                    noOneCanReply = obj.optBoolean("no_one_can_reply", false),
                    isBlocked = obj.optBoolean("is_blocked", false),
                    discoverable = obj.optBoolean("discoverable", true),
                    showLastSeen = obj.optBoolean("show_last_seen", true),
                    showOnline = obj.optBoolean("show_online", true),
                    showAbout = obj.optBoolean("show_about", true),
                    showProfilePhoto = obj.optBoolean("show_profile_photo", true),
                    showBirthday = obj.optBoolean("show_birthday", true),
                    readReceipts = obj.optBoolean("read_receipts", true),
                    createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at")),
                    updatedAt = AppTimestamp.parseIso(optNullableString(obj, "updated_at"))
                )
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setUserAffiliate(targetUserId: String, affiliate: Boolean): Result<Unit> {
        val cleanId = targetUserId.trim()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid user ID."))
        return try {
            val payload = JSONObject()
                .put("p_target_user_id", cleanId)
                .put("p_affiliate", affiliate)
            supabase.restRpc("uchat_admin_set_affiliate", payload)
            supabase.notifyLocalChange("profiles")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun replyToReportAsSender(
        senderUserId: String,
        recipientUserId: String,
        messageText: String,
        reportId: String? = null,
        markResolved: Boolean = false
    ): Result<String> {
        val cleanSender = senderUserId.trim()
        val cleanRecipient = recipientUserId.trim()
        val cleanText = messageText.trim().take(4000)
        if (cleanSender.isBlank() || cleanRecipient.isBlank()) {
            return Result.failure(IllegalArgumentException("Sender and recipient are required."))
        }
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Reply message cannot be empty."))
        }
        return try {
            val payload = JSONObject()
                .put("p_sender_id", cleanSender)
                .put("p_recipient_id", cleanRecipient)
                .put("p_text", cleanText)
            val raw = supabase.restRpc("uchat_admin_send_message_as", payload).trim().trim('"')
            if (markResolved && !reportId.isNullOrBlank()) {
                runCatching { updateReportStatus(reportId, "resolved") }
            }
            supabase.notifyLocalChange("conversations", "messages", "reports")
            Result.success(raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchReservedUsernames(): Result<List<ReservedUsernameRecord>> {
        return try {
            val arr = try {
                val raw = supabase.restRpc("uchat_admin_list_reserved_usernames", JSONObject())
                JSONArray(raw)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                supabase.restGet(
                    table = "reserved_usernames",
                    queryParams = listOf("order" to "created_at.desc", "limit" to "500")
                )
            }
            val list = List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                ReservedUsernameRecord(
                    usernameLower = obj.optString("username_lower", obj.optString("username", "")),
                    category = obj.optString("category", "Reserved").ifBlank { "Reserved" },
                    note = obj.optString("note", ""),
                    reservedBy = optNullableString(obj, "reserved_by").orEmpty(),
                    createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at"))
                )
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reserveUsernames(
        usernames: List<String>,
        category: String,
        note: String
    ): Result<Int> {
        val cleaned = usernames
            .map { it.trim().removePrefix("@").lowercase() }
            .filter { it.matches(Regex("^[a-z0-9_]{3,24}$")) }
            .distinct()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter at least one valid username (3–24 letters, numbers, or _)."))
        }
        val cleanCategory = category.trim().take(32).ifBlank { "Reserved" }
        val cleanNote = note.trim().take(240)
        return try {
            val arr = JSONArray()
            cleaned.forEach { arr.put(it) }
            val payload = JSONObject()
                .put("p_usernames", arr)
                .put("p_category", cleanCategory)
                .put("p_note", cleanNote)
            val raw = supabase.restRpc("uchat_admin_reserve_usernames", payload).trim()
            val count = raw.toIntOrNull() ?: cleaned.size
            supabase.notifyLocalChange("reserved_usernames")
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun releaseReservedUsername(username: String): Result<Unit> {
        val clean = username.trim().removePrefix("@").lowercase()
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Invalid username."))
        return try {
            val payload = JSONObject().put("p_username", clean)
            supabase.restRpc("uchat_admin_release_reserved_username", payload)
            supabase.notifyLocalChange("reserved_usernames")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun takeoverUserUsername(
        targetUserId: String,
        oldUsername: String = "",
        newUsername: String,
        category: String,
        note: String,
        reserveOld: Boolean = true,
        notifyUser: Boolean = true,
        noticeSenderUserId: String? = null,
        customNoticeText: String? = null
    ): Result<String> {
        val cleanTarget = targetUserId.trim()
        val cleanNew = newUsername.trim().removePrefix("@").lowercase()
        val cleanSenderId = noticeSenderUserId?.trim()?.takeIf { it.isNotBlank() }
        if (cleanTarget.isBlank()) return Result.failure(IllegalArgumentException("Invalid user ID."))
        if (cleanNew.isNotBlank() && !cleanNew.matches(Regex("^[a-z0-9_]{3,24}$"))) {
            return Result.failure(IllegalArgumentException("Replacement username must be 3–24 lowercase letters, numbers, or _."))
        }
        return try {
            val useServiceNotification = notifyUser && cleanSenderId == null
            val payload = JSONObject()
                .put("p_target_user_id", cleanTarget)
                .put("p_new_username", cleanNew)
                .put("p_category", category.trim().take(32).ifBlank { "Legal" })
                .put("p_note", note.trim().take(240))
                .put("p_reserve_old", reserveOld)
                .put("p_notify_user", useServiceNotification)
            val raw = supabase.restRpc("uchat_admin_takeover_username", payload)
            val obj = JSONObject(raw)
            val assigned = obj.optString("new_username", cleanNew)

            if (notifyUser && cleanSenderId != null) {
                val cleanOld = oldUsername.trim().removePrefix("@")
                val defaultNotice = buildString {
                    append("[b]Official Username Notice[/b]\n\n")
                    if (cleanOld.isNotBlank()) {
                        append("Your previous username @$cleanOld has been retained by UChat Administration")
                    } else {
                        append("Your previous username has been retained by UChat Administration")
                    }
                    if (assigned.isNotBlank()) {
                        append(" and your account has been reassigned to [b]@$assigned[/b].")
                    } else {
                        append(".")
                    }
                    val trimmedNote = note.trim()
                    if (trimmedNote.isNotBlank()) {
                        append("\n\nReason: $trimmedNote")
                    }
                }
                val finalNotice = customNoticeText?.trim()?.takeIf { it.isNotBlank() } ?: defaultNotice
                runCatching {
                    val msgPayload = JSONObject()
                        .put("p_sender_id", cleanSenderId)
                        .put("p_recipient_id", cleanTarget)
                        .put("p_text", finalNotice.take(4000))
                    supabase.restRpc("uchat_admin_send_message_as", msgPayload)
                }
            }

            supabase.notifyLocalChange("profiles", "reserved_usernames", "conversations", "messages")
            Result.success(assigned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setUserBlocked(targetUserId: String, blocked: Boolean): Result<Unit> {
        val cleanId = targetUserId.trim()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid user ID."))
        return try {
            val payload = JSONObject()
                .put("p_target_user_id", cleanId)
                .put("p_blocked", blocked)
            supabase.restRpc("uchat_admin_set_user_blocked", payload)
            supabase.notifyLocalChange("profiles")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccount(targetUserId: String): Result<Unit> {
        val cleanId = targetUserId.trim()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid user ID."))
        return try {
            val payload = JSONObject().put("p_target_user_id", cleanId)
            supabase.restRpc("uchat_admin_delete_user", payload)
            supabase.notifyLocalChange("profiles", "contacts", "blocked_users")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createOfficialServiceChannel(
        name: String,
        description: String,
        avatarBase64: String?
    ): Result<Channel> {
        val uid = try { supabase.requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = name.trim().take(80)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Service channel name is required."))
        }
        return try {
            val storedAvatar = if (!avatarBase64.isNullOrBlank()) {
                supabase.uploadBase64ToStorageOrFallback(
                    ownerUid = uid,
                    folder = "channels",
                    mediaValue = avatarBase64,
                    extension = "jpg",
                    contentType = "image/jpeg"
                )
            } else {
                null
            }
            val payload = JSONObject().apply {
                put("p_name", cleanName)
                put("p_description", description.trim().take(300))
                if (!storedAvatar.isNullOrBlank()) put("p_avatar_url", storedAvatar)
                else put("p_avatar_url", JSONObject.NULL)
            }
            val raw = supabase.restRpc("uchat_admin_create_service_channel", payload)
            val obj = JSONObject(raw)
            val channel = Channel(
                id = obj.optString("id", ""),
                name = obj.optString("name", cleanName),
                description = obj.optString("description", description.trim()),
                ownerId = obj.optString("owner_id", uid),
                ownerName = obj.optString("owner_name", "UChat"),
                avatarBase64 = optNullableString(obj, "avatar_url"),
                followerCount = obj.optLong("follower_count", 1L),
                discoverable = obj.optBoolean("discoverable", true),
                isVerified = obj.optBoolean("is_verified", true),
                isOfficial = obj.optBoolean("is_official", true),
                lastPostText = obj.optString("last_post_text", ""),
                lastPostAt = AppTimestamp.parseIso(optNullableString(obj, "last_post_at")),
                createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at")),
                updatedAt = AppTimestamp.parseIso(optNullableString(obj, "updated_at"))
            )
            supabase.notifyLocalChange("channels", "followed_channels")
            Result.success(channel)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAllReports(): Result<List<AdminReportRecord>> {
        return try {
            val arr = try {
                val raw = supabase.restRpc("uchat_admin_list_reports", JSONObject())
                JSONArray(raw)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Graceful fallback if the admin reports RPC hasn't been executed yet in Supabase
                supabase.restGet(
                    table = "reports",
                    queryParams = listOf(
                        "order" to "created_at.desc",
                        "limit" to "200"
                    )
                )
            }
            val list = List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                AdminReportRecord(
                    id = obj.optString("id", ""),
                    reporterId = obj.optString("reporter_id", ""),
                    reporterUsername = obj.optString("reporter_username", ""),
                    reporterDisplayName = obj.optString("reporter_display_name", ""),
                    reporterAvatarUrl = optNullableString(obj, "reporter_avatar_url"),
                    reporterAbout = obj.optString("reporter_about", ""),
                    reporterIsAffiliate = obj.optBoolean("reporter_is_affiliate", false),
                    reporterIsBlocked = obj.optBoolean("reporter_is_blocked", false),
                    reporterOnline = obj.optBoolean("reporter_online", false),
                    reporterLastSeen = AppTimestamp.parseIso(optNullableString(obj, "reporter_last_seen")),
                    reporterCreatedAt = AppTimestamp.parseIso(optNullableString(obj, "reporter_created_at")),
                    targetUid = optNullableString(obj, "target_uid"),
                    targetUsername = optNullableString(obj, "target_username"),
                    category = obj.optString("category", "general"),
                    details = obj.optString("details", ""),
                    status = obj.optString("status", "open").ifBlank { "open" },
                    createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at"))
                )
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(reportId: String, status: String): Result<Unit> {
        val cleanId = reportId.trim()
        val normalized = if (status.equals("resolved", ignoreCase = true)) "resolved" else "open"
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid report ID."))
        return try {
            try {
                val payload = JSONObject()
                    .put("p_report_id", cleanId)
                    .put("p_status", normalized)
                supabase.restRpc("uchat_admin_update_report_status", payload)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                supabase.restPatch(
                    table = "reports",
                    queryParams = listOf("id" to "eq.$cleanId"),
                    body = JSONObject().put("status", normalized)
                )
            }
            supabase.notifyLocalChange("reports")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteReport(reportId: String): Result<Unit> {
        val cleanId = reportId.trim()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid report ID."))
        return try {
            try {
                val payload = JSONObject().put("p_report_id", cleanId)
                supabase.restRpc("uchat_admin_delete_report", payload)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                supabase.restDelete(
                    table = "reports",
                    queryParams = listOf("id" to "eq.$cleanId")
                )
            }
            supabase.notifyLocalChange("reports")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes a channel (and all its posts) from Supabase.
     * Uses SECURITY DEFINER RPC when available, and falls back to REST deletion + hiding
     * (discoverable = false) so unauthorized channels disappear immediately on live DBs too.
     */
    suspend fun deleteChannel(channelId: String): Result<Unit> {
        val cleanId = channelId.trim()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid channel ID."))
        return try {
            val rpcOk = runCatching {
                supabase.restRpc("uchat_admin_delete_channel", JSONObject().put("p_channel_id", cleanId))
                true
            }.getOrDefault(false)

            if (!rpcOk) {
                runCatching {
                    supabase.restDelete("channel_posts", listOf("channel_id" to "eq.$cleanId"))
                }
                runCatching {
                    supabase.restDelete("channels", listOf("id" to "eq.$cleanId"))
                }
                // Also mark discoverable = false in case DELETE RLS policy isn't deployed yet
                runCatching {
                    supabase.restPatch(
                        "channels",
                        listOf("id" to "eq.$cleanId"),
                        JSONObject().put("discoverable", false)
                    )
                }
            }
            supabase.notifyLocalChange("channels", "channel_posts", "followed_channels")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Finds and deletes every channel created by a non-admin user (not official/verified).
     * Returns the number of unauthorized channels removed.
     */
    suspend fun purgeNonAdminChannels(): Result<Int> {
        return try {
            val rpcRemoved = runCatching {
                val raw = supabase.restRpc("uchat_admin_purge_non_admin_channels", JSONObject()).trim()
                raw.toIntOrNull()
            }.getOrNull()
            if (rpcRemoved != null) {
                if (rpcRemoved > 0) {
                    supabase.notifyLocalChange("channels", "channel_posts", "followed_channels")
                }
                return Result.success(rpcRemoved)
            }

            val rows = supabase.restGet(
                table = "channels",
                queryParams = listOf("discoverable" to "eq.true", "limit" to "200")
            )
            var removed = 0
            for (i in 0 until rows.length()) {
                val obj = rows.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val isOfficial = obj.optBoolean("is_official", false)
                val isVerified = obj.optBoolean("is_verified", false)
                if (id.isNotBlank() && !isOfficial && !isVerified) {
                    if (deleteChannel(id).isSuccess) {
                        removed++
                    }
                }
            }
            Result.success(removed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Deletes all non-admin accounts that have been inactive for >= [inactiveDays] days (default 7).
     */
    suspend fun purgeInactiveAccounts(inactiveDays: Int = 7): Result<Int> {
        val safeDays = inactiveDays.coerceAtLeast(1)
        return try {
            val rpcDeleted = runCatching {
                val raw = supabase.restRpc(
                    "uchat_admin_purge_inactive_accounts",
                    JSONObject().put("p_inactive_days", safeDays)
                ).trim()
                raw.toIntOrNull()
            }.getOrNull()
            if (rpcDeleted != null) {
                if (rpcDeleted > 0) {
                    supabase.notifyLocalChange("profiles", "contacts", "blocked_users")
                }
                return Result.success(rpcDeleted)
            }

            val members = fetchAllMembers().getOrThrow()
            val cutoffMs = System.currentTimeMillis() - (safeDays.toLong() * 24L * 60L * 60L * 1000L)
            val staleMembers = members.filter { m ->
                if (m.isAdmin || m.isServiceAccount || m.usernameLower.equals("uchat", ignoreCase = true) || m.online) {
                    false
                } else {
                    val lastMs = maxOf(m.lastSeen?.epochMillis ?: 0L, m.createdAt?.epochMillis ?: 0L)
                    lastMs in 1L..cutoffMs
                }
            }
            var deletedCount = 0
            for (member in staleMembers) {
                if (deleteUserAccount(member.userId).isSuccess) {
                    deletedCount++
                }
            }
            Result.success(deletedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------------
    // Exclusive Early Tester IDs & Per-Account APK Invite Links
    // ------------------------------------------------------------------------

    private fun parseTesterAccount(obj: JSONObject): AdminTesterAccount {
        return AdminTesterAccount(
            userId = obj.optString("user_id", ""),
            username = obj.optString("username", ""),
            displayName = obj.optString("display_name", ""),
            inviteToken = obj.optString("invite_token", ""),
            note = obj.optString("note", ""),
            customApkUrl = obj.optString("custom_apk_url", ""),
            effectiveApkUrl = obj.optString("effective_apk_url", ""),
            isDeviceBound = obj.optBoolean("is_device_bound", false),
            boundDeviceName = obj.optString("bound_device_name", ""),
            boundAt = AppTimestamp.parseIso(optNullableString(obj, "bound_at")),
            downloadCount = obj.optInt("download_count", 0),
            lastDownloadedAt = AppTimestamp.parseIso(optNullableString(obj, "last_downloaded_at")),
            loginCount = obj.optInt("login_count", 0),
            lastLoginAt = AppTimestamp.parseIso(optNullableString(obj, "last_login_at")),
            blockedAttempts = obj.optInt("blocked_attempts", 0),
            lastBlockedDevice = obj.optString("last_blocked_device", ""),
            lastBlockedAt = AppTimestamp.parseIso(optNullableString(obj, "last_blocked_at")),
            isRevoked = obj.optBoolean("is_revoked", false),
            expiresAt = AppTimestamp.parseIso(optNullableString(obj, "expires_at")),
            createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at"))
        )
    }

    suspend fun fetchTesterAccounts(): Result<List<AdminTesterAccount>> {
        return try {
            val raw = supabase.restRpc("uchat_admin_list_tester_accounts", JSONObject()).trim()
            val arr = if (raw.startsWith("[")) JSONArray(raw) else JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val parsed = parseTesterAccount(obj)
                    if (parsed.userId.isNotBlank() && parsed.inviteToken.isNotBlank()) {
                        add(parsed)
                    }
                }
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createTesterAccount(
        username: String,
        displayName: String,
        password: String,
        note: String = "",
        customApkUrl: String = ""
    ): Result<AdminTesterAccount> {
        val cleanUser = username.trim().removePrefix("@").lowercase()
        if (!cleanUser.matches(Regex("^[a-z0-9_]{3,24}$"))) {
            return Result.failure(IllegalArgumentException("Username must be 3–24 lowercase letters, numbers, or underscores."))
        }
        val cleanPass = password
        if (cleanPass.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        val cleanApk = customApkUrl.trim()
        if (cleanApk.isNotBlank() && !cleanApk.matches(Regex("^https?://.+", RegexOption.IGNORE_CASE))) {
            return Result.failure(IllegalArgumentException("Custom APK link must start with https:// or http://"))
        }
        return try {
            val payload = JSONObject()
                .put("p_username", cleanUser)
                .put("p_display_name", displayName.trim().ifBlank { cleanUser }.take(60))
                .put("p_password", cleanPass)
                .put("p_note", note.trim().take(200))
                .put("p_custom_apk_url", cleanApk.take(1000))
            val raw = supabase.restRpc("uchat_admin_create_tester_account", payload)
            val obj = JSONObject(raw)
            supabase.notifyLocalChange("profiles")
            Result.success(parseTesterAccount(obj))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resetTesterDevice(targetUserId: String): Result<Unit> {
        val cleanId = targetUserId.trim()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid tester user ID."))
        return try {
            supabase.restRpc(
                "uchat_admin_reset_tester_device",
                JSONObject().put("p_target_user_id", cleanId)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setTesterRevoked(targetUserId: String, revoked: Boolean): Result<Unit> {
        val cleanId = targetUserId.trim()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid tester user ID."))
        return try {
            supabase.restRpc(
                "uchat_admin_set_tester_revoked",
                JSONObject()
                    .put("p_target_user_id", cleanId)
                    .put("p_revoked", revoked)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTesterAccount(targetUserId: String): Result<Unit> {
        val cleanId = targetUserId.trim()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid tester user ID."))
        return try {
            supabase.restRpc(
                "uchat_admin_delete_tester_account",
                JSONObject().put("p_target_user_id", cleanId)
            )
            supabase.notifyLocalChange("profiles")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchTesterApkRelease(): Result<TesterApkReleaseConfig?> {
        return try {
            val raw = supabase.restRpc("uchat_get_tester_apk_release", JSONObject()).trim()
            if (raw.isBlank() || raw == "null") {
                return Result.success(null)
            }
            val obj = JSONObject(raw)
            val url = obj.optString("download_url", "").trim()
            if (url.isBlank()) {
                Result.success(null)
            } else {
                Result.success(
                    TesterApkReleaseConfig(
                        versionName = obj.optString("version_name", ""),
                        downloadUrl = url,
                        releaseNotes = obj.optString("release_notes", ""),
                        updatedAt = AppTimestamp.parseIso(optNullableString(obj, "updated_at"))
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveTesterApkRelease(
        downloadUrl: String,
        versionName: String = "Tester Build",
        releaseNotes: String = ""
    ): Result<TesterApkReleaseConfig> {
        val cleanUrl = downloadUrl.trim()
        if (!cleanUrl.matches(Regex("^https?://.+", RegexOption.IGNORE_CASE))) {
            return Result.failure(IllegalArgumentException("Tester APK download link must start with https:// or http://"))
        }
        return try {
            val payload = JSONObject()
                .put("p_download_url", cleanUrl.take(1000))
                .put("p_version_name", versionName.trim().ifBlank { "Tester Build" }.take(64))
                .put("p_release_notes", releaseNotes.trim().take(500))
            val raw = supabase.restRpc("uchat_admin_set_tester_apk_release", payload)
            val obj = JSONObject(raw)
            Result.success(
                TesterApkReleaseConfig(
                    versionName = obj.optString("version_name", ""),
                    downloadUrl = obj.optString("download_url", cleanUrl),
                    releaseNotes = obj.optString("release_notes", ""),
                    updatedAt = AppTimestamp.parseIso(optNullableString(obj, "updated_at"))
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    val tableChanges: kotlinx.coroutines.flow.SharedFlow<String>
        get() = supabase.tableChanges

    suspend fun fetchChristmasBannerEnabled(): Result<Boolean> {
        return try {
            val raw = supabase.restRpc("uchat_get_seasonal_ui", JSONObject()).trim()
            if (raw.isBlank() || raw == "null") {
                return Result.success(true)
            }
            val obj = JSONObject(raw)
            val enabled = if (obj.has("christmas_header_enabled")) {
                obj.optBoolean("christmas_header_enabled", true)
            } else {
                true
            }
            Result.success(enabled)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Fallback to direct REST select in case the table exists without the RPC
            try {
                val arr = supabase.restGet(
                    "app_seasonal_ui",
                    listOf(
                        "select" to "christmas_header_enabled",
                        "id" to "eq.default",
                        "limit" to "1"
                    )
                )
                if (arr.length() > 0) {
                    Result.success(arr.getJSONObject(0).optBoolean("christmas_header_enabled", true))
                } else {
                    Result.failure(e)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun setChristmasBannerEnabled(enabled: Boolean): Result<Boolean> {
        return try {
            val payload = JSONObject().put("p_enabled", enabled)
            val raw = supabase.restRpc("uchat_admin_set_christmas_banner", payload).trim()
            val saved = runCatching {
                JSONObject(raw).optBoolean("christmas_header_enabled", enabled)
            }.getOrDefault(enabled)
            supabase.notifyLocalChange("app_seasonal_ui")
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchPublicUpdateRollout(): Result<PublicUpdateRollout?> {
        return try {
            val raw = supabase.restRpc("uchat_get_public_rollout_build", JSONObject()).trim()
            if (raw.isBlank() || raw == "null") {
                return Result.success(null)
            }
            val obj = JSONObject(raw)
            val build = obj.optInt("build_number", 0)
            if (build <= 0) {
                Result.success(null)
            } else {
                Result.success(
                    PublicUpdateRollout(
                        buildNumber = build,
                        versionName = obj.optString("version_name", "Build #$build").ifBlank { "Build #$build" },
                        releaseNotes = obj.optString("release_notes", ""),
                        updatedAt = optNullableString(obj, "updated_at")
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Fallback to direct REST select in case the table row exists without the RPC
            try {
                val arr = supabase.restGet(
                    "app_releases",
                    listOf(
                        "select" to "build_number,version_name,release_notes,updated_at",
                        "id" to "eq.public_rollout",
                        "limit" to "1"
                    )
                )
                if (arr.length() > 0) {
                    val obj = arr.getJSONObject(0)
                    val build = obj.optInt("build_number", 0)
                    if (build <= 0) {
                        Result.success(null)
                    } else {
                        Result.success(
                            PublicUpdateRollout(
                                buildNumber = build,
                                versionName = obj.optString("version_name", "Build #$build").ifBlank { "Build #$build" },
                                releaseNotes = obj.optString("release_notes", ""),
                                updatedAt = optNullableString(obj, "updated_at")
                            )
                        )
                    }
                } else {
                    Result.failure(e)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun pushUpdateForAll(
        buildNumber: Int,
        versionName: String,
        releaseNotes: String = ""
    ): Result<PublicUpdateRollout> {
        return try {
            val payload = JSONObject()
                .put("p_build_number", buildNumber)
                .put("p_version_name", versionName)
                .put("p_release_notes", releaseNotes)
            val raw = supabase.restRpc("uchat_admin_push_update_for_all", payload).trim()
            val obj = if (raw.isNotBlank() && raw != "null") JSONObject(raw) else JSONObject()
            val savedBuild = obj.optInt("build_number", buildNumber).coerceAtLeast(1)
            val savedVer = obj.optString("version_name", versionName).ifBlank { "Build #$savedBuild" }
            val savedNotes = obj.optString("release_notes", releaseNotes)
            supabase.notifyLocalChange("app_releases")
            Result.success(
                PublicUpdateRollout(
                    buildNumber = savedBuild,
                    versionName = savedVer,
                    releaseNotes = savedNotes,
                    updatedAt = optNullableString(obj, "updated_at")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

data class PublicUpdateRollout(
    val buildNumber: Int,
    val versionName: String,
    val releaseNotes: String = "",
    val updatedAt: String? = null
)

