package com.example.media

import android.content.Context
import android.media.AudioFormat
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Log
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
private const val TARGET_CAPTURE_WIDTH = 640
private const val TARGET_CAPTURE_HEIGHT = 480
private const val TARGET_CAPTURE_FPS = 30
private const val FIRST_FRAME_WATCHDOG_MS = 2400L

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
    val cameraError: String? = null,
    val errorMessage: String? = null
)

/**
 * Peer-to-peer WebRTC audio & video engine tuned for universal Android device compatibility:
 * - Uses DefaultVideoEncoderFactory & DefaultVideoDecoderFactory backed by shared EglBase context
 *   so hardware codecs and software VP8/VP9 fallbacks negotiate cleanly across all chipsets.
 * - Always attaches a sendrecv VideoTrack on video calls so SDP never deadlocks in recvonly mode
 *   even if camera permission is granted just after call setup.
 * - Picks a real hardware-supported capture resolution/FPS from CameraEnumerator and monitors
 *   actual VideoFrame delivery via CapturerObserver.
 * - Automatic Camera2 -> Camera1 (NV21 non-texture buffer) fallback with a fresh SurfaceTextureHelper
 *   if Camera2 HAL stalls or errors on any OEM device.
 */
class WebRtcCallEngine(
    context: Context,
    private val isVideoCall: Boolean,
    private val canCaptureCamera: Boolean,
    private val onLocalIceCandidate: (IceCandidate) -> Unit,
    private val onIceConnected: () -> Unit,
    private val onIceDisconnectedOrFailed: (String) -> Unit
) {
    companion object {
        private val factoryInitialized = AtomicBoolean(false)

        val ICE_SERVERS: List<PeerConnection.IceServer> = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.relay.metered.ca:80").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:80")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443?transport=tcp")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turns:openrelay.metered.ca:443?transport=tcp")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer()
        )
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    val eglBase: EglBase = EglBase.create()

    private val _state = MutableStateFlow(WebRtcCallState(isCameraEnabled = isVideoCall && canCaptureCamera))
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
        refreshRemoteVideoTrackFromTransceivers()
        mainHandler.postDelayed({ refreshRemoteVideoTrackFromTransceivers() }, 400L)
        mainHandler.postDelayed({ refreshRemoteVideoTrackFromTransceivers() }, 1400L)
        if (connectedNotified.compareAndSet(false, true)) {
            postMain { onIceConnected() }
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
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
                PeerConnectionFactory.initialize(initOptions)
            }

            val adm = JavaAudioDeviceModule.builder(appContext)
                .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                .setAudioFormat(AudioFormat.ENCODING_PCM_16BIT)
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
            audioDeviceModule = adm

            // DefaultVideoEncoderFactory/DecoderFactory provide hardware + automatic software VP8/VP9 fallback
            // sharing our EglBase context for zero-copy texture + I420 compatibility across all Android chipsets.
            val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, false)
            val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)

            val factory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
            peerConnectionFactory = factory

            val rtcConfig = PeerConnection.RTCConfiguration(ICE_SERVERS).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
                rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
                tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.ENABLED
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
                iceTransportsType = PeerConnection.IceTransportsType.ALL
                iceCandidatePoolSize = 4
            }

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
                    Log.d(WEBRTC_TAG, "ICE state -> $newState")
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
                    }
                }

                override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
                override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
                override fun onAddStream(stream: MediaStream?) {
                    if (released) return
                    stream?.audioTracks?.forEach {
                        it.setEnabled(true)
                        it.setVolume(1.0)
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
        }
        val aSource = factory.createAudioSource(audioConstraints)
        val aTrack = factory.createAudioTrack("uchat_audio_0", aSource).apply {
            setEnabled(true)
            setVolume(1.0)
        }
        audioSource = aSource
        localAudioTrack = aTrack
        pc.addTrack(aTrack, listOf("uchat_stream"))

        if (isVideoCall) {
            // ALWAYS create & attach local VideoSource + VideoTrack on video calls so SDP
            // always negotiates sendrecv on both caller and callee (never stuck in recvonly).
            val vSource = factory.createVideoSource(false)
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
    }

    /**
     * Starts camera capture immediately when CAMERA permission is granted after engine startup,
     * feeding straight into the already-attached sendrecv VideoSource (no SDP renegotiation needed).
     */
    fun enableCameraAfterPermissionGranted() {
        if (released || !isVideoCall) return
        cameraPermissionReady = true
        desiredCameraEnabled = true
        localVideoTrack?.setEnabled(true)
        _state.value = _state.value.copy(isCameraEnabled = true, cameraError = null)
        if (!cameraCapturing) {
            startCameraCaptureAsync()
        }
    }

    fun retryCamera() {
        if (released || !isVideoCall || !cameraPermissionReady) return
        desiredCameraEnabled = true
        localVideoTrack?.setEnabled(true)
        _state.value = _state.value.copy(isCameraEnabled = true, cameraError = null)
        // Flip fallback mode on manual retry so if Camera2 failed, Camera1 NV21 is tried right away
        if (!firstFrameSeenForCurrentSession) {
            useCamera1Fallback = !useCamera1Fallback
            cameraEnumerator = null
        }
        startCameraCaptureAsync()
    }

    private fun startCameraCaptureAsync() {
        if (released || !isVideoCall || !cameraPermissionReady || !desiredCameraEnabled) return
        cameraExecutor.execute {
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
            openAndStartCapturerOnCameraThread(chosenDevice)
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
                    openAndStartCapturerOnCameraThread(targetDevice)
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
            Log.d(WEBRTC_TAG, "Local camera first real frame captured (gen=$gen, cam1=$useCamera1Fallback)")
        }
    }

    private fun createCameraEnumerator(): CameraEnumerator =
        if (!useCamera1Fallback && Camera2Enumerator.isSupported(appContext)) {
            Camera2Enumerator(appContext)
        } else {
            useCamera1Fallback = true
            // captureToTexture = false uses CPU NV21 buffers — universal fallback when Camera2/OES stalls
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
            return Triple(TARGET_CAPTURE_WIDTH, TARGET_CAPTURE_HEIGHT, TARGET_CAPTURE_FPS)
        }
        val best = formats.minByOrNull { fmt ->
            val maxFps = (fmt.framerate.max / 1000).coerceAtLeast(15)
            val widthPenalty = abs(fmt.width - TARGET_CAPTURE_WIDTH)
            val heightPenalty = abs(fmt.height - TARGET_CAPTURE_HEIGHT)
            val fpsPenalty = if (maxFps >= 24) 0 else 400
            widthPenalty + heightPenalty + fpsPenalty
        } ?: return Triple(TARGET_CAPTURE_WIDTH, TARGET_CAPTURE_HEIGHT, TARGET_CAPTURE_FPS)

        val chosenFps = ((best.framerate.max / 1000).coerceIn(15, 30))
        return Triple(best.width, best.height, chosenFps)
    }

    private fun openAndStartCapturerOnCameraThread(deviceName: String) {
        if (released) return
        val enumerator = cameraEnumerator ?: createCameraEnumerator().also { cameraEnumerator = it }
        val vSource = videoSource ?: return

        cancelFirstFrameWatchdog()
        val gen = captureGeneration.incrementAndGet()
        firstFrameSeenForCurrentSession = false

        // Always stop & dispose previous capturer AND previous SurfaceTextureHelper cleanly
        // so SurfaceTextureHelper never throws "listener has already been set".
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
            Log.e(WEBRTC_TAG, "SurfaceTextureHelper.create returned null!")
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
                    Log.d(WEBRTC_TAG, "onCapturerStarted(success=$success, gen=$gen, cam1=$useCamera1Fallback)")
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
            Log.d(WEBRTC_TAG, "Starting capture on $deviceName at ${w}x${h}@${fps}fps (cam1=$useCamera1Fallback)")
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
            openAndStartCapturerOnCameraThread(targetDevice)
        }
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
                pc.setLocalDescription(object : SimpleSdpObserver("setLocalOffer") {
                    override fun onSetSuccess() {
                        if (!released) postMain { onOfferCreated(desc.description) }
                    }
                }, desc)
            }
        }, constraints)
    }

    fun handleRemoteOfferAndCreateAnswer(
        remoteSdpOffer: String,
        onAnswerCreated: (String) -> Unit
    ) {
        val pc = peerConnection ?: return
        val offerDesc = SessionDescription(SessionDescription.Type.OFFER, remoteSdpOffer)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteOffer") {
            override fun onSetSuccess() {
                if (released) return
                drainPendingRemoteCandidates()
                refreshRemoteVideoTrackFromTransceivers()
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver("createAnswer") {
                    override fun onCreateSuccess(answerDesc: SessionDescription?) {
                        if (released || answerDesc == null) return
                        pc.setLocalDescription(object : SimpleSdpObserver("setLocalAnswer") {
                            override fun onSetSuccess() {
                                if (!released) postMain { onAnswerCreated(answerDesc.description) }
                            }
                        }, answerDesc)
                    }
                }, constraints)
            }
        }, offerDesc)
    }

    fun setRemoteAnswer(remoteSdpAnswer: String) {
        if (released) return
        val pc = peerConnection ?: return
        val answerDesc = SessionDescription(SessionDescription.Type.ANSWER, remoteSdpAnswer)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteAnswer") {
            override fun onSetSuccess() {
                if (released) return
                drainPendingRemoteCandidates()
                refreshRemoteVideoTrackFromTransceivers()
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
                    openAndStartCapturerOnCameraThread(targetDevice)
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
