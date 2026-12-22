package com.example.data.video

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.UChatAuthManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val VIDEO_TRANSFER_TAG = "VideoTransfer"
private const val PREFS_NAME = "uchat_video_transfers_v1"
private const val KEY_PENDING_DELETIONS = "pending_server_deletions"
private const val KEY_REMOTE_SIZES = "remote_video_sizes"
private const val KEY_GALLERY_SAVED = "gallery_saved_msg_ids"
private const val KEY_SEND_LOG_PREFIX = "video_send_log_v1_"
private const val KEY_PLAYER_AMBIENT = "player_ambient_mode"
private const val KEY_PLAYER_LOOP = "player_loop_video"
private const val KEY_PLAYER_STABLE_AUDIO = "player_stable_audio"

const val VIDEO_SERVER_RETENTION_MS = 60L * 60L * 1000L // Exact 1 hour after download
const val MAX_VIDEOS_PER_3_HOURS = 3
const val MAX_VIDEOS_PER_24_HOURS = 8
const val WINDOW_3_HOURS_MS = 3L * 60L * 60L * 1000L
const val WINDOW_24_HOURS_MS = 24L * 60L * 60L * 1000L

enum class TransferDirection { UPLOAD, DOWNLOAD }

data class VideoQuotaStatus(
    val allowed: Boolean,
    val remainingIn3Hours: Int,
    val remainingToday: Int,
    val retryAfterMs: Long = 0L,
    val errorMessage: String? = null
)

