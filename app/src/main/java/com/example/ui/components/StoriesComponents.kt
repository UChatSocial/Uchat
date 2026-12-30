package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.view.Gravity
import android.view.KeyEvent
import android.view.Surface
import android.view.TextureView
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.model.StoryAuthorGroup
import com.example.data.model.StoryItem
import com.example.data.model.StoryTextOverlay
import com.example.data.model.UserProfile
import com.example.media.StoryMediaPreloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Intercepts hardware volume keys while the story viewer is open so the device's built-in
 * system volume bar never appears — instead driving UChat's gradient top status-bar volume bar.
 */
object StoryVolumeController {
    @Volatile
    var isViewerActive: Boolean = false

    private val _volumeLevel = MutableStateFlow(0.6f)
    val volumeLevel: StateFlow<Float> = _volumeLevel.asStateFlow()

    private val _indicatorTrigger = MutableStateFlow(0L)
    val indicatorTrigger: StateFlow<Long> = _indicatorTrigger.asStateFlow()

    fun syncFromSystem(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        _volumeLevel.value = cur.toFloat() / max.toFloat()
    }

    fun handleKeyEvent(context: Context, keyCode: Int, action: Int): Boolean {
        if (!isViewerActive) return false
        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }
        if (action == KeyEvent.ACTION_DOWN) {
            val dir = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                AudioManager.ADJUST_RAISE
            } else {
                AudioManager.ADJUST_LOWER
            }
            adjustVolume(context, dir)
        }
        // Always consume both DOWN and UP so the system volume HUD never opens
        return true
    }

    fun adjustVolume(context: Context, direction: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0) }
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        _volumeLevel.value = cur.toFloat() / max.toFloat()
        _indicatorTrigger.value = _indicatorTrigger.value + 1L
    }

    fun showIndicator() {
        _indicatorTrigger.value = _indicatorTrigger.value + 1L
    }
}

private val StoryUnseenRingBrush = Brush.sweepGradient(
    colors = listOf(
        Color(0xFF00E5FF),
        Color(0xFF22C55E),
        Color(0xFF3B82F6),
        Color(0xFF00E5FF)
    )
)

private val StorySeenSegmentColor = Color(0xFF6B7280)

private fun parseColorHexSafe(hex: String, fallback: Color = Color.White): Color =
    runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(fallback)

private fun colorToHex6(color: Color): String {
    val rgb = color.toArgb() and 0xFFFFFF
    return String.format("#%06X", rgb)
}

private fun hexToHsv(hex: String, fallback: FloatArray = floatArrayOf(0f, 0f, 1f)): FloatArray {
    val out = FloatArray(3)
    val ok = runCatching {
        AndroidColor.colorToHSV(AndroidColor.parseColor(hex), out)
        true
    }.getOrDefault(false)
    return if (ok) out else fallback
}

private fun hsvToColor(hue: Float, sat: Float, value: Float): Color =
    Color(AndroidColor.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))))

private fun formatStoryRelativeTime(createdAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diffSec = ((nowMs - createdAtMs).coerceAtLeast(0L)) / 1000L
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        else -> "${diffSec / 3600L}h ago"
    }
}

/**
 * Draws a segmented circular border divided into equal arcs matching the author's story count.
 * Unseen story arcs glow cyan/emerald/blue; seen arcs turn muted grey.
 */
@Composable
fun SegmentedStoryRing(
    stories: List<StoryItem>,
    seenStoryIds: Set<String>,
    size: Dp,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val innerPadding = strokeWidth + 2.5.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val count = stories.size.coerceAtLeast(1)
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val gapDeg = if (count <= 1) 0f else if (count <= 6) 8f else 5f
            val sweepDeg = ((360f - gapDeg * count) / count).coerceAtLeast(4f)
            val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round)

            for (i in 0 until count) {
                val startAngle = -90f + i * (sweepDeg + gapDeg) + gapDeg / 2f
                val isSeen = i < stories.size && stories[i].id in seenStoryIds
                if (isSeen) {
                    drawArc(
                        color = StorySeenSegmentColor,
                        startAngle = startAngle,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = strokeStyle
                    )
                } else {
                    drawArc(
                        brush = StoryUnseenRingBrush,
                        startAngle = startAngle,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = strokeStyle
                    )
                }
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size((size - innerPadding * 2).coerceAtLeast(18.dp))
                .clip(CircleShape)
        ) {
            content()
        }
    }
}

/**
 * Exact Telegram-style pull-down morphing header for UChat home Chats.
 * Driven continuously by [expandProgress] in `0f..1f`:
 * - At 0f: compact circular story avatar sits inline beside the "UChat" brand title.
 * - While pulling down: title shifts up smoothly and the avatar grows & glides straight down
 *   into the expanded horizontal stories row (with NO "My Story" circle).
 */
