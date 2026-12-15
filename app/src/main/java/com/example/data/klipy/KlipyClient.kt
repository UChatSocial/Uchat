package com.example.data.klipy

import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class KlipyMediaKind(val pathSegment: String) {
    GIFS("gifs"),
    STICKERS("stickers")
}

data class KlipyMediaItem(
    val id: String,
    val slug: String,
    val title: String,
    val previewUrl: String,
    val sendUrl: String,
    val width: Int,
    val height: Int,
    val kind: KlipyMediaKind
)

data class KlipyPageResult(
    val items: List<KlipyMediaItem>,
    val currentPage: Int,
    val hasNext: Boolean
)

/**
 * Lightweight OkHttp client for KLIPY's free GIF & Sticker REST API (https://api.klipy.com).
 * Reads [BuildConfig.KLIPY_API_KEY] injected from `.env` / AI Studio Secrets panel.
 * Includes in-memory TTL caching so reopening the picker does not refetch identical pages.
 */
object KlipyClient {
    private const val BASE_URL = "https://api.klipy.com/api/v1"
    private const val CACHE_TTL_MS = 3 * 60_000L
    private const val MAX_CACHE_ENTRIES = 48

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private data class CachedPage(
        val fetchedAtMs: Long,
        val result: KlipyPageResult
    )

    private val pageCache = ConcurrentHashMap<String, CachedPage>()

    private val apiKey: String
        get() = BuildConfig.KLIPY_API_KEY.trim()

    fun isConfigured(): Boolean {
        val key = apiKey
        return key.isNotBlank() &&
            !key.equals("YOUR_KLIPY_API_KEY", ignoreCase = true) &&
            !key.startsWith("YOUR_", ignoreCase = true)
    }

    suspend fun fetchTrending(
        kind: KlipyMediaKind,
        customerId: String,
        page: Int = 1,
        perPage: Int = 24
    ): Result<KlipyPageResult> {
        return fetchFeed(
            kind = kind,
            query = null,
            customerId = customerId,
            page = page,
            perPage = perPage
        )
    }

