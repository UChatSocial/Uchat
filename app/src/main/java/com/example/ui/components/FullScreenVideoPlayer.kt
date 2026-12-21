package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import com.example.media.VideoMediaHelper
import kotlinx.coroutines.delay
import java.io.File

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

    fun show(payload: FullScreenVideoPayload) {
        _current.value = payload
    }

    fun dismiss() {
        _current.value = null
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

@Composable
private fun FullScreenVideoPlayerContent(
    payload: FullScreenVideoPayload,
    onDismiss: () -> Unit
) {
    var showChrome by remember { mutableStateOf(true) }
    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(0) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    BackHandler(enabled = true) { onDismiss() }

    val view = LocalView.current
    DisposableEffect(view) {
        val activityWindow = view.context.findVideoActivityWindow()
        val actController = activityWindow?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val prevLightStatus = actController?.isAppearanceLightStatusBars
        val prevLightNav = actController?.isAppearanceLightNavigationBars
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
            runCatching { videoViewRef?.stopPlayback() }
            activityWindow?.let { w ->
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

    LaunchedEffect(isPrepared, isPlaying, isScrubbing) {
        while (isPrepared && isPlaying && !isScrubbing) {
            videoViewRef?.let { vv ->
                runCatching {
                    positionMs = vv.currentPosition.coerceAtLeast(0)
                    if (!vv.isPlaying && durationMs > 0 && positionMs >= durationMs - 250) {
                        isPlaying = false
                    }
                }
            }
            delay(200L)
        }
    }

    val safeTopDp = rememberSafeStatusBarTopDp()
    val safeBottomDp = rememberSafeNavigationBarBottomDp()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { showChrome = !showChrome }
            .testTag("fullscreen_video_player")
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    videoViewRef = this
                    setVideoURI(Uri.fromFile(payload.localFile))
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        durationMs = mp.duration.coerceAtLeast(0)
                        isPrepared = true
                        start()
                        isPlaying = true
                    }
                    setOnCompletionListener {
                        isPlaying = false
                        positionMs = durationMs
                        showChrome = true
                    }
                    setOnErrorListener { _, _, _ ->
                        playbackError = "Unable to play this video format on your device."
                        isPrepared = false
                        isPlaying = false
                        true
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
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

        // Center Play/Pause overlay
        AnimatedVisibility(
            visible = showChrome && isPrepared,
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
                        val vv = videoViewRef ?: return@clickable
                        if (vv.isPlaying) {
                            vv.pause()
                            isPlaying = false
                        } else {
                            if (durationMs > 0 && positionMs >= durationMs - 200) {
                                vv.seekTo(0)
                                positionMs = 0
                            }
                            vv.start()
                            isPlaying = true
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
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(safeTopDp)
                        .background(Color.Black)
                )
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
                        onClick = onDismiss,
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

        // Bottom Controls + Caption
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f), Color.Black)
                        )
                    )
                    .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = safeBottomDp + 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (payload.caption.isNotBlank()) {
                    Text(
                        text = payload.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isPrepared && durationMs > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = VideoMediaHelper.formatVideoDuration((positionMs / 1000L)),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        Slider(
                            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                            onValueChange = { next ->
                                isScrubbing = true
                                positionMs = next.toInt()
                            },
                            onValueChangeFinished = {
                                videoViewRef?.seekTo(positionMs)
                                isScrubbing = false
                            },
                            valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.30f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_player_seek_slider")
                        )
                        Text(
                            text = VideoMediaHelper.formatVideoDuration((durationMs / 1000L)),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findVideoActivityWindow(): android.view.Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findVideoActivityWindow()
    else -> null
}