@Composable
fun MorphingTelegramStoryHeader(
    expandProgressProvider: () -> Float,
    statusBarTop: Dp,
    groups: List<StoryAuthorGroup>,
    seenStoryIds: Set<String>,
    profileByUid: Map<String, UserProfile>,
    onOpenStoryGroup: (StoryAuthorGroup) -> Unit,
    trailingActions: @Composable () -> Unit
) {
    val p = expandProgressProvider().coerceIn(0f, 1f)
    val hasStories = groups.isNotEmpty()
    val effectiveP = if (hasStories) p else 0f

    val collapsedHeaderHeight = 58.dp
    val expandedHeaderHeight = 148.dp
    val totalHeight = lerp(collapsedHeaderHeight, expandedHeaderHeight, effectiveP)

    val firstGroup = groups.firstOrNull()
    val firstProfile = firstGroup?.let { profileByUid[it.authorId] }
    val firstName = firstProfile?.displayName?.ifBlank { firstProfile.username } ?: "UChat"

    // Continuous morph values for the lead story avatar (inline beside title -> expanded row slot)
    val avatarSize = lerp(34.dp, 62.dp, effectiveP)
    val avatarStroke = lerp(2.dp, 2.8.dp, effectiveP)
    val avatarX = lerp(16.dp, 18.dp, effectiveP)
    val avatarY = lerp(12.dp, 54.dp, effectiveP)

    // Continuous morph values for the "UChat" title (next to avatar -> top-left above expanded row)
    val titleX = lerp(if (hasStories) 58.dp else 20.dp, 20.dp, effectiveP)
    val titleY = lerp(14.dp, 10.dp, effectiveP)
    val titleSizeSp = 23f - (1.5f * effectiveP)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = statusBarTop)
            .height(totalHeight)
            .testTag("morphing_story_header")
    ) {
        // Brand Title ("UChat") smoothly shifting upward as stories expand
        Text(
            text = "UChat",
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = titleSizeSp.sp),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .offset(x = titleX, y = titleY)
                .clickable(enabled = hasStories) {
                    firstGroup?.let(onOpenStoryGroup)
                }
        )

        // Trailing header icons stay crisp on the top-right
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 5.dp, end = 8.dp)
        ) {
            trailingActions()
        }

        // Expanded horizontal row for remaining authors (and first author name/badge when expanded)
        if (hasStories && effectiveP > 0.08f) {
            val rowAlpha = ((effectiveP - 0.12f) / 0.88f).coerceIn(0f, 1f)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = 54.dp)
                    .graphicsLayer { alpha = rowAlpha }
                    .testTag("expanded_stories_row")
            ) {
                itemsIndexed(groups, key = { _, g -> g.authorId }) { idx, group ->
                    val profile = profileByUid[group.authorId]
                    val displayName = profile?.displayName?.ifBlank { profile.username } ?: "UChat"
                    val isVerified = profile?.hasVerifiedBadge() == true || profile == null

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenStoryGroup(group) }
                            .testTag("story_avatar_item_${group.authorId}")
                    ) {
                        // Index 0 renders its ring via the morphing hero avatar below for seamless continuity
                        if (idx == 0 && effectiveP < 0.99f) {
                            Spacer(modifier = Modifier.size(62.dp))
                        } else {
                            SegmentedStoryRing(
                                stories = group.stories,
                                seenStoryIds = seenStoryIds,
                                size = 62.dp,
                                strokeWidth = 2.8.dp
                            ) {
                                UserAvatar(
                                    name = displayName,
                                    avatarBase64 = profile?.avatarBase64,
                                    size = 52.dp,
                                    online = false,
                                    showOfflineDot = false,
                                    isServiceNotification = profile?.isServiceNotificationAccount() == true
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = if (group.hasUnseen) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isVerified) {
                                Spacer(Modifier.width(3.dp))
                                VerifiedBlueBadge(size = 12.dp)
                            }
                        }
                    }
                }
            }
        }

        // Morphing lead avatar — stays continuously rendered between collapsed (0f) and expanded (0.99f)
        if (firstGroup != null && effectiveP < 0.99f) {
            Box(
                modifier = Modifier
                    .offset(x = avatarX, y = avatarY)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Open stories") {
                        onOpenStoryGroup(firstGroup)
                    }
                    .testTag("header_collapsed_story_avatar")
            ) {
                SegmentedStoryRing(
                    stories = firstGroup.stories,
                    seenStoryIds = seenStoryIds,
                    size = avatarSize,
                    strokeWidth = avatarStroke
                ) {
                    UserAvatar(
                        name = firstName,
                        avatarBase64 = firstProfile?.avatarBase64,
                        size = (avatarSize - avatarStroke * 2 - 5.dp).coerceAtLeast(22.dp),
                        online = false,
                        showOfflineDot = false,
                        isServiceNotification = firstProfile?.isServiceNotificationAccount() == true
                    )
                }
            }
        }
    }
}

/**
 * Full-screen Story Preview & Editor for Admins and Affiliates.
 * Supports drag + pinch-to-zoom text boxes, drag-to-top-left delete trash zone,
 * full HSV color picker (pure white solid #FFFFFF support), rounded corner slider,
 * and silent clickable embedded URLs.
 */
