package com.example.ui.components

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.PixelCopy
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.video.VideoTransferManager
import com.example.media.VideoMediaHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

private val PLAYBACK_SPEEDS = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.5f, 0.75f)
private const val DOUBLE_TAP_SEEK_MS = 10_000

data class FullScreenVideoPayload(
    val title: String,
    val subtitle: String,
    val caption: String = "",
    val localFile: File,
    val displayName: String? = null,
    val onSaveToGallery: (() -> Unit)? = null,
    val onForward: (() -> Unit)? = null
)

/**
 * Activity-root controller for the full-screen video player so pure black extends
 * edge-to-edge behind permanent 3-button wire navigation bars on all Android ROMs.
 */
object FullScreenVideoPlayerController {
    private val _current = mutableStateOf<FullScreenVideoPayload?>(null)
    val current: FullScreenVideoPayload? get() = _current.value

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    fun show(payload: FullScreenVideoPayload) {
        _current.value = payload
    }

    fun dismiss() {
        _current.value = null
    }

    fun onPipModeChanged(inPip: Boolean) {
        _isInPipMode.value = inPip
    }
}

@Composable
fun FullScreenVideoPlayerHost() {
    val payload = FullScreenVideoPlayerController.current ?: return
    FullScreenVideoPlayerContent(
        payload = payload,
        onDismiss = { FullScreenVideoPlayerController.dismiss() }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullScreenVideoPlayerContent(
    payload: FullScreenVideoPayload,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { VideoTransferManager.ensureInitialized(context) }

    val ambientModeEnabled by VideoTransferManager.ambientModeEnabled.collectAsStateWithLifecycle()
    val loopVideoEnabled by VideoTransferManager.loopVideoEnabled.collectAsStateWithLifecycle()
    val stableAudioEnabled by VideoTransferManager.stableAudioEnabled.collectAsStateWithLifecycle()
    val isInPipMode by FullScreenVideoPlayerController.isInPipMode.collectAsStateWithLifecycle()

    var showChrome by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(0) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    var speedIndex by remember { mutableIntStateOf(0) }
    val playbackSpeed = PLAYBACK_SPEEDS[speedIndex]

    var isLandscapeFullscreen by remember { mutableStateOf(false) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }

    // Double-tap ±10s visual feedback
    var seekFeedbackSide by remember { mutableIntStateOf(0) } // -1 left, +1 right, 0 none
    var seekFeedbackAmountSec by remember { mutableIntStateOf(10) }
    var seekFeedbackTick by remember { mutableIntStateOf(0) }

    var surfaceViewRef by remember { mutableStateOf<SurfaceView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var loudnessEnhancerRef by remember { mutableStateOf<LoudnessEnhancer?>(null) }

    // Live 4-quadrant Ambient Mode colors synced naturally to the video's outer edges
    var ambientColors by remember(payload.localFile.absolutePath) {
        mutableStateOf<AmbientEdgeColors?>(null)
    }
    var rotationDeg by remember(payload.localFile.absolutePath) { mutableIntStateOf(0) }
    LaunchedEffect(payload.localFile.absolutePath) {
        val upright = withContext(Dispatchers.IO) {
            VideoMediaHelper.readUprightDimensions(payload.localFile)
        }
        if (upright != null) {
            videoWidth = upright.first
            videoHeight = upright.second
            rotationDeg = upright.third
        } else {
            val thumb = VideoMediaHelper.thumbnailFileForVideo(payload.localFile)
            if (thumb.exists()) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(thumb.absolutePath, opts)
                    if (opts.outWidth > 0 && opts.outHeight > 0) {
                        videoWidth = opts.outWidth
                        videoHeight = opts.outHeight
                    }
                }
            }
        }
        ambientColors = extractInitialAmbientColors(payload.localFile)
    }

    // Real-time ambient color syncing from the live video frame with gentle temporal smoothing
    LaunchedEffect(ambientModeEnabled, isPrepared, isPlaying, isInPipMode, surfaceViewRef, payload.localFile.absolutePath) {
        if (!ambientModeEnabled || !isPrepared || isInPipMode) return@LaunchedEffect
        val sampleHandler = Handler(Looper.getMainLooper())
        while (ambientModeEnabled && isPrepared && !isInPipMode) {
            val liveSample = sampleLiveAmbientColors(
                surfaceView = surfaceViewRef,
                videoFile = payload.localFile,
                positionMs = positionMs.toLong(),
                handler = sampleHandler
            )
            if (liveSample != null) {
                ambientColors = blendAmbientColors(ambientColors, liveSample, factor = 0.42f)
            }
            delay(if (isPlaying) 320L else 900L)
        }
    }

    val animSpec = tween<Color>(durationMillis = 720, easing = FastOutSlowInEasing)
    val smoothLeftTop by animateColorAsState(
        targetValue = ambientColors?.leftTop ?: Color.Black,
        animationSpec = animSpec,
        label = "ambient_left_top"
    )
    val smoothLeftBottom by animateColorAsState(
        targetValue = ambientColors?.leftBottom ?: Color.Black,
        animationSpec = animSpec,
        label = "ambient_left_bottom"
    )
    val smoothRightTop by animateColorAsState(
        targetValue = ambientColors?.rightTop ?: Color.Black,
        animationSpec = animSpec,
        label = "ambient_right_top"
    )
    val smoothRightBottom by animateColorAsState(
        targetValue = ambientColors?.rightBottom ?: Color.Black,
        animationSpec = animSpec,
        label = "ambient_right_bottom"
    )

    val naturalAspectRatio = if (videoWidth > 0 && videoHeight > 0) {
        (videoWidth.toFloat() / videoHeight.toFloat()).coerceIn(0.45f, 2.35f)
    } else {
        9f / 16f
    }
    val isLandscapeVideo = naturalAspectRatio >= 1.22f

    val view = LocalView.current
    val activity = remember(context) { context.findVideoActivity() }

    // Back exits landscape fullscreen or settings first, then dismisses the player
    BackHandler(enabled = true) {
        when {
            showSettingsSheet -> showSettingsSheet = false
            isLandscapeFullscreen -> isLandscapeFullscreen = false
            else -> onDismiss()
        }
    }

    // Apply pure-black edge-to-edge system bars and restore cleanly on exit
    DisposableEffect(view, activity) {
        val activityWindow = activity?.window ?: view.context.findVideoActivityWindow()
        val actController = activityWindow?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val prevLightStatus = actController?.isAppearanceLightStatusBars
        val prevLightNav = actController?.isAppearanceLightNavigationBars
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        @Suppress("DEPRECATION")
        val prevStatusColor = activityWindow?.statusBarColor
        @Suppress("DEPRECATION")
        val prevNavColor = activityWindow?.navigationBarColor

        activityWindow?.let { w ->
            WindowCompat.setDecorFitsSystemWindows(w, false)
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            @Suppress("DEPRECATION")
            w.clearFlags(
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                    WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
            )
            @Suppress("DEPRECATION")
            w.statusBarColor = android.graphics.Color.BLACK
            @Suppress("DEPRECATION")
            w.navigationBarColor = android.graphics.Color.BLACK
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                w.navigationBarDividerColor = android.graphics.Color.BLACK
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                w.isStatusBarContrastEnforced = false
                w.isNavigationBarContrastEnforced = false
            }
            val ctrl = WindowCompat.getInsetsController(w, w.decorView)
            ctrl.isAppearanceLightStatusBars = false
            ctrl.isAppearanceLightNavigationBars = false
        }

        onDispose {
            runCatching { loudnessEnhancerRef?.release() }
            loudnessEnhancerRef = null
            runCatching {
                mediaPlayerRef?.stop()
            }
            runCatching {
                mediaPlayerRef?.release()
            }
            mediaPlayerRef = null
            surfaceViewRef = null
            activity?.requestedOrientation = prevOrientation
            activityWindow?.let { w ->
                val ctrl = WindowCompat.getInsetsController(w, w.decorView)
                ctrl.show(WindowInsetsCompat.Type.systemBars())
                @Suppress("DEPRECATION")
                if (prevStatusColor != null) w.statusBarColor = prevStatusColor
                @Suppress("DEPRECATION")
                if (prevNavColor != null) w.navigationBarColor = prevNavColor
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    w.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
                }
            }
            if (prevLightStatus != null) actController.isAppearanceLightStatusBars = prevLightStatus
            if (prevLightNav != null) actController.isAppearanceLightNavigationBars = prevLightNav
        }
    }

    // Handle Landscape Fullscreen orientation & immersive system bars
    LaunchedEffect(isLandscapeFullscreen, isInPipMode) {
        val w = activity?.window ?: return@LaunchedEffect
        val ctrl = WindowCompat.getInsetsController(w, w.decorView)
        if (isLandscapeFullscreen && !isInPipMode) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ctrl.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Live apply Loop toggle
    LaunchedEffect(loopVideoEnabled, mediaPlayerRef) {
        runCatching { mediaPlayerRef?.isLooping = loopVideoEnabled }
    }

    // Live apply Stable Audio (LoudnessEnhancer leveling)
    LaunchedEffect(stableAudioEnabled, mediaPlayerRef) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        runCatching {
            if (loudnessEnhancerRef == null) {
                loudnessEnhancerRef = LoudnessEnhancer(mp.audioSessionId)
            }
            loudnessEnhancerRef?.setTargetGain(if (stableAudioEnabled) 450 else 0)
            loudnessEnhancerRef?.enabled = stableAudioEnabled
        }
    }

    // Live apply Playback Speed
    LaunchedEffect(playbackSpeed, isPrepared, mediaPlayerRef) {
        if (!isPrepared) return@LaunchedEffect
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params = mp.playbackParams
                params.speed = playbackSpeed
                mp.playbackParams = params
                if (!isPlaying) {
                    mp.pause()
                }
            }
        }
    }

    // Progress polling while playing
    LaunchedEffect(isPrepared, isPlaying, isScrubbing) {
        while (isPrepared && isPlaying && !isScrubbing) {
            mediaPlayerRef?.let { mp ->
                runCatching {
                    positionMs = mp.currentPosition.coerceAtLeast(0)
                    if (!loopVideoEnabled && !mp.isPlaying && durationMs > 0 && positionMs >= durationMs - 250) {
                        isPlaying = false
                    }
                }
            }
            delay(160L)
        }
    }

    // Auto-hide controls after 3.5s while playing
    LaunchedEffect(showChrome, isPlaying, showSettingsSheet, isScrubbing, interactionTick) {
        if (showChrome && isPlaying && !showSettingsSheet && !isScrubbing && !isInPipMode) {
            delay(3_500L)
            showChrome = false
        }
    }

    // Clear double-tap ±10s ripple feedback after 750ms
    LaunchedEffect(seekFeedbackTick) {
        if (seekFeedbackSide != 0) {
            delay(750L)
            seekFeedbackSide = 0
            seekFeedbackAmountSec = 10
        }
    }

    fun triggerSeekBy(deltaMs: Int) {
        val mp = mediaPlayerRef ?: return
        if (!isPrepared || durationMs <= 0) return
        val nextPos = runCatching { (mp.currentPosition + deltaMs).coerceIn(0, durationMs) }.getOrNull() ?: return
        runCatching { mp.seekTo(nextPos) }
        positionMs = nextPos
        val side = if (deltaMs < 0) -1 else 1
        seekFeedbackAmountSec = if (seekFeedbackSide == side) (seekFeedbackAmountSec + 10).coerceAtMost(60) else 10
        seekFeedbackSide = side
        seekFeedbackTick++
    }

    fun enterPip() {
        val act = activity ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            !act.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            Toast.makeText(context, "Picture-in-Picture is not supported on this device.", Toast.LENGTH_SHORT).show()
            return
        }
        val clampedRatio = naturalAspectRatio.coerceIn(0.45f, 2.35f)
        val pipW = (clampedRatio * 1000f).toInt().coerceAtLeast(100)
        val pipH = 1000
        showSettingsSheet = false
        showChrome = false
        runCatching {
            val builder = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(pipW, pipH))
            act.enterPictureInPictureMode(builder.build())
        }.onFailure {
            Toast.makeText(context, "Could not start Picture-in-Picture.", Toast.LENGTH_SHORT).show()
        }
    }

    val safeTopDp = if (isLandscapeFullscreen || isInPipMode) 0.dp else rememberSafeStatusBarTopDp()
    val safeBottomDp = if (isLandscapeFullscreen || isInPipMode) 0.dp else rememberSafeNavigationBarBottomDp()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isPrepared, durationMs, isInPipMode) {
                if (isInPipMode) return@pointerInput
                detectTapGestures(
                    onTap = {
                        if (showSettingsSheet) {
                            showSettingsSheet = false
                        } else {
                            showChrome = !showChrome
                            if (showChrome) interactionTick++
                        }
                    },
                    onDoubleTap = { offset ->
                        if (showSettingsSheet) return@detectTapGestures
                        if (offset.x < size.width / 2f) {
                            triggerSeekBy(-DOUBLE_TAP_SEEK_MS)
                        } else {
                            triggerSeekBy(DOUBLE_TAP_SEEK_MS)
                        }
                    }
                )
            }
            .testTag("fullscreen_video_player")
    ) {
        // Subtle, true-to-video cinema Ambient Mode matched to all 4 outer video edge quadrants
        if (ambientModeEnabled && ambientColors != null && !isInPipMode) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val radius = maxOf(w, h) * 0.56f

                // 4 balanced quadrant radial blooms (no heavy stacked wash — stays deep, rich, and accurate)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(smoothLeftTop.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(w * 0.08f, h * 0.24f),
                        radius = radius
                    ),
                    center = Offset(w * 0.08f, h * 0.24f),
                    radius = radius
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(smoothLeftBottom.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(w * 0.08f, h * 0.76f),
                        radius = radius
                    ),
                    center = Offset(w * 0.08f, h * 0.76f),
                    radius = radius
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(smoothRightTop.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(w * 0.92f, h * 0.24f),
                        radius = radius
                    ),
                    center = Offset(w * 0.92f, h * 0.24f),
                    radius = radius
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(smoothRightBottom.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(w * 0.92f, h * 0.76f),
                        radius = radius
                    ),
                    center = Offset(w * 0.92f, h * 0.76f),
                    radius = radius
                )

                // Soft dark outer vignette so corners stay moody and video stays crisp
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.36f)
                        ),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = maxOf(w, h) * 0.72f
                    )
                )
            }
        }

        // Video surface sized strictly to its upright aspect ratio (never stretches or rotates sideways)
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    surfaceViewRef = this
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            val mp = mediaPlayerRef
                            if (mp != null) {
                                runCatching { mp.setDisplay(holder) }
                                return
                            }
                            runCatching {
                                val player = MediaPlayer().apply {
                                    setDataSource(ctx, Uri.fromFile(payload.localFile))
                                    setDisplay(holder)
                                    setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT)
                                    isLooping = loopVideoEnabled
                                    setOnPreparedListener { p ->
                                        mediaPlayerRef = p
                                        p.isLooping = loopVideoEnabled
                                        // Only adopt MediaPlayer dimensions if MediaMetadataRetriever couldn't read upright ones
                                        if (videoWidth == 0 || videoHeight == 0) {
                                            val rawW = p.videoWidth
                                            val rawH = p.videoHeight
                                            if (rawW > 0 && rawH > 0) {
                                                if (rotationDeg == 90 || rotationDeg == 270) {
                                                    videoWidth = rawH
                                                    videoHeight = rawW
                                                } else {
                                                    videoWidth = rawW
                                                    videoHeight = rawH
                                                }
                                            }
                                        }
                                        runCatching {
                                            loudnessEnhancerRef?.release()
                                            val enhancer = LoudnessEnhancer(p.audioSessionId)
                                            enhancer.setTargetGain(if (stableAudioEnabled) 450 else 0)
                                            enhancer.enabled = stableAudioEnabled
                                            loudnessEnhancerRef = enhancer
                                        }
                                        durationMs = p.duration.coerceAtLeast(0)
                                        isPrepared = true
                                        p.start()
                                        isPlaying = true
                                    }
                                    setOnCompletionListener {
                                        if (!loopVideoEnabled) {
                                            isPlaying = false
                                            positionMs = durationMs
                                            showChrome = true
                                        }
                                    }
                                    setOnErrorListener { _, _, _ ->
                                        playbackError = "Unable to play this video format on your device."
                                        isPrepared = false
                                        isPlaying = false
                                        true
                                    }
                                    prepareAsync()
                                }
                                mediaPlayerRef = player
                            }.onFailure {
                                playbackError = "Unable to play this video format on your device."
                            }
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            // Layout aspectRatio already guarantees exact upright proportions
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            runCatching { mediaPlayerRef?.setDisplay(null) }
                        }
                    })
                }
            },
            modifier = Modifier
                .align(Alignment.Center)
                .aspectRatio(naturalAspectRatio)
        )

        if (!isPrepared && playbackError == null) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .size(40.dp)
                    .align(Alignment.Center)
            )
        }

        playbackError?.let { errMsg ->
            Text(
                text = errMsg,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            )
        }

        // Upgraded YouTube/WhatsApp-style double-tap -10s / +10s curved ripple & sequential chevrons
        DoubleTapSeekOverlay(
            side = seekFeedbackSide,
            seconds = seekFeedbackAmountSec,
            tick = seekFeedbackTick,
            visible = seekFeedbackSide != 0 && !isInPipMode
        )

        // Center Play/Pause overlay
        AnimatedVisibility(
            visible = showChrome && isPrepared && !isInPipMode && !showSettingsSheet,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.56f),
                shape = CircleShape,
                modifier = Modifier
                    .size(72.dp)
                    .clickable {
                        val mp = mediaPlayerRef ?: return@clickable
                        runCatching {
                            if (mp.isPlaying) {
                                mp.pause()
                                isPlaying = false
                            } else {
                                if (durationMs > 0 && positionMs >= durationMs - 200) {
                                    mp.seekTo(0)
                                    positionMs = 0
                                }
                                mp.start()
                                isPlaying = true
                                interactionTick++
                            }
                        }
                    }
                    .testTag("video_player_play_pause_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause video" else "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
        }

        // Top Bar
        AnimatedVisibility(
            visible = showChrome && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (safeTopDp > 0.dp) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(safeTopDp)
                            .background(Color.Black.copy(alpha = 0.85f))
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.88f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (isLandscapeFullscreen) isLandscapeFullscreen = false else onDismiss()
                        },
                        modifier = Modifier.testTag("video_player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close video player",
                            tint = Color.White
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = payload.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (payload.subtitle.isNotBlank()) {
                            Text(
                                text = payload.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            showSettingsSheet = !showSettingsSheet
                            interactionTick++
                        },
                        modifier = Modifier.testTag("video_player_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Video playback settings",
                            tint = Color.White
                        )
                    }
                    if (payload.onSaveToGallery != null) {
                        IconButton(
                            onClick = { payload.onSaveToGallery.invoke() },
                            modifier = Modifier.testTag("video_player_save_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Save video to Gallery",
                                tint = Color.White
                            )
                        }
                    }
                    if (payload.onForward != null) {
                        IconButton(
                            onClick = {
                                onDismiss()
                                payload.onForward.invoke()
                            },
                            modifier = Modifier.testTag("video_player_forward_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Forward,
                                contentDescription = "Forward video",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Bottom Controls Bar (WhatsApp Screenshot 3 layout: time — slider — duration — speed — fullscreen)
        AnimatedVisibility(
            visible = showChrome && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f), Color.Black.copy(alpha = 0.96f))
                        )
                    )
                    .padding(start = 14.dp, end = 10.dp, top = 18.dp, bottom = safeBottomDp + 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (payload.caption.isNotBlank() && !isLandscapeFullscreen) {
                    Text(
                        text = payload.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                if (isPrepared && durationMs > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = formatPlayerTime(positionMs),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White
                        )
                        val sliderInteraction = remember { MutableInteractionSource() }
                        val sliderColors = SliderDefaults.colors(
                            thumbColor = Color(0xFF25D366),
                            activeTrackColor = Color(0xFF25D366),
                            inactiveTrackColor = Color.White.copy(alpha = 0.34f)
                        )
                        Slider(
                            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                            onValueChange = { next ->
                                isScrubbing = true
                                positionMs = next.toInt()
                            },
                            onValueChangeFinished = {
                                runCatching { mediaPlayerRef?.seekTo(positionMs) }
                                isScrubbing = false
                                interactionTick++
                            },
                            valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                            interactionSource = sliderInteraction,
                            colors = sliderColors,
                            thumb = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF25D366))
                                )
                            },
                            track = { sliderState ->
                                val fraction = ((sliderState.value - sliderState.valueRange.start) /
                                    (sliderState.valueRange.endInclusive - sliderState.valueRange.start)
                                        .coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.34f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0xFF25D366))
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_player_seek_slider")
                        )
                        Text(
                            text = formatPlayerTime(durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.90f)
                        )
                        // Speed selector chip (cycles 1.0x -> 1.25x -> 1.5x -> 2.0x -> 0.5x -> 0.75x)
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .widthIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    speedIndex = (speedIndex + 1) % PLAYBACK_SPEEDS.size
                                    interactionTick++
                                }
                                .testTag("video_player_speed_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = formatSpeedLabel(playbackSpeed),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (playbackSpeed != 1.0f) Color(0xFF25D366) else Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                        // Landscape Fullscreen button for 16:9 / landscape videos
                        if (isLandscapeVideo || isLandscapeFullscreen) {
                            IconButton(
                                onClick = {
                                    isLandscapeFullscreen = !isLandscapeFullscreen
                                    interactionTick++
                                },
                                modifier = Modifier.testTag("video_player_landscape_button")
                            ) {
                                Icon(
                                    imageVector = if (isLandscapeFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                    contentDescription = if (isLandscapeFullscreen) "Exit landscape fullscreen" else "Open landscape fullscreen",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Translucent dark playback Settings sheet/overlay — scrollable so it fits cleanly in landscape fullscreen
        AnimatedVisibility(
            visible = showSettingsSheet && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showSettingsSheet = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                val maxSheetHeight = (maxHeight * 0.88f).coerceAtLeast(220.dp)
                val sheetScrollState = rememberScrollState()
                Surface(
                    color = Color(0xFF161C22),
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .statusBarsPadding()
                        .heightIn(max = maxSheetHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                        .testTag("video_player_settings_sheet")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = (if (isLandscapeFullscreen) 12.dp else safeBottomDp + 16.dp))
                    ) {
                        // Pinned header row (always visible even when scrolling in landscape)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Playback settings",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            IconButton(
                                onClick = { showSettingsSheet = false },
                                modifier = Modifier.testTag("video_player_settings_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close playback settings",
                                    tint = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }

                        // Scrollable options list for short landscape screens
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(sheetScrollState),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            PlayerSettingToggleRow(
                                icon = Icons.Filled.AutoAwesome,
                                title = "Ambient mode",
                                subtitle = "Live glowing colors synced on both sides of the video",
                                checked = ambientModeEnabled,
                                testTag = "video_setting_ambient",
                                onCheckedChange = { VideoTransferManager.setAmbientModeEnabled(context, it) }
                            )
                            PlayerSettingToggleRow(
                                icon = Icons.Filled.Repeat,
                                title = "Loop video",
                                subtitle = "Replay automatically when finished",
                                checked = loopVideoEnabled,
                                testTag = "video_setting_loop",
                                onCheckedChange = { VideoTransferManager.setLoopVideoEnabled(context, it) }
                            )
                            PlayerSettingToggleRow(
                                icon = Icons.Filled.GraphicEq,
                                title = "Stable audio",
                                subtitle = "Balance quieter and louder sounds smoothly",
                                checked = stableAudioEnabled,
                                testTag = "video_setting_stable_audio",
                                onCheckedChange = { VideoTransferManager.setStableAudioEnabled(context, it) }
                            )
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { enterPip() }
                                    .padding(vertical = 12.dp, horizontal = 4.dp)
                                    .testTag("video_setting_pip"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PictureInPictureAlt,
                                    contentDescription = null,
                                    tint = Color(0xFF25D366),
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Picture-in-picture",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Keep watching in a floating mini player",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.68f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DoubleTapSeekOverlay(
    side: Int,
    seconds: Int,
    tick: Int,
    visible: Boolean
) {
    val rippleProgress = remember { Animatable(0f) }
    val chevronPhase = remember { Animatable(0f) }

    LaunchedEffect(tick) {
        if (side != 0) {
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        }
    }
    LaunchedEffect(tick) {
        if (side != 0) {
            chevronPhase.snapTo(0f)
            chevronPhase.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(110)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(if (side < 0) Alignment.CenterStart else Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(0.46f)
        ) {
            val isRewind = side < 0
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val centerX = if (isRewind) -size.width * 0.18f else size.width * 1.18f
                    val centerY = size.height / 2f
                    val maxRadius = maxOf(size.width * 1.18f, size.height * 0.52f)
                    val waveAlpha = (1f - rippleProgress.value * 0.55f).coerceIn(0f, 1f)

                    // Soft curved pill wash
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f * waveAlpha),
                        radius = maxRadius * 0.96f,
                        center = Offset(centerX, centerY)
                    )
                    // Expanding translucent ripple ring on each tap
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.26f * (1f - rippleProgress.value * 0.72f)),
                                Color.White.copy(alpha = 0.04f)
                            ),
                            center = Offset(centerX, centerY),
                            radius = (maxRadius * (0.28f + 0.72f * rippleProgress.value)).coerceAtLeast(1f)
                        ),
                        radius = maxRadius * (0.28f + 0.72f * rippleProgress.value),
                        center = Offset(centerX, centerY)
                    )
                }

                // Staggered animated triple chevrons + crisp seconds pill
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val phase = chevronPhase.value
                    Row(
                        horizontalArrangement = Arrangement.spacedBy((-8).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0 until 3) {
                            val order = if (isRewind) 2 - i else i
                            val peak = 0.18f + order * 0.22f
                            val dist = kotlin.math.abs(phase - peak)
                            val alpha = (1f - dist * 2.4f).coerceIn(0.28f, 1f)
                            Icon(
                                imageVector = if (isRewind) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = alpha),
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.50f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (isRewind) "-$seconds seconds" else "+$seconds seconds",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerSettingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) Color(0xFF25D366) else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF25D366),
                checkedBorderColor = Color(0xFF25D366),
                uncheckedThumbColor = Color(0xFFE5E7EB),
                uncheckedTrackColor = Color(0xFF374151),
                uncheckedBorderColor = Color.White.copy(alpha = 0.55f)
            )
        )
    }
}

private fun formatPlayerTime(timeMs: Int): String {
    val totalSec = (timeMs / 1000).coerceAtLeast(0)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

private fun formatSpeedLabel(speed: Float): String {
    return when {
        speed == 1.0f -> "1.0x"
        speed == 2.0f -> "2.0x"
        speed == 0.5f -> "0.5x"
        speed == 1.5f -> "1.5x"
        else -> String.format(Locale.US, "%.2fx", speed)
    }
}

private data class AmbientEdgeColors(
    val leftTop: Color,
    val leftBottom: Color,
    val rightTop: Color,
    val rightBottom: Color
)

private fun blendAmbientColors(
    previous: AmbientEdgeColors?,
    next: AmbientEdgeColors,
    factor: Float
): AmbientEdgeColors {
    if (previous == null) return next
    val t = factor.coerceIn(0.05f, 1f)
    fun lerp(a: Color, b: Color): Color = Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = 1f
    )
    return AmbientEdgeColors(
        leftTop = lerp(previous.leftTop, next.leftTop),
        leftBottom = lerp(previous.leftBottom, next.leftBottom),
        rightTop = lerp(previous.rightTop, next.rightTop),
        rightBottom = lerp(previous.rightBottom, next.rightBottom)
    )
}

private suspend fun extractInitialAmbientColors(videoFile: File): AmbientEdgeColors? = withContext(Dispatchers.IO) {
    val thumbFile = VideoMediaHelper.thumbnailFileForVideo(videoFile)
    if (thumbFile.exists() && thumbFile.length() > 0L) {
        val fromThumb = runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
            val bmp = BitmapFactory.decodeFile(thumbFile.absolutePath, opts) ?: return@runCatching null
            try {
                sampleAmbientEdgesFromBitmap(bmp)
            } finally {
                bmp.recycle()
            }
        }.getOrNull()
        if (fromThumb != null) return@withContext fromThumb
    }
    extractFrameAmbientColors(videoFile, 0L)
}

