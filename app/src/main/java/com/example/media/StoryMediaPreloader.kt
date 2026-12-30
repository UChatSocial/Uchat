package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import com.example.data.model.StoryItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object StoryMediaPreloader {
    private const val TAG = "StoryPreloader"
    private const val CACHE_DIR_NAME = "story_media_cache"
    private const val MAX_DISK_CACHE_BYTES = 120L * 1024L * 1024L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightDownloads = ConcurrentHashMap.newKeySet<String>()
    private val preloadSemaphore = Semaphore(2)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    private val bitmapCache: LruCache<String, Bitmap> by lazy {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheKb = (maxKb / 8).coerceIn(8 * 1024, 48 * 1024)
        object : LruCache<String, Bitmap>(cacheKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }
    }

    private fun cacheDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun hashUrl(url: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(url.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }.take(28)
    }

    private fun cacheFileFor(context: Context, url: String, isVideo: Boolean): File {
        val ext = if (isVideo) "mp4" else "img"
        return File(cacheDir(context), "${hashUrl(url)}.$ext")
    }

    fun getCachedBitmap(url: String): Bitmap? = bitmapCache.get(url)

    fun getCachedVideoFile(context: Context, url: String): File? {
        val f = cacheFileFor(context, url, isVideo = true)
        return if (f.exists() && f.length() > 1024L) {
            runCatching { f.setLastModified(System.currentTimeMillis()) }
            f
        } else null
    }

    /**
     * Proactively preloads active story photos into memory+disk and videos into disk cache
     * so opening any story feels instantaneous with smooth transitions.
     */
    fun preloadStories(context: Context, stories: List<StoryItem>) {
        if (stories.isEmpty()) return
        val appCtx = context.applicationContext
        stories.take(12).forEach { story ->
            val url = story.mediaUrl.trim()
            if (url.isBlank() || (!url.startsWith("https://") && !url.startsWith("http://"))) return@forEach
            if (story.isVideo) {
                if (getCachedVideoFile(appCtx, url) == null && inFlightDownloads.add(url)) {
                    scope.launch {
                        preloadSemaphore.withPermit {
                            try {
                                downloadToCacheFile(appCtx, url, isVideo = true)
                                trimDiskCache(appCtx)
                            } finally {
                                inFlightDownloads.remove(url)
                            }
                        }
                    }
                }
            } else {
                if (bitmapCache.get(url) == null && inFlightDownloads.add(url)) {
                    scope.launch {
                        preloadSemaphore.withPermit {
                            try {
                                loadBitmapInternal(appCtx, url)
                            } finally {
                                inFlightDownloads.remove(url)
                            }
                        }
                    }
                }
            }
        }
    }

    suspend fun loadBitmap(context: Context, url: String): Bitmap? = withContext(Dispatchers.IO) {
        bitmapCache.get(url)?.let { return@withContext it }
        loadBitmapInternal(context.applicationContext, url)
    }

    suspend fun ensureVideoFile(context: Context, url: String): File? = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        getCachedVideoFile(appCtx, url)?.let { return@withContext it }
        downloadToCacheFile(appCtx, url, isVideo = true)
    }

    private fun loadBitmapInternal(appCtx: Context, url: String): Bitmap? {
        bitmapCache.get(url)?.let { return it }
        val file = cacheFileFor(appCtx, url, isVideo = false)
        if (file.exists() && file.length() > 0L) {
            decodeSampledBitmap(file)?.let { bmp ->
                bitmapCache.put(url, bmp)
                return bmp
            }
        }
        val downloaded = downloadToCacheFile(appCtx, url, isVideo = false) ?: return null
        val bmp = decodeSampledBitmap(downloaded) ?: return null
        bitmapCache.put(url, bmp)
        return bmp
    }

    private fun decodeSampledBitmap(file: File): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val maxSide = 1080
        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    }.getOrNull()

    private fun downloadToCacheFile(appCtx: Context, url: String, isVideo: Boolean): File? {
        val dest = cacheFileFor(appCtx, url, isVideo)
        if (dest.exists() && dest.length() > 1024L) return dest
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        return try {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "Preload HTTP ${resp.code} for $url")
                    return null
                }
                val body = resp.body ?: return null
                FileOutputStream(tmp).use { out ->
                    body.byteStream().use { input ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                    }
                    out.flush()
                }
            }
            if (tmp.length() <= 0L) {
                runCatching { tmp.delete() }
                return null
            }
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            runCatching { dest.setLastModified(System.currentTimeMillis()) }
            dest
        } catch (e: Exception) {
            runCatching { tmp.delete() }
            Log.w(TAG, "Preload failed for $url: ${e.message}")
            null
        }
    }

    private fun trimDiskCache(appCtx: Context) {
        runCatching {
            val dir = cacheDir(appCtx)
            val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: return
            var total = files.sumOf { it.length() }
            if (total <= MAX_DISK_CACHE_BYTES) return
            files.sortedBy { it.lastModified() }.forEach { file ->
                if (total <= MAX_DISK_CACHE_BYTES * 0.75) return
                val len = file.length()
                if (file.delete()) total -= len
            }
        }
    }
}