@Composable
fun StoryEditorOverlay(
    mediaUri: Uri,
    isVideo: Boolean,
    isUploading: Boolean,
    uploadProgress: Float,
    onDismiss: () -> Unit,
    onPublish: (caption: String, overlays: List<StoryTextOverlay>) -> Unit
) {
    ConfigureEdgeToEdgeDialogWindow(dimAmount = 0f, forceLightSystemBarIcons = false)

    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val statusBarTop = rememberSafeStatusBarTopDp()

    BackHandler(enabled = !isUploading) { onDismiss() }

    val overlays = remember { mutableStateListOf<StoryTextOverlay>() }
    var editingOverlay by remember { mutableStateOf<StoryTextOverlay?>(null) }
    var caption by remember { mutableStateOf("") }
    var isMuted by remember { mutableStateOf(false) }
    var previewBitmap by remember(mediaUri, isVideo) { mutableStateOf<Bitmap?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var draggingOverlayId by remember { mutableStateOf<String?>(null) }
    var isOverDeleteZone by remember { mutableStateOf(false) }

    val deleteScale by animateFloatAsState(
        targetValue = if (isOverDeleteZone) 1.24f else 1.0f,
        animationSpec = tween(140),
        label = "story_delete_zone_scale"
    )

    DisposableEffect(mediaUri, isVideo) {
        onDispose {
            runCatching {
                videoViewRef?.setOnPreparedListener(null)
                videoViewRef?.stopPlayback()
            }
            videoViewRef = null
            mediaPlayerRef = null
        }
    }

    LaunchedEffect(mediaUri, isVideo) {
        if (!isVideo) {
            previewBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(mediaUri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }.getOrNull()
            }
        }
    }

    LaunchedEffect(isMuted, mediaPlayerRef) {
        runCatching {
            val vol = if (isMuted) 0f else 1f
            mediaPlayerRef?.setVolume(vol, vol)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } }
            .testTag("story_editor_overlay")
    ) {
        // Media Stage + Draggable & Pinch-Zoomable Text Overlays
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val deleteZoneCenterX = with(density) { 40.dp.toPx() }
            val deleteZoneCenterY = with(density) { (statusBarTop + 34.dp).toPx() }
            val deleteZoneHitRadiusPx = with(density) { 74.dp.toPx() }

            if (isVideo) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            val vv = VideoView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    Gravity.CENTER
                                )
                                setVideoURI(mediaUri)
                                setOnPreparedListener { mp ->
                                    mediaPlayerRef = mp
                                    mp.isLooping = true
                                    val vol = if (isMuted) 0f else 1f
                                    mp.setVolume(vol, vol)
                                    start()
                                }
                                setOnErrorListener { _, _, _ -> true }
                                videoViewRef = this
                            }
                            addView(vv)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Story photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            // Draggable + Pinch-to-Zoom text boxes (drag to top-left trash icon to delete)
            overlays.forEach { boxItem ->
                var boxSize by remember(boxItem.id) { mutableStateOf(IntSize.Zero) }
                var liveX by remember(boxItem.id) { mutableFloatStateOf(boxItem.xFraction) }
                var liveY by remember(boxItem.id) { mutableFloatStateOf(boxItem.yFraction) }
                var liveScale by remember(boxItem.id) { mutableFloatStateOf(boxItem.scale) }
                LaunchedEffect(boxItem.xFraction, boxItem.yFraction, boxItem.scale) {
                    liveX = boxItem.xFraction
                    liveY = boxItem.yFraction
                    liveScale = boxItem.scale
                }
                val isBeingDragged = draggingOverlayId == boxItem.id
                val shrinkForDelete = isBeingDragged && isOverDeleteZone
                val visualScale by animateFloatAsState(
                    targetValue = if (shrinkForDelete) 0.68f else 1f,
                    animationSpec = tween(120),
                    label = "drag_box_scale_${boxItem.id}"
                )

                Box(
                    modifier = Modifier
                        .onSizeChanged { boxSize = it }
                        .offset {
                            val pxX = (liveX * containerWidthPx - boxSize.width / 2f).roundToInt()
                            val pxY = (liveY * containerHeightPx - boxSize.height / 2f).roundToInt()
                            IntOffset(pxX, pxY)
                        }
                        .graphicsLayer {
                            scaleX = visualScale
                            scaleY = visualScale
                            alpha = if (shrinkForDelete) 0.50f else 1f
                        }
                        .pointerInput(boxItem.id, containerWidthPx, containerHeightPx) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val isSinglePan = abs(zoom - 1f) < 0.015f
                                if (draggingOverlayId == null && isSinglePan) {
                                    draggingOverlayId = boxItem.id
                                    isOverDeleteZone = false
                                }
                                if (zoom != 1f) {
                                    liveScale = (liveScale * zoom).coerceIn(0.45f, 2.8f)
                                }
                                liveX = (liveX + pan.x / containerWidthPx).coerceIn(0.05f, 0.95f)
                                liveY = (liveY + pan.y / containerHeightPx).coerceIn(0.04f, 0.86f)

                                val boxCenterPxX = liveX * containerWidthPx
                                val boxCenterPxY = liveY * containerHeightPx
                                val dx = boxCenterPxX - deleteZoneCenterX
                                val dy = boxCenterPxY - deleteZoneCenterY
                                val hitDelete = isSinglePan &&
                                    (dx * dx + dy * dy) <= (deleteZoneHitRadiusPx * deleteZoneHitRadiusPx)
                                if (hitDelete != isOverDeleteZone) {
                                    isOverDeleteZone = hitDelete
                                    if (hitDelete) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            }
                        }
                        .pointerInput(boxItem.id) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val anyPressed = event.changes.any { it.pressed }
                                    if (!anyPressed && draggingOverlayId == boxItem.id) {
                                        if (isOverDeleteZone) {
                                            overlays.removeAll { it.id == boxItem.id }
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        } else {
                                            val idx = overlays.indexOfFirst { it.id == boxItem.id }
                                            if (idx >= 0) {
                                                overlays[idx] = overlays[idx].copy(
                                                    xFraction = liveX,
                                                    yFraction = liveY,
                                                    scale = liveScale
                                                )
                                            }
                                        }
                                        draggingOverlayId = null
                                        isOverDeleteZone = false
                                    } else if (!anyPressed) {
                                        val idx = overlays.indexOfFirst { it.id == boxItem.id }
                                        if (idx >= 0 && (overlays[idx].scale != liveScale || overlays[idx].xFraction != liveX || overlays[idx].yFraction != liveY)) {
                                            overlays[idx] = overlays[idx].copy(
                                                xFraction = liveX,
                                                yFraction = liveY,
                                                scale = liveScale
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        .clickable {
                            editingOverlay = boxItem.copy(
                                xFraction = liveX,
                                yFraction = liveY,
                                scale = liveScale
                            )
                        }
                        .testTag("story_editor_overlay_box_${boxItem.id}")
                ) {
                    StoryOverlayBoxVisual(overlay = boxItem.copy(scale = liveScale))
                }
            }
        }

        // Top Controls Bar (switches left slot into a red Trash Drop Zone while dragging!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = statusBarTop + 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (draggingOverlayId != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .graphicsLayer {
                            scaleX = deleteScale
                            scaleY = deleteScale
                        }
                        .clip(CircleShape)
                        .background(
                            if (isOverDeleteZone) Color(0xFFEF4444) else Color(0xFF1F2937).copy(alpha = 0.85f)
                        )
                        .border(
                            width = if (isOverDeleteZone) 2.5.dp else 1.5.dp,
                            color = if (isOverDeleteZone) Color.White else Color(0xFFEF4444).copy(alpha = 0.85f),
                            shape = CircleShape
                        )
                        .testTag("story_editor_delete_drop_zone")
                ) {
                    Icon(
                        imageVector = if (isOverDeleteZone) Icons.Filled.Delete else Icons.Filled.DeleteOutline,
                        contentDescription = "Drag here to delete text box",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = { if (!isUploading) onDismiss() },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.50f))
                        .testTag("story_editor_close_btn")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close story editor", tint = Color.White)
                }
            }

            if (draggingOverlayId != null) {
                Surface(
                    color = if (isOverDeleteZone) Color(0xFFEF4444).copy(alpha = 0.90f) else Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (isOverDeleteZone) "Release to delete" else "Drag to top-left to delete",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isVideo) {
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.50f))
                                .testTag("story_editor_mute_btn")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute video" else "Mute video",
                                tint = Color.White
                            )
                        }
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !isUploading) {
                                val newBox = StoryTextOverlay(
                                    id = UUID.randomUUID().toString(),
                                    text = "",
                                    xFraction = 0.5f,
                                    yFraction = (0.38f + (overlays.size % 3) * 0.12f).coerceIn(0.25f, 0.70f),
                                    fontSizeSp = 22f,
                                    scale = 1.0f,
                                    textColorHex = "#FFFFFF",
                                    bgStyle = StoryTextOverlay.BG_CUSTOM,
                                    bgColorHex = "#FFFFFF",
                                    bgAlpha = 1.0f,
                                    cornerRadiusDp = 14f
                                )
                                editingOverlay = newBox.copy(textColorHex = "#000000")
                            }
                            .testTag("story_editor_add_text_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.TextFields, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("Add Text", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Bottom Caption & Share Bar (cleared above Android 3-button nav bar AND keyboard)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.94f))
                    )
                )
                .safeNavAndImePadding()
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (overlays.isNotEmpty() && !isUploading && draggingOverlayId == null) {
                Text(
                    text = "Pinch to zoom • Drag to move or top-left to delete • Tap to edit",
                    color = Color.White.copy(alpha = 0.74f),
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (isUploading) {
                LinearProgressIndicator(
                    progress = { uploadProgress.coerceIn(0.05f, 1f) },
                    color = Color(0xFF00E5FF),
                    trackColor = Color.White.copy(alpha = 0.2f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(500) },
                    placeholder = { Text("Add a caption...", color = Color.White.copy(alpha = 0.55f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00E5FF),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
                        focusedContainerColor = Color(0xFF14181F).copy(alpha = 0.90f),
                        unfocusedContainerColor = Color(0xFF14181F).copy(alpha = 0.80f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("story_editor_caption_input")
                )
                Button(
                    onClick = { onPublish(caption, overlays.toList()) },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("story_editor_publish_btn")
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    editingOverlay?.let { target ->
        val isExisting = overlays.any { it.id == target.id }
        StoryTextBoxEditDialog(
            initial = target,
            isExisting = isExisting,
            onDismiss = { editingOverlay = null },
            onDelete = {
                overlays.removeAll { it.id == target.id }
                editingOverlay = null
            },
            onSave = { updated ->
                val idx = overlays.indexOfFirst { it.id == updated.id }
                if (idx >= 0) {
                    overlays[idx] = updated
                } else {
                    overlays.add(updated)
                }
                editingOverlay = null
            }
        )
    }
}

@Composable
private fun StoryTextBoxEditDialog(
    initial: StoryTextOverlay,
    isExisting: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (StoryTextOverlay) -> Unit
) {
    var text by remember(initial.id) { mutableStateOf(initial.text) }
    var fontSize by remember(initial.id) { mutableFloatStateOf(initial.fontSizeSp) }
    var textColorHex by remember(initial.id) { mutableStateOf(initial.textColorHex) }
    var bgColorHex by remember(initial.id) { mutableStateOf(initial.bgColorHex) }
    var bgAlpha by remember(initial.id) { mutableFloatStateOf(initial.bgAlpha) }
    var cornerRadius by remember(initial.id) { mutableFloatStateOf(initial.cornerRadiusDp) }
    var linkInput by remember(initial.id) { mutableStateOf(initial.linkUrl.orEmpty()) }
    var linkError by remember { mutableStateOf<String?>(null) }
    var editingBgColorTab by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = { Text(if (isExisting) "Edit Text Box" else "Add Text Box", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(280) },
                    label = { Text("Text") },
                    placeholder = { Text("Write anything...") },
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_textbox_text_input")
                )

                // Live Preview
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF111827))
                        .padding(12.dp)
                ) {
                    StoryOverlayBoxVisual(
                        overlay = initial.copy(
                            text = text.ifBlank { "Preview" },
                            fontSizeSp = fontSize,
                            scale = 1.0f,
                            textColorHex = textColorHex,
                            bgStyle = if (bgAlpha <= 0.01f) StoryTextOverlay.BG_NONE else StoryTextOverlay.BG_CUSTOM,
                            bgColorHex = bgColorHex,
                            bgAlpha = bgAlpha,
                            cornerRadiusDp = cornerRadius,
                            linkUrl = linkInput.trim().takeIf { it.isNotEmpty() }
                        )
                    )
                }

                // Color Target Switch (Text Color vs Container Color)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val textSelected = !editingBgColorTab
                    Surface(
                        color = if (textSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (textSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                RoundedCornerShape(10.dp)
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { editingBgColorTab = false }
                            .testTag("story_color_tab_text")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 8.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(parseColorHexSafe(textColorHex))
                                    .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Text Color", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    val bgSelected = editingBgColorTab
                    Surface(
                        color = if (bgSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (bgSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                RoundedCornerShape(10.dp)
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { editingBgColorTab = true }
                            .testTag("story_color_tab_container")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 8.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(parseColorHexSafe(bgColorHex).copy(alpha = bgAlpha.coerceAtLeast(0.15f)))
                                    .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Container", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Full Custom HSV Color Picker (solid pure #FFFFFF stays 100% opaque!)
                StoryHsvColorPicker(
                    hexColor = if (editingBgColorTab) bgColorHex else textColorHex,
                    onHexColorChanged = { newHex ->
                        if (editingBgColorTab) {
                            bgColorHex = newHex
                            if (newHex.equals("#FFFFFF", ignoreCase = true) || bgAlpha < 0.05f) {
                                bgAlpha = 1.0f
                            }
                        } else {
                            textColorHex = newHex
                        }
                    }
                )

                if (editingBgColorTab) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Container opacity", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${(bgAlpha * 100f).roundToInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Slider(
                            value = bgAlpha,
                            onValueChange = { bgAlpha = it },
                            valueRange = 0f..1f,
                            modifier = Modifier.testTag("story_textbox_opacity_slider")
                        )
                    }
                }

                // Text Size Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Text size", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${fontSize.roundToInt()} sp", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 12f..48f,
                        modifier = Modifier.testTag("story_textbox_size_slider")
                    )
                }

                // Rounded Corner Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Rounded corners", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${cornerRadius.roundToInt()} dp", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Slider(
                        value = cornerRadius,
                        onValueChange = { cornerRadius = it },
                        valueRange = 0f..40f,
                        modifier = Modifier.testTag("story_textbox_corner_slider")
                    )
                }

                Text(
                    text = "Tip: Pinch in or out on the text box to resize it.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Optional Embedded Link (silent — no "Open link" badge rendered)
                OutlinedTextField(
                    value = linkInput,
                    onValueChange = {
                        linkInput = it.take(500)
                        linkError = null
                    },
                    label = { Text("Embed link (Optional)") },
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    isError = linkError != null,
                    supportingText = linkError?.let { msg -> { Text(msg) } },
                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_textbox_link_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedText = text.trim()
                    if (trimmedText.isEmpty()) return@Button
                    val rawLink = linkInput.trim()
                    val finalLink = if (rawLink.isEmpty()) {
                        null
                    } else {
                        val normalized = UChatBrowserController.normalizeWebUrl(rawLink)
                        if (normalized == null) {
                            linkError = "Enter a valid website link (https://...)"
                            return@Button
                        }
                        normalized
                    }
                    onSave(
                        initial.copy(
                            text = trimmedText,
                            fontSizeSp = fontSize.coerceIn(12f, 48f),
                            textColorHex = textColorHex,
                            bgStyle = if (bgAlpha <= 0.01f) StoryTextOverlay.BG_NONE else StoryTextOverlay.BG_CUSTOM,
                            bgColorHex = bgColorHex,
                            bgAlpha = bgAlpha.coerceIn(0f, 1f),
                            cornerRadiusDp = cornerRadius.coerceIn(0f, 40f),
                            linkUrl = finalLink
                        )
                    )
                },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("story_textbox_save_btn")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isExisting) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("story_textbox_delete_btn")
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
private fun StoryHsvColorPicker(
    hexColor: String,
    onHexColorChanged: (String) -> Unit
) {
    val initialHsv = remember(hexColor) { hexToHsv(hexColor) }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember(hexColor) { mutableStateOf(hexColor.uppercase()) }

    LaunchedEffect(hexColor) {
        val currentComputed = colorToHex6(hsvToColor(hue, sat, value))
        if (!currentComputed.equals(hexColor, ignoreCase = true)) {
            val hsv = hexToHsv(hexColor)
            hue = hsv[0]
            sat = hsv[1]
            value = hsv[2]
        }
    }

    fun emit() {
        val hex = colorToHex6(hsvToColor(hue, sat, value))
        hexInput = hex
        onHexColorChanged(hex)
    }

    val hueColor = remember(hue) { hsvToColor(hue, 1f, 1f) }
    val hueStops = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        sat = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        value = (1f - offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                        emit()
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        sat = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        value = (1f - change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                        emit()
                    }
                }
                .testTag("story_hsv_sv_pad")
        ) {
            drawRect(brush = Brush.horizontalGradient(listOf(Color.White, hueColor)))
            drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            val selectorX = sat * size.width
            val selectorY = (1f - value) * size.height
            drawCircle(
                color = Color.White,
                radius = 9.dp.toPx(),
                center = Offset(selectorX, selectorY),
                style = Stroke(width = 2.5.dp.toPx())
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.65f),
                radius = 11.dp.toPx(),
                center = Offset(selectorX, selectorY),
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(13.dp))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(13.dp))
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        hue = ((offset.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                        emit()
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        hue = ((change.position.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                        emit()
                    }
                }
                .testTag("story_hsv_hue_bar")
        ) {
            drawRoundRect(
                brush = Brush.horizontalGradient(hueStops),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
            val thumbX = (hue / 360f).coerceIn(0f, 1f) * size.width
            drawCircle(
                color = Color.White,
                radius = 10.dp.toPx(),
                center = Offset(thumbX, size.height / 2f),
                style = Stroke(width = 3.dp.toPx())
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(hsvToColor(hue, sat, value))
                    .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            )
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val cleaned = raw.trim().uppercase().take(7)
                    hexInput = cleaned
                    if (Regex("^#[0-9A-F]{6}$").matches(cleaned)) {
                        val hsv = hexToHsv(cleaned)
                        hue = hsv[0]
                        sat = hsv[1]
                        value = hsv[2]
                        onHexColorChanged(cleaned)
                    }
                },
                label = { Text("Hex") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("story_hsv_hex_input")
            )
        }
    }
}

@Composable
private fun StoryOverlayBoxVisual(
    overlay: StoryTextOverlay,
    modifier: Modifier = Modifier
) {
    val s = overlay.scale.coerceIn(0.45f, 2.8f)
    val textColor = parseColorHexSafe(overlay.textColorHex, Color.White)
    val baseBgColor = parseColorHexSafe(overlay.bgColorHex, Color.Black)
    val resolvedBgAlpha = if (overlay.bgStyle == StoryTextOverlay.BG_NONE) 0f else overlay.bgAlpha.coerceIn(0f, 1f)
    val bgColor = if (resolvedBgAlpha >= 0.99f) baseBgColor else baseBgColor.copy(alpha = resolvedBgAlpha)
    val shape = RoundedCornerShape((overlay.cornerRadiusDp.coerceIn(0f, 40f) * s).dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .widthIn(max = 350.dp)
            .clip(shape)
            .background(bgColor)
            .padding(
                horizontal = (14f * s).dp,
                vertical = (8f * s).dp
            )
    ) {
        Text(
            text = overlay.text,
            color = textColor,
            fontSize = (overlay.fontSizeSp.coerceIn(12f, 48f) * s).sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge.copy(
                shadow = if (resolvedBgAlpha < 0.25f) {
                    Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 2f), blurRadius = 6f)
                } else null
            )
        )
    }
}

