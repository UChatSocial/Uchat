package com.example.data.model

import androidx.annotation.Keep
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Keep
data class StoryTextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.45f,
    val fontSizeSp: Float = 22f,
    val textColorHex: String = "#FFFFFF",
    val bgStyle: String = BG_DARK_PILL,
    val bgColorHex: String = "#000000",
    val bgAlpha: Float = 0.68f,
    val cornerRadiusDp: Float = 14f,
    val paddingHDp: Float = 14f,
    val paddingVDp: Float = 8f,
    val linkUrl: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("text", text)
        put("x", xFraction.coerceIn(0.08f, 0.92f).toDouble())
        put("y", yFraction.coerceIn(0.10f, 0.88f).toDouble())
        put("size", fontSizeSp.coerceIn(12f, 48f).toDouble())
        put("color", textColorHex)
        put("bg", bgStyle)
        put("bgColor", bgColorHex)
        put("bgAlpha", bgAlpha.coerceIn(0f, 1f).toDouble())
        put("radius", cornerRadiusDp.coerceIn(0f, 40f).toDouble())
        put("padH", paddingHDp.coerceIn(4f, 44f).toDouble())
        put("padV", paddingVDp.coerceIn(2f, 32f).toDouble())
        if (!linkUrl.isNullOrBlank()) {
            put("link", linkUrl.trim())
        }
    }

    companion object {
        const val BG_NONE = "none"
        const val BG_DARK_PILL = "dark_pill"
        const val BG_LIGHT_PILL = "light_pill"
        const val BG_ACCENT = "accent"
        const val BG_CUSTOM = "custom"

        fun fromJson(obj: JSONObject): StoryTextOverlay? {
            val txt = obj.optString("text", "").trim()
            if (txt.isEmpty()) return null
            val rawLink = obj.optString("link", "").trim().takeIf { it.isNotEmpty() }
            val legacyStyle = obj.optString("bg", BG_DARK_PILL).ifBlank { BG_DARK_PILL }
            val defaultBgHex = when (legacyStyle) {
                BG_LIGHT_PILL -> "#FFFFFF"
                BG_ACCENT -> "#1D9BF0"
                else -> "#000000"
            }
            val defaultBgAlpha = when (legacyStyle) {
                BG_NONE -> 0f
                BG_LIGHT_PILL -> 0.88f
                BG_ACCENT -> 0.90f
                else -> 0.68f
            }
            val parsedBgHex = obj.optString("bgColor", "").ifBlank { defaultBgHex }
            val parsedBgAlpha = if (obj.has("bgAlpha") && !obj.isNull("bgAlpha")) {
                obj.optDouble("bgAlpha", defaultBgAlpha.toDouble()).toFloat().coerceIn(0f, 1f)
            } else {
                defaultBgAlpha
            }
            return StoryTextOverlay(
                id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                text = txt.take(280),
                xFraction = obj.optDouble("x", 0.5).toFloat().coerceIn(0.08f, 0.92f),
                yFraction = obj.optDouble("y", 0.45).toFloat().coerceIn(0.10f, 0.88f),
                fontSizeSp = obj.optDouble("size", 22.0).toFloat().coerceIn(12f, 48f),
                textColorHex = obj.optString("color", "#FFFFFF").ifBlank { "#FFFFFF" },
                bgStyle = legacyStyle,
                bgColorHex = parsedBgHex,
                bgAlpha = parsedBgAlpha,
                cornerRadiusDp = obj.optDouble("radius", 14.0).toFloat().coerceIn(0f, 40f),
                paddingHDp = obj.optDouble("padH", 14.0).toFloat().coerceIn(4f, 44f),
                paddingVDp = obj.optDouble("padV", 8.0).toFloat().coerceIn(2f, 32f),
                linkUrl = rawLink
            )
        }

        fun listToJsonString(overlays: List<StoryTextOverlay>): String {
            val arr = JSONArray()
            overlays.forEach { if (it.text.isNotBlank()) arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromAny(raw: Any?): List<StoryTextOverlay> {
            val arr: JSONArray = when (raw) {
                is JSONArray -> raw
                is String -> {
                    val trimmed = raw.trim()
                    if (trimmed.isEmpty() || trimmed == "[]") return emptyList()
                    runCatching { JSONArray(trimmed) }.getOrNull() ?: return emptyList()
                }
                else -> return emptyList()
            }
            val result = ArrayList<StoryTextOverlay>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                fromJson(obj)?.let(result::add)
            }
            return result
        }
    }
}

@Keep
data class StoryItem(
    val id: String = "",
    val authorId: String = "",
    val mediaUrl: String = "",
    val mediaType: String = TYPE_IMAGE,
    val caption: String = "",
    val overlays: List<StoryTextOverlay> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long = System.currentTimeMillis() + STORY_TTL_MS
) {
    val isVideo: Boolean get() = mediaType.equals(TYPE_VIDEO, ignoreCase = true)

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = expiresAtMs <= nowMs

    companion object {
        const val TYPE_IMAGE = "image"
        const val TYPE_VIDEO = "video"
        const val STORY_TTL_MS = 24L * 60L * 60L * 1000L
    }
}

@Keep
data class StoryAuthorGroup(
    val authorId: String,
    val stories: List<StoryItem>,
    val hasUnseen: Boolean,
    val latestTimestampMs: Long
)
