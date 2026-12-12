package com.example.media

import android.util.Log
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.webrtc.PeerConnection

private const val CF_RTC_TAG = "CloudflareRealtime"
private const val ICE_CACHE_TTL_MS = 10 * 60 * 60 * 1000L // Refresh every 10h (Cloudflare TTL is 24h)

data class RealtimeIceBundle(
    val iceServers: List<PeerConnection.IceServer>,
    val usingCloudflareTurn: Boolean
)

/**
 * Fetches and caches short-lived Cloudflare Realtime global edge TURN + STUN ICE credentials
 * via the authenticated UChat Cloudflare Worker (`POST /realtime/ice`).
 *
 * - Keeps Cloudflare TURN API tokens strictly server-side inside the Worker (never in the APK).
 * - Caches valid credentials in memory so call setup has 0ms extra network wait.
 * - Falls back smoothly to Cloudflare public STUN + secondary STUN/TURN relays if the Worker
 *   route is not yet configured or unreachable.
 */
object CloudflareRealtimeClient {
    private val mutex = Mutex()

    @Volatile
    private var cachedServers: List<PeerConnection.IceServer>? = null
    @Volatile
    private var cachedAtMs: Long = 0L
    @Volatile
    private var cachedIsCloudflareTurn: Boolean = false

    val FALLBACK_ICE_SERVERS: List<PeerConnection.IceServer> = listOf(
        // Cloudflare global anycast STUN (free & unlimited)
        PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun.cloudflare.com:53").createIceServer(),
        // Secondary public STUN
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
        // Fallback open TURN relays if Worker /realtime/ice is not yet configured
        PeerConnection.IceServer.builder("turn:openrelay.metered.ca:80")
            .setUsername("openrelayproject")
            .setPassword("openrelayproject")
            .createIceServer(),
        PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443")
            .setUsername("openrelayproject")
            .setPassword("openrelayproject")
            .createIceServer(),
        PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443?transport=tcp")
            .setUsername("openrelayproject")
            .setPassword("openrelayproject")
            .createIceServer(),
        PeerConnection.IceServer.builder("turns:openrelay.metered.ca:443?transport=tcp")
            .setUsername("openrelayproject")
            .setPassword("openrelayproject")
            .createIceServer()
    )

    fun peekCachedOrFallback(): RealtimeIceBundle {
        val now = System.currentTimeMillis()
        val cached = cachedServers
        return if (!cached.isNullOrEmpty() && (now - cachedAtMs) < ICE_CACHE_TTL_MS) {
            RealtimeIceBundle(cached, cachedIsCloudflareTurn)
        } else {
            RealtimeIceBundle(FALLBACK_ICE_SERVERS, false)
        }
    }

    fun hasFreshCloudflareCache(): Boolean {
        val now = System.currentTimeMillis()
        val cached = cachedServers
        return cachedIsCloudflareTurn && !cached.isNullOrEmpty() && (now - cachedAtMs) < ICE_CACHE_TTL_MS
    }

    suspend fun getIceServers(
        supabase: SupabaseClient,
        forceRefresh: Boolean = false
    ): RealtimeIceBundle {
        val now = System.currentTimeMillis()
        val existing = cachedServers
        if (!forceRefresh && !existing.isNullOrEmpty() && (now - cachedAtMs) < ICE_CACHE_TTL_MS) {
            return RealtimeIceBundle(existing, cachedIsCloudflareTurn)
        }

        return mutex.withLock {
            val nowLocked = System.currentTimeMillis()
            val again = cachedServers
            if (!forceRefresh && !again.isNullOrEmpty() && (nowLocked - cachedAtMs) < ICE_CACHE_TTL_MS) {
                return@withLock RealtimeIceBundle(again, cachedIsCloudflareTurn)
            }

            val fetched = fetchFromWorker(supabase)
            if (!fetched.isNullOrEmpty()) {
                // Prioritize Cloudflare global anycast STUN first for direct P2P,
                // followed by Cloudflare Realtime TURN (UDP/TCP/TLS) for automatic relay fallback
                val combined = buildList {
                    add(PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer())
                    add(PeerConnection.IceServer.builder("stun:stun.cloudflare.com:53").createIceServer())
                    addAll(fetched)
                }
                cachedServers = combined
                cachedAtMs = System.currentTimeMillis()
                cachedIsCloudflareTurn = true
                Log.d(CF_RTC_TAG, "Loaded Cloudflare STUN + ${fetched.size} Cloudflare Realtime TURN ICE entries")
                RealtimeIceBundle(combined, true)
            } else {
                RealtimeIceBundle(FALLBACK_ICE_SERVERS, false)
            }
        }
    }

    private suspend fun fetchFromWorker(supabase: SupabaseClient): List<PeerConnection.IceServer>? =
        withContext(Dispatchers.IO) {
            val token = supabase.auth.currentSessionToken()
            if (token.isNullOrBlank()) return@withContext null
            try {
                val endpoint = "${SupabaseConfig.r2MediaApiUrl.trimEnd('/')}/realtime/ice"
                val payload = JSONObject().apply {
                    put("ttl", 86400)
                }.toString()
                val req = Request.Builder()
                    .url(endpoint)
                    .addHeader("x-uchat-token", token)
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                supabase.httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        Log.w(CF_RTC_TAG, "Worker /realtime/ice returned HTTP ${resp.code}; using fallback ICE")
                        return@withContext null
                    }
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@withContext null
                    parseIceServersResponse(body)
                }
            } catch (e: Exception) {
                Log.w(CF_RTC_TAG, "Cloudflare Realtime ICE fetch fallback: ${e.message}")
                null
            }
        }

    private fun parseIceServersResponse(rawJson: String): List<PeerConnection.IceServer>? {
        return runCatching {
            val root = JSONObject(rawJson)
            val arr: JSONArray = root.optJSONArray("iceServers") ?: return null
            val out = mutableListOf<PeerConnection.IceServer>()
            for (i in 0 until arr.length()) {
                val entry = arr.optJSONObject(i) ?: continue
                val urls = mutableListOf<String>()
                val urlsArr = entry.optJSONArray("urls")
                if (urlsArr != null) {
                    for (j in 0 until urlsArr.length()) {
                        val u = urlsArr.optString(j, "").trim()
                        if (u.isNotBlank()) urls.add(u)
                    }
                } else {
                    val single = entry.optString("urls", "").trim().ifBlank { entry.optString("url", "").trim() }
                    if (single.isNotBlank()) urls.add(single)
                }
                if (urls.isEmpty()) continue
                val username = entry.optString("username", "").trim()
                val credential = entry.optString("credential", "").trim()
                val builder = PeerConnection.IceServer.builder(urls)
                if (username.isNotBlank()) builder.setUsername(username)
                if (credential.isNotBlank()) builder.setPassword(credential)
                out.add(builder.createIceServer())
            }
            out.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    fun clearCache() {
        cachedServers = null
        cachedAtMs = 0L
        cachedIsCloudflareTurn = false
    }
}
