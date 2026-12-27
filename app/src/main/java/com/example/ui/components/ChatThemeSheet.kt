package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ChatThemeStep {
    PICK_WALLPAPER,
    CUSTOMIZE
}

private data class BubbleColorOption(
    val label: String,
    val startArgb: Long?,
    val endArgb: Long? = null
) {
    val isGradient: Boolean get() = startArgb != null && endArgb != null
}

// Brightened, luminous gradients and vibrant solids for YOUR (sender) bubbles
private val OUTGOING_BUBBLE_OPTIONS = listOf(
    BubbleColorOption("Default", null),
    // Brightened signature gradients
    BubbleColorOption("Electric Violet", 0xFF9355FF, 0xFF6366FF),
    BubbleColorOption("Orchid Rose", 0xFFC06BFF, 0xFFEC2E84),
    BubbleColorOption("Forest Sage", 0xFF2EA56E, 0xFF65D9A0),
    BubbleColorOption("Steel Sky", 0xFF4B7AD6, 0xFF68B6EE),
    // Curated luminous gradients
    BubbleColorOption("Violet-Blue", 0xFF8B47FF, 0xFF3B82FF),
    BubbleColorOption("Green-Blue", 0xFF1AD99A, 0xFF0EA5FF),
    BubbleColorOption("Blue-Pink", 0xFF4D9EFF, 0xFFFF5EB3),
    BubbleColorOption("Red-Pink", 0xFFFF5252, 0xFFFF5DA8),
    BubbleColorOption("Cyan-Teal", 0xFF18DCFF, 0xFF14B8A6),
    BubbleColorOption("Sunset Glow", 0xFFFF8F2B, 0xFFFF3666),
    BubbleColorOption("Royal Rose", 0xFF7B7EFF, 0xFFF25EFF),
    BubbleColorOption("Lime Mint", 0xFF84CC16, 0xFF10B981),
    BubbleColorOption("Ocean Dusk", 0xFF22B8FF, 0xFF6366FF),
    BubbleColorOption("Berry Plum", 0xFFB44CFF, 0xFFFF3D9A),
    BubbleColorOption("Warm Amber", 0xFFFFA51F, 0xFFEA580C),
    // Solid swatches
    BubbleColorOption("Emerald", 0xFF0B8A6E),
    BubbleColorOption("Telegram", 0xFF2EA6FF),
    BubbleColorOption("Sapphire", 0xFF2563EB),
    BubbleColorOption("Violet", 0xFF7C3AED),
    BubbleColorOption("Berry", 0xFFDB2777),
    BubbleColorOption("Coral", 0xFFF97316),
    BubbleColorOption("Noir", 0xFF1C1C1E),
    BubbleColorOption("Mint", 0xFFDCF8C6),
    BubbleColorOption("Sky", 0xFFDBEAFE)
)

// Friend's bubble: strictly monotone solid colors only (NO gradients)
private val INCOMING_BUBBLE_OPTIONS = listOf(
    BubbleColorOption("Default", null),
    BubbleColorOption("Charcoal", 0xFF1F242B),
    BubbleColorOption("Deep Slate", 0xFF1B2735),
    BubbleColorOption("Graphite", 0xFF2B2F36),
    BubbleColorOption("Indigo", 0xFF232056),
    BubbleColorOption("Forest", 0xFF183329),
    BubbleColorOption("Ocean", 0xFF16324A),
    BubbleColorOption("Plum", 0xFF381E35),
    BubbleColorOption("Crimson", 0xFF3F1D26),
    BubbleColorOption("Amber Dark", 0xFF3D2A14),
    BubbleColorOption("Teal", 0xFF143D3B),
    BubbleColorOption("Obsidian", 0xFF111827),
    BubbleColorOption("Steel", 0xFF334155),
    BubbleColorOption("White", 0xFFFFFFFF),
    BubbleColorOption("Mist", 0xFFF1F5F9),
    BubbleColorOption("Cream", 0xFFFEF3C7),
    BubbleColorOption("Ice", 0xFFE0F2FE)
)

