package com.example.data.repository

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.data.cache.LocalChatCache
import com.example.data.local.ConversationEntity
import com.example.data.local.LocalMappers.toEntity
import com.example.data.local.LocalMappers.toModel
import com.example.data.local.LocalMediaStore
import com.example.data.local.MessageEntity
import com.example.data.local.UChatDatabase
import com.example.data.model.AppTimestamp
import com.example.data.model.ChatMessage
import com.example.data.model.ChatPref
import com.example.data.model.Conversation
import com.example.data.model.LocalStorageSummary
import com.example.data.model.UserProfile
import com.example.data.security.E2eeCryptoManager
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseClient.Companion.jsonArrayToLongList
import com.example.data.supabase.SupabaseClient.Companion.jsonArrayToStringList
import com.example.data.supabase.SupabaseClient.Companion.jsonObjectToStringMap
import com.example.data.supabase.SupabaseClient.Companion.listToJsonArray
import com.example.data.supabase.SupabaseClient.Companion.mapToJsonObject
import com.example.data.supabase.SupabaseClient.Companion.optNullableString
import com.example.data.video.TransferDirection
import com.example.data.video.VIDEO_SERVER_RETENTION_MS
import com.example.data.video.VideoTransferManager
import com.example.data.video.VideoTransferState
import com.example.media.AttachmentPolicy
import com.example.media.VideoMediaHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKey

private const val CHAT_REPO_TAG = "ChatRepository"
private const val SEEN_TIMERS_PREFS = "uchat_seen_timers_v1"
// Server auto-delete timers start STRICTLY AFTER a message is delivered AND seen by all recipients:
//   - Images / photos: 3 hours after seen
//   - Text, voice messages, and other payloads: 12 hours after seen
// Local Room database and local full-quality media files are NEVER deleted by server cleanup.
private const val SERVER_IMAGE_AFTER_SEEN_MS = 3L * 60L * 60L * 1000L
private const val SERVER_VIDEO_AFTER_DOWNLOAD_MS = VIDEO_SERVER_RETENTION_MS // 1 hour
private const val SERVER_TEXT_VOICE_AFTER_SEEN_MS = 12L * 60L * 60L * 1000L
private const val PRUNE_COOLDOWN_MS = 2L * 60L * 1000L