private suspend fun sampleLiveAmbientColors(
    surfaceView: SurfaceView?,
    videoFile: File,
    positionMs: Long,
    handler: Handler
): AmbientEdgeColors? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && surfaceView != null &&
        surfaceView.isAttachedToWindow && surfaceView.width > 0 && surfaceView.height > 0 &&
        surfaceView.holder.surface?.isValid == true
    ) {
        val fromSurface = captureAmbientFromSurface(surfaceView, handler)
        if (fromSurface != null) return fromSurface
    }
    return extractFrameAmbientColors(videoFile, positionMs)
}

private suspend fun captureAmbientFromSurface(
    surfaceView: SurfaceView,
    handler: Handler
): AmbientEdgeColors? = suspendCancellableCoroutine { cont ->
    val bmp = runCatching {
        Bitmap.createBitmap(32, 18, Bitmap.Config.ARGB_8888)
    }.getOrNull()
    if (bmp == null) {
        if (cont.isActive) cont.resume(null)
        return@suspendCancellableCoroutine
    }
    val started = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PixelCopy.request(
                surfaceView,
                bmp,
                { result ->
                    val parsed = if (result == PixelCopy.SUCCESS) {
                        runCatching { sampleAmbientEdgesFromBitmap(bmp) }.getOrNull()
                    } else null
                    runCatching { if (!bmp.isRecycled) bmp.recycle() }
                    if (cont.isActive) cont.resume(parsed)
                },
                handler
            )
            true
        } else {
            false
        }
    }.getOrDefault(false)
    if (!started) {
        runCatching { if (!bmp.isRecycled) bmp.recycle() }
        if (cont.isActive) cont.resume(null)
    }
}

