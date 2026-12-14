package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.data.ServiceNotificationManager
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.UChatDatabase
import com.example.data.model.AppTimestamp
import com.example.data.model.LinkedDevice
import com.example.data.model.ScannedQrLink
import com.example.data.model.UserProfile
import com.example.data.security.E2eeCryptoManager
import com.example.data.supabase.SupabaseClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val LINK_REPO_TAG = "LinkedDeviceRepo"
private const val MAX_SYNC_CONVERSATIONS = 60
private const val MAX_SYNC_MESSAGES_PER_CONV = 250
private const val MAX_SYNC_TOTAL_MESSAGES = 1800
private const val SYNC_BATCH_SIZE = 75
private const val MAX_SYNC_INLINE_THUMBS = 20

data class HistorySyncState(
    val inProgress: Boolean = false,
    val deviceName: String = "",
    val sentBatches: Int = 0,
    val totalBatches: Int = 0,
    val syncedMessages: Int = 0,
    val statusText: String? = null
)

class LinkedDeviceRepository(
    private val supabase: SupabaseClient,
    private val database: UChatDatabase? = null,
    private val appContext: Context? = null
) {
    suspend fun listLinkedDevices(): Result<List<LinkedDevice>> = runCatching {
        val raw = supabase.restRpc("uchat_list_linked_devices", JSONObject())
        val arr = if (raw.isBlank() || raw == "null") JSONArray() else JSONArray(raw)
        List(arr.length()) { idx -> parseLinkedDevice(arr.getJSONObject(idx)) }
    }

    suspend fun approveQrLink(
        code: String,
        customDeviceName: String? = null
    ): Result<LinkedDevice> = runCatching {
        if (BuildConfig.TESTER_ONLY_BUILD || supabase.currentUserId().orEmpty().startsWith("tst_")) {
            throw IllegalStateException("Linked Devices is disabled on Exclusive Tester accounts.")
        }
        val cleanedCode = normalizeCode(code)
            ?: throw IllegalArgumentException("Invalid UChat Web QR or pairing code.")
        val loginInfo = appContext?.let { ctx ->
            kotlinx.coroutines.withTimeoutOrNull(2_500L) {
                runCatching { ServiceNotificationManager.collectLoginContextInfo(ctx) }.getOrNull()
            } ?: ServiceNotificationManager.buildLocalFallbackLoginContext(ctx)
        }
        val now = Date()
        val fallbackDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(now)
        val fallbackTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val fullBody = JSONObject().apply {
            put("p_code", cleanedCode)
            if (!customDeviceName.isNullOrBlank()) {
                put("p_custom_device_name", sanitizeLabel(customDeviceName, 60))
            }
            put("p_ip_address", loginInfo?.ipAddress ?: "Unavailable")
            put("p_location", loginInfo?.location ?: "Unavailable")
            put("p_login_date", loginInfo?.loginDate ?: fallbackDate)
            put("p_login_time", loginInfo?.loginTime ?: fallbackTime)
        }
        var serverAlertSent = true
        val raw = runCatching {
            supabase.restRpc("uchat_approve_qr_link", fullBody)
        }.recoverCatching { err ->
            val msg = err.message.orEmpty().lowercase(Locale.US)
            if (msg.contains("could not find the function") || msg.contains("p_ip_address")) {
                serverAlertSent = false
                val legacyBody = JSONObject().apply {
                    put("p_code", cleanedCode)
                    if (!customDeviceName.isNullOrBlank()) {
                        put("p_custom_device_name", sanitizeLabel(customDeviceName, 60))
                    }
                }
                supabase.restRpc("uchat_approve_qr_link", legacyBody)
            } else {
                throw err
            }
        }.getOrThrow()

        val parsed = JSONObject(raw)
        val linked = parseLinkedDevice(parsed)
        val deliveredByServer = serverAlertSent && parsed.optBoolean("web_alert_sent", true)
        val ctx = appContext
        if (!deliveredByServer && ctx != null) {
            runCatching {
                ServiceNotificationManager.recordLoginAndNotify(
                    context = ctx,
                    supabase = supabase,
                    isExplicitLogin = true,
                    customDeviceName = "${linked.deviceName} (UChat Web)",
                    preCollectedInfo = loginInfo
                )
            }
        }
        supabase.notifyLocalChange("conversations", "messages", "chat_prefs")
        linked
    }

    suspend fun revokeLinkedDevice(sessionId: String): Result<Boolean> = runCatching {
        val cleanId = sessionId.trim()
        require(UUID_REGEX.matches(cleanId)) { "Invalid session identifier." }
        val body = JSONObject().put("p_session_id", cleanId)
        val raw = supabase.restRpc("uchat_revoke_linked_device", body).trim()
        raw.equals("true", ignoreCase = true)
    }

    suspend fun revokeAllWebDevices(): Result<Int> = runCatching {
        val raw = supabase.restRpc("uchat_revoke_all_web_devices", JSONObject()).trim()
        raw.toIntOrNull() ?: 0
    }

    /**
     * WhatsApp Web-style one-time Phone -> Web history transfer.
     * Reads conversations & locally retained messages (including messages already pruned from
     * Supabase after delivery) directly from Android Room SQLite and pushes compact,
     * session-bound ephemeral chunks that the linked browser imports into IndexedDB and
     * immediately deletes from Supabase (auto-expiring after 10 minutes otherwise).
     */
    suspend fun syncLocalHistoryToWebSession(
        userId: String,
        targetSessionId: String,
        onProgress: (sentBatches: Int, totalBatches: Int, totalMessages: Int) -> Unit = { _, _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val db = database ?: return@runCatching 0
            val cleanSessionId = targetSessionId.trim()
            require(UUID_REGEX.matches(cleanSessionId)) { "Invalid web session ID." }

            val convEntities = db.conversationDao()
                .getConversationsSync(userId)
                .take(MAX_SYNC_CONVERSATIONS)

            // Build per-conversation derived AES-256 E2EE keys (including ECDH v1 keys derived
            // on-device without ever exporting the user's private key) so the linked Web browser
            // can decrypt live E2EE text, .enc images, audio, and PDF/document attachments.
            val e2eeKeysJson = buildDirectE2eeKeysForWeb(userId, convEntities)

            if (convEntities.isEmpty() && e2eeKeysJson.length() == 0) {
                return@runCatching 0
            }

            val allMessages = mutableListOf<MessageEntity>()
            for (conv in convEntities) {
                val remaining = MAX_SYNC_TOTAL_MESSAGES - allMessages.size
                if (remaining <= 0) break
                val limitForConv = minOf(MAX_SYNC_MESSAGES_PER_CONV, remaining)
                val convMsgs = db.messageDao()
                    .getMessagesForConversationSync(userId, conv.id)
                    .takeLast(limitForConv)
                allMessages.addAll(convMsgs)
            }

            val convJsonArray = JSONArray().apply {
                convEntities.forEach { put(conversationEntityToSyncJson(it)) }
            }

            val chunks = if (allMessages.isEmpty()) {
                listOf(emptyList())
            } else {
                allMessages.chunked(SYNC_BATCH_SIZE)
            }

            val totalBatches = chunks.size
            val totalMessageCount = allMessages.size
            var inlineThumbBudget = MAX_SYNC_INLINE_THUMBS

            chunks.forEachIndexed { batchIdx, batchMsgs ->
                val msgsArray = JSONArray()
                for (msg in batchMsgs) {
                    val includeThumb = msg.messageType == "image" &&
                        !msg.deleted &&
                        msg.serverPruned &&
                        !msg.localMediaPath.isNullOrBlank() &&
                        inlineThumbBudget > 0
                    val inlineThumb = if (includeThumb) {
                        buildCompactImagePreviewDataUrl(msg.localMediaPath)?.also {
                            inlineThumbBudget -= 1
                        }
                    } else {
                        null
                    }
                    msgsArray.put(messageEntityToSyncJson(msg, inlineThumb))
                }

                val payload = JSONObject().apply {
                    if (batchIdx == 0) {
                        put("conversations", convJsonArray)
                        if (e2eeKeysJson.length() > 0) {
                            put("e2ee_keys", e2eeKeysJson)
                        }
                    } else {
                        put("conversations", JSONArray())
                    }
                    put("messages", msgsArray)
                }

                val rpcBody = JSONObject().apply {
                    put("p_target_session_id", cleanSessionId)
                    put("p_batch_index", batchIdx)
                    put("p_total_batches", totalBatches)
                    put("p_payload", payload)
                }

                supabase.restRpc("uchat_push_history_sync_batch", rpcBody)
                onProgress(batchIdx + 1, totalBatches, totalMessageCount)
            }

            // Signal connected web browser over Supabase Realtime to pull & immediately delete chunks
            supabase.notifyLocalChange("history_sync_batches")
            totalMessageCount
        }.onFailure { err ->
            Log.w(LINK_REPO_TAG, "History sync to web skipped: ${err.message}")
        }
    }

    /**
     * Derives the active 32-byte AES-256 conversation key (preferring ECDH v1 when the peer has
     * published an ECDH public key, falling back to deterministic v2) for each 1:1 direct chat
     * so linked UChat Web browsers can decrypt messages and .enc media/documents seamlessly.
     * The user's ECDH private key never leaves the Android device.
     */
    private suspend fun buildDirectE2eeKeysForWeb(
        userId: String,
        localConvs: List<ConversationEntity>
    ): JSONObject {
        val out = JSONObject()
        // Map conversationId -> peerUid from local Room cache + remote Supabase direct conversations
        val directPeersByConv = linkedMapOf<String, String>()

        fun registerDirectConv(convId: String, memberUids: List<String>) {
            val distinct = memberUids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            if (distinct.size != 2 || userId !in distinct) return
            val peerUid = distinct.firstOrNull { it != userId } ?: return
            if (peerUid == UserProfile.SERVICE_NOTIFICATION_UID || peerUid == userId) return
            directPeersByConv[convId] = peerUid
        }

        for (c in localConvs) {
            if (!c.kind.equals("direct", ignoreCase = true)) continue
            val arr = parseJsonArrayOrEmpty(c.memberUidsJson)
            val members = List(arr.length()) { idx -> arr.optString(idx, "") }
            registerDirectConv(c.id, members)
        }

        // Also include recent remote direct conversations not yet in local Room cache
        runCatching {
            val remoteConvs = supabase.restGet(
                table = "conversations",
                queryParams = listOf(
                    "select" to "id,kind,member_uids",
                    "kind" to "eq.direct",
                    "member_uids" to "cs.{\"$userId\"}",
                    "limit" to "60"
                )
            )
            for (i in 0 until remoteConvs.length()) {
                val obj = remoteConvs.optJSONObject(i) ?: continue
                val convId = obj.optString("id", "").trim()
                if (convId.isBlank() || directPeersByConv.containsKey(convId)) continue
                val arr = obj.optJSONArray("member_uids") ?: continue
                val members = List(arr.length()) { idx -> arr.optString(idx, "") }
                registerDirectConv(convId, members)
            }
        }

        if (directPeersByConv.isEmpty()) return out

        // Batch-fetch peers' ECDH public keys in one lightweight query
        val peerPubKeys = mutableMapOf<String, String>()
        val uniquePeerUids = directPeersByConv.values.distinct()
        for (chunk in uniquePeerUids.chunked(40)) {
            runCatching {
                val inClause = chunk.joinToString(",")
                val rows = supabase.restGet(
                    table = "profiles",
                    queryParams = listOf(
                        "select" to "id,e2ee_public_key",
                        "id" to "in.($inClause)"
                    )
                )
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val pid = row.optString("id", "").trim()
                    val pub = row.optString("e2ee_public_key", "").trim()
                    if (pid.isNotBlank() && pub.isNotBlank() && pub != "null") {
                        peerPubKeys[pid] = pub
                    }
                }
            }
        }

        for ((convId, peerUid) in directPeersByConv) {
            runCatching {
                val bundle = E2eeCryptoManager.deriveDirectKeyBundle(
                    myUid = userId,
                    peerUid = peerUid,
                    conversationId = convId,
                    peerPublicKeyBase64 = peerPubKeys[peerUid]
                )
                val rawKeyBytes = bundle?.secretKey?.encoded
                if (rawKeyBytes != null && rawKeyBytes.size == 32) {
                    out.put(convId, Base64.encodeToString(rawKeyBytes, Base64.NO_WRAP))
                }
            }
        }
        return out
    }

    private fun isoFromMillis(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(ms))

    private fun parseJsonArrayOrEmpty(raw: String?): JSONArray =
        if (raw.isNullOrBlank()) JSONArray()
        else runCatching { JSONArray(raw) }.getOrDefault(JSONArray())

    private fun parseJsonObjectOrEmpty(raw: String?): JSONObject =
        if (raw.isNullOrBlank()) JSONObject()
        else runCatching { JSONObject(raw) }.getOrDefault(JSONObject())

    private fun conversationEntityToSyncJson(c: ConversationEntity): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("kind", c.kind)
        put("member_uids", parseJsonArrayOrEmpty(c.memberUidsJson))
        put("admin_uids", parseJsonArrayOrEmpty(c.adminUidsJson))
        put("title", c.title)
        put("description", c.description)
        put("avatar_url", c.avatarUrl ?: JSONObject.NULL)
        put("member_names", parseJsonObjectOrEmpty(c.memberNamesJson))
        put("member_usernames", parseJsonObjectOrEmpty(c.memberUsernamesJson))
        put("last_message_text", c.lastMessageText)
        put("last_message_type", c.lastMessageType)
        put("last_message_sender_id", c.lastMessageSenderId)
        put("last_message_at", isoFromMillis(c.lastMessageAtMs))
        put("created_by", c.createdBy)
        put("created_at", isoFromMillis(c.createdAtMs))
        put("updated_at", isoFromMillis(c.updatedAtMs))
    }

    private fun messageEntityToSyncJson(m: MessageEntity, inlineImagePreview: String?): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("conversation_id", m.conversationId)
        put("sender_id", m.senderId)
        put("sender_name", m.senderName)
        put("member_uids", parseJsonArrayOrEmpty(m.memberUidsJson))
        put("message_type", m.messageType)
        put("text", m.text)
        val effectiveMediaUrl = inlineImagePreview ?: m.remoteMediaUrl?.takeIf {
            it.startsWith("https://") || it.startsWith("http://")
        }
        put("media_url", effectiveMediaUrl ?: JSONObject.NULL)
        put("media_name", m.mediaName ?: JSONObject.NULL)
        put("media_duration_sec", m.mediaDurationSec ?: JSONObject.NULL)
        if (!m.waveformJson.isNullOrBlank()) {
            put("waveform", parseJsonArrayOrEmpty(m.waveformJson))
        }
        if (m.latitude != null) put("latitude", m.latitude)
        if (m.longitude != null) put("longitude", m.longitude)
        if (!m.contactName.isNullOrBlank()) put("contact_name", m.contactName)
        if (!m.contactUsername.isNullOrBlank()) put("contact_username", m.contactUsername)
        if (!m.replyToId.isNullOrBlank()) put("reply_to_id", m.replyToId)
        if (!m.replyToText.isNullOrBlank()) put("reply_to_text", m.replyToText)
        if (!m.replyToSender.isNullOrBlank()) put("reply_to_sender", m.replyToSender)
        put("forwarded", m.forwarded)
        put("edited", m.edited)
        put("deleted", m.deleted)
        put("delivered_to", parseJsonArrayOrEmpty(m.deliveredToJson))
        put("read_by", parseJsonArrayOrEmpty(m.readByJson))
        put("starred_by", parseJsonArrayOrEmpty(m.starredByJson))
        put("reactions", parseJsonObjectOrEmpty(m.reactionsJson))
        put("created_at", isoFromMillis(m.createdAtMs))
        put("updated_at", isoFromMillis(m.updatedAtMs))
    }

    /**
     * Generates a lightweight JPEG data URL (< 28 KB) from a locally cached photo so
     * already-pruned photos still appear cleanly in newly linked web browsers.
     */
    private fun buildCompactImagePreviewDataUrl(localPath: String?): String? {
        if (localPath.isNullOrBlank()) return null
        val file = File(localPath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            if (maxDim <= 0) return@runCatching null
            var sample = 1
            while (maxDim / sample > 420) sample *= 2
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return@runCatching null
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 62, out)
            bmp.recycle()
            val bytes = out.toByteArray()
            if (bytes.isEmpty() || bytes.size > 32_000) return@runCatching null
            "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun parseLinkedDevice(obj: JSONObject): LinkedDevice = LinkedDevice(
        id = obj.optString("id", ""),
        deviceName = obj.optString("device_name", "Web Browser").ifBlank { "Web Browser" },
        deviceType = obj.optString("device_type", "web").ifBlank { "web" },
        platform = obj.optString("platform", "Web").ifBlank { "Web" },
        lastActiveAt = AppTimestamp.parseIso(obj.optString("last_active_at", "")),
        createdAt = AppTimestamp.parseIso(obj.optString("created_at", "")),
        expiresAt = AppTimestamp.parseIso(obj.optString("expires_at", "")),
        isCurrent = obj.optBoolean("is_current", false)
    )

    companion object {
        private val HEX_QR_REGEX = Regex("^[a-fA-F0-9]{32,64}$")
        private val PAIRING_CODE_REGEX = Regex("^[A-HJ-NP-Z2-9]{8}$")
        private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

        fun sanitizeLabel(raw: String?, maxLen: Int): String =
            raw.orEmpty()
                .replace(Regex("[\\p{Cntrl}]"), "")
                .trim()
                .take(maxLen)

        fun normalizeCode(raw: String): String? {
            val trimmed = raw.trim()
            if (HEX_QR_REGEX.matches(trimmed)) return trimmed.lowercase()
            val pairClean = trimmed.uppercase().replace(Regex("[^A-Z0-9]"), "")
            if (PAIRING_CODE_REGEX.matches(pairClean)) return pairClean
            return null
        }

        /**
         * Strictly parses a scanned UChat Web QR code:
         *   uchat://link?code=<48-hex>&device=<name>&platform=<platform>
         * or a validated raw QR token / 8-character pairing code.
         * Rejects arbitrary URLs or untrusted payloads.
         */
        fun parseScannedQr(raw: String): ScannedQrLink? {
            val trimmed = raw.trim()
            if (trimmed.isBlank() || trimmed.length > 512) return null

            if (trimmed.startsWith("uchat://link", ignoreCase = true)) {
                val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
                val rawCode = uri.getQueryParameter("code").orEmpty()
                val validCode = normalizeCode(rawCode) ?: return null
                val device = sanitizeLabel(uri.getQueryParameter("device"), 60).ifBlank { "UChat Web Browser" }
                val platform = sanitizeLabel(uri.getQueryParameter("platform"), 40).ifBlank { "Web" }
                return ScannedQrLink(code = validCode, deviceName = device, platform = platform)
            }

            val directCode = normalizeCode(trimmed) ?: return null
            return ScannedQrLink(
                code = directCode,
                deviceName = "UChat Web Browser",
                platform = "Web"
            )
        }
    }
}
