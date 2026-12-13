package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.data.security.E2eeCryptoManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.CapturerObserver
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpParameters
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

private const val WEBRTC_TAG = "WebRtcEngine"
private const val TARGET_CAPTURE_WIDTH = 960
private const val TARGET_CAPTURE_HEIGHT = 540
private const val TARGET_LANDSCAPE_WIDTH = 960
private const val TARGET_PORTRAIT_WIDTH = 540
private const val TARGET_MIN_FPS = 24
private const val TARGET_MAX_FPS = 30
private const val FIRST_FRAME_WATCHDOG_MS = 2_400L
private const val VIDEO_MIN_BITRATE_BPS = 150_000
private const val VIDEO_START_BITRATE_KBPS = 600
private const val VIDEO_MAX_BITRATE_BPS = 1_500_000
private const val AUDIO_MIN_BITRATE_BPS = 12_000
private const val AUDIO_MAX_BITRATE_BPS = 32_000
private const val LOW_LATENCY_FIELD_TRIALS =
    "WebRTC-ZeroPlayoutDelay/min_pacing:0ms,max_decode_queue_size:2/" +
        "WebRTC-Video-Pacing/factor:1.5/" +
        "WebRTC-MediaCodecVideoEncoder-AutomaticResize/Enabled/" +
        "WebRTC-Audio-MinimizeResamplingOnMobile/Enabled/" +
        "WebRTC-Bwe-LossBasedBweV2/Enabled:true/"

data class WebRtcCallState(
    val iceState: String = "NEW",
    val peerState: String = "NEW",
    val localVideoTrack: VideoTrack? = null,
    val remoteVideoTrack: VideoTrack? = null,
    val hasLocalCamera: Boolean = false,
    val localFirstFrameReady: Boolean = false,
    val remoteFirstFrameReady: Boolean = false,
    val isFrontCamera: Boolean = true,
    val isCameraEnabled: Boolean = true,
    val isSwitchingCamera: Boolean = false,
    val localCandidatesSent: Int = 0,
    val remoteCandidatesAdded: Int = 0,
    val isConnected: Boolean = false,
    val usingCloudflareRealtime: Boolean = false,
    val transportMode: String = "",
    val localDtlsFingerprint: String? = null,
    val remoteDtlsFingerprint: String? = null,
    val cameraError: String? = null,
    val errorMessage: String? = null
)

/**
 * Seamless Audio & Video WebRTC Engine backed by Cloudflare Realtime Global Edge TURN/STUN:
 * - Uses Cloudflare Realtime dynamic ICE servers (UDP/TCP/TLS anycast edge relays) for fast,
 *   rock-solid connections across 4G/5G/Wi-Fi and strict carrier NATs.
 * - Explicit USAGE_VOICE_COMMUNICATION AudioAttributes on JavaAudioDeviceModule so earpiece,
 *   speakerphone, and Bluetooth routing work seamlessly on Android 12–15 OEMs.
 * - Opus in-band FEC (useinbandfec=1) & continuous transmission (usedtx=0) for natural voice.
 * - Hardware + automatic VP8/VP9/H.264 video codec support with smart bitrate control.
 * - Reliable Camera2 -> Camera1 (NV21) automatic fallback with first-frame watchdog.
 */