private suspend fun extractFrameAmbientColors(
    videoFile: File,
    positionMs: Long
): AmbientEdgeColors? = withContext(Dispatchers.IO) {
    if (!videoFile.exists() || videoFile.length() <= 0L) return@withContext null
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(videoFile.absolutePath)
        val timeUs = positionMs.coerceAtLeast(0L) * 1000L
        val frame = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 36, 36)
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        }.getOrNull() ?: return@withContext null
        try {
            sampleAmbientEdgesFromBitmap(frame)
        } finally {
            runCatching { if (!frame.isRecycled) frame.recycle() }
        }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private fun sampleAmbientEdgesFromBitmap(bmp: Bitmap): AmbientEdgeColors? {
    val w = bmp.width
    val h = bmp.height
    if (w <= 0 || h <= 0) return null
    // Sample strictly the outer 22% borders so ambient glow matches real edge pixels accurately
    val sideStrip = (w * 0.22f).toInt().coerceAtLeast(1)
    val midY = (h / 2).coerceAtLeast(1)
    val leftTop = deepenAmbientColor(averageRegionColor(bmp, 0, 0, sideStrip, midY))
    val leftBottom = deepenAmbientColor(averageRegionColor(bmp, 0, midY.coerceAtMost(h - 1), sideStrip, h))
    val rightStart = (w - sideStrip).coerceIn(0, w - 1)
    val rightTop = deepenAmbientColor(averageRegionColor(bmp, rightStart, 0, w, midY))
    val rightBottom = deepenAmbientColor(averageRegionColor(bmp, rightStart, midY.coerceAtMost(h - 1), w, h))
    return AmbientEdgeColors(
        leftTop = leftTop,
        leftBottom = leftBottom,
        rightTop = rightTop,
        rightBottom = rightBottom
    )
}

