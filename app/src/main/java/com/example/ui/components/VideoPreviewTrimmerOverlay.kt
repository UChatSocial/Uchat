package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import com.example.media.AttachmentPolicy
import com.example.media.VideoMediaHelper
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val MIN_TRIM_DURATION_MS = 1_000L
private const val MAX_TRIM_DURATION_MS = AttachmentPolicy.MAX_VIDEO_DURATION_MS // 3 minutes (180_000 ms)
private const val STRICT_VIDEO_MAX_BYTES = AttachmentPolicy.MAX_VIDEO_BYTES // Strictly 100 MB
private const val TRIM_SIZE_SAFETY_FACTOR = 0.94 // Target ~94 MB so keyframe-aligned lossless trim stays <= 100 MB

private fun computeEffectiveMaxTrimMs(totalDurationMs: Long, sizeBytes: Long): Long {
    if (totalDurationMs <= 0L) return MAX_TRIM_DURATION_MS
    val safeMin = MIN_TRIM_DURATION_MS.coerceAtMost(totalDurationMs)
    val sizeBasedMaxMs = if (sizeBytes > STRICT_VIDEO_MAX_BYTES) {
        val safeTargetBytes = (STRICT_VIDEO_MAX_BYTES.toDouble() * TRIM_SIZE_SAFETY_FACTOR)
        ((totalDurationMs.toDouble() * safeTargetBytes) / sizeBytes.toDouble())
            .toLong()
            .coerceIn(safeMin, totalDurationMs)
    } else {
        totalDurationMs
    }
    return minOf(MAX_TRIM_DURATION_MS, sizeBasedMaxMs).coerceIn(safeMin, totalDurationMs)
}

/**
 * Activity-root controller for the full-screen Video Preview & 3-Minute Trimmer so pure black
 * spans 100% edge-to-edge behind permanent 3-button wire navigation bars on all Android ROMs.
 */
object VideoPreviewTrimmerController {
    class Entry(
        val key: Any,
        val videoUri: Uri,
        val recipientLabel: String,
        onDismiss: () -> Unit,
        onSend: (caption: String, trimStartMs: Long, trimEndMs: Long) -> Unit
    ) {
        var onDismiss by mutableStateOf(onDismiss)
        var onSend by mutableStateOf(onSend)
    }

    var current by mutableStateOf<Entry?>(null)
        private set

    fun show(entry: Entry) {
        current = entry
    }

    fun dismiss(key: Any) {
        if (current?.key === key) {
            current = null
        }
    }
}

@Composable
fun VideoPreviewTrimmerOverlay(
    videoUri: Uri,
    recipientLabel: String,
    onDismiss: () -> Unit,
    onSend: (caption: String, trimStartMs: Long, trimEndMs: Long) -> Unit
) {
    val ownerKey = remember(videoUri) { Any() }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnSend by rememberUpdatedState(onSend)
    DisposableEffect(ownerKey, videoUri) {
        VideoPreviewTrimmerController.show(
            VideoPreviewTrimmerController.Entry(
                key = ownerKey,
                videoUri = videoUri,
                recipientLabel = recipientLabel,
                onDismiss = { latestOnDismiss() },
                onSend = { caption, start, end -> latestOnSend(caption, start, end) }
            )
        )
        onDispose {
            VideoPreviewTrimmerController.dismiss(ownerKey)
        }
    }
}

@Composable
fun VideoPreviewTrimmerHost() {
    val entry = VideoPreviewTrimmerController.current ?: return
    VideoPreviewTrimmerContent(
        videoUri = entry.videoUri,
        recipientLabel = entry.recipientLabel,
        onDismiss = entry.onDismiss,
        onSend = entry.onSend
    )
}

