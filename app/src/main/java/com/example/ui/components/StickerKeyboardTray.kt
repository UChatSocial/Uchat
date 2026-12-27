package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.klipy.KlipyMediaItem
import com.example.data.klipy.KlipyMediaKind
import com.example.ui.theme.LocalUChatColors
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val PAGE_EMOJI = 0
private const val PAGE_GIFS = 1
private const val PAGE_STICKERS = 2

private data class TrayPageSpec(
    val id: Int,
    val label: String,
    val testTag: String
)

private val TRAY_PAGES = listOf(
    TrayPageSpec(PAGE_EMOJI, "Emoji", "tray_tab_emojis"),
    TrayPageSpec(PAGE_GIFS, "GIFs", "tray_tab_gifs"),
    TrayPageSpec(PAGE_STICKERS, "Stickers", "tray_tab_stickers")
)

private val TRAY_TOP_SHAPE = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
private val TRAY_PILL_SHAPE = RoundedCornerShape(percent = 50)

/**
 * Swipeable media tray with:
 * - Solid opaque black (dark mode) / solid opaque white (light mode) background so chat messages
 *   and timestamps never bleed behind emojis, GIFs, or stickers.
 * - Floating Telegram-style liquid glass pill (`Emoji | GIFs | Stickers`) + circular Backspace
 *   with crisp specular border highlights, frosted sheen, and smooth sliding active tab indicator.
 * - Auto-hides the floating bar when scrolling down and reveals it on slight scroll up.
 * - Remembers and reports the last active tab locally via [initialTab] and [onTabChanged].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickerKeyboardTray(
    customerId: String,
    onSelectEmoji: (String) -> Unit,
    onBackspaceEmoji: () -> Unit,
    onSelectKlipyGif: (KlipyMediaItem) -> Unit,
    onSelectKlipySticker: (KlipyMediaItem) -> Unit,
    onSwitchToKeyboard: () -> Unit,
    initialTab: Int = PAGE_EMOJI,
    onTabChanged: (Int) -> Unit = {},
    onSelectSticker: (ChatSticker) -> Unit = {},
    onSelectAnimatedEmoji: (AnimatedEmojiItem) -> Unit = {},
    navBarBottomPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val isDark = LocalUChatColors.current.isDarkTheme
    val density = LocalDensity.current
    val pagerState = rememberPagerState(
        initialPage = initialTab.coerceIn(0, TRAY_PAGES.lastIndex),
        pageCount = { TRAY_PAGES.size }
    )
    val scope = rememberCoroutineScope()

    var isTabBarVisible by remember { mutableStateOf(true) }
    var scrollAccum by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(pagerState.currentPage) {
        onTabChanged(pagerState.currentPage)
        isTabBarVisible = true
        scrollAccum = 0f
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val dy = consumed.y
                if (kotlin.math.abs(dy) > 0.5f) {
                    // Reset accumulator when user changes direction
                    if ((dy < 0f && scrollAccum > 0f) || (dy > 0f && scrollAccum < 0f)) {
                        scrollAccum = 0f
                    }
                    scrollAccum += dy
                    if (scrollAccum < -18f && isTabBarVisible) {
                        isTabBarVisible = false
                        scrollAccum = 0f
                    } else if (scrollAccum > 8f && !isTabBarVisible) {
                        isTabBarVisible = true
                        scrollAccum = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    // Properly opaque black / white background according to theme
    val opaqueTrayBg = if (isDark) Color(0xFF000000) else Color(0xFFFFFFFF)
    val topRimColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)

    val safeNavBottom = navBarBottomPadding.coerceAtLeast(0.dp)
    val gridBottomPadding = safeNavBottom + 76.dp

    // Frosted liquid glass pill aesthetics (translucent blur sheen + luminous specular rim)
    val glassPillBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                listOf(
                    Color(0x822A2E37),
                    Color(0x6E14171D),
                    Color(0x800E1015)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color(0xB4FFFFFF),
                    Color(0x98F1F5F9),
                    Color(0xACE2E8F0)
                )
            )
        }
    }
    val glassPillBorderBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.34f),
                    Color.White.copy(alpha = 0.12f),
                    Color.White.copy(alpha = 0.06f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.94f),
                    Color.Black.copy(alpha = 0.12f)
                )
            )
        }
    }
    val activeSegBg = if (isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.10f)
    val activeSegBorder = if (isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.72f)
    val activeTextColor = if (isDark) Color.White else Color(0xFF0F172A)
    val inactiveTextColor = if (isDark) Color.White.copy(alpha = 0.72f) else Color(0xFF475569)

    val showBackspace = pagerState.currentPage == PAGE_EMOJI
    val backspaceAlpha by animateFloatAsState(
        targetValue = if (showBackspace) 1f else 0f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "tray_backspace_alpha"
    )
    val backspaceScale by animateFloatAsState(
        targetValue = if (showBackspace) 1f else 0.82f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "tray_backspace_scale"
    )

    val barVisibility by animateFloatAsState(
        targetValue = if (isTabBarVisible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tray_floating_bar_visibility"
    )
    val hideOffsetPx = with(density) { (76.dp + safeNavBottom).toPx() }

    // Measure tab widths smoothly for sliding indicator
    val tabWidthDp = 78.dp
    val tabGapDp = 2.dp
    val indicatorOffsetX by animateDpAsState(
        targetValue = (tabWidthDp + tabGapDp) * pagerState.currentPage,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tray_tab_indicator_offset"
    )

    val trayGlassState = rememberLiquidGlassState()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(344.dp + safeNavBottom)
            .clip(TRAY_TOP_SHAPE)
            .background(opaqueTrayBg)
            .border(width = 0.75.dp, color = topRimColor, shape = TRAY_TOP_SHAPE)
            .blockBackgroundTouches()
            .nestedScroll(nestedScrollConnection)
            .testTag("sticker_keyboard_tray")
    ) {
        // Swipeable pages recorded into trayGlassState so items blur live under the floating glass pill
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 0,
            key = { pageIdx -> TRAY_PAGES.getOrNull(pageIdx)?.id ?: pageIdx },
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassSource(trayGlassState, recordEnabled = false)
                .testTag("sticker_tray_pager")
        ) { pageIdx ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(opaqueTrayBg)
                    .graphicsLayer {
                        val pageOffset = (
                            (pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction
                        ).coerceIn(-1f, 1f)
                        alpha = 1f - (kotlin.math.abs(pageOffset) * 0.18f)
                    }
            ) {
                when (pageIdx) {
                    PAGE_EMOJI -> {
                        EmojiBasePicker(
                            onEmojiSelected = onSelectEmoji,
                            onBackspace = onBackspaceEmoji,
                            onBackClick = onSwitchToKeyboard,
                            contentBottomPadding = gridBottomPadding,
                            showBackspaceInTopBar = false,
                            transparentBackground = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    PAGE_GIFS -> {
                        KlipyMediaTrayContent(
                            kind = KlipyMediaKind.GIFS,
                            customerId = customerId,
                            onSelectItem = onSelectKlipyGif,
                            contentBottomPadding = gridBottomPadding,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        KlipyMediaTrayContent(
                            kind = KlipyMediaKind.STICKERS,
                            customerId = customerId,
                            onSelectItem = onSelectKlipySticker,
                            contentBottomPadding = gridBottomPadding,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Soft bottom fade keeping nav icons legible while scrolling items remain subtly visible under the glass bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(safeNavBottom + 44.dp)
                .graphicsLayer { alpha = barVisibility }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            opaqueTrayBg.copy(alpha = if (isDark) 0.78f else 0.72f)
                        )
                    )
                )
        )

        // Floating Telegram-style liquid glass bottom bar: [ Emoji | GIFs | Stickers ] + [⌫]
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = (1f - barVisibility) * hideOffsetPx
                    alpha = barVisibility
                }
                .padding(start = 14.dp, end = 10.dp, bottom = safeNavBottom + 8.dp)
        ) {
            LiquidGlassSurface(
                glassState = trayGlassState,
                shape = TRAY_PILL_SHAPE,
                blurRadius = 20.dp,
                tintBrush = glassPillBrush,
                fallbackTintColor = if (isDark) Color(0xDC1C2028) else Color(0xECF1F5F9),
                borderWidth = 1.dp,
                borderBrush = glassPillBorderBrush,
                topHighlightColor = Color.White.copy(alpha = if (isDark) 0.36f else 0.85f),
                highlightInset = 18.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .shadow(
                        elevation = if (isDark) 18.dp else 12.dp,
                        shape = TRAY_PILL_SHAPE,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = if (isDark) 0.65f else 0.22f),
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.72f else 0.22f)
                    )
            ) {
                Box(
                    modifier = Modifier.padding(4.dp)
                ) {
                    // Sliding frosted active tab capsule
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(indicatorOffsetX.roundToPx(), 0) }
                            .width(tabWidthDp)
                            .height(36.dp)
                            .clip(TRAY_PILL_SHAPE)
                            .background(activeSegBg)
                            .border(0.75.dp, activeSegBorder, TRAY_PILL_SHAPE)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(tabGapDp)
                    ) {
                        TRAY_PAGES.forEachIndexed { idx, page ->
                            val selected = pagerState.currentPage == idx
                            val labelColor by animateColorAsState(
                                targetValue = if (selected) activeTextColor else inactiveTextColor,
                                animationSpec = tween(160, easing = FastOutSlowInEasing),
                                label = "tray_tab_pill_fg"
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .width(tabWidthDp)
                                    .height(36.dp)
                                    .clip(TRAY_PILL_SHAPE)
                                    .clickable(
                                        enabled = isTabBarVisible,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        role = Role.Tab
                                    ) {
                                        scope.launch {
                                            pagerState.animateScrollToPage(
                                                page = idx,
                                                animationSpec = tween(
                                                    durationMillis = 240,
                                                    easing = FastOutSlowInEasing
                                                )
                                            )
                                        }
                                    }
                                    .testTag(page.testTag)
                            ) {
                                Text(
                                    text = page.label,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = labelColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (backspaceAlpha > 0.01f) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(48.dp)
                        .graphicsLayer {
                            alpha = backspaceAlpha
                            scaleX = backspaceScale
                            scaleY = backspaceScale
                        }
                        .clip(CircleShape)
                        .clickable(
                            enabled = showBackspace && isTabBarVisible,
                            role = Role.Button,
                            onClickLabel = "Delete"
                        ) { onBackspaceEmoji() }
                        .testTag("emoji_floating_backspace_btn")
                ) {
                    LiquidGlassSurface(
                        glassState = trayGlassState,
                        shape = CircleShape,
                        blurRadius = 20.dp,
                        tintBrush = glassPillBrush,
                        fallbackTintColor = if (isDark) Color(0xDC1C2028) else Color(0xECF1F5F9),
                        borderWidth = 1.dp,
                        borderBrush = glassPillBorderBrush,
                        topHighlightColor = Color.White.copy(alpha = if (isDark) 0.32f else 0.80f),
                        highlightInset = 10.dp,
                        modifier = Modifier
                            .size(42.dp)
                            .shadow(elevation = 12.dp, shape = CircleShape, clip = false)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Delete",
                                tint = activeTextColor.copy(alpha = 0.94f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
