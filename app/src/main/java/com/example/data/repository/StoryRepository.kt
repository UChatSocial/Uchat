package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.model.AppTimestamp
import com.example.data.model.StoryItem
import com.example.data.model.StoryTextOverlay
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseClient.Companion.optNullableString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private const val STORY_TAG = "StoryRepo"
private const val STORY_PREFS_NAME = "uchat_story_prefs"

class StoryRepository(
    private val supabase: SupabaseClient,
    private val appContext: Context
) {
    private val prefs = appContext.getSharedPreferences(STORY_PREFS_NAME, Context.MODE_PRIVATE)
    private val _seenIdsCache = mutableMapOf<String, MutableStateFlow<Set<String>>>()

    private fun seenKey(userId: String): String = "seen_story_ids_$userId"

    fun seenStoryIdsFlow(userId: String): StateFlow<Set<String>> {
        return synchronized(_seenIdsCache) {
            _seenIdsCache.getOrPut(userId) {
                val stored = prefs.getStringSet(seenKey(userId), emptySet())?.toSet().orEmpty()
                MutableStateFlow(stored)
            }.asStateFlow()
        }
    }

    fun markStorySeen(userId: String, storyId: String) {
        if (storyId.isBlank()) return
        val flow = synchronized(_seenIdsCache) {
            _seenIdsCache.getOrPut(userId) {
                val stored = prefs.getStringSet(seenKey(userId), emptySet())?.toSet().orEmpty()
                MutableStateFlow(stored)
            }
        }
        val current = flow.value
        if (storyId in current) return
        val next = (current + storyId).take(500).toSet()
        flow.value = next
        prefs.edit().putStringSet(seenKey(userId), next).apply()
    }

    fun observeActiveStories(): Flow<List<StoryItem>> =
        supabase.observeTable(
            tables = setOf("stories"),
            fallbackPollMs = 45_000L
        ) {
            fetchActiveStories()
        }

    suspend fun fetchActiveStories(): List<StoryItem> = withContext(Dispatchers.IO) {
        try {
            val nowIso = formatIsoUtc(System.currentTimeMillis())
            val arr = supabase.restGet(
                table = "stories",
                queryParams = listOf(
                    "select" to "*",
                    "expires_at" to "gt.$nowIso",
                    "order" to "created_at.asc",
                    "limit" to "100"
                )
            )
            val nowMs = System.currentTimeMillis()
            val items = ArrayList<StoryItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseStory(obj) ?: continue
                if (!parsed.isExpired(nowMs)) {
                    items.add(parsed)
                }
            }
            items
        } catch (e: Exception) {
            Log.w(STORY_TAG, "Unable to fetch stories: ${e.message}")
            emptyList()
        }
    }

    suspend fun publishStory(
        authorId: String,
        mediaUri: Uri,
        isVideo: Boolean,
        caption: String,
        overlays: List<StoryTextOverlay>,
        onProgress: (Float) -> Unit = {}
    ): Result<StoryItem> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        try {
            onProgress(0.05f)
            val contentResolver = appContext.contentResolver
            val mimeType = contentResolver.getType(mediaUri)
                ?: if (isVideo) "video/mp4" else "image/jpeg"
            val ext = when {
                isVideo && mimeType.contains("webm", ignoreCase = true) -> "webm"
                isVideo -> "mp4"
                mimeType.contains("png", ignoreCase = true) -> "png"
                mimeType.contains("webp", ignoreCase = true) -> "webp"
                else -> "jpg"
            }

            val mediaUrl: String
            if (isVideo) {
                val copied = File(appContext.cacheDir, "story_upload_${UUID.randomUUID()}.$ext")
                tempFile = copied
                contentResolver.openInputStream(mediaUri)?.use { input ->
                    FileOutputStream(copied).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Could not read selected video."))

                val maxVideoBytes = 80L * 1024L * 1024L
                if (copied.length() <= 0L) {
                    return@withContext Result.failure(IllegalStateException("Selected video is empty."))
                }
                if (copied.length() > maxVideoBytes) {
                    return@withContext Result.failure(IllegalStateException("Story video must be 80 MB or smaller."))
                }

                val uploadResult = supabase.uploadFileToR2WithProgress(
                    ownerUid = authorId,
                    folder = "stories",
                    file = copied,
                    extension = ext,
                    contentType = mimeType
                ) { written, total, _ ->
                    if (total > 0L) {
                        onProgress((0.05f + 0.80f * (written.toFloat() / total.toFloat())).coerceIn(0.05f, 0.85f))
                    }
                }
                mediaUrl = uploadResult.getOrElse { err ->
                    return@withContext Result.failure(err)
                }
            } else {
                val bytes = contentResolver.openInputStream(mediaUri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("Could not read selected photo."))
                val maxImageBytes = 16 * 1024 * 1024
                if (bytes.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("Selected photo is empty."))
                }
                if (bytes.size > maxImageBytes) {
                    return@withContext Result.failure(IllegalStateException("Story photo must be 16 MB or smaller."))
                }
                onProgress(0.35f)
                mediaUrl = supabase.uploadBytesToStorage(
                    ownerUid = authorId,
                    folder = "stories",
                    bytes = bytes,
                    extension = ext,
                    contentType = mimeType
                ) ?: return@withContext Result.failure(IllegalStateException("Failed to upload story photo. Please try again."))
                onProgress(0.85f)
            }

            val nowMs = System.currentTimeMillis()
            val expiresMs = nowMs + StoryItem.STORY_TTL_MS
            val body = JSONObject().apply {
                put("author_id", authorId)
                put("media_url", mediaUrl)
                put("media_type", if (isVideo) StoryItem.TYPE_VIDEO else StoryItem.TYPE_IMAGE)
                put("caption", caption.trim().take(500))
                put("overlays_json", org.json.JSONArray(StoryTextOverlay.listToJsonString(overlays)))
                put("created_at", formatIsoUtc(nowMs))
                put("expires_at", formatIsoUtc(expiresMs))
            }
            val arr = supabase.restPost(table = "stories", body = body, returnRepresentation = true)
            onProgress(1f)
            val createdObj = arr.optJSONObject(0)
            val createdItem = createdObj?.let(::parseStory) ?: StoryItem(
                id = UUID.randomUUID().toString(),
                authorId = authorId,
                mediaUrl = mediaUrl,
                mediaType = if (isVideo) StoryItem.TYPE_VIDEO else StoryItem.TYPE_IMAGE,
                caption = caption.trim().take(500),
                overlays = overlays,
                createdAtMs = nowMs,
                expiresAtMs = expiresMs
            )
            Result.success(createdItem)
        } catch (e: Exception) {
            Log.e(STORY_TAG, "Story publish failed", e)
            Result.failure(e)
        } finally {
            runCatching { tempFile?.delete() }
        }
    }

    suspend fun deleteStory(story: StoryItem): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            supabase.restDelete(
                table = "stories",
                queryParams = listOf("id" to "eq.${story.id}")
            )
            runCatching {
                supabase.deleteStorageObjectByPublicUrl(story.mediaUrl)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseStory(obj: JSONObject): StoryItem? {
        val id = obj.optString("id", "").trim()
        val authorId = obj.optString("author_id", "").trim()
        val mediaUrl = obj.optString("media_url", "").trim()
        if (id.isEmpty() || authorId.isEmpty() || mediaUrl.isEmpty()) return null
        val mediaType = obj.optString("media_type", StoryItem.TYPE_IMAGE)
            .lowercase()
            .let { if (it == StoryItem.TYPE_VIDEO) StoryItem.TYPE_VIDEO else StoryItem.TYPE_IMAGE }
        val caption = obj.optString("caption", "")
        val overlaysRaw = if (obj.has("overlays_json") && !obj.isNull("overlays_json")) {
            obj.get("overlays_json")
        } else {
            null
        }
        val createdMs = AppTimestamp.parseIso(optNullableString(obj, "created_at"))?.toDate()?.time
            ?: System.currentTimeMillis()
        val expiresMs = AppTimestamp.parseIso(optNullableString(obj, "expires_at"))?.toDate()?.time
            ?: (createdMs + StoryItem.STORY_TTL_MS)
        return StoryItem(
            id = id,
            authorId = authorId,
            mediaUrl = mediaUrl,
            mediaType = mediaType,
            caption = caption,
            overlays = StoryTextOverlay.listFromAny(overlaysRaw),
            createdAtMs = createdMs,
            expiresAtMs = expiresMs
        )
    }

    private fun formatIsoUtc(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(millis))
    }
}
