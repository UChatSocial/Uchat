package com.example.service

import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.example.data.cache.LocalChatCache
import com.example.data.model.AppTimestamp
import com.example.data.model.CallRecord
import com.example.data.model.UserProfile
import com.example.data.security.E2eeCryptoManager
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseConfig
import com.example.data.supabase.UChatAuthManager
import com.example.media.CallAudioController
import com.example.media.NotificationHelper
import com.example.ui.components.stripRichFormatting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

private const val SVC_TAG = "UChatRealtimeSvc"

/**
 * Tracks whether the UChat UI is currently foregrounded and which conversation is open
 * so background notifications never duplicate while the user is actively reading that chat.
 */
object UChatAppVisibility {
    @Volatile
    var isForeground: Boolean = false

    @Volatile
    var activeConversationId: String? = null

    @Volatile
    var activeCallId: String? = null
}

/**
 * Persistent remoteMessaging foreground service that keeps UChat connected over
 * Supabase Realtime so incoming voice and video calls wake even a closed screen and
 * ongoing calls display a green status-bar call pill and chronometer card.
 */
class UChatRealtimeService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var authManager: UChatAuthManager
    private lateinit var supabase: SupabaseClient
    private lateinit var localCache: LocalChatCache

    private var monitorJob: Job? = null
    private var realtimeCollectorJob: Job? = null
    private var callWakeLock: PowerManager.WakeLock? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val activeNotifiedCallIds = ConcurrentHashMap.newKeySet<String>()
    private val ringStartedAtElapsedMs = ConcurrentHashMap<String, Long>()
    private val ringTimeoutJobs = ConcurrentHashMap<String, Job>()
    private val notifiedMessageIds = LinkedHashSet<String>()
    private val convMetaCache = ConcurrentHashMap<String, ConvMeta>()
    private val mutedConvIds = ConcurrentHashMap.newKeySet<String>()
    private val profileReadOnlyCache = ConcurrentHashMap<String, Boolean>()
    private val peerPublicKeyCache = ConcurrentHashMap<String, String>()

    @Volatile
    private var baselineInitialized = false

    @Volatile
    private var lastMessagePollIso: String = nowIso(System.currentTimeMillis())

    @Volatile
    private var lastMetaRefreshMs: Long = 0L

    @Volatile
    private var explicitlyStopped: Boolean = false

    @Volatile
    private var ongoingCallState: OngoingCallSpec? = null

    private data class OngoingCallSpec(
        val callId: String,
        val peerName: String,
        val callType: String = "audio",
        val isConnected: Boolean,
        val connectedSinceMs: Long
    )

    private data class ConvMeta(
        val id: String,
        val kind: String,
        val title: String,
        val memberUids: List<String>,
        val peerUid: String?,
        val peerName: String,
        val isService: Boolean
    )

    override fun onCreate() {
        super.onCreate()
        authManager = UChatAuthManager(applicationContext)
        supabase = SupabaseClient(authManager)
        localCache = LocalChatCache(applicationContext)
        registerNetworkMonitor()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                explicitlyStopped = true
                ongoingCallState = null
                UChatCallWatchdogJobService.cancelWatchdog(applicationContext)
                releaseCallWakeLock()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_ONGOING_CALL -> {
                val callId = intent.getStringExtra(NotificationHelper.EXTRA_CALL_ID).orEmpty()
                val peerName = intent.getStringExtra(EXTRA_PEER_NAME).orEmpty()
                val callType = intent.getStringExtra(EXTRA_CALL_TYPE).orEmpty().ifBlank { "audio" }
                val isConnected = intent.getBooleanExtra(EXTRA_IS_CONNECTED, false)
                val connectedSinceMs = intent.getLongExtra(EXTRA_CONNECTED_SINCE_MS, System.currentTimeMillis())
                if (callId.isNotBlank()) {
                    clearRingTracking(callId)
                    val spec = OngoingCallSpec(
                        callId = callId,
                        peerName = peerName,
                        callType = callType,
                        isConnected = isConnected,
                        connectedSinceMs = connectedSinceMs
                    )
                    ongoingCallState = spec
                    acquireCallWakeLock()
                    promoteWithForegroundNotification(
                        NotificationHelper.buildOngoingCallNotification(
                            context = this,
                            callId = spec.callId,
                            peerName = spec.peerName,
                            callType = spec.callType,
                            isConnected = spec.isConnected,
                            connectedSinceMs = spec.connectedSinceMs
                        )
                    )
                }
                ensureMonitoring()
                return START_STICKY
            }
            ACTION_STOP_ONGOING_CALL -> {
                ongoingCallState = null
                syncCallWakeLock()
                promoteWithForegroundNotification(
                    NotificationHelper.buildBackgroundServiceNotification(this)
                )
                ensureMonitoring()
                return START_STICKY
            }
            ACTION_DECLINE_CALL -> {
                val callId = intent.getStringExtra(NotificationHelper.EXTRA_CALL_ID).orEmpty()
                if (callId.isNotBlank()) {
                    handleDeclineFromNotification(callId)
                }
                return START_STICKY
            }
            ACTION_END_CALL -> {
                val callId = intent.getStringExtra(NotificationHelper.EXTRA_CALL_ID).orEmpty()
                if (callId.isNotBlank()) {
                    handleEndCallFromNotification(callId)
                }
                return START_STICKY
            }
            ACTION_MARK_AS_READ -> {
                val convId = intent.getStringExtra(NotificationHelper.EXTRA_CONVERSATION_ID).orEmpty()
                if (convId.isNotBlank()) {
                    handleMarkAsReadFromNotification(convId)
                }
                return START_STICKY
            }
            ACTION_INLINE_REPLY -> {
                val convId = intent.getStringExtra(NotificationHelper.EXTRA_CONVERSATION_ID).orEmpty()
                val replyText = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(NotificationHelper.KEY_TEXT_REPLY)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
                if (convId.isNotBlank() && replyText.isNotBlank()) {
                    handleInlineReplyFromNotification(convId, replyText)
                }
                return START_STICKY
            }
        }

        if (!SupabaseConfig.isConfigured) {
            stopSelf()
            return START_NOT_STICKY
        }

        explicitlyStopped = false
        // Must promote to foreground immediately (<5s after startForegroundService),
        // using ongoing call CallStyle notification if an active call is in progress.
        startForegroundCompat()
        UChatCallWatchdogJobService.scheduleWatchdog(applicationContext)
        ensureMonitoring()
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val activeSpec = ongoingCallState
        val notif = if (activeSpec != null) {
            NotificationHelper.buildOngoingCallNotification(
                context = this,
                callId = activeSpec.callId,
                peerName = activeSpec.peerName,
                callType = activeSpec.callType,
                isConnected = activeSpec.isConnected,
                connectedSinceMs = activeSpec.connectedSinceMs
            )
        } else {
            NotificationHelper.buildBackgroundServiceNotification(this)
        }
        promoteWithForegroundNotification(notif)
    }

    private fun promoteWithForegroundNotification(notif: Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NotificationHelper.ID_SERVICE,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
                )
            } else {
                startForeground(NotificationHelper.ID_SERVICE, notif)
            }
        }.onFailure { e ->
            Log.w(SVC_TAG, "Unable to promote foreground service: ${e.message}")
        }
    }

    private fun stopForegroundCompat() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
    }

    private fun registerNetworkMonitor() {
        if (networkCallback != null) return
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                serviceScope.launch {
                    runCatching {
                        supabase.reconnectRealtimeNow()
                        val myUid = authManager.currentUserId()
                        if (!myUid.isNullOrBlank()) {
                            pollIncomingCalls(myUid)
                            pollIncomingMessages(myUid)
                        }
                    }
                }
            }
        }
        runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, cb)
            networkCallback = cb
        }
    }

    private fun unregisterNetworkMonitor() {
        val cb = networkCallback ?: return
        networkCallback = null
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
    }

    private fun ensureMonitoring() {
        if (monitorJob?.isActive == true) return
        supabase.ensureRealtimeConnected()

        // React instantaneously to Realtime WebSocket broadcasts & postgres_changes even with screen off
        realtimeCollectorJob?.cancel()
        realtimeCollectorJob = serviceScope.launch {
            supabase.tableChanges.collect { table ->
                val myUid = authManager.currentUserId() ?: return@collect
                if (table == "calls" || table == "*") {
                    runCatching { pollIncomingCalls(myUid) }
                }
                if (table == "messages" || table == "conversations" || table == "*") {
                    runCatching { pollIncomingMessages(myUid) }
                }
            }
        }

        monitorJob = serviceScope.launch {
            // Wait for DataStore session hydration on fresh-process restarts (e.g. after app closed/swiped)
            runCatching { authManager.initializing.first { !it } }
            val hydratedUid = authManager.currentUserId()
            if (hydratedUid.isNullOrBlank()) {
                explicitlyStopped = true
                stopForegroundCompat()
                stopSelf()
                return@launch
            }

            while (isActive) {
                val myUid = authManager.currentUserId()
                if (myUid.isNullOrBlank() || !SupabaseConfig.isConfigured) {
                    delay(4_000L)
                    continue
                }
                supabase.ensureRealtimeConnected()
                runCatching {
                    pollIncomingCalls(myUid)
                    pollIncomingMessages(myUid)
                    syncCallWakeLock()
                }.onFailure { e ->
                    Log.w(SVC_TAG, "Realtime sync poll issue: ${e.message}")
                }
                val activeCallNow = activeNotifiedCallIds.isNotEmpty() ||
                    ongoingCallState != null ||
                    UChatAppVisibility.activeCallId != null
                val nextDelayMs = when {
                    activeCallNow -> 2_500L
                    !supabase.isRealtimeConnected -> if (UChatAppVisibility.isForeground) 5_000L else 10_000L
                    else -> if (UChatAppVisibility.isForeground) 25_000L else 35_000L
                }
                delay(nextDelayMs)
            }
        }
    }

    private fun syncCallWakeLock() {
        val needsKeepAlive = activeNotifiedCallIds.isNotEmpty() ||
            ongoingCallState != null ||
            !UChatAppVisibility.activeCallId.isNullOrBlank()
        if (needsKeepAlive) {
            acquireCallWakeLock()
        } else {
            releaseCallWakeLock()
        }
    }

    @Synchronized
    private fun acquireCallWakeLock() {
        val current = callWakeLock
        if (current != null && current.isHeld) return
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            callWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "UChat::ActiveCallKeepAlive").apply {
                setReferenceCounted(false)
                // Safety cap of 2 hours per call session; released immediately when call ends
                acquire(2 * 60 * 60 * 1000L)
            }
        }
    }

    @Synchronized
    private fun releaseCallWakeLock() {
        runCatching {
            val current = callWakeLock
            if (current != null && current.isHeld) {
                current.release()
            }
            callWakeLock = null
        }
    }

    private fun clearRingTracking(callId: String) {
        ringStartedAtElapsedMs.remove(callId)
        ringTimeoutJobs.remove(callId)?.cancel()
    }

    private fun handleIncomingRingTimeout(callId: String) {
        clearRingTracking(callId)
        // Never disconnect a call that has already been answered/promoted to ongoing
        if (ongoingCallState?.callId == callId) return
        activeNotifiedCallIds.remove(callId)
        NotificationHelper.cancelCallNotification(applicationContext, callId)
        if (ongoingCallState == null && (UChatAppVisibility.activeCallId == null || UChatAppVisibility.activeCallId == callId)) {
            CallAudioController.stopAllTones()
        }
        syncCallWakeLock()
        serviceScope.launch {
            runCatching {
                val now = nowIso(System.currentTimeMillis())
                supabase.restPatch(
                    table = "calls",
                    queryParams = listOf("id" to "eq.$callId", "status" to "eq.ringing"),
                    body = JSONObject().apply {
                        put("status", "missed")
                        put("duration_sec", 0L)
                        put("sdp_offer", JSONObject.NULL)
                        put("sdp_answer", JSONObject.NULL)
                        put("updated_at", now)
                    },
                    returnRepresentation = false
                )
                supabase.notifyLocalChange("calls")
            }
        }
    }

    private suspend fun pollIncomingCalls(myUid: String) {
        val settings = localCache.getSettings(myUid)
        val rows = supabase.restGet(
            table = "calls",
            queryParams = listOf(
                "select" to "id,caller_id,caller_name,caller_username,callee_id,call_type,status,created_at",
                "callee_id" to "eq.$myUid",
                "status" to "eq.ringing",
                "order" to "created_at.desc",
                "limit" to "5"
            )
        )
        val nowMs = System.currentTimeMillis()
        val elapsedNowMs = SystemClock.elapsedRealtime()
        val liveRingingIds = HashSet<String>()

        for (i in 0 until rows.length()) {
            val obj = rows.getJSONObject(i)
            val callId = obj.optString("id", "")
            if (callId.isBlank()) continue
            val createdMs = AppTimestamp.parseIso(obj.optString("created_at", ""))?.epochMillis ?: nowMs
            // Ignore ancient stale ringing rows from crashed sessions
            if (abs(nowMs - createdMs) > CallRecord.STALE_RINGING_CUTOFF_MS) continue

            val alreadyInOngoingCall = ongoingCallState?.callId == callId
            if (alreadyInOngoingCall) {
                clearRingTracking(callId)
                liveRingingIds.add(callId)
                continue
            }

            // If user is already busy in ANOTHER active call, immediately signal busy to the second caller
            val currentBusyCallId = ongoingCallState?.callId ?: UChatAppVisibility.activeCallId
            if (!currentBusyCallId.isNullOrBlank() && currentBusyCallId != callId) {
                clearRingTracking(callId)
                NotificationHelper.cancelCallNotification(applicationContext, callId)
                serviceScope.launch {
                    runCatching {
                        val now = nowIso(System.currentTimeMillis())
                        val busyBody = JSONObject().apply {
                            put("status", "busy")
                            put("sdp_answer", CallRecord.BUSY_SIGNAL_MARKER)
                            put("duration_sec", 0L)
                            put("updated_at", now)
                        }
                        try {
                            supabase.restPatch(
                                table = "calls",
                                queryParams = listOf("id" to "eq.$callId", "status" to "eq.ringing"),
                                body = busyBody
                            )
                        } catch (_: Exception) {
                            val fallbackBody = JSONObject().apply {
                                put("status", "rejected")
                                put("sdp_answer", CallRecord.BUSY_SIGNAL_MARKER)
                                put("duration_sec", 0L)
                                put("updated_at", now)
                            }
                            supabase.restPatch(
                                table = "calls",
                                queryParams = listOf("id" to "eq.$callId", "status" to "eq.ringing"),
                                body = fallbackBody
                            )
                        }
                        supabase.notifyLocalChange("calls")
                    }
                }
                continue
            }

            ringStartedAtElapsedMs.putIfAbsent(callId, elapsedNowMs)
            val localRingAgeMs = elapsedNowMs - (ringStartedAtElapsedMs[callId] ?: elapsedNowMs)
            val serverAgeMs = nowMs - createdMs
            val timedOutLocally = localRingAgeMs >= CallRecord.RING_TIMEOUT_MS
            val timedOutByServer = serverAgeMs in CallRecord.RING_TIMEOUT_MS..CallRecord.STALE_RINGING_CUTOFF_MS

            if (timedOutLocally || timedOutByServer) {
                handleIncomingRingTimeout(callId)
                continue
            }

            liveRingingIds.add(callId)
            val shouldAlert = settings?.callNotif != false

            if (shouldAlert && activeNotifiedCallIds.add(callId)) {
                val callerName = obj.optString("caller_name", "").ifBlank { "UChat User" }
                val callerUsername = obj.optString("caller_username", "")
                val callType = obj.optString("call_type", "audio")
                val soundEnabled = settings?.soundEnabled != false
                val ringtoneUri = settings?.ringtoneUri.orEmpty()

                val remainingMs = if (serverAgeMs in 0L until CallRecord.RING_TIMEOUT_MS) {
                    (CallRecord.RING_TIMEOUT_MS - serverAgeMs).coerceAtLeast(1_000L)
                } else {
                    (CallRecord.RING_TIMEOUT_MS - localRingAgeMs).coerceAtLeast(1_000L)
                }
                val timeoutJob = serviceScope.launch {
                    delay(remainingMs)
                    handleIncomingRingTimeout(callId)
                }
                ringTimeoutJobs.put(callId, timeoutJob)?.cancel()

                acquireCallWakeLock()
                wakeScreenForIncomingCall()
                // Always post the status-bar incoming call banner (Answer / Decline) so the user can
                // pick or reject the call from the status bar even if the app was swiped away or screen is off.
                NotificationHelper.notifyIncomingCall(
                    context = applicationContext,
                    callId = callId,
                    callerName = callerName,
                    callerUsername = callerUsername,
                    callType = callType,
                    soundEnabled = soundEnabled
                )
                val uiAlreadyRingingSameCall = UChatAppVisibility.isForeground &&
                    isScreenInteractive() &&
                    UChatAppVisibility.activeCallId == callId
                if (soundEnabled && !uiAlreadyRingingSameCall) {
                    CallAudioController.startIncomingRingtone(
                        context = applicationContext,
                        callId = callId,
                        customRingtoneUri = ringtoneUri
                    )
                }
            }
        }

        // Cancel notifications, timers & ringtone for calls that were answered, missed, or cancelled
        val endedIds = activeNotifiedCallIds.filter { it !in liveRingingIds }
        endedIds.forEach { oldId ->
            activeNotifiedCallIds.remove(oldId)
            clearRingTracking(oldId)
            NotificationHelper.cancelCallNotification(applicationContext, oldId)
            if (ongoingCallState == null && UChatAppVisibility.activeCallId == null) {
                CallAudioController.stopAllTones()
            }
        }
    }

    private suspend fun refreshConversationMetadataIfNeeded(myUid: String, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastMetaRefreshMs < 300_000L && convMetaCache.isNotEmpty()) return
        lastMetaRefreshMs = now

        runCatching {
            val convRows = supabase.restGet(
                table = "conversations",
                queryParams = listOf(
                    "select" to "id,kind,title,member_uids,member_names",
                    "member_uids" to "cs.{\"$myUid\"}",
                    "order" to "last_message_at.desc",
                    "limit" to "60"
                )
            )
            for (i in 0 until convRows.length()) {
                val obj = convRows.getJSONObject(i)
                val convId = obj.optString("id", "")
                if (convId.isBlank()) continue
                val kind = obj.optString("kind", "direct")
                val members = jsonArrayToList(obj.optJSONArray("member_uids"))
                val peerUid = if (kind == "direct") members.firstOrNull { it != myUid } else null
                val namesObj = obj.optJSONObject("member_names")
                val peerName = when {
                    peerUid == UserProfile.SERVICE_NOTIFICATION_UID -> "Service Notification"
                    !peerUid.isNullOrBlank() -> namesObj?.optString(peerUid, "").orEmpty().ifBlank { "UChat User" }
                    else -> obj.optString("title", "Group Chat")
                }
                val title = if (kind == "group") obj.optString("title", "Group Chat") else peerName
                convMetaCache[convId] = ConvMeta(
                    id = convId,
                    kind = kind,
                    title = title,
                    memberUids = members,
                    peerUid = peerUid,
                    peerName = peerName,
                    isService = peerUid == UserProfile.SERVICE_NOTIFICATION_UID
                )
            }
        }

        runCatching {
            val prefRows = supabase.restGet(
                table = "chat_prefs",
                queryParams = listOf(
                    "select" to "conversation_id,muted",
                    "owner_id" to "eq.$myUid"
                )
            )
            mutedConvIds.clear()
            for (i in 0 until prefRows.length()) {
                val p = prefRows.getJSONObject(i)
                val cid = p.optString("conversation_id", "")
                if (cid.isNotBlank() && p.optBoolean("muted", false)) {
                    mutedConvIds.add(cid)
                }
            }
        }
    }

    private suspend fun isPeerReadOnly(peerUid: String?): Boolean {
        if (peerUid.isNullOrBlank()) return false
        if (peerUid == UserProfile.SERVICE_NOTIFICATION_UID) return true
        profileReadOnlyCache[peerUid]?.let { return it }
        val readOnly = runCatching {
            val rows = supabase.restGet(
                table = "profiles",
                queryParams = listOf(
                    "select" to "id,username,username_lower,is_service_account,is_admin,is_affiliate,no_one_can_reply",
                    "id" to "eq.$peerUid",
                    "limit" to "1"
                )
            )
            if (rows.length() > 0) {
                val p = rows.getJSONObject(0)
                val uname = p.optString("username_lower", p.optString("username", "")).trim().removePrefix("@")
                p.optBoolean("is_service_account", false) ||
                    p.optBoolean("is_admin", false) ||
                    p.optBoolean("is_affiliate", false) ||
                    p.optBoolean("no_one_can_reply", false) ||
                    uname.equals("uchat", ignoreCase = true)
            } else {
                false
            }
        }.getOrDefault(false)
        profileReadOnlyCache[peerUid] = readOnly
        return readOnly
    }

    private suspend fun resolveNotificationE2eeKey(
        myUid: String,
        conversationId: String,
        peerUid: String?,
        isGroup: Boolean,
        isService: Boolean
    ): E2eeCryptoManager.DerivedConversationKey? {
        if (isGroup || isService) return null
        if (!conversationId.startsWith("direct_")) return null
        val targetPeer = peerUid?.takeIf { it.isNotBlank() && it != myUid } ?: return null
        if (targetPeer == UserProfile.SERVICE_NOTIFICATION_UID) return null

        // Make sure local identity key is ready even when woken in background
        E2eeCryptoManager.init(applicationContext)

        val cachedPub = peerPublicKeyCache[targetPeer]?.takeIf { it.isNotBlank() }
        val peerPub = cachedPub ?: runCatching {
            val rows = supabase.restGet(
                table = "profiles",
                queryParams = listOf(
                    "select" to "e2ee_public_key",
                    "id" to "eq.$targetPeer",
                    "limit" to "1"
                )
            )
            if (rows.length() > 0) {
                val raw = rows.getJSONObject(0).optString("e2ee_public_key", "").trim()
                if (raw.isNotBlank() && raw != "null") {
                    peerPublicKeyCache[targetPeer] = raw
                    raw
                } else {
                    null
                }
            } else {
                null
            }
        }.getOrNull()

        return E2eeCryptoManager.deriveDirectKeyBundle(
            myUid = myUid,
            peerUid = targetPeer,
            conversationId = conversationId,
            peerPublicKeyBase64 = peerPub
        )
    }

    private suspend fun pollIncomingMessages(myUid: String) {
        val settings = localCache.getSettings(myUid)
        if (settings?.msgNotif == false && settings.groupNotif == false) return

        // First pass: capture baseline timestamp so existing history never floods notifications on launch,
        // while still allowing brand-new Service Notification alerts (last 15s) to notify cleanly.
        if (!baselineInitialized) {
            refreshConversationMetadataIfNeeded(myUid, force = true)
            val latest = runCatching {
                supabase.restGet(
                    table = "messages",
                    queryParams = listOf(
                        "select" to "id,sender_id,created_at",
                        "member_uids" to "cs.{\"$myUid\"}",
                        "sender_id" to "neq.$myUid",
                        "order" to "created_at.desc",
                        "limit" to "15"
                    )
                )
            }.getOrNull()
            val nowMs = System.currentTimeMillis()
            if (latest != null && latest.length() > 0) {
                var baselineIso: String? = null
                synchronized(notifiedMessageIds) {
                    for (i in 0 until latest.length()) {
                        val row = latest.getJSONObject(i)
                        val id = row.optString("id", "")
                        val senderId = row.optString("sender_id", "")
                        val createdIso = row.optString("created_at", "")
                        val msgMs = AppTimestamp.parseIso(createdIso)?.epochMillis ?: 0L
                        val isFreshServiceAlert = senderId == UserProfile.SERVICE_NOTIFICATION_UID &&
                            (nowMs - msgMs) in -10_000L..15_000L
                        if (!isFreshServiceAlert) {
                            if (baselineIso == null && createdIso.isNotBlank()) {
                                baselineIso = createdIso
                            }
                            if (id.isNotBlank()) notifiedMessageIds.add(id)
                        }
                    }
                }
                lastMessagePollIso = baselineIso ?: nowIso(nowMs - 20_000L)
            } else {
                lastMessagePollIso = nowIso(nowMs - 5_000L)
            }
            baselineInitialized = true
            return
        }

        refreshConversationMetadataIfNeeded(myUid, force = false)

        val rows = supabase.restGet(
            table = "messages",
            queryParams = listOf(
                "select" to "id,conversation_id,sender_id,sender_name,message_type,text,read_by,deleted,created_at",
                "member_uids" to "cs.{\"$myUid\"}",
                "sender_id" to "neq.$myUid",
                "deleted" to "eq.false",
                "created_at" to "gt.$lastMessagePollIso",
                "order" to "created_at.asc",
                "limit" to "30"
            )
        )
        if (rows.length() == 0) return

        val soundEnabled = settings?.soundEnabled != false
        var newestSeenIso = lastMessagePollIso

        for (i in 0 until rows.length()) {
            val obj = rows.getJSONObject(i)
            val msgId = obj.optString("id", "")
            val convId = obj.optString("conversation_id", "")
            val createdIso = obj.optString("created_at", "")
            if (createdIso.isNotBlank() && createdIso > newestSeenIso) {
                newestSeenIso = createdIso
            }
            if (msgId.isBlank() || convId.isBlank()) continue

            val alreadySeen = synchronized(notifiedMessageIds) {
                if (msgId in notifiedMessageIds) {
                    true
                } else {
                    notifiedMessageIds.add(msgId)
                    while (notifiedMessageIds.size > 300) {
                        val first = notifiedMessageIds.iterator().next()
                        notifiedMessageIds.remove(first)
                    }
                    false
                }
            }
            if (alreadySeen) continue

            // Skip messages already read by me (e.g., read on UChat Web)
            val readBy = jsonArrayToList(obj.optJSONArray("read_by"))
            if (myUid in readBy) continue

            // Skip muted conversations
            if (convId in mutedConvIds) continue

            // Skip if user is actively looking at this exact conversation with screen on
            if (UChatAppVisibility.isForeground &&
                isScreenInteractive() &&
                UChatAppVisibility.activeConversationId == convId
            ) {
                continue
            }

            // Refresh metadata if this is a brand-new conversation not in cache yet
            if (!convMetaCache.containsKey(convId)) {
                refreshConversationMetadataIfNeeded(myUid, force = true)
            }
            val meta = convMetaCache[convId]
            val isGroup = meta?.kind == "group"
            val senderId = obj.optString("sender_id", "")
            val isServiceSender = senderId == UserProfile.SERVICE_NOTIFICATION_UID || meta?.isService == true
            val senderName = when {
                isServiceSender -> "Service Notification"
                else -> obj.optString("sender_name", "").ifBlank { meta?.peerName ?: "UChat" }
            }
            val msgType = obj.optString("message_type", "text")
            val rawText = obj.optString("text", "").trim()
            val peerUidForCrypto = meta?.peerUid?.takeIf { it.isNotBlank() && it != myUid }
                ?: senderId.takeIf { it.isNotBlank() && it != myUid }
            val decryptedRaw = if (E2eeCryptoManager.isEncryptedText(rawText)) {
                val keyBundle = resolveNotificationE2eeKey(
                    myUid = myUid,
                    conversationId = convId,
                    peerUid = peerUidForCrypto,
                    isGroup = isGroup,
                    isService = isServiceSender
                )
                val firstTry = keyBundle?.let { E2eeCryptoManager.decryptText(rawText, it) }
                if (firstTry != null) {
                    firstTry
                } else if (!peerUidForCrypto.isNullOrBlank()) {
                    // Peer may have rotated/published key recently — refresh once
                    peerPublicKeyCache.remove(peerUidForCrypto)
                    val refreshedBundle = resolveNotificationE2eeKey(
                        myUid = myUid,
                        conversationId = convId,
                        peerUid = peerUidForCrypto,
                        isGroup = isGroup,
                        isService = isServiceSender
                    )
                    refreshedBundle?.let { E2eeCryptoManager.decryptText(rawText, it) } ?: ""
                } else {
                    ""
                }
            } else {
                rawText
            }
            val cleanText = stripRichFormatting(decryptedRaw).trim()
            val preview = when {
                cleanText.isNotBlank() && !E2eeCryptoManager.isEncryptedText(cleanText) -> cleanText
                msgType == "image" -> "📷 Photo"
                msgType == "voice" -> "🎤 Voice message"
                msgType == "audio" -> "🎵 Audio"
                msgType == "video" -> "🎬 Video"
                msgType == "document" -> "📄 Document"
                msgType == "sticker" || msgType == "klipy_sticker" -> "🎨 Sticker"
                msgType == "gif" -> "🎞️ GIF"
                msgType == "animated_emoji" -> "✨ Emoji"
                msgType == "location" -> "📍 Shared location"
                msgType == "contact" -> "👤 Shared contact"
                else -> "New message"
            }
            if (isGroup && settings?.groupNotif == false) continue
            if (!isGroup && settings?.msgNotif == false) continue
            val msgMs = AppTimestamp.parseIso(createdIso)?.epochMillis ?: System.currentTimeMillis()
            val allowReply = if (isGroup) {
                true
            } else {
                !isServiceSender && !isPeerReadOnly(meta?.peerUid ?: senderId)
            }

            NotificationHelper.notifyIncomingMessage(
                context = applicationContext,
                conversationId = convId,
                senderName = senderName,
                messageText = preview,
                isGroup = isGroup,
                conversationTitle = meta?.title,
                soundEnabled = soundEnabled,
                messageId = msgId,
                timestampMs = msgMs,
                allowReply = allowReply
            )
        }

        lastMessagePollIso = newestSeenIso
    }

    private fun handleDeclineFromNotification(callId: String) {
        activeNotifiedCallIds.remove(callId)
        clearRingTracking(callId)
        NotificationHelper.cancelCallNotification(applicationContext, callId)
        CallAudioController.stopAllTones()
        syncCallWakeLock()
        serviceScope.launch {
            runCatching {
                val now = nowIso(System.currentTimeMillis())
                supabase.restPatch(
                    table = "calls",
                    queryParams = listOf("id" to "eq.$callId"),
                    body = JSONObject().apply {
                        put("status", "rejected")
                        put("updated_at", now)
                    }
                )
                supabase.notifyLocalChange("calls")
            }
        }
    }

    private fun handleEndCallFromNotification(callId: String) {
        activeNotifiedCallIds.remove(callId)
        clearRingTracking(callId)
        ongoingCallState = null
        NotificationHelper.cancelCallNotification(applicationContext, callId)
        NotificationHelper.cancelOngoingCallNotification(applicationContext)
        promoteWithForegroundNotification(
            NotificationHelper.buildBackgroundServiceNotification(this)
        )
        CallAudioController.stopAllTones()
        CallAudioController.resetAudioRouting(applicationContext)
        releaseCallWakeLock()
        serviceScope.launch {
            runCatching {
                val now = nowIso(System.currentTimeMillis())
                supabase.restPatch(
                    table = "calls",
                    queryParams = listOf("id" to "eq.$callId"),
                    body = JSONObject().apply {
                        put("status", "ended")
                        put("updated_at", now)
                    }
                )
                supabase.notifyLocalChange("calls")
            }
        }
    }

    private fun handleMarkAsReadFromNotification(conversationId: String) {
        NotificationHelper.clearConversationNotification(applicationContext, conversationId)
        serviceScope.launch {
            val myUid = authManager.currentUserId() ?: return@launch
            markConversationReadInSupabase(myUid, conversationId)
        }
    }

    private fun handleInlineReplyFromNotification(conversationId: String, replyText: String) {
        serviceScope.launch {
            val session = authManager.session.value
            val myUid = session?.userId?.takeIf { it.isNotBlank() } ?: authManager.currentUserId() ?: return@launch
            val senderName = session?.displayName?.ifBlank { session.username }
                ?.ifBlank { "UChat User" } ?: "UChat User"
            val cleanText = replyText.trim().take(4000)
            if (cleanText.isBlank()) return@launch

            runCatching {
                // Ensure we have the conversation member_uids
                var meta = convMetaCache[conversationId]
                if (meta == null) {
                    refreshConversationMetadataIfNeeded(myUid, force = true)
                    meta = convMetaCache[conversationId]
                }
                val members = meta?.memberUids?.takeIf { it.isNotEmpty() } ?: run {
                    val convRows = supabase.restGet(
                        table = "conversations",
                        queryParams = listOf("id" to "eq.$conversationId", "limit" to "1")
                    )
                    if (convRows.length() > 0) {
                        jsonArrayToList(convRows.getJSONObject(0).optJSONArray("member_uids"))
                    } else {
                        listOf(myUid)
                    }
                }

                val isGroupConv = meta?.kind == "group" || !conversationId.startsWith("direct_")
                val peerUidForReply = meta?.peerUid?.takeIf { it.isNotBlank() && it != myUid }
                    ?: members.firstOrNull { it != myUid }
                val replyKey = resolveNotificationE2eeKey(
                    myUid = myUid,
                    conversationId = conversationId,
                    peerUid = peerUidForReply,
                    isGroup = isGroupConv,
                    isService = meta?.isService == true
                )
                val outgoingText = if (replyKey != null) {
                    E2eeCryptoManager.encryptText(cleanText, replyKey)
                } else {
                    cleanText
                }
                val outgoingPreview = if (replyKey != null) {
                    E2eeCryptoManager.encryptText(cleanText.take(140), replyKey)
                } else {
                    cleanText.take(140)
                }

                val now = nowIso(System.currentTimeMillis())
                val msgPayload = JSONObject().apply {
                    put("conversation_id", conversationId)
                    put("sender_id", myUid)
                    put("sender_name", senderName)
                    put("member_uids", listToJsonArray(members))
                    put("message_type", "text")
                    put("text", outgoingText)
                    put("delivered_to", listToJsonArray(listOf(myUid)))
                    put("read_by", listToJsonArray(listOf(myUid)))
                    put("created_at", now)
                    put("updated_at", now)
                }
                supabase.restPost("messages", msgPayload)

                val convPatch = JSONObject().apply {
                    put("last_message_text", outgoingPreview)
                    put("last_message_type", "text")
                    put("last_message_sender_id", myUid)
                    put("last_message_at", now)
                    put("updated_at", now)
                }
                supabase.restPatch(
                    table = "conversations",
                    queryParams = listOf("id" to "eq.$conversationId"),
                    body = convPatch
                )

                markConversationReadInSupabase(myUid, conversationId)
                NotificationHelper.appendLocalReplyToNotification(applicationContext, conversationId, cleanText)
                supabase.notifyLocalChange("messages", "conversations", "chat_prefs")
            }.onFailure { e ->
                Log.w(SVC_TAG, "Inline notification reply failed: ${e.message}")
            }
        }
    }

    private suspend fun markConversationReadInSupabase(myUid: String, conversationId: String) {
        val now = nowIso(System.currentTimeMillis())
        runCatching {
            val prefPayload = JSONObject().apply {
                put("owner_id", myUid)
                put("conversation_id", conversationId)
                put("unread_count", 0L)
                put("hidden", false)
                put("updated_at", now)
            }
            supabase.restPost(
                table = "chat_prefs",
                body = prefPayload,
                upsert = true,
                onConflict = "owner_id,conversation_id"
            )
        }

        // Also update read_by on recent unread incoming messages in this conversation
        runCatching {
            val rows = supabase.restGet(
                table = "messages",
                queryParams = listOf(
                    "select" to "id,sender_id,delivered_to,read_by",
                    "conversation_id" to "eq.$conversationId",
                    "sender_id" to "neq.$myUid",
                    "order" to "created_at.desc",
                    "limit" to "25"
                )
            )
            for (i in 0 until rows.length()) {
                val m = rows.getJSONObject(i)
                val msgId = m.optString("id", "")
                if (msgId.isBlank()) continue
                val readBy = jsonArrayToList(m.optJSONArray("read_by"))
                if (myUid in readBy) continue
                val deliveredTo = (jsonArrayToList(m.optJSONArray("delivered_to")) + myUid).distinct().take(50)
                val nextReadBy = (readBy + myUid).distinct().take(50)
                supabase.restPatch(
                    table = "messages",
                    queryParams = listOf("id" to "eq.$msgId", "conversation_id" to "eq.$conversationId"),
                    body = JSONObject().apply {
                        put("delivered_to", listToJsonArray(deliveredTo))
                        put("read_by", listToJsonArray(nextReadBy))
                        put("updated_at", now)
                    }
                )
            }
        }
        supabase.notifyLocalChange("chat_prefs", "messages", "conversations")
    }

    private fun isScreenInteractive(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isInteractive
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenForIncomingCall() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (!pm.isInteractive) {
                val wl = pm.newWakeLock(
                    PowerManager.FULL_WAKE_LOCK or
                        PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        PowerManager.ON_AFTER_RELEASE,
                    "UChat::IncomingCallWake"
                )
                wl.acquire(15_000L)
            }
        }
    }

    private fun scheduleServiceRevival(delayMs: Long = 1_000L) {
        if (explicitlyStopped || !SupabaseConfig.isConfigured) return
        UChatCallWatchdogJobService.scheduleImmediateRevival(applicationContext)
        runCatching {
            val restartIntent = Intent(applicationContext, UChatServiceRestartReceiver::class.java).apply {
                action = UChatServiceRestartReceiver.ACTION_RESTART_REALTIME_SERVICE
            }
            val pi = PendingIntent.getBroadcast(
                applicationContext,
                7701,
                restartIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val am = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val triggerAt = SystemClock.elapsedRealtime() + delayMs
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            } else {
                am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            }
        }.onFailure { e ->
            Log.w(SVC_TAG, "Unable to schedule service revival: ${e.message}")
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // When user swipes UChat out of Recents, mark app backgrounded and immediately schedule revival
        UChatAppVisibility.isForeground = false
        UChatAppVisibility.activeConversationId = null
        scheduleServiceRevival(1_000L)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        val shouldRevive = !explicitlyStopped && !authManager.currentUserId().isNullOrBlank()
        unregisterNetworkMonitor()
        monitorJob?.cancel()
        realtimeCollectorJob?.cancel()
        releaseCallWakeLock()
        serviceScope.cancel()
        if (shouldRevive) {
            scheduleServiceRevival(1_000L)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i, "")
                if (s.isNotBlank()) add(s)
            }
        }
    }

    private fun listToJsonArray(items: List<String>): JSONArray =
        JSONArray().apply { items.forEach { put(it) } }

    private fun nowIso(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMs))
    }

    companion object {
        const val ACTION_STOP = "com.example.action.STOP_REALTIME_SERVICE"
        const val ACTION_START_ONGOING_CALL = "com.example.action.START_ONGOING_CALL"
        const val ACTION_STOP_ONGOING_CALL = "com.example.action.STOP_ONGOING_CALL"
        const val ACTION_DECLINE_CALL = "com.example.action.DECLINE_CALL"
        const val ACTION_END_CALL = "com.example.action.END_CALL"
        const val ACTION_MARK_AS_READ = "com.example.action.MARK_AS_READ"
        const val ACTION_INLINE_REPLY = "com.example.action.INLINE_REPLY"

        private const val EXTRA_PEER_NAME = "extra_ongoing_peer_name"
        private const val EXTRA_CALL_TYPE = "extra_ongoing_call_type"
        private const val EXTRA_IS_CONNECTED = "extra_ongoing_is_connected"
        private const val EXTRA_CONNECTED_SINCE_MS = "extra_ongoing_connected_since_ms"

        fun start(context: Context) {
            if (!SupabaseConfig.isConfigured) return
            UChatCallWatchdogJobService.scheduleWatchdog(context)
            val intent = Intent(context, UChatRealtimeService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure { e ->
                Log.w(SVC_TAG, "startForegroundService deferred: ${e.message}")
            }
        }

        fun startOngoingCallForeground(
            context: Context,
            callId: String,
            peerName: String,
            callType: String = "audio",
            isConnected: Boolean,
            connectedSinceMs: Long
        ) {
            if (!SupabaseConfig.isConfigured) return
            val intent = Intent(context, UChatRealtimeService::class.java).apply {
                action = ACTION_START_ONGOING_CALL
                putExtra(NotificationHelper.EXTRA_CALL_ID, callId)
                putExtra(EXTRA_PEER_NAME, peerName)
                putExtra(EXTRA_CALL_TYPE, callType)
                putExtra(EXTRA_IS_CONNECTED, isConnected)
                putExtra(EXTRA_CONNECTED_SINCE_MS, connectedSinceMs)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure {
                runCatching { context.startService(intent) }
            }
        }

        fun stopOngoingCallForeground(context: Context) {
            val intent = Intent(context, UChatRealtimeService::class.java).apply {
                action = ACTION_STOP_ONGOING_CALL
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, UChatRealtimeService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
