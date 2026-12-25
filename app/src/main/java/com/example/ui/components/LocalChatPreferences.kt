package com.example.ui.components

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File

data class PerChatTheme(
    val wallpaperId: String = "doodle",
    val customWallpaperPath: String? = null,
    val brightness: Float = 1.0f,
    val outgoingBubbleArgb: Long? = null,
    val outgoingBubbleEndArgb: Long? = null,
    val incomingBubbleArgb: Long? = null,
    val incomingBubbleEndArgb: Long? = null,
    val outgoingTextArgb: Long? = null,
    val incomingTextArgb: Long? = null
)

/**
 * Local-only persistence for per-chat visual themes (wallpaper, brightness, uploaded image,
 * sender/receiver solid or gradient bubble colors) and last-used media tray tab
 * (0 = Emoji, 1 = GIFs, 2 = Stickers). Never uploaded to the remote database.
 */
object LocalChatPreferences {
    private const val PREFS_NAME = "uchat_local_chat_prefs"
    private const val KEY_LAST_TRAY_TAB = "last_tray_tab"
    private const val KEY_CHAT_THEME_PREFIX = "chat_theme_"

    const val TAB_EMOJI = 0
    const val TAB_GIFS = 1
    const val TAB_STICKERS = 2

    private val _lastTrayTab = MutableStateFlow(TAB_EMOJI)
    val lastTrayTab: StateFlow<Int> = _lastTrayTab.asStateFlow()

    @Volatile
    private var tabLoaded = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureTrayTabLoaded(context: Context): Int {
        if (!tabLoaded) {
            synchronized(this) {
                if (!tabLoaded) {
                    val saved = prefs(context).getInt(KEY_LAST_TRAY_TAB, TAB_EMOJI).coerceIn(0, 2)
                    _lastTrayTab.value = saved
                    tabLoaded = true
                }
            }
        }
        return _lastTrayTab.value
    }

    fun saveLastTrayTab(context: Context, tabIndex: Int) {
        val clamped = tabIndex.coerceIn(0, 2)
        _lastTrayTab.value = clamped
        tabLoaded = true
        prefs(context).edit().putInt(KEY_LAST_TRAY_TAB, clamped).apply()
    }

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (has(key) && !isNull(key)) getLong(key) else null

    fun loadChatTheme(context: Context, conversationId: String): PerChatTheme? {
        if (conversationId.isBlank()) return null
        val raw = prefs(context).getString("$KEY_CHAT_THEME_PREFIX$conversationId", null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            PerChatTheme(
                wallpaperId = obj.optString("wallpaperId", "doodle"),
                customWallpaperPath = obj.optString("customWallpaperPath", "").takeIf { it.isNotBlank() && File(it).exists() },
                brightness = obj.optDouble("brightness", 1.0).toFloat().coerceIn(0.2f, 1.0f),
                outgoingBubbleArgb = obj.optNullableLong("outgoingBubbleArgb"),
                outgoingBubbleEndArgb = obj.optNullableLong("outgoingBubbleEndArgb"),
                incomingBubbleArgb = obj.optNullableLong("incomingBubbleArgb"),
                incomingBubbleEndArgb = obj.optNullableLong("incomingBubbleEndArgb"),
                outgoingTextArgb = obj.optNullableLong("outgoingTextArgb"),
                incomingTextArgb = obj.optNullableLong("incomingTextArgb")
            )
        }.getOrNull()
    }

    fun saveChatTheme(context: Context, conversationId: String, theme: PerChatTheme) {
        if (conversationId.isBlank()) return
        val obj = JSONObject().apply {
            put("wallpaperId", theme.wallpaperId)
            if (!theme.customWallpaperPath.isNullOrBlank()) {
                put("customWallpaperPath", theme.customWallpaperPath)
            }
            put("brightness", theme.brightness.coerceIn(0.2f, 1.0f).toDouble())
            theme.outgoingBubbleArgb?.let { put("outgoingBubbleArgb", it) }
            theme.outgoingBubbleEndArgb?.let { put("outgoingBubbleEndArgb", it) }
            theme.incomingBubbleArgb?.let { put("incomingBubbleArgb", it) }
            theme.incomingBubbleEndArgb?.let { put("incomingBubbleEndArgb", it) }
            theme.outgoingTextArgb?.let { put("outgoingTextArgb", it) }
            theme.incomingTextArgb?.let { put("incomingTextArgb", it) }
        }
        prefs(context).edit().putString("$KEY_CHAT_THEME_PREFIX$conversationId", obj.toString()).apply()
    }

    fun resetChatTheme(context: Context, conversationId: String) {
        if (conversationId.isBlank()) return
        val existing = loadChatTheme(context, conversationId)
        existing?.customWallpaperPath?.let { path ->
            runCatching { File(path).delete() }
        }
        prefs(context).edit().remove("$KEY_CHAT_THEME_PREFIX$conversationId").apply()
    }

    /**
     * Copies a Photo Picker image URI into app-private storage (`filesDir/chat_wallpapers/`)
     * without requiring any broad storage permissions and without uploading remotely.
     */
    fun copyCustomWallpaperLocally(context: Context, conversationId: String, sourceUri: Uri): String? {
        return runCatching {
            val dir = File(context.applicationContext.filesDir, "chat_wallpapers")
            if (!dir.exists()) dir.mkdirs()
            val safeId = conversationId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)
            val dest = File(dir, "wp_${safeId}_${System.currentTimeMillis()}.jpg")
            context.applicationContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (dest.length() <= 0L) {
                dest.delete()
                null
            } else {
                dir.listFiles()?.forEach { old ->
                    if (old.name.startsWith("wp_${safeId}_") && old.absolutePath != dest.absolutePath) {
                        runCatching { old.delete() }
                    }
                }
                dest.absolutePath
            }
        }.getOrNull()
    }
}