@Composable
private fun VideoPreviewTrimmerContent(
    videoUri: Uri,
    recipientLabel: String,
    onDismiss: () -> Unit,
    onSend: (caption: String, trimStartMs: Long, trimEndMs: Long) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    var caption by remember { mutableStateOf("") }
    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    var totalDurationMs by remember(videoUri) { mutableLongStateOf(0L) }
    var sizeBytes by remember(videoUri) { mutableLongStateOf(0L) }
    var uprightWidth by remember(videoUri) { mutableIntStateOf(0) }
    var uprightHeight by remember(videoUri) { mutableIntStateOf(0) }
    var trimStartMs by remember(videoUri) { mutableLongStateOf(0L) }
    var trimEndMs by remember(videoUri) { mutableLongStateOf(0L) }
    var currentPosMs by remember(videoUri) { mutableLongStateOf(0L) }
    val filmstripFrames = remember(videoUri) { mutableStateListOf<Bitmap>() }
    var isLoadingFilmstrip by remember(videoUri) { mutableStateOf(true) }
    var loadError by remember(videoUri) { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) { onDismiss() }

    // Inspect full original video metadata & auto-clamp initial trim window to <= 100 MB (and <= 3 min)
    LaunchedEffect(videoUri) {
        val meta = VideoMediaHelper.inspectVideo(context, videoUri)
        if (meta != null && meta.durationMs > 0L) {
            totalDurationMs = meta.durationMs
            sizeBytes = meta.sizeBytes
            uprightWidth = meta.width
            uprightHeight = meta.height
            trimStartMs = 0L
            trimEndMs = computeEffectiveMaxTrimMs(meta.durationMs, meta.sizeBytes)
            currentPosMs = 0L
        }
    }

    // Stream video shots progressively onto the timeline as soon as duration is known
    LaunchedEffect(videoUri, totalDurationMs) {
        if (totalDurationMs <= 0L || filmstripFrames.isNotEmpty()) return@LaunchedEffect
        isLoadingFilmstrip = true
        VideoMediaHelper.extractFilmstripFrames(
            context = context,
            uri = videoUri,
            durationMs = totalDurationMs,
            frameCount = 10,
            targetHeightPx = 112,
            onFrameExtracted = { _, bmp ->
                if (!bmp.isRecycled) {
                    filmstripFrames.add(bmp)
                }
            }
        )
        isLoadingFilmstrip = false
    }

    // Recycle extracted bitmaps cleanly only when leaving or switching videos
    DisposableEffect(videoUri) {
        onDispose {
            val snapshot = filmstripFrames.toList()
            filmstripFrames.clear()
            snapshot.forEach { bmp -> runCatching { if (!bmp.isRecycled) bmp.recycle() } }
        }
    }

    // Pure black edge-to-edge bars matching MediaEditorOverlay & FullScreenVideoPlayer
    DisposableEffect(view) {
        val activityWindow = view.context.findTrimmerActivityWindow()
        val ctrl = activityWindow?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val prevLightStatus = ctrl?.isAppearanceLightStatusBars
        val prevLightNav = ctrl?.isAppearanceLightNavigationBars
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
            ctrl?.isAppearanceLightStatusBars = false
            ctrl?.isAppearanceLightNavigationBars = false
        }

        onDispose {
            runCatching { mediaPlayerRef?.stop() }
            runCatching { mediaPlayerRef?.release() }
            mediaPlayerRef = null
            activityWindow?.let { w ->
                @Suppress("DEPRECATION")
                if (prevStatusColor != null) w.statusBarColor = prevStatusColor
                @Suppress("DEPRECATION")
                if (prevNavColor != null) w.navigationBarColor = prevNavColor
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    w.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
                }
            }
            if (prevLightStatus != null) ctrl?.isAppearanceLightStatusBars = prevLightStatus
            if (prevLightNav != null) ctrl?.isAppearanceLightNavigationBars = prevLightNav
        }
    }

    // Keep preview playback looping smoothly strictly inside [trimStartMs, trimEndMs]
    LaunchedEffect(isPrepared, isPlaying, trimStartMs, trimEndMs) {
        while (isPrepared && isPlaying && trimEndMs > trimStartMs) {
            mediaPlayerRef?.let { mp ->
                runCatching {
                    val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
                    currentPosMs = pos
                    if (pos >= trimEndMs || pos < trimStartMs - 400L) {
                        mp.seekTo(trimStartMs.toInt())
                        currentPosMs = trimStartMs
                    }
                }
            }
            delay(100L)
        }
    }

    val safeTopDp = rememberSafeStatusBarTopDp()
    val safeBottomDp = rememberSafeNavigationBarBottomDp()
    val naturalRatio = if (uprightWidth > 0 && uprightHeight > 0) {
        (uprightWidth.toFloat() / uprightHeight.toFloat()).coerceIn(0.45f, 2.2f)
    } else {
        9f / 16f
    }
    val effectiveMaxTrimMs = remember(totalDurationMs, sizeBytes) {
        computeEffectiveMaxTrimMs(totalDurationMs, sizeBytes)
    }
    val selectedDurationMs = (trimEndMs - trimStartMs).coerceAtLeast(0L)
    val estimatedBytes = if (totalDurationMs > 0L && sizeBytes > 0L) {
        ((sizeBytes.toDouble() * selectedDurationMs.toDouble()) / totalDurationMs.toDouble()).toLong()
    } else sizeBytes
    val isSourceOver100Mb = sizeBytes > STRICT_VIDEO_MAX_BYTES
    val isOverSizeLimit = estimatedBytes > STRICT_VIDEO_MAX_BYTES
    val needsTrimInfo = totalDurationMs > MAX_TRIM_DURATION_MS || isSourceOver100Mb

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .imePadding()
            .testTag("video_preview_trimmer_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with Close button & duration/size readout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black, Color.Black.copy(alpha = 0.72f))))
                    .padding(top = safeTopDp + 6.dp, start = 6.dp, end = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("video_trimmer_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close video preview",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = null,
                            tint = Color(0xFF25D366),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                isSourceOver100Mb -> "Trim to 100 MB max"
                                needsTrimInfo -> "Trim to 3 min max"
                                else -> "Preview video"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (totalDurationMs > 0L) {
                        Text(
                            text = buildString {
                                append("Selected ")
                                append(VideoMediaHelper.formatVideoDuration((selectedDurationMs + 500L) / 1000L))
                                append(" of ")
                                append(VideoMediaHelper.formatVideoDuration((totalDurationMs + 500L) / 1000L))
                                val sizeLabel = VideoMediaHelper.formatCompactSizeMb(estimatedBytes)
                                if (sizeLabel.isNotBlank()) {
                                    append(" • ~")
                                    append(sizeLabel)
                                    append(" / 100 MB")
                                }
                                if (isOverSizeLimit) {
                                    append(" (shorten clip)")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOverSizeLimit) Color(0xFFFF8A80) else Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            // Center upright video preview area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable {
                        val mp = mediaPlayerRef ?: return@clickable
                        runCatching {
                            if (mp.isPlaying) {
                                mp.pause()
                                isPlaying = false
                            } else {
                                if (currentPosMs < trimStartMs || currentPosMs >= trimEndMs - 150L) {
                                    mp.seekTo(trimStartMs.toInt())
                                    currentPosMs = trimStartMs
                                }
                                mp.start()
                                isPlaying = true
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (loadError != null) {
                    Text(
                        text = loadError ?: "Could not load video",
                        color = Color(0xFFFF8A80),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(24.dp)
                    )
                } else {
                    AndroidView(
                        factory = { ctx ->
                            SurfaceView(ctx).apply {
                                holder.addCallback(object : SurfaceHolder.Callback {
                                    override fun surfaceCreated(holder: SurfaceHolder) {
                                        if (mediaPlayerRef != null) {
                                            runCatching { mediaPlayerRef?.setDisplay(holder) }
                                            return
                                        }
                                        runCatching {
                                            val mp = MediaPlayer().apply {
                                                setDataSource(ctx, videoUri)
                                                setDisplay(holder)
                                                setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT)
                                                setOnPreparedListener { p ->
                                                    mediaPlayerRef = p
                                                    if (totalDurationMs <= 0L) {
                                                        totalDurationMs = p.duration.toLong().coerceAtLeast(1_000L)
                                                        trimEndMs = computeEffectiveMaxTrimMs(totalDurationMs, sizeBytes)
                                                    }
                                                    isPrepared = true
                                                    p.seekTo(trimStartMs.toInt())
                                                    p.start()
                                                    isPlaying = true
                                                }
                                                setOnCompletionListener {
                                                    if (isPrepared) {
                                                        runCatching {
                                                            seekTo(trimStartMs.toInt())
                                                            start()
                                                        }
                                                    }
                                                }
                                                setOnErrorListener { _, _, _ ->
                                                    loadError = "Unable to preview this video format."
                                                    true
                                                }
                                                prepareAsync()
                                            }
                                            mediaPlayerRef = mp
                                        }.onFailure {
                                            loadError = "Unable to preview this video format."
                                        }
                                    }

                                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

                                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                                        runCatching { mediaPlayerRef?.setDisplay(null) }
                                    }
                                })
                            }
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .aspectRatio(naturalRatio)
                    )

                    if (!isPrepared) {
                        CircularProgressIndicator(
                            color = Color(0xFF25D366),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(38.dp)
                        )
                    } else if (!isPlaying) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.56f),
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play preview",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Trimmer Timeline + Caption Pill + Send Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = safeBottomDp + 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (totalDurationMs > 0L) {
                    VideoTrimTimelineBar(
                        totalDurationMs = totalDurationMs,
                        maxTrimDurationMs = effectiveMaxTrimMs,
                        trimStartMs = trimStartMs,
                        trimEndMs = trimEndMs,
                        currentPosMs = currentPosMs,
                        frames = filmstripFrames,
                        isLoadingFrames = isLoadingFilmstrip,
                        onRangeChange = { newStart, newEnd, seekToMs ->
                            trimStartMs = newStart
                            trimEndMs = newEnd
                            currentPosMs = seekToMs
                            runCatching { mediaPlayerRef?.seekTo(seekToMs.toInt()) }
                        }
                    )
                }

                // Caption Pill
                Surface(
                    color = Color(0xFF1F272B),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = caption,
                            onValueChange = { if (it.length <= 1024) caption = it },
                            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                            cursorBrush = SolidColor(Color(0xFF25D366)),
                            maxLines = 3,
                            decorationBox = { inner ->
                                if (caption.isEmpty()) {
                                    Text(
                                        text = "Add a caption...",
                                        color = Color.White.copy(alpha = 0.54f),
                                        fontSize = 15.sp
                                    )
                                }
                                inner()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_trimmer_caption_input")
                        )
                    }
                }

                // Recipient badge + range info + circular Send button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = Color(0xFF1F272B),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = recipientLabel,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (totalDurationMs > 0L) {
                                Text(
                                    text = "• ${VideoMediaHelper.formatVideoDuration((trimStartMs + 500L) / 1000L)}–${VideoMediaHelper.formatVideoDuration((trimEndMs + 500L) / 1000L)}",
                                    color = Color(0xFF25D366),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val mp = mediaPlayerRef ?: return@IconButton
                                runCatching {
                                    if (mp.isPlaying) {
                                        mp.pause()
                                        isPlaying = false
                                    } else {
                                        if (currentPosMs < trimStartMs || currentPosMs >= trimEndMs - 150L) {
                                            mp.seekTo(trimStartMs.toInt())
                                        }
                                        mp.start()
                                        isPlaying = true
                                    }
                                }
                            },
                            modifier = Modifier.testTag("video_trimmer_play_toggle")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                                tint = Color.White
                            )
                        }

                        Surface(
                            color = if (loadError == null && totalDurationMs > 0L && !isOverSizeLimit) {
                                Color(0xFF25D366)
                            } else Color(0xFF2E383D),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .clickable(enabled = loadError == null && totalDurationMs > 0L && !isOverSizeLimit) {
                                    onSend(caption.trim(), trimStartMs, trimEndMs)
                                }
                                .testTag("video_trimmer_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send video",
                                    tint = if (loadError == null && totalDurationMs > 0L && !isOverSizeLimit) {
                                        Color(0xFF0A1410)
                                    } else Color.White.copy(alpha = 0.45f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoTrimTimelineBar(
    totalDurationMs: Long,
    maxTrimDurationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    currentPosMs: Long,
    frames: List<Bitmap>,
    isLoadingFrames: Boolean,
    onRangeChange: (newStartMs: Long, newEndMs: Long, seekToMs: Long) -> Unit
) {
    val density = LocalDensity.current
    val safeTotal = totalDurationMs.coerceAtLeast(MIN_TRIM_DURATION_MS)
    val safeMaxTrim = maxTrimDurationMs.coerceIn(MIN_TRIM_DURATION_MS.coerceAtMost(safeTotal), safeTotal)
    val latestStart by rememberUpdatedState(trimStartMs)
    val latestEnd by rememberUpdatedState(trimEndMs)
    val latestMaxTrim by rememberUpdatedState(safeMaxTrim)
    val latestOnChange by rememberUpdatedState(onRangeChange)
    val midSec = ((safeTotal / 2L) + 500L) / 1000L
    val totalSec = (safeTotal + 500L) / 1000L

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF141A1F))
            .testTag("video_trimmer_timeline")
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val handleWidthDp = 16.dp
        val handleWidthPx = with(density) { handleWidthDp.toPx() }

        val startFrac = (trimStartMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
        val endFrac = (trimEndMs.toFloat() / safeTotal.toFloat()).coerceIn(startFrac, 1f)
        val playFrac = (currentPosMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)

        val startPx = startFrac * totalWidthPx
        val endPx = endFrac * totalWidthPx
        val windowWidthPx = (endPx - startPx).coerceAtLeast(handleWidthPx * 2.2f)

        // Full original-duration video shots filmstrip (fills left-to-right with thin dividers)
        Row(modifier = Modifier.fillMaxSize()) {
            val validFrames = frames.filter { !it.isRecycled }
            if (validFrames.isNotEmpty()) {
                validFrames.forEachIndexed { idx, bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Video shot ${idx + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    if (idx < validFrames.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(0.5.dp)
                                .fillMaxHeight()
                                .background(Color.Black.copy(alpha = 0.45f))
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF1A232B)),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        repeat(10) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(Color(0xFF232F39))
                            )
                        }
                    }
                    if (isLoadingFrames) {
                        Text(
                            text = "Loading video shots…",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Dimmed masks outside selected range
        if (startPx > 0f) {
            Box(
                modifier = Modifier
                    .width(with(density) { startPx.toDp() })
                    .fillMaxHeight()
                    .background(Color.Black.copy(alpha = 0.66f))
            )
        }
        val rightMaskWidthPx = (totalWidthPx - endPx).coerceAtLeast(0f)
        if (rightMaskWidthPx > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(with(density) { rightMaskWidthPx.toDp() })
                    .fillMaxHeight()
                    .background(Color.Black.copy(alpha = 0.66f))
            )
        }

        // Playhead indicator line
        Box(
            modifier = Modifier
                .offset { IntOffset((playFrac * totalWidthPx).roundToInt(), 0) }
                .width(2.dp)
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.92f))
        )

        // Selected <=100 MB (and <=3 min) draggable trimmer window
        Box(
            modifier = Modifier
                .offset { IntOffset(startPx.roundToInt(), 0) }
                .width(with(density) { windowWidthPx.toDp() })
                .fillMaxHeight()
                .border(2.5.dp, Color(0xFF25D366), RoundedCornerShape(8.dp))
                .pointerInput(safeTotal, totalWidthPx, safeMaxTrim) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        val deltaMs = ((dragAmount / totalWidthPx) * safeTotal).roundToLong()
                        val span = (latestEnd - latestStart).coerceIn(MIN_TRIM_DURATION_MS.coerceAtMost(safeTotal), latestMaxTrim)
                        val newStart = (latestStart + deltaMs).coerceIn(0L, (safeTotal - span).coerceAtLeast(0L))
                        val newEnd = (newStart + span).coerceAtMost(safeTotal)
                        latestOnChange(newStart, newEnd, newStart)
                    }
                }
        )

        // Left trim handle
        Box(
            modifier = Modifier
                .offset { IntOffset((startPx).roundToInt(), 0) }
                .width(handleWidthDp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                .background(Color(0xFF25D366))
                .pointerInput(safeTotal, totalWidthPx, safeMaxTrim) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        val deltaMs = ((dragAmount / totalWidthPx) * safeTotal).roundToLong()
                        val minStart = (latestEnd - latestMaxTrim).coerceAtLeast(0L)
                        val maxStart = (latestEnd - MIN_TRIM_DURATION_MS.coerceAtMost(safeTotal)).coerceAtLeast(minStart)
                        val newStart = (latestStart + deltaMs).coerceIn(minStart, maxStart)
                        latestOnChange(newStart, latestEnd, newStart)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF0A1410))
            )
        }

        // Right trim handle
        Box(
            modifier = Modifier
                .offset { IntOffset((endPx - handleWidthPx).coerceAtLeast(0f).roundToInt(), 0) }
                .width(handleWidthDp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                .background(Color(0xFF25D366))
                .pointerInput(safeTotal, totalWidthPx, safeMaxTrim) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        val deltaMs = ((dragAmount / totalWidthPx) * safeTotal).roundToLong()
                        val minEnd = (latestStart + MIN_TRIM_DURATION_MS.coerceAtMost(safeTotal)).coerceAtMost(safeTotal)
                        val maxEnd = (latestStart + latestMaxTrim).coerceAtMost(safeTotal)
                        val newEnd = (latestEnd + deltaMs).coerceIn(minEnd, maxEnd)
                        latestOnChange(latestStart, newEnd, (newEnd - 250L).coerceAtLeast(latestStart))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF0A1410))
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "0:00",
            color = Color.White.copy(alpha = 0.56f),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp
        )
        if (totalSec >= 4L) {
            Text(
                text = VideoMediaHelper.formatVideoDuration(midSec),
                color = Color.White.copy(alpha = 0.45f),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp
            )
        }
        Text(
            text = VideoMediaHelper.formatVideoDuration(totalSec),
            color = Color.White.copy(alpha = 0.56f),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp
        )
    }
    }
}

private fun Float.roundToLong(): Long = kotlin.math.round(this).toLong()

private tailrec fun Context.findTrimmerActivityWindow(): android.view.Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findTrimmerActivityWindow()
    else -> null
}
