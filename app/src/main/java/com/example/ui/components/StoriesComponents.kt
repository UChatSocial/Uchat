package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.media.MediaPlayer
import android.net.Uri
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.StoryAuthorGroup
import com.example.data.model.StoryItem
import com.example.data.model.StoryTextOverlay
import com.example.data.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.URL
import java.util.UUID
import kotlin.math.roundToInt

private val StoryUnseenRingBrush = Brush.sweepGradient(
    colors = listOf(
        Color(0xFF00E5FF),
        Color(0xFF22C55E),
        Color(0xFF3B82F6),
        Color(0xFF00E5FF)
    )
)

private val StorySeenRingBrush = Brush.linearGradient(
    colors = listOf(Color(0xFF6B7280), Color(0xFF4B5563))
)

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
 * Compact glowing circular story indicator displayed directly beside the "UChat" brand title
 * in the collapsed home header whenever active stories exist.
 */
@Composable
fun CollapsedHeaderStoryAvatar(
    groups: List<StoryAuthorGroup>,
    profileByUid: Map<String, UserProfile>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (groups.isEmpty()) return
    val visibleGroups = remember(groups) { groups.take(2) }
    val rowWidth = if (visibleGroups.size > 1) 56.dp else 38.dp

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .width(rowWidth)
            .height(38.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClickLabel = "Open stories", onClick = onClick)
            .testTag("header_collapsed_story_avatar")
    ) {
        visibleGroups.asReversed().forEachIndexed { revIdx, group ->
            val actualIdx = visibleGroups.lastIndex - revIdx
            val profile = profileByUid[group.authorId]
            val authorName = profile?.displayName?.ifBlank { profile.username } ?: "UChat"
            val ringBrush = if (group.hasUnseen) StoryUnseenRingBrush else StorySeenRingBrush
            Box(
                modifier = Modifier
                    .offset(x = (actualIdx * 18).dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(ringBrush)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                UserAvatar(
                    name = authorName,
                    avatarBase64 = profile?.avatarBase64,
                    size = 26.dp,
                    online = false,
                    showOfflineDot = false,
                    isServiceNotification = profile?.isServiceNotificationAccount() == true
                )
            }
        }
    }
}

/**
 * Telegram-style expanded stories row revealed when pulling down on the home Chats screen.
 * Intentionally omits "My Story" — shows only uploaded Admin & Affiliate stories with verification badges.
 */
