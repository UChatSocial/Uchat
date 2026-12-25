package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalUChatColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ChatThemeStep {
    PICK_WALLPAPER,
    CUSTOMIZE
}

private data class BubbleColorOption(
    val label: String,
    val startArgb: Long?,
    val endArgb: Long? = null // null = solid color
) {
    val isGradient: Boolean get() = startArgb != null && endArgb != null
}

private val OUTGOING_BUBBLE_OPTIONS = listOf(
    BubbleColorOption("Default", null),
    // Requested vibrant gradients first
    BubbleColorOption("Violet-Blue", 0xFF7C3AED, 0xFF2563EB),
    BubbleColorOption("Green-Blue", 0xFF10B981, 0xFF0284C7),
    BubbleColorOption("Blue-Pink", 0xFF3B82F6, 0xFFEC4899),
    BubbleColorOption("Red-Pink", 0xFFEF4444, 0xFFEC4899),
    BubbleColorOption("Cyan-Teal", 0xFF06B6D4, 0xFF0D9488),
    BubbleColorOption("Sunset", 0xFFF97316, 0xFFE11D48),
    BubbleColorOption("Royal-Rose", 0xFF6366F1, 0xFFD946EF),
    BubbleColorOption("Lime-Mint", 0xFF84CC16, 0xFF059669),
    // Solid colors
    BubbleColorOption("Emerald", 0xFF005C4B),
    BubbleColorOption("Telegram", 0xFF2EA6FF),
    BubbleColorOption("Sapphire", 0xFF1E3A8A),
    BubbleColorOption("Violet", 0xFF5B21B6),
    BubbleColorOption("Berry", 0xFF9D174D),
    BubbleColorOption("Coral", 0xFFEA580C),
    BubbleColorOption("Noir", 0xFF1C1C1E),
    BubbleColorOption("Mint", 0xFFDCF8C6),
    BubbleColorOption("Sky", 0xFFDBEAFE)
)

private val INCOMING_BUBBLE_OPTIONS = listOf(
    BubbleColorOption("Default", null),
    // Subtle & stylish gradients for incoming messages
    BubbleColorOption("Violet-Blue", 0xFF312E81, 0xFF1E3A8A),
    BubbleColorOption("Green-Blue", 0xFF064E3B, 0xFF0C4A6E),
    BubbleColorOption("Blue-Pink", 0xFF1E3A8A, 0xFF831843),
    BubbleColorOption("Red-Pink", 0xFF7F1D1D, 0xFF831843),
    BubbleColorOption("Slate-Teal", 0xFF1E293B, 0xFF134E4A),
    // Solid colors
    BubbleColorOption("Charcoal", 0xFF1F242B),
    BubbleColorOption("Deep Slate", 0xFF18222D),
    BubbleColorOption("Indigo", 0xFF1E1B4B),
    BubbleColorOption("Forest", 0xFF142620),
    BubbleColorOption("Plum", 0xFF2B1927),
    BubbleColorOption("Obsidian", 0xFF111827),
    BubbleColorOption("White", 0xFFFFFFFF),
    BubbleColorOption("Mist", 0xFFF1F5F9),
    BubbleColorOption("Cream", 0xFFFEF3C7),
    BubbleColorOption("Ice", 0xFFE0F2FE)
)

private fun autoTextColorForBubble(start: Color, end: Color? = null): Color {
    val avg = if (end != null) lerp(start, end, 0.5f) else start
    return if (avg.luminance() > 0.48f) Color(0xFF111827) else Color.White
}

private fun bubbleBrush(startArgb: Long?, endArgb: Long?, fallback: Color): Brush {
    val start = startArgb?.let { Color(it.toInt()) } ?: fallback
    val end = endArgb?.let { Color(it.toInt()) }
    return if (end != null) {
        Brush.linearGradient(colors = listOf(start, end))
    } else {
        Brush.linearGradient(colors = listOf(start, start))
    }
}

/**
 * Two-step per-chat Theme & Wallpaper customizer:
 * - Step 1 (`PICK_WALLPAPER`): Clean categorized wallpaper gallery
 *   1. UChat Default
 *   2. Live Wallpapers (Shark Ocean, Glass Bubbles, Blue Comets, Molten Prism, Neon Wave, Indigo Silk)
 *   3. Static Presets (5 AI-generated portrait images)
 *   4. Upload From Device (zero-permission Android Photo Picker)
 * - Step 2 (`CUSTOMIZE`): Full preview with opposite-aligned sample bubbles
 *   ("What Are You Doing?" on LEFT, "Nothing , just using UChat." on RIGHT),
 *   brightness slider, solid & gradient container colors, Reset, and Apply button.
 */