/**
 * Full-screen Story Viewer with smooth 3D cuboidal transitions between profiles,
 * preloaded zero-lag photos & TextureView video playback (compatible with 3D cube rotation!).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StoryViewerOverlay(
    groups: List<StoryAuthorGroup>,
    initialAuthorId: String,
    profileByUid: Map<String, UserProfile>,
    currentUserId: String,
    isCurrentUserAdmin: Boolean,
    onMarkSeen: (String) -> Unit,
    onDeleteStory: (StoryItem) -> Unit,
    onDismiss: () -> Unit
) {
    ConfigureEdgeToEdgeDialogWindow(dimAmount = 0f, forceLightSystemBarIcons = false)

    // Keep dialog window protected from capture AND intercept hardware volume keys
    // so only UChat's custom top status bar gradient volume indicator shows.
    val hostView = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val statusBarTop = rememberSafeStatusBarTopDp()
    val scope = rememberCoroutineScope()

    var currentVolume by remember { mutableFloatStateOf(StoryVolumeController.volumeLevel.value) }
    var volumeTrigger by remember { mutableStateOf(0L) }
    var showVolumeHud by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        StoryVolumeController.syncFromSystem(context)
        currentVolume = StoryVolumeController.volumeLevel.value
        launch {
            StoryVolumeController.volumeLevel.collect { lvl ->
                currentVolume = lvl
            }
        }
        launch {
            var lastSeen = StoryVolumeController.indicatorTrigger.value
            StoryVolumeController.indicatorTrigger.collect { tick ->
                if (tick != lastSeen) {
                    lastSeen = tick
                    volumeTrigger = tick
                    showVolumeHud = true
                }
            }
        }
    }

    LaunchedEffect(volumeTrigger) {
        if (volumeTrigger > 0L) {
            delay(1750L)
            showVolumeHud = false
        }
    }

    DisposableEffect(hostView, context) {
        StoryVolumeController.isViewerActive = true
        val win = (hostView.parent as? DialogWindowProvider)?.window
        win?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val originalCallback = win?.callback
        if (win != null && originalCallback != null) {
            win.callback = object : Window.Callback by originalCallback {
                override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                    if (StoryVolumeController.handleKeyEvent(context, event.keyCode, event.action)) {
                        return true
                    }
                    return originalCallback.dispatchKeyEvent(event)
                }
            }
        }
        onDispose {
            StoryVolumeController.isViewerActive = false
            if (win != null && originalCallback != null) {
                runCatching { win.callback = originalCallback }
            }
            win?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    BackHandler { onDismiss() }

    if (groups.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val initialPage = remember(initialAuthorId) {
        groups.indexOfFirst { it.authorId == initialAuthorId }.coerceIn(0, groups.lastIndex)
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { groups.size }
    )

    // Preload active story group first, then nearby groups in the background
    LaunchedEffect(groups, initialPage) {
        val currentGroup = groups.getOrNull(initialPage)
        val prioritized = buildList {
            if (currentGroup != null) addAll(currentGroup.stories)
            groups.forEachIndexed { idx, g ->
                if (idx != initialPage) addAll(g.stories)
            }
        }
        StoryMediaPreloader.preloadStories(context, prioritized)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { keyEvt ->
                val native = keyEvt.nativeKeyEvent
                if (keyEvt.type == KeyEventType.KeyDown || keyEvt.type == KeyEventType.KeyUp) {
                    StoryVolumeController.handleKeyEvent(context, native.keyCode, native.action)
                } else {
                    false
                }
            }
            .testTag("story_viewer_overlay")
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { idx -> groups.getOrNull(idx)?.authorId ?: idx },
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val group = groups.getOrNull(page) ?: return@HorizontalPager
            val isActivePage = pagerState.currentPage == page

            // Compute pageOffset inside graphicsLayer & drawBehind so 3D cube rotation runs
            // 100% on the GPU RenderThread with ZERO Compose recompositions per frame!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                        cameraDistance = 16f * density.density
                        transformOrigin = TransformOrigin(
                            pivotFractionX = if (pageOffset > 0f) 0f else 1f,
                            pivotFractionY = 0.5f
                        )
                        rotationY = (-pageOffset * 88f).coerceIn(-90f, 90f)
                    }
            ) {
                StoryGroupPageContent(
                    group = group,
                    isActivePage = isActivePage,
                    statusBarTop = statusBarTop,
                    systemVolumeLevel = currentVolume,
                    profileByUid = profileByUid,
                    currentUserId = currentUserId,
                    isCurrentUserAdmin = isCurrentUserAdmin,
                    onMarkSeen = onMarkSeen,
                    onDeleteStory = onDeleteStory,
                    onRequestNextGroup = {
                        if (page < groups.lastIndex) {
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page + 1,
                                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                                )
                            }
                        } else {
                            onDismiss()
                        }
                    },
                    onRequestPrevGroup = {
                        if (page > 0) {
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page - 1,
                                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                                )
                            }
                        }
                    },
                    onDismiss = onDismiss
                )

                // GPU-only cuboidal shading while rotating between profiles
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            val dimAlpha = (abs(pageOffset) * 0.55f).coerceIn(0f, 0.55f)
                            if (dimAlpha > 0.01f) {
                                drawRect(color = Color.Black.copy(alpha = dimAlpha))
                            }
                        }
                )
            }
        }

        // Custom Top Status Bar Gradient Volume Bar (replaces the device's built-in volume HUD)
        StoryTopGradientVolumeBar(
            visible = showVolumeHud,
            volumeLevel = currentVolume,
            statusBarTop = statusBarTop,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun StoryTopGradientVolumeBar(
    visible: Boolean,
    volumeLevel: Float,
    statusBarTop: Dp,
    modifier: Modifier = Modifier
) {
    val animatedLevel by animateFloatAsState(
        targetValue = volumeLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "story_top_gradient_volume"
    )
    val volumeBrush = remember(animatedLevel) {
        if (animatedLevel <= 0.005f) {
            Brush.horizontalGradient(listOf(Color(0xFF6B7280), Color(0xFF9CA3AF)))
        } else {
            Brush.horizontalGradient(
                listOf(
                    Color(0xFF00E5FF),
                    Color(0xFF22C55E),
                    Color(0xFF6366F1),
                    Color(0xFFEC4899)
                )
            )
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(140)) + slideInVertically(tween(180)) { -it / 2 },
        exit = fadeOut(tween(260)) + slideOutVertically(tween(220)) { -it / 2 },
        modifier = modifier
            .fillMaxWidth()
            .testTag("story_custom_volume_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                    )
                )
        ) {
            // Sleek full-width glowing gradient bar right along the top status bar edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBarTop.coerceAtLeast(18.dp))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedLevel.coerceAtLeast(0.02f))
                            .clip(RoundedCornerShape(50))
                            .background(volumeBrush)
                    )
                }
            }
            // Minimal speaker + percentage pill just under the status bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(
                        width = 1.dp,
                        brush = volumeBrush,
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (animatedLevel <= 0.005f) {
                        Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = "Story volume",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${(animatedLevel * 100f).roundToInt()}%",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun StoryGroupPageContent(
    group: StoryAuthorGroup,
    isActivePage: Boolean,
    statusBarTop: Dp,
    systemVolumeLevel: Float,
    profileByUid: Map<String, UserProfile>,
    currentUserId: String,
    isCurrentUserAdmin: Boolean,
    onMarkSeen: (String) -> Unit,
    onDeleteStory: (StoryItem) -> Unit,
    onRequestNextGroup: () -> Unit,
    onRequestPrevGroup: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var storyIndex by remember(group.authorId) { mutableIntStateOf(0) }
    val safeIndex = storyIndex.coerceIn(0, group.stories.lastIndex)
    if (storyIndex != safeIndex) storyIndex = safeIndex
    val currentStory = group.stories[safeIndex]

    var isPaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(systemVolumeLevel <= 0.005f) }
    var progress by remember(currentStory.id) { mutableFloatStateOf(0f) }
    var imageBitmap by remember(currentStory.id) {
        mutableStateOf(
            if (!currentStory.isVideo) StoryMediaPreloader.getCachedBitmap(currentStory.mediaUrl) else null
        )
    }
    var imageFailed by remember(currentStory.id) { mutableStateOf(false) }
    var videoDurationMs by remember(currentStory.id) { mutableIntStateOf(0) }
    var videoCurrentPosMs by remember(currentStory.id) { mutableIntStateOf(0) }
    var videoError by remember(currentStory.id) { mutableStateOf(false) }

    // Keep mute state synced when the user adjusts hardware volume buttons
    LaunchedEffect(systemVolumeLevel) {
        if (systemVolumeLevel <= 0.005f && !isMuted) {
            isMuted = true
        } else if (systemVolumeLevel > 0.005f && isMuted) {
            isMuted = false
        }
    }

    val authorProfile = profileByUid[currentStory.authorId]
    val authorName = authorProfile?.displayName?.ifBlank { authorProfile.username } ?: "UChat"
    val canDelete = currentStory.authorId == currentUserId || isCurrentUserAdmin

    val currentGoNext by rememberUpdatedState(newValue = {
        val idx = storyIndex.coerceIn(0, group.stories.lastIndex)
        if (idx < group.stories.lastIndex) {
            storyIndex = idx + 1
        } else {
            onRequestNextGroup()
        }
    })

    val currentGoPrev by rememberUpdatedState(newValue = {
        val idx = storyIndex.coerceIn(0, group.stories.lastIndex)
        if (idx > 0) {
            storyIndex = idx - 1
        } else {
            onRequestPrevGroup()
        }
    })

    LaunchedEffect(currentStory.id, isActivePage) {
        if (isActivePage) {
            onMarkSeen(currentStory.id)
        }
        progress = 0f
        imageFailed = false
        videoError = false
        if (!currentStory.isVideo && imageBitmap == null) {
            val loaded = StoryMediaPreloader.loadBitmap(context, currentStory.mediaUrl)
            imageBitmap = loaded
            if (loaded == null) imageFailed = true
        }
    }

    // Separate progress ticker for photos (so video progress updates don't restart the loop)
    LaunchedEffect(currentStory.id, isActivePage, isPaused, currentStory.isVideo) {
        if (!isActivePage || currentStory.isVideo) return@LaunchedEffect
        val totalMs = 6_000L
        val tickMs = 50L
        while (progress < 1f) {
            if (!isPaused) {
                progress = (progress + tickMs.toFloat() / totalMs.toFloat()).coerceAtMost(1f)
                if (progress >= 1f) {
                    currentGoNext()
                    break
                }
            }
            delay(tickMs)
        }
    }

    LaunchedEffect(currentStory.isVideo, videoCurrentPosMs, videoDurationMs) {
        if (currentStory.isVideo && videoDurationMs > 0) {
            progress = (videoCurrentPosMs.toFloat() / videoDurationMs.toFloat()).coerceIn(0f, 1f)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            // Smooth crossfade + subtle scale between stories inside the same profile
            AnimatedContent(
                targetState = currentStory,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.985f)) togetherWith
                        fadeOut(tween(140))
                },
                label = "story_inner_transition",
                modifier = Modifier.fillMaxSize()
            ) { story ->
                Box(modifier = Modifier.fillMaxSize()) {
                    if (story.isVideo) {
                        StoryTextureVideoPlayer(
                            mediaUrl = story.mediaUrl,
                            isPlaying = isActivePage && !isPaused && story.id == currentStory.id,
                            isMuted = isMuted,
                            onProgress = { posMs, durMs ->
                                if (story.id == currentStory.id) {
                                    videoCurrentPosMs = posMs
                                    videoDurationMs = durMs
                                }
                            },
                            onCompleted = {
                                if (story.id == currentStory.id) currentGoNext()
                            },
                            onError = {
                                if (story.id == currentStory.id) videoError = true
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (videoError && story.id == currentStory.id) {
                            Text(
                                text = "Unable to play this video",
                                color = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    } else {
                        val bmp = if (story.id == currentStory.id) {
                            imageBitmap ?: StoryMediaPreloader.getCachedBitmap(story.mediaUrl)
                        } else {
                            StoryMediaPreloader.getCachedBitmap(story.mediaUrl)
                        }
                        when {
                            bmp != null -> Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Story by $authorName",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                            imageFailed && story.id == currentStory.id -> Text(
                                text = "Unable to load story media",
                                color = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.align(Alignment.Center)
                            )
                            else -> CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                }
            }

            // Dedicated instant Left/Right tap navigation overlay with delayed hold-to-pause.
            // Normal taps (< 200ms) NEVER pause playback or drop taps; swipes pass freely to HorizontalPager.
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(0.34f)
                        .fillMaxHeight()
                        .pointerInput(group.authorId) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startPos = down.position
                                var pausedByHold = false
                                var cancelledOrDragged = false
                                val holdJob: Job = scope.launch {
                                    delay(200L)
                                    pausedByHold = true
                                    isPaused = true
                                }
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) {
                                            break
                                        }
                                        val delta = change.position - startPos
                                        if (abs(delta.x) > touchSlop || abs(delta.y) > touchSlop) {
                                            cancelledOrDragged = true
                                            break
                                        }
                                    }
                                } finally {
                                    holdJob.cancel()
                                    if (pausedByHold) {
                                        isPaused = false
                                    }
                                }
                                if (!cancelledOrDragged && !pausedByHold) {
                                    currentGoPrev()
                                }
                            }
                        }
                        .testTag("story_tap_left_zone")
                )
                Box(
                    modifier = Modifier
                        .weight(0.66f)
                        .fillMaxHeight()
                        .pointerInput(group.authorId) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startPos = down.position
                                var pausedByHold = false
                                var cancelledOrDragged = false
                                val holdJob: Job = scope.launch {
                                    delay(200L)
                                    pausedByHold = true
                                    isPaused = true
                                }
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) {
                                            break
                                        }
                                        val delta = change.position - startPos
                                        if (abs(delta.x) > touchSlop || abs(delta.y) > touchSlop) {
                                            cancelledOrDragged = true
                                            break
                                        }
                                    }
                                } finally {
                                    holdJob.cancel()
                                    if (pausedByHold) {
                                        isPaused = false
                                    }
                                }
                                if (!cancelledOrDragged && !pausedByHold) {
                                    currentGoNext()
                                }
                            }
                        }
                        .testTag("story_tap_right_zone")
                )
            }

            // Positioned text & silent clickable embedded-link overlays (sit ABOVE tap zones so links always work)
            currentStory.overlays.forEach { boxItem ->
                var boxSize by remember(currentStory.id, boxItem.id) { mutableStateOf(IntSize.Zero) }
                val targetLink = boxItem.linkUrl?.trim()?.takeIf { it.isNotEmpty() }
                Box(
                    modifier = Modifier
                        .onSizeChanged { boxSize = it }
                        .offset {
                            val pxX = (boxItem.xFraction * containerWidthPx - boxSize.width / 2f).roundToInt()
                            val pxY = (boxItem.yFraction * containerHeightPx - boxSize.height / 2f).roundToInt()
                            IntOffset(pxX, pxY)
                        }
                        .then(
                            if (targetLink != null) {
                                Modifier.clickable {
                                    isPaused = true
                                    UChatBrowserController.openSmartLink(context, targetLink)
                                }
                            } else Modifier
                        )
                        .testTag("story_viewer_overlay_box_${boxItem.id}")
                ) {
                    StoryOverlayBoxVisual(overlay = boxItem)
                }
            }
        }

        // Top Segmented Progress + Author Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.70f), Color.Transparent)
                    )
                )
                .padding(start = 10.dp, end = 10.dp, top = statusBarTop + 8.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                group.stories.forEachIndexed { idx, _ ->
                    val segProgress = when {
                        idx < safeIndex -> 1f
                        idx == safeIndex -> progress
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.35f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(segProgress.coerceIn(0f, 1f))
                                .background(Color.White)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    UserAvatar(
                        name = authorName,
                        avatarBase64 = authorProfile?.avatarBase64,
                        size = 38.dp,
                        online = false,
                        showOfflineDot = false,
                        isServiceNotification = authorProfile?.isServiceNotificationAccount() == true
                    )
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = authorName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(5.dp))
                            VerifiedBlueBadge(size = 15.dp)
                        }
                        Text(
                            text = formatStoryRelativeTime(currentStory.createdAtMs),
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (currentStory.isVideo) {
                        IconButton(
                            onClick = {
                                isMuted = !isMuted
                                StoryVolumeController.showIndicator()
                            },
                            modifier = Modifier.testTag("story_viewer_mute_btn")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute" else "Mute",
                                tint = Color.White
                            )
                        }
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = {
                                onDeleteStory(currentStory)
                                if (group.stories.size <= 1) {
                                    onDismiss()
                                }
                            },
                            modifier = Modifier.testTag("story_viewer_delete_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete story",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("story_viewer_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close stories", tint = Color.White)
                    }
                }
            }
        }

        // Bottom Caption (cleared above Android nav bar)
        if (currentStory.caption.isNotBlank()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.76f))
                        )
                    )
                    .safeNavigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Text(
                    text = currentStory.caption,
                    color = Color.White,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Hardware-accelerated TextureView + MediaPlayer that plays preloaded local cached video files
 * immediately (falling back to HTTP streaming while caching) and transforms smoothly inside
 * 3D cuboidal HorizontalPager rotations without SurfaceView black holes.
 */