    suspend fun search(
        kind: KlipyMediaKind,
        query: String,
        customerId: String,
        page: Int = 1,
        perPage: Int = 24
    ): Result<KlipyPageResult> {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return fetchTrending(kind = kind, customerId = customerId, page = page, perPage = perPage)
        }
        return fetchFeed(
            kind = kind,
            query = cleanQuery,
            customerId = customerId,
            page = page,
            perPage = perPage
        )
    }

    fun trackShareAsync(
        kind: KlipyMediaKind,
        slug: String,
        customerId: String
    ) {
        if (!isConfigured() || slug.isBlank()) return
        val encodedSlug = runCatching { URLEncoder.encode(slug.trim(), "UTF-8") }.getOrNull() ?: return
        val url = "$BASE_URL/$apiKey/${kind.pathSegment}/share/$encodedSlug"
        val payload = JSONObject().apply {
            if (customerId.isNotBlank()) put("customer_id", customerId.take(64))
        }.toString()
        bgScope.launch {
            runCatching {
                val request = Request.Builder()
                    .url(url)
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                http.newCall(request).execute().use { /* fire-and-forget */ }
            }
        }
    }

    private suspend fun fetchFeed(
        kind: KlipyMediaKind,
        query: String?,
        customerId: String,
        page: Int,
        perPage: Int
    ): Result<KlipyPageResult> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(
                IllegalStateException("KLIPY API key is not configured yet.")
            )
        }
        val safePage = page.coerceAtLeast(1)
        val safePerPage = perPage.coerceIn(8, 36)
        val locale = Locale.getDefault().country.takeIf { it.length == 2 }?.uppercase(Locale.US) ?: "US"
        val normalizedQuery = query?.trim()?.lowercase(Locale.US).orEmpty()
        val cacheKey = "${kind.pathSegment}|$normalizedQuery|$safePage|$safePerPage|$locale"

        val now = System.currentTimeMillis()
        pageCache[cacheKey]?.let { cached ->
            if ((now - cached.fetchedAtMs) < CACHE_TTL_MS) {
                return@withContext Result.success(cached.result)
            }
        }

        try {
            val encodedCustomer = URLEncoder.encode(customerId.ifBlank { "uchat_user" }.take(64), "UTF-8")
            val endpoint = if (normalizedQuery.isEmpty()) {
                "$BASE_URL/$apiKey/${kind.pathSegment}/trending?page=$safePage&per_page=$safePerPage&customer_id=$encodedCustomer&locale=$locale"
            } else {
                val encodedQ = URLEncoder.encode(query!!.trim(), "UTF-8")
                "$BASE_URL/$apiKey/${kind.pathSegment}/search?page=$safePage&per_page=$safePerPage&q=$encodedQ&customer_id=$encodedCustomer&locale=$locale"
            }

            val request = Request.Builder()
                .url(endpoint)
                .get()
                .build()

            val bodyString = http.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = runCatching {
                        JSONObject(body).optString("message").ifBlank { null }
                    }.getOrNull() ?: "KLIPY request failed (${response.code})"
                    throw IllegalStateException(msg)
                }
                body
            }

            val parsed = parseFeedResponse(bodyString, kind, fallbackPage = safePage)
            if (pageCache.size >= MAX_CACHE_ENTRIES) {
                val oldestKey = pageCache.entries.minByOrNull { it.value.fetchedAtMs }?.key
                if (oldestKey != null) pageCache.remove(oldestKey)
            }
            pageCache[cacheKey] = CachedPage(fetchedAtMs = System.currentTimeMillis(), result = parsed)
            Result.success(parsed)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseFeedResponse(
        jsonBody: String,
        kind: KlipyMediaKind,
        fallbackPage: Int
    ): KlipyPageResult {
        val root = JSONObject(jsonBody)
        val dataWrapper = root.optJSONObject("data")
        val itemsArray: JSONArray = when {
            dataWrapper != null -> dataWrapper.optJSONArray("data") ?: JSONArray()
            else -> root.optJSONArray("data") ?: JSONArray()
        }
        val currentPage = dataWrapper?.optInt("current_page", fallbackPage) ?: fallbackPage
        val hasNext = dataWrapper?.optBoolean("has_next", false) ?: false

        val items = ArrayList<KlipyMediaItem>(itemsArray.length())
        for (i in 0 until itemsArray.length()) {
            val obj = itemsArray.optJSONObject(i) ?: continue
            // Skip native ad objects interleaved in feed so media parsing never crashes
            if (obj.optString("type").equals("ad", ignoreCase = true)) continue
            val fileObj = obj.optJSONObject("file") ?: continue

            val previewAsset = pickFirstMediaAsset(
                fileObj = fileObj,
                tierOrder = listOf("sm", "xs", "md", "hd"),
                formatOrder = listOf("gif", "webp", "jpg")
            ) ?: continue

            val sendAsset = pickFirstMediaAsset(
                fileObj = fileObj,
                tierOrder = listOf("md", "sm", "hd", "xs"),
                formatOrder = listOf("gif", "webp")
            ) ?: previewAsset

            val slug = obj.optString("slug", "").trim()
            val rawId = obj.optString("id", "").trim().ifBlank { slug }.ifBlank { "klipy_$i" }
            val title = obj.optString("title", "").trim().take(80)

            items.add(
                KlipyMediaItem(
                    id = "${kind.pathSegment}_$rawId",
                    slug = slug.ifBlank { rawId },
                    title = title,
                    previewUrl = previewAsset.url,
                    sendUrl = sendAsset.url,
                    width = sendAsset.width.coerceAtLeast(1),
                    height = sendAsset.height.coerceAtLeast(1),
                    kind = kind
                )
            )
        }

        return KlipyPageResult(
            items = items,
            currentPage = currentPage,
            hasNext = hasNext
        )
    }

    private data class ResolvedMediaAsset(
        val url: String,
        val width: Int,
        val height: Int
    )

    private fun pickFirstMediaAsset(
        fileObj: JSONObject,
        tierOrder: List<String>,
        formatOrder: List<String>
    ): ResolvedMediaAsset? {
        for (tier in tierOrder) {
            val tierObj = fileObj.optJSONObject(tier) ?: continue
            for (format in formatOrder) {
                val fmtObj = tierObj.optJSONObject(format) ?: continue
                val url = fmtObj.optString("url", "").trim()
                if (url.startsWith("https://") || url.startsWith("http://")) {
                    val width = fmtObj.optInt("width", 240).takeIf { it > 0 } ?: 240
                    val height = fmtObj.optInt("height", 240).takeIf { it > 0 } ?: 240
                    return ResolvedMediaAsset(url = url, width = width, height = height)
                }
            }
        }
        return null
    }
}
