package com.example.data.klipy

import android.content.Context
import android.os.Build
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.ui.components.UChatGifImageLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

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
 * Lightweight OkHttp client for KLIPY's GIF & Sticker REST API (https://api.klipy.com).
 * Features:
 * - Animated WebP priority on Android 9+ (5x-10x faster loading & alpha transparency on stickers),
 *   with automatic GIF fallback on older Android versions.
 * - Memory + disk trending cache so opening the picker shows GIFs & stickers immediately.
 * - App-launch warm-up prefetching JSON + top thumbnails into Coil's cache.
 */
object KlipyClient {
    private const val BASE_URL = "https://api.klipy.com/api/v1"
    private const val MEM_CACHE_TTL_MS = 4 * 60_000L
    private const val DISK_CACHE_TTL_MS = 30 * 60_000L
    private const val MAX_CACHE_ENTRIES = 64

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val warmedUp = AtomicBoolean(false)

    @Volatile
    private var appCacheDir: File? = null

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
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

    private val blockedIds = ConcurrentHashMap.newKeySet<String>()
    private val blockedKeywords = ConcurrentHashMap.newKeySet<String>().apply {
        addAll(listOf("whatsapp", "telegram", "snapchat", "twitter", "telegram duck", "tg duck"))
    }

    fun blockMedia(idOrSlug: String) {
        if (idOrSlug.isNotBlank()) {
            blockedIds.add(idOrSlug.trim().lowercase(Locale.US))
        }
    }

    fun blockKeyword(keyword: String) {
        if (keyword.isNotBlank()) {
            blockedKeywords.add(keyword.trim().lowercase(Locale.US))
        }
    }

    fun isConfigured(): Boolean {
        val key = apiKey
        return key.isNotBlank() &&
            !key.equals("YOUR_KLIPY_API_KEY", ignoreCase = true) &&
            !key.startsWith("YOUR_", ignoreCase = true)
    }

    /**
     * Initializes disk cache and pre-warms Trending GIFs & Stickers + top thumbnails in the background
     * when the app launches so opening the picker feels instant.
     */
    fun warmUpAsync(context: Context, customerId: String = "uchat_startup") {
        val appCtx = context.applicationContext
        val cacheRoot = File(appCtx.cacheDir, "klipy_trending_cache").apply { mkdirs() }
        appCacheDir = cacheRoot

        if (!isConfigured() || !warmedUp.compareAndSet(false, true)) return

        bgScope.launch {
            runCatching {
                // Pre-load disk cache into memory immediately
                KlipyMediaKind.entries.forEach { kind ->
                    readTrendingFromDiskCache(kind)?.let { diskPage ->
                        val locale = currentLocaleCountry()
                        val key = buildCacheKey(kind, "", 1, 24, locale)
                        pageCache.putIfAbsent(key, diskPage)
                    }
                }

                // Fetch fresh page 1 for both GIFs & Stickers concurrently and pre-cache thumbnails
                coroutineScope {
                    val gifsDeferred = async {
                        fetchTrending(KlipyMediaKind.GIFS, customerId, page = 1, perPage = 24)
                    }
                    val stickersDeferred = async {
                        fetchTrending(KlipyMediaKind.STICKERS, customerId, page = 1, perPage = 24)
                    }
                    val gifItems = gifsDeferred.await().getOrNull()?.items.orEmpty()
                    val stickerItems = stickersDeferred.await().getOrNull()?.items.orEmpty()

                    val imageLoader = UChatGifImageLoader.get(appCtx)
                    (gifItems.take(10) + stickerItems.take(12)).forEach { item ->
                        val req = ImageRequest.Builder(appCtx)
                            .data(item.previewUrl)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .build()
                        imageLoader.enqueue(req)
                    }
                }
            }
        }
    }