private fun autoTextColorForBubble(start: Color, end: Color? = null): Color {
    val avg = if (end != null) lerp(start, end, 0.5f) else start
    // Keep text bright crisp white across luminous saturated gradients; dark only on genuinely light/pastel fills
    return if (avg.luminance() > 0.62f) Color(0xFF0F172A) else Color.White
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

private data class PreviewWallpaperItem(
    val id: String,
    val name: String,
    val customPath: String? = null
)

/**
 * Full-screen pure-black edge-to-edge Chat Theme & Wallpaper customizer:
 * - Step 1: Categorized single-row horizontal carousels
 *   1. UChat Default
 *   2. Live Wallpapers (renders live animated previews directly inside the row!)
 *   3. Static Presets (8 portrait AI wallpapers)
 *   + "Upload From Device" button
 * - Step 2: Full-screen swipeable HorizontalPager preview with:
 *   - Top bar: Back, "Chat Theme", green circular Apply (✓) button
 *   - Left/right aligned preview bubbles
 *   - Right-side vertical Brightness capsule slider toggled by sun icon
 *   - Bottom-center dot indicator pill
 *   - Bottom-left circular bubble color button opening solid + gradient swatches for both sides
 */
@OptIn(ExperimentalFoundationApi::class)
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

    var step by remember(conversationId) { mutableStateOf(ChatThemeStep.PICK_WALLPAPER) }
    var draft by remember(conversationId, initialTheme, defaultWallpaperStyle) {
        val base = initialTheme ?: PerChatTheme(
            wallpaperId = defaultWallpaperStyle,
            brightness = 1.0f
        )
        // Always normalize friend's bubble to monotone solid (no gradient)
        mutableStateOf(base.copy(incomingBubbleEndArgb = null))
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

    // Full-screen in-window overlay (NOT a Dialog) so OEM skins like MIUI Android 9 never clip above the nav bar
    BackHandler {
        if (step == ChatThemeStep.CUSTOMIZE) {
            step = ChatThemeStep.PICK_WALLPAPER
        } else {
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(90f)
            .background(Color.Black)
            .blockBackgroundTouches()
            .testTag("chat_theme_dialog")
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (targetState == ChatThemeStep.CUSTOMIZE) {
                    (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 4 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 3 } + fadeOut())
                }
            },
            label = "chat_theme_step_anim",
            modifier = Modifier.fillMaxSize()
        ) { currentStep ->
            when (currentStep) {
                ChatThemeStep.PICK_WALLPAPER -> {
                    WallpaperPickerStep(
                        chatTitle = chatTitle,
                        draft = draft,
                        defaultPresets = defaultPresets,
                        livePresets = livePresets,
                        staticPresets = staticPresets,
                        isSavingImage = isSavingImage,
                        onSelectPreset = { preset ->
                            draft = draft.copy(
                                wallpaperId = preset.id,
                                customWallpaperPath = null
                            )
                            step = ChatThemeStep.CUSTOMIZE
                        },
                        onUploadFromDevice = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onReset = {
                            onReset()
                            onDismiss()
                        },
                        onBack = onDismiss
                    )
                }

                ChatThemeStep.CUSTOMIZE -> {
                    FullScreenThemePreviewStep(
                        chatTitle = chatTitle,
                        draft = draft,
                        onDraftChange = { draft = it.copy(incomingBubbleEndArgb = null) },
                        onBack = { step = ChatThemeStep.PICK_WALLPAPER },
                        onApply = {
                            onApply(draft.copy(incomingBubbleEndArgb = null))
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WallpaperPickerStep(
    chatTitle: String,
    draft: PerChatTheme,
    defaultPresets: List<ChatWallpaperPreset>,
    livePresets: List<ChatWallpaperPreset>,
    staticPresets: List<ChatWallpaperPreset>,
    isSavingImage: Boolean,
    onSelectPreset: (ChatWallpaperPreset) -> Unit,
    onUploadFromDevice: () -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Pure-black Header Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("chat_theme_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = "Chat Theme",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = chatTitle,
                    color = Color.White.copy(alpha = 0.60f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onReset,
                modifier = Modifier.testTag("chat_theme_reset_icon_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.RestartAlt,
                    contentDescription = "Reset theme",
                    tint = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Spacer(Modifier.height(2.dp))

            // 1. UChat Default (single horizontal row)
            WallpaperCarouselSection(
                title = "UChat Default",
                subtitle = "Clean doodle and minimalist themes"
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(defaultPresets, key = { it.id }) { preset ->
                        WallpaperCarouselCard(
                            preset = preset,
                            selected = draft.wallpaperId.equals(preset.id, ignoreCase = true),
                            renderLiveAnimation = false,
                            onClick = { onSelectPreset(preset) }
                        )
                    }
                }
            }

            // 2. Live Wallpapers (single horizontal row with LIVE animation playing right on this page!)
            WallpaperCarouselSection(
                title = "Live Wallpapers",
                subtitle = "Animated backgrounds with smooth motion"
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(livePresets, key = { it.id }) { preset ->
                        WallpaperCarouselCard(
                            preset = preset,
                            selected = draft.wallpaperId.equals(preset.id, ignoreCase = true),
                            renderLiveAnimation = true,
                            onClick = { onSelectPreset(preset) }
                        )
                    }
                }
            }

            // 3. Static Presets (single horizontal row with 8 curated AI portrait wallpapers)
            WallpaperCarouselSection(
                title = "Static Presets",
                subtitle = "High-contrast portrait wallpapers"
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(staticPresets, key = { it.id }) { preset ->
                        WallpaperCarouselCard(
                            preset = preset,
                            selected = draft.wallpaperId.equals(preset.id, ignoreCase = true),
                            renderLiveAnimation = false,
                            onClick = { onSelectPreset(preset) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }

        // Bottom Liquid-Glass "Upload From Device" button (never says "local")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF23262E),
                                Color(0xFF14161B)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = RoundedCornerShape(percent = 50)
                    )
                    .clickable(enabled = !isSavingImage) { onUploadFromDevice() }
                    .testTag("chat_theme_upload_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = null,
                        tint = Color(0xFF22C55E),
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isSavingImage) "Loading photo..." else "Upload From Device",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun WallpaperCarouselSection(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.52f),
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun WallpaperCarouselCard(
    preset: ChatWallpaperPreset,
    selected: Boolean,
    renderLiveAnimation: Boolean,
    onClick: () -> Unit
) {
    val accent = Color(0xFF22C55E)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(108.dp)
            .clickable(onClick = onClick)
            .testTag("wallpaper_card_${preset.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .clip(RoundedCornerShape(16.dp))
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) accent else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            if (renderLiveAnimation && preset.isLive) {
                LiveChatWallpaper(
                    wallpaperId = preset.id,
                    isDark = true,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                ChatWallpaperThumbnail(
                    preset = preset,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (preset.badgeLabel != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = preset.badgeLabel,
                        color = Color(0xFF4ADE80),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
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
                        .background(accent)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = Color(0xFF04210E),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = preset.name,
            color = if (selected) accent else Color.White.copy(alpha = 0.88f),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FullScreenThemePreviewStep(
    chatTitle: String,
    draft: PerChatTheme,
    onDraftChange: (PerChatTheme) -> Unit,
    onBack: () -> Unit,
    onApply: () -> Unit
) {
    val previewItems = remember(draft.customWallpaperPath) {
        buildList {
            if (!draft.customWallpaperPath.isNullOrBlank()) {
                add(PreviewWallpaperItem("custom", "Uploaded Photo", draft.customWallpaperPath))
            }
            UChatWallpaperPresets.forEach { preset ->
                add(PreviewWallpaperItem(preset.id, preset.name, null))
            }
        }
    }
    val initialIndex = remember(previewItems, draft.wallpaperId) {
        previewItems.indexOfFirst { it.id.equals(draft.wallpaperId, ignoreCase = true) }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { previewItems.size }
    )

    LaunchedEffect(pagerState.currentPage, previewItems) {
        val item = previewItems.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
        if (item.id != draft.wallpaperId || item.customPath != draft.customWallpaperPath) {
            onDraftChange(
                draft.copy(
                    wallpaperId = item.id,
                    customWallpaperPath = item.customPath
                )
            )
        }
    }

    var showBrightnessSlider by remember { mutableStateOf(false) }
    var showColorPanel by remember { mutableStateOf(false) }
    var selectedColorTab by remember { mutableIntStateOf(0) } // 0 = Your Bubble, 1 = Friend Bubble

    val defaultOutBg = MaterialTheme.colorScheme.primary
    val defaultInBg = Color(0xFF1F2329)

    val outBrush = bubbleBrush(draft.outgoingBubbleArgb, draft.outgoingBubbleEndArgb, defaultOutBg)
    // Friend bubble strictly monotone solid (no gradient)
    val inBrush = bubbleBrush(draft.incomingBubbleArgb, null, defaultInBg)

    val brightWallpaper = draft.brightness >= 0.72f
    val outTextColor = draft.outgoingTextArgb?.let { Color(it.toInt()) }
        ?: autoTextColorForBubble(
            draft.outgoingBubbleArgb?.let { Color(it.toInt()) } ?: defaultOutBg,
            draft.outgoingBubbleEndArgb?.let { Color(it.toInt()) }
        )
    val inTextColor = draft.incomingTextArgb?.let { Color(it.toInt()) }
        ?: autoTextColorForBubble(
            draft.incomingBubbleArgb?.let { Color(it.toInt()) } ?: defaultInBg,
            null
        )

    val activeItem = previewItems.getOrNull(pagerState.currentPage)
    val shortTitle = chatTitle.trim().uppercase().ifBlank { "CONTACT" }
    val brightnessFraction = ((draft.brightness - 0.2f) / 0.8f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Full-screen swipeable wallpaper pager (matches PDF p.12 reference!)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("chat_theme_preview_pager")
        ) { pageIdx ->
            val item = previewItems[pageIdx]
            ChatDoodleBackground(
                wallpaperStyle = item.id,
                customWallpaperPath = item.customPath,
                brightness = draft.brightness,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Sample chat bubbles previewing both sides
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 74.dp, start = 14.dp, end = 14.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x991C1E22))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Today",
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Incoming bubble (LEFT)
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 276.dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp))
                        .background(inBrush)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column {
                        Text(
                            text = "Swipe left or right to preview more wallpapers \uD83C\uDFDE\uFE0F\u2728",
                            color = inTextColor,
                            fontSize = 15.sp,
                            lineHeight = 20.sp
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "11:40 pm",
                            color = inTextColor.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }

            // Outgoing bubble (RIGHT)
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                val outShape = RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
                Box(
                    modifier = Modifier
                        .widthIn(max = 276.dp)
                        .clip(outShape)
                        .background(outBrush)
                        .border(
                            width = 0.75.dp,
                            color = Color.White.copy(alpha = if (brightWallpaper) 0.28f else 0.16f),
                            shape = outShape
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column {
                        Text(
                            text = "Only your chat with $shortTitle will change.",
                            color = outTextColor,
                            fontSize = 15.sp,
                            lineHeight = 20.sp
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(
                                text = "11:40 pm",
                                color = outTextColor.copy(alpha = 0.78f),
                                fontSize = 11.sp
                            )
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = null,
                                tint = outTextColor.copy(alpha = 0.90f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Incoming bubble (LEFT)
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 276.dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp))
                        .background(inBrush)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column {
                        Text(
                            text = "Set a theme with custom colors, gradients, and brightness.",
                            color = inTextColor,
                            fontSize = 15.sp,
                            lineHeight = 20.sp
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "11:40 pm",
                            color = inTextColor.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }
        }

        // Top Bar overlay (← Chat Theme    [Green ✓])
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.35f), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("chat_theme_preview_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = "Chat Theme",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                if (activeItem != null) {
                    Text(
                        text = activeItem.name,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            // Green circular Apply checkmark button matching PDF p.12
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onApply)
                    .testTag("chat_theme_apply_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .shadow(8.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Apply theme",
                        tint = Color(0xFF04210E),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Vertical Brightness Capsule Slider on right side (matching PDF p.12!)
        AnimatedVisibility(
            visible = showBrightnessSlider,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 84.dp)
        ) {
            VerticalBrightnessCapsule(
                brightness = draft.brightness,
                onBrightnessChange = { next ->
                    onDraftChange(draft.copy(brightness = next.coerceIn(0.2f, 1.0f)))
                }
            )
        }

        // Bottom Controls Bar: [Bubble Color Swatch]   [••••••]   [Brightness Sun Toggle]
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            // Left: Circular Bubble Color Swatch button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        showColorPanel = !showColorPanel
                        if (showColorPanel) showBrightnessSlider = false
                    }
                    .testTag("chat_theme_color_picker_toggle")
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(10.dp, CircleShape)
                        .clip(CircleShape)
                        .background(outBrush)
                        .border(2.5.dp, Color.White, CircleShape)
                )
            }

            // Center: White Dot Indicator Pill
            PagerDotsPill(
                totalCount = previewItems.size,
                currentIndex = pagerState.currentPage
            )

            // Right: Circular Sun Brightness Toggle button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        showBrightnessSlider = !showBrightnessSlider
                        if (showBrightnessSlider) showColorPanel = false
                    }
                    .testTag("chat_theme_brightness_toggle")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(10.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color.White)
                ) {
                    DynamicBrightnessSunIcon(
                        fraction = brightnessFraction,
                        color = Color(0xFF0B0E12),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Liquid-Glass Bubble Color Panel (Your Bubble / Friend Bubble + all PDF gradients + solids)
        AnimatedVisibility(
            visible = showColorPanel,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            BubbleColorPickerGlassSheet(
                selectedTab = selectedColorTab,
                onSelectTab = { selectedColorTab = it },
                draft = draft,
                onPickOutgoing = { opt ->
                    val autoText = if (opt.startArgb != null) {
                        autoTextColorForBubble(
                            Color(opt.startArgb.toInt()),
                            opt.endArgb?.let { Color(it.toInt()) }
                        ).toArgb().toLong()
                    } else null
                    onDraftChange(
                        draft.copy(
                            outgoingBubbleArgb = opt.startArgb,
                            outgoingBubbleEndArgb = opt.endArgb,
                            outgoingTextArgb = autoText
                        )
                    )
                },
                onPickIncoming = { opt ->
                    val autoText = if (opt.startArgb != null) {
                        autoTextColorForBubble(
                            Color(opt.startArgb.toInt()),
                            null
                        ).toArgb().toLong()
                    } else null
                    onDraftChange(
                        draft.copy(
                            incomingBubbleArgb = opt.startArgb,
                            incomingBubbleEndArgb = null,
                            incomingTextArgb = autoText
                        )
                    )
                },
                onClose = { showColorPanel = false }
            )
        }
    }
}

@Composable
private fun PagerDotsPill(
    totalCount: Int,
    currentIndex: Int
) {
    val maxDots = 7
    val visibleCount = totalCount.coerceAtMost(maxDots)
    val start = (currentIndex - visibleCount / 2).coerceIn(0, (totalCount - visibleCount).coerceAtLeast(0))
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(percent = 50),
        shadowElevation = 8.dp
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            for (i in start until (start + visibleCount)) {
                val active = i == currentIndex
                Box(
                    modifier = Modifier
                        .size(if (active) 7.dp else 5.5.dp)
                        .clip(CircleShape)
                        .background(if (active) Color(0xFF0F172A) else Color(0xFF94A3B8).copy(alpha = 0.7f))
                )
            }
        }
    }
}

@Composable
private fun VerticalBrightnessCapsule(
    brightness: Float,
    onBrightnessChange: (Float) -> Unit
) {
    val minB = 0.2f
    val maxB = 1.0f
    var heightPx by remember { mutableFloatStateOf(1f) }
    val fraction = ((brightness - minB) / (maxB - minB)).coerceIn(0f, 1f)

    val updateFromY: (Float) -> Unit = { y ->
        val raw = 1f - (y / heightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        onBrightnessChange(minB + raw * (maxB - minB))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(52.dp)
            .height(216.dp)
            .shadow(14.dp, RoundedCornerShape(percent = 50))
            .clip(RoundedCornerShape(percent = 50))
            .background(Color.White)
            .padding(6.dp)
            .onSizeChanged { heightPx = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset -> updateFromY(offset.y) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    updateFromY(change.position.y)
                }
            }
            .testTag("chat_theme_brightness_vertical_slider")
    ) {
        // Inactive track line
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(176.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFFCBD5E1))
        )
        // Filled dark capsule representing brightness level with dynamic sun icon
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height((fraction * 196f).coerceIn(38f, 204f).dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(Color(0xFF0E1318))
        ) {
            DynamicBrightnessSunIcon(
                fraction = fraction,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 9.dp)
                    .size(20.dp)
            )
        }
    }
}

/**
 * Custom dynamic brightness icon that smoothly transitions from a dim hollow/low-ray sun
 * at low brightness up to a radiant full-ray blazing sun at 100% brightness.
 */
@Composable
private fun DynamicBrightnessSunIcon(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val f = fraction.coerceIn(0f, 1f)
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val maxR = size.minDimension * 0.5f
        val coreR = maxR * (0.36f + 0.14f * f)

        // Core sun disc (hollow ring when very dim -> filled bright core as brightness rises)
        if (f < 0.25f) {
            drawCircle(
                color = color.copy(alpha = 0.72f + f),
                radius = coreR,
                center = Offset(cx, cy),
                style = Stroke(width = maxR * 0.13f)
            )
        } else {
            drawCircle(
                color = color.copy(alpha = 0.78f + 0.22f * f),
                radius = coreR,
                center = Offset(cx, cy)
            )
        }

        // Dynamic radial rays growing smoothly in length and stroke visibility with brightness
        val rayCount = 8
        val rayInner = coreR + maxR * 0.15f
        val rayOuter = rayInner + maxR * (0.08f + 0.24f * f)
        val rayAlpha = (0.28f + 0.72f * f).coerceIn(0f, 1f)
        val strokeW = maxR * (0.10f + 0.05f * f)
        for (i in 0 until rayCount) {
            val angle = (i * 2.0 * PI) / rayCount
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = color.copy(alpha = rayAlpha),
                start = Offset(cx + cosA * rayInner, cy + sinA * rayInner),
                end = Offset(cx + cosA * rayOuter, cy + sinA * rayOuter),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun BubbleColorPickerGlassSheet(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    draft: PerChatTheme,
    onPickOutgoing: (BubbleColorOption) -> Unit,
    onPickIncoming: (BubbleColorOption) -> Unit,
    onClose: () -> Unit
) {
    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(sheetShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xEB181A20), Color(0xF50B0C10))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), sheetShape)
            .blockBackgroundTouches()
            .navigationBarsPadding()
            .padding(top = 14.dp, bottom = 18.dp)
            .testTag("chat_theme_color_sheet")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Bubble Colors",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("chat_theme_color_sheet_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close color picker",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            // Segmented tabs: Your Bubble / Friend Bubble
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Your Bubble", "Friend Bubble").forEachIndexed { idx, label ->
                    val active = selectedTab == idx
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(if (active) Color.White.copy(alpha = 0.20f) else Color.Transparent)
                            .clickable { onSelectTab(idx) }
                            .testTag("bubble_color_tab_$idx")
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color.White else Color.White.copy(alpha = 0.65f),
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val options = if (selectedTab == 0) OUTGOING_BUBBLE_OPTIONS else INCOMING_BUBBLE_OPTIONS
            val activeStart = if (selectedTab == 0) draft.outgoingBubbleArgb else draft.incomingBubbleArgb
            val activeEnd = if (selectedTab == 0) draft.outgoingBubbleEndArgb else draft.incomingBubbleEndArgb

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(options, key = { "${selectedTab}_${it.label}" }) { opt ->
                    val isSelected = opt.startArgb == activeStart && opt.endArgb == activeEnd
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(62.dp)
                            .clickable {
                                if (selectedTab == 0) onPickOutgoing(opt) else onPickIncoming(opt)
                            }
                            .testTag("bubble_swatch_${selectedTab}_${opt.label.lowercase().replace(' ', '_')}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(
                                    if (opt.startArgb != null) {
                                        bubbleBrush(opt.startArgb, opt.endArgb, Color(0xFF334155))
                                    } else {
                                        Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
                                    }
                                )
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.22f),
                                    shape = CircleShape
                                )
                        ) {
                            if (isSelected) {
                                val checkTint = if (opt.startArgb != null) {
                                    autoTextColorForBubble(
                                        Color(opt.startArgb.toInt()),
                                        opt.endArgb?.let { Color(it.toInt()) }
                                    )
                                } else Color.White
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = checkTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else if (opt.isGradient) {
                                Text(
                                    text = "G",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = opt.label,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.68f),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
