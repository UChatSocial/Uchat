package com.example.data.repository

import com.example.data.cache.LocalChatCache
import com.example.data.model.AppTimestamp
import com.example.data.model.CallRecord
import com.example.data.model.IceCandidateRecord
import com.example.data.model.UserProfile
import com.example.data.security.E2eeCryptoManager
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseClient.Companion.jsonArrayToStringList
import com.example.data.supabase.SupabaseClient.Companion.listToJsonArray
import com.example.data.supabase.SupabaseClient.Companion.optNullableString
import com.example.media.CloudflareRealtimeClient
import com.example.media.RealtimeIceBundle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

class CallRepository(
    private val supabase: SupabaseClient,
    private val cache: LocalChatCache? = null
) {
    private val peerPublicKeyCache = ConcurrentHashMap<String, String>()

    private fun requireUserId(): String = supabase.requireUserId()

    private fun nowIso(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date())

    private suspend fun resolvePeerPublicKey(
        peerUid: String,
        providedKey: String? = null,
        forceRefresh: Boolean = false
    ): String? {
        if (peerUid.isBlank()) return null
        if (!providedKey.isNullOrBlank() && !forceRefresh) {
            peerPublicKeyCache[peerUid] = providedKey.trim()
            return providedKey.trim()
        }
        if (!forceRefresh) {
            peerPublicKeyCache[peerUid]?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return runCatching {
            val rows = supabase.restGet(
                table = "profiles",
                queryParams = listOf(
                    "id" to "eq.$peerUid",
                    "select" to "e2ee_public_key",
                    "limit" to "1"
                )
            )
            if (rows.length() > 0) {
                optNullableString(rows.getJSONObject(0), "e2ee_public_key")?.trim()?.takeIf { it.isNotBlank() }
                    ?.also { peerPublicKeyCache[peerUid] = it }
            } else {
                null
            }
        }.getOrNull()
    }

    private suspend fun encryptCallPayload(
        myUid: String,
        peerUid: String,
        callId: String,
        plaintext: String,
        providedPeerKey: String? = null
    ): String {
        if (plaintext.isBlank() || myUid.isBlank() || peerUid.isBlank() || callId.isBlank()) return plaintext
        val peerPub = resolvePeerPublicKey(peerUid, providedKey = providedPeerKey)
        val bundle = E2eeCryptoManager.deriveCallKeyBundle(myUid, peerUid, callId, peerPub) ?: return plaintext
        return runCatching { E2eeCryptoManager.encryptText(plaintext, bundle) }.getOrElse { plaintext }
    }

    private suspend fun decryptCallPayload(
        myUid: String,
        peerUid: String,
        callId: String,
        payload: String?
    ): Pair<String?, Boolean> {
        if (payload.isNullOrBlank()) return null to false
        if (!E2eeCryptoManager.isEncryptedText(payload)) return payload to false
        val peerPub = resolvePeerPublicKey(peerUid)
        val bundle = E2eeCryptoManager.deriveCallKeyBundle(myUid, peerUid, callId, peerPub)
        val firstTry = bundle?.let { E2eeCryptoManager.decryptText(payload, it) }
        if (firstTry != null) return firstTry to true

        // Key may have just been published or rotated — refresh peer's public key once and retry
        val refreshedPub = resolvePeerPublicKey(peerUid, forceRefresh = true)
        val retryBundle = E2eeCryptoManager.deriveCallKeyBundle(myUid, peerUid, callId, refreshedPub)
        val secondTry = retryBundle?.let { E2eeCryptoManager.decryptText(payload, it) }
        return secondTry to true
    }

    private suspend fun decryptCallRecordIfActive(call: CallRecord, myUid: String): CallRecord {
        if (!call.activeCall()) return call
        val peerUid = call.peerUid(myUid)
        if (peerUid.isBlank() || call.id.isBlank()) return call
        val (offerPlain, offerEnc) = decryptCallPayload(myUid, peerUid, call.id, call.sdpOffer)
        val (answerPlain, answerEnc) = decryptCallPayload(myUid, peerUid, call.id, call.sdpAnswer)
        return call.copy(
            sdpOffer = offerPlain,
            sdpAnswer = answerPlain,
            signalingEncrypted = offerEnc || answerEnc
        )
    }

    private suspend fun decryptCandidateRecord(rec: IceCandidateRecord, myUid: String): IceCandidateRecord? {
        if (rec.candidate.isBlank()) return null
        if (!E2eeCryptoManager.isEncryptedText(rec.candidate)) return rec
        val peerUid = rec.participantUids.firstOrNull { it != myUid && it.isNotBlank() }
            ?: rec.senderId.takeIf { it != myUid && it.isNotBlank() }
            ?: return null
        val (plain, _) = decryptCallPayload(myUid, peerUid, rec.callId, rec.candidate)
        return if (!plain.isNullOrBlank()) rec.copy(candidate = plain) else null
    }

    fun observeCalls(userId: String): Flow<List<CallRecord>> =
        supabase.observeTable(
            tables = setOf("calls"),
            fallbackPollMs = 20_000L,
            initialCached = { cache?.getCalls(userId) }
        ) {
            // 1. Lightweight call history (NO sdp_offer / sdp_answer blobs — ~100x smaller payload)
            val historyRows = supabase.restGet(
                table = "calls",
                queryParams = listOf(
                    "select" to "id,caller_id,caller_name,caller_username,callee_id,callee_name,callee_username,participant_uids,call_type,status,duration_sec,created_at,updated_at",
                    "participant_uids" to "cs.{\"$userId\"}",
                    "order" to "created_at.desc",
                    "limit" to "35"
                )
            )
            // 2. Fetch full SDP signaling ONLY for active (ringing/connecting/connected) or busy-signal calls
            val activeRows = supabase.restGet(
                table = "calls",
                queryParams = listOf(
                    "select" to "id,caller_id,caller_name,caller_username,callee_id,callee_name,callee_username,participant_uids,call_type,status,sdp_offer,sdp_answer,duration_sec,created_at,updated_at",
                    "participant_uids" to "cs.{\"$userId\"}",
                    "or" to "(status.in.(ringing,connecting,connected),sdp_answer.eq.${CallRecord.BUSY_SIGNAL_MARKER})",
                    "order" to "created_at.desc",
                    "limit" to "5"
                )
            )
            val activeById = LinkedHashMap<String, CallRecord>()
            for (i in 0 until activeRows.length()) {
                val parsed = decryptCallRecordIfActive(parseCall(activeRows.getJSONObject(i)), userId)
                if (parsed.id.isNotBlank()) activeById[parsed.id] = parsed
            }
            val merged = LinkedHashMap<String, CallRecord>()
            // Preserve active calls first with full SDP data
            activeById.values.forEach { merged[it.id] = it }
            for (i in 0 until historyRows.length()) {
                val hist = parseCall(historyRows.getJSONObject(i))
                if (hist.id.isNotBlank() && !merged.containsKey(hist.id)) {
                    merged[hist.id] = hist
                }
            }
            merged.values
                .sortedByDescending { it.createdAt?.epochMillis ?: 0L }
                .also { list ->
                    cache?.putCalls(userId, list)
                }
        }

    fun observeIceCandidates(callId: String, userId: String): Flow<List<IceCandidateRecord>> = channelFlow {
        val merged = linkedMapOf<String, IceCandidateRecord>()
        val lock = Any()

        fun addAndSnapshot(incoming: List<IceCandidateRecord>): List<IceCandidateRecord>? {
            var changed = false
            val snapshot = synchronized(lock) {
                incoming.forEach { rec ->
                    val key = "${rec.senderId}|${rec.sdpMid}|${rec.sdpMLineIndex}|${rec.candidate}"
                    if (!merged.containsKey(key)) {
                        merged[key] = rec
                        changed = true
                    }
                }
                if (changed) merged.values.toList() else null
            }
            return snapshot
        }

        // Fast path: receive E2EE ICE candidates immediately via Supabase Realtime broadcast (<80ms)
        val liveJob = launch {
            supabase.liveIceCandidates.collect { rec ->
                if (rec.callId == callId && (rec.participantUids.isEmpty() || userId in rec.participantUids)) {
                    val decrypted = decryptCandidateRecord(rec, userId)
                    if (decrypted != null) {
                        addAndSnapshot(listOf(decrypted))?.let { send(it) }
                    }
                }
            }
        }

        // Durable path: replay & sync persisted E2EE call_ice_candidates rows for late-joining peers
        val dbFlow = supabase.observeTable(setOf("call_ice_candidates"), fallbackPollMs = 4_000L) {
            val rows = supabase.restGet(
                table = "call_ice_candidates",
                queryParams = listOf(
                    "call_id" to "eq.$callId",
                    "participant_uids" to "cs.{\"$userId\"}",
                    "order" to "created_at.asc"
                )
            )
            val decryptedList = mutableListOf<IceCandidateRecord>()
            for (idx in 0 until rows.length()) {
                val parsed = parseCandidate(rows.getJSONObject(idx))
                decryptCandidateRecord(parsed, userId)?.let { decryptedList.add(it) }
            }
            decryptedList
        }
        dbFlow.collect { rows ->
            addAndSnapshot(rows)?.let { send(it) }
        }
        liveJob.cancel()
    }

    suspend fun getRealtimeIceBundle(forceRefresh: Boolean = false): RealtimeIceBundle =
        CloudflareRealtimeClient.getIceServers(supabase, forceRefresh)

    fun clearRealtimeIceCache() {
        CloudflareRealtimeClient.clearCache()
    }

    suspend fun startCall(
        caller: UserProfile,
        callee: UserProfile,
        callType: String = "audio"
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val normalizedType = if (callType.equals("video", ignoreCase = true)) "video" else "audio"
        return try {
            val participants = listOf(uid, callee.userId)
            val now = nowIso()
            val payload = JSONObject().apply {
                put("caller_id", uid)
                put("caller_name", caller.displayName.take(60).ifBlank { caller.username })
                put("caller_username", caller.username.take(30))
                put("callee_id", callee.userId)
                put("callee_name", callee.displayName.take(60).ifBlank { callee.username })
                put("callee_username", callee.username.take(30))
                put("participant_uids", listToJsonArray(participants))
                put("call_type", normalizedType)
                put("status", "ringing")
                put("duration_sec", 0L)
                put("updated_at", now)
            }
            val created = supabase.restPost("calls", payload)
            val callId = if (created.length() > 0) created.getJSONObject(0).optString("id", "") else ""
            if (callId.isBlank()) {
                Result.failure(IllegalStateException("Unable to create WebRTC call session."))
            } else {
                Result.success(callId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun publishSdpOffer(
        call: CallRecord,
        sdpOffer: String,
        peerPublicKey: String? = null
    ): Result<Unit> {
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                val myUid = requireUserId()
                val peerUid = call.peerUid(myUid)
                val encryptedOffer = encryptCallPayload(
                    myUid = myUid,
                    peerUid = peerUid,
                    callId = call.id,
                    plaintext = sdpOffer.take(20000),
                    providedPeerKey = peerPublicKey
                )
                val body = JSONObject().apply {
                    put("sdp_offer", encryptedOffer.take(32000))
                    put("updated_at", nowIso())
                }
                supabase.restPatch("calls", listOf("id" to "eq.${call.id}"), body)
                return Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt < 2) kotlinx.coroutines.delay(500L * (attempt + 1))
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Failed to publish offer"))
    }

    suspend fun acceptCall(
        call: CallRecord,
        sdpAnswer: String,
        peerPublicKey: String? = null
    ): Result<Unit> {
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                val myUid = requireUserId()
                val peerUid = call.peerUid(myUid)
                val encryptedAnswer = encryptCallPayload(
                    myUid = myUid,
                    peerUid = peerUid,
                    callId = call.id,
                    plaintext = sdpAnswer.take(20000),
                    providedPeerKey = peerPublicKey
                )
                val body = JSONObject().apply {
                    put("status", "connecting")
                    put("sdp_answer", encryptedAnswer.take(32000))
                    put("updated_at", nowIso())
                }
                supabase.restPatch("calls", listOf("id" to "eq.${call.id}"), body)
                return Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt < 2) kotlinx.coroutines.delay(500L * (attempt + 1))
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Failed to publish answer"))
    }

    suspend fun markCallConnected(callId: String): Result<Unit> {
        return try {
            requireUserId()
            val body = JSONObject().apply {
                put("status", "connected")
                put("updated_at", nowIso())
            }
            supabase.restPatch("calls", listOf("id" to "eq.$callId"), body)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        call: CallRecord,
        sdp: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        peerPublicKey: String? = null
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanCandidate = sdp.take(1400)
        if (cleanCandidate.isBlank()) return Result.success(Unit)
        val peerUid = call.peerUid(uid)
        val encryptedCandidate = encryptCallPayload(
            myUid = uid,
            peerUid = peerUid,
            callId = call.id,
            plaintext = cleanCandidate,
            providedPeerKey = peerPublicKey
        ).take(2400)
        val cleanMid = sdpMid.take(64)
        val cleanIndex = sdpMLineIndex.coerceIn(0, 32)
        val participants = call.participantUids.take(2)
        // Broadcast E2EE ICE candidate immediately over Supabase Realtime WebSocket (<80ms)
        supabase.broadcastIceCandidate(
            callId = call.id,
            senderId = uid,
            participantUids = participants,
            candidate = encryptedCandidate,
            sdpMid = cleanMid,
            sdpMLineIndex = cleanIndex
        )
        return try {
            val payload = JSONObject().apply {
                put("call_id", call.id)
                put("sender_id", uid)
                put("participant_uids", listToJsonArray(participants))
                put("candidate", encryptedCandidate)
                put("sdp_mid", cleanMid)
                put("sdp_mline_index", cleanIndex)
            }
            supabase.restPost("call_ice_candidates", payload)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun finishCall(callId: String, terminalStatus: String, durationSec: Long): Result<Unit> {
        val status = when (terminalStatus) {
            "ended", "rejected", "missed", "cancelled", "busy" -> terminalStatus
            else -> "ended"
        }
        return try {
            requireUserId()
            val body = JSONObject().apply {
                put("status", status)
                put("duration_sec", durationSec.coerceIn(0L, 86400L))
                // Immediately purge large WebRTC SDP blobs once a call terminates to save DB/egress
                put("sdp_offer", JSONObject.NULL)
                if (status != "busy") {
                    put("sdp_answer", JSONObject.NULL)
                }
                put("updated_at", nowIso())
            }
            supabase.restPatch("calls", listOf("id" to "eq.$callId"), body, returnRepresentation = false)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Marks a secondary incoming ringing call as busy because the callee is already in another call.
     * Writes BUSY_SIGNAL_MARKER in sdp_answer and attempts status="busy", falling back gracefully to
     * status="rejected" + BUSY_SIGNAL_MARKER if the remote table has a status CHECK constraint.
     */
    suspend fun markCallBusy(callId: String): Result<Unit> {
        return try {
            requireUserId()
            val now = nowIso()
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
            } catch (c: CancellationException) {
                throw c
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
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Marks an unanswered call as missed ONLY if its current server status is still "ringing",
     * preventing race conditions if the callee answered right at the timeout boundary.
     */
    suspend fun markCallMissedIfRinging(callId: String): Result<Unit> {
        return try {
            requireUserId()
            val body = JSONObject().apply {
                put("status", "missed")
                put("duration_sec", 0L)
                put("sdp_offer", JSONObject.NULL)
                put("sdp_answer", JSONObject.NULL)
                put("updated_at", nowIso())
            }
            supabase.restPatch(
                table = "calls",
                queryParams = listOf("id" to "eq.$callId", "status" to "eq.ringing"),
                body = body,
                returnRepresentation = false
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCallLogs(calls: List<CallRecord>): Result<Int> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val deletable = calls
            .filter { !it.activeCall() && uid in it.participantUids && it.id.isNotBlank() }
            .distinctBy { it.id }
            .take(50)
        if (deletable.isEmpty()) return Result.success(0)
        return try {
            deletable.forEach { call ->
                supabase.restDelete("calls", listOf("id" to "eq.${call.id}"))
            }
            Result.success(deletable.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearCallHistory(calls: List<CallRecord>): Result<Unit> =
        deleteCallLogs(calls).map { Unit }

    private fun parseCall(obj: JSONObject): CallRecord =
        CallRecord(
            id = obj.optString("id", ""),
            callerId = obj.optString("caller_id", ""),
            callerName = obj.optString("caller_name", ""),
            callerUsername = obj.optString("caller_username", ""),
            calleeId = obj.optString("callee_id", ""),
            calleeName = obj.optString("callee_name", ""),
            calleeUsername = obj.optString("callee_username", ""),
            participantUids = jsonArrayToStringList(obj.optJSONArray("participant_uids")),
            callType = obj.optString("call_type", "audio"),
            status = obj.optString("status", "ringing"),
            sdpOffer = optNullableString(obj, "sdp_offer"),
            sdpAnswer = optNullableString(obj, "sdp_answer"),
            durationSec = obj.optLong("duration_sec", 0L),
            createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at")),
            updatedAt = AppTimestamp.parseIso(optNullableString(obj, "updated_at"))
        )

    private fun parseCandidate(obj: JSONObject): IceCandidateRecord =
        IceCandidateRecord(
            id = obj.optString("id", ""),
            callId = obj.optString("call_id", ""),
            senderId = obj.optString("sender_id", ""),
            participantUids = jsonArrayToStringList(obj.optJSONArray("participant_uids")),
            candidate = obj.optString("candidate", ""),
            sdpMid = obj.optString("sdp_mid", ""),
            sdpMLineIndex = obj.optLong("sdp_mline_index", 0L),
            createdAt = AppTimestamp.parseIso(optNullableString(obj, "created_at"))
        )
}
