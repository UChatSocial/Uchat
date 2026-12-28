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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import com.example.media.AttachmentPolicy
import com.example.media.VideoMediaHelper
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MIN_TRIM_DURATION_MS = 1_000L
private const val MAX_TRIM_DURATION_MS = AttachmentPolicy.MAX_VIDEO_DURATION_MS // 3 minutes (180_000 ms)
private const val STRICT_VIDEO_MAX_BYTES = AttachmentPolicy.MAX_VIDEO_BYTES // Strictly 100 MB
private const val TRIM_SIZE_SAFETY_FACTOR = 0.94 // Target ~94 MB so keyframe-aligned lossless trim stays <= 100 MB

private fun computeEffectiveMaxTrimMs(totalDurationMs: Long, sizeBytes: Long): Long {
    if (totalDurationMs <= 0L) return MAX_TRIM_DURATION_MS
    val safeMin = MIN_TRIM_DURATION_MS.coerceAtMost(totalDurationMs)
    val sizeBasedMaxMs = if (sizeBytes > STRICT_VIDEO_MAX_BYTES) {
        val safeTargetBytes = STRICT_VIDEO_MAX_BYTES.toDouble() * TRIM_SIZE_SAFETY_FACTOR
        ((totalDurationMs.toDouble() * safeTargetBytes) / sizeBytes.toDouble())
            .toLong()
            .coerceIn(safeMin, totalDurationMs)
    } else {
        totalDurationMs
    }
    return minOf(MAX_TRIM_DURATION_MS, sizeBasedMaxMs).coerceIn(safeMin, totalDurationMs)
}

/**
 * Exact frame-accurate seek helper so trimming always lands precisely on the user's chosen
 * millisecond instead of snapping backward to an earlier GOP keyframe.
 */
private fun MediaPlayer.seekExact(targetMs: Long) {
    val safeMs = targetMs.coerceAtLeast(0L)
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            seekTo(safeMs, MediaPlayer.SEEK_CLOSEST)
        } else {
            seekTo(safeMs.toInt())
        }
    }
}

private enum class TrimDragMode {
    NONE,
    LEFT_HANDLE,
    RIGHT_HANDLE,
    MOVE_WINDOW,
    SCRUB_PLAYHEAD
}

/**
 * Activity-root controller for the full-screen Video Preview & Trimmer so pure black
 * spans 100% edge-to-edge behind permanent 3-button wire navigation bars on all Android ROMs.
 */