@Composable
fun ExpandedStoriesRow(
    visible: Boolean,
    groups: List<StoryAuthorGroup>,
    profileByUid: Map<String, UserProfile>,
    onSelectGroup: (StoryAuthorGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && groups.isNotEmpty(),
        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
        exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
        modifier = modifier
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("expanded_stories_row")
        ) {
            items(groups, key = { it.authorId }) { group ->
                val profile = profileByUid[group.authorId]
                val displayName = profile?.displayName?.ifBlank { profile.username } ?: "UChat"
                val isVerified = profile?.hasVerifiedBadge() == true || profile == null
                val ringBrush = if (group.hasUnseen) StoryUnseenRingBrush else StorySeenRingBrush

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(74.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectGroup(group) }
                        .padding(vertical = 4.dp)
                        .testTag("story_avatar_item_${group.authorId}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(ringBrush)
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .padding(2.5.dp)
                    ) {
                        UserAvatar(
                            name = displayName,
                            avatarBase64 = profile?.avatarBase64,
                            size = 54.dp,
                            online = false,
                            showOfflineDot = false,
                            isServiceNotification = profile?.isServiceNotificationAccount() == true
                        )
                    }
                    Spacer(Modifier.height(6.dp))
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
}

/**
 * Full-screen Story Preview & Editor for Admins and Affiliates.
 * Fixes system navigation bar insets on all Android devices (including 3-button nav),
 * supports drag-to-top-left delete, full HSV color pickers for text & container,
 * adjustable rounded corners, container size padding, and silent embedded clickable links.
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
    var draggingOverlayId by remember { mutableStateOf<String?>(null) }
    var isOverDeleteZone by remember { mutableStateOf(false) }

    val deleteScale by animateFloatAsState(
        targetValue = if (isOverDeleteZone) 1.24f else 1.0f,
        animationSpec = tween(140),
        label = "story_delete_zone_scale"
    )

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
        // Media Stage + Draggable Text Overlays
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val deleteZoneCenterX = with(density) { 40.dp.toPx() }
            val deleteZoneCenterY = with(density) { (statusBarTop + 34.dp).toPx() }
            val deleteZoneHitRadiusPx = with(density) { 68.dp.toPx() }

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

            // Draggable text boxes (drag to top-left trash icon to delete)
            overlays.forEach { boxItem ->
                var boxSize by remember(boxItem.id) { mutableStateOf(IntSize.Zero) }
                var liveX by remember(boxItem.id) { mutableFloatStateOf(boxItem.xFraction) }
                var liveY by remember(boxItem.id) { mutableFloatStateOf(boxItem.yFraction) }
                LaunchedEffect(boxItem.xFraction, boxItem.yFraction) {
                    liveX = boxItem.xFraction
                    liveY = boxItem.yFraction
                }
                val isBeingDragged = draggingOverlayId == boxItem.id
                val shrinkForDelete = isBeingDragged && isOverDeleteZone
                val dragBoxScale by animateFloatAsState(
                    targetValue = if (shrinkForDelete) 0.72f else if (isBeingDragged) 1.04f else 1f,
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
                            scaleX = dragBoxScale
                            scaleY = dragBoxScale
                            alpha = if (shrinkForDelete) 0.55f else 1f
                        }
                        .pointerInput(boxItem.id, containerWidthPx, containerHeightPx) {
                            detectDragGestures(
                                onDragStart = {
                                    draggingOverlayId = boxItem.id
                                    isOverDeleteZone = false
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    liveX = (liveX + dragAmount.x / containerWidthPx).coerceIn(0.05f, 0.94f)
                                    liveY = (liveY + dragAmount.y / containerHeightPx).coerceIn(0.04f, 0.85f)
                                    val boxCenterPxX = liveX * containerWidthPx
                                    val boxCenterPxY = liveY * containerHeightPx
                                    val dx = boxCenterPxX - deleteZoneCenterX
                                    val dy = boxCenterPxY - deleteZoneCenterY
                                    val hitDelete = (dx * dx + dy * dy) <= (deleteZoneHitRadiusPx * deleteZoneHitRadiusPx)
                                    if (hitDelete != isOverDeleteZone) {
                                        isOverDeleteZone = hitDelete
                                        if (hitDelete) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    draggingOverlayId = null
                                    isOverDeleteZone = false
                                },
                                onDragEnd = {
                                    if (isOverDeleteZone) {
                                        overlays.removeAll { it.id == boxItem.id }
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    } else {
                                        val idx = overlays.indexOfFirst { it.id == boxItem.id }
                                        if (idx >= 0) {
                                            overlays[idx] = overlays[idx].copy(xFraction = liveX, yFraction = liveY)
                                        }
                                    }
                                    draggingOverlayId = null
                                    isOverDeleteZone = false
                                }
                            )
                        }
                        .clickable { editingOverlay = boxItem }
                        .testTag("story_editor_overlay_box_${boxItem.id}")
                ) {
                    StoryOverlayBoxVisual(overlay = boxItem)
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
                                    textColorHex = "#FFFFFF",
                                    bgStyle = StoryTextOverlay.BG_CUSTOM,
                                    bgColorHex = "#000000",
                                    bgAlpha = 0.68f,
                                    cornerRadiusDp = 14f,
                                    paddingHDp = 14f,
                                    paddingVDp = 8f
                                )
                                editingOverlay = newBox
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

        // Bottom Caption & Share Bar (properly padded above Android 3-button nav bar AND keyboard!)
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
                    text = "Drag to move or top-left to delete • Tap to edit",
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

    // Text Box Add/Edit Dialog with Full HSV Color Picker, Corner Radius, Container Size & Link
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
    var padH by remember(initial.id) { mutableFloatStateOf(initial.paddingHDp) }
    var padV by remember(initial.id) { mutableFloatStateOf(initial.paddingVDp) }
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
                            textColorHex = textColorHex,
                            bgStyle = StoryTextOverlay.BG_CUSTOM,
                            bgColorHex = bgColorHex,
                            bgAlpha = bgAlpha,
                            cornerRadiusDp = cornerRadius,
                            paddingHDp = padH,
                            paddingVDp = padV,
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

                // Full Custom HSV Color Picker
                StoryHsvColorPicker(
                    hexColor = if (editingBgColorTab) bgColorHex else textColorHex,
                    onHexColorChanged = { newHex ->
                        if (editingBgColorTab) {
                            bgColorHex = newHex
                            if (bgAlpha < 0.05f) bgAlpha = 0.72f
                        } else {
                            textColorHex = newHex
                        }
                    }
                )

                // Opacity slider for Container background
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

                // Container Width Slider (Horizontal Size)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Container width", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${padH.roundToInt()} dp", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Slider(
                        value = padH,
                        onValueChange = { padH = it },
                        valueRange = 4f..44f,
                        modifier = Modifier.testTag("story_textbox_width_slider")
                    )
                }

                // Container Height Slider (Vertical Size)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Container height", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${padV.roundToInt()} dp", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Slider(
                        value = padV,
                        onValueChange = { padV = it },
                        valueRange = 2f..32f,
                        modifier = Modifier.testTag("story_textbox_height_slider")
                    )
                }

                // Optional Embedded Link (silent — no "Open link" badge rendered on the box)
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
                            paddingHDp = padH.coerceIn(4f, 44f),
                            paddingVDp = padV.coerceIn(2f, 32f),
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

/**
 * Interactive 2D Saturation/Value + Hue spectrum color picker with live hex input.
 */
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
        // 2D Saturation / Value gradient pad
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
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

        // Hue Spectrum Bar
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

        // Live color swatch + Hex input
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
    val textColor = parseColorHexSafe(overlay.textColorHex, Color.White)
    val baseBgColor = parseColorHexSafe(overlay.bgColorHex, Color.Black)
    val resolvedBgAlpha = if (overlay.bgStyle == StoryTextOverlay.BG_NONE) 0f else overlay.bgAlpha.coerceIn(0f, 1f)
    val bgColor = baseBgColor.copy(alpha = resolvedBgAlpha)
    val shape = RoundedCornerShape(overlay.cornerRadiusDp.coerceIn(0f, 40f).dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .widthIn(max = 330.dp)
            .clip(shape)
            .background(bgColor)
            .padding(
                horizontal = overlay.paddingHDp.coerceIn(4f, 44f).dp,
                vertical = overlay.paddingVDp.coerceIn(2f, 32f).dp
            )
    ) {
        Text(
            text = overlay.text,
            color = textColor,
            fontSize = overlay.fontSizeSp.coerceIn(12f, 48f).sp,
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
 * Full-screen Story Viewer accessible to all UChat users.
 * Shows verification badges for Admin & Affiliate authors, segmented progress bars,
 * photo/video playback, tap left/right navigation, and silent clickable embedded links on text boxes.
 */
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

    val context = LocalContext.current
    val density = LocalDensity.current
    val statusBarTop = rememberSafeStatusBarTopDp()

    BackHandler { onDismiss() }

    if (groups.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    var groupIndex by remember(initialAuthorId) {
        mutableIntStateOf(groups.indexOfFirst { it.authorId == initialAuthorId }.coerceAtLeast(0))
    }
    if (groupIndex >= groups.size) groupIndex = groups.lastIndex
    val currentGroup = groups[groupIndex]

    var storyIndex by remember(currentGroup.authorId) {
        mutableIntStateOf(0)
    }
    if (storyIndex >= currentGroup.stories.size) storyIndex = currentGroup.stories.lastIndex
    val currentStory = currentGroup.stories[storyIndex]

    var isPaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var progress by remember(currentStory.id) { mutableFloatStateOf(0f) }
    var remoteBitmap by remember(currentStory.id) { mutableStateOf<Bitmap?>(null) }
    var imageFailed by remember(currentStory.id) { mutableStateOf(false) }
    var videoDurationMs by remember(currentStory.id) { mutableIntStateOf(15_000) }
    var mediaPlayerRef by remember(currentStory.id) { mutableStateOf<MediaPlayer?>(null) }

    val authorProfile = profileByUid[currentStory.authorId]
    val authorName = authorProfile?.displayName?.ifBlank { authorProfile.username } ?: "UChat"
    val canDelete = currentStory.authorId == currentUserId || isCurrentUserAdmin

    fun goNext() {
        if (storyIndex < currentGroup.stories.lastIndex) {
            storyIndex++
        } else if (groupIndex < groups.lastIndex) {
            groupIndex++
            storyIndex = 0
        } else {
            onDismiss()
        }
    }

    fun goPrevious() {
        if (storyIndex > 0) {
            storyIndex--
        } else if (groupIndex > 0) {
            groupIndex--
            storyIndex = groups[groupIndex].stories.lastIndex
        } else {
            progress = 0f
        }
    }

    LaunchedEffect(currentStory.id) {
        onMarkSeen(currentStory.id)
        progress = 0f
        imageFailed = false
        if (!currentStory.isVideo) {
            remoteBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = URL(currentStory.mediaUrl).openConnection().apply {
                        connectTimeout = 10_000
                        readTimeout = 15_000
                    }
                    conn.getInputStream().use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
            if (remoteBitmap == null) imageFailed = true
        }
    }

    LaunchedEffect(isMuted, mediaPlayerRef) {
        runCatching {
            val vol = if (isMuted) 0f else 1f
            mediaPlayerRef?.setVolume(vol, vol)
        }
    }

    LaunchedEffect(isPaused, mediaPlayerRef) {
        runCatching {
            val mp = mediaPlayerRef ?: return@LaunchedEffect
            if (isPaused && mp.isPlaying) mp.pause()
            else if (!isPaused && !mp.isPlaying) mp.start()
        }
    }

    // Progress ticker
    LaunchedEffect(currentStory.id, isPaused, currentStory.isVideo, videoDurationMs) {
        if (currentStory.isVideo) {
            while (true) {
                if (!isPaused) {
                    val mp = mediaPlayerRef
                    if (mp != null && videoDurationMs > 0) {
                        val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                        progress = (pos.toFloat() / videoDurationMs.toFloat()).coerceIn(0f, 1f)
                    }
                }
                delay(60L)
            }
        } else {
            val totalMs = 6_000L
            val tickMs = 50L
            while (progress < 1f) {
                if (!isPaused) {
                    progress = (progress + tickMs.toFloat() / totalMs.toFloat()).coerceAtMost(1f)
                    if (progress >= 1f) {
                        goNext()
                        break
                    }
                }
                delay(tickMs)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("story_viewer_overlay")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(currentStory.id) {
                    detectTapGestures(
                        onPress = {
                            isPaused = true
                            tryAwaitRelease()
                            isPaused = false
                        },
                        onTap = { offset ->
                            if (offset.x < size.width * 0.30f) {
                                goPrevious()
                            } else {
                                goNext()
                            }
                        }
                    )
                }
        ) {
            val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            if (currentStory.isVideo) {
                DisposableEffect(currentStory.id) {
                    onDispose {
                        mediaPlayerRef = null
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            val vv = VideoView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    Gravity.CENTER
                                )
                                setVideoURI(Uri.parse(currentStory.mediaUrl))
                                setOnPreparedListener { mp ->
                                    mediaPlayerRef = mp
                                    videoDurationMs = mp.duration.coerceAtLeast(1_000)
                                    val vol = if (isMuted) 0f else 1f
                                    mp.setVolume(vol, vol)
                                    start()
                                }
                                setOnCompletionListener {
                                    goNext()
                                }
                                setOnErrorListener { _, _, _ ->
                                    true
                                }
                            }
                            addView(vv)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val bmp = remoteBitmap
                when {
                    bmp != null -> Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Story by $authorName",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    imageFailed -> Text(
                        text = "Unable to load story media",
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.Center)
                    )
                    else -> CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            // Positioned text & silent clickable embedded-link overlays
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
                currentGroup.stories.forEachIndexed { idx, _ ->
                    val segProgress = when {
                        idx < storyIndex -> 1f
                        idx == storyIndex -> progress
                        else -> 0f
                    }
                    val smoothProg by animateFloatAsState(
                        targetValue = segProgress,
                        animationSpec = tween(60),
                        label = "story_seg_$idx"
                    )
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
                                .fillMaxWidth(smoothProg)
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
                            onClick = { isMuted = !isMuted },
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
                                if (currentGroup.stories.size <= 1 && groups.size <= 1) {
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

        // Bottom Caption (if any) properly cleared above Android nav bar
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
