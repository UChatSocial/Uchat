package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import com.example.data.model.CallRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private const val CALL_AUDIO_TAG = "CallAudio"
private const val TONE_SAFETY_CAP_MS = CallRecord.RING_TIMEOUT_MS + 1_000L
private const val RINGBACK_SAMPLE_RATE = 16_000

/**
 * Singleton call ringtone / ringback, earpiece/speaker audio routing, and hardware proximity
 * screen-off controller for UChat voice calls.
 *
 * Uses a synthesized PCM AudioTrack on USAGE_VOICE_COMMUNICATION for outgoing ringback so it never
 * gets killed after 2 rings by WebRTC/ToneGenerator conflicts and switches instantaneously between
 * earpiece, speakerphone, and Bluetooth headsets on Android 12–15 (including ColorOS/OneUI/MIUI).
 */
object CallAudioController {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var ringtoneTimeoutRunnable: Runnable? = null
    private var ringtoneWatchdogRunnable: Runnable? = null
    private var ringtonePlayer: MediaPlayer? = null
    private var fallbackIncomingJob: Job? = null
    private var ringbackJob: Job? = null
    @Volatile
    private var activeRingbackTrack: AudioTrack? = null
    @Volatile
    private var activeFallbackIncomingTrack: AudioTrack? = null
    @Volatile
    private var activeCallIdForTone: String? = null
    @Volatile
    private var lastDesiredSpeakerOn: Boolean = false
    @Volatile
    private var currentCommunicationDevice: AudioDeviceInfo? = null
    @Volatile
    private var inCallAudioMode: Boolean = false
    private var audioFocusRequest: AudioFocusRequest? = null
    private var proximityWakeLock: PowerManager.WakeLock? = null