class ChatRepository(
    private val supabase: SupabaseClient,
    private val cache: LocalChatCache? = null,
    private val database: UChatDatabase,
    val mediaStore: LocalMediaStore,
    private val appContext: Context? = null
) {
    private val conversationDao = database.conversationDao()
    private val messageDao = database.messageDao()
    private val migratedUsers = ConcurrentHashMap.newKeySet<String>()
    private val lastPruneByConversation = ConcurrentHashMap<String, Long>()
    private val activeMediaDownloads = ConcurrentHashMap.newKeySet<String>()
    private val peerPublicKeyCache = ConcurrentHashMap<String, String>()
    private val peerKeyLastFetchMs = ConcurrentHashMap<String, Long>()
    private val inMemorySeenAtMs = ConcurrentHashMap<String, Long>()

    private fun seenTimerPrefs() =
        appContext?.getSharedPreferences(SEEN_TIMERS_PREFS, Context.MODE_PRIVATE)

    private fun getRecordedSeenAtMs(messageId: String): Long? {
        inMemorySeenAtMs[messageId]?.let { return it }
        val stored = seenTimerPrefs()?.getLong("seen_$messageId", 0L) ?: 0L
        return if (stored > 0L) {
            inMemorySeenAtMs[messageId] = stored
            stored
        } else {
            null
        }
    }

    private fun recordSeenAtMsIfAbsent(messageId: String, seenAtMs: Long): Long {
        getRecordedSeenAtMs(messageId)?.let { return it }
        val safeTs = seenAtMs.coerceAtLeast(1L)
        inMemorySeenAtMs[messageId] = safeTs
        seenTimerPrefs()?.edit()?.putLong("seen_$messageId", safeTs)?.apply()
        return safeTs
    }

    private fun clearSeenAtMs(messageId: String) {
        inMemorySeenAtMs.remove(messageId)
        seenTimerPrefs()?.edit()?.remove("seen_$messageId")?.apply()
    }

    suspend fun getPeerPublicKey(peerUid: String, forceRefresh: Boolean = false): String? =
        fetchPeerPublicKey(peerUid, forceRefresh)

    fun getDisappearingTimerSeconds(conversationId: String): Long {
        if (conversationId.isBlank()) return 0L
        return seenTimerPrefs()?.getLong("disappear_$conversationId", 0L)?.coerceAtLeast(0L) ?: 0L
    }

    fun setDisappearingTimerSeconds(conversationId: String, seconds: Long) {
        if (conversationId.isBlank()) return
        val clean = seconds.coerceAtLeast(0L)
        seenTimerPrefs()?.edit()?.apply {
            if (clean == 0L) remove("disappear_$conversationId")
            else putLong("disappear_$conversationId", clean)
        }?.apply()
    }

    suspend fun enforceDisappearingMessages(userId: String, conversationId: String) = withContext(Dispatchers.IO) {
        val timerSec = getDisappearingTimerSeconds(conversationId)
        if (timerSec <= 0L) return@withContext
        val nowMs = System.currentTimeMillis()
        val cutoffMs = nowMs - (timerSec * 1000L)
        runCatching {
            val allMsgs = messageDao.getMessagesForConversationSync(userId, conversationId)
            val expired = allMsgs.filter { it.createdAtMs in 1L until cutoffMs }
            if (expired.isNotEmpty()) {
                for (m in expired) {
                    messageDao.deleteById(userId, m.id)
                    mediaStore.deleteMediaForMessage(userId, m.id)
                    clearSeenAtMs(m.id)
                    if (m.remoteMediaUrl?.startsWith("http") == true) {
                        runCatching { supabase.deleteStorageObjectByPublicUrl(m.remoteMediaUrl) }
                    }
                    // Permanently remove expired message from server with zero trace
                    runCatching {
                        supabase.restRpc(
                            "uchat_delete_message_traceless",
                            JSONObject().apply {
                                put("p_conversation_id", conversationId)
                                put("p_message_id", m.id)
                            }
                        )
                    }
                    runCatching {
                        supabase.restDelete(
                            table = "messages",
                            queryParams = listOf("id" to "eq.${m.id}", "conversation_id" to "eq.$conversationId")
                        )
                    }
                }
                refreshConversationPreviewAfterDeletion(userId, conversationId, nowMs)
                supabase.notifyLocalChange("messages", "conversations")
            }
        }
    }

    private suspend fun fetchPeerPublicKey(peerUid: String, forceRefresh: Boolean = false): String? {
        if (peerUid.isBlank()) return null
        val cached = peerPublicKeyCache[peerUid]
        val lastFetch = peerKeyLastFetchMs[peerUid] ?: 0L
        if (!forceRefresh && !cached.isNullOrBlank() && (System.currentTimeMillis() - lastFetch) < 5 * 60_000L) {
            return cached
        }
        return runCatching {
            val rows = supabase.restGet(
                table = "profiles",
                queryParams = listOf("id" to "eq.$peerUid", "limit" to "1")
            )
            peerKeyLastFetchMs[peerUid] = System.currentTimeMillis()
            if (rows.length() > 0) {
                val pub = optNullableString(rows.getJSONObject(0), "e2ee_public_key")
                if (!pub.isNullOrBlank()) {
                    peerPublicKeyCache[peerUid] = pub
                    pub
                } else null
            } else null
        }.getOrNull() ?: cached
    }

    private suspend fun resolveDirectE2eeKey(
        myUid: String,
        conversationId: String,
        memberUids: List<String>
    ): E2eeCryptoManager.DerivedConversationKey? {
        val distinct = memberUids.distinct()
        if (distinct.size != 2 || myUid !in distinct) return null
        val peerUid = distinct.firstOrNull { it != myUid } ?: return null
        if (peerUid == UserProfile.SERVICE_NOTIFICATION_UID || peerUid == myUid) return null
        val peerPub = fetchPeerPublicKey(peerUid)
        return E2eeCryptoManager.deriveDirectKeyBundle(myUid, peerUid, conversationId, peerPub)
    }

    suspend fun ensureDecryptedText(
        conversationId: String,
        memberUids: List<String>,
        rawText: String
    ): String {
        if (rawText.isBlank() || !E2eeCryptoManager.isEncryptedText(rawText)) return rawText
        val uid = runCatching { requireUserId() }.getOrNull() ?: return rawText
        val bundle = resolveDirectE2eeKey(uid, conversationId, memberUids) ?: return rawText
        return E2eeCryptoManager.decryptText(rawText, bundle) ?: rawText
    }

    private fun requireUserId(): String = supabase.requireUserId()

    private fun nowIso(epochMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(epochMillis))

    /**
     * One-time non-destructive migration of any pre-existing JSON cache into Room SQLite
     * so upgrading users keep their locally cached conversations and messages intact.
     */
    private suspend fun ensureLegacyCacheMigrated(userId: String) {
        if (!migratedUsers.add(userId)) return
        withContext(Dispatchers.IO) {
            runCatching {
                val existingCount = conversationDao.countConversations(userId)
                if (existingCount == 0 && cache != null) {
                    val cachedConvs = cache.getConversations(userId).orEmpty()
                    if (cachedConvs.isNotEmpty()) {
                        conversationDao.upsertAll(cachedConvs.map { it.toEntity(userId) })
                        cachedConvs.forEach { conv ->
                            val cachedMsgs = cache.getMessages(userId, conv.id).orEmpty()
                            if (cachedMsgs.isNotEmpty()) {
                                messageDao.upsertAll(cachedMsgs.map { it.toEntity(userId) })
                            }
                        }
                    }
                }
                cache?.clearLegacyMessagesFolder(userId)
            }.onFailure {
                Log.w(CHAT_REPO_TAG, "Legacy cache migration skipped: ${it.message}")
            }
        }
    }

    /**
     * Permanently deletes all conversations, text messages, images, voice notes, audio, documents,
     * and chat preferences across all accounts (including @UChat Admin and Service Notification)
     * from Supabase tables, Supabase Storage (uchat-media), local Room SQLite, and local disk media cache.
     */
    suspend fun purgeAllConversationsEverywhere(userId: String = ""): Int = withContext(Dispatchers.IO) {
        var deletedCount = 0
        runCatching {
            messageDao.deleteAllMessages()
            conversationDao.deleteAllConversations()
            mediaStore.purgeAllMediaEverywhere()
            cache?.clearAllConversationsAndMessagesCache()
        }

        runCatching {
            val res = supabase.restRpc("uchat_admin_delete_all_conversations", JSONObject())
            res.trim().toIntOrNull()?.let { count ->
                deletedCount = maxOf(deletedCount, count)
            }
        }

        // Collect all media URLs from messages before deleting rows so Storage objects are removed too
        val mediaUrlsToDelete = mutableSetOf<String>()
        runCatching {
            val mediaRows = supabase.restGet(
                table = "messages",
                queryParams = listOf("select" to "media_url", "limit" to "1000")
            )
            for (i in 0 until mediaRows.length()) {
                val url = optNullableString(mediaRows.getJSONObject(i), "media_url")
                if (!url.isNullOrBlank() && url.startsWith("http")) {
                    mediaUrlsToDelete.add(url)
                }
            }
        }
        for (url in mediaUrlsToDelete) {
            runCatching { supabase.deleteStorageObjectByPublicUrl(url) }
        }
        runCatching {
            supabase.purgeAllChatMediaFromStorage()
        }

        val convIds = mutableSetOf<String>()
        runCatching {
            val allRows = supabase.restGet(
                table = "conversations",
                queryParams = listOf("select" to "id", "limit" to "500")
            )
            for (i in 0 until allRows.length()) {
                val cid = allRows.getJSONObject(i).optString("id", "")
                if (cid.isNotBlank()) convIds.add(cid)
            }
        }
        if (userId.isNotBlank()) {
            runCatching {
                val myRows = supabase.restGet(
                    table = "conversations",
                    queryParams = listOf(
                        "select" to "id",
                        "member_uids" to "cs.{\"$userId\"}",
                        "limit" to "500"
                    )
                )
                for (i in 0 until myRows.length()) {
                    val cid = myRows.getJSONObject(i).optString("id", "")
                    if (cid.isNotBlank()) convIds.add(cid)
                }
            }
        }

        // 1. Delete all messages (text, images, voice, documents, audio, stickers)
        runCatching {
            supabase.restDelete("messages", listOf("conversation_id" to "neq.__none__"))
        }
        if (userId.isNotBlank()) {
            runCatching {
                supabase.restDelete("messages", listOf("member_uids" to "cs.{\"$userId\"}"))
            }
            runCatching {
                supabase.restDelete("messages", listOf("sender_id" to "eq.$userId"))
            }
        }
        runCatching {
            supabase.restDelete(
                "messages",
                listOf("member_uids" to "cs.{\"${UserProfile.SERVICE_NOTIFICATION_UID}\"}")
            )
        }
        runCatching {
            supabase.restDelete(
                "messages",
                listOf("sender_id" to "eq.${UserProfile.SERVICE_NOTIFICATION_UID}")
            )
        }
        for (cid in convIds) {
            runCatching {
                supabase.restDelete("messages", listOf("conversation_id" to "eq.$cid"))
            }
        }

        // 2. Delete all chat_prefs and web history sync batches
        runCatching {
            supabase.restDelete("chat_prefs", listOf("conversation_id" to "neq.__none__"))
        }
        runCatching {
            supabase.restDelete("history_sync_batches", listOf("user_id" to "neq.__none__"))
        }
        if (userId.isNotBlank()) {
            runCatching {
                supabase.restDelete("chat_prefs", listOf("owner_id" to "eq.$userId"))
            }
            runCatching {
                supabase.restDelete("history_sync_batches", listOf("user_id" to "eq.$userId"))
            }
        }
        for (cid in convIds) {
            runCatching {
                supabase.restDelete("chat_prefs", listOf("conversation_id" to "eq.$cid"))
            }
        }

        // 3. Delete all conversations (bulk + by user/service notification + by ID)
        runCatching {
            supabase.restDelete("conversations", listOf("id" to "neq.__none__"))
        }
        if (userId.isNotBlank()) {
            runCatching {
                supabase.restDelete("conversations", listOf("member_uids" to "cs.{\"$userId\"}"))
            }
            runCatching {
                supabase.restDelete("conversations", listOf("created_by" to "eq.$userId"))
            }
        }
        runCatching {
            supabase.restDelete(
                "conversations",
                listOf("member_uids" to "cs.{\"${UserProfile.SERVICE_NOTIFICATION_UID}\"}")
            )
        }
        for (cid in convIds) {
            runCatching {
                supabase.restDelete("conversations", listOf("id" to "eq.$cid"))
                deletedCount++
            }
        }

        runCatching {
            messageDao.deleteAllMessages()
            conversationDao.deleteAllConversations()
            mediaStore.purgeAllMediaEverywhere()
            cache?.clearAllConversationsAndMessagesCache()
        }
        deletedCount
    }

    /**
     * Local-first conversation stream backed by Room SQLite with background Supabase Realtime sync.
     * Works seamlessly offline and instantaneously on startup.
     */
    fun observeConversations(userId: String): Flow<List<Conversation>> = channelFlow {
        ensureLegacyCacheMigrated(userId)

        val localJob = launch(Dispatchers.IO) {
            conversationDao.observeConversations(userId)
                .map { entities -> entities.map { it.toModel() } }
                .collectLatest { send(it) }
        }

        val remoteJob = launch(Dispatchers.IO) {
            try {
                supabase.observeTable(
                    tables = setOf("conversations"),
                    fallbackPollMs = 30_000L
                ) {
                    val rows = supabase.restGet(
                        table = "conversations",
                        queryParams = listOf(
                            "member_uids" to "cs.{\"$userId\"}",
                            "order" to "last_message_at.desc",
                            "limit" to "250"
                        )
                    )
                    List(rows.length()) { idx -> parseConversation(rows.getJSONObject(idx)) }
                }.collect { remoteConversations ->
                    val remoteIds = remoteConversations.map { it.id }.toSet()
                    val pendingConvIds = runCatching {
                        messageDao.getPendingOrFailedMessages(userId).map { it.conversationId }.toSet()
                    }.getOrDefault(emptySet())
                    if (remoteConversations.size < 250) {
                        val localExisting = conversationDao.getConversationsSync(userId)
                        for (localConv in localExisting) {
                            if (localConv.id !in remoteIds && localConv.id !in pendingConvIds) {
                                conversationDao.deleteById(userId, localConv.id)
                                messageDao.deleteByConversation(userId, localConv.id)
                            }
                        }
                    }

                    val merged = remoteConversations.map { remote ->
                        val local = conversationDao.getById(userId, remote.id)
                        val remoteEntity = remote.toEntity(userId)

                        // Only preserve local preview when this conversation has an unsent pending message;
                        // otherwise trust remote (so deleted messages immediately clear/revert on chat list!)
                        if (local != null &&
                            remote.id in pendingConvIds &&
                            local.lastMessageAtMs >= remoteEntity.lastMessageAtMs &&
                            local.lastMessageText != "This message was deleted"
                        ) {
                            remoteEntity.copy(
                                lastMessageText = local.lastMessageText,
                                lastMessageType = local.lastMessageType,
                                lastMessageSenderId = local.lastMessageSenderId,
                                lastMessageAtMs = local.lastMessageAtMs
                            )
                        } else {
                            val resolvedPreview = resolveConversationListPreview(
                                userId = userId,
                                remote = remote,
                                localConv = local
                            )
                            remoteEntity.copy(lastMessageText = resolvedPreview)
                        }
                    }
                    if (merged.isNotEmpty()) {
                        conversationDao.upsertAll(merged)
                    }
                    cache?.putConversations(userId, merged.map { it.toModel() })
                    flushPendingMessages(userId)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                // Stay resilient offline: Room continues serving local history uninterrupted
                Log.w(CHAT_REPO_TAG, "Conversations background sync paused: ${e.message}")
            }
        }

        localJob.join()
        remoteJob.cancel()
    }

    /**
     * Resolves the human-readable last message preview for the Chat List:
     *  - Transparently decrypts E2EE `e2ee:v1:` / `e2ee:v2:` previews stored on Supabase.
     *  - Replaces any legacy `"🔒 Encrypted message"` placeholder by decrypting the latest
     *    non-deleted message in that conversation (from Room or remote `messages`).
     *  - Never shows `"This message was deleted"`.
     */
    private suspend fun resolveConversationListPreview(
        userId: String,
        remote: Conversation,
        localConv: ConversationEntity?
    ): String {
        val raw = remote.lastMessageText.trim()
        if (raw.isBlank() || raw == "This message was deleted") return ""

        // Case 1: Encrypted ciphertext in last_message_text (e.g., e2ee:v1:... or e2ee:v2:...)
        if (E2eeCryptoManager.isEncryptedText(raw)) {
            val key = resolveDirectE2eeKey(userId, remote.id, remote.memberUids)
            val decrypted = key?.let { E2eeCryptoManager.decryptText(raw, it) }
            if (!decrypted.isNullOrBlank()) {
                return if (decrypted == "This message was deleted") "" else decrypted
            }
            // Retry with force-refreshed peer key once
            val peerUid = remote.memberUids.firstOrNull { it != userId }
            if (!peerUid.isNullOrBlank()) {
                peerPublicKeyCache.remove(peerUid)
                peerKeyLastFetchMs.remove(peerUid)
                val refreshedKey = resolveDirectE2eeKey(userId, remote.id, remote.memberUids)
                val secondTry = refreshedKey?.let { E2eeCryptoManager.decryptText(raw, it) }
                if (!secondTry.isNullOrBlank()) {
                    return if (secondTry == "This message was deleted") "" else secondTry
                }
            }
            // Fallback to latest decrypted Room message if timestamps match
            val latestLocal = runCatching {
                messageDao.getMessagesForConversationSync(userId, remote.id)
                    .lastOrNull { !it.deleted && it.text != "This message was deleted" }
            }.getOrNull()
            if (latestLocal != null) {
                return buildConversationPreview(
                    latestLocal.messageType,
                    latestLocal.text,
                    latestLocal.mediaName,
                    latestLocal.mediaDurationSec?.toInt(),
                    latestLocal.contactName
                )
            }
            return when (remote.lastMessageType) {
                "image" -> "📷 Photo"
                "voice" -> "🎤 Voice message"
                "audio" -> "🎵 Audio"
                "document" -> "📄 Document"
                "sticker", "klipy_sticker" -> "🎨 Sticker"
                "gif" -> "🎞️ GIF"
                "location" -> "📍 Shared location"
                "contact" -> "👤 Shared contact"
                else -> ""
            }
        }

        // Case 2: Legacy static placeholder ("🔒 Encrypted message", "🔒 Photo", etc.)
        val isLegacyPlaceholder = raw == "🔒 Encrypted message" ||
            raw == "🔒 Photo" ||
            raw == "🔒 Voice message" ||
            raw == "🔒 Document" ||
            raw == "🔒 Audio" ||
            raw == "🔒 Sticker"
        if (isLegacyPlaceholder) {
            val remoteTsMs = remote.lastMessageAt?.epochMillis ?: 0L
            // Check local Room first if we already have the matching latest decrypted message
            val latestLocal = runCatching {
                messageDao.getMessagesForConversationSync(userId, remote.id)
                    .lastOrNull { !it.deleted && it.text != "This message was deleted" }
            }.getOrNull()
            if (latestLocal != null && kotlin.math.abs(latestLocal.createdAtMs - remoteTsMs) <= 60_000L) {
                return buildConversationPreview(
                    latestLocal.messageType,
                    latestLocal.text,
                    latestLocal.mediaName,
                    latestLocal.mediaDurationSec?.toInt(),
                    latestLocal.contactName
                )
            }
            // Otherwise fetch latest 1 non-deleted message from Supabase and decrypt it
            val fetchedPreview = runCatching {
                val rows = supabase.restGet(
                    table = "messages",
                    queryParams = listOf(
                        "conversation_id" to "eq.${remote.id}",
                        "member_uids" to "cs.{\"$userId\"}",
                        "deleted" to "eq.false",
                        "order" to "created_at.desc",
                        "limit" to "1"
                    )
                )
                if (rows.length() == 0) {
                    // All messages were deleted on server -> clear stale preview!
                    return@runCatching ""
                }
                val latestMsg = parseMessage(rows.getJSONObject(0))
                if (latestMsg.deleted || latestMsg.text == "This message was deleted") {
                    return@runCatching ""
                }
                val key = resolveDirectE2eeKey(userId, remote.id, remote.memberUids)
                val decText = if (E2eeCryptoManager.isEncryptedText(latestMsg.text)) {
                    key?.let { E2eeCryptoManager.decryptText(latestMsg.text, it) } ?: ""
                } else {
                    latestMsg.text
                }
                buildConversationPreview(
                    latestMsg.messageType,
                    decText,
                    latestMsg.mediaName,
                    latestMsg.mediaDurationSec?.toInt(),
                    latestMsg.contactName
                )
            }.getOrNull()
            if (fetchedPreview != null) return fetchedPreview

            if (localConv != null &&
                localConv.lastMessageText.isNotBlank() &&
                !localConv.lastMessageText.startsWith("🔒") &&
                !E2eeCryptoManager.isEncryptedText(localConv.lastMessageText) &&
                localConv.lastMessageText != "This message was deleted" &&
                kotlin.math.abs(localConv.lastMessageAtMs - remoteTsMs) <= 60_000L
            ) {
                return localConv.lastMessageText
            }
            return when (remote.lastMessageType) {
                "image" -> "📷 Photo"
                "voice" -> "🎤 Voice message"
                "audio" -> "🎵 Audio"
                "document" -> "📄 Document"
                "sticker", "klipy_sticker" -> "🎨 Sticker"
                "gif" -> "🎞️ GIF"
                else -> ""
            }
        }

        return raw
    }

    fun observeChatPrefs(userId: String): Flow<Map<String, ChatPref>> =
        supabase.observeTable(
            tables = setOf("chat_prefs", "messages", "conversations"),
            fallbackPollMs = 30_000L,
            initialCached = { cache?.getChatPrefs(userId) }
        ) {
            val rows = supabase.restGet(
                table = "chat_prefs",
                queryParams = listOf("owner_id" to "eq.$userId")
            )
            val prefsByConv = LinkedHashMap<String, ChatPref>()
            for (i in 0 until rows.length()) {
                val pref = parseChatPref(rows.getJSONObject(i))
                if (pref.conversationId.isNotBlank()) prefsByConv[pref.conversationId] = pref
            }

            // Compute live unread count strictly from UNREAD incoming messages (returns [] = 2 bytes when caught up!)
            val computedUnread = HashMap<String, Long>()
            runCatching {
                val msgRows = supabase.restGet(
                    table = "messages",
                    queryParams = listOf(
                        "select" to "id,conversation_id,sender_id,read_by,deleted,created_at",
                        "member_uids" to "cs.{\"$userId\"}",
                        "sender_id" to "neq.$userId",
                        "read_by" to "not.cs.{\"$userId\"}",
                        "deleted" to "eq.false",
                        "order" to "created_at.desc",
                        "limit" to "50"
                    )
                )
                for (i in 0 until msgRows.length()) {
                    val m = msgRows.getJSONObject(i)
                    val convId = m.optString("conversation_id", "")
                    if (convId.isBlank()) continue
                    val readBy = jsonArrayToStringList(m.optJSONArray("read_by"))
                    if (userId in readBy) continue
                    val pref = prefsByConv[convId]
                    val msgMs = AppTimestamp.parseIso(optNullableString(m, "created_at"))?.epochMillis ?: 0L
                    val prefUpdatedMs = pref?.updatedAt?.epochMillis ?: 0L
                    val markedReadAfter = pref != null && pref.unreadCount == 0L && prefUpdatedMs > 0L && msgMs <= prefUpdatedMs
                    if (!markedReadAfter) {
                        computedUnread[convId] = (computedUnread[convId] ?: 0L) + 1L
                    }
                }
            }

            val merged = buildMap<String, ChatPref> {
                val allConvIds = prefsByConv.keys + computedUnread.keys
                for (convId in allConvIds) {
                    val existing = prefsByConv[convId]
                    val computed = computedUnread[convId] ?: 0L
                    if (existing != null) {
                        val effectiveUnread = maxOf(existing.unreadCount, computed)
                        put(convId, existing.copy(unreadCount = effectiveUnread))
                    } else if (computed > 0L) {
                        put(
                            convId,
                            ChatPref(
                                id = convId,
                                conversationId = convId,
                                unreadCount = computed
                            )
                        )
                    }
                }
            }
            cache?.putChatPrefs(userId, merged)
            merged
        }

    fun observeMessageCount(userId: String, conversationId: String): Flow<Int> =
        messageDao.observeMessageCount(userId, conversationId)

    /**
     * Local-first paginated message stream from Room SQLite with background Supabase sync,
     * automatic local media download & deduplication, delivery acknowledgements, and
     * conservative post-delivery temporary server cleanup.
     */
    fun observeMessages(
        conversationId: String,
        userId: String,
        limit: Int = 60
    ): Flow<List<ChatMessage>> = channelFlow {
        ensureLegacyCacheMigrated(userId)

        val localJob = launch(Dispatchers.IO) {
            messageDao.observeRecentMessages(userId, conversationId, limit)
                .map { entities ->
                    entities
                        .filter { !it.deleted && it.text != "This message was deleted" }
                        .map { it.toModel() }
                }
                .collectLatest { send(it) }
        }

        val disappearingJob = launch(Dispatchers.IO) {
            while (isActive) {
                enforceDisappearingMessages(userId, conversationId)
                delay(15_000L)
            }
        }

        val remoteJob = launch(Dispatchers.IO) {
            try {
                supabase.observeTable(
                    tables = setOf("messages"),
                    fallbackPollMs = 20_000L
                ) {
                    val fetchLimit = limit.coerceIn(60, 300)
                    val rows = supabase.restGet(
                        table = "messages",
                        queryParams = listOf(
                            "conversation_id" to "eq.$conversationId",
                            "member_uids" to "cs.{\"$userId\"}",
                            "order" to "created_at.desc",
                            "limit" to "$fetchLimit"
                        )
                    )
                    List(rows.length()) { idx -> parseMessage(rows.getJSONObject(idx)) }.asReversed()
                }.collect { remoteMessages ->
                    val remoteIds = remoteMessages.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
                    val nowSyncMs = System.currentTimeMillis()

                    // Reconcile remote hard-deletions so messages deleted on server vanish locally too
                    var reconciledAnyDeletion = false
                    runCatching {
                        val localMsgs = messageDao.getMessagesForConversationSync(userId, conversationId)
                        val oldestRemoteMs = remoteMessages.minOfOrNull { it.createdAt?.epochMillis ?: Long.MAX_VALUE }
                            ?: Long.MAX_VALUE
                        for (local in localMsgs) {
                            if (local.id in remoteIds) continue
                            if (local.syncStatus == "pending" || local.syncStatus == "failed") continue
                            if (local.serverPruned) continue
                            val inFetchedRange = remoteMessages.isNotEmpty() && local.createdAtMs >= oldestRemoteMs
                            val allDeletedOnServer = remoteMessages.isEmpty()
                            if (inFetchedRange || allDeletedOnServer) {
                                val hasLocalVideoBackup = local.messageType.equals("video", ignoreCase = true) && (
                                    (!local.localMediaPath.isNullOrBlank() && File(local.localMediaPath).let { it.exists() && it.length() > 0L }) ||
                                        (appContext != null && VideoTransferManager.getGalleryUri(appContext, local.id) != null)
                                    )
                                if (hasLocalVideoBackup || isLikelyServerAutoPruned(local, nowSyncMs)) {
                                    // Preserve local video/backup forever even after server 1h/3h/12h cleanup
                                    messageDao.markServerPruned(userId, local.id)
                                } else {
                                    messageDao.deleteById(userId, local.id)
                                    mediaStore.deleteMediaForMessage(userId, local.id)
                                    clearSeenAtMs(local.id)
                                    reconciledAnyDeletion = true
                                }
                            }
                        }
                        if (reconciledAnyDeletion) {
                            val remaining = messageDao.getMessagesForConversationSync(userId, conversationId)
                                .lastOrNull { !it.deleted && it.text != "This message was deleted" }
                            val convEntity = conversationDao.getById(userId, conversationId)
                            val updatedText = if (remaining != null) {
                                buildConversationPreview(
                                    remaining.messageType,
                                    remaining.text,
                                    remaining.mediaName,
                                    remaining.mediaDurationSec?.toInt(),
                                    remaining.contactName
                                )
                            } else {
                                ""
                            }
                            conversationDao.updateLastMessage(
                                ownerUid = userId,
                                conversationId = conversationId,
                                lastText = updatedText,
                                lastType = remaining?.messageType ?: "text",
                                senderId = remaining?.senderId ?: "",
                                timestampMs = remaining?.createdAtMs ?: (convEntity?.createdAtMs ?: nowSyncMs)
                            )
                        }
                    }

                    if (remoteMessages.isNotEmpty()) {
                        val sampleMembers = remoteMessages.firstOrNull { it.memberUids.isNotEmpty() }?.memberUids.orEmpty()
                        val convE2eeKey = resolveDirectE2eeKey(userId, conversationId, sampleMembers)

                        val toUpsert = mutableListOf<MessageEntity>()
                        for (rawMsg in remoteMessages) {
                            if (rawMsg.id.isBlank()) continue
                            if (rawMsg.deleted || rawMsg.text == "This message was deleted") {
                                messageDao.deleteById(userId, rawMsg.id)
                                mediaStore.deleteMediaForMessage(userId, rawMsg.id)
                                clearSeenAtMs(rawMsg.id)
                                continue
                            }
                            val existing = messageDao.getById(userId, rawMsg.id)

                            // Decrypt E2EE text & reply preview transparently before persisting to local Room
                            val decryptedText = if (E2eeCryptoManager.isEncryptedText(rawMsg.text)) {
                                convE2eeKey?.let { E2eeCryptoManager.decryptText(rawMsg.text, it) }
                                    ?: existing?.text?.takeIf { !E2eeCryptoManager.isEncryptedText(it) }
                                    ?: "🔒 Encrypted message"
                            } else {
                                rawMsg.text
                            }
                            if (decryptedText == "This message was deleted") {
                                messageDao.deleteById(userId, rawMsg.id)
                                mediaStore.deleteMediaForMessage(userId, rawMsg.id)
                                clearSeenAtMs(rawMsg.id)
                                continue
                            }
                            val decryptedReply = if (E2eeCryptoManager.isEncryptedText(rawMsg.replyToText)) {
                                convE2eeKey?.let { E2eeCryptoManager.decryptText(rawMsg.replyToText.orEmpty(), it) }
                                    ?: existing?.replyToText?.takeIf { !E2eeCryptoManager.isEncryptedText(it) }
                                    ?: "🔒 Encrypted message"
                            } else {
                                rawMsg.replyToText
                            }
                            val msg = rawMsg.copy(text = decryptedText, replyToText = decryptedReply)

                            // Start seen-triggered auto-delete timer the first moment ALL recipients have delivered AND seen
                            val members = msg.memberUids.distinct()
                            if (msg.senderId == userId && members.size > 1) {
                                val deliveredSet = msg.deliveredTo.toSet()
                                val readSet = msg.readBy.toSet()
                                if (members.all { it in deliveredSet && it in readSet }) {
                                    val serverSeenMs = msg.seenAt?.epochMillis
                                        ?: msg.updatedAt?.epochMillis
                                        ?: System.currentTimeMillis()
                                    recordSeenAtMsIfAbsent(msg.id, serverSeenMs)
                                }
                            }

                            toUpsert.add(msg.toEntity(userId, existing = existing))
                        }
                        if (toUpsert.isNotEmpty()) {
                            messageDao.upsertAll(toUpsert)
                        }

                        // Cache incoming full-quality media locally & decrypt E2EE media transparently
                        // Videos require explicit manual download so recipients see size/speed and control data usage.
                        toUpsert.forEach { entity ->
                            if (LocalMediaStore.isMediaMessageType(entity.messageType) &&
                                !entity.messageType.equals("video", ignoreCase = true) &&
                                !(entity.messageType == "private_image" && entity.mediaName == "opened") &&
                                !entity.deleted &&
                                !entity.mediaClearedLocally &&
                                !mediaStore.isLocalFileValid(entity.localMediaPath, entity.messageType == "image" || entity.messageType == "private_image") &&
                                !entity.remoteMediaUrl.isNullOrBlank() &&
                                activeMediaDownloads.add(entity.id)
                            ) {
                                launch(Dispatchers.IO) {
                                    try {
                                        val decryptor: ((ByteArray) -> ByteArray?)? = convE2eeKey?.let { bundle ->
                                            { rawBytes ->
                                                if (E2eeCryptoManager.isEncryptedBytes(rawBytes)) {
                                                    E2eeCryptoManager.decryptBytes(rawBytes, bundle)
                                                } else {
                                                    rawBytes
                                                }
                                            }
                                        }
                                        mediaStore.ensureMediaCachedLocally(
                                            ownerUid = userId,
                                            entity = entity,
                                            decryptTransform = decryptor
                                        )
                                    } finally {
                                        activeMediaDownloads.remove(entity.id)
                                    }
                                }
                            }
                        }

                        // Acknowledge delivery for incoming messages once persisted locally in Room
                        val undeliveredIncoming = remoteMessages.filter { msg ->
                            msg.senderId != userId && userId !in msg.deliveredTo
                        }
                        if (undeliveredIncoming.isNotEmpty()) {
                            launch(Dispatchers.IO) {
                                acknowledgeLocalDelivery(conversationId, userId, undeliveredIncoming)
                            }
                        }

                        // Prune server copies strictly AFTER delivered + seen + expiry (3h photos / 12h text & voice)
                        launch(Dispatchers.IO) {
                            pruneDeliveredServerCopiesIfEligible(userId, conversationId)
                        }
                    }
                    // Always enforce disappearing messages even when remoteMessages is empty
                    launch(Dispatchers.IO) {
                        enforceDisappearingMessages(userId, conversationId)
                    }
                    flushPendingMessages(userId)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                // Offline mode: Room continues serving complete local message history
                Log.w(CHAT_REPO_TAG, "Message sync paused offline: ${e.message}")
            }
        }

        localJob.join()
        disappearingJob.cancel()
        remoteJob.cancel()
    }

    private fun isLikelyServerAutoPruned(local: MessageEntity, nowMs: Long): Boolean {
        if (local.deleted || local.syncStatus == "pending" || local.syncStatus == "failed") return false
        if (local.messageType.equals("video", ignoreCase = true)) {
            val localExists = !local.localMediaPath.isNullOrBlank() &&
                File(local.localMediaPath).let { it.exists() && it.length() > 0L }
            val hasGalleryRef = appContext != null && VideoTransferManager.getGalleryUri(appContext, local.id) != null
            if (localExists || hasGalleryRef) return true
        }
        val members = runCatching { jsonArrayToStringList(JSONArray(local.memberUidsJson)) }
            .getOrDefault(emptyList())
            .distinct()
        if (members.size <= 1) return false // Saved Messages self-chats are never auto-pruned on server
        val delivered = runCatching { jsonArrayToStringList(JSONArray(local.deliveredToJson)) }
            .getOrDefault(emptyList())
            .toSet()
        val readBy = runCatching { jsonArrayToStringList(JSONArray(local.readByJson)) }
            .getOrDefault(emptyList())
            .toSet()
        if (!members.all { it in delivered && it in readBy }) return false
        val requiredAfterSeenMs = when {
            local.messageType.equals("video", ignoreCase = true) -> SERVER_VIDEO_AFTER_DOWNLOAD_MS
            local.messageType.equals("image", ignoreCase = true) -> SERVER_IMAGE_AFTER_SEEN_MS
            else -> SERVER_TEXT_VOICE_AFTER_SEEN_MS
        }
        val seenBasisMs = local.updatedAtMs.coerceAtLeast(local.createdAtMs)
        return seenBasisMs > 0L && (nowMs - seenBasisMs) >= requiredAfterSeenMs
    }

    private suspend fun acknowledgeLocalDelivery(
        conversationId: String,
        userId: String,
        messages: List<ChatMessage>
    ) {
        val now = nowIso()
        messages.take(25).forEach { msg ->
            runCatching {
                val updatedDelivered = (msg.deliveredTo + userId).distinct().take(50)
                val body = JSONObject().apply {
                    put("delivered_to", listToJsonArray(updatedDelivered))
                    put("updated_at", now)
                }
                supabase.restPatch(
                    table = "messages",
                    queryParams = listOf("id" to "eq.${msg.id}", "conversation_id" to "eq.$conversationId"),
                    body = body,
                    returnRepresentation = false,
                    broadcast = false
                )
            }
        }
    }

    /**
     * Seen-triggered server auto-delete cleanup:
     * Deletes a sender's temporary server copy from Supabase Storage + messages table ONLY when:
     * 1. It is a multi-user conversation (never auto-prune Saved Messages self-chat),
     * 2. ALL intended recipients in memberUids have BOTH delivered (`delivered_to`) AND seen (`read_by`),
     * 3. The message & local full-quality media are safely persisted on-device in Room / LocalMediaStore, AND
     * 4. The post-seen retention window has elapsed AFTER the message was delivered & seen:
     *      - Images / photos: 3 hours after seen
     *      - Text, voice messages, and other messages: 12 hours after seen
     * Local Room history and local full-quality media files are NEVER deleted by this cleanup.
     */
    private suspend fun pruneDeliveredServerCopiesIfEligible(userId: String, conversationId: String) {
        val nowMs = System.currentTimeMillis()
        val lastRun = lastPruneByConversation[conversationId] ?: 0L
        if (nowMs - lastRun < PRUNE_COOLDOWN_MS) return
        lastPruneByConversation[conversationId] = nowMs

        val candidates = messageDao.getSentUnprunedMessages(userId, conversationId)
        for (entity in candidates.take(25)) {
            val members = runCatching { jsonArrayToStringList(JSONArray(entity.memberUidsJson)) }
                .getOrDefault(emptyList())
                .distinct()
            if (members.size <= 1) continue // Preserve Saved Messages self-chat

            val delivered = runCatching { jsonArrayToStringList(JSONArray(entity.deliveredToJson)) }
                .getOrDefault(emptyList())
                .toSet()
            val readBy = runCatching { jsonArrayToStringList(JSONArray(entity.readByJson)) }
                .getOrDefault(emptyList())
                .toSet()

            // Timer starts STRICTLY after delivered AND seen by all recipients
            val allRecipientsDelivered = members.all { it in delivered }
            val allRecipientsSeen = members.all { it in readBy }
            if (!allRecipientsDelivered || !allRecipientsSeen) continue

            val seenAtMs = recordSeenAtMsIfAbsent(
                messageId = entity.id,
                seenAtMs = entity.updatedAtMs.coerceAtMost(nowMs)
            )
            val elapsedSinceSeenMs = nowMs - seenAtMs
            val isImage = entity.messageType.equals("image", ignoreCase = true)
            val isVideo = entity.messageType.equals("video", ignoreCase = true)
            val requiredAfterSeenMs = when {
                isVideo -> SERVER_VIDEO_AFTER_DOWNLOAD_MS
                isImage -> SERVER_IMAGE_AFTER_SEEN_MS
                else -> SERVER_TEXT_VOICE_AFTER_SEEN_MS
            }
            if (elapsedSinceSeenMs < requiredAfterSeenMs) continue

            val hasMedia = LocalMediaStore.isMediaMessageType(entity.messageType) && !entity.remoteMediaUrl.isNullOrBlank()
            // Confirm local copy exists before cleaning up temporary server copy
            val localMediaReady = !hasMedia || entity.mediaClearedLocally ||
                mediaStore.isLocalFileValid(entity.localMediaPath, isImage)
            if (!localMediaReady) continue

            var storageCleaned = true
            if (hasMedia && entity.remoteMediaUrl?.startsWith("http") == true) {
                storageCleaned = supabase.deleteStorageObjectByPublicUrl(entity.remoteMediaUrl)
            }
            if (storageCleaned) {
                runCatching {
                    if (isVideo) {
                        // Only free the server storage object & clear media_url — NEVER hard-delete the
                        // video message row so downloaded copies stay in chat permanently until deleted from Gallery.
                        supabase.restPatch(
                            table = "messages",
                            queryParams = listOf("id" to "eq.${entity.id}", "sender_id" to "eq.$userId"),
                            body = JSONObject().apply { put("media_url", JSONObject.NULL) },
                            returnRepresentation = false,
                            broadcast = true
                        )
                    } else {
                        supabase.restDelete(
                            "messages",
                            listOf("id" to "eq.${entity.id}", "sender_id" to "eq.$userId")
                        )
                    }
                    messageDao.markServerPruned(userId, entity.id)
                    clearSeenAtMs(entity.id)
                }
            }
        }
    }

    suspend fun getOrCreateDirectConversation(
        myProfile: UserProfile,
        peerProfile: UserProfile
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val sortedIds = listOf(uid, peerProfile.userId).sorted()
        val convId = "dm_${sortedIds[0].take(20)}_${sortedIds[1].take(20)}"
        return try {
            val isSelf = uid == peerProfile.userId
            val members = if (isSelf) listOf(uid) else listOf(uid, peerProfile.userId)
            val memberNames = if (isSelf) {
                mapOf(uid to myProfile.displayName.ifBlank { myProfile.username })
            } else {
                mapOf(
                    uid to myProfile.displayName.ifBlank { myProfile.username },
                    peerProfile.userId to peerProfile.displayName.ifBlank { peerProfile.username }
                )
            }
            val memberUsernames = if (isSelf) {
                mapOf(uid to myProfile.username)
            } else {
                mapOf(
                    uid to myProfile.username,
                    peerProfile.userId to peerProfile.username
                )
            }
            val nowTs = AppTimestamp.now()
            val localConv = Conversation(
                id = convId,
                kind = "direct",
                memberUids = members,
                adminUids = listOf(uid),
                title = if (isSelf) "Saved Messages (You)" else "",
                description = if (isSelf) "Personal notes & saved messages" else "",
                memberNames = memberNames,
                memberUsernames = memberUsernames,
                lastMessageText = "",
                lastMessageType = "text",
                lastMessageSenderId = uid,
                lastMessageAt = nowTs,
                createdBy = uid,
                createdAt = nowTs,
                updatedAt = nowTs
            )
            if (conversationDao.getById(uid, convId) == null) {
                conversationDao.upsert(localConv.toEntity(uid))
            }

            val existing = supabase.restGet(
                table = "conversations",
                queryParams = listOf("id" to "eq.$convId", "limit" to "1")
            )
            if (existing.length() == 0) {
                val now = nowIso()
                val payload = JSONObject().apply {
                    put("id", convId)
                    put("kind", "direct")
                    put("member_uids", listToJsonArray(members))
                    put("admin_uids", listToJsonArray(listOf(uid)))
                    put("title", if (isSelf) "Saved Messages (You)" else "")
                    put("description", if (isSelf) "Personal notes & saved messages" else "")
                    put("member_names", mapToJsonObject(memberNames))
                    put("member_usernames", mapToJsonObject(memberUsernames))
                    put("last_message_text", "")
                    put("last_message_type", "text")
                    put("last_message_sender_id", uid)
                    put("last_message_at", now)
                    put("created_by", uid)
                    put("updated_at", now)
                }
                supabase.restPost("conversations", payload, upsert = true, onConflict = "id")
            } else {
                val remoteConv = parseConversation(existing.getJSONObject(0))
                conversationDao.upsert(remoteConv.toEntity(uid))
                updateChatPref(convId, hidden = false, archived = if (isSelf) false else null)
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        myProfile: UserProfile,
        title: String,
        description: String,
        avatarBase64: String?,
        members: List<UserProfile>
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Group name is required."))
        val allProfiles = (listOf(myProfile) + members).distinctBy { it.userId }.take(50)
        val convId = "grp_${UUID.randomUUID()}"
        return try {
            val storedAvatar = supabase.uploadBase64ToStorageOrFallback(
                ownerUid = uid,
                folder = "groups",
                mediaValue = avatarBase64,
                extension = "jpg",
                contentType = "image/jpeg"
            )
            val nowMs = System.currentTimeMillis()
            val now = nowIso(nowMs)
            val memberUids = allProfiles.map { it.userId }
            val memberNames = allProfiles.associate { it.userId to it.displayName.ifBlank { it.username } }
            val memberUsernames = allProfiles.associate { it.userId to it.username }
            val createdMsg = "${myProfile.displayName} created group \"$cleanTitle\""
            val payload = JSONObject().apply {
                put("id", convId)
                put("kind", "group")
                put("member_uids", listToJsonArray(memberUids))
                put("admin_uids", listToJsonArray(listOf(uid)))
                put("title", cleanTitle)
                put("description", description.trim().take(300))
                if (!storedAvatar.isNullOrBlank()) put("avatar_url", storedAvatar)
                put("member_names", mapToJsonObject(memberNames))
                put("member_usernames", mapToJsonObject(memberUsernames))
                put("last_message_text", createdMsg)
                put("last_message_type", "text")
                put("last_message_sender_id", uid)
                put("last_message_at", now)
                put("created_by", uid)
                put("updated_at", now)
            }
            supabase.restPost("conversations", payload)
            conversationDao.upsert(
                Conversation(
                    id = convId,
                    kind = "group",
                    memberUids = memberUids,
                    adminUids = listOf(uid),
                    title = cleanTitle,
                    description = description.trim().take(300),
                    avatarBase64 = storedAvatar,
                    memberNames = memberNames,
                    memberUsernames = memberUsernames,
                    lastMessageText = createdMsg,
                    lastMessageType = "text",
                    lastMessageSenderId = uid,
                    lastMessageAt = AppTimestamp(nowMs),
                    createdBy = uid,
                    createdAt = AppTimestamp(nowMs),
                    updatedAt = AppTimestamp(nowMs)
                ).toEntity(uid)
            )
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateGroupInfo(
        conversation: Conversation,
        title: String,
        description: String,
        memberUids: List<String>,
        adminUids: List<String>,
        memberNames: Map<String, String>,
        memberUsernames: Map<String, String>
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80).ifBlank { "Group Chat" }
            val cleanDesc = description.trim().take(300)
            val body = JSONObject().apply {
                put("title", cleanTitle)
                put("description", cleanDesc)
                put("member_uids", listToJsonArray(memberUids.distinct().take(50)))
                put("admin_uids", listToJsonArray(adminUids.distinct().take(20)))
                put("member_names", mapToJsonObject(memberNames))
                put("member_usernames", mapToJsonObject(memberUsernames))
                put("updated_at", nowIso())
            }
            supabase.restPatch("conversations", listOf("id" to "eq.${conversation.id}"), body)
            conversationDao.upsert(
                conversation.copy(
                    title = cleanTitle,
                    description = cleanDesc,
                    memberUids = memberUids.distinct().take(50),
                    adminUids = adminUids.distinct().take(20),
                    memberNames = memberNames,
                    memberUsernames = memberUsernames,
                    updatedAt = AppTimestamp.now()
                ).toEntity(uid)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Local-first outgoing send:
     * 1. Persists outgoing message + local media file into Room immediately (`syncStatus = "pending"`).
     * 2. Deduplicates media upload by content hash if already uploaded.
     * 3. Sends idempotently to Supabase with explicit client UUID (`onConflict = "id"`).
     * 4. Marks `"sent"` on success, or `"failed"` on offline error for later automatic/manual retry.
     */
    suspend fun sendMessage(
        conversation: Conversation,
        senderName: String,
        messageType: String,
        text: String,
        mediaBase64: String? = null,
        mediaName: String? = null,
        mediaDurationSec: Int? = null,
        waveform: List<Int>? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        contactName: String? = null,
        contactUsername: String? = null,
        replyTo: ChatMessage? = null,
        forwarded: Boolean = false
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (conversation.isReadOnlyProtectedPeer(uid)) {
            return Result.failure(IllegalAccessException("You cannot send messages to this account."))
        }
        val cleanText = text.trim().take(4000)
        if (AttachmentPolicy.isBlockedVideoType(messageType = messageType, fileName = mediaName)) {
            return Result.failure(IllegalArgumentException(AttachmentPolicy.BLOCKED_VIDEO_MESSAGE))
        }
        if (messageType == "text" && cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Message cannot be empty."))
        }
        if (mediaBase64 != null && mediaBase64.length > 11_000_000) {
            return Result.failure(IllegalArgumentException("Attachment exceeds 8MB upload limit."))
        }

        val messageId = UUID.randomUUID().toString()
        val nowMs = System.currentTimeMillis()
        val cleanSenderName = senderName.trim().take(60).ifBlank { "UChat User" }
        val preview = buildConversationPreview(messageType, cleanText, mediaName, mediaDurationSec, contactName)

        // 1. Save outgoing message locally in Room immediately
        val initialEntity = MessageEntity(
            ownerUid = uid,
            id = messageId,
            conversationId = conversation.id,
            senderId = uid,
            senderName = cleanSenderName,
            memberUidsJson = listToJsonArray(conversation.memberUids).toString(),
            messageType = messageType,
            text = cleanText,
            remoteMediaUrl = mediaBase64?.takeIf { it.startsWith("https://") || it.startsWith("http://") },
            localMediaPath = null,
            mediaName = mediaName?.take(160),
            mediaMimeType = null,
            mediaSizeBytes = null,
            mediaDurationSec = mediaDurationSec?.coerceIn(0, 3600)?.toLong(),
            waveformJson = waveform?.take(64)?.let { listToJsonArray(it).toString() },
            latitude = latitude,
            longitude = longitude,
            contactName = contactName?.take(80),
            contactUsername = contactUsername?.take(30),
            replyToId = replyTo?.id?.take(128),
            replyToText = replyTo?.let {
                when (it.messageType) {
                    "sticker", "klipy_sticker" -> if (!it.mediaName.isNullOrBlank()) "🎨 Sticker • ${it.mediaName}" else "🎨 Sticker"
                    "gif" -> if (!it.mediaName.isNullOrBlank()) "🎞️ GIF • ${it.mediaName}" else "🎞️ GIF"
                    else -> it.text.ifBlank { "[${it.messageType}]" }
                }.take(200)
            },
            replyToSender = replyTo?.senderName?.take(60),
            forwarded = forwarded,
            edited = false,
            deleted = false,
            deliveredToJson = listToJsonArray(listOf(uid)).toString(),
            readByJson = listToJsonArray(listOf(uid)).toString(),
            starredByJson = "[]",
            reactionsJson = "{}",
            syncStatus = "pending",
            mediaClearedLocally = false,
            serverPruned = false,
            createdAtMs = nowMs,
            updatedAtMs = nowMs,
            persistedAtMs = nowMs
        )
        messageDao.upsert(initialEntity)
        if (conversationDao.getById(uid, conversation.id) == null) {
            conversationDao.upsert(conversation.toEntity(uid))
        }
        conversationDao.updateLastMessage(uid, conversation.id, preview, messageType, uid, nowMs)

        // 2. Save outgoing media locally into app-private internal storage immediately
        val savedLocalMedia = if (!mediaBase64.isNullOrBlank() && LocalMediaStore.isMediaMessageType(messageType)) {
            mediaStore.saveOutgoingMedia(
                ownerUid = uid,
                conversationId = conversation.id,
                messageId = messageId,
                messageType = messageType,
                mediaValue = mediaBase64,
                fileName = mediaName
            )
        } else {
            null
        }

        // 3. Dispatch to Supabase (reusing uploaded media URL if identical content already uploaded)
        val refreshedEntity = messageDao.getById(uid, messageId) ?: initialEntity.copy(
            localMediaPath = savedLocalMedia?.localPath,
            mediaSizeBytes = savedLocalMedia?.sizeBytes
        )
        return syncMessageEntityToSupabase(uid, refreshedEntity, inlineMediaBase64 = mediaBase64)
    }

    suspend fun retryMessage(userId: String, messageId: String): Result<Unit> {
        val entity = messageDao.getById(userId, messageId)
            ?: return Result.failure(IllegalStateException("Message not found locally."))
        if (entity.messageType.equals("video", ignoreCase = true)) {
            return retryVideoUpload(userId, messageId)
        }
        messageDao.updateSyncState(userId, messageId, "pending", entity.remoteMediaUrl, System.currentTimeMillis())
        return syncMessageEntityToSupabase(userId, entity.copy(syncStatus = "pending"), inlineMediaBase64 = null)
    }

    suspend fun flushPendingMessages(userId: String) {
        val pending = withContext(Dispatchers.IO) { messageDao.getPendingOrFailedMessages(userId) }
        for (entity in pending.take(10)) {
            // Never auto-flush videos through generic byte-array path; videos stream separately.
            if (entity.messageType.equals("video", ignoreCase = true)) continue
            if (entity.syncStatus == "pending" || (System.currentTimeMillis() - entity.updatedAtMs) > 8_000L) {
                syncMessageEntityToSupabase(userId, entity, inlineMediaBase64 = null)
            }
        }
    }

    /**
     * Stages a video (max 100 MB, max 3 min) locally FIRST so it appears instantly ONLY to the sender
     * with live upload progress & speed. Only after Cloudflare R2 upload succeeds is the message row
     * published to Supabase for the recipient to see & download.
     */
    suspend fun sendVideoFromUri(
        conversation: Conversation,
        senderName: String,
        videoUri: android.net.Uri,
        caption: String = "",
        replyTo: ChatMessage? = null,
        trimStartMs: Long? = null,
        trimEndMs: Long? = null,
        onCreatedMessageId: (String) -> Unit = {}
    ): Result<String> {
        val ctx = appContext ?: return Result.failure(IllegalStateException("App context unavailable."))
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (conversation.isReadOnlyProtectedPeer(uid)) {
            return Result.failure(IllegalAccessException("You cannot send messages to this account."))
        }

        val quota = VideoTransferManager.checkVideoSendQuota(ctx, uid)
        if (!quota.allowed) {
            return Result.failure(IllegalStateException(quota.errorMessage ?: "Video sending limit reached."))
        }

        val meta = VideoMediaHelper.inspectVideo(ctx, videoUri)
            ?: return Result.failure(IllegalArgumentException("Could not read video file."))

        val effectiveStartMs = (trimStartMs ?: 0L).coerceIn(0L, meta.durationMs)
        val effectiveEndMs = (trimEndMs ?: meta.durationMs).coerceIn(effectiveStartMs, meta.durationMs)
        val needsTrim = effectiveStartMs > 250L || (meta.durationMs - effectiveEndMs) > 250L
        val selectedDurationMs = if (needsTrim) (effectiveEndMs - effectiveStartMs) else meta.durationMs
        if (selectedDurationMs > AttachmentPolicy.MAX_VIDEO_DURATION_MS + 1_500L) {
            return Result.failure(IllegalArgumentException("Selected video segment must be 3 minutes or shorter."))
        }
        if (!needsTrim && meta.sizeBytes > AttachmentPolicy.MAX_VIDEO_BYTES) {
            return Result.failure(IllegalArgumentException("Video must be 100 MB or smaller."))
        }

        val messageId = UUID.randomUUID().toString()
        val ext = if (needsTrim) "mp4" else AttachmentPolicy.extractExtension(meta.displayName).ifBlank { "mp4" }
        val mimeOut = if (needsTrim) "video/mp4" else meta.mimeType
        val safeUid = uid.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "user" }
        val videosDir = File(File(File(ctx.filesDir, "uchat_media"), safeUid), LocalMediaStore.CATEGORY_VIDEOS)
            .apply { mkdirs() }
        val localFile = File(videosDir, "vid_${messageId.take(16)}.$ext")

        val stagedBytes: Long = if (needsTrim) {
            val rawTemp = File(ctx.cacheDir, "uchat_trim_src_${messageId.take(12)}.mp4")
            try {
                val rawBytes = VideoMediaHelper.stageVideoToLocalFile(
                    context = ctx,
                    uri = videoUri,
                    destFile = rawTemp,
                    maxBytes = 512L * 1024L * 1024L // Allow trimming larger source videos down to <=100 MB
                )
                if (rawBytes <= 0L) {
                    return Result.failure(IllegalArgumentException("Could not read selected video to trim."))
                }
                val trimmedOk = VideoMediaHelper.trimVideoLossless(
                    sourceFile = rawTemp,
                    destFile = localFile,
                    startMs = effectiveStartMs,
                    endMs = effectiveEndMs
                )
                if (!trimmedOk || !localFile.exists() || localFile.length() <= 0L) {
                    return Result.failure(IllegalArgumentException("Could not trim this video format."))
                }
                if (localFile.length() > AttachmentPolicy.MAX_VIDEO_BYTES) {
                    runCatching { localFile.delete() }
                    return Result.failure(IllegalArgumentException("Trimmed clip exceeds 100 MB. Select a shorter range."))
                }
                localFile.length()
            } finally {
                runCatching { rawTemp.delete() }
            }
        } else {
            VideoMediaHelper.stageVideoToLocalFile(
                context = ctx,
                uri = videoUri,
                destFile = localFile,
                maxBytes = AttachmentPolicy.MAX_VIDEO_BYTES
            )
        }
        if (stagedBytes <= 0L) {
            return Result.failure(IllegalArgumentException("Video exceeds the 100 MB limit or could not be copied."))
        }
        val finalDurationSec = ((selectedDurationMs + 500L) / 1000L).toInt().coerceAtLeast(if (selectedDurationMs > 0L) 1 else 0)
        VideoMediaHelper.extractAndSaveVideoThumbnail(localFile)

        val nowMs = System.currentTimeMillis()
        val cleanText = caption.trim().take(4000)
        val cleanSenderName = senderName.trim().take(60).ifBlank { "UChat User" }
        val displayName = if (needsTrim) {
            AttachmentPolicy.ensureFileExtension(meta.displayName.substringBeforeLast('.') + "_trim", "video/mp4")
        } else meta.displayName
        val preview = buildConversationPreview("video", cleanText, displayName, finalDurationSec, null)

        val localEntity = MessageEntity(
            ownerUid = uid,
            id = messageId,
            conversationId = conversation.id,
            senderId = uid,
            senderName = cleanSenderName,
            memberUidsJson = listToJsonArray(conversation.memberUids).toString(),
            messageType = "video",
            text = cleanText,
            remoteMediaUrl = null,
            localMediaPath = localFile.absolutePath,
            mediaName = displayName.take(160),
            mediaMimeType = mimeOut,
            mediaSizeBytes = stagedBytes,
            mediaDurationSec = finalDurationSec.toLong(),
            waveformJson = null,
            latitude = null,
            longitude = null,
            contactName = null,
            contactUsername = null,
            replyToId = replyTo?.id?.take(128),
            replyToText = replyTo?.let {
                when (it.messageType) {
                    "sticker", "klipy_sticker" -> "🎨 Sticker"
                    "gif" -> "🎞️ GIF"
                    "video" -> "🎬 Video"
                    else -> it.text.ifBlank { "[${it.messageType}]" }
                }.take(200)
            },
            replyToSender = replyTo?.senderName?.take(60),
            forwarded = false,
            edited = false,
            deleted = false,
            deliveredToJson = listToJsonArray(listOf(uid)).toString(),
            readByJson = listToJsonArray(listOf(uid)).toString(),
            starredByJson = "[]",
            reactionsJson = "{}",
            syncStatus = "uploading",
            mediaClearedLocally = false,
            serverPruned = false,
            createdAtMs = nowMs,
            updatedAtMs = nowMs,
            persistedAtMs = nowMs
        )
        messageDao.upsert(localEntity)
        if (conversationDao.getById(uid, conversation.id) == null) {
            conversationDao.upsert(conversation.toEntity(uid))
        }
        conversationDao.updateLastMessage(uid, conversation.id, preview, "video", uid, nowMs)
        onCreatedMessageId(messageId)
        VideoTransferManager.recordVideoSendAttempt(ctx, uid, messageId, nowMs)

        return uploadAndPublishVideo(uid, localEntity, localFile, mimeOut, ext).map { messageId }
    }

    suspend fun retryVideoUpload(userId: String, messageId: String): Result<Unit> {
        val ctx = appContext
        val entity = messageDao.getById(userId, messageId)
            ?: return Result.failure(IllegalStateException("Video message not found locally."))
        val localPath = entity.localMediaPath
            ?: return Result.failure(IllegalStateException("Local video file is missing."))
        val file = File(localPath)
        if (!file.exists() || file.length() <= 0L) {
            return Result.failure(IllegalStateException("Local video file is missing."))
        }
        if (ctx != null && entity.remoteMediaUrl.isNullOrBlank()) {
            val quota = VideoTransferManager.checkVideoSendQuota(ctx, userId)
            if (!quota.allowed) {
                return Result.failure(IllegalStateException(quota.errorMessage ?: "Video sending limit reached."))
            }
            VideoTransferManager.recordVideoSendAttempt(ctx, userId, messageId)
        }
        val ext = AttachmentPolicy.extractExtension(entity.mediaName ?: file.name).ifBlank { "mp4" }
        val mime = entity.mediaMimeType?.takeIf { it.startsWith("video/") }
            ?: AttachmentPolicy.resolveMimeType(entity.mediaName ?: file.name, null, "videos")
        messageDao.updateSyncState(userId, messageId, "uploading", entity.remoteMediaUrl, System.currentTimeMillis())
        return uploadAndPublishVideo(userId, entity.copy(syncStatus = "uploading"), file, mime, ext)
    }

    private suspend fun uploadAndPublishVideo(
        uid: String,
        entity: MessageEntity,
        localFile: File,
        mimeType: String,
        extension: String
    ): Result<Unit> {
        val ctx = appContext
        val origBytes = localFile.length()
        return try {
            var fileToUpload = localFile
            var uploadExt = extension
            var uploadMime = mimeType
            if (entity.remoteMediaUrl.isNullOrBlank() && origBytes >= 1_500_000L) {
                VideoTransferManager.updateTransfer(
                    VideoTransferState(
                        messageId = entity.id,
                        direction = TransferDirection.UPLOAD,
                        bytesTransferred = 0L,
                        totalBytes = 100L,
                        speedBytesPerSec = 0.0,
                        phaseLabel = "Optimizing"
                    )
                )
                val compressedTarget = File(localFile.parentFile, "${localFile.nameWithoutExtension}_opt.mp4")
                val resultFile = com.example.media.VideoCompressor.compressForUpload(
                    sourceFile = localFile,
                    destFile = compressedTarget,
                    onProgress = { frac ->
                        VideoTransferManager.updateTransfer(
                            VideoTransferState(
                                messageId = entity.id,
                                direction = TransferDirection.UPLOAD,
                                bytesTransferred = (frac * 100f).toLong().coerceIn(0L, 100L),
                                totalBytes = 100L,
                                speedBytesPerSec = 0.0,
                                phaseLabel = "Optimizing"
                            )
                        )
                    }
                )
                if (resultFile !== localFile && resultFile.exists() && resultFile.length() > 0L) {
                    fileToUpload = resultFile
                    uploadExt = "mp4"
                    uploadMime = "video/mp4"
                    runCatching {
                        VideoMediaHelper.extractAndSaveVideoThumbnail(resultFile)
                        messageDao.attachLocalMedia(uid, entity.id, resultFile.absolutePath, resultFile.length(), uploadMime)
                        localFile.delete()
                        VideoMediaHelper.thumbnailFileForVideo(localFile).delete()
                    }
                }
            }

            val totalBytes = fileToUpload.length()
            VideoTransferManager.updateTransfer(
                VideoTransferState(
                    messageId = entity.id,
                    direction = TransferDirection.UPLOAD,
                    bytesTransferred = 0L,
                    totalBytes = totalBytes,
                    speedBytesPerSec = 0.0
                )
            )

            val uploadedUrl = entity.remoteMediaUrl?.takeIf { it.startsWith("http") }
                ?: supabase.uploadFileToR2WithProgress(
                    ownerUid = uid,
                    folder = LocalMediaStore.CATEGORY_VIDEOS,
                    file = fileToUpload,
                    extension = uploadExt,
                    contentType = uploadMime,
                    onProgress = { written, total, speed ->
                        VideoTransferManager.updateTransfer(
                            VideoTransferState(
                                messageId = entity.id,
                                direction = TransferDirection.UPLOAD,
                                bytesTransferred = written,
                                totalBytes = total,
                                speedBytesPerSec = speed
                            )
                        )
                    }
                ).getOrElse { throw it }

            if (ctx != null) {
                VideoTransferManager.recordRemoteSize(ctx, uploadedUrl, totalBytes)
            }

            // Now publish message row to Supabase so the recipient sees it ONLY once upload completes
            val members = runCatching { jsonArrayToStringList(JSONArray(entity.memberUidsJson)) }
                .getOrDefault(listOf(uid))
            val convE2eeKey = resolveDirectE2eeKey(uid, entity.conversationId, members)
            val nowMs = System.currentTimeMillis()
            val nowStr = nowIso(nowMs)
            val outgoingText = if (convE2eeKey != null && entity.text.isNotBlank()) {
                E2eeCryptoManager.encryptText(entity.text, convE2eeKey)
            } else {
                entity.text
            }
            val outgoingReplyText = if (convE2eeKey != null && !entity.replyToText.isNullOrBlank()) {
                E2eeCryptoManager.encryptText(entity.replyToText, convE2eeKey)
            } else {
                entity.replyToText.orEmpty()
            }

            val msgPayload = JSONObject().apply {
                put("id", entity.id)
                put("conversation_id", entity.conversationId)
                put("sender_id", uid)
                put("sender_name", entity.senderName)
                put("member_uids", listToJsonArray(members))
                put("message_type", "video")
                put("text", outgoingText)
                put("media_url", uploadedUrl)
                if (!entity.mediaName.isNullOrBlank()) put("media_name", entity.mediaName)
                if (entity.mediaDurationSec != null) put("media_duration_sec", entity.mediaDurationSec)
                if (!entity.replyToId.isNullOrBlank()) {
                    put("reply_to_id", entity.replyToId)
                    put("reply_to_text", outgoingReplyText)
                    put("reply_to_sender", entity.replyToSender.orEmpty())
                }
                put("forwarded", entity.forwarded)
                put("edited", entity.edited)
                put("deleted", false)
                put("delivered_to", listToJsonArray(listOf(uid)))
                put("read_by", listToJsonArray(listOf(uid)))
                put("starred_by", listToJsonArray(emptyList()))
                put("reactions", JSONObject())
                put("created_at", nowIso(entity.createdAtMs))
                put("updated_at", nowStr)
            }
            supabase.restPost("messages", msgPayload, upsert = true, onConflict = "id")

            messageDao.updateSyncState(uid, entity.id, "sent", uploadedUrl, nowMs)
            messageDao.attachLocalMedia(uid, entity.id, fileToUpload.absolutePath, totalBytes, uploadMime)

            val plainPreview = buildConversationPreview(
                "video",
                entity.text,
                entity.mediaName,
                entity.mediaDurationSec?.toInt(),
                null
            )
            val remotePreview = if (convE2eeKey != null && plainPreview.isNotBlank()) {
                E2eeCryptoManager.encryptText(plainPreview, convE2eeKey)
            } else {
                plainPreview
            }
            runCatching {
                supabase.restPatch(
                    "conversations",
                    listOf("id" to "eq.${entity.conversationId}"),
                    JSONObject().apply {
                        put("last_message_text", remotePreview)
                        put("last_message_type", "video")
                        put("last_message_sender_id", uid)
                        put("last_message_at", nowStr)
                        put("typing_uid", "")
                        put("updated_at", nowStr)
                    }
                )
            }
            VideoTransferManager.clearTransfer(entity.id)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            VideoTransferManager.clearTransfer(entity.id)
            if (ctx != null && entity.remoteMediaUrl.isNullOrBlank()) {
                VideoTransferManager.rollbackVideoSendAttempt(ctx, uid, entity.id)
            }
            messageDao.updateSyncState(uid, entity.id, "failed", entity.remoteMediaUrl, System.currentTimeMillis())
            throw ce
        } catch (e: Exception) {
            VideoTransferManager.clearTransfer(entity.id)
            if (ctx != null && entity.remoteMediaUrl.isNullOrBlank()) {
                VideoTransferManager.rollbackVideoSendAttempt(ctx, uid, entity.id)
            }
            messageDao.updateSyncState(uid, entity.id, "failed", entity.remoteMediaUrl, System.currentTimeMillis())
            Result.failure(e)
        }
    }

    /**
     * Manually downloads a received video with live speed & progress, generates its thumbnail,
     * saves it into the device Gallery (`Movies/UChat`), and schedules exact 1-hour server removal.
     */
    suspend fun downloadVideoMessage(
        userId: String,
        messageId: String
    ): Result<Boolean> {
        val ctx = appContext ?: return Result.failure(IllegalStateException("App context unavailable."))
        val entity = messageDao.getById(userId, messageId)
            ?: return Result.failure(IllegalStateException("Video message not found."))
        val remoteUrl = entity.remoteMediaUrl?.takeIf { it.startsWith("http") }
            ?: return Result.failure(IllegalStateException("This video is no longer available on the server."))

        val ext = AttachmentPolicy.extractExtension(entity.mediaName).ifBlank { "mp4" }
        val mime = entity.mediaMimeType?.takeIf { it.startsWith("video/") }
            ?: AttachmentPolicy.resolveMimeType(entity.mediaName, null, "videos")
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "user" }
        val videosDir = File(File(File(ctx.filesDir, "uchat_media"), safeUid), LocalMediaStore.CATEGORY_VIDEOS)
            .apply { mkdirs() }
        val destFile = File(videosDir, "vid_${messageId.take(16)}.$ext")
        val expectedBytes = entity.mediaSizeBytes?.takeIf { it > 0L }
            ?: VideoTransferManager.getCachedRemoteSize(ctx, remoteUrl)
            ?: 0L

        VideoTransferManager.updateTransfer(
            VideoTransferState(
                messageId = messageId,
                direction = TransferDirection.DOWNLOAD,
                bytesTransferred = 0L,
                totalBytes = expectedBytes,
                speedBytesPerSec = 0.0,
                isIndeterminate = expectedBytes <= 0L
            )
        )

        return try {
            val sizeBytes = supabase.downloadUrlToFileWithProgress(
                url = remoteUrl,
                destFile = destFile,
                expectedBytes = expectedBytes,
                onProgress = { read, total, speed ->
                    VideoTransferManager.updateTransfer(
                        VideoTransferState(
                            messageId = messageId,
                            direction = TransferDirection.DOWNLOAD,
                            bytesTransferred = read,
                            totalBytes = total,
                            speedBytesPerSec = speed,
                            isIndeterminate = total <= 0L
                        )
                    )
                }
            ).getOrElse { throw it }

            VideoTransferManager.recordRemoteSize(ctx, remoteUrl, sizeBytes)
            VideoMediaHelper.extractAndSaveVideoThumbnail(destFile)
            messageDao.attachLocalMedia(userId, messageId, destFile.absolutePath, sizeBytes, mime)

            // Save downloaded video straight to device Gallery (Movies/UChat) and keep its URI
            val galleryRes = VideoMediaHelper.saveVideoToGallery(
                context = ctx,
                sourceFile = destFile,
                displayName = entity.mediaName,
                mimeType = mime
            )
            val savedToGallery = galleryRes.isSuccess
            if (savedToGallery) {
                VideoTransferManager.markSavedToGallery(ctx, messageId, galleryRes.getOrNull()?.toString())
            }

            // Schedule exact 1-hour post-download removal from Cloudflare R2 & Supabase
            if (entity.senderId != userId) {
                VideoTransferManager.scheduleServerDeletionInOneHour(
                    context = ctx,
                    messageId = messageId,
                    conversationId = entity.conversationId,
                    remoteUrl = remoteUrl,
                    downloadedAtMs = System.currentTimeMillis()
                )
            }

            VideoTransferManager.clearTransfer(messageId)
            Result.success(savedToGallery)
        } catch (ce: CancellationException) {
            VideoTransferManager.clearTransfer(messageId)
            throw ce
        } catch (e: Exception) {
            VideoTransferManager.clearTransfer(messageId)
            Result.failure(e)
        }
    }

    suspend fun fetchVideoRemoteSizeIfMissing(url: String) {
        val ctx = appContext ?: return
        if (!url.startsWith("http")) return
        if (VideoTransferManager.getCachedRemoteSize(ctx, url) != null) return
        if (!VideoTransferManager.markSizeFetchStarted(url)) return
        try {
            val len = supabase.fetchRemoteContentLength(url)
            if (len != null && len > 0L) {
                VideoTransferManager.recordRemoteSize(ctx, url, len)
            }
        } finally {
            VideoTransferManager.markSizeFetchFinished(url)
        }
    }

    suspend fun sweepDueVideoDeletions() {
        val ctx = appContext ?: return
        val deletedIds = VideoTransferManager.sweepDueServerDeletions(ctx, supabase)
        val uid = runCatching { requireUserId() }.getOrNull()
        if (!uid.isNullOrBlank() && deletedIds.isNotEmpty()) {
            deletedIds.forEach { msgId ->
                runCatching { messageDao.markServerPruned(uid, msgId) }
            }
        }
    }

    private suspend fun syncMessageEntityToSupabase(
        uid: String,
        entity: MessageEntity,
        inlineMediaBase64: String?
    ): Result<Unit> {
        return try {
            val members = runCatching { jsonArrayToStringList(JSONArray(entity.memberUidsJson)) }
                .getOrDefault(listOf(uid))
            val convE2eeKey = resolveDirectE2eeKey(uid, entity.conversationId, members)

            var storedMediaUrl = entity.remoteMediaUrl?.takeIf {
                it.startsWith("https://") || it.startsWith("http://")
            }
            if (storedMediaUrl == null && LocalMediaStore.isMediaMessageType(entity.messageType)) {
                val rawBytes: ByteArray? = entity.localMediaPath?.let { path ->
                    withContext(Dispatchers.IO) {
                        val file = File(path)
                        if (file.exists() && file.length() > 0L) file.readBytes() else null
                    }
                } ?: inlineMediaBase64?.let { b64 ->
                    runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
                }

                if (rawBytes != null && rawBytes.isNotEmpty()) {
                    val category = LocalMediaStore.categoryForMessageType(entity.messageType)
                    val ext = LocalMediaStore.defaultExtensionForCategory(category, entity.mediaName)
                    val mime = LocalMediaStore.defaultMimeForCategory(category, entity.mediaName)
                    if (convE2eeKey != null) {
                        // Encrypt full-quality original bytes on-device before uploading to Supabase Storage
                        val encryptedBlob = E2eeCryptoManager.encryptBytes(rawBytes, convE2eeKey.secretKey)
                        storedMediaUrl = supabase.uploadBytesToStorage(
                            ownerUid = uid,
                            folder = category,
                            bytes = encryptedBlob,
                            extension = "enc",
                            contentType = "application/octet-stream"
                        ) ?: supabase.uploadBase64ToStorageOrFallback(
                            ownerUid = uid,
                            folder = category,
                            mediaValue = Base64.encodeToString(encryptedBlob, Base64.NO_WRAP),
                            extension = "enc",
                            contentType = "application/octet-stream"
                        )
                    } else {
                        // Direct raw binary upload preserves 100% original photo quality with zero downscaling
                        val base64Source = inlineMediaBase64 ?: Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                        storedMediaUrl = mediaStore.findReusableRemoteUrlForBase64(uid, base64Source)
                            ?: supabase.uploadBytesToStorage(
                                ownerUid = uid,
                                folder = category,
                                bytes = rawBytes,
                                extension = ext,
                                contentType = mime
                            )
                            ?: supabase.uploadBase64ToStorageOrFallback(
                                ownerUid = uid,
                                folder = category,
                                mediaValue = base64Source,
                                extension = ext,
                                contentType = mime
                            )
                    }
                }
            }

            val nowMs = System.currentTimeMillis()
            val nowStr = nowIso(nowMs)
            val waveform = entity.waveformJson?.let {
                runCatching { jsonArrayToLongList(JSONArray(it)) }.getOrNull()
            }

            val outgoingText = if (convE2eeKey != null && entity.text.isNotBlank() && !entity.deleted) {
                E2eeCryptoManager.encryptText(entity.text, convE2eeKey)
            } else {
                entity.text
            }
            val outgoingReplyText = if (convE2eeKey != null && !entity.replyToText.isNullOrBlank()) {
                E2eeCryptoManager.encryptText(entity.replyToText, convE2eeKey)
            } else {
                entity.replyToText.orEmpty()
            }

            val msgPayload = JSONObject().apply {
                put("id", entity.id)
                put("conversation_id", entity.conversationId)
                put("sender_id", uid)
                put("sender_name", entity.senderName)
                put("member_uids", listToJsonArray(members))
                put("message_type", entity.messageType)
                put("text", outgoingText)
                if (!storedMediaUrl.isNullOrBlank()) put("media_url", storedMediaUrl)
                if (!entity.mediaName.isNullOrBlank()) put("media_name", entity.mediaName)
                if (entity.mediaDurationSec != null) put("media_duration_sec", entity.mediaDurationSec)
                if (!waveform.isNullOrEmpty()) put("waveform", listToJsonArray(waveform))
                if (entity.latitude != null) put("latitude", entity.latitude)
                if (entity.longitude != null) put("longitude", entity.longitude)
                if (!entity.contactName.isNullOrBlank()) put("contact_name", entity.contactName)
                if (!entity.contactUsername.isNullOrBlank()) put("contact_username", entity.contactUsername)
                if (!entity.replyToId.isNullOrBlank()) {
                    put("reply_to_id", entity.replyToId)
                    put("reply_to_text", outgoingReplyText)
                    put("reply_to_sender", entity.replyToSender.orEmpty())
                }
                put("forwarded", entity.forwarded)
                put("edited", entity.edited)
                put("deleted", entity.deleted)
                put("delivered_to", listToJsonArray(listOf(uid)))
                put("read_by", listToJsonArray(listOf(uid)))
                put("starred_by", listToJsonArray(emptyList()))
                put("reactions", JSONObject())
                put("created_at", nowIso(entity.createdAtMs))
                put("updated_at", nowStr)
            }
            supabase.restPost("messages", msgPayload, upsert = true, onConflict = "id")

            messageDao.updateSyncState(
                ownerUid = uid,
                messageId = entity.id,
                syncStatus = "sent",
                remoteUrl = storedMediaUrl,
                updatedAtMs = nowMs
            )

            val plainPreview = buildConversationPreview(
                entity.messageType,
                entity.text,
                entity.mediaName,
                entity.mediaDurationSec?.toInt(),
                entity.contactName
            )
            // Keep server-side conversation preview E2EE encrypted for direct chats;
            // observeConversations transparently decrypts it so Chat List shows the real last message.
            val remotePreview = if (convE2eeKey != null && plainPreview.isNotBlank()) {
                E2eeCryptoManager.encryptText(plainPreview, convE2eeKey)
            } else {
                plainPreview
            }
            val convUpdate = JSONObject().apply {
                put("last_message_text", remotePreview)
                put("last_message_type", entity.messageType)
                put("last_message_sender_id", uid)
                put("last_message_at", nowStr)
                put("typing_uid", "")
                put("updated_at", nowStr)
            }
            runCatching {
                supabase.restPatch("conversations", listOf("id" to "eq.${entity.conversationId}"), convUpdate)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            messageDao.updateSyncState(
                ownerUid = uid,
                messageId = entity.id,
                syncStatus = "failed",
                remoteUrl = entity.remoteMediaUrl,
                updatedAtMs = System.currentTimeMillis()
            )
            Result.failure(e)
        }
    }

    private fun buildConversationPreview(
        messageType: String,
        cleanText: String,
        mediaName: String?,
        mediaDurationSec: Int?,
        contactName: String?
    ): String = when (messageType) {
        "sticker", "klipy_sticker" -> if (!mediaName.isNullOrBlank()) "🎨 Sticker • $mediaName" else "🎨 Sticker"
        "gif" -> if (!mediaName.isNullOrBlank()) "🎞️ GIF • $mediaName" else "🎞️ GIF"
        "animated_emoji" -> cleanText.ifBlank { "✨ Emoji" }
        "image" -> if (cleanText.isNotBlank()) "📷 $cleanText" else "📷 Photo"
        "private_image" -> if (mediaName == "opened") "Opened private photo" else "Private view photo"
        "video" -> if (cleanText.isNotBlank()) "🎬 $cleanText" else "🎬 Video"
        "voice" -> "🎤 Voice message (${mediaDurationSec ?: 0}s)"
        "document" -> "${AttachmentPolicy.previewPrefixForFile(mediaName, "document")} ${mediaName ?: "Document"}"
        "audio" -> "🎵 ${mediaName ?: "Audio file"}"
        "location" -> "📍 Shared location"
        "contact" -> "👤 Contact: ${contactName ?: "UChat User"}"
        else -> cleanText
    }.take(300)

    /**
     * Marks a Private View ("P") photo as opened immediately after the recipient closes it:
     * deletes the cached local file, clears Room URLs, deletes the R2 object, and patches Supabase
     * with media_url = null & media_name = "opened" so Android & Web both show "Opened".
     */
    suspend fun markPrivatePhotoOpened(conversationId: String, message: ChatMessage) =
        withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
            val uid = runCatching { requireUserId() }.getOrNull() ?: return@withContext
            if (message.senderId == uid || message.mediaName == "opened") return@withContext
            val nowMs = System.currentTimeMillis()
            val remoteUrl = message.mediaBase64?.takeIf { it.startsWith("http") }

            // Delete cached local file and Room media record immediately
            message.localMediaPath?.let { path ->
                runCatching { File(path).delete() }
            }
            runCatching { mediaStore.deleteMediaForMessage(uid, message.id) }
            runCatching { messageDao.markPrivatePhotoOpened(uid, message.id, nowMs) }

            // Delete server R2 object & clear Supabase row immediately (non-cancellable even after closing viewer)
            runCatching {
                if (!remoteUrl.isNullOrBlank()) {
                    supabase.deleteStorageObjectByPublicUrl(remoteUrl)
                }
                val patch = JSONObject().apply {
                    put("media_url", JSONObject.NULL)
                    put("media_name", "opened")
                    put("updated_at", nowIso(nowMs))
                }
                supabase.restPatch(
                    table = "messages",
                    queryParams = listOf(
                        "id" to "eq.${message.id}",
                        "conversation_id" to "eq.$conversationId"
                    ),
                    body = patch,
                    returnRepresentation = false,
                    broadcast = true
                )
            }
        }

    suspend fun setTyping(conversationId: String, typing: Boolean): Result<Unit> {
        val uid = supabase.currentUserId() ?: return Result.success(Unit)
        return try {
            val now = nowIso()
            val body = JSONObject().apply {
                put("typing_uid", if (typing) uid else "")
                put("typing_at", now)
                put("updated_at", now)
            }
            supabase.restPatch(
                table = "conversations",
                queryParams = listOf("id" to "eq.$conversationId"),
                body = body,
                returnRepresentation = false,
                broadcast = false
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun editMessage(conversationId: String, messageId: String, newText: String): Result<Unit> {
        val clean = newText.trim().take(4000)
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        return try {
            val uid = requireUserId()
            val nowMs = System.currentTimeMillis()
            val existing = messageDao.getById(uid, messageId)
            messageDao.updateEditedText(uid, messageId, clean, nowMs)
            val members = existing?.memberUidsJson?.let {
                runCatching { jsonArrayToStringList(JSONArray(it)) }.getOrDefault(emptyList())
            }.orEmpty()
            val convKey = resolveDirectE2eeKey(uid, conversationId, members)
            val outgoing = if (convKey != null) E2eeCryptoManager.encryptText(clean, convKey) else clean
            val body = JSONObject().apply {
                put("text", outgoing)
                put("edited", true)
                put("updated_at", nowIso(nowMs))
            }
            supabase.restPatch(
                "messages",
                listOf("id" to "eq.$messageId", "conversation_id" to "eq.$conversationId"),
                body
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun softDeleteMessage(conversationId: String, messageId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val nowMs = System.currentTimeMillis()
            val existing = messageDao.getById(uid, messageId)

            // 1. Delete immediately from local Room DB, local media storage, and timers
            messageDao.deleteByIdAllOwners(messageId)
            mediaStore.deleteMediaForMessageEverywhere(messageId)
            clearSeenAtMs(messageId)

            // 2. Delete attached media file from Supabase Storage via Storage API (zero trace)
            if (existing?.remoteMediaUrl?.startsWith("http") == true) {
                runCatching { supabase.deleteStorageObjectByPublicUrl(existing.remoteMediaUrl) }
            }

            // 3. Permanently hard-delete message row from Supabase server (zero trace in DB)
            runCatching {
                supabase.restRpc(
                    "uchat_delete_message_traceless",
                    JSONObject().apply {
                        put("p_conversation_id", conversationId)
                        put("p_message_id", messageId)
                    }
                )
            }
            runCatching {
                supabase.restDelete(
                    table = "messages",
                    queryParams = listOf("id" to "eq.$messageId", "conversation_id" to "eq.$conversationId")
                )
            }

            // 4. Refresh conversation preview to the latest remaining message with zero clue of deletion
            refreshConversationPreviewAfterDeletion(uid, conversationId, nowMs)
            supabase.notifyLocalChange("messages", "conversations")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun refreshConversationPreviewAfterDeletion(
        uid: String,
        conversationId: String,
        nowMs: Long
    ) {
        val prevMsg = messageDao.getMessagesForConversationSync(uid, conversationId)
            .lastOrNull { !it.deleted && it.text != "This message was deleted" }
        val convEntity = conversationDao.getById(uid, conversationId)
        val newLastText = when {
            prevMsg == null -> ""
            prevMsg.messageType == "image" -> if (prevMsg.text.isNotBlank()) "📷 ${prevMsg.text}" else "📷 Photo"
            prevMsg.messageType == "video" -> if (prevMsg.text.isNotBlank()) "🎬 ${prevMsg.text}" else "🎬 Video"
            prevMsg.messageType == "voice" -> "🎤 Voice message"
            prevMsg.messageType == "audio" -> "🎵 ${prevMsg.mediaName ?: "Audio"}"
            prevMsg.messageType == "document" -> "📄 ${prevMsg.mediaName ?: "Document"}"
            prevMsg.messageType == "sticker" || prevMsg.messageType == "klipy_sticker" -> "🎨 Sticker"
            prevMsg.messageType == "gif" -> "🎞️ GIF"
            prevMsg.messageType == "animated_emoji" -> prevMsg.text.ifBlank { "✨ Emoji" }
            prevMsg.messageType == "location" -> "📍 Location"
            prevMsg.messageType == "contact" -> "👤 ${prevMsg.contactName ?: "Contact"}"
            else -> prevMsg.text
        }
        val newLastType = prevMsg?.messageType ?: "text"
        val newLastSenderId = prevMsg?.senderId ?: ""
        val newLastAtMs = prevMsg?.createdAtMs ?: (convEntity?.createdAtMs ?: nowMs)

        conversationDao.updateLastMessage(
            ownerUid = uid,
            conversationId = conversationId,
            lastText = newLastText,
            lastType = newLastType,
            senderId = newLastSenderId,
            timestampMs = newLastAtMs
        )
        val memberUids = convEntity?.memberUidsJson?.let {
            runCatching { jsonArrayToStringList(JSONArray(it)) }.getOrDefault(emptyList())
        }.orEmpty()
        val convKey = resolveDirectE2eeKey(uid, conversationId, memberUids)
        val remoteLastText = if (newLastText.isNotBlank() && convKey != null) {
            E2eeCryptoManager.encryptText(newLastText, convKey)
        } else {
            newLastText
        }
        runCatching {
            supabase.restPatch(
                "conversations",
                listOf("id" to "eq.$conversationId"),
                JSONObject().apply {
                    put("last_message_text", remoteLastText)
                    put("last_message_type", newLastType)
                    put("last_message_sender_id", newLastSenderId)
                    put("last_message_at", nowIso(newLastAtMs))
                    put("updated_at", nowIso(nowMs))
                }
            )
        }
    }

    suspend fun reactToMessage(
        conversationId: String,
        message: ChatMessage,
        emoji: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val nextReactions = message.reactions.toMutableMap()
            if (nextReactions[uid] == emoji) nextReactions.remove(uid) else nextReactions[uid] = emoji
            val existing = messageDao.getById(uid, message.id)
            if (existing != null) {
                messageDao.upsert(
                    existing.copy(
                        reactionsJson = mapToJsonObject(nextReactions).toString(),
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
            val body = JSONObject().apply {
                put("reactions", mapToJsonObject(nextReactions))
                put("updated_at", nowIso())
            }
            supabase.restPatch(
                "messages",
                listOf("id" to "eq.${message.id}", "conversation_id" to "eq.$conversationId"),
                body
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleStarMessage(conversationId: String, message: ChatMessage): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val nextStarred = message.starredBy.toMutableList()
            if (uid in nextStarred) nextStarred.remove(uid) else nextStarred.add(uid)
            val distinctStarred = nextStarred.distinct().take(50)
            val existing = messageDao.getById(uid, message.id)
            if (existing != null) {
                messageDao.upsert(
                    existing.copy(
                        starredByJson = listToJsonArray(distinctStarred).toString(),
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
            val body = JSONObject().apply {
                put("starred_by", listToJsonArray(distinctStarred))
                put("updated_at", nowIso())
            }
            supabase.restPatch(
                "messages",
                listOf("id" to "eq.${message.id}", "conversation_id" to "eq.$conversationId"),
                body
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markMessagesDeliveredAndRead(
        conversationId: String,
        messages: List<ChatMessage>,
        sendReadReceipts: Boolean
    ): Result<Unit> {
        val uid = supabase.currentUserId() ?: return Result.success(Unit)
        val targets = messages.filter { msg ->
            msg.senderId != uid && (uid !in msg.deliveredTo || (sendReadReceipts && uid !in msg.readBy))
        }.take(20)
        if (targets.isEmpty()) return Result.success(Unit)
        return try {
            val nowMs = System.currentTimeMillis()
            val now = nowIso(nowMs)
            targets.forEach { msg ->
                val delivered = (msg.deliveredTo + uid).distinct().take(50)
                val read = if (sendReadReceipts) (msg.readBy + uid).distinct().take(50) else msg.readBy
                val existing = messageDao.getById(uid, msg.id)
                if (existing != null) {
                    messageDao.upsert(
                        existing.copy(
                            deliveredToJson = listToJsonArray(delivered).toString(),
                            readByJson = listToJsonArray(read).toString(),
                            syncStatus = if (read.size > 1) "read" else "delivered",
                            updatedAtMs = nowMs
                        )
                    )
                }
                val body = JSONObject().apply {
                    put("delivered_to", listToJsonArray(delivered))
                    if (sendReadReceipts) {
                        put("read_by", listToJsonArray(read))
                    }
                    put("updated_at", now)
                }
                supabase.restPatch(
                    table = "messages",
                    queryParams = listOf("id" to "eq.${msg.id}", "conversation_id" to "eq.$conversationId"),
                    body = body,
                    returnRepresentation = false,
                    broadcast = false
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun redownloadMessageMedia(userId: String, messageId: String): Result<String> {
        val entity = messageDao.getById(userId, messageId)
            ?: return Result.failure(IllegalStateException("Message record not found locally."))
        val members = runCatching { jsonArrayToStringList(JSONArray(entity.memberUidsJson)) }
            .getOrDefault(emptyList())
        val convE2eeKey = resolveDirectE2eeKey(userId, entity.conversationId, members)
        val decryptor: ((ByteArray) -> ByteArray?)? = convE2eeKey?.let { bundle ->
            { rawBytes ->
                if (E2eeCryptoManager.isEncryptedBytes(rawBytes)) {
                    E2eeCryptoManager.decryptBytes(rawBytes, bundle)
                } else {
                    rawBytes
                }
            }
        }
        val downloadedPath = mediaStore.ensureMediaCachedLocally(
            ownerUid = userId,
            entity = entity,
            forceRedownload = true,
            decryptTransform = decryptor
        )
        return if (!downloadedPath.isNullOrBlank()) {
            Result.success(downloadedPath)
        } else {
            Result.failure(IllegalStateException("Media is no longer available on the server."))
        }
    }

    suspend fun computeStorageSummary(
        userId: String,
        conversations: List<Conversation>
    ): LocalStorageSummary = mediaStore.computeStorageSummary(userId, conversations)

    suspend fun deleteLocalMediaItems(userId: String, mediaIds: List<String>): Int =
        mediaStore.deleteMediaItems(userId, mediaIds)

    suspend fun clearLocalMediaByCategory(userId: String, category: String): Int =
        mediaStore.clearMediaByCategory(userId, category)

    suspend fun clearLocalMediaByConversation(userId: String, conversationId: String): Int =
        mediaStore.clearMediaByConversation(userId, conversationId)

    suspend fun clearAllDownloadedMedia(userId: String): Int =
        mediaStore.clearAllDownloadedMedia(userId)

    /**
     * Completely removes all local Room conversations/messages, downloaded media files,
     * and disk caches for a permanently deleted / expired account, then checkpoints WAL.
     */
    suspend fun purgeUserLocalBackup(userId: String) = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext
        runCatching { messageDao.deleteAllForOwner(userId) }
        runCatching { conversationDao.deleteAllForOwner(userId) }
        runCatching { mediaStore.clearAllDownloadedMedia(userId) }
        runCatching { cache?.clearUserCache(userId) }
        database.checkpointWal()
    }

    suspend fun updateChatPref(
        conversationId: String,
        pinned: Boolean? = null,
        archived: Boolean? = null,
        muted: Boolean? = null,
        hidden: Boolean? = null,
        unreadCount: Long? = null
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val existing = supabase.restGet(
                table = "chat_prefs",
                queryParams = listOf(
                    "owner_id" to "eq.$uid",
                    "conversation_id" to "eq.$conversationId",
                    "limit" to "1"
                )
            )
            if (existing.length() > 0) {
                val updates = JSONObject().apply {
                    if (pinned != null) put("pinned", pinned)
                    if (archived != null) put("archived", archived)
                    if (muted != null) put("muted", muted)
                    if (hidden != null) put("hidden", hidden)
                    if (unreadCount != null) put("unread_count", unreadCount.coerceAtLeast(0L))
                    put("updated_at", nowIso())
                }
                supabase.restPatch(
                    table = "chat_prefs",
                    queryParams = listOf("owner_id" to "eq.$uid", "conversation_id" to "eq.$conversationId"),
                    body = updates,
                    returnRepresentation = false,
                    broadcast = false
                )
            } else {
                val payload = JSONObject().apply {
                    put("owner_id", uid)
                    put("conversation_id", conversationId)
                    put("pinned", pinned ?: false)
                    put("archived", archived ?: false)
                    put("muted", muted ?: false)
                    put("hidden", hidden ?: false)
                    put("unread_count", (unreadCount ?: 0L).coerceAtLeast(0L))
                    put("updated_at", nowIso())
                }
                supabase.restPost(
                    table = "chat_prefs",
                    body = payload,
                    upsert = true,
                    onConflict = "owner_id,conversation_id",
                    returnRepresentation = false
                )
            }
            supabase.notifyLocalChange("chat_prefs")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseConversation(obj: JSONObject): Conversation =
        Conversation(
            id = obj.optString("id", ""),
            kind = obj.optString("kind", "direct"),
            memberUids = jsonArrayToStringList(obj.optJSONArray("member_uids")),
            adminUids = jsonArrayToStringList(obj.optJSONArray("admin_uids")),
            title = obj.optString("title", ""),
            description = obj.optString("description", ""),
            avatarBase64 = optNullableString(obj, "avatar_url"),
            memberNames = jsonObjectToStringMap(obj.optJSONObject("member_names")),
            memberUsernames = jsonObjectToStringMap(obj.optJSONObject("member_usernames")),
            lastMessageText = obj.optString("last_message_text", ""),
            lastMessageType = obj.optString("last_message_type", "text"),
            lastMessageSenderId = obj.optString("last_message_sender_id", ""),
            lastMessageAt = AppTimestamp.parseIso(optNullableString(obj, "last_message_at")),
            typingUid = optNullableString(obj, "typing_uid"),
            typingAt = AppTimestamp.parseIso(optNullableString(obj, "typing_at")),
            createdBy = obj.optString("created_by", ""),
            createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at")),
            updatedAt = AppTimestamp.parseIso(optNullableString(obj, "updated_at"))
        )

    private fun parseChatPref(obj: JSONObject): ChatPref =
        ChatPref(
            id = obj.optString("conversation_id", ""),
            conversationId = obj.optString("conversation_id", ""),
            pinned = obj.optBoolean("pinned", false),
            archived = obj.optBoolean("archived", false),
            muted = obj.optBoolean("muted", false),
            hidden = obj.optBoolean("hidden", false),
            unreadCount = obj.optLong("unread_count", 0L),
            createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at")),
            updatedAt = AppTimestamp.parseIso(optNullableString(obj, "updated_at"))
        )

    private fun parseMessage(obj: JSONObject): ChatMessage =
        ChatMessage(
            id = obj.optString("id", ""),
            conversationId = obj.optString("conversation_id", ""),
            senderId = obj.optString("sender_id", ""),
            senderName = obj.optString("sender_name", ""),
            memberUids = jsonArrayToStringList(obj.optJSONArray("member_uids")),
            messageType = obj.optString("message_type", "text"),
            text = obj.optString("text", ""),
            mediaBase64 = optNullableString(obj, "media_url"),
            mediaName = optNullableString(obj, "media_name"),
            mediaDurationSec = if (obj.isNull("media_duration_sec")) null else obj.optLong("media_duration_sec"),
            waveform = jsonArrayToLongList(obj.optJSONArray("waveform")),
            latitude = if (obj.isNull("latitude")) null else obj.optDouble("latitude"),
            longitude = if (obj.isNull("longitude")) null else obj.optDouble("longitude"),
            contactName = optNullableString(obj, "contact_name"),
            contactUsername = optNullableString(obj, "contact_username"),
            replyToId = optNullableString(obj, "reply_to_id"),
            replyToText = optNullableString(obj, "reply_to_text"),
            replyToSender = optNullableString(obj, "reply_to_sender"),
            forwarded = obj.optBoolean("forwarded", false),
            edited = obj.optBoolean("edited", false),
            deleted = obj.optBoolean("deleted", false),
            deliveredTo = jsonArrayToStringList(obj.optJSONArray("delivered_to")),
            readBy = jsonArrayToStringList(obj.optJSONArray("read_by")),
            starredBy = jsonArrayToStringList(obj.optJSONArray("starred_by")),
            reactions = jsonObjectToStringMap(obj.optJSONObject("reactions")),
            syncStatus = "sent",
            seenAt = AppTimestamp.parseIso(optNullableString(obj, "seen_at")),
            createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at")),
            updatedAt = AppTimestamp.parseIso(optNullableString(obj, "updated_at"))
        )

    /**
     * Replaces a user's old display name & username everywhere in local Room SQLite
     * and remote Supabase conversations/messages so the new name appears everywhere immediately.
     */
    suspend fun propagateUserProfileRename(
        userId: String,
        newDisplayName: String,
        newUsername: String
    ) = withContext(Dispatchers.IO) {
        val cleanName = newDisplayName.trim().take(60)
        val cleanUsername = newUsername.trim().lowercase().take(24)
        if (userId.isBlank() || cleanName.isBlank()) return@withContext

        // 1. Update local Room SQLite conversations & messages immediately
        runCatching {
            val localConvs = conversationDao.getConversationsSync(userId)
            val updatedEntities = localConvs.mapNotNull { entity ->
                val conv = entity.toModel()
                if (userId !in conv.memberUids) return@mapNotNull null
                val nextNames = conv.memberNames.toMutableMap().apply { put(userId, cleanName) }
                val nextUsernames = conv.memberUsernames.toMutableMap().apply {
                    if (cleanUsername.isNotBlank()) put(userId, cleanUsername)
                }
                conv.copy(
                    memberNames = nextNames,
                    memberUsernames = nextUsernames
                ).toEntity(userId)
            }
            if (updatedEntities.isNotEmpty()) {
                conversationDao.upsertAll(updatedEntities)
            }
            messageDao.updateSenderNameForSender(userId, userId, cleanName)
        }

        // 2. Update remote Supabase conversations so all peers receive the renamed display name
        runCatching {
            val rows = supabase.restGet(
                table = "conversations",
                queryParams = listOf(
                    "member_uids" to "cs.{\"$userId\"}"
                )
            )
            val now = nowIso()
            for (i in 0 until rows.length()) {
                val conv = parseConversation(rows.getJSONObject(i))
                if (conv.id.isBlank()) continue
                val nextNames = conv.memberNames.toMutableMap().apply { put(userId, cleanName) }
                val nextUsernames = conv.memberUsernames.toMutableMap().apply {
                    if (cleanUsername.isNotBlank()) put(userId, cleanUsername)
                }
                val patch = JSONObject().apply {
                    put("member_names", mapToJsonObject(nextNames))
                    put("member_usernames", mapToJsonObject(nextUsernames))
                    put("updated_at", now)
                }
                runCatching {
                    supabase.restPatch("conversations", listOf("id" to "eq.${conv.id}"), patch)
                }
            }
            supabase.notifyLocalChange("conversations")
        }

        // 3. Best-effort update sender_name on remote messages authored by this user
        runCatching {
            val msgPatch = JSONObject().apply {
                put("sender_name", cleanName)
            }
            supabase.restPatch("messages", listOf("sender_id" to "eq.$userId"), msgPatch)
            supabase.notifyLocalChange("messages")
        }
    }
}