    /**
     * Synchronously returns cached Trending page 1 (memory or disk) if available so the UI
     * renders items immediately on the very first frame without waiting for network.
     */
    fun peekCachedTrending(kind: KlipyMediaKind, perPage: Int = 24): KlipyPageResult? {
        val key = buildCacheKey(kind, "", 1, perPage, currentLocaleCountry())
        pageCache[key]?.let { return it.result }
        val fromDisk = readTrendingFromDiskCache(kind) ?: return null
        pageCache.putIfAbsent(key, fromDisk)
        return fromDisk.result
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

    private fun currentLocaleCountry(): String =
        Locale.getDefault().country.takeIf { it.length == 2 }?.uppercase(Locale.US) ?: "US"

    private fun buildCacheKey(
        kind: KlipyMediaKind,
        normalizedQuery: String,
        page: Int,
        perPage: Int,
        locale: String
    ): String = "${kind.pathSegment}|$normalizedQuery|$page|$perPage|$locale"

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
        val locale = currentLocaleCountry()
        val normalizedQuery = query?.trim()?.lowercase(Locale.US).orEmpty()
        val cacheKey = buildCacheKey(kind, normalizedQuery, safePage, safePerPage, locale)

        val now = System.currentTimeMillis()
        pageCache[cacheKey]?.let { cached ->
            if ((now - cached.fetchedAtMs) < MEM_CACHE_TTL_MS) {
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
            if (normalizedQuery.isEmpty() && safePage == 1 && parsed.items.isNotEmpty()) {
                writeTrendingToDiskCache(kind, bodyString)
            }
            Result.success(parsed)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun readTrendingFromDiskCache(kind: KlipyMediaKind): CachedPage? {
        val dir = appCacheDir ?: return null
        val file = File(dir, "trending_${kind.pathSegment}_p1.json")
        if (!file.exists() || file.length() == 0L) return null
        if ((System.currentTimeMillis() - file.lastModified()) > DISK_CACHE_TTL_MS) return null
        return runCatching {
            val parsed = parseFeedResponse(file.readText(), kind, fallbackPage = 1)
            if (parsed.items.isEmpty()) null else CachedPage(fetchedAtMs = file.lastModified(), result = parsed)
        }.getOrNull()
    }

    private fun writeTrendingToDiskCache(kind: KlipyMediaKind, rawJson: String) {
        val dir = appCacheDir ?: return
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "trending_${kind.pathSegment}_p1.json")
            file.writeText(rawJson)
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
        val rawHasNext = when {
            dataWrapper == null -> false
            dataWrapper.has("has_next") -> {
                val v = dataWrapper.opt("has_next")
                v == true || v == 1 || v?.toString()?.equals("true", ignoreCase = true) == true
            }
            else -> itemsArray.length() > 0
        }

        val supportsAnimatedWebp = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        val previewFormats = if (supportsAnimatedWebp) {
            listOf("webp", "gif", "png", "jpg")
        } else {
            listOf("gif", "webp", "png", "jpg")
        }
        val sendFormats = if (supportsAnimatedWebp) {
            listOf("webp", "gif", "png")
        } else {
            listOf("gif", "webp", "png")
        }

        val items = ArrayList<KlipyMediaItem>(itemsArray.length())
        val seenIds = HashSet<String>(itemsArray.length())
        for (i in 0 until itemsArray.length()) {
            val obj = itemsArray.optJSONObject(i) ?: continue
            // Skip native ad objects interleaved in feed so media parsing never crashes
            if (obj.optString("type").equals("ad", ignoreCase = true)) continue
            val fileObj = obj.optJSONObject("file") ?: continue

            val previewAsset = pickFirstMediaAsset(
                fileObj = fileObj,
                tierOrder = listOf("sm", "xs", "md", "hd"),
                formatOrder = previewFormats
            ) ?: continue

            val sendAsset = pickFirstMediaAsset(
                fileObj = fileObj,
                tierOrder = listOf("md", "sm", "hd", "xs"),
                formatOrder = sendFormats
            ) ?: previewAsset

            val slug = obj.optString("slug", "").trim()
            val rawId = obj.optString("id", "").trim().ifBlank { slug }.ifBlank { "klipy_${fallbackPage}_$i" }
            val title = obj.optString("title", "").trim().take(80)

            val lowerId = rawId.lowercase(Locale.US)
            val lowerSlug = slug.lowercase(Locale.US)
            val lowerTitle = title.lowercase(Locale.US)

            if (lowerId in blockedIds || lowerSlug in blockedIds) continue
            if (blockedKeywords.any { kw -> lowerTitle.contains(kw) || lowerSlug.contains(kw) }) continue

            val itemId = "${kind.pathSegment}_$rawId"
            if (!seenIds.add(itemId)) continue

            items.add(
                KlipyMediaItem(
                    id = itemId,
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
            hasNext = rawHasNext && itemsArray.length() > 0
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
