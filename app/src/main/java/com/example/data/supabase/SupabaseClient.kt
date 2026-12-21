package com.example.data.supabase

import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.IceCandidateRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

private const val SB_TAG = "SupabaseClient"
private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
private const val MEDIA_BUCKET = "uchat-media"
private const val REALTIME_TOPIC = "realtime:uchat-sync"
private val PRIVATE_USER_TABLES = setOf(
    "chat_prefs",
    "contacts",
    "blocked_users",
    "followed_channels",
    "user_settings",
    "user_sessions"
)

object SupabaseConfig {
    private fun sanitize(raw: String): String =
        raw.trim().trim('"', '\'').trim()

    val baseUrl: String
        get() {
            val cleaned = sanitize(BuildConfig.SUPABASE_URL).trimEnd('/')
            if (cleaned.isBlank()) return ""
            return when {
                cleaned.startsWith("https://", ignoreCase = true) -> cleaned
                cleaned.startsWith("http://", ignoreCase = true) -> cleaned
                cleaned.contains(".supabase.") -> "https://$cleaned"
                else -> cleaned
            }
        }

    val anonKey: String
        get() = sanitize(BuildConfig.SUPABASE_ANON_KEY)

    /** Cloudflare R2 Media Gateway Worker (validates x-uchat-token against Supabase). */
    const val r2MediaApiUrl: String = "https://uchat.verify-uchat.workers.dev"

    /** Public zero-egress Cloudflare R2 bucket URL serving uploaded avatars, chat media, and channels. */
    const val r2PublicBaseUrl: String = "https://pub-f33478ec779b456cbd780fe9c42e33a4.r2.dev"

    val hostDisplay: String
        get() = runCatching { URI(baseUrl).host.orEmpty() }.getOrDefault("")

    val isConfigured: Boolean
        get() = (baseUrl.startsWith("https://", ignoreCase = true) || baseUrl.startsWith("http://", ignoreCase = true)) &&
            !baseUrl.contains("YOUR_PROJECT_REF", ignoreCase = true) &&
            anonKey.isNotBlank() &&
            !anonKey.contains("YOUR_SUPABASE_ANON_KEY", ignoreCase = true)

    fun requireConfigured() {
        if (!isConfigured) {
            throw IllegalStateException(
                "Supabase is not configured in this build. Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets (or GitHub Actions Secrets) and rebuild."
            )
        }
    }
}

/**
 * Supabase client for real-time messaging, Postgres data sync, WebRTC signaling, and media storage.
 * Authenticates every Postgres request with a cryptographically random server-verified session token
 * via the x-uchat-token header enforced by Postgres Row Level Security.
 */
