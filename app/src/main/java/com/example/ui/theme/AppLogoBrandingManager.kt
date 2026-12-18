package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.data.model.AppBrandingConfig
import com.example.data.model.AppTimestamp
import com.example.data.supabase.SupabaseClient.Companion.optNullableString
import com.example.data.supabase.SupabaseConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * Manages the global Admin-configured custom default app logo (used for special occasions)
 * with instant local persistence for cold-launch Splash/Auth rendering and live cross-device sync.
 */
object AppLogoBrandingManager {
    private const val PREFS_NAME = "uchat_app_branding_prefs"
    private const val KEY_LOGO_URL = "custom_logo_url"
    private const val KEY_OCCASION_LABEL = "occasion_label"
    private const val KEY_UPDATED_AT_MS = "updated_at_ms"
    private const val CACHED_LOGO_FILENAME = "uchat_remote_default_logo.bin"

    private val _branding = MutableStateFlow(AppBrandingConfig())
    val branding: StateFlow<AppBrandingConfig> = _branding.asStateFlow()

    private val publicHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun initialize(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val url = prefs.getString(KEY_LOGO_URL, null)?.trim()?.ifBlank { null }
        val label = prefs.getString(KEY_OCCASION_LABEL, "").orEmpty()
        val updatedAtMs = prefs.getLong(KEY_UPDATED_AT_MS, 0L)
        _branding.value = AppBrandingConfig(
            logoUrl = url,
            occasionLabel = label,
            updatedAtMs = updatedAtMs
        )
    }

    fun applyBranding(context: Context, config: AppBrandingConfig) {
        val appCtx = context.applicationContext
        val cleanUrl = config.logoUrl?.trim()?.ifBlank { null }
        val cleanLabel = if (cleanUrl == null) "" else config.occasionLabel.trim()
        val normalized = AppBrandingConfig(
            logoUrl = cleanUrl,
            occasionLabel = cleanLabel,
            updatedAtMs = config.updatedAtMs
        )
        val prev = _branding.value
        _branding.value = normalized
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .apply {
                if (cleanUrl == null) remove(KEY_LOGO_URL) else putString(KEY_LOGO_URL, cleanUrl)
                putString(KEY_OCCASION_LABEL, cleanLabel)
                putLong(KEY_UPDATED_AT_MS, normalized.updatedAtMs)
            }
            .apply()

        if (cleanUrl == null) {
            runCatching { File(appCtx.filesDir, CACHED_LOGO_FILENAME).delete() }
        } else if (cleanUrl != prev.logoUrl) {
            runCatching { File(appCtx.filesDir, CACHED_LOGO_FILENAME).delete() }
        }
    }

    /**
     * Refreshes the active global default logo directly from Supabase without requiring
     * an active user session (used on cold start, splash screen, auth screen, and foreground resume).
     */
    suspend fun refreshPublicBranding(
        context: Context,
        client: OkHttpClient = publicHttp
    ): AppBrandingConfig = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) return@withContext _branding.value
        runCatching {
            val url = "${SupabaseConfig.baseUrl}/rest/v1/app_branding?id=eq.default&select=id,logo_url,occasion_label,updated_at&limit=1"
            val req = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("Accept", "application/json")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use _branding.value
                val body = resp.body?.string().orEmpty().trim()
                if (!body.startsWith("[")) return@use _branding.value
                val arr = JSONArray(body)
                if (arr.length() == 0) return@use _branding.value
                val obj = arr.getJSONObject(0)
                val logoUrl = optNullableString(obj, "logo_url")
                val occasionLabel = obj.optString("occasion_label", "").trim()
                val updatedAtMs = AppTimestamp.parseIso(optNullableString(obj, "updated_at"))?.epochMillis ?: 0L
                val parsed = AppBrandingConfig(
                    logoUrl = logoUrl,
                    occasionLabel = occasionLabel,
                    updatedAtMs = updatedAtMs
                )
                applyBranding(context, parsed)
                if (!logoUrl.isNullOrBlank()) {
                    ensureBitmapCached(context, logoUrl, client)
                }
                parsed
            }
        }.getOrDefault(_branding.value)
    }

    /**
     * Loads the active custom default logo as a [Bitmap] for offscreen canvas rendering (e.g. shareable QR cards),
     * caching the downloaded bytes locally for fast subsequent renders.
     */
    fun loadCachedOrDownloadLogoBitmap(context: Context): Bitmap? {
        val url = _branding.value.logoUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val appCtx = context.applicationContext

        if (url.startsWith("data:", ignoreCase = true)) {
            return runCatching {
                val b64 = url.substringAfter(",")
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }

        val cacheFile = File(appCtx.filesDir, CACHED_LOGO_FILENAME)
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            runCatching { BitmapFactory.decodeFile(cacheFile.absolutePath) }
                .getOrNull()
                ?.let { return it }
        }

        return ensureBitmapCached(appCtx, url, publicHttp)
    }

    private fun ensureBitmapCached(
        context: Context,
        url: String,
        client: OkHttpClient
    ): Bitmap? {
        if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) {
            return null
        }
        return runCatching {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val bytes = resp.body?.bytes()?.takeIf { it.isNotEmpty() } ?: return@use null
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@use null
                val cacheFile = File(context.applicationContext.filesDir, CACHED_LOGO_FILENAME)
                runCatching {
                    FileOutputStream(cacheFile).use { out -> out.write(bytes) }
                }
                bmp
            }
        }.getOrNull()
    }
}
