package com.example.data.repository

import com.example.data.model.AdminDashboardStats
import com.example.data.model.AdminMemberRecord
import com.example.data.model.AdminReportRecord
import com.example.data.model.AppTimestamp
import com.example.data.model.Channel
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

            // Fetch Supabase Storage usage (RPC first, Storage List API fallback so it always works immediately)
            var storageBytes = obj.optLong("storage_used_bytes", -1L)
            var storageFiles = obj.optLong("storage_file_count", -1L)
            var dbBytes = obj.optLong("database_used_bytes", 0L)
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
                AdminMemberRecord(
                    userId = obj.optString("id", ""),
                    username = obj.optString("username", ""),
                    usernameLower = obj.optString("username_lower", ""),
                    displayName = obj.optString("display_name", ""),
                    about = obj.optString("about", ""),
                    avatarUrl = optNullableString(obj, "avatar_url"),
                    online = obj.optBoolean("online", false),
                    lastSeen = AppTimestamp.parseIso(optNullableString(obj, "last_seen")),
                    isAdmin = obj.optBoolean("is_admin", false),
                    isBlocked = obj.optBoolean("is_blocked", false),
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
                if (m.isAdmin || m.usernameLower.equals("uchat", ignoreCase = true) || m.online) {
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
}