object VideoPreviewTrimmerController {
    class Entry(
        val key: Any,
        val videoUri: Uri,
        val recipientLabel: String,
        val canFormatRichText: Boolean,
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
    canFormatRichText: Boolean = false,
    onDismiss: () -> Unit,
    onSend: (caption: String, trimStartMs: Long, trimEndMs: Long) -> Unit
) {
    val ownerKey = remember(videoUri) { Any() }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnSend by rememberUpdatedState(onSend)
    DisposableEffect(ownerKey, videoUri, canFormatRichText) {
        VideoPreviewTrimmerController.show(
            VideoPreviewTrimmerController.Entry(
                key = ownerKey,
                videoUri = videoUri,
                recipientLabel = recipientLabel,
                canFormatRichText = canFormatRichText,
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
        canFormatRichText = entry.canFormatRichText,
        onDismiss = entry.onDismiss,
        onSend = entry.onSend
    )
}

@Composable
private fun VideoPreviewTrimmerContent(
    videoUri: Uri,
    recipientLabel: String,
    canFormatRichText: Boolean,
    onDismiss: () -> Unit,
    onSend: (caption: String, trimStartMs: Long, trimEndMs: Long) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    var caption by remember { mutableStateOf(TextFieldValue("")) }
    var showFormattingBar by remember(canFormatRichText) { mutableStateOf(canFormatRichText) }
    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isDraggingTrim by remember { mutableStateOf(false) }
    var resumeAfterDrag by remember { mutableStateOf(true) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    var totalDurationMs by remember(videoUri) { mutableLongStateOf(0L) }
    var sizeBytes by remember(videoUri) { mutableLongStateOf(0L) }
    var uprightWidth by remember(videoUri) { mutableIntStateOf(0) }
    var uprightHeight by remember(videoUri) { mutableIntStateOf(0) }
    var trimStartMs by remember(videoUri) { mutableLongStateOf(0L) }
    var trimEndMs by remember(videoUri) { mutableLongStateOf(0L) }
    var currentPosMs by remember(videoUri) { mutableLongStateOf(0L) }
    var lastLiveSeekMs by remember(videoUri) { mutableLongStateOf(0L) }
    var isSeekInFlight by remember(videoUri) { mutableStateOf(false) }
    var pendingSeekTargetMs by remember(videoUri) { mutableLongStateOf(-1L) }

    val filmstripFrames = remember(videoUri) { mutableStateListOf<Bitmap>() }
    var isLoadingFilmstrip by remember(videoUri) { mutableStateOf(true) }
    var loadError by remember(videoUri) { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) { onDismiss() }

    // Safe non-stuttering seek helper that waits for decoder seekComplete before issuing another scrub seek
    fun requestPlayerSeek(targetMs: Long, force: Boolean = false) {
        val mp = mediaPlayerRef ?: return
        if (!isPrepared) return
        val clamped = targetMs.coerceIn(0L, totalDurationMs.coerceAtLeast(0L))
        currentPosMs = clamped
        val now = System.currentTimeMillis()
        val staleInFlight = isSeekInFlight && (now - lastLiveSeekMs > 450L)
        if (!force && ((isSeekInFlight && !staleInFlight) || now - lastLiveSeekMs < 65L)) {
            pendingSeekTargetMs = clamped
            return
        }
        lastLiveSeekMs = now
        isSeekInFlight = true
        pendingSeekTargetMs = -1L
        mp.seekExact(clamped)
    }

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

    // Smooth playback loop strictly constrained inside [trimStartMs, trimEndMs]
    LaunchedEffect(isPrepared, isPlaying, isDraggingTrim, trimStartMs, trimEndMs) {
        while (isPrepared && isPlaying && !isDraggingTrim && trimEndMs > trimStartMs) {
            val mp = mediaPlayerRef
            if (mp != null && !isSeekInFlight) {
                runCatching {
                    val pos = mp.currentPosition.toLong().coerceAtLeast(0L)
                    if (pos >= trimEndMs - 30L) {
                        requestPlayerSeek(trimStartMs, force = true)
                    } else if (pos < trimStartMs - 600L) {
                        requestPlayerSeek(trimStartMs, force = true)
                    } else {
                        currentPosMs = pos
                    }
                }
            }
            delay(55L)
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
    val canSend = loadError == null && totalDurationMs > 0L && !isOverSizeLimit && !isDraggingTrim

    fun togglePlayPause() {
        val mp = mediaPlayerRef ?: return
        if (!isPrepared) return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                isPlaying = false
            } else {
                if (currentPosMs < trimStartMs || currentPosMs >= trimEndMs - 120L) {
                    requestPlayerSeek(trimStartMs, force = true)
                }
                mp.start()
                isPlaying = true
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .imePadding()
            .testTag("video_preview_trimmer_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with Close button & live size/duration readout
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
                                append("Clip ")
                                append(VideoMediaHelper.formatVideoDuration((selectedDurationMs + 500L) / 1000L))
                                append(" / ")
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
                    .clickable { togglePlayPause() },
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
                                        val existing = mediaPlayerRef
                                        if (existing != null) {
                                            runCatching { existing.setDisplay(holder) }
                                            return
                                        }
                                        runCatching {
                                            val mp = MediaPlayer().apply {
                                                setDataSource(ctx, videoUri)
                                                setDisplay(holder)
                                                setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT)
                                                setOnSeekCompleteListener { p ->
                                                    isSeekInFlight = false
                                                    val queued = pendingSeekTargetMs
                                                    if (queued >= 0L) {
                                                        pendingSeekTargetMs = -1L
                                                        lastLiveSeekMs = System.currentTimeMillis()
                                                        isSeekInFlight = true
                                                        p.seekExact(queued)
                                                    } else {
                                                        runCatching { currentPosMs = p.currentPosition.toLong().coerceAtLeast(0L) }
                                                    }
                                                }
                                                setOnPreparedListener { p ->
                                                    mediaPlayerRef = p
                                                    if (totalDurationMs <= 0L) {
                                                        totalDurationMs = p.duration.toLong().coerceAtLeast(1_000L)
                                                        trimEndMs = computeEffectiveMaxTrimMs(totalDurationMs, sizeBytes)
                                                    }
                                                    if (uprightWidth <= 0 || uprightHeight <= 0) {
                                                        if (p.videoWidth > 0 && p.videoHeight > 0) {
                                                            uprightWidth = p.videoWidth
                                                            uprightHeight = p.videoHeight
                                                        }
                                                    }
                                                    isPrepared = true
                                                    p.seekExact(trimStartMs)
                                                    p.start()
                                                    isPlaying = true
                                                }
                                                setOnCompletionListener {
                                                    if (isPrepared && !isDraggingTrim) {
                                                        requestPlayerSeek(trimStartMs, force = true)
                                                        runCatching {
                                                            start()
                                                            isPlaying = true
                                                        }
                                                    }
                                                }
                                                setOnErrorListener { _, _, _ ->
                                                    loadError = "Unable to preview this video format."
                                                    isPrepared = false
                                                    isPlaying = false
                                                    isSeekInFlight = false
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
                    } else if (!isPlaying && !isDraggingTrim) {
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
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = safeBottomDp + 12.dp),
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
                        isDragging = isDraggingTrim,
                        onDragStart = { mode ->
                            resumeAfterDrag = if (mode == TrimDragMode.SCRUB_PLAYHEAD) isPlaying else true
                            isDraggingTrim = true
                            runCatching { mediaPlayerRef?.pause() }
                            isPlaying = false
                        },
                        onRangeChange = { newStart, newEnd, seekToMs ->
                            trimStartMs = newStart
                            trimEndMs = newEnd
                            requestPlayerSeek(seekToMs, force = false)
                        },
                        onDragEnd = { mode ->
                            isDraggingTrim = false
                            val finalSeekMs = when (mode) {
                                TrimDragMode.SCRUB_PLAYHEAD -> currentPosMs.coerceIn(trimStartMs, trimEndMs)
                                // Always jump cleanly to trimStartMs and play that exact trimmed part!
                                TrimDragMode.LEFT_HANDLE,
                                TrimDragMode.MOVE_WINDOW,
                                TrimDragMode.RIGHT_HANDLE,
                                TrimDragMode.NONE -> trimStartMs
                            }
                            requestPlayerSeek(finalSeekMs, force = true)
                            if (resumeAfterDrag && isPrepared) {
                                runCatching {
                                    mediaPlayerRef?.start()
                                    isPlaying = true
                                }
                            }
                        }
                    )
                }

                // Rich Text Formatting Bar for Admin & Affiliate accounts (collapsible via X button)
                if (canFormatRichText && showFormattingBar) {
                    RichTextFormattingToolbar(
                        value = caption,
                        onValueChange = { caption = it },
                        darkSurface = true,
                        onClose = { showFormattingBar = false },
                        modifier = Modifier.background(Color(0xFF12171B), RoundedCornerShape(16.dp))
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
                            .padding(start = 16.dp, end = if (canFormatRichText && !showFormattingBar) 8.dp else 16.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = caption,
                            onValueChange = { next ->
                                caption = if (canFormatRichText) {
                                    cleanupEmptyRichTagsOnDelete(caption, next, maxLength = 4000)
                                } else {
                                    if (next.text.length <= 1024) next
                                    else next.copy(text = next.text.take(1024))
                                }
                            },
                            visualTransformation = if (canFormatRichText) RichTextVisualTransformation else VisualTransformation.None,
                            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                            cursorBrush = SolidColor(Color(0xFF25D366)),
                            maxLines = 3,
                            decorationBox = { inner ->
                                if (caption.text.isEmpty()) {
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
                                .padding(vertical = 4.dp)
                                .testTag("video_trimmer_caption_input")
                        )
                        if (canFormatRichText && !showFormattingBar) {
                            Surface(
                                color = Color(0xFF2A353B),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable { showFormattingBar = true }
                                    .testTag("video_trimmer_show_format_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Aa",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Recipient badge + range info + Play/Pause + Send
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
                            onClick = { togglePlayPause() },
                            modifier = Modifier.testTag("video_trimmer_play_toggle")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                                tint = Color.White
                            )
                        }

                        Surface(
                            color = if (canSend) Color(0xFF25D366) else Color(0xFF2E383D),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .clickable(enabled = canSend) {
                                    runCatching { mediaPlayerRef?.pause() }
                                    isPlaying = false
                                    onSend(caption.text.trim(), trimStartMs, trimEndMs)
                                }
                                .testTag("video_trimmer_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send video",
                                    tint = if (canSend) Color(0xFF0A1410) else Color.White.copy(alpha = 0.45f),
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

/**
 * Silky-smooth unified timeline trimmer:
 * Uses ONE stationary pointerInput gesture detector on the outer box so dragging handles never
 * shifts its own coordinate space, eliminating jitter, rubber-banding, and dropped touches.
 */
@Composable
private fun VideoTrimTimelineBar(
    totalDurationMs: Long,
    maxTrimDurationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    currentPosMs: Long,
    frames: List<Bitmap>,
    isLoadingFrames: Boolean,
    isDragging: Boolean,
    onDragStart: (TrimDragMode) -> Unit,
    onRangeChange: (newStartMs: Long, newEndMs: Long, seekToMs: Long) -> Unit,
    onDragEnd: (TrimDragMode) -> Unit
) {
    val density = LocalDensity.current
    val safeTotal = totalDurationMs.coerceAtLeast(MIN_TRIM_DURATION_MS)
    val safeMin = MIN_TRIM_DURATION_MS.coerceAtMost(safeTotal)
    val safeMaxTrim = maxTrimDurationMs.coerceIn(safeMin, safeTotal)

    val latestStart by rememberUpdatedState(trimStartMs)
    val latestEnd by rememberUpdatedState(trimEndMs)
    val latestMaxTrim by rememberUpdatedState(safeMaxTrim)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnChange by rememberUpdatedState(onRangeChange)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    val startLabel = VideoMediaHelper.formatVideoDuration((trimStartMs + 500L) / 1000L)
    val endLabel = VideoMediaHelper.formatVideoDuration((trimEndMs + 500L) / 1000L)
    val selectedLabel = VideoMediaHelper.formatVideoDuration(((trimEndMs - trimStartMs).coerceAtLeast(0L) + 500L) / 1000L)
    val midSec = ((safeTotal / 2L) + 500L) / 1000L
    val totalSec = (safeTotal + 500L) / 1000L

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        // Active start / selected duration / end time pills directly above the timeline
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = startLabel,
                color = if (isDragging) Color(0xFF25D366) else Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                color = if (isDragging) Color(0xFF25D366).copy(alpha = 0.22f) else Color(0xFF1F272B),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "$selectedLabel selected",
                    color = if (isDragging) Color(0xFF25D366) else Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                )
            }
            Text(
                text = endLabel,
                color = if (isDragging) Color(0xFF25D366) else Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF141A1F))
                .testTag("video_trimmer_timeline")
        ) {
            val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val handleWidthDp = 16.dp
            val handleWidthPx = with(density) { handleWidthDp.toPx() }
            val hitZonePx = with(density) { 30.dp.toPx() }

            val startFrac = (trimStartMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
            val endFrac = (trimEndMs.toFloat() / safeTotal.toFloat()).coerceIn(startFrac, 1f)
            val playFrac = (currentPosMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)

            val startPx = startFrac * totalWidthPx
            val endPx = endFrac * totalWidthPx
            val windowWidthPx = (endPx - startPx).coerceAtLeast(handleWidthPx * 2.2f)

            // Full original-duration video shots filmstrip (fills edge-to-edge with crisp dividers)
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
                        .background(Color.Black.copy(alpha = 0.68f))
                )
            }
            val rightMaskWidthPx = (totalWidthPx - endPx).coerceAtLeast(0f)
            if (rightMaskWidthPx > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(with(density) { rightMaskWidthPx.toDp() })
                        .fillMaxHeight()
                        .background(Color.Black.copy(alpha = 0.68f))
                )
            }

            // Selected <=100 MB / <=3 min bracket border (visual only; gestures handled on outer box)
            Box(
                modifier = Modifier
                    .offset { IntOffset(startPx.roundToInt(), 0) }
                    .width(with(density) { windowWidthPx.toDp() })
                    .fillMaxHeight()
                    .border(2.5.dp, Color(0xFF25D366), RoundedCornerShape(8.dp))
            )

            // Playhead line with subtle top/bottom anchor dots
            Box(
                modifier = Modifier
                    .offset { IntOffset((playFrac * totalWidthPx).roundToInt(), 0) }
                    .width(2.5.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.95f))
            )

            // Left trim handle (visual capsule)
            Box(
                modifier = Modifier
                    .offset { IntOffset(startPx.roundToInt(), 0) }
                    .width(handleWidthDp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                    .background(Color(0xFF25D366)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF0A1410))
                )
            }

            // Right trim handle (visual capsule)
            Box(
                modifier = Modifier
                    .offset { IntOffset((endPx - handleWidthPx).coerceAtLeast(0f).roundToInt(), 0) }
                    .width(handleWidthDp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                    .background(Color(0xFF25D366)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF0A1410))
                )
            }

            // Single stationary gesture layer covering the entire timeline (zero coordinate drift!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(safeTotal, totalWidthPx) {
                        var activeMode = TrimDragMode.NONE
                        var dragStartX = 0f
                        var initStartMs = 0L
                        var initEndMs = 0L

                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                dragStartX = offset.x
                                initStartMs = latestStart
                                initEndMs = latestEnd
                                val sPx = (initStartMs.toFloat() / safeTotal.toFloat()) * totalWidthPx
                                val ePx = (initEndMs.toFloat() / safeTotal.toFloat()) * totalWidthPx
                                val distLeft = abs(offset.x - sPx)
                                val distRight = abs(offset.x - ePx)

                                activeMode = when {
                                    distLeft <= hitZonePx && distLeft <= distRight -> TrimDragMode.LEFT_HANDLE
                                    distRight <= hitZonePx -> TrimDragMode.RIGHT_HANDLE
                                    offset.x in sPx..ePx && (initEndMs - initStartMs) < safeTotal - 100L -> TrimDragMode.MOVE_WINDOW
                                    offset.x in sPx..ePx -> TrimDragMode.SCRUB_PLAYHEAD
                                    else -> TrimDragMode.MOVE_WINDOW
                                }
                                latestOnDragStart(activeMode)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val totalDeltaX = change.position.x - dragStartX
                                val deltaMs = ((totalDeltaX / totalWidthPx) * safeTotal).toLong()
                                val maxTrim = latestMaxTrim

                                when (activeMode) {
                                    TrimDragMode.LEFT_HANDLE -> {
                                        val minStart = (initEndMs - maxTrim).coerceAtLeast(0L)
                                        val maxStart = (initEndMs - safeMin).coerceAtLeast(minStart)
                                        val newStart = (initStartMs + deltaMs).coerceIn(minStart, maxStart)
                                        latestOnChange(newStart, initEndMs, newStart)
                                    }
                                    TrimDragMode.RIGHT_HANDLE -> {
                                        val minEnd = (initStartMs + safeMin).coerceAtMost(safeTotal)
                                        val maxEnd = (initStartMs + maxTrim).coerceAtMost(safeTotal)
                                        val newEnd = (initEndMs + deltaMs).coerceIn(minEnd, maxEnd)
                                        latestOnChange(initStartMs, newEnd, (newEnd - 120L).coerceAtLeast(initStartMs))
                                    }
                                    TrimDragMode.MOVE_WINDOW -> {
                                        val span = (initEndMs - initStartMs).coerceIn(safeMin, maxTrim)
                                        val newStart = (initStartMs + deltaMs).coerceIn(0L, (safeTotal - span).coerceAtLeast(0L))
                                        val newEnd = (newStart + span).coerceAtMost(safeTotal)
                                        latestOnChange(newStart, newEnd, newStart)
                                    }
                                    TrimDragMode.SCRUB_PLAYHEAD -> {
                                        val targetMs = ((change.position.x / totalWidthPx) * safeTotal).toLong()
                                            .coerceIn(initStartMs, initEndMs)
                                        latestOnChange(initStartMs, initEndMs, targetMs)
                                    }
                                    TrimDragMode.NONE -> Unit
                                }
                            },
                            onDragEnd = {
                                val finishedMode = activeMode
                                activeMode = TrimDragMode.NONE
                                latestOnDragEnd(finishedMode)
                            },
                            onDragCancel = {
                                val finishedMode = activeMode
                                activeMode = TrimDragMode.NONE
                                latestOnDragEnd(finishedMode)
                            }
                        )
                    }
                    .pointerInput(safeTotal, totalWidthPx) {
                        detectTapGestures { offset ->
                            val tappedMs = ((offset.x / totalWidthPx) * safeTotal).toLong().coerceIn(0L, safeTotal)
                            if (tappedMs in latestStart..latestEnd) {
                                latestOnChange(latestStart, latestEnd, tappedMs)
                            } else {
                                // Tap outside window shifts the trimmed segment smoothly to start right there
                                val span = (latestEnd - latestStart).coerceIn(safeMin, latestMaxTrim)
                                val newStart = tappedMs.coerceIn(0L, (safeTotal - span).coerceAtLeast(0L))
                                val newEnd = (newStart + span).coerceAtMost(safeTotal)
                                latestOnDragStart(TrimDragMode.MOVE_WINDOW)
                                latestOnChange(newStart, newEnd, newStart)
                                latestOnDragEnd(TrimDragMode.MOVE_WINDOW)
                            }
                        }
                    }
            )
        }

        // Clean duration ruler underneath the video shots filmstrip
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

private tailrec fun Context.findTrimmerActivityWindow(): android.view.Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findTrimmerActivityWindow()
    else -> null
}