@Composable
fun ChatThemeCustomizationDialog(
    conversationId: String,
    chatTitle: String,
    defaultWallpaperStyle: String,
    initialTheme: PerChatTheme?,
    onApply: (PerChatTheme) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extended = LocalUChatColors.current

    var step by remember(conversationId) { mutableStateOf(ChatThemeStep.PICK_WALLPAPER) }
    var draft by remember(conversationId, initialTheme, defaultWallpaperStyle) {
        mutableStateOf(
            initialTheme ?: PerChatTheme(
                wallpaperId = defaultWallpaperStyle,
                brightness = 1.0f
            )
        )
    }
    var isSavingImage by remember { mutableStateOf(false) }

    val defaultPresets = remember { UChatWallpaperPresets.filter { it.section == WallpaperSection.DEFAULT } }
    val livePresets = remember { UChatWallpaperPresets.filter { it.section == WallpaperSection.LIVE } }
    val staticPresets = remember { UChatWallpaperPresets.filter { it.section == WallpaperSection.STATIC } }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isSavingImage = true
                val savedPath = withContext(Dispatchers.IO) {
                    LocalChatPreferences.copyCustomWallpaperLocally(context, conversationId, uri)
                }
                isSavingImage = false
                if (savedPath != null) {
                    draft = draft.copy(
                        wallpaperId = "custom",
                        customWallpaperPath = savedPath
                    )
                    step = ChatThemeStep.CUSTOMIZE
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ConfigureEdgeToEdgeDialogWindow()
        BackHandler {
            if (step == ChatThemeStep.CUSTOMIZE) {
                step = ChatThemeStep.PICK_WALLPAPER
            } else {
                onDismiss()
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("chat_theme_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                val activePresetName = if (draft.wallpaperId == "custom") {
                    "Uploaded Photo"
                } else {
                    wallpaperPresetForId(draft.wallpaperId).name
                }

                // Shared Top Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (step == ChatThemeStep.CUSTOMIZE) step = ChatThemeStep.PICK_WALLPAPER
                            else onDismiss()
                        },
                        modifier = Modifier.testTag("chat_theme_back_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (step == ChatThemeStep.CUSTOMIZE) "Back to wallpapers" else "Close chat theme"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (step == ChatThemeStep.PICK_WALLPAPER) "Chat Wallpaper" else "Customize Theme",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (step == ChatThemeStep.PICK_WALLPAPER) chatTitle else "$chatTitle • $activePresetName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            draft = PerChatTheme(wallpaperId = defaultWallpaperStyle, brightness = 1.0f)
                            onReset()
                        },
                        modifier = Modifier.testTag("chat_theme_reset_btn")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = "Reset to default")
                    }
                }

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        if (targetState == ChatThemeStep.CUSTOMIZE) {
                            (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it / 4 } + fadeOut())
                        } else {
                            (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                                (slideOutHorizontally { it / 4 } + fadeOut())
                        }
                    },
                    label = "chat_theme_step",
                    modifier = Modifier.weight(1f)
                ) { currentStep ->
                    if (currentStep == ChatThemeStep.PICK_WALLPAPER) {
                        WallpaperSelectionPage(
                            selectedWallpaperId = draft.wallpaperId,
                            defaultPresets = defaultPresets,
                            livePresets = livePresets,
                            staticPresets = staticPresets,
                            isSavingImage = isSavingImage,
                            onSelectPreset = { preset ->
                                draft = draft.copy(wallpaperId = preset.id)
                                step = ChatThemeStep.CUSTOMIZE
                            },
                            onUploadClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                    } else {
                        ThemeCustomizePage(
                            draft = draft,
                            extendedIncomingBg = extended.incomingBubble,
                            extendedIncomingFg = extended.onIncomingBubble,
                            extendedOutgoingBg = extended.outgoingBubble,
                            extendedOutgoingFg = extended.onOutgoingBubble,
                            onUpdateDraft = { draft = it },
                            onChangeWallpaper = { step = ChatThemeStep.PICK_WALLPAPER },
                            onReset = {
                                draft = PerChatTheme(wallpaperId = defaultWallpaperStyle, brightness = 1.0f)
                                onReset()
                            },
                            onApply = { onApply(draft) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperSelectionPage(
    selectedWallpaperId: String,
    defaultPresets: List<ChatWallpaperPreset>,
    livePresets: List<ChatWallpaperPreset>,
    staticPresets: List<ChatWallpaperPreset>,
    isSavingImage: Boolean,
    onSelectPreset: (ChatWallpaperPreset) -> Unit,
    onUploadClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        WallpaperSectionGrid(
            title = "UChat Default",
            presets = defaultPresets,
            selectedId = selectedWallpaperId,
            onSelect = onSelectPreset
        )

        WallpaperSectionGrid(
            title = "Live Wallpapers",
            presets = livePresets,
            selectedId = selectedWallpaperId,
            onSelect = onSelectPreset
        )

        WallpaperSectionGrid(
            title = "Static Presets",
            presets = staticPresets,
            selectedId = selectedWallpaperId,
            onSelect = onSelectPreset
        )

        // Upload From Device at bottom (no "local" wording)
        Button(
            onClick = onUploadClick,
            enabled = !isSavingImage,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("chat_theme_upload_wallpaper_btn")
        ) {
            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isSavingImage) "Loading Photo..." else "Upload From Device",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun WallpaperSectionGrid(
    title: String,
    presets: List<ChatWallpaperPreset>,
    selectedId: String,
    onSelect: (ChatWallpaperPreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        val rows = remember(presets) { presets.chunked(3) }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { preset ->
                        val selected = selectedId.equals(preset.id, ignoreCase = true)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelect(preset) }
                                .testTag("wallpaper_preset_${preset.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.66f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                            ) {
                                ChatWallpaperThumbnail(
                                    preset = preset,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (preset.badgeLabel != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xCC0F172A))
                                            .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = preset.badgeLabel,
                                            color = Color(0xFF38BDF8),
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                }
                                if (selected) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeCustomizePage(
    draft: PerChatTheme,
    extendedIncomingBg: Color,
    extendedIncomingFg: Color,
    extendedOutgoingBg: Color,
    extendedOutgoingFg: Color,
    onUpdateDraft: (PerChatTheme) -> Unit,
    onChangeWallpaper: () -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit
) {
    val incomingStart = draft.incomingBubbleArgb?.let { Color(it.toInt()) } ?: extendedIncomingBg
    val incomingEnd = draft.incomingBubbleEndArgb?.let { Color(it.toInt()) }
    val outgoingStart = draft.outgoingBubbleArgb?.let { Color(it.toInt()) } ?: extendedOutgoingBg
    val outgoingEnd = draft.outgoingBubbleEndArgb?.let { Color(it.toInt()) }

    val incomingFg = if (draft.incomingBubbleArgb != null) autoTextColorForBubble(incomingStart, incomingEnd) else extendedIncomingFg
    val outgoingFg = if (draft.outgoingBubbleArgb != null) autoTextColorForBubble(outgoingStart, outgoingEnd) else extendedOutgoingFg

    val incomingBrush = remember(draft.incomingBubbleArgb, draft.incomingBubbleEndArgb, extendedIncomingBg) {
        bubbleBrush(draft.incomingBubbleArgb, draft.incomingBubbleEndArgb, extendedIncomingBg)
    }
    val outgoingBrush = remember(draft.outgoingBubbleArgb, draft.outgoingBubbleEndArgb, extendedOutgoingBg) {
        bubbleBrush(draft.outgoingBubbleArgb, draft.outgoingBubbleEndArgb, extendedOutgoingBg)
    }

    val incomingShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 5.dp)
    val outgoingShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 5.dp)

    Column(modifier = Modifier.fillMaxSize()) {
        // Large live chat preview on top with properly opposite-aligned bubbles
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
                .testTag("chat_theme_live_preview")
        ) {
            ChatDoodleBackground(
                wallpaperStyle = draft.wallpaperId,
                customWallpaperPath = draft.customWallpaperPath,
                brightness = draft.brightness,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top preview pill
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(Color.Black.copy(alpha = 0.44f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(percent = 50))
                        .clickable { onChangeWallpaper() }
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Change Wallpaper",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // FIX: fillMaxWidth() guarantees Incoming is LEFT and Outgoing is RIGHT
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Receiver bubble (LEFT)
                    Box(
                        modifier = Modifier
                            .align(Alignment.Start)
                            .widthIn(max = 260.dp)
                            .shadow(3.dp, incomingShape)
                            .clip(incomingShape)
                            .background(incomingBrush)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(
                                text = "What Are You Doing?",
                                color = incomingFg,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "10:15 am",
                                color = incomingFg.copy(alpha = 0.68f),
                                fontSize = 10.sp,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }

                    // Sender bubble (RIGHT)
                    Box(
                        modifier = Modifier
                            .align(Alignment.End)
                            .widthIn(max = 260.dp)
                            .shadow(3.dp, outgoingShape)
                            .clip(outgoingShape)
                            .background(outgoingBrush)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Nothing , just using UChat.",
                                color = outgoingFg,
                                fontSize = 15.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(
                                    text = "10:16 am",
                                    color = outgoingFg.copy(alpha = 0.72f),
                                    fontSize = 10.sp
                                )
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = null,
                                    tint = if (outgoingFg == Color.White) Color(0xFFBAE6FD) else Color(0xFF0284C7),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Controls Sheet (Brightness + Sender & Receiver Solid/Gradient Colors + Apply)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Brightness Slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Brightness6, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Brightness",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(draft.brightness * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Slider(
                        value = draft.brightness,
                        onValueChange = { onUpdateDraft(draft.copy(brightness = it.coerceIn(0.2f, 1.0f))) },
                        valueRange = 0.2f..1.0f,
                        modifier = Modifier.testTag("chat_theme_brightness_slider")
                    )
                }

                // Your Bubble (Sender) - Gradients + Solids
                BubbleColorOptionRow(
                    title = "Your Bubble Color",
                    options = OUTGOING_BUBBLE_OPTIONS,
                    selectedStartArgb = draft.outgoingBubbleArgb,
                    selectedEndArgb = draft.outgoingBubbleEndArgb,
                    fallbackColor = extendedOutgoingBg,
                    onSelect = { opt ->
                        val fg = opt.startArgb?.let {
                            autoTextColorForBubble(
                                Color(it.toInt()),
                                opt.endArgb?.let { e -> Color(e.toInt()) }
                            ).toArgb().toLong()
                        }
                        onUpdateDraft(
                            draft.copy(
                                outgoingBubbleArgb = opt.startArgb,
                                outgoingBubbleEndArgb = opt.endArgb,
                                outgoingTextArgb = fg
                            )
                        )
                    }
                )

                // Friend Bubble (Receiver) - Gradients + Solids
                BubbleColorOptionRow(
                    title = "Friend Bubble Color",
                    options = INCOMING_BUBBLE_OPTIONS,
                    selectedStartArgb = draft.incomingBubbleArgb,
                    selectedEndArgb = draft.incomingBubbleEndArgb,
                    fallbackColor = extendedIncomingBg,
                    onSelect = { opt ->
                        val fg = opt.startArgb?.let {
                            autoTextColorForBubble(
                                Color(it.toInt()),
                                opt.endArgb?.let { e -> Color(e.toInt()) }
                            ).toArgb().toLong()
                        }
                        onUpdateDraft(
                            draft.copy(
                                incomingBubbleArgb = opt.startArgb,
                                incomingBubbleEndArgb = opt.endArgb,
                                incomingTextArgb = fg
                            )
                        )
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReset,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Reset")
                    }
                    Button(
                        onClick = onApply,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.7f)
                            .height(48.dp)
                            .testTag("chat_theme_apply_btn")
                    ) {
                        Text("Apply", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BubbleColorOptionRow(
    title: String,
    options: List<BubbleColorOption>,
    selectedStartArgb: Long?,
    selectedEndArgb: Long?,
    fallbackColor: Color,
    onSelect: (BubbleColorOption) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { idx, opt ->
                val startColor = opt.startArgb?.let { Color(it.toInt()) } ?: fallbackColor
                val endColor = opt.endArgb?.let { Color(it.toInt()) }
                val selected = selectedStartArgb == opt.startArgb && selectedEndArgb == opt.endArgb
                val swatchBrush = remember(opt, fallbackColor) {
                    bubbleBrush(opt.startArgb, opt.endArgb, fallbackColor)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.clickable { onSelect(opt) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(swatchBrush)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.28f),
                                shape = CircleShape
                            )
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = opt.label,
                                tint = autoTextColorForBubble(startColor, endColor),
                                modifier = Modifier.size(18.dp)
                            )
                        } else if (idx == 0) {
                            Text(
                                text = "Def",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = autoTextColorForBubble(startColor, endColor)
                            )
                        }
                    }
                    Text(
                        text = opt.label,
                        fontSize = 9.5.sp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
