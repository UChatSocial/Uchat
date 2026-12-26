package com.example.data.repository

import com.example.BuildConfig
import com.example.data.cache.LocalChatCache
import com.example.data.model.AppTimestamp
import com.example.data.model.BlockedUser
import com.example.data.model.ContactEntry
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseClient.Companion.optNullableString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")
private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{4,128}$")

class ProfileRepository(
    private val supabase: SupabaseClient,
    private val cache: LocalChatCache? = null
) {
    @Volatile
    private var lastOnlineHeartbeatUid: String? = null
    @Volatile
    private var lastOnlineHeartbeatMs: Long = 0L

    private fun requireUserId(): String = supabase.requireUserId()

    private fun nowIso(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date())

    fun validateUsernameFormat(raw: String): String? {
        val cleaned = raw.trim().lowercase()
        if (cleaned.length < 3) return "Username must be at least 3 characters."
        if (cleaned.length > 24) return "Username must be 24 characters or fewer."
        if (!USERNAME_REGEX.matches(cleaned)) return "Use only lowercase letters, numbers, and underscores."
        return null
    }

    suspend fun isUsernameAvailable(rawUsername: String): Result<Boolean> {
        val username = rawUsername.trim().lowercase()
        val formatErr = validateUsernameFormat(username)
        if (formatErr != null) return Result.failure(IllegalArgumentException(formatErr))
        return try {
            val uid = requireUserId()
            val rows = supabase.restGet(
                table = "profiles",
                queryParams = listOf(
                    "select" to "id",
                    "username_lower" to "eq.$username",
                    "limit" to "1"
                )
            )
            if (rows.length() > 0) {
                val ownerId = rows.getJSONObject(0).optString("id", "")
                return Result.success(ownerId == uid)
            }
            // Also verify the username is not reserved in the Admin Username Marketplace
            val reservedRows = runCatching {
                supabase.restGet(
                    table = "reserved_usernames",
                    queryParams = listOf(
                        "select" to "username_lower",
                        "username_lower" to "eq.$username",
                        "limit" to "1"
                    )
                )
            }.getOrNull()
            if (reservedRows != null && reservedRows.length() > 0) {
                return Result.success(false)
            }
            val rpcAvail = runCatching {
                val raw = supabase.restRpc("uchat_username_available", JSONObject().put("p_username", username)).trim()
                raw.equals("true", ignoreCase = true)
            }.getOrNull()
            Result.success(rpcAvail ?: true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun findProfileByUsername(rawUsername: String): Result<UserProfile?> {
        val clean = rawUsername.trim().removePrefix("@").lowercase()
        if (clean.isBlank() || !USERNAME_REGEX.matches(clean)) {
            return Result.success(null)
        }
        return try {
            val rows = supabase.restGet(
                table = "profiles",
                queryParams = listOf(
                    "username_lower" to "eq.$clean",
                    "limit" to "1"
                )
            )
            if (rows.length() == 0) {
                Result.success(null)
            } else {
                Result.success(parseProfile(rows.getJSONObject(0)))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeMyProfile(userId: String): Flow<UserProfile?> =
        supabase.observeTable(
            tables = setOf("profiles"),
            fallbackPollMs = 60_000L,
            initialCached = { cache?.getMyProfile(userId) }
        ) {
            val rows = supabase.restGet(
                table = "profiles",
                queryParams = listOf("id" to "eq.$userId", "limit" to "1")
            )
            if (rows.length() == 0) null else parseProfile(rows.getJSONObject(0)).also {
                cache?.putMyProfile(userId, it)
            }
        }

    fun observeDiscoverableProfiles(): Flow<List<UserProfile>> =
        observeDirectoryProfiles(includePrivate = false)

    fun observeDirectoryProfiles(includePrivate: Boolean): Flow<List<UserProfile>> =
        supabase.observeTable(
            tables = setOf("profiles"),
            fallbackPollMs = 180_000L,
            initialCached = {
                val uid = supabase.currentUserId()
                if (uid != null) cache?.getDiscoverableProfiles(uid) else null
            }
        ) {
            val queryParams = buildList {
                if (!includePrivate) {
                    add("discoverable" to "eq.true")
                }
                add("order" to "display_name_lower.asc")
                add("limit" to if (includePrivate) "300" else "100")
            }
            val rows = supabase.restGet(
                table = "profiles",
                queryParams = queryParams
            )
            List(rows.length()) { idx -> parseProfile(rows.getJSONObject(idx)) }
                .filterNot { it.isServiceNotificationAccount() }
                .also { list ->
                    supabase.currentUserId()?.let { uid -> cache?.putDiscoverableProfiles(uid, list) }
                }
        }

    fun observeProfilesByIds(userIds: List<String>): Flow<Map<String, UserProfile>> {
        val uniqueIds = userIds.filter { SAFE_ID_REGEX.matches(it) }.distinct().take(200)
        if (uniqueIds.isEmpty()) return flowOf(emptyMap())
        return supabase.observeTable(setOf("profiles"), fallbackPollMs = 60_000L) {
            buildMap {
                uniqueIds.chunked(50).forEach { batch ->
                    val rows = supabase.restGet(
                        table = "profiles",
                        queryParams = listOf(
                            "id" to "in.(${batch.joinToString(",")})"
                        )
                    )
                    for (i in 0 until rows.length()) {
                        val profile = parseProfile(rows.getJSONObject(i))
                        if (profile.userId.isNotBlank()) put(profile.userId, profile)
                    }
                }
            }
        }
    }

    fun observeSavedAccountUserIds(): Flow<List<String>> =
        kotlinx.coroutines.flow.flow {
            supabase.auth.savedAccounts.collect { accounts ->
                emit(accounts.map { it.userId })
            }
        }

    suspend fun createInitialProfile(
        rawUsername: String,
        displayName: String,
        about: String,
        avatarBase64: String?
    ): Result<Unit> {
        val username = rawUsername.trim().lowercase()
        val formatErr = validateUsernameFormat(username)
        if (formatErr != null) return Result.failure(IllegalArgumentException(formatErr))
        val cleanName = displayName.trim().take(60)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Display name is required."))
        val cleanAbout = about.trim().take(160).ifBlank { "Hey there! I am using UChat." }
        if (avatarBase64 != null && avatarBase64.length > 3_000_000) {
            return Result.failure(IllegalArgumentException("Profile photo is too large."))
        }

        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val avail = isUsernameAvailable(username).getOrElse { return Result.failure(it) }
            if (!avail) {
                return Result.failure(IllegalStateException("Username @$username is already taken."))
            }
            val storedAvatar = supabase.uploadBase64ToStorageOrFallback(
                ownerUid = uid,
                folder = "avatars",
                mediaValue = avatarBase64,
                extension = "jpg",
                contentType = "image/jpeg"
            )
            val now = nowIso()
            val profileBody = JSONObject().apply {
                put("id", uid)
                put("username", username)
                put("username_lower", username)
                put("display_name", cleanName)
                put("display_name_lower", cleanName.lowercase())
                put("about", cleanAbout)
                if (!storedAvatar.isNullOrBlank()) put("avatar_url", storedAvatar)
                put("online", true)
                put("last_seen", now)
                put("show_last_seen", true)
                put("show_online", true)
                put("show_about", true)
                put("read_receipts", true)
                put("discoverable", true)
                put("updated_at", now)
            }
            supabase.restPost("profiles", profileBody, upsert = true, onConflict = "id")

            val settingsBody = JSONObject().apply {
                put("user_id", uid)
                put("accent_hex", "#25D366")
                put("wallpaper_style", "doodle")
                put("font_scale", 1.0)
                put("msg_notif", true)
                put("group_notif", true)
                put("call_notif", true)
                put("sound_enabled", true)
                put("ringtone_name", "Default Ringtone")
                put("updated_at", now)
            }
            supabase.restPost("user_settings", settingsBody, upsert = true, onConflict = "user_id")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        currentUsername: String,
        newRawUsername: String,
        displayName: String,
        about: String,
        avatarBase64: String?,
        birthday: String? = null
    ): Result<Unit> {
        val newUsername = newRawUsername.trim().lowercase()
        val formatErr = validateUsernameFormat(newUsername)
        if (formatErr != null) return Result.failure(IllegalArgumentException(formatErr))
        val cleanName = displayName.trim().take(60)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Display name cannot be empty."))
        val cleanAbout = about.trim().take(160)
        val cleanBirthday = birthday?.trim()?.take(40)
        if (avatarBase64 != null && avatarBase64.length > 3_000_000) {
            return Result.failure(IllegalArgumentException("Profile photo is too large."))
        }

        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (BuildConfig.TESTER_ONLY_BUILD || uid.startsWith("tst_")) {
            return Result.failure(IllegalStateException("Profile editing is disabled on Exclusive Tester accounts."))
        }
        return try {
            if (newUsername != currentUsername) {
                val avail = isUsernameAvailable(newUsername).getOrElse { return Result.failure(it) }
                if (!avail) {
                    return Result.failure(IllegalStateException("Username @$newUsername is already taken."))
                }
            }
            val storedAvatar = if (avatarBase64 != null) {
                supabase.uploadBase64ToStorageOrFallback(
                    ownerUid = uid,
                    folder = "avatars",
                    mediaValue = avatarBase64,
                    extension = "jpg",
                    contentType = "image/jpeg"
                )
            } else {
                null
            }
            val now = nowIso()
            val updates = JSONObject().apply {
                put("username", newUsername)
                put("username_lower", newUsername)
                put("display_name", cleanName)
                put("display_name_lower", cleanName.lowercase())
                put("about", cleanAbout)
                if (storedAvatar != null) put("avatar_url", storedAvatar)
                put("updated_at", now)
            }
            val patched = supabase.restPatch("profiles", listOf("id" to "eq.$uid"), updates)
            if (cleanBirthday != null) {
                // Best-effort sync of optional birthday column (safe if column not yet added on backend)
                runCatching {
                    val bdayPatch = JSONObject().apply {
                        put("birthday", cleanBirthday)
                        put("updated_at", now)
                    }
                    supabase.restPatch("profiles", listOf("id" to "eq.$uid"), bdayPatch)
                }
            }
            if (patched.length() > 0) {
                val parsed = parseProfile(patched.getJSONObject(0))
                cache?.putMyProfile(
                    uid,
                    if (cleanBirthday != null && parsed.birthday.isBlank()) parsed.copy(birthday = cleanBirthday) else parsed
                )
            } else {
                cache?.getMyProfile(uid)?.let { existing ->
                    cache.putMyProfile(
                        uid,
                        existing.copy(
                            username = newUsername,
                            usernameLower = newUsername,
                            displayName = cleanName,
                            displayNameLower = cleanName.lowercase(),
                            about = cleanAbout,
                            birthday = cleanBirthday ?: existing.birthday,
                            avatarBase64 = storedAvatar ?: existing.avatarBase64
                        )
                    )
                }
            }
            supabase.notifyLocalChange("profiles", "conversations")

            // Propagate the renamed display name, username & avatar across channels, calls, and contacts (best-effort)
            runCatching {
                val channelPatch = JSONObject().apply {
                    put("owner_name", cleanName)
                    put("updated_at", now)
                }
                supabase.restPatch("channels", listOf("owner_id" to "eq.$uid"), channelPatch)
                supabase.notifyLocalChange("channels")
            }
            runCatching {
                val postPatch = JSONObject().apply {
                    put("author_name", cleanName)
                }
                supabase.restPatch("channel_posts", listOf("author_id" to "eq.$uid"), postPatch)
            }
            runCatching {
                val callerPatch = JSONObject().apply {
                    put("caller_name", cleanName)
                    put("caller_username", newUsername)
                    put("updated_at", now)
                }
                supabase.restPatch("calls", listOf("caller_id" to "eq.$uid"), callerPatch)
                val calleePatch = JSONObject().apply {
                    put("callee_name", cleanName)
                    put("callee_username", newUsername)
                    put("updated_at", now)
                }
                supabase.restPatch("calls", listOf("callee_id" to "eq.$uid"), calleePatch)
                supabase.notifyLocalChange("calls")
            }
            runCatching {
                val contactPatch = JSONObject().apply {
                    put("display_name", cleanName)
                    put("username", newUsername)
                    if (storedAvatar != null) put("avatar_url", storedAvatar)
                }
                supabase.restPatch("contacts", listOf("contact_uid" to "eq.$uid"), contactPatch)
                supabase.notifyLocalChange("contacts")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePrivacy(
        showLastSeen: Boolean,
        showOnline: Boolean,
        showAbout: Boolean,
        readReceipts: Boolean,
        discoverable: Boolean,
        showProfilePhoto: Boolean? = null,
        showBirthday: Boolean? = null
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val now = nowIso()
            val updates = JSONObject().apply {
                put("show_last_seen", showLastSeen)
                put("show_online", showOnline)
                put("show_about", showAbout)
                put("read_receipts", readReceipts)
                put("discoverable", discoverable)
                put("updated_at", now)
            }
            supabase.restPatch("profiles", listOf("id" to "eq.$uid"), updates)
            if (showProfilePhoto != null || showBirthday != null) {
                // Best-effort sync of optional privacy columns
                runCatching {
                    val extra = JSONObject().apply {
                        if (showProfilePhoto != null) put("show_profile_photo", showProfilePhoto)
                        if (showBirthday != null) put("show_birthday", showBirthday)
                        put("updated_at", now)
                    }
                    supabase.restPatch("profiles", listOf("id" to "eq.$uid"), extra)
                }
            }
            supabase.notifyLocalChange("profiles")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateNoOneCanReply(enabled: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val rpcSuccess = runCatching {
                supabase.restRpc("uchat_set_no_one_can_reply", JSONObject().put("p_enabled", enabled))
                true
            }.getOrDefault(false)
            if (!rpcSuccess) {
                val now = nowIso()
                val patch = JSONObject().apply {
                    put("no_one_can_reply", enabled)
                    put("updated_at", now)
                }
                supabase.restPatch("profiles", listOf("id" to "eq.$uid"), patch)
            }
            cache?.getMyProfile(uid)?.let { existing ->
                cache.putMyProfile(uid, existing.copy(noOneCanReply = enabled))
            }
            supabase.notifyLocalChange("profiles")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateBirthday(birthday: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (BuildConfig.TESTER_ONLY_BUILD || uid.startsWith("tst_")) {
            return Result.failure(IllegalStateException("Profile editing is disabled on Exclusive Tester accounts."))
        }
        val clean = birthday.trim().take(40)
        cache?.getMyProfile(uid)?.let { existing ->
            cache.putMyProfile(uid, existing.copy(birthday = clean))
        }
        return runCatching {
            val patch = JSONObject().apply {
                put("birthday", clean)
                put("updated_at", nowIso())
            }
            supabase.restPatch("profiles", listOf("id" to "eq.$uid"), patch)
            supabase.notifyLocalChange("profiles")
        }
    }

    suspend fun setOnlineStatus(online: Boolean): Result<Unit> {
        val uid = supabase.currentUserId() ?: return Result.success(Unit)
        val nowMs = System.currentTimeMillis()
        if (online && lastOnlineHeartbeatUid == uid && (nowMs - lastOnlineHeartbeatMs) < 20_000L) {
            return Result.success(Unit)
        }
        return try {
            val now = nowIso()
            val updates = JSONObject().apply {
                put("online", online)
                put("last_seen", now)
                put("updated_at", now)
            }
            supabase.restPatch(
                table = "profiles",
                queryParams = listOf("id" to "eq.$uid"),
                body = updates,
                returnRepresentation = false,
                broadcast = false
            )
            if (online) {
                lastOnlineHeartbeatUid = uid
                lastOnlineHeartbeatMs = nowMs
            } else {
                lastOnlineHeartbeatUid = null
                lastOnlineHeartbeatMs = 0L
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeSettings(userId: String): Flow<UserSettings> =
        supabase.observeTable(
            tables = setOf("user_settings"),
            fallbackPollMs = 120_000L,
            initialCached = { cache?.getSettings(userId) }
        ) {
            val rows = supabase.restGet(
                table = "user_settings",
                queryParams = listOf("user_id" to "eq.$userId", "limit" to "1")
            )
            val parsed = if (rows.length() == 0) UserSettings() else parseSettings(rows.getJSONObject(0))
            cache?.putSettings(userId, parsed)
            parsed
        }

    suspend fun updateSettings(settings: UserSettings): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val cleanScale = settings.fontScale.coerceIn(0.85, 1.35)
            val cleanRingtoneName = settings.ringtoneName.trim().take(80).ifBlank { "Default Ringtone" }
            val body = JSONObject().apply {
                put("user_id", uid)
                put("accent_hex", settings.accentHex.take(16))
                put("wallpaper_style", settings.wallpaperStyle.take(24))
                put("font_scale", cleanScale)
                put("msg_notif", settings.msgNotif)
                put("group_notif", settings.groupNotif)
                put("call_notif", settings.callNotif)
                put("sound_enabled", settings.soundEnabled)
                put("ringtone_name", cleanRingtoneName)
                if (settings.ringtoneUri != null) put("ringtone_uri", settings.ringtoneUri.take(500))
                put("updated_at", nowIso())
            }
            supabase.restPost("user_settings", body, upsert = true, onConflict = "user_id", returnRepresentation = false)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeContacts(userId: String): Flow<List<ContactEntry>> =
        supabase.observeTable(setOf("contacts"), fallbackPollMs = 90_000L) {
            val rows = supabase.restGet(
                table = "contacts",
                queryParams = listOf("owner_id" to "eq.$userId", "order" to "display_name.asc")
            )
            List(rows.length()) { idx -> parseContact(rows.getJSONObject(idx)) }
        }

    suspend fun addContact(profile: UserProfile): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val payload = JSONObject().apply {
                put("owner_id", uid)
                put("contact_uid", profile.userId)
                put("username", profile.username)
                put("display_name", profile.displayName.take(60))
                if (!profile.avatarBase64.isNullOrBlank()) put("avatar_url", profile.avatarBase64)
            }
            supabase.restPost("contacts", payload, upsert = true, onConflict = "owner_id,contact_uid")
            supabase.notifyLocalChange("contacts")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteContact(contactUid: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (contactUid.isBlank()) return Result.success(Unit)
        return try {
            supabase.restDelete(
                table = "contacts",
                queryParams = listOf("owner_id" to "eq.$uid", "contact_uid" to "eq.$contactUid")
            )
            supabase.notifyLocalChange("contacts")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> =
        supabase.observeTable(setOf("blocked_users"), fallbackPollMs = 90_000L) {
            val rows = supabase.restGet(
                table = "blocked_users",
                queryParams = listOf("owner_id" to "eq.$userId", "order" to "created_at.desc")
            )
            List(rows.length()) { idx -> parseBlocked(rows.getJSONObject(idx)) }
        }

    suspend fun blockUser(profile: UserProfile): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val payload = JSONObject().apply {
                put("owner_id", uid)
                put("blocked_uid", profile.userId)
                put("username", profile.username)
                put("display_name", profile.displayName.take(60))
            }
            supabase.restPost("blocked_users", payload, upsert = true, onConflict = "owner_id,blocked_uid")
            supabase.notifyLocalChange("blocked_users")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedUid: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            supabase.restDelete(
                table = "blocked_users",
                queryParams = listOf("owner_id" to "eq.$uid", "blocked_uid" to "eq.$blockedUid")
            )
            supabase.notifyLocalChange("blocked_users")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitReport(category: String, details: String, targetUid: String? = null): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanDetails = details.trim().take(4000)
        val cleanCategory = category.trim().take(40).ifBlank { "general" }
        val cleanTarget = targetUid?.trim()?.take(128)?.ifBlank { null }
        if (cleanDetails.isBlank()) return Result.failure(IllegalArgumentException("Please describe the issue."))
        return try {
            // Primary path: SECURITY DEFINER RPC (works regardless of SELECT RLS policy)
            val rpcSuccess = runCatching {
                val rpcBody = JSONObject().apply {
                    put("p_category", cleanCategory)
                    put("p_details", cleanDetails)
                    if (cleanTarget != null) put("p_target_uid", cleanTarget) else put("p_target_uid", JSONObject.NULL)
                }
                supabase.restRpc("uchat_submit_report", rpcBody)
                true
            }.getOrDefault(false)

            if (!rpcSuccess) {
                // Fallback path: direct REST insert with Prefer: return=minimal so PostgREST does NOT
                // evaluate admin-only SELECT RLS (RETURNING *) when a regular user submits a bug report.
                val payload = JSONObject().apply {
                    put("reporter_id", uid)
                    if (cleanTarget != null) put("target_uid", cleanTarget)
                    put("category", cleanCategory)
                    put("details", cleanDetails)
                }
                supabase.restPost("reports", payload, returnRepresentation = false)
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
     * Publishes this device's E2EE ECDH public key to the user's Supabase profile (best-effort so
     * older schemas without the e2ee_public_key column continue working gracefully).
     */
    suspend fun publishE2eePublicKey(userId: String, publicKeyBase64: String) {
        if (userId.isBlank() || publicKeyBase64.isBlank()) return
        runCatching {
            val body = JSONObject().apply {
                put("e2ee_public_key", publicKeyBase64)
            }
            supabase.restPatch(
                table = "profiles",
                queryParams = listOf("id" to "eq.$userId"),
                body = body,
                returnRepresentation = false,
                broadcast = false
            )
        }
    }

    /**
     * Enforces the 7-day inactivity account auto-deletion rule BEFORE updating presence/last_seen.
     * Returns Result.success(true) if the signed-in account had been inactive for >= 7 days
     * and was automatically deleted; Result.success(false) if the account is active or admin.
     */
    suspend fun checkAndDeleteIfInactiveSevenDays(userId: String): Result<Boolean> {
        if (userId.isBlank()) return Result.success(false)
        return try {
            val rows = supabase.restGet(
                table = "profiles",
                queryParams = listOf("id" to "eq.$userId", "limit" to "1")
            )
            if (rows.length() == 0) return Result.success(false)
            val profile = parseProfile(rows.getJSONObject(0))
            if (profile.isAdminAccount() || profile.isServiceNotificationAccount()) return Result.success(false)

            val lastActiveMs = maxOf(
                profile.lastSeen?.epochMillis ?: 0L,
                profile.updatedAt?.epochMillis ?: 0L,
                profile.createdAt?.epochMillis ?: 0L
            )
            val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
            if (lastActiveMs <= 0L || (System.currentTimeMillis() - lastActiveMs) < sevenDaysMs) {
                return Result.success(false)
            }

            // Account exceeded 7 days of inactivity -> delete account server-side
            val rpcDeleted = runCatching {
                supabase.restRpc("uchat_delete_own_account", JSONObject())
                true
            }.getOrDefault(false)

            if (!rpcDeleted) {
                // Best-effort cleanup of user-owned tables if RPC hasn't been deployed yet
                runCatching { supabase.restDelete("contacts", listOf("owner_id" to "eq.$userId")) }
                runCatching { supabase.restDelete("blocked_users", listOf("owner_id" to "eq.$userId")) }
                runCatching { supabase.restDelete("chat_prefs", listOf("owner_id" to "eq.$userId")) }
                runCatching { supabase.restDelete("followed_channels", listOf("owner_id" to "eq.$userId")) }
                runCatching { supabase.restDelete("user_settings", listOf("user_id" to "eq.$userId")) }
                runCatching { supabase.restDelete("profiles", listOf("id" to "eq.$userId")) }
            }
            cache?.clearUserCache(userId)
            com.example.data.security.E2eeCryptoManager.clearUserKeys(userId)
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseProfile(obj: JSONObject): UserProfile {
        val uid = obj.optString("id", "")
        return UserProfile(
            id = uid,
            userId = uid,
            username = obj.optString("username", ""),
            usernameLower = obj.optString("username_lower", ""),
            displayName = obj.optString("display_name", ""),
            displayNameLower = obj.optString("display_name_lower", ""),
            about = obj.optString("about", "Hey there! I am using UChat."),
            avatarBase64 = optNullableString(obj, "avatar_url"),
            online = obj.optBoolean("online", false),
            lastSeen = AppTimestamp.parseIso(optNullableString(obj, "last_seen")),
            showLastSeen = obj.optBoolean("show_last_seen", true),
            showOnline = obj.optBoolean("show_online", true),
            showAbout = obj.optBoolean("show_about", true),
            showProfilePhoto = obj.optBoolean("show_profile_photo", true),
            birthday = optNullableString(obj, "birthday").orEmpty(),
            showBirthday = obj.optBoolean("show_birthday", true),
            readReceipts = obj.optBoolean("read_receipts", true),
            discoverable = obj.optBoolean("discoverable", true),
            isAdmin = obj.optBoolean("is_admin", false) || obj.optString("username_lower", "").equals("uchat", ignoreCase = true),
            isAffiliate = obj.optBoolean("is_affiliate", false),
            isServiceAccount = obj.optBoolean("is_service_account", false) || uid == UserProfile.SERVICE_NOTIFICATION_UID,
            noOneCanReply = obj.optBoolean("no_one_can_reply", false) || obj.optBoolean("is_service_account", false) || uid == UserProfile.SERVICE_NOTIFICATION_UID,
            isBlocked = obj.optBoolean("is_blocked", false),
            e2eePublicKey = optNullableString(obj, "e2ee_public_key"),
            createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at")),
            updatedAt = AppTimestamp.parseIso(optNullableString(obj, "updated_at"))
        )
    }

    private fun parseSettings(obj: JSONObject): UserSettings =
        UserSettings(
            id = obj.optString("user_id", ""),
            accentHex = obj.optString("accent_hex", "#25D366"),
            wallpaperStyle = obj.optString("wallpaper_style", "doodle"),
            fontScale = obj.optDouble("font_scale", 1.0),
            msgNotif = obj.optBoolean("msg_notif", true),
            groupNotif = obj.optBoolean("group_notif", true),
            callNotif = obj.optBoolean("call_notif", true),
            soundEnabled = obj.optBoolean("sound_enabled", true),
            ringtoneName = obj.optString("ringtone_name", "Default Ringtone"),
            ringtoneUri = optNullableString(obj, "ringtone_uri"),
            createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at")),
            updatedAt = AppTimestamp.parseIso(optNullableString(obj, "updated_at"))
        )

    private fun parseContact(obj: JSONObject): ContactEntry =
        ContactEntry(
            id = obj.optString("contact_uid", ""),
            contactUid = obj.optString("contact_uid", ""),
            username = obj.optString("username", ""),
            displayName = obj.optString("display_name", ""),
            avatarBase64 = optNullableString(obj, "avatar_url"),
            createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at"))
        )

    private fun parseBlocked(obj: JSONObject): BlockedUser =
        BlockedUser(
            id = obj.optString("blocked_uid", ""),
            blockedUid = obj.optString("blocked_uid", ""),
            username = obj.optString("username", ""),
            displayName = obj.optString("display_name", ""),
            createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at"))
        )
}