    fun startIncomingRingtone(context: Context, callId: String, customRingtoneUri: String?) {
        if (activeCallIdForTone == callId &&
            (ringtonePlayer?.isPlaying == true || fallbackIncomingJob?.isActive == true)
        ) return
        stopAllTones()
        activeCallIdForTone = callId
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        runCatching {
            if (am != null && !inCallAudioMode) {
                am.mode = AudioManager.MODE_RINGTONE
            }
        }
        try {
            val uri: Uri = customRingtoneUri
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { Uri.parse(it) }.getOrNull() }
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(appCtx, uri)
                isLooping = true
                setOnCompletionListener { mp ->
                    // Some OEM ringtone files stop after 1–2 loops despite isLooping=true; force restart
                    if (activeCallIdForTone == callId) {
                        runCatching {
                            mp.seekTo(0)
                            mp.start()
                        }
                    }
                }
                setOnErrorListener { _, what, extra ->
                    Log.w(CALL_AUDIO_TAG, "Ringtone MediaPlayer error ($what/$extra), falling back to PCM ringtone")
                    if (activeCallIdForTone == callId) {
                        startSynthesizedIncomingFallback(callId)
                    }
                    true
                }
                prepare()
                start()
            }
            ringtonePlayer = player
            scheduleRingtoneWatchdog(callId)
            scheduleSafetyCap(callId)
        } catch (e: Exception) {
            Log.w(CALL_AUDIO_TAG, "Custom/system ringtone unavailable (${e.message}), using synthesized fallback")
            startSynthesizedIncomingFallback(callId)
            scheduleSafetyCap(callId)
        }
    }

    private fun scheduleRingtoneWatchdog(callId: String) {
        ringtoneWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        val watchdog = object : Runnable {
            override fun run() {
                if (activeCallIdForTone != callId) return
                val player = ringtonePlayer
                if (player != null) {
                    val playing = runCatching { player.isPlaying }.getOrDefault(false)
                    if (!playing) {
                        val restarted = runCatching {
                            player.seekTo(0)
                            player.start()
                            true
                        }.getOrDefault(false)
                        if (!restarted) {
                            startSynthesizedIncomingFallback(callId)
                            return
                        }
                    }
                    mainHandler.postDelayed(this, 2_500L)
                }
            }
        }
        ringtoneWatchdogRunnable = watchdog
        mainHandler.postDelayed(watchdog, 2_500L)
    }

    private fun scheduleSafetyCap(callId: String) {
        ringtoneTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        val timeoutTask = Runnable {
            if (activeCallIdForTone == callId) {
                stopAllTones()
            }
        }
        ringtoneTimeoutRunnable = timeoutTask
        mainHandler.postDelayed(timeoutTask, TONE_SAFETY_CAP_MS)
    }

    private fun startSynthesizedIncomingFallback(callId: String) {
        runCatching {
            ringtonePlayer?.apply {
                if (isPlaying) stop()
                release()
            }
        }
        ringtonePlayer = null
        ringtoneWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        ringtoneWatchdogRunnable = null

        fallbackIncomingJob?.cancel()
        fallbackIncomingJob = CoroutineScope(Dispatchers.IO).launch {
            playSynthesizedRingCadence(
                callId = callId,
                usage = AudioAttributes.USAGE_NOTIFICATION_RINGTONE,
                contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION,
                freqA = 523.25, // C5
                freqB = 659.25, // E5
                toneDurationMs = 1_200,
                silenceDurationMs = 2_000,
                amplitude = 0.42,
                bindToCommDevice = false,
                onTrackCreated = { activeFallbackIncomingTrack = it },
                onTrackCleared = { activeFallbackIncomingTrack = null }
            )
        }
    }

    /**
     * Plays a continuous, carrier-grade dual-tone outgoing ringback (440 Hz + 480 Hz, 1.5s ON / 2.5s OFF)
     * through an AudioTrack configured for USAGE_VOICE_COMMUNICATION.
     * Routes cleanly through earpiece, speakerphone, or Bluetooth without ever stopping after 2 rings.
     */
    fun startOutgoingRingback(
        context: Context,
        callId: String,
        scope: CoroutineScope,
        speakerOn: Boolean = lastDesiredSpeakerOn
    ) {
        if (activeCallIdForTone == callId && ringbackJob?.isActive == true) {
            setSpeakerphoneOn(context, speakerOn)
            return
        }
        stopAllTones()
        activeCallIdForTone = callId
        prepareVoiceCallAudio(context, speakerOn)
        ringbackJob = scope.launch(Dispatchers.IO) {
            playSynthesizedRingCadence(
                callId = callId,
                usage = AudioAttributes.USAGE_VOICE_COMMUNICATION,
                contentType = AudioAttributes.CONTENT_TYPE_SPEECH,
                freqA = 440.0,
                freqB = 480.0,
                toneDurationMs = 1_500,
                silenceDurationMs = 2_500,
                amplitude = 0.34,
                bindToCommDevice = true,
                onTrackCreated = { activeRingbackTrack = it },
                onTrackCleared = { activeRingbackTrack = null }
            )
        }
    }

    /**
     * Plays a clear 2-second telephony busy tone (480 Hz + 620 Hz, 4 pulses of 250ms ON / 250ms OFF)
     * when the callee is busy in another call.
     */
    fun playBusyTone(
        context: Context,
        callId: String,
        scope: CoroutineScope,
        speakerOn: Boolean = lastDesiredSpeakerOn
    ) {
        val toneKey = "busy_$callId"
        if (activeCallIdForTone == toneKey && ringbackJob?.isActive == true) return
        stopAllTones()
        activeCallIdForTone = toneKey
        prepareVoiceCallAudio(context, speakerOn)
        ringbackJob = scope.launch(Dispatchers.IO) {
            val sampleRate = RINGBACK_SAMPLE_RATE
            val chunkSamples = sampleRate / 20 // 50ms chunks
            val pulseOnMs = 250
            val pulseOffMs = 250
            val pulseCount = 4 // 4 * (250 + 250) = 2000ms (2 seconds)
            val toneSamples = (sampleRate * pulseOnMs) / 1000
            val silenceSamples = (sampleRate * pulseOffMs) / 1000
            val fadeSamples = (sampleRate * 15) / 1000

            val tonePcm = ShortArray(toneSamples)
            for (i in 0 until toneSamples) {
                val env = when {
                    i < fadeSamples -> i.toDouble() / fadeSamples
                    i > toneSamples - fadeSamples -> (toneSamples - i).toDouble() / fadeSamples
                    else -> 1.0
                }
                val t = i.toDouble() / sampleRate
                val mixed = 0.5 * (sin(2.0 * PI * 480.0 * t) + sin(2.0 * PI * 620.0 * t))
                tonePcm[i] = (mixed * env * 0.42 * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            val silenceChunk = ShortArray(chunkSamples)

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 2)

            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    currentCommunicationDevice?.let { dev ->
                        runCatching { track.preferredDevice = dev }
                    }
                }
                activeRingbackTrack = track
                track.play()

                for (pulse in 0 until pulseCount) {
                    if (activeCallIdForTone != toneKey) break
                    var offset = 0
                    while (offset < tonePcm.size && activeCallIdForTone == toneKey) {
                        val count = minOf(chunkSamples, tonePcm.size - offset)
                        val written = track.write(tonePcm, offset, count)
                        if (written < 0) break
                        offset += count
                    }
                    var silentWritten = 0
                    while (silentWritten < silenceSamples && activeCallIdForTone == toneKey) {
                        val count = minOf(chunkSamples, silenceSamples - silentWritten)
                        val written = track.write(silenceChunk, 0, count)
                        if (written < 0) break
                        silentWritten += count
                    }
                }
            } catch (e: Exception) {
                Log.w(CALL_AUDIO_TAG, "Busy tone stopped: ${e.message}")
            } finally {
                if (activeRingbackTrack === track) activeRingbackTrack = null
                runCatching {
                    track?.pause()
                    track?.flush()
                    track?.stop()
                    track?.release()
                }
                if (activeCallIdForTone == toneKey) {
                    activeCallIdForTone = null
                }
            }
        }
    }

    private suspend fun playSynthesizedRingCadence(
        callId: String,
        usage: Int,
        contentType: Int,
        freqA: Double,
        freqB: Double,
        toneDurationMs: Int,
        silenceDurationMs: Int,
        amplitude: Double,
        bindToCommDevice: Boolean,
        onTrackCreated: (AudioTrack) -> Unit,
        onTrackCleared: () -> Unit
    ) {
        val sampleRate = RINGBACK_SAMPLE_RATE
        val chunkSamples = sampleRate / 10 // 100ms chunks for instant stop & zero latency
        val toneSamples = (sampleRate * toneDurationMs) / 1000
        val silenceSamples = (sampleRate * silenceDurationMs) / 1000
        val fadeSamples = (sampleRate * 25) / 1000 // 25ms soft fade prevents clicks

        // Pre-compute one clean tone buffer and one silence buffer
        val tonePcm = ShortArray(toneSamples)
        for (i in 0 until toneSamples) {
            val env = when {
                i < fadeSamples -> i.toDouble() / fadeSamples
                i > toneSamples - fadeSamples -> (toneSamples - i).toDouble() / fadeSamples
                else -> 1.0
            }
            val t = i.toDouble() / sampleRate
            val mixed = 0.5 * (sin(2.0 * PI * freqA * t) + sin(2.0 * PI * freqB * t))
            tonePcm[i] = (mixed * env * amplitude * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        val silenceChunk = ShortArray(chunkSamples)

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkSamples * 2)

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(contentType)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (bindToCommDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                currentCommunicationDevice?.let { dev ->
                    runCatching { track.preferredDevice = dev }
                }
            }
            onTrackCreated(track)
            track.play()

            val deadlineMs = System.currentTimeMillis() + TONE_SAFETY_CAP_MS
            while (activeCallIdForTone == callId && System.currentTimeMillis() < deadlineMs) {
                // Stream tone in 100ms slices
                var offset = 0
                while (offset < tonePcm.size && activeCallIdForTone == callId && System.currentTimeMillis() < deadlineMs) {
                    val count = minOf(chunkSamples, tonePcm.size - offset)
                    val written = track.write(tonePcm, offset, count)
                    if (written < 0) break
                    offset += count
                }
                // Stream silence in 100ms slices so AudioTrack stays alive & keeps routing locked
                var silentWritten = 0
                while (silentWritten < silenceSamples && activeCallIdForTone == callId && System.currentTimeMillis() < deadlineMs) {
                    val count = minOf(chunkSamples, silenceSamples - silentWritten)
                    val written = track.write(silenceChunk, 0, count)
                    if (written < 0) break
                    silentWritten += count
                }
            }
        } catch (e: Exception) {
            Log.w(CALL_AUDIO_TAG, "Synthesized ring cadence stopped: ${e.message}")
        } finally {
            onTrackCleared()
            runCatching {
                track?.pause()
                track?.flush()
                track?.stop()
                track?.release()
            }
            if (activeCallIdForTone == callId) {
                activeCallIdForTone = null
            }
        }
    }

    fun previewRingtoneOnce(context: Context, customRingtoneUri: String?, scope: CoroutineScope) {
        stopAllTones()
        startIncomingRingtone(context, "preview", customRingtoneUri)
        scope.launch {
            delay(3000L)
            if (activeCallIdForTone == "preview") stopAllTones()
        }
    }

    fun stopAllTones() {
        activeCallIdForTone = null
        ringtoneTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        ringtoneTimeoutRunnable = null
        ringtoneWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        ringtoneWatchdogRunnable = null

        ringbackJob?.cancel()
        ringbackJob = null
        fallbackIncomingJob?.cancel()
        fallbackIncomingJob = null

        val rbTrack = activeRingbackTrack
        activeRingbackTrack = null
        runCatching {
            rbTrack?.pause()
            rbTrack?.flush()
            rbTrack?.stop()
        }

        val fbTrack = activeFallbackIncomingTrack
        activeFallbackIncomingTrack = null
        runCatching {
            fbTrack?.pause()
            fbTrack?.flush()
            fbTrack?.stop()
        }

        runCatching {
            ringtonePlayer?.apply {
                if (isPlaying) stop()
                release()
            }
        }
        ringtonePlayer = null
    }

    fun prepareVoiceCallAudio(context: Context, speakerOn: Boolean) {
        lastDesiredSpeakerOn = speakerOn
        inCallAudioMode = true
        runCatching {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            requestCallAudioFocus(am)
            if (am.mode != AudioManager.MODE_IN_COMMUNICATION) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
            }
            am.isMicrophoneMute = false
            applyAudioRoute(am, speakerOn)
        }
    }

    fun setMicrophoneMute(context: Context, muted: Boolean) {
        runCatching {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.isMicrophoneMute = muted
        }
    }

    fun setSpeakerphoneOn(context: Context, enabled: Boolean) {
        lastDesiredSpeakerOn = enabled
        runCatching {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (am.mode != AudioManager.MODE_IN_COMMUNICATION) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
            }
            applyAudioRoute(am, enabled)
        }
    }

    private fun applyAudioRoute(am: AudioManager, speakerOn: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+ (API 31+): use ONLY setCommunicationDevice() — NEVER mix with deprecated isSpeakerphoneOn,
            // which conflicts with setCommunicationDevice() on ColorOS / OxygenOS / OneUI / Android 14+.
            val devices = am.availableCommunicationDevices
            val targetDevice = if (speakerOn) {
                devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            } else {
                // Prefer connected Bluetooth/wired headset when off speaker, otherwise built-in earpiece
                devices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                } ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
            }
            currentCommunicationDevice = targetDevice
            if (targetDevice != null) {
                val ok = runCatching { am.setCommunicationDevice(targetDevice) }.getOrDefault(false)
                if (!ok) {
                    Log.w(CALL_AUDIO_TAG, "setCommunicationDevice(${targetDevice.type}) returned false")
                }
                runCatching { activeRingbackTrack?.preferredDevice = targetDevice }
            } else if (!speakerOn) {
                runCatching { am.clearCommunicationDevice() }
                runCatching { activeRingbackTrack?.preferredDevice = null }
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.isSpeakerphoneOn = speakerOn }
        }
    }

    private fun requestCallAudioFocus(am: AudioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (audioFocusRequest == null) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener { }
                    .build()
            }
            audioFocusRequest?.let { am.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(null, AudioManager.STREAM_VOICE_CALL, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
    }

    /**
     * Turns the screen off automatically when held near the ear during earpiece calls,
     * and wakes it back up the moment the phone is moved away from the ear.
     */
    @SuppressLint("WakelockTimeout")
    fun setProximityScreenOffEnabled(context: Context, enabled: Boolean) {
        runCatching {
            if (enabled) {
                if (proximityWakeLock?.isHeld == true) return
                val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager
                if (!pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) return
                val wl = proximityWakeLock ?: pm.newWakeLock(
                    PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                    "UChat:CallProximity"
                ).also {
                    it.setReferenceCounted(false)
                    proximityWakeLock = it
                }
                if (!wl.isHeld) {
                    wl.acquire(3 * 60 * 60 * 1000L)
                }
            } else {
                releaseProximityLock()
            }
        }
    }

    private fun releaseProximityLock() {
        runCatching {
            val wl = proximityWakeLock
            if (wl != null && wl.isHeld) {
                wl.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
            }
        }
        proximityWakeLock = null
    }

    fun resetAudioRouting(context: Context) {
        stopAllTones()
        releaseProximityLock()
        inCallAudioMode = false
        lastDesiredSpeakerOn = false
        currentCommunicationDevice = null
        runCatching {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.isMicrophoneMute = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = false
            }
            am.mode = AudioManager.MODE_NORMAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        }
    }
}