data class VideoTransferState(
    val messageId: String,
    val direction: TransferDirection,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Double,
    val isIndeterminate: Boolean = false,
    val phaseLabel: String? = null
) {
    val progress: Float
        get() = if (totalBytes > 0L) (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val percent: Int
        get() = (progress * 100f).toInt().coerceIn(0, 100)
}

data class PendingVideoDeletion(
    val messageId: String,
    val conversationId: String,
    val remoteUrl: String,
    val deleteAtMs: Long
)

/**
 * Coordinates live streaming video upload/download progress, cancellation, cached remote video sizes,
 * Gallery save tracking, rolling video send quotas (3 per 3h / 8 per 24h), player preferences,
 * and exact 1-hour post-download server deletion scheduling.
 */
object VideoTransferManager {
    private val _transfers = MutableStateFlow<Map<String, VideoTransferState>>(emptyMap())
    val transfers: StateFlow<Map<String, VideoTransferState>> = _transfers.asStateFlow()

    private val _remoteSizes = MutableStateFlow<Map<String, Long>>(emptyMap())
    val remoteSizes: StateFlow<Map<String, Long>> = _remoteSizes.asStateFlow()

    private val _serverExpiryMap = MutableStateFlow<Map<String, Long>>(emptyMap())
    val serverExpiryMap: StateFlow<Map<String, Long>> = _serverExpiryMap.asStateFlow()

    private val _ambientModeEnabled = MutableStateFlow(true)
    val ambientModeEnabled: StateFlow<Boolean> = _ambientModeEnabled.asStateFlow()

    private val _loopVideoEnabled = MutableStateFlow(false)
    val loopVideoEnabled: StateFlow<Boolean> = _loopVideoEnabled.asStateFlow()

    private val _stableAudioEnabled = MutableStateFlow(true)
    val stableAudioEnabled: StateFlow<Boolean> = _stableAudioEnabled.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val sizeFetchInFlight = ConcurrentHashMap.newKeySet<String>()
    private val sweepLock = java.util.concurrent.atomic.AtomicBoolean(false)
    private val pendingLock = Any()
    private val quotaLock = Any()

    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            runCatching {
                val rawSizes = prefs.getString(KEY_REMOTE_SIZES, null)
                if (!rawSizes.isNullOrBlank()) {
                    val obj = JSONObject(rawSizes)
                    val map = mutableMapOf<String, Long>()
                    obj.keys().forEach { k ->
                        val v = obj.optLong(k, 0L)
                        if (v > 0L) map[k] = v
                    }
                    _remoteSizes.value = map
                }
            }
            runCatching {
                val pending = loadPendingDeletions(context.applicationContext)
                _serverExpiryMap.value = pending.associate { it.messageId to it.deleteAtMs }
            }
            _ambientModeEnabled.value = prefs.getBoolean(KEY_PLAYER_AMBIENT, true)
            _loopVideoEnabled.value = prefs.getBoolean(KEY_PLAYER_LOOP, false)
            _stableAudioEnabled.value = prefs.getBoolean(KEY_PLAYER_STABLE_AUDIO, true)
            initialized = true
        }
    }

    fun setAmbientModeEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _ambientModeEnabled.value = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PLAYER_AMBIENT, enabled).apply()
    }

    fun setLoopVideoEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _loopVideoEnabled.value = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PLAYER_LOOP, enabled).apply()
    }

    fun setStableAudioEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        _stableAudioEnabled.value = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PLAYER_STABLE_AUDIO, enabled).apply()
    }

    fun checkVideoSendQuota(context: Context, userId: String, nowMs: Long = System.currentTimeMillis()): VideoQuotaStatus {
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)
        val entries = synchronized(quotaLock) {
            pruneAndLoadSendLog(appCtx, userId, nowMs)
        }
        val last24h = entries.sortedBy { it.second }
        val last3h = last24h.filter { nowMs - it.second < WINDOW_3_HOURS_MS }
        val rem3h = (MAX_VIDEOS_PER_3_HOURS - last3h.size).coerceAtLeast(0)
        val rem24h = (MAX_VIDEOS_PER_24_HOURS - last24h.size).coerceAtLeast(0)

        if (last24h.size >= MAX_VIDEOS_PER_24_HOURS) {
            val oldest = last24h.first().second
            val retryAfter = (WINDOW_24_HOURS_MS - (nowMs - oldest)).coerceAtLeast(60_000L)
            return VideoQuotaStatus(
                allowed = false,
                remainingIn3Hours = rem3h,
                remainingToday = 0,
                retryAfterMs = retryAfter,
                errorMessage = "Daily video limit reached (8 per 24 hours). Try again in ${formatWaitDuration(retryAfter)}."
            )
        }
        if (last3h.size >= MAX_VIDEOS_PER_3_HOURS) {
            val oldest3h = last3h.first().second
            val retryAfter = (WINDOW_3_HOURS_MS - (nowMs - oldest3h)).coerceAtLeast(60_000L)
            return VideoQuotaStatus(
                allowed = false,
                remainingIn3Hours = 0,
                remainingToday = rem24h,
                retryAfterMs = retryAfter,
                errorMessage = "Video limit reached (3 per 3 hours). Try again in ${formatWaitDuration(retryAfter)}."
            )
        }
        return VideoQuotaStatus(
            allowed = true,
            remainingIn3Hours = rem3h,
            remainingToday = rem24h
        )
    }

    fun recordVideoSendAttempt(
        context: Context,
        userId: String,
        messageId: String,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        if (userId.isBlank() || messageId.isBlank()) return
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)
        synchronized(quotaLock) {
            val entries = pruneAndLoadSendLog(appCtx, userId, timestampMs).toMutableList()
            if (entries.none { it.first == messageId }) {
                entries.add(messageId to timestampMs)
                saveSendLog(appCtx, userId, entries)
            }
        }
    }

    fun rollbackVideoSendAttempt(context: Context, userId: String, messageId: String) {
        if (userId.isBlank() || messageId.isBlank()) return
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)
        synchronized(quotaLock) {
            val entries = pruneAndLoadSendLog(appCtx, userId, System.currentTimeMillis())
            val filtered = entries.filterNot { it.first == messageId }
            if (filtered.size != entries.size) {
                saveSendLog(appCtx, userId, filtered)
            }
        }
    }

    fun formatWaitDuration(durationMs: Long): String {
        val totalMinutes = ((durationMs + 59_999L) / 60_000L).coerceAtLeast(1L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours > 0L && mins > 0L -> "${hours}h ${mins}m"
            hours > 0L -> "${hours}h"
            else -> "${mins}m"
        }
    }

    private fun quotaPrefsKey(userId: String): String {
        val safe = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "default" }
        return "$KEY_SEND_LOG_PREFIX$safe"
    }

    private fun pruneAndLoadSendLog(context: Context, userId: String, nowMs: Long): List<Pair<String, Long>> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = quotaPrefsKey(userId)
        val raw = prefs.getString(key, null) ?: return emptyList()
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val ts = obj.optLong("ts", 0L)
                    if (id.isNotBlank() && ts > 0L && nowMs - ts < WINDOW_24_HOURS_MS) {
                        add(id to ts)
                    }
                }
            }
        }.getOrDefault(emptyList())
        return parsed
    }

    private fun saveSendLog(context: Context, userId: String, entries: List<Pair<String, Long>>) {
        val arr = JSONArray()
        entries.forEach { (id, ts) ->
            arr.put(JSONObject().put("id", id).put("ts", ts))
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(quotaPrefsKey(userId), arr.toString())
            .apply()
    }

    fun registerJob(messageId: String, job: Job) {
        activeJobs[messageId] = job
    }

    fun clearJob(messageId: String) {
        activeJobs.remove(messageId)
    }

    fun cancelTransfer(messageId: String) {
        activeJobs.remove(messageId)?.cancel()
        clearTransfer(messageId)
    }

    fun updateTransfer(state: VideoTransferState) {
        _transfers.update { it + (state.messageId to state) }
    }

    fun clearTransfer(messageId: String) {
        _transfers.update { it - messageId }
        activeJobs.remove(messageId)
    }

    fun recordRemoteSize(context: Context, url: String, sizeBytes: Long) {
        if (url.isBlank() || sizeBytes <= 0L) return
        ensureInitialized(context)
        if (_remoteSizes.value[url] == sizeBytes) return
        _remoteSizes.update { current ->
            val trimmed = if (current.size > 200) {
                current.entries.drop(current.size - 180).associate { it.key to it.value }
            } else current
            trimmed + (url to sizeBytes)
        }
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val obj = JSONObject()
            _remoteSizes.value.forEach { (k, v) -> obj.put(k, v) }
            prefs.edit().putString(KEY_REMOTE_SIZES, obj.toString()).apply()
        }
    }

    fun getCachedRemoteSize(context: Context, url: String?): Long? {
        if (url.isNullOrBlank()) return null
        ensureInitialized(context)
        return _remoteSizes.value[url]
    }

    fun markSizeFetchStarted(url: String): Boolean = sizeFetchInFlight.add(url)
    fun markSizeFetchFinished(url: String) {
        sizeFetchInFlight.remove(url)
    }

    fun markSavedToGallery(context: Context, messageId: String, galleryUri: String? = null) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getStringSet(KEY_GALLERY_SAVED, emptySet())?.toMutableSet() ?: mutableSetOf()
            existing.add(messageId)
            val editor = prefs.edit().putStringSet(KEY_GALLERY_SAVED, existing)
            if (!galleryUri.isNullOrBlank()) {
                editor.putString("gallery_uri_$messageId", galleryUri)
            }
            editor.apply()
        }
    }

    fun getGalleryUri(context: Context, messageId: String): String? {
        return runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getString("gallery_uri_$messageId", null)?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun clearGalleryUri(context: Context, messageId: String) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getStringSet(KEY_GALLERY_SAVED, emptySet())?.toMutableSet() ?: mutableSetOf()
            existing.remove(messageId)
            prefs.edit()
                .remove("gallery_uri_$messageId")
                .putStringSet(KEY_GALLERY_SAVED, existing)
                .apply()
        }
    }

    fun isSavedToGallery(context: Context, messageId: String): Boolean {
        return runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getStringSet(KEY_GALLERY_SAVED, emptySet())?.contains(messageId) == true
        }.getOrDefault(false)
    }

    /**
     * Schedules exact 1-hour post-download removal from Cloudflare R2 & clearing media_url on Supabase.
     * Persisted in SharedPreferences + WorkManager so it fires reliably even after app process death.
     */
    fun scheduleServerDeletionInOneHour(
        context: Context,
        messageId: String,
        conversationId: String,
        remoteUrl: String,
        downloadedAtMs: Long = System.currentTimeMillis()
    ) {
        if (messageId.isBlank() || !remoteUrl.startsWith("http")) return
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)
        val deleteAtMs = downloadedAtMs + VIDEO_SERVER_RETENTION_MS

        synchronized(pendingLock) {
            val pending = loadPendingDeletions(appCtx).toMutableList()
            if (pending.none { it.messageId == messageId }) {
                pending.add(
                    PendingVideoDeletion(
                        messageId = messageId,
                        conversationId = conversationId,
                        remoteUrl = remoteUrl,
                        deleteAtMs = deleteAtMs
                    )
                )
                savePendingDeletions(appCtx, pending)
                _serverExpiryMap.update { it + (messageId to deleteAtMs) }
            }
        }

        val delayMs = (deleteAtMs - System.currentTimeMillis()).coerceAtLeast(1_000L)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<VideoServerCleanupWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .setInputData(
                workDataOf(
                    VideoServerCleanupWorker.KEY_MESSAGE_ID to messageId,
                    VideoServerCleanupWorker.KEY_CONVERSATION_ID to conversationId,
                    VideoServerCleanupWorker.KEY_REMOTE_URL to remoteUrl
                )
            )
            .build()

        runCatching {
            WorkManager.getInstance(appCtx).enqueueUniqueWork(
                "uchat_video_cleanup_$messageId",
                ExistingWorkPolicy.KEEP,
                workRequest
            )
        }.onFailure {
            Log.w(VIDEO_TRANSFER_TAG, "WorkManager schedule warning: ${it.message}")
        }
    }

    /**
     * Sweeps any downloaded videos whose exact 1-hour server retention window has elapsed
     * (backup in case OEM battery optimization delayed WorkManager).
     */
    suspend fun sweepDueServerDeletions(context: Context, supabase: SupabaseClient): List<String> {
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)
        if (!sweepLock.compareAndSet(false, true)) return emptyList()
        try {
            val nowMs = System.currentTimeMillis()
            val pending = synchronized(pendingLock) { loadPendingDeletions(appCtx) }
            if (pending.isEmpty()) return emptyList()

            val deletedIds = mutableListOf<String>()
            for (item in pending) {
                if (nowMs >= item.deleteAtMs) {
                    val ok = executeServerVideoDeletion(supabase, item.messageId, item.conversationId, item.remoteUrl)
                    if (ok) {
                        deletedIds.add(item.messageId)
                        runCatching {
                            WorkManager.getInstance(appCtx).cancelUniqueWork("uchat_video_cleanup_${item.messageId}")
                        }
                    }
                } else {
                    // Ensure WorkManager job stays queued for future expirations
                    val delayMs = (item.deleteAtMs - nowMs).coerceAtLeast(1_000L)
                    runCatching {
                        val workRequest = OneTimeWorkRequestBuilder<VideoServerCleanupWorker>()
                            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                            .setConstraints(
                                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                            )
                            .setInputData(
                                workDataOf(
                                    VideoServerCleanupWorker.KEY_MESSAGE_ID to item.messageId,
                                    VideoServerCleanupWorker.KEY_CONVERSATION_ID to item.conversationId,
                                    VideoServerCleanupWorker.KEY_REMOTE_URL to item.remoteUrl
                                )
                            )
                            .build()
                        WorkManager.getInstance(appCtx).enqueueUniqueWork(
                            "uchat_video_cleanup_${item.messageId}",
                            ExistingWorkPolicy.KEEP,
                            workRequest
                        )
                    }
                }
            }
            if (deletedIds.isNotEmpty()) {
                val deletedSet = deletedIds.toSet()
                synchronized(pendingLock) {
                    val latest = loadPendingDeletions(appCtx)
                    val remaining = latest.filterNot { it.messageId in deletedSet }
                    savePendingDeletions(appCtx, remaining)
                    _serverExpiryMap.value = remaining.associate { it.messageId to it.deleteAtMs }
                }
            }
            return deletedIds
        } finally {
            sweepLock.set(false)
        }
    }

    internal suspend fun executeServerVideoDeletion(
        supabase: SupabaseClient,
        messageId: String,
        conversationId: String,
        remoteUrl: String
    ): Boolean {
        return try {
            val storageDeleted = if (remoteUrl.startsWith("http")) {
                supabase.deleteStorageObjectByPublicUrl(remoteUrl)
            } else {
                true
            }
            if (storageDeleted && messageId.isNotBlank()) {
                runCatching {
                    val patch = JSONObject().apply {
                        put("media_url", JSONObject.NULL)
                    }
                    val params = buildList {
                        add("id" to "eq.$messageId")
                        if (conversationId.isNotBlank()) add("conversation_id" to "eq.$conversationId")
                    }
                    supabase.restPatch(
                        table = "messages",
                        queryParams = params,
                        body = patch,
                        returnRepresentation = false,
                        broadcast = true
                    )
                }
            }
            storageDeleted
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(VIDEO_TRANSFER_TAG, "Video server cleanup warning: ${e.message}")
            false
        }
    }

    internal fun removePendingDeletion(context: Context, messageId: String) {
        val appCtx = context.applicationContext
        synchronized(pendingLock) {
            val updated = loadPendingDeletions(appCtx).filterNot { it.messageId == messageId }
            savePendingDeletions(appCtx, updated)
            _serverExpiryMap.update { it - messageId }
        }
    }

    private fun loadPendingDeletions(context: Context): List<PendingVideoDeletion> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PENDING_DELETIONS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val msgId = obj.optString("messageId", "").trim()
                    val url = obj.optString("remoteUrl", "").trim()
                    val deleteAt = obj.optLong("deleteAtMs", 0L)
                    if (msgId.isNotBlank() && url.isNotBlank() && deleteAt > 0L) {
                        add(
                            PendingVideoDeletion(
                                messageId = msgId,
                                conversationId = obj.optString("conversationId", ""),
                                remoteUrl = url,
                                deleteAtMs = deleteAt
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun savePendingDeletions(context: Context, list: List<PendingVideoDeletion>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject()
                    .put("messageId", item.messageId)
                    .put("conversationId", item.conversationId)
                    .put("remoteUrl", item.remoteUrl)
                    .put("deleteAtMs", item.deleteAtMs)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_DELETIONS, arr.toString())
            .apply()
    }
}

/**
 * WorkManager worker executed exactly 1 hour after a recipient finishes downloading a video,
 * deleting the video object from Cloudflare R2 and clearing media_url on Supabase.
 */
class VideoServerCleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val messageId = inputData.getString(KEY_MESSAGE_ID).orEmpty()
        val conversationId = inputData.getString(KEY_CONVERSATION_ID).orEmpty()
        val remoteUrl = inputData.getString(KEY_REMOTE_URL).orEmpty()
        if (messageId.isBlank() || remoteUrl.isBlank()) {
            return Result.success()
        }
        val auth = UChatAuthManager(applicationContext)
        if (auth.currentSessionToken().isNullOrBlank()) {
            // Keep pending in SharedPrefs so next sign-in/launch sweeps it immediately
            return Result.retry()
        }
        val supabase = SupabaseClient(auth)
        val deleted = VideoTransferManager.executeServerVideoDeletion(
            supabase = supabase,
            messageId = messageId,
            conversationId = conversationId,
            remoteUrl = remoteUrl
        )
        return if (deleted) {
            VideoTransferManager.removePendingDeletion(applicationContext, messageId)
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        const val KEY_MESSAGE_ID = "message_id"
        const val KEY_CONVERSATION_ID = "conversation_id"
        const val KEY_REMOTE_URL = "remote_url"
    }
}