@Composable
private fun StoryTextureVideoPlayer(
    mediaUrl: String,
    isPlaying: Boolean,
    isMuted: Boolean,
    onProgress: (posMs: Int, durMs: Int) -> Unit,
    onCompleted: () -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnProgress by rememberUpdatedState(onProgress)
    val currentOnCompleted by rememberUpdatedState(onCompleted)
    val currentOnError by rememberUpdatedState(onError)
    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentIsMuted by rememberUpdatedState(isMuted)

    val playerLock = remember(mediaUrl) { Any() }
    val playerHolder = remember(mediaUrl) {
        object {
            @Volatile var disposed = false
            @Volatile var prepared = false
            var player: MediaPlayer? = null
            var surface: Surface? = null
            var textureView: TextureView? = null
        }
    }
    var playerRef by remember(mediaUrl) { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(mediaUrl) { mutableStateOf(false) }
    var isBuffering by remember(mediaUrl) { mutableStateOf(true) }

    // Fit video preserving aspect ratio inside the TextureView
    fun applyAspectFit(tv: TextureView, videoW: Int, videoH: Int) {
        if (videoW <= 0 || videoH <= 0 || tv.width <= 0 || tv.height <= 0) return
        val viewW = tv.width.toFloat()
        val viewH = tv.height.toFloat()
        val videoAspect = videoW.toFloat() / videoH.toFloat()
        val viewAspect = viewW / viewH
        val scaleX: Float
        val scaleY: Float
        if (videoAspect > viewAspect) {
            scaleX = 1f
            scaleY = viewAspect / videoAspect
        } else {
            scaleX = videoAspect / viewAspect
            scaleY = 1f
        }
        val matrix = Matrix().apply {
            setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
        }
        tv.setTransform(matrix)
    }

    // Synchronously detach MediaPlayer from Surface BEFORE releasing Surface/BufferQueue.
    fun releasePlayerSynchronously(alsoReleaseSurface: Boolean) {
        val mpToRelease: MediaPlayer?
        val surfaceToRelease: Surface?
        synchronized(playerLock) {
            mpToRelease = playerHolder.player
            playerHolder.player = null
            playerHolder.prepared = false
            if (alsoReleaseSurface) {
                surfaceToRelease = playerHolder.surface
                playerHolder.surface = null
            } else {
                surfaceToRelease = null
            }
        }
        playerRef = null
        isPrepared = false
        if (mpToRelease != null) {
            runCatching { mpToRelease.setOnPreparedListener(null) }
            runCatching { mpToRelease.setOnCompletionListener(null) }
            runCatching { mpToRelease.setOnErrorListener(null) }
            runCatching { mpToRelease.setOnInfoListener(null) }
            runCatching { mpToRelease.setOnVideoSizeChangedListener(null) }
            runCatching { mpToRelease.setSurface(null) }
            runCatching { mpToRelease.stop() }
            runCatching { mpToRelease.reset() }
            runCatching { mpToRelease.release() }
        }
        if (surfaceToRelease != null) {
            runCatching { surfaceToRelease.release() }
        }
    }

    fun attachSurfaceAndStart(st: SurfaceTexture) {
        releasePlayerSynchronously(alsoReleaseSurface = true)
        if (playerHolder.disposed) return
        val newSurface = runCatching { Surface(st) }.getOrNull() ?: return
        if (!newSurface.isValid || playerHolder.disposed) {
            runCatching { newSurface.release() }
            return
        }
        val cachedFile = StoryMediaPreloader.getCachedVideoFile(context, mediaUrl)
        val mp = MediaPlayer()
        synchronized(playerLock) {
            if (playerHolder.disposed) {
                runCatching { mp.release() }
                runCatching { newSurface.release() }
                return
            }
            playerHolder.surface = newSurface
            playerHolder.player = mp
            playerHolder.prepared = false
        }
        playerRef = mp
        isPrepared = false
        isBuffering = true
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build()
            )
            mp.setSurface(newSurface)
            mp.setOnVideoSizeChangedListener { activeMp, w, h ->
                if (playerHolder.disposed || playerHolder.player !== activeMp) return@setOnVideoSizeChangedListener
                playerHolder.textureView?.let { tv -> applyAspectFit(tv, w, h) }
            }
            mp.setOnInfoListener { activeMp, what, _ ->
                if (playerHolder.disposed || playerHolder.player !== activeMp) return@setOnInfoListener false
                when (what) {
                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> isBuffering = true
                    MediaPlayer.MEDIA_INFO_BUFFERING_END,
                    MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> isBuffering = false
                }
                false
            }
            mp.setOnPreparedListener { readyMp ->
                val valid = synchronized(playerLock) {
                    !playerHolder.disposed &&
                        playerHolder.player === readyMp &&
                        playerHolder.surface?.isValid == true
                }
                if (!valid) return@setOnPreparedListener
                playerHolder.prepared = true
                isPrepared = true
                isBuffering = false
                playerHolder.textureView?.let { tv -> applyAspectFit(tv, readyMp.videoWidth, readyMp.videoHeight) }
                val vol = if (currentIsMuted) 0f else 1f
                runCatching { readyMp.setVolume(vol, vol) }
                if (currentIsPlaying) {
                    runCatching { readyMp.start() }
                }
            }
            mp.setOnCompletionListener { activeMp ->
                if (playerHolder.disposed || playerHolder.player !== activeMp) return@setOnCompletionListener
                currentOnCompleted()
            }
            mp.setOnErrorListener { activeMp, _, _ ->
                if (playerHolder.disposed || playerHolder.player !== activeMp) return@setOnErrorListener true
                isBuffering = false
                currentOnError()
                true
            }
            if (cachedFile != null) {
                mp.setDataSource(cachedFile.absolutePath)
            } else {
                mp.setDataSource(context, Uri.parse(mediaUrl))
            }
            mp.prepareAsync()
        } catch (_: Exception) {
            releasePlayerSynchronously(alsoReleaseSurface = false)
            isBuffering = false
            currentOnError()
        }
    }

    DisposableEffect(mediaUrl) {
        playerHolder.disposed = false
        onDispose {
            playerHolder.disposed = true
            playerHolder.textureView = null
            releasePlayerSynchronously(alsoReleaseSurface = true)
        }
    }

    LaunchedEffect(playerRef, isPrepared, isMuted) {
        val mp = playerRef ?: return@LaunchedEffect
        if (!isPrepared || playerHolder.disposed) return@LaunchedEffect
        val vol = if (isMuted) 0f else 1f
        runCatching { mp.setVolume(vol, vol) }
    }

    LaunchedEffect(playerRef, isPrepared, isPlaying) {
        val mp = playerRef ?: return@LaunchedEffect
        if (!isPrepared || playerHolder.disposed) return@LaunchedEffect
        runCatching {
            if (isPlaying && !mp.isPlaying) mp.start()
            else if (!isPlaying && mp.isPlaying) mp.pause()
        }
    }

    LaunchedEffect(playerRef, isPrepared, isPlaying) {
        while (true) {
            val mp = playerRef
            if (mp != null && isPrepared && isPlaying && !playerHolder.disposed) {
                val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                val dur = runCatching { mp.duration }.getOrDefault(0)
                if (dur > 0) currentOnProgress(pos, dur)
            }
            delay(50L)
        }
    }

    Box(modifier = modifier) {
        key(mediaUrl) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        playerHolder.textureView = this
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                                attachSurfaceAndStart(st)
                            }

                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                                val mp = playerHolder.player
                                if (mp != null && playerHolder.prepared && !playerHolder.disposed) {
                                    applyAspectFit(this@apply, mp.videoWidth, mp.videoHeight)
                                }
                            }

                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                // Detach and release MediaPlayer BEFORE Android abandons this SurfaceTexture's BufferQueue.
                                releasePlayerSynchronously(alsoReleaseSurface = true)
                                return true
                            }

                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                        }
                        if (isAvailable && surfaceTexture != null) {
                            attachSurfaceAndStart(surfaceTexture!!)
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        if (isBuffering) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