private fun deepenAmbientColor(raw: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV(
        (raw.red * 255f).toInt().coerceIn(0, 255),
        (raw.green * 255f).toInt().coerceIn(0, 255),
        (raw.blue * 255f).toInt().coerceIn(0, 255),
        hsv
    )
    // Stay true to actual video hue & saturation; gently deepen brightness (never force neon on dark scenes)
    hsv[1] = (hsv[1] * 1.06f).coerceIn(0f, 0.85f)
    hsv[2] = (hsv[2] * 0.62f).coerceIn(0f, 0.58f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun averageRegionColor(
    bmp: Bitmap,
    xStart: Int,
    yStart: Int,
    xEnd: Int,
    yEnd: Int
): Color {
    var r = 0L
    var g = 0L
    var b = 0L
    var count = 0L
    val stepX = ((xEnd - xStart) / 6).coerceAtLeast(1)
    val stepY = ((yEnd - yStart) / 6).coerceAtLeast(1)
    var y = yStart
    while (y < yEnd) {
        var x = xStart
        while (x < xEnd) {
            val px = bmp.getPixel(x, y)
            r += android.graphics.Color.red(px)
            g += android.graphics.Color.green(px)
            b += android.graphics.Color.blue(px)
            count++
            x += stepX
        }
        y += stepY
    }
    if (count == 0L) return Color(0xFF1A2632)
    return Color(
        red = (r / count).toInt().coerceIn(0, 255),
        green = (g / count).toInt().coerceIn(0, 255),
        blue = (b / count).toInt().coerceIn(0, 255)
    )
}

private tailrec fun Context.findVideoActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findVideoActivity()
    else -> null
}

private tailrec fun Context.findVideoActivityWindow(): android.view.Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findVideoActivityWindow()
    else -> null
}
