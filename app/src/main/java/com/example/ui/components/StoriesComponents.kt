package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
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

private val StoryOverlayColorChoices = listOf(
    "#FFFFFF",
    "#000000",
    "#38BDF8",
    "#22C55E",
    "#FACC15",
    "#F97316",
    "#EF4444",
    "#A855F7",
    "#EC4899"
)

private fun parseColorHexSafe(hex: String, fallback: Color = Color.White): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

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
 * Supports photo & video preview, draggable resizable text boxes with optional embedded URLs,
 * caption input, and upload progress feedback.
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
    val context = LocalContext.current
    val density = LocalDensity.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    BackHandler(enabled = !isUploading) { onDismiss() }

    val overlays = remember { mutableStateListOf<StoryTextOverlay>() }
    var editingOverlay by remember { mutableStateOf<StoryTextOverlay?>(null) }
    var caption by remember { mutableStateOf("") }
    var isMuted by remember { mutableStateOf(false) }
    var previewBitmap by remember(mediaUri, isVideo) { mutableStateOf<Bitmap?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(mediaUri, isVideo) {
        if (!isVideo) {
            previewBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(mediaUri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inSampleSize = 1 }
                        BitmapFactory.decodeStream(stream, null, opts)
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

            // Draggable text boxes
            overlays.forEach { boxItem ->
                var boxSize by remember(boxItem.id) { mutableStateOf(IntSize.Zero) }
                var liveX by remember(boxItem.id) { mutableFloatStateOf(boxItem.xFraction) }
                var liveY by remember(boxItem.id) { mutableFloatStateOf(boxItem.yFraction) }
                LaunchedEffect(boxItem.xFraction, boxItem.yFraction) {
                    liveX = boxItem.xFraction
                    liveY = boxItem.yFraction
                }

                Box(
                    modifier = Modifier
                        .onSizeChanged { boxSize = it }
                        .offset {
                            val pxX = (liveX * containerWidthPx - boxSize.width / 2f).roundToInt()
                            val pxY = (liveY * containerHeightPx - boxSize.height / 2f).roundToInt()
                            IntOffset(pxX, pxY)
                        }
                        .pointerInput(boxItem.id, containerWidthPx, containerHeightPx) {
                            detectDragGestures(
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    liveX = (liveX + dragAmount.x / containerWidthPx).coerceIn(0.10f, 0.90f)
                                    liveY = (liveY + dragAmount.y / containerHeightPx).coerceIn(0.12f, 0.82f)
                                },
                                onDragEnd = {
                                    val idx = overlays.indexOfFirst { it.id == boxItem.id }
                                    if (idx >= 0) {
                                        overlays[idx] = overlays[idx].copy(xFraction = liveX, yFraction = liveY)
                                    }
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

        // Top Controls Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 12.dp, top = statusBarTop + 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { if (!isUploading) onDismiss() },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .testTag("story_editor_close_btn")
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close story editor", tint = Color.White)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isVideo) {
                    IconButton(
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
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
                    color = Color.Black.copy(alpha = 0.55f),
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
                                yFraction = (0.38f + (overlays.size % 3) * 0.12f).coerceIn(0.25f, 0.72f),
                                fontSizeSp = 22f,
                                textColorHex = "#FFFFFF",
                                bgStyle = StoryTextOverlay.BG_DARK_PILL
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

        // Bottom Caption & Share Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.90f))
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (overlays.isNotEmpty() && !isUploading) {
                Text(
                    text = "Drag text boxes to position • Tap any box to edit text, size, or link",
                    color = Color.White.copy(alpha = 0.72f),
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
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00E5FF),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                        focusedContainerColor = Color(0xFF14181F).copy(alpha = 0.85f),
                        unfocusedContainerColor = Color(0xFF14181F).copy(alpha = 0.75f)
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
                    modifier = Modifier.testTag("story_editor_publish_btn")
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

    // Text Box Add/Edit Dialog with Size Slider & Embedded Link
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
    var colorHex by remember(initial.id) { mutableStateOf(initial.textColorHex) }
    var bgStyle by remember(initial.id) { mutableStateOf(initial.bgStyle) }
    var linkInput by remember(initial.id) { mutableStateOf(initial.linkUrl.orEmpty()) }
    var linkError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = { Text(if (isExisting) "Edit Text Box" else "Add Text Box", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                if (text.isNotBlank()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF111827))
                            .padding(10.dp)
                    ) {
                        StoryOverlayBoxVisual(
                            overlay = initial.copy(
                                text = text,
                                fontSizeSp = fontSize,
                                textColorHex = colorHex,
                                bgStyle = bgStyle,
                                linkUrl = linkInput.trim().takeIf { it.isNotEmpty() }
                            )
                        )
                    }
                }

                // Size slider
                Column {
                    Text(
                        text = "Text size: ${fontSize.roundToInt()} sp",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 14f..44f,
                        modifier = Modifier.testTag("story_textbox_size_slider")
                    )
                }

                // Colors
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StoryOverlayColorChoices.forEach { hex ->
                        val c = parseColorHexSafe(hex)
                        val selected = colorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.6f),
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }

                // Background Style
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        StoryTextOverlay.BG_DARK_PILL to "Dark",
                        StoryTextOverlay.BG_LIGHT_PILL to "Light",
                        StoryTextOverlay.BG_ACCENT to "Blue",
                        StoryTextOverlay.BG_NONE to "Clear"
                    ).forEach { (key, label) ->
                        val selected = bgStyle == key
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    RoundedCornerShape(10.dp)
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { bgStyle = key }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Optional Embedded Link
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
                            fontSizeSp = fontSize.coerceIn(14f, 44f),
                            textColorHex = colorHex,
                            bgStyle = bgStyle,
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
private fun StoryOverlayBoxVisual(
    overlay: StoryTextOverlay,
    modifier: Modifier = Modifier
) {
    val textColor = parseColorHexSafe(overlay.textColorHex, Color.White)
    val bgColor = when (overlay.bgStyle) {
        StoryTextOverlay.BG_DARK_PILL -> Color.Black.copy(alpha = 0.68f)
        StoryTextOverlay.BG_LIGHT_PILL -> Color.White.copy(alpha = 0.88f)
        StoryTextOverlay.BG_ACCENT -> OfficialVerifiedBlue.copy(alpha = 0.90f)
        else -> Color.Transparent
    }
    val hasLink = !overlay.linkUrl.isNullOrBlank()
    Box(
        modifier = modifier
            .widthIn(max = 300.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .padding(
                horizontal = if (overlay.bgStyle == StoryTextOverlay.BG_NONE) 4.dp else 14.dp,
                vertical = if (overlay.bgStyle == StoryTextOverlay.BG_NONE) 2.dp else 8.dp
            )
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = overlay.text,
                color = textColor,
                fontSize = overlay.fontSizeSp.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge.copy(
                    shadow = if (overlay.bgStyle == StoryTextOverlay.BG_NONE) {
                        Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 2f), blurRadius = 6f)
                    } else null
                )
            )
            if (hasLink) {
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = "Embedded link",
                        tint = if (overlay.bgStyle == StoryTextOverlay.BG_LIGHT_PILL) OfficialVerifiedBlue else Color(0xFF7DD3FC),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Open link",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (overlay.bgStyle == StoryTextOverlay.BG_LIGHT_PILL) OfficialVerifiedBlue else Color(0xFF7DD3FC)
                    )
                }
            }
        }
    }
}

/**
 * Full-screen Story Viewer accessible to all UChat users.
 * Shows verification badges for Admin & Affiliate authors, segmented progress bars,
 * photo/video playback, tap left/right navigation, and clickable embedded links on text boxes.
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
    val context = LocalContext.current
    val density = LocalDensity.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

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

            // Positioned text & clickable embedded-link overlays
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

        // Bottom Caption (if any)
        if (currentStory.caption.isNotBlank()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
                    .navigationBarsPadding()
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
