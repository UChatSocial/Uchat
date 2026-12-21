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
const val VIDEO_SERVER_RETENTION_MS = 60L * 60L * 1000L // Exact 1 hour after download

enum class TransferDirection { UPLOAD, DOWNLOAD }

data class VideoTransferState(
    val messageId: String,
    val direction: TransferDirection,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Double,
    val isIndeterminate: Boolean = false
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
 * Gallery save tracking, and exact 1-hour post-download server deletion scheduling.
 */
object VideoTransferManager {
    private val _transfers = MutableStateFlow<Map<String, VideoTransferState>>(emptyMap())
    val transfers: StateFlow<Map<String, VideoTransferState>> = _transfers.asStateFlow()

    private val _remoteSizes = MutableStateFlow<Map<String, Long>>(emptyMap())
    val remoteSizes: StateFlow<Map<String, Long>> = _remoteSizes.asStateFlow()

    private val _serverExpiryMap = MutableStateFlow<Map<String, Long>>(emptyMap())
    val serverExpiryMap: StateFlow<Map<String, Long>> = _serverExpiryMap.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val sizeFetchInFlight = ConcurrentHashMap.newKeySet<String>()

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
            initialized = true
        }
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

    fun markSavedToGallery(context: Context, messageId: String) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getStringSet(KEY_GALLERY_SAVED, emptySet())?.toMutableSet() ?: mutableSetOf()
            existing.add(messageId)
            prefs.edit().putStringSet(KEY_GALLERY_SAVED, existing).apply()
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
    suspend fun sweepDueServerDeletions(context: Context, supabase: SupabaseClient) {
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)
        val nowMs = System.currentTimeMillis()
        val pending = loadPendingDeletions(appCtx)
        if (pending.isEmpty()) return

        val remaining = mutableListOf<PendingVideoDeletion>()
        for (item in pending) {
            if (nowMs >= item.deleteAtMs) {
                val ok = executeServerVideoDeletion(supabase, item.messageId, item.conversationId, item.remoteUrl)
                if (!ok) {
                    remaining.add(item)
                }
            } else {
                remaining.add(item)
            }
        }
        if (remaining.size != pending.size) {
            savePendingDeletions(appCtx, remaining)
            _serverExpiryMap.value = remaining.associate { it.messageId to it.deleteAtMs }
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
        val updated = loadPendingDeletions(appCtx).filterNot { it.messageId == messageId }
        savePendingDeletions(appCtx, updated)
        _serverExpiryMap.update { it - messageId }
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