class SupabaseClient(
    val auth: UChatAuthManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refCounter = AtomicInteger(1)

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(10, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    /** Long-timeout OkHttp client dedicated to streaming large video uploads & downloads (up to 100 MB). */
    val mediaTransferHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(4, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.MINUTES)
        .writeTimeout(5, TimeUnit.MINUTES)
        .callTimeout(10, TimeUnit.MINUTES)
        .build()

    private val _tableChanges = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val tableChanges: kotlinx.coroutines.flow.SharedFlow<String> get() = _tableChanges

    private val _liveIceCandidates = MutableSharedFlow<IceCandidateRecord>(extraBufferCapacity = 128)
    val liveIceCandidates: kotlinx.coroutines.flow.SharedFlow<IceCandidateRecord> get() = _liveIceCandidates

    @Volatile
    private var realtimeSocket: WebSocket? = null

    @Volatile
    private var realtimeStarted = false

    @Volatile
    var isRealtimeConnected: Boolean = false
        private set

    private val lastRealtimeEmitMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun currentUserId(): String? = auth.currentUserId()

    fun requireUserId(): String =
        currentUserId()
            ?: throw IllegalStateException("Please sign in to your UChat account first.")

    private fun requireSessionToken(): String =
        auth.currentSessionToken()
            ?: throw IllegalStateException("Please sign in to your UChat account first.")

    fun notifyLocalChange(vararg tables: String) {
        tables.forEach { table ->
            _tableChanges.tryEmit(table)
            // User-private tables never need global cross-user WebSocket broadcasts
            if (table !in PRIVATE_USER_TABLES) {
                broadcastTableChange(table)
            }
        }
    }

    private fun broadcastTableChange(table: String) {
        val ws = realtimeSocket ?: return
        runCatching {
            val frame = JSONObject()
                .put("topic", REALTIME_TOPIC)
                .put("event", "broadcast")
                .put(
                    "payload",
                    JSONObject()
                        .put("type", "broadcast")
                        .put("event", "table_changed")
                        .put("payload", JSONObject().put("table", table))
                )
                .put("ref", refCounter.getAndIncrement().toString())
            ws.send(frame.toString())
        }
    }

    /**
     * Broadcasts a WebRTC ICE candidate directly over the active Supabase Realtime WebSocket
     * for sub-100ms P2P/TURN hole-punching, complementing durable Postgres storage.
     */
    fun broadcastIceCandidate(
        callId: String,
        senderId: String,
        participantUids: List<String>,
        candidate: String,
        sdpMid: String,
        sdpMLineIndex: Int
    ) {
        val ws = realtimeSocket ?: return
        runCatching {
            val data = JSONObject()
                .put("call_id", callId)
                .put("sender_id", senderId)
                .put("participant_uids", listToJsonArray(participantUids))
                .put("candidate", candidate)
                .put("sdp_mid", sdpMid)
                .put("sdp_mline_index", sdpMLineIndex)
            val frame = JSONObject()
                .put("topic", REALTIME_TOPIC)
                .put("event", "broadcast")
                .put(
                    "payload",
                    JSONObject()
                        .put("type", "broadcast")
                        .put("event", "webrtc_ice")
                        .put("payload", data)
                )
                .put("ref", refCounter.getAndIncrement().toString())
            ws.send(frame.toString())
        }
    }

    fun disconnectRealtime() {
        isRealtimeConnected = false
        runCatching { realtimeSocket?.close(1000, "Session changed") }
        realtimeSocket = null
    }

    fun reconnectRealtimeNow() {
        isRealtimeConnected = false
        runCatching { realtimeSocket?.cancel() }
        realtimeSocket = null
        ensureRealtimeConnected()
        _tableChanges.tryEmit("*")
    }

    private fun emitTableChangeThrottled(table: String) {
        val clean = table.ifBlank { "*" }
        // Throttle noisy remote profile presence updates so one user's heartbeat never triggers N^2 fan-out
        val minGapMs = when (clean) {
            "profiles" -> 45_000L
            "channels", "followed_channels", "contacts", "blocked_users", "user_settings" -> 8_000L
            else -> 250L
        }
        val now = System.currentTimeMillis()
        val prev = lastRealtimeEmitMs[clean] ?: 0L
        if (now - prev >= minGapMs) {
            lastRealtimeEmitMs[clean] = now
            _tableChanges.tryEmit(clean)
        }
    }

    private fun isPostgresChangeRelevantForCurrentUser(table: String, data: JSONObject?): Boolean {
        val uid = currentUserId() ?: return false
        val record = data?.optJSONObject("record")?.takeIf { it.length() > 0 }
            ?: data?.optJSONObject("old_record")?.takeIf { it.length() > 0 }
            ?: return true

        return when (table) {
            "messages", "conversations" -> {
                val members = record.optJSONArray("member_uids")
                if (members != null && members.length() > 0) {
                    var found = false
                    for (i in 0 until members.length()) {
                        if (members.optString(i, "") == uid) {
                            found = true
                            break
                        }
                    }
                    found
                } else {
                    val senderId = record.optString("sender_id", "")
                    senderId.isBlank() || senderId == uid
                }
            }
            "calls", "call_ice_candidates" -> {
                val participants = record.optJSONArray("participant_uids")
                if (participants != null && participants.length() > 0) {
                    var found = false
                    for (i in 0 until participants.length()) {
                        if (participants.optString(i, "") == uid) {
                            found = true
                            break
                        }
                    }
                    found
                } else {
                    val caller = record.optString("caller_id", "")
                    val callee = record.optString("callee_id", "")
                    (caller.isBlank() && callee.isBlank()) || caller == uid || callee == uid
                }
            }
            "chat_prefs", "contacts", "blocked_users", "followed_channels" -> {
                val ownerId = record.optString("owner_id", "")
                ownerId.isBlank() || ownerId == uid
            }
            "user_settings", "user_sessions" -> {
                val userId = record.optString("user_id", "")
                userId.isBlank() || userId == uid
            }
            else -> true
        }
    }

    fun ensureRealtimeConnected() {
        if (realtimeStarted || !SupabaseConfig.isConfigured) return
        synchronized(this) {
            if (realtimeStarted) return
            realtimeStarted = true
        }
        scope.launch {
            var backoffMs = 1500L
            while (isActive) {
                if (currentUserId() == null || !SupabaseConfig.isConfigured) {
                    delay(2500L)
                    continue
                }
                val connected = connectRealtimeOnce()
                backoffMs = if (connected) 1500L else (backoffMs * 2L).coerceAtMost(20_000L)
                delay(backoffMs)
            }
        }
    }

    private suspend fun connectRealtimeOnce(): Boolean {
        val base = SupabaseConfig.baseUrl
        val wsBase = when {
            base.startsWith("https://") -> "wss://" + base.removePrefix("https://")
            base.startsWith("http://") -> "ws://" + base.removePrefix("http://")
            else -> return false
        }
        val encodedKey = URLEncoder.encode(SupabaseConfig.anonKey, "UTF-8")
        val wsUrl = "$wsBase/realtime/v1/websocket?apikey=$encodedKey&vsn=1.0.0"

        var opened = false
        val closedSignal = kotlinx.coroutines.CompletableDeferred<Unit>()
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                opened = true
                realtimeSocket = webSocket
                isRealtimeConnected = true
                val joinPayload = JSONObject().apply {
                    put("config", JSONObject().apply {
                        put("broadcast", JSONObject().put("self", false).put("ack", false))
                        put("presence", JSONObject().put("key", ""))
                        put(
                            "postgres_changes",
                            JSONArray().put(
                                JSONObject()
                                    .put("event", "*")
                                    .put("schema", "public")
                            )
                        )
                    })
                    put("access_token", SupabaseConfig.anonKey)
                }
                val joinMsg = JSONObject()
                    .put("topic", REALTIME_TOPIC)
                    .put("event", "phx_join")
                    .put("payload", joinPayload)
                    .put("ref", refCounter.getAndIncrement().toString())
                webSocket.send(joinMsg.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val msg = JSONObject(text)
                    val event = msg.optString("event", "")
                    when (event) {
                        "broadcast" -> {
                            val outer = msg.optJSONObject("payload")
                            val broadcastEvent = outer?.optString("event", "").orEmpty()
                            val inner = outer?.optJSONObject("payload")
                            if (broadcastEvent == "webrtc_ice" && inner != null) {
                                val candStr = inner.optString("candidate", "")
                                val cid = inner.optString("call_id", "")
                                val sid = inner.optString("sender_id", "")
                                if (cid.isNotBlank() && candStr.isNotBlank()) {
                                    _liveIceCandidates.tryEmit(
                                        IceCandidateRecord(
                                            id = "rt_${cid}_${candStr.hashCode()}",
                                            callId = cid,
                                            senderId = sid,
                                            participantUids = jsonArrayToStringList(inner.optJSONArray("participant_uids")),
                                            candidate = candStr,
                                            sdpMid = inner.optString("sdp_mid", "0"),
                                            sdpMLineIndex = inner.optLong("sdp_mline_index", 0L)
                                        )
                                    )
                                }
                            } else {
                                val table = inner?.optString("table", "").orEmpty()
                                emitTableChangeThrottled(table)
                            }
                        }
                        "postgres_changes" -> {
                            val data = msg.optJSONObject("payload")?.optJSONObject("data")
                            val table = data?.optString("table", "").orEmpty()
                            if (isPostgresChangeRelevantForCurrentUser(table, data)) {
                                emitTableChangeThrottled(table)
                            }
                        }
                        "INSERT", "UPDATE", "DELETE" -> {
                            val payloadObj = msg.optJSONObject("payload")
                            val table = payloadObj?.optString("table", "").orEmpty()
                            if (isPostgresChangeRelevantForCurrentUser(table, payloadObj)) {
                                emitTableChangeThrottled(table)
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                isRealtimeConnected = false
                webSocket.close(1000, null)
                closedSignal.complete(Unit)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                isRealtimeConnected = false
                realtimeSocket = null
                closedSignal.complete(Unit)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(SB_TAG, "Realtime socket disconnected: ${t.message}")
                isRealtimeConnected = false
                realtimeSocket = null
                closedSignal.complete(Unit)
            }
        }

        val request = Request.Builder().url(wsUrl).build()
        val ws = httpClient.newWebSocket(request, listener)
        val heartbeatJob = scope.launch {
            while (isActive && !closedSignal.isCompleted) {
                delay(25_000L)
                val hb = JSONObject()
                    .put("topic", "phoenix")
                    .put("event", "heartbeat")
                    .put("payload", JSONObject())
                    .put("ref", refCounter.getAndIncrement().toString())
                ws.send(hb.toString())
            }
        }
        closedSignal.await()
        heartbeatJob.cancel()
        return opened
    }

    fun <T> observeTable(
        tables: Set<String>,
        fallbackPollMs: Long = 10_000L,
        initialCached: (() -> T?)? = null,
        fetcher: suspend () -> T
    ): Flow<T> = channelFlow {
        ensureRealtimeConnected()
        val refreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

        var emittedInitialCache = false
        if (initialCached != null) {
            val cached = withContext(Dispatchers.IO) { runCatching { initialCached() }.getOrNull() }
            if (cached != null) {
                emittedInitialCache = true
                send(cached)
            }
        }

        val collectorJob = launch {
            _tableChanges
                .filter { changed -> changed == "*" || changed in tables }
                .collect { refreshTrigger.tryEmit(Unit) }
        }
        val pollJob = launch {
            while (isActive) {
                // When Realtime WebSocket is healthy, rely on instant push events and back off fallback polling
                val effectiveDelay = if (isRealtimeConnected) {
                    (fallbackPollMs * 3L).coerceAtLeast(30_000L).coerceAtMost(180_000L)
                } else {
                    fallbackPollMs.coerceAtLeast(5_000L)
                }
                delay(effectiveDelay)
                refreshTrigger.tryEmit(Unit)
            }
        }

        suspend fun emitLatest() {
            try {
                send(fetcher())
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(SB_TAG, "Sync warning for $tables: ${e.message}")
                if (!emittedInitialCache) throw e
            }
        }

        emitLatest()
        var lastRefreshMs = System.currentTimeMillis()
        val minDebounceMs = if ("calls" in tables || "call_ice_candidates" in tables) 150L else 450L
        refreshTrigger.collect {
            val elapsed = System.currentTimeMillis() - lastRefreshMs
            if (elapsed < minDebounceMs) {
                delay(minDebounceMs - elapsed)
            }
            lastRefreshMs = System.currentTimeMillis()
            try {
                send(fetcher())
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(SB_TAG, "Background refresh skipped for $tables: ${e.message}")
            }
        }

        collectorJob.cancel()
        pollJob.cancel()
    }

    private suspend fun executeAuthedRequest(
        requestBuilder: (sessionToken: String) -> Request
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        SupabaseConfig.requireConfigured()
        val token = requireSessionToken()
        try {
            httpClient.newCall(requestBuilder(token)).execute().use { resp ->
                resp.code to resp.body?.string().orEmpty()
            }
        } catch (e: UnknownHostException) {
            throw IllegalStateException(
                "Cannot reach Supabase (${SupabaseConfig.hostDisplay.ifBlank { "check SUPABASE_URL" }}). Check your internet connection."
            )
        } catch (e: SocketTimeoutException) {
            throw IllegalStateException("Connection to Supabase timed out. Tap Retry.")
        } catch (e: ConnectException) {
            throw IllegalStateException("Unable to connect to Supabase right now. Check your network.")
        } catch (e: IOException) {
            throw IllegalStateException("Network error talking to Supabase: ${e.message ?: "please retry"}.")
        }
    }

    suspend fun restGet(
        table: String,
        queryParams: List<Pair<String, String>> = emptyList()
    ): JSONArray {
        val url = buildRestUrl(table, queryParams)
        val (code, text) = executeAuthedRequest { token ->
            Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("x-uchat-token", token)
                .addHeader("Accept", "application/json")
                .get()
                .build()
        }
        if (code !in 200..299) {
            throw IllegalStateException(extractRestError(text, code))
        }
        return if (text.isBlank()) JSONArray() else JSONArray(text)
    }

    suspend fun restPost(
        table: String,
        body: JSONObject,
        upsert: Boolean = false,
        onConflict: String? = null,
        returnRepresentation: Boolean = true
    ): JSONArray {
        val params = if (!onConflict.isNullOrBlank()) listOf("on_conflict" to onConflict) else emptyList()
        val url = buildRestUrl(table, params)
        val returnMode = if (returnRepresentation) "return=representation" else "return=minimal"
        val prefer = if (upsert) "resolution=merge-duplicates,$returnMode" else returnMode
        val jsonBody = body.toString()
        val (code, text) = executeAuthedRequest { token ->
            Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("x-uchat-token", token)
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", prefer)
                .post(jsonBody.toRequestBody(JSON_TYPE))
                .build()
        }
        if (code !in 200..299) {
            throw IllegalStateException(extractRestError(text, code))
        }
        notifyLocalChange(table)
        return if (text.isBlank()) JSONArray() else JSONArray(text)
    }

    suspend fun restPatch(
        table: String,
        queryParams: List<Pair<String, String>>,
        body: JSONObject,
        returnRepresentation: Boolean = true,
        broadcast: Boolean = true
    ): JSONArray {
        val url = buildRestUrl(table, queryParams)
        val jsonBody = body.toString()
        val prefer = if (returnRepresentation) "return=representation" else "return=minimal"
        val (code, text) = executeAuthedRequest { token ->
            Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("x-uchat-token", token)
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", prefer)
                .patch(jsonBody.toRequestBody(JSON_TYPE))
                .build()
        }
        if (code !in 200..299) {
            throw IllegalStateException(extractRestError(text, code))
        }
        if (broadcast) {
            notifyLocalChange(table)
        }
        return if (text.isBlank()) JSONArray() else JSONArray(text)
    }

    suspend fun restDelete(
        table: String,
        queryParams: List<Pair<String, String>>
    ) {
        val url = buildRestUrl(table, queryParams)
        val (code, text) = executeAuthedRequest { token ->
            Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("x-uchat-token", token)
                .delete()
                .build()
        }
        if (code !in 200..299) {
            throw IllegalStateException(extractRestError(text, code))
        }
        notifyLocalChange(table)
    }

    suspend fun restRpc(
        functionName: String,
        body: JSONObject = JSONObject()
    ): String {
        val safeFn = functionName.replace(Regex("[^a-zA-Z0-9_]"), "")
        require(safeFn.isNotBlank()) { "Invalid RPC function name" }
        val url = "${SupabaseConfig.baseUrl}/rest/v1/rpc/$safeFn"
        val jsonBody = body.toString()
        val (code, text) = executeAuthedRequest { token ->
            Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("x-uchat-token", token)
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .post(jsonBody.toRequestBody(JSON_TYPE))
                .build()
        }
        if (code !in 200..299) {
            throw IllegalStateException(extractRestError(text, code))
        }
        return text
    }

    suspend fun uploadBase64ToStorageOrFallback(
        ownerUid: String,
        folder: String,
        mediaValue: String?,
        extension: String,
        contentType: String
    ): String? {
        if (mediaValue.isNullOrBlank()) return null
        val trimmed = mediaValue.trim()
        if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
            return trimmed
        }
        val rawBase64 = if (trimmed.startsWith("data:", ignoreCase = true)) {
            val commaIdx = trimmed.indexOf(',')
            if (commaIdx in 0 until trimmed.lastIndex) trimmed.substring(commaIdx + 1) else trimmed
        } else {
            trimmed
        }
        val webSafeFallback = if (trimmed.startsWith("data:", ignoreCase = true)) {
            trimmed
        } else {
            "data:$contentType;base64,$rawBase64"
        }
        return withContext(Dispatchers.IO) {
            try {
                SupabaseConfig.requireConfigured()
                if (currentUserId() == null) return@withContext webSafeFallback
                val token = auth.currentSessionToken() ?: return@withContext webSafeFallback
                val bytes = Base64.decode(rawBase64, Base64.DEFAULT)
                val safeOwner = ownerUid.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "user" }
                val safeFolder = folder.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "files" }
                val safeExt = extension.replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { "bin" }
                val objectPath = "$safeOwner/$safeFolder/${UUID.randomUUID()}.$safeExt"
                uploadBytesToR2(
                    objectPath = objectPath,
                    bytes = bytes,
                    contentType = contentType,
                    token = token
                ) ?: webSafeFallback
            } catch (e: Exception) {
                Log.w(SB_TAG, "Cloudflare R2 upload warning: ${e.message}")
                webSafeFallback
            }
        }
    }

    /**
     * Uploads binary media directly to Cloudflare R2 through the authenticated UChat Worker Gateway
     * and returns the public zero-egress R2 URL.
     */
    private fun uploadBytesToR2(
        objectPath: String,
        bytes: ByteArray,
        contentType: String,
        token: String
    ): String? {
        if (bytes.isEmpty() || token.isBlank()) return null
        val uploadUrl = "${SupabaseConfig.r2MediaApiUrl}/upload/$objectPath"
        val req = Request.Builder()
            .url(uploadUrl)
            .addHeader("x-uchat-token", token)
            .addHeader("Content-Type", contentType)
            .put(bytes.toRequestBody(contentType.toMediaType()))
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) {
                val bodyStr = resp.body?.string().orEmpty()
                val parsedUrl = runCatching {
                    JSONObject(bodyStr).optString("url", "").trim()
                }.getOrDefault("")
                parsedUrl.ifBlank { "${SupabaseConfig.r2PublicBaseUrl}/$objectPath" }
            } else {
                Log.w(SB_TAG, "Cloudflare R2 upload failed (HTTP ${resp.code})")
                null
            }
        }
    }

    /**
     * Fetches live total bytes and object count from the Cloudflare R2 bucket (admin-only).
     */
    suspend fun fetchR2StorageUsage(): Pair<Long, Long>? = withContext(Dispatchers.IO) {
        val token = auth.currentSessionToken() ?: return@withContext null
        runCatching {
            val req = Request.Builder()
                .url("${SupabaseConfig.r2MediaApiUrl}/stats")
                .addHeader("x-uchat-token", token)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) return@use null
                val obj = JSONObject(raw)
                if (!obj.optBoolean("ok", false)) return@use null
                val totalBytes = obj.optLong("totalBytes", 0L).coerceAtLeast(0L)
                val fileCount = obj.optLong("fileCount", 0L).coerceAtLeast(0L)
                totalBytes to fileCount
            }
        }.getOrNull()
    }

    suspend fun downloadBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://") && !url.startsWith("http://")) return@withContext null
        try {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                resp.body?.bytes()?.takeIf { it.isNotEmpty() }
            }
        } catch (e: Exception) {
            Log.w(SB_TAG, "Media download failed: ${e.message}")
            null
        }
    }

    /**
     * Streams a large file (up to 100 MB video) straight to Cloudflare R2 without buffering in RAM,
     * reporting live bytesWritten, totalBytes, and smoothed transfer speed in bytes/sec.
     */
    suspend fun uploadFileToR2WithProgress(
        ownerUid: String,
        folder: String,
        file: File,
        extension: String,
        contentType: String,
        onProgress: (bytesWritten: Long, totalBytes: Long, speedBytesPerSec: Double) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() <= 0L) {
            return@withContext Result.failure(IllegalStateException("Video file not found on device."))
        }
        val token = auth.currentSessionToken()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in to upload videos."))
        val safeOwner = ownerUid.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "user" }
        val safeFolder = folder.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "videos" }
        val safeExt = extension.replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { "mp4" }
        val objectPath = "$safeOwner/$safeFolder/${UUID.randomUUID()}.$safeExt"
        val uploadUrl = "${SupabaseConfig.r2MediaApiUrl}/upload/$objectPath"
        val totalBytes = file.length()
        val mediaType = contentType.toMediaType()

        val streamingBody = object : RequestBody() {
            override fun contentType(): MediaType = mediaType
            override fun contentLength(): Long = totalBytes
            override fun writeTo(sink: BufferedSink) {
                val buf = ByteArray(64 * 1024)
                var written = 0L
                val startNs = System.nanoTime()
                var lastEmitMs = 0L
                var windowBytes = 0L
                var windowStartNs = startNs
                var smoothedSpeed = 0.0

                onProgress(0L, totalBytes, 0.0)
                FileInputStream(file).use { input ->
                    while (true) {
                        if (!isActive) throw IOException("Upload cancelled")
                        val read = input.read(buf)
                        if (read <= 0) break
                        sink.write(buf, 0, read)
                        written += read
                        windowBytes += read
                        val nowNs = System.nanoTime()
                        val nowMs = nowNs / 1_000_000L
                        val dtSec = (nowNs - windowStartNs) / 1_000_000_000.0
                        if (dtSec >= 0.2 || written == totalBytes || nowMs - lastEmitMs >= 200L) {
                            val instantSpeed = if (dtSec > 0.02) windowBytes / dtSec else smoothedSpeed
                            smoothedSpeed = if (smoothedSpeed <= 0.0) instantSpeed else (smoothedSpeed * 0.65 + instantSpeed * 0.35)
                            windowBytes = 0L
                            windowStartNs = nowNs
                            lastEmitMs = nowMs
                            onProgress(written, totalBytes, smoothedSpeed)
                        }
                    }
                }
                onProgress(totalBytes, totalBytes, smoothedSpeed)
            }
        }

        val req = Request.Builder()
            .url(uploadUrl)
            .addHeader("x-uchat-token", token)
            .addHeader("Content-Type", contentType)
            .put(streamingBody)
            .build()
        val call = mediaTransferHttpClient.newCall(req)
        try {
            call.execute().use { resp ->
                if (resp.isSuccessful) {
                    val bodyStr = resp.body?.string().orEmpty()
                    val parsedUrl = runCatching {
                        JSONObject(bodyStr).optString("url", "").trim()
                    }.getOrDefault("")
                    val finalUrl = parsedUrl.ifBlank { "${SupabaseConfig.r2PublicBaseUrl}/$objectPath" }
                    Result.success(finalUrl)
                } else {
                    val msg = when (resp.code) {
                        413 -> "Video exceeds server upload size limit."
                        401, 403 -> "Upload unauthorized — please sign in again."
                        else -> "Video upload failed (HTTP ${resp.code})."
                    }
                    Log.w(SB_TAG, "Cloudflare R2 streaming upload failed (HTTP ${resp.code})")
                    Result.failure(IllegalStateException(msg))
                }
            }
        } catch (ce: CancellationException) {
            runCatching { call.cancel() }
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Streams a remote media URL directly to [destFile] with live progress and smoothed download speed.
     */
    suspend fun downloadUrlToFileWithProgress(
        url: String,
        destFile: File,
        expectedBytes: Long = 0L,
        onProgress: (bytesRead: Long, totalBytes: Long, speedBytesPerSec: Double) -> Unit
    ): Result<Long> = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            return@withContext Result.failure(IllegalArgumentException("Invalid video URL."))
        }
        destFile.parentFile?.mkdirs()
        val tmp = File(destFile.parentFile, "${destFile.name}.tmp")
        val req = Request.Builder().url(url).get().build()
        val call = mediaTransferHttpClient.newCall(req)
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    val msg = if (resp.code == 404) {
                        "This video has expired and was removed from the server."
                    } else {
                        "Download failed (HTTP ${resp.code})."
                    }
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val body = resp.body
                    ?: return@withContext Result.failure(IllegalStateException("Empty server response."))
                val contentLength = body.contentLength().takeIf { it > 0L } ?: expectedBytes.coerceAtLeast(0L)
                var downloaded = 0L
                val startNs = System.nanoTime()
                var lastEmitMs = 0L
                var windowBytes = 0L
                var windowStartNs = startNs
                var smoothedSpeed = 0.0

                onProgress(0L, contentLength, 0.0)
                body.byteStream().use { input ->
                    FileOutputStream(tmp).use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (!isActive) throw IOException("Download cancelled")
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            downloaded += n
                            windowBytes += n
                            val nowNs = System.nanoTime()
                            val nowMs = nowNs / 1_000_000L
                            val dtSec = (nowNs - windowStartNs) / 1_000_000_000.0
                            if (dtSec >= 0.2 || nowMs - lastEmitMs >= 200L) {
                                val instantSpeed = if (dtSec > 0.02) windowBytes / dtSec else smoothedSpeed
                                smoothedSpeed = if (smoothedSpeed <= 0.0) instantSpeed else (smoothedSpeed * 0.65 + instantSpeed * 0.35)
                                windowBytes = 0L
                                windowStartNs = nowNs
                                lastEmitMs = nowMs
                                onProgress(downloaded, contentLength, smoothedSpeed)
                            }
                        }
                        output.flush()
                    }
                }
                if (downloaded <= 0L) {
                    runCatching { tmp.delete() }
                    return@withContext Result.failure(IllegalStateException("Downloaded file was empty."))
                }
                if (!tmp.renameTo(destFile)) {
                    tmp.copyTo(destFile, overwrite = true)
                    tmp.delete()
                }
                onProgress(downloaded, downloaded, smoothedSpeed)
                Result.success(downloaded)
            }
        } catch (ce: CancellationException) {
            runCatching { call.cancel() }
            runCatching { tmp.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { tmp.delete() }
            Result.failure(e)
        }
    }

    /** Lightweight HEAD request to determine exact remote video file size without downloading it. */
    suspend fun fetchRemoteContentLength(url: String): Long? = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://") && !url.startsWith("http://")) return@withContext null
        runCatching {
            val req = Request.Builder().url(url).head().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }
            }
        }.getOrNull()
    }

    suspend fun uploadBytesToStorage(
        ownerUid: String,
        folder: String,
        bytes: ByteArray,
        extension: String,
        contentType: String
    ): String? = withContext(Dispatchers.IO) {
        if (bytes.isEmpty()) return@withContext null
        try {
            SupabaseConfig.requireConfigured()
            val token = auth.currentSessionToken() ?: return@withContext null
            val safeOwner = ownerUid.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "user" }
            val safeFolder = folder.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "files" }
            val safeExt = extension.replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { "bin" }
            val objectPath = "$safeOwner/$safeFolder/${UUID.randomUUID()}.$safeExt"
            uploadBytesToR2(
                objectPath = objectPath,
                bytes = bytes,
                contentType = contentType,
                token = token
            )
        } catch (e: Exception) {
            Log.w(SB_TAG, "Cloudflare R2 binary upload warning: ${e.message}")
            null
        }
    }

    /**
     * Walks the Supabase Storage media bucket via the Storage List API to compute real
     * total storage bytes and file count as a fallback when SQL storage stats RPC isn't deployed.
     */
    suspend fun listBucketStorageUsage(): Pair<Long, Long> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext 0L to 0L
        val token = auth.currentSessionToken() ?: return@withContext 0L to 0L
        var totalBytes = 0L
        var totalFiles = 0L
        var apiCalls = 0
        val maxApiCalls = 80

        fun walkPrefix(prefix: String, depth: Int) {
            if (depth > 3 || apiCalls >= maxApiCalls) return
            apiCalls++
            val listUrl = "${SupabaseConfig.baseUrl}/storage/v1/object/list/$MEDIA_BUCKET"
            val body = JSONObject().apply {
                put("prefix", prefix)
                put("limit", 1000)
                put("offset", 0)
            }
            val req = Request.Builder()
                .url(listUrl)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("x-uchat-token", token)
                .addHeader("Content-Type", "application/json")
                .post(body.toString().toRequestBody(JSON_TYPE))
                .build()
            runCatching {
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return
                    val raw = resp.body?.string().orEmpty()
                    if (raw.isBlank()) return
                    val arr = JSONArray(raw)
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val name = obj.optString("name", "").trim()
                        if (name.isBlank() || name == ".emptyFolderPlaceholder") continue
                        val idVal = optNullableString(obj, "id")
                        val meta = obj.optJSONObject("metadata")
                        if (idVal == null && meta == null) {
                            // Virtual folder prefix -> recurse
                            val nextPrefix = if (prefix.isBlank()) name else "$prefix/$name"
                            walkPrefix(nextPrefix, depth + 1)
                        } else {
                            val size = meta?.optLong("size", 0L) ?: 0L
                            totalBytes += size.coerceAtLeast(0L)
                            totalFiles += 1L
                        }
                    }
                }
            }
        }

        walkPrefix("", 0)
        totalBytes to totalFiles
    }

    suspend fun deleteStorageObjectByPublicUrl(publicUrl: String?): Boolean = withContext(Dispatchers.IO) {
        if (publicUrl.isNullOrBlank()) return@withContext false
        val cleanUrl = publicUrl.trim().substringBefore("?").substringBefore("#")

        // 1. Cloudflare R2 media URL -> delete via R2 Worker Gateway
        val r2Prefix = SupabaseConfig.r2PublicBaseUrl.trimEnd('/') + "/"
        val r2Key = when {
            cleanUrl.startsWith(r2Prefix, ignoreCase = true) ->
                cleanUrl.substring(r2Prefix.length).trimStart('/')
            cleanUrl.contains(".r2.dev/", ignoreCase = true) ->
                cleanUrl.substringAfter(".r2.dev/").trimStart('/')
            else -> ""
        }
        if (r2Key.isNotBlank()) {
            return@withContext try {
                val token = auth.currentSessionToken() ?: return@withContext false
                val deleteUrl = "${SupabaseConfig.r2MediaApiUrl}/delete/$r2Key"
                val req = Request.Builder()
                    .url(deleteUrl)
                    .addHeader("x-uchat-token", token)
                    .delete()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    resp.isSuccessful || resp.code == 404
                }
            } catch (e: Exception) {
                Log.w(SB_TAG, "R2 storage cleanup skipped: ${e.message}")
                false
            }
        }

        // 2. Legacy Supabase Storage URL -> keep deleting cleanly during transition
        if (!SupabaseConfig.isConfigured) return@withContext false
        val marker = "/storage/v1/object/public/$MEDIA_BUCKET/"
        val idx = cleanUrl.indexOf(marker)
        if (idx < 0) return@withContext false
        val objectPath = cleanUrl.substring(idx + marker.length).trimStart('/')
        if (objectPath.isBlank()) return@withContext false
        try {
            val token = auth.currentSessionToken() ?: return@withContext false
            val deleteUrl = "${SupabaseConfig.baseUrl}/storage/v1/object/$MEDIA_BUCKET/$objectPath"
            val req = Request.Builder()
                .url(deleteUrl)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("x-uchat-token", token)
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                resp.isSuccessful || resp.code == 404
            }
        } catch (e: Exception) {
            Log.w(SB_TAG, "Storage cleanup skipped: ${e.message}")
            false
        }
    }

    /**
     * Purges temporary chat media files from both Cloudflare R2 and legacy Supabase Storage,
     * preserving profile avatars, channel covers/posts, and APK releases.
     */
    suspend fun purgeAllChatMediaFromStorage(): Int = withContext(Dispatchers.IO) {
        val token = auth.currentSessionToken().orEmpty()
        var deleted = 0

        // 1. Purge temporary chat media on Cloudflare R2 via Worker Gateway
        if (token.isNotBlank()) {
            runCatching {
                val req = Request.Builder()
                    .url("${SupabaseConfig.r2MediaApiUrl}/purge-chat-media")
                    .addHeader("x-uchat-token", token)
                    .post("{}".toRequestBody(JSON_TYPE))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val raw = resp.body?.string().orEmpty()
                        val count = runCatching { JSONObject(raw).optInt("deletedCount", 0) }.getOrDefault(0)
                        deleted += count.coerceAtLeast(0)
                    }
                }
            }
        }

        if (!SupabaseConfig.isConfigured) return@withContext deleted
        val objectPathsToDelete = linkedSetOf<String>()

        // 2. Also purge any legacy temporary chat media remaining in Supabase Storage
        runCatching {
            val raw = restRpc("uchat_list_chat_media_paths", JSONObject()).trim()
            if (raw.startsWith("[")) {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val path = arr.optString(i, "").trim().trimStart('/')
                    val lowerPath = path.lowercase()
                    if (path.isNotBlank() &&
                        !lowerPath.contains("/avatars/") &&
                        !lowerPath.startsWith("avatars/") &&
                        !lowerPath.contains("/channels/") &&
                        !lowerPath.contains("/channel_posts/") &&
                        !lowerPath.contains("/branding/") &&
                        !lowerPath.startsWith("branding/") &&
                        !lowerPath.contains("/releases/") &&
                        !lowerPath.startsWith("releases/")
                    ) {
                        objectPathsToDelete.add(path)
                    }
                }
            }
        }

        var apiCalls = 0
        val maxApiCalls = 120
        fun walkPrefix(prefix: String, depth: Int) {
            if (depth > 3 || apiCalls >= maxApiCalls) return
            apiCalls++
            val listUrl = "${SupabaseConfig.baseUrl}/storage/v1/object/list/$MEDIA_BUCKET"
            val body = JSONObject().apply {
                put("prefix", prefix)
                put("limit", 1000)
                put("offset", 0)
            }
            val reqBuilder = Request.Builder()
                .url(listUrl)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("Content-Type", "application/json")
                .post(body.toString().toRequestBody(JSON_TYPE))
            if (token.isNotBlank()) {
                reqBuilder.addHeader("x-uchat-token", token)
            }
            runCatching {
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return
                    val raw = resp.body?.string().orEmpty()
                    if (raw.isBlank()) return
                    val arr = JSONArray(raw)
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val name = obj.optString("name", "").trim()
                        if (name.isBlank() || name == ".emptyFolderPlaceholder") continue
                        val idVal = optNullableString(obj, "id")
                        val meta = obj.optJSONObject("metadata")
                        val fullPath = if (prefix.isBlank()) name else "$prefix/$name"
                        if (idVal == null && meta == null) {
                            val lowerSeg = name.lowercase()
                            if (lowerSeg != "avatars" && lowerSeg != "channels" && lowerSeg != "channel_posts" && lowerSeg != "branding" && lowerSeg != "releases") {
                                walkPrefix(fullPath, depth + 1)
                            }
                        } else {
                            val lowerPath = fullPath.lowercase()
                            if (!lowerPath.contains("/avatars/") &&
                                !lowerPath.startsWith("avatars/") &&
                                !lowerPath.contains("/channels/") &&
                                !lowerPath.contains("/channel_posts/") &&
                                !lowerPath.contains("/branding/") &&
                                !lowerPath.startsWith("branding/") &&
                                !lowerPath.contains("/releases/") &&
                                !lowerPath.startsWith("releases/")
                            ) {
                                objectPathsToDelete.add(fullPath)
                            }
                        }
                    }
                }
            }
        }
        if (objectPathsToDelete.isEmpty()) {
            walkPrefix("", 0)
        }

        if (objectPathsToDelete.isEmpty()) return@withContext deleted

        // 3. Delete legacy Supabase Storage objects in chunks of 100 with per-object fallback
        val chunks = objectPathsToDelete.toList().chunked(100)
        for (chunk in chunks) {
            val batchSuccess = runCatching {
                val batchUrl = "${SupabaseConfig.baseUrl}/storage/v1/object/$MEDIA_BUCKET"
                val prefixesArr = JSONArray().apply { chunk.forEach { put(it) } }
                val payload = JSONObject().put("prefixes", prefixesArr)
                val reqBuilder = Request.Builder()
                    .url(batchUrl)
                    .addHeader("apikey", SupabaseConfig.anonKey)
                    .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                    .addHeader("Content-Type", "application/json")
                    .delete(payload.toString().toRequestBody(JSON_TYPE))
                if (token.isNotBlank()) {
                    reqBuilder.addHeader("x-uchat-token", token)
                }
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    resp.isSuccessful
                }
            }.getOrDefault(false)

            if (batchSuccess) {
                deleted += chunk.size
            } else {
                for (path in chunk) {
                    runCatching {
                        val deleteUrl = "${SupabaseConfig.baseUrl}/storage/v1/object/$MEDIA_BUCKET/$path"
                        val reqBuilder = Request.Builder()
                            .url(deleteUrl)
                            .addHeader("apikey", SupabaseConfig.anonKey)
                            .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                            .delete()
                        if (token.isNotBlank()) {
                            reqBuilder.addHeader("x-uchat-token", token)
                        }
                        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                            if (resp.isSuccessful || resp.code == 404) deleted++
                        }
                    }
                }
            }
        }
        deleted
    }

    private fun buildRestUrl(table: String, queryParams: List<Pair<String, String>>): String {
        val base = "${SupabaseConfig.baseUrl}/rest/v1/$table"
        if (queryParams.isEmpty()) return base
        val encoded = queryParams.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        return "$base?$encoded"
    }

    private fun extractRestError(body: String, code: Int): String {
        val parsed = runCatching { JSONObject(body) }.getOrNull()
        val msg = parsed?.optString("message")
            ?.ifBlank { parsed.optString("details") }
            ?.ifBlank { parsed.optString("hint") }
            .orEmpty()
        val lower = msg.lowercase()
        return when {
            lower.contains("invalid input syntax for type uuid") ->
                "Your Supabase tables are still using the old UUID format. Run the updated supabase_schema.sql in Supabase SQL Editor and tap Retry."
            (lower.contains("relation") && lower.contains("does not exist")) ||
                lower.contains("could not find the table") ->
                "Supabase tables have not been created yet. Run supabase_schema.sql in your Supabase Dashboard → SQL Editor, then tap Retry."
            code == 401 ->
                "Supabase rejected the API key (HTTP 401). Check SUPABASE_ANON_KEY in Secrets."
            lower.contains("row-level security") ->
                "Session expired or security policy updated. Tap Sign Out and sign back in, or run the latest supabase_schema.sql in Supabase SQL Editor."
            msg.isNotBlank() -> msg
            else -> "Supabase request failed (HTTP $code)"
        }
    }

    companion object {
        fun jsonArrayToStringList(arr: JSONArray?): List<String> {
            if (arr == null) return emptyList()
            return List(arr.length()) { idx -> arr.optString(idx, "") }.filter { it.isNotBlank() }
        }

        fun jsonArrayToLongList(arr: JSONArray?): List<Long>? {
            if (arr == null || arr.length() == 0) return null
            return List(arr.length()) { idx -> arr.optLong(idx, 0L) }
        }

        fun jsonObjectToStringMap(obj: JSONObject?): Map<String, String> {
            if (obj == null) return emptyMap()
            val map = linkedMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k, "")
            }
            return map
        }

        fun listToJsonArray(items: List<Any>): JSONArray = JSONArray().apply {
            items.forEach { put(it) }
        }

        fun mapToJsonObject(map: Map<String, String>): JSONObject = JSONObject().apply {
            map.forEach { (k, v) -> put(k, v) }
        }

        fun optNullableString(obj: JSONObject, key: String): String? {
            if (obj.isNull(key)) return null
            return obj.optString(key, "").takeIf { it.isNotBlank() }
        }
    }
}