class WebRtcCallEngine(
    context: Context,
    private val isVideoCall: Boolean,
    private val canCaptureCamera: Boolean,
    private val iceServers: List<PeerConnection.IceServer> = CloudflareRealtimeClient.FALLBACK_ICE_SERVERS,
    usingCloudflareRealtime: Boolean = false,
    startMicMuted: Boolean = false,
    private val onLocalIceCandidate: (IceCandidate) -> Unit,
    private val onIceConnected: () -> Unit,
    private val onRemoteAudioReady: () -> Unit = {},
    private val onIceDisconnectedOrFailed: (String) -> Unit
) {
    companion object {
        private val factoryInitialized = AtomicBoolean(false)
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    val eglBase: EglBase = EglBase.create()

    @Volatile
    private var usingCloudflareRealtimeFlag = usingCloudflareRealtime

    private val _state = MutableStateFlow(
        WebRtcCallState(
            isCameraEnabled = isVideoCall && canCaptureCamera,
            usingCloudflareRealtime = usingCloudflareRealtime
        )
    )
    val state: StateFlow<WebRtcCallState> = _state.asStateFlow()

    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var cameraEnumerator: CameraEnumerator? = null
    private var currentCameraDevice: String? = null
    private var probedRemoteTrack: VideoTrack? = null

    private val iceLock = Any()
    private var remoteDescriptionSet = false
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private val addedCandidateKeys = mutableSetOf<String>()
    private val connectedNotified = AtomicBoolean(false)
    private val isSwitchingCamera = AtomicBoolean(false)
    private val cameraStartInFlight = AtomicBoolean(false)
    private val captureGeneration = AtomicInteger(0)

    @Volatile
    private var useCamera1Fallback = false
    @Volatile
    private var cameraPermissionReady = canCaptureCamera
    @Volatile
    private var cameraCapturing = false
    @Volatile
    private var firstFrameSeenForCurrentSession = false
    @Volatile
    private var desiredCameraEnabled = isVideoCall && canCaptureCamera
    @Volatile
    private var desiredFrontCamera = true
    @Volatile
    private var micMutedState = startMicMuted
    @Volatile
    private var released = false

    private var firstFrameWatchdog: Runnable? = null

    private val remoteFrameProbeSink = VideoSink {
        if (!released && !_state.value.remoteFirstFrameReady) {
            Log.d(WEBRTC_TAG, "First decoded remote video frame received")
            _state.value = _state.value.copy(remoteFirstFrameReady = true)
        }
    }

    init {
        initializeEngine()
    }

    private fun postMain(block: () -> Unit) {
        if (released) return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post {
                if (!released) block()
            }
        }
    }

    private fun bindRemoteVideoTrack(track: VideoTrack?) {
        if (released || track == null) return
        runCatching {
            track.setEnabled(true)
            if (probedRemoteTrack !== track) {
                probedRemoteTrack?.let { prev ->
                    runCatching { prev.removeSink(remoteFrameProbeSink) }
                }
                track.addSink(remoteFrameProbeSink)
                probedRemoteTrack = track
            }
            if (_state.value.remoteVideoTrack !== track) {
                _state.value = _state.value.copy(remoteVideoTrack = track)
            }
        }
    }

    private fun notifyConnectedOnce() {
        _state.value = _state.value.copy(isConnected = true, errorMessage = null)
        tuneSenderBitrates()
        refreshActiveTransportMode()
        refreshRemoteVideoTrackFromTransceivers()
        mainHandler.postDelayed({
            refreshRemoteVideoTrackFromTransceivers()
            refreshActiveTransportMode()
        }, 450L)
        mainHandler.postDelayed({
            refreshRemoteVideoTrackFromTransceivers()
            refreshActiveTransportMode()
        }, 1_800L)
        postMain { onRemoteAudioReady() }
        if (connectedNotified.compareAndSet(false, true)) {
            postMain { onIceConnected() }
        }
    }

    /**
     * Inspects WebRTC ICE stats to report whether media is flowing Direct P2P (host/srflx/prflx)
     * or automatically relayed over Cloudflare TURN.
     */
    private fun refreshActiveTransportMode() {
        if (released) return
        val pc = peerConnection ?: return
        runCatching {
            pc.getStats { report ->
                if (released) return@getStats
                val statsMap = report.statsMap
                val activePair = statsMap.values.firstOrNull { stat ->
                    stat.type == "candidate-pair" &&
                        stat.members["state"]?.toString() == "succeeded" &&
                        (stat.members["nominated"] == true || stat.members["selected"] == true)
                } ?: statsMap.values.firstOrNull { stat ->
                    stat.type == "candidate-pair" &&
                        stat.members["state"]?.toString() == "succeeded"
                } ?: return@getStats

                val localId = activePair.members["localCandidateId"]?.toString()
                val remoteId = activePair.members["remoteCandidateId"]?.toString()
                val localType = localId?.let { statsMap[it]?.members?.get("candidateType")?.toString() }.orEmpty()
                val remoteType = remoteId?.let { statsMap[it]?.members?.get("candidateType")?.toString() }.orEmpty()
                val isRelay = localType.equals("relay", ignoreCase = true) ||
                    remoteType.equals("relay", ignoreCase = true)
                val mode = if (isRelay) {
                    if (usingCloudflareRealtimeFlag) "TURN" else "Relay"
                } else {
                    "P2P"
                }
                if (_state.value.transportMode != mode) {
                    Log.d(WEBRTC_TAG, "Active ICE transport -> $mode (local=$localType, remote=$remoteType)")
                    _state.value = _state.value.copy(transportMode = mode)
                }
            }
        }
    }

    private fun tuneSenderBitrates() {
        val pc = peerConnection ?: return
        runCatching {
            pc.senders.forEach { sender ->
                val track = sender.track() ?: return@forEach
                val params = sender.parameters
                if (params.encodings.isNullOrEmpty()) return@forEach
                if (track.kind() == "video") {
                    // Balanced adaptive degradation prevents cellular uplink bufferbloat and encoder queue lag
                    params.degradationPreference = RtpParameters.DegradationPreference.BALANCED
                    params.encodings.forEach { enc ->
                        enc.scaleResolutionDownBy = 1.0
                        enc.minBitrateBps = VIDEO_MIN_BITRATE_BPS
                        enc.maxBitrateBps = VIDEO_MAX_BITRATE_BPS
                        enc.maxFramerate = TARGET_MAX_FPS
                    }
                } else if (track.kind() == "audio") {
                    // Opus 32 kbps target with adaptive VBR floor down to 12 kbps on weak links
                    params.encodings.forEach { enc ->
                        enc.minBitrateBps = AUDIO_MIN_BITRATE_BPS
                        enc.maxBitrateBps = AUDIO_MAX_BITRATE_BPS
                        enc.adaptiveAudioPacketTime = true
                    }
                }
                sender.parameters = params
            }
        }
    }

    private fun refreshRemoteVideoTrackFromTransceivers() {
        if (released || !isVideoCall) return
        runCatching {
            val remoteVid = peerConnection?.transceivers
                ?.mapNotNull { it.receiver?.track() as? VideoTrack }
                ?.firstOrNull()
            if (remoteVid != null) {
                bindRemoteVideoTrack(remoteVid)
            }
        }
    }

    private fun initializeEngine() {
        try {
            if (factoryInitialized.compareAndSet(false, true)) {
                val initOptions = PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setFieldTrials(LOW_LATENCY_FIELD_TRIALS)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
                PeerConnectionFactory.initialize(initOptions)
            }

            val callAudioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val adm = JavaAudioDeviceModule.builder(appContext)
                .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                .setAudioFormat(AudioFormat.ENCODING_PCM_16BIT)
                .setAudioAttributes(callAudioAttributes)
                .setUseLowLatency(true)
                .setUseHardwareAcousticEchoCanceler(
                    JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported()
                )
                .setUseHardwareNoiseSuppressor(
                    JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported()
                )
                .setAudioRecordErrorCallback(object : JavaAudioDeviceModule.AudioRecordErrorCallback {
                    override fun onWebRtcAudioRecordInitError(errorMessage: String?) {
                        Log.e(WEBRTC_TAG, "AudioRecord init error: $errorMessage")
                    }
                    override fun onWebRtcAudioRecordStartError(
                        errorCode: JavaAudioDeviceModule.AudioRecordStartErrorCode?,
                        errorMessage: String?
                    ) {
                        Log.e(WEBRTC_TAG, "AudioRecord start error ($errorCode): $errorMessage")
                    }
                    override fun onWebRtcAudioRecordError(errorMessage: String?) {
                        Log.e(WEBRTC_TAG, "AudioRecord error: $errorMessage")
                    }
                })
                .setAudioTrackErrorCallback(object : JavaAudioDeviceModule.AudioTrackErrorCallback {
                    override fun onWebRtcAudioTrackInitError(errorMessage: String?) {
                        Log.e(WEBRTC_TAG, "AudioTrack init error: $errorMessage")
                    }
                    override fun onWebRtcAudioTrackStartError(
                        errorCode: JavaAudioDeviceModule.AudioTrackStartErrorCode?,
                        errorMessage: String?
                    ) {
                        Log.e(WEBRTC_TAG, "AudioTrack start error ($errorCode): $errorMessage")
                    }
                    override fun onWebRtcAudioTrackError(errorMessage: String?) {
                        Log.e(WEBRTC_TAG, "AudioTrack error: $errorMessage")
                    }
                })
                .createAudioDeviceModule()
            runCatching { adm.setMicrophoneMute(micMutedState) }
            runCatching { adm.setSpeakerMute(false) }
            audioDeviceModule = adm

            // Keep enableH264HighProfile = false so hardware encoders never emit incompatible
            // High-Profile frames that decode as black on MediaTek/ColorOS/Snapdragon peers.
            val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, false)
            val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)

            val factory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
            peerConnectionFactory = factory

            val activeServers = iceServers.ifEmpty { CloudflareRealtimeClient.FALLBACK_ICE_SERVERS }
            val rtcConfig = buildRtcConfiguration(activeServers)

            peerConnection = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onIceCandidate(candidate: IceCandidate) {
                    if (released) return
                    _state.value = _state.value.copy(
                        localCandidatesSent = _state.value.localCandidatesSent + 1
                    )
                    postMain { onLocalIceCandidate(candidate) }
                }

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState) {
                    if (released) return
                    Log.d(WEBRTC_TAG, "ICE state -> $newState (cf=$usingCloudflareRealtimeFlag)")
                    _state.value = _state.value.copy(iceState = newState.name)
                    when (newState) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> notifyConnectedOnce()
                        PeerConnection.IceConnectionState.FAILED ->
                            postMain { onIceDisconnectedOrFailed("Reconnecting network...") }
                        PeerConnection.IceConnectionState.DISCONNECTED ->
                            postMain { onIceDisconnectedOrFailed("Connection interrupted...") }
                        else -> Unit
                    }
                }

                override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
                    if (released) return
                    Log.d(WEBRTC_TAG, "PeerConnection state -> $newState")
                    _state.value = _state.value.copy(peerState = newState.name)
                    when (newState) {
                        PeerConnection.PeerConnectionState.CONNECTED -> notifyConnectedOnce()
                        PeerConnection.PeerConnectionState.FAILED ->
                            postMain { onIceDisconnectedOrFailed("Reconnecting network...") }
                        else -> Unit
                    }
                }

                override fun onTrack(transceiver: RtpTransceiver?) {
                    if (released) return
                    val track = transceiver?.receiver?.track()
                    if (track is VideoTrack) {
                        bindRemoteVideoTrack(track)
                    } else if (track is AudioTrack) {
                        track.setEnabled(true)
                        track.setVolume(1.0)
                        postMain { onRemoteAudioReady() }
                    }
                }

                override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                    if (released) return
                    val track = receiver?.track()
                    if (track is VideoTrack) {
                        bindRemoteVideoTrack(track)
                    } else if (track is AudioTrack) {
                        track.setEnabled(true)
                        track.setVolume(1.0)
                        postMain { onRemoteAudioReady() }
                    }
                }

                override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
                override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
                override fun onAddStream(stream: MediaStream?) {
                    if (released) return
                    var foundAudio = false
                    stream?.audioTracks?.forEach {
                        it.setEnabled(true)
                        it.setVolume(1.0)
                        foundAudio = true
                    }
                    if (foundAudio) {
                        postMain { onRemoteAudioReady() }
                    }
                    val remoteVid = stream?.videoTracks?.firstOrNull()
                    if (remoteVid != null) {
                        bindRemoteVideoTrack(remoteVid)
                    }
                }
                override fun onRemoveStream(stream: MediaStream?) = Unit
                override fun onDataChannel(channel: DataChannel?) = Unit
                override fun onRenegotiationNeeded() = Unit
            })

            setupLocalMedia(factory)
        } catch (e: Exception) {
            Log.e(WEBRTC_TAG, "WebRTC initialization error", e)
            _state.value = _state.value.copy(errorMessage = e.localizedMessage ?: "WebRTC init failed")
        }
    }

    private fun setupLocalMedia(factory: PeerConnectionFactory) {
        val pc = peerConnection ?: return

        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googTypingNoiseDetection", "true"))
        }
        val aSource = factory.createAudioSource(audioConstraints)
        val aTrack = factory.createAudioTrack("uchat_audio_0", aSource).apply {
            setEnabled(!micMutedState)
            setVolume(1.0)
        }
        audioSource = aSource
        localAudioTrack = aTrack
        pc.addTrack(aTrack, listOf("uchat_stream"))

        if (isVideoCall) {
            val vSource = factory.createVideoSource(false).apply {
                // Crisp native 16:9 540p (960x540 landscape / 540x960 portrait) @ 30 FPS cuts hardware
                // encode/decode & network serialization delay nearly in half while staying razor-sharp on mobile.
                runCatching {
                    adaptOutputFormat(
                        TARGET_LANDSCAPE_WIDTH,
                        TARGET_PORTRAIT_WIDTH,
                        TARGET_PORTRAIT_WIDTH,
                        TARGET_LANDSCAPE_WIDTH,
                        TARGET_MAX_FPS
                    )
                }
            }
            val vTrack = factory.createVideoTrack("uchat_video_0", vSource).apply {
                setEnabled(true)
            }
            videoSource = vSource
            localVideoTrack = vTrack
            pc.addTrack(vTrack, listOf("uchat_stream"))

            _state.value = _state.value.copy(
                localVideoTrack = vTrack,
                isCameraEnabled = desiredCameraEnabled
            )

            if (cameraPermissionReady && desiredCameraEnabled) {
                startCameraCaptureAsync()
            }
        }
        tuneSenderBitrates()
    }

    private fun buildRtcConfiguration(servers: List<PeerConnection.IceServer>): PeerConnection.RTCConfiguration {
        val activeServers = servers.ifEmpty { CloudflareRealtimeClient.FALLBACK_ICE_SERVERS }
        return PeerConnection.RTCConfiguration(activeServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
            tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.ENABLED
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            candidateNetworkPolicy = PeerConnection.CandidateNetworkPolicy.ALL
            // Attempt direct P2P first via Cloudflare STUN and automatically fall back to Cloudflare TURN
            iceTransportsType = PeerConnection.IceTransportsType.ALL
            enableCpuOveruseDetection = true
            iceCandidatePoolSize = 4
            // Keep NetEq audio jitter buffer tight & fast-draining so A/V sync never drags video behind
            audioJitterBufferMaxPackets = 25
            audioJitterBufferFastAccelerate = true
            iceCheckMinInterval = 25
        }
    }

    /**
     * Dynamically applies newly-fetched Cloudflare Realtime TURN/STUN servers to an already-open
     * PeerConnection so camera preview starts at 0ms while TURN credentials finish loading in parallel.
     */
    fun updateIceServers(servers: List<PeerConnection.IceServer>, isCloudflareRealtime: Boolean) {
        if (released || servers.isEmpty()) return
        usingCloudflareRealtimeFlag = isCloudflareRealtime
        _state.value = _state.value.copy(usingCloudflareRealtime = isCloudflareRealtime)
        runCatching {
            peerConnection?.setConfiguration(buildRtcConfiguration(servers))
        }
    }

    fun enableCameraAfterPermissionGranted() {
        if (released || !isVideoCall) return
        cameraPermissionReady = true
        desiredCameraEnabled = true
        localVideoTrack?.setEnabled(true)
        _state.value = _state.value.copy(isCameraEnabled = true, cameraError = null)
        if (!cameraCapturing && !cameraStartInFlight.get()) {
            startCameraCaptureAsync(forceRestart = false)
        }
    }

    fun retryCamera() {
        if (released || !isVideoCall || !cameraPermissionReady) return
        desiredCameraEnabled = true
        localVideoTrack?.setEnabled(true)
        _state.value = _state.value.copy(isCameraEnabled = true, cameraError = null)
        if (!firstFrameSeenForCurrentSession) {
            useCamera1Fallback = !useCamera1Fallback
            cameraEnumerator = null
        }
        startCameraCaptureAsync(forceRestart = true)
    }

    private fun startCameraCaptureAsync(forceRestart: Boolean = false) {
        if (released || !isVideoCall || !cameraPermissionReady || !desiredCameraEnabled) return
        if (!forceRestart) {
            if (cameraCapturing || !cameraStartInFlight.compareAndSet(false, true)) return
        } else {
            cameraStartInFlight.set(true)
        }
        cameraExecutor.execute {
            try {
                if (released || !desiredCameraEnabled) return@execute
                val enumerator = createCameraEnumerator().also { cameraEnumerator = it }
                val chosenDevice = pickCameraDevice(enumerator, preferFront = desiredFrontCamera)
                if (chosenDevice == null) {
                    Log.w(WEBRTC_TAG, "No camera device available on this handset")
                    _state.value = _state.value.copy(
                        hasLocalCamera = false,
                        cameraError = "No camera found on this device"
                    )
                    return@execute
                }
                openAndStartCapturerOnCameraThread(chosenDevice, forceRestart = forceRestart)
            } finally {
                cameraStartInFlight.set(false)
            }
        }
    }

    private fun cancelFirstFrameWatchdog() {
        firstFrameWatchdog?.let { mainHandler.removeCallbacks(it) }
        firstFrameWatchdog = null
    }

    private fun scheduleFirstFrameWatchdog(gen: Int) {
        cancelFirstFrameWatchdog()
        val runnable = Runnable {
            if (released || !desiredCameraEnabled) return@Runnable
            if (captureGeneration.get() != gen || firstFrameSeenForCurrentSession) return@Runnable
            if (!useCamera1Fallback) {
                Log.w(WEBRTC_TAG, "Camera2 produced 0 frames within ${FIRST_FRAME_WATCHDOG_MS}ms — switching to Camera1 NV21 fallback")
                useCamera1Fallback = true
                cameraEnumerator = Camera1Enumerator(false)
                cameraExecutor.execute {
                    if (released || !desiredCameraEnabled) return@execute
                    val enumerator = cameraEnumerator ?: Camera1Enumerator(false).also { cameraEnumerator = it }
                    val targetDevice = pickCameraDevice(enumerator, desiredFrontCamera) ?: return@execute
                    openAndStartCapturerOnCameraThread(targetDevice, forceRestart = true)
                }
            } else {
                Log.w(WEBRTC_TAG, "Camera1 NV21 first-frame timeout — retrying capture")
                _state.value = _state.value.copy(cameraError = "Camera starting slowly — tap to retry")
                recoverCameraAsync()
            }
        }
        firstFrameWatchdog = runnable
        mainHandler.postDelayed(runnable, FIRST_FRAME_WATCHDOG_MS)
    }

    private fun buildCameraEventsHandler(gen: Int): CameraVideoCapturer.CameraEventsHandler =
        object : CameraVideoCapturer.CameraEventsHandler {
            override fun onCameraError(errorDescription: String?) {
                Log.w(WEBRTC_TAG, "Camera error: $errorDescription — falling back")
                if (!useCamera1Fallback) {
                    useCamera1Fallback = true
                    cameraEnumerator = Camera1Enumerator(false)
                }
                recoverCameraAsync()
            }
            override fun onCameraDisconnected() {
                Log.w(WEBRTC_TAG, "Camera disconnected — recovering")
                recoverCameraAsync()
            }
            override fun onCameraFreezed(errorDescription: String?) {
                Log.w(WEBRTC_TAG, "Camera freezed: $errorDescription — falling back")
                if (!useCamera1Fallback) {
                    useCamera1Fallback = true
                    cameraEnumerator = Camera1Enumerator(false)
                }
                recoverCameraAsync()
            }
            override fun onCameraOpening(cameraName: String?) {
                Log.d(WEBRTC_TAG, "Camera opening: $cameraName (cam1=$useCamera1Fallback)")
            }
            override fun onFirstFrameAvailable() {
                markLocalFrameCaptured(gen)
            }
            override fun onCameraClosed() {
                Log.d(WEBRTC_TAG, "Camera closed")
            }
        }

    private fun markLocalFrameCaptured(gen: Int) {
        if (released || captureGeneration.get() != gen) return
        if (!firstFrameSeenForCurrentSession) {
            firstFrameSeenForCurrentSession = true
            cancelFirstFrameWatchdog()
            _state.value = _state.value.copy(
                localFirstFrameReady = true,
                hasLocalCamera = true,
                isSwitchingCamera = false,
                cameraError = null
            )
        }
    }

    private fun createCameraEnumerator(): CameraEnumerator =
        if (!useCamera1Fallback && Camera2Enumerator.isSupported(appContext)) {
            Camera2Enumerator(appContext)
        } else {
            useCamera1Fallback = true
            Camera1Enumerator(false)
        }

    private fun pickCameraDevice(enumerator: CameraEnumerator, preferFront: Boolean): String? {
        val devices = enumerator.deviceNames
        if (devices.isEmpty()) return null
        return if (preferFront) {
            devices.firstOrNull { enumerator.isFrontFacing(it) } ?: devices.firstOrNull()
        } else {
            devices.firstOrNull { enumerator.isBackFacing(it) } ?: devices.firstOrNull()
        }
    }

    private fun pickBestCaptureParams(enumerator: CameraEnumerator, deviceName: String): Triple<Int, Int, Int> {
        val formats = runCatching { enumerator.getSupportedFormats(deviceName) }.getOrNull()
        if (formats.isNullOrEmpty()) {
            return Triple(TARGET_CAPTURE_WIDTH, TARGET_CAPTURE_HEIGHT, TARGET_MAX_FPS)
        }
        val best = formats.minByOrNull { fmt ->
            val maxFps = (fmt.framerate.max / 1000).coerceAtLeast(15)
            val shortEdge = minOf(fmt.width, fmt.height)
            val longEdge = maxOf(fmt.width, fmt.height)
            // Prefer low-latency native 16:9 540p-720p @ 30fps; penalize heavy >720p or blurry <480p
            val shortEdgePenalty = abs(shortEdge - TARGET_PORTRAIT_WIDTH) * 3
            val longEdgePenalty = abs(longEdge - TARGET_CAPTURE_WIDTH)
            val lowResPenalty = if (shortEdge < 480) 900 else 0
            val highResPenalty = if (shortEdge > 720) 700 else 0
            val aspectRatio = longEdge.toFloat() / shortEdge.coerceAtLeast(1).toFloat()
            val aspectPenalty = (abs(aspectRatio - (16f / 9f)) * 450f).toInt()
            val fpsPenalty = if (maxFps in TARGET_MIN_FPS..TARGET_MAX_FPS) {
                0
            } else if (maxFps > TARGET_MAX_FPS) {
                10
            } else {
                800
            }
            shortEdgePenalty + longEdgePenalty + lowResPenalty + highResPenalty + aspectPenalty + fpsPenalty
        } ?: return Triple(TARGET_CAPTURE_WIDTH, TARGET_CAPTURE_HEIGHT, TARGET_MAX_FPS)

        val rawMaxFps = (best.framerate.max / 1000).coerceAtLeast(TARGET_MIN_FPS)
        val chosenFps = rawMaxFps.coerceIn(TARGET_MIN_FPS, TARGET_MAX_FPS)
        Log.d(WEBRTC_TAG, "Selected camera format: ${best.width}x${best.height}@${chosenFps}fps for $deviceName")
        return Triple(best.width, best.height, chosenFps)
    }

    private fun openAndStartCapturerOnCameraThread(deviceName: String, forceRestart: Boolean = false) {
        if (released) return
        if (!forceRestart && cameraCapturing && currentCameraDevice == deviceName && videoCapturer != null) {
            return
        }
        val enumerator = cameraEnumerator ?: createCameraEnumerator().also { cameraEnumerator = it }
        val vSource = videoSource ?: return

        cancelFirstFrameWatchdog()
        val gen = captureGeneration.incrementAndGet()
        firstFrameSeenForCurrentSession = false

        runCatching {
            if (cameraCapturing) {
                videoCapturer?.stopCapture()
            }
        }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        cameraCapturing = false

        runCatching { surfaceTextureHelper?.stopListening() }
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null

        val freshTextureHelper = SurfaceTextureHelper.create("UChatCaptureThread_$gen", eglBase.eglBaseContext)
        if (freshTextureHelper == null) {
            _state.value = _state.value.copy(
                isSwitchingCamera = false,
                cameraError = "Unable to initialize camera graphics context"
            )
            return
        }
        surfaceTextureHelper = freshTextureHelper

        try {
            val capturer = enumerator.createCapturer(deviceName, buildCameraEventsHandler(gen))
                ?: run {
                    if (!useCamera1Fallback) {
                        useCamera1Fallback = true
                        val cam1 = Camera1Enumerator(false).also { cameraEnumerator = it }
                        val fallbackDev = pickCameraDevice(cam1, desiredFrontCamera) ?: return
                        openAndStartCapturerOnCameraThread(fallbackDev)
                    }
                    return
                }

            val delegateObserver = vSource.capturerObserver
            val monitoredObserver = object : CapturerObserver {
                override fun onCapturerStarted(success: Boolean) {
                    delegateObserver.onCapturerStarted(success)
                    if (!success && !released && captureGeneration.get() == gen) {
                        if (!useCamera1Fallback) {
                            useCamera1Fallback = true
                            cameraEnumerator = Camera1Enumerator(false)
                        }
                        recoverCameraAsync()
                    }
                }

                override fun onCapturerStopped() {
                    delegateObserver.onCapturerStopped()
                }

                override fun onFrameCaptured(frame: VideoFrame) {
                    markLocalFrameCaptured(gen)
                    delegateObserver.onFrameCaptured(frame)
                }
            }

            capturer.initialize(freshTextureHelper, appContext, monitoredObserver)

            val (w, h, fps) = pickBestCaptureParams(enumerator, deviceName)
            try {
                capturer.startCapture(w, h, fps)
            } catch (_: Exception) {
                capturer.startCapture(640, 480, 30)
            }

            videoCapturer = capturer
            currentCameraDevice = deviceName
            cameraCapturing = true
            val isFront = enumerator.isFrontFacing(deviceName)
            desiredFrontCamera = isFront
            localVideoTrack?.setEnabled(desiredCameraEnabled)
            _state.value = _state.value.copy(
                isFrontCamera = isFront,
                hasLocalCamera = true,
                isSwitchingCamera = false,
                cameraError = null
            )
            scheduleFirstFrameWatchdog(gen)
        } catch (e: Exception) {
            Log.e(WEBRTC_TAG, "Failed starting camera $deviceName: ${e.message}", e)
            cameraCapturing = false
            if (!useCamera1Fallback) {
                useCamera1Fallback = true
                val cam1 = Camera1Enumerator(false).also { cameraEnumerator = it }
                val fallbackDev = pickCameraDevice(cam1, desiredFrontCamera)
                if (fallbackDev != null) {
                    openAndStartCapturerOnCameraThread(fallbackDev)
                    return
                }
            }
            _state.value = _state.value.copy(
                isSwitchingCamera = false,
                cameraError = "Camera failed to start — tap to retry"
            )
        }
    }

    private fun recoverCameraAsync() {
        if (released || !desiredCameraEnabled || !cameraPermissionReady) return
        cameraExecutor.execute {
            if (released || !desiredCameraEnabled) return@execute
            try {
                Thread.sleep(300L)
            } catch (_: InterruptedException) {
                return@execute
            }
            val enumerator = cameraEnumerator ?: createCameraEnumerator().also { cameraEnumerator = it }
            val targetDevice = pickCameraDevice(enumerator, desiredFrontCamera)
                ?: currentCameraDevice
                ?: return@execute
            openAndStartCapturerOnCameraThread(targetDevice, forceRestart = true)
        }
    }

    /**
     * Configures SDP for:
     * - Audio: Opus preferred first, 32 kbps maxaveragebitrate, VBR/adaptive bitrate (cbr=0), in-band FEC.
     * - Video: Adaptive bitrate bounds (150–900 kbps, 450 kbps start) tuned for 480p @ 24–30 FPS.
     */
    private fun tuneMediaSdp(sdp: String): String {
        val lines = sdp.split("\r\n").toMutableList()

        // 1. Prioritize Opus first on the m=audio line and enforce 32 kbps VBR adaptive Opus parameters
        val opusPayload = lines.firstOrNull {
            it.startsWith("a=rtpmap:") && it.contains("opus/48000", ignoreCase = true)
        }?.substringAfter("a=rtpmap:")?.substringBefore(" ")

        if (opusPayload != null) {
            val mAudioIdx = lines.indexOfFirst { it.startsWith("m=audio ") }
            if (mAudioIdx >= 0) {
                val parts = lines[mAudioIdx].split(" ").toMutableList()
                if (parts.size > 4 && parts.contains(opusPayload)) {
                    val header = parts.subList(0, 3)
                    val payloads = parts.subList(3, parts.size).filter { it != opusPayload }
                    lines[mAudioIdx] = (header + listOf(opusPayload) + payloads).joinToString(" ")
                }
            }

            val fmtpPrefix = "a=fmtp:$opusPayload "
            val fmtpIdx = lines.indexOfFirst { it.startsWith(fmtpPrefix) }
            if (fmtpIdx >= 0) {
                var line = lines[fmtpIdx]
                if (!line.contains("useinbandfec=")) line += ";useinbandfec=1"
                if (!line.contains("usedtx=")) line += ";usedtx=0"
                if (!line.contains("cbr=")) line += ";cbr=0"
                if (!line.contains("ptime=")) line += ";minptime=10;ptime=20"
                if (!line.contains("stereo=")) line += ";stereo=0;sprop-stereo=0"
                if (!line.contains("maxaveragebitrate=")) line += ";maxaveragebitrate=$AUDIO_MAX_BITRATE_BPS"
                lines[fmtpIdx] = line
            } else {
                val rtpmapIdx = lines.indexOfFirst { it.startsWith("a=rtpmap:$opusPayload ") }
                if (rtpmapIdx >= 0) {
                    lines.add(
                        rtpmapIdx + 1,
                        "a=fmtp:$opusPayload minptime=10;ptime=20;useinbandfec=1;usedtx=0;cbr=0;stereo=0;sprop-stereo=0;maxaveragebitrate=$AUDIO_MAX_BITRATE_BPS"
                    )
                }
            }
        }

        // 2. Prioritize ultra-low-latency hardware codecs (VP8 & H.264 Baseline) + adaptive bitrate bounds
        if (isVideoCall) {
            val mVideoIdx = lines.indexOfFirst { it.startsWith("m=video ") }
            if (mVideoIdx >= 0) {
                // Reorder video payload types: VP8 & H.264 Baseline first to avoid slow software VP9/AV1 lag
                val vp8Payloads = lines.mapNotNull { line ->
                    if (line.startsWith("a=rtpmap:") && line.contains("VP8/90000", ignoreCase = true)) {
                        line.substringAfter("a=rtpmap:").substringBefore(" ")
                    } else null
                }
                val h264Payloads = lines.mapNotNull { line ->
                    if (line.startsWith("a=rtpmap:") && line.contains("H264/90000", ignoreCase = true)) {
                        line.substringAfter("a=rtpmap:").substringBefore(" ")
                    } else null
                }
                val preferredPayloads = (vp8Payloads + h264Payloads).distinct()
                if (preferredPayloads.isNotEmpty()) {
                    val parts = lines[mVideoIdx].split(" ").toMutableList()
                    if (parts.size > 4) {
                        val header = parts.subList(0, 3)
                        val existing = parts.subList(3, parts.size)
                        val prioritized = preferredPayloads.filter { it in existing }
                        val rest = existing.filter { it !in prioritized }
                        lines[mVideoIdx] = (header + prioritized + rest).joinToString(" ")
                    }
                }

                val nextMediaIdx = lines.drop(mVideoIdx + 1).indexOfFirst { it.startsWith("m=") }
                    .let { if (it < 0) lines.size else mVideoIdx + 1 + it }
                val existingBIdx = (mVideoIdx + 1 until nextMediaIdx).firstOrNull { lines[it].startsWith("b=AS:") }
                val targetBandLine = "b=AS:${VIDEO_MAX_BITRATE_BPS / 1000}"
                if (existingBIdx != null) {
                    lines[existingBIdx] = targetBandLine
                } else {
                    val cLineIdx = (mVideoIdx + 1 until nextMediaIdx).firstOrNull { lines[it].startsWith("c=") }
                    lines.add((cLineIdx ?: mVideoIdx) + 1, targetBandLine)
                }
            }

            val videoPayloads = lines.mapNotNull { line ->
                if (line.startsWith("a=rtpmap:") &&
                    (line.contains("VP8/90000", ignoreCase = true) ||
                        line.contains("VP9/90000", ignoreCase = true) ||
                        line.contains("H264/90000", ignoreCase = true))
                ) {
                    line.substringAfter("a=rtpmap:").substringBefore(" ")
                } else {
                    null
                }
            }
            val adaptiveParams =
                "x-google-min-bitrate=${VIDEO_MIN_BITRATE_BPS / 1000};" +
                    "x-google-start-bitrate=$VIDEO_START_BITRATE_KBPS;" +
                    "x-google-max-bitrate=${VIDEO_MAX_BITRATE_BPS / 1000}"

            videoPayloads.forEach { pt ->
                val prefix = "a=fmtp:$pt "
                val idx = lines.indexOfFirst { it.startsWith(prefix) }
                if (idx >= 0) {
                    if (!lines[idx].contains("x-google-max-bitrate=")) {
                        lines[idx] = "${lines[idx]};$adaptiveParams"
                    }
                } else {
                    val rtpmapIdx = lines.indexOfFirst { it.startsWith("a=rtpmap:$pt ") }
                    if (rtpmapIdx >= 0) {
                        lines.add(rtpmapIdx + 1, "a=fmtp:$pt $adaptiveParams")
                    }
                }
            }
        }

        return lines.joinToString("\r\n")
    }

    fun createOffer(iceRestart: Boolean = false, onOfferCreated: (String) -> Unit) {
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
            if (iceRestart) {
                mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
            }
        }
        pc.createOffer(object : SimpleSdpObserver("createOffer") {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (released || desc == null) return
                val tuned = SessionDescription(desc.type, tuneMediaSdp(desc.description))
                val localFp = E2eeCryptoManager.extractDtlsFingerprint(tuned.description)
                pc.setLocalDescription(object : SimpleSdpObserver("setLocalOffer") {
                    override fun onSetSuccess() {
                        if (!released) {
                            if (!localFp.isNullOrBlank()) {
                                _state.value = _state.value.copy(localDtlsFingerprint = localFp)
                            }
                            tuneSenderBitrates()
                            postMain { onOfferCreated(tuned.description) }
                        }
                    }
                }, tuned)
            }
        }, constraints)
    }

    fun handleRemoteOfferAndCreateAnswer(
        remoteSdpOffer: String,
        onAnswerCreated: (String) -> Unit
    ) {
        val pc = peerConnection ?: return
        val remoteFp = E2eeCryptoManager.extractDtlsFingerprint(remoteSdpOffer)
        val offerDesc = SessionDescription(SessionDescription.Type.OFFER, remoteSdpOffer)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteOffer") {
            override fun onSetSuccess() {
                if (released) return
                if (!remoteFp.isNullOrBlank()) {
                    _state.value = _state.value.copy(remoteDtlsFingerprint = remoteFp)
                }
                drainPendingRemoteCandidates()
                refreshRemoteVideoTrackFromTransceivers()
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver("createAnswer") {
                    override fun onCreateSuccess(answerDesc: SessionDescription?) {
                        if (released || answerDesc == null) return
                        val tuned = SessionDescription(answerDesc.type, tuneMediaSdp(answerDesc.description))
                        val localFp = E2eeCryptoManager.extractDtlsFingerprint(tuned.description)
                        pc.setLocalDescription(object : SimpleSdpObserver("setLocalAnswer") {
                            override fun onSetSuccess() {
                                if (!released) {
                                    if (!localFp.isNullOrBlank()) {
                                        _state.value = _state.value.copy(localDtlsFingerprint = localFp)
                                    }
                                    tuneSenderBitrates()
                                    postMain { onAnswerCreated(tuned.description) }
                                }
                            }
                        }, tuned)
                    }
                }, constraints)
            }
        }, offerDesc)
    }

    fun setRemoteAnswer(remoteSdpAnswer: String) {
        if (released) return
        val pc = peerConnection ?: return
        val remoteFp = E2eeCryptoManager.extractDtlsFingerprint(remoteSdpAnswer)
        val answerDesc = SessionDescription(SessionDescription.Type.ANSWER, remoteSdpAnswer)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteAnswer") {
            override fun onSetSuccess() {
                if (released) return
                if (!remoteFp.isNullOrBlank()) {
                    _state.value = _state.value.copy(remoteDtlsFingerprint = remoteFp)
                }
                drainPendingRemoteCandidates()
                refreshRemoteVideoTrackFromTransceivers()
                tuneSenderBitrates()
            }
        }, answerDesc)
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, sdp: String) {
        if (released || sdp.isBlank()) return
        val key = "$sdpMid|$sdpMLineIndex|$sdp"
        val candidate = IceCandidate(sdpMid, sdpMLineIndex, sdp)
        val shouldAddNow = synchronized(iceLock) {
            if (!addedCandidateKeys.add(key)) return
            if (!remoteDescriptionSet) {
                pendingRemoteCandidates.add(candidate)
                false
            } else {
                true
            }
        }
        if (shouldAddNow) {
            runCatching { peerConnection?.addIceCandidate(candidate) }
            _state.value = _state.value.copy(
                remoteCandidatesAdded = _state.value.remoteCandidatesAdded + 1
            )
        }
    }

    private fun drainPendingRemoteCandidates() {
        val pc = peerConnection ?: return
        val toAdd = synchronized(iceLock) {
            remoteDescriptionSet = true
            val snapshot = pendingRemoteCandidates.toList()
            pendingRemoteCandidates.clear()
            snapshot
        }
        var added = 0
        for (c in toAdd) {
            runCatching { pc.addIceCandidate(c) }
            added++
        }
        if (added > 0) {
            _state.value = _state.value.copy(
                remoteCandidatesAdded = _state.value.remoteCandidatesAdded + added
            )
        }
    }

    fun setMicMuted(muted: Boolean) {
        micMutedState = muted
        runCatching { localAudioTrack?.setEnabled(!muted) }
        runCatching { audioDeviceModule?.setMicrophoneMute(muted) }
    }

    fun setCameraEnabled(enabled: Boolean) {
        if (released || !isVideoCall) return
        desiredCameraEnabled = enabled
        runCatching { localVideoTrack?.setEnabled(enabled) }
        _state.value = _state.value.copy(isCameraEnabled = enabled)
        cameraExecutor.execute {
            if (released) return@execute
            if (enabled) {
                if (!cameraPermissionReady) return@execute
                val enumerator = cameraEnumerator ?: createCameraEnumerator().also { cameraEnumerator = it }
                val dev = pickCameraDevice(enumerator, desiredFrontCamera) ?: currentCameraDevice
                if (dev != null) openAndStartCapturerOnCameraThread(dev)
            } else {
                cancelFirstFrameWatchdog()
                if (cameraCapturing) {
                    runCatching { videoCapturer?.stopCapture() }
                    cameraCapturing = false
                }
            }
        }
    }

    fun switchCamera() {
        if (released || !isVideoCall || !desiredCameraEnabled || !cameraPermissionReady) return
        if (!isSwitchingCamera.compareAndSet(false, true)) return

        _state.value = _state.value.copy(isSwitchingCamera = true)
        val targetFront = !desiredFrontCamera
        desiredFrontCamera = targetFront

        cameraExecutor.execute {
            try {
                if (released) return@execute
                val enumerator = cameraEnumerator ?: createCameraEnumerator().also { cameraEnumerator = it }
                val targetDevice = pickCameraDevice(enumerator, preferFront = targetFront)
                if (targetDevice != null) {
                    openAndStartCapturerOnCameraThread(targetDevice, forceRestart = true)
                } else {
                    _state.value = _state.value.copy(isSwitchingCamera = false)
                }
            } finally {
                isSwitchingCamera.set(false)
                _state.value = _state.value.copy(isSwitchingCamera = false)
            }
        }
    }

    fun release() {
        if (released) return
        released = true
        cancelFirstFrameWatchdog()
        mainHandler.removeCallbacksAndMessages(null)
        probedRemoteTrack?.let { track ->
            runCatching { track.removeSink(remoteFrameProbeSink) }
        }
        probedRemoteTrack = null
        _state.value = _state.value.copy(
            localVideoTrack = null,
            remoteVideoTrack = null,
            isSwitchingCamera = false
        )
        runCatching { cameraExecutor.shutdownNow() }
        runCatching { if (cameraCapturing) videoCapturer?.stopCapture() }
        cameraCapturing = false
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        runCatching { localVideoTrack?.dispose() }
        localVideoTrack = null
        runCatching { videoSource?.dispose() }
        videoSource = null
        runCatching { surfaceTextureHelper?.stopListening() }
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
        runCatching { peerConnectionFactory?.dispose() }
        peerConnectionFactory = null
        runCatching { audioDeviceModule?.release() }
        audioDeviceModule = null
        runCatching { eglBase.release() }
    }

    private open class SimpleSdpObserver(private val label: String) : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) {
            Log.e(WEBRTC_TAG, "$label createFailure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.e(WEBRTC_TAG, "$label setFailure: $error")
        }
    }
}
