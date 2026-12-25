package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.klipy.KlipyMediaItem
import com.example.data.klipy.KlipyMediaKind
import com.example.ui.theme.LocalUChatColors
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
 * - Floating Telegram-style frosted glass pill (`Emoji | GIFs | Stickers`) + circular Backspace
 *   with crisp specular border highlights.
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
    val pagerState = rememberPagerState(
        initialPage = initialTab.coerceIn(0, TRAY_PAGES.lastIndex),
        pageCount = { TRAY_PAGES.size }
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage) {
        onTabChanged(pagerState.currentPage)
    }

    // Properly opaque black / white background according to theme
    val opaqueTrayBg = if (isDark) Color(0xFF000000) else Color(0xFFFFFFFF)
    val topRimColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)

    val safeNavBottom = navBarBottomPadding.coerceAtLeast(0.dp)
    val gridBottomPadding = safeNavBottom + 78.dp

    // Blurred / frosted glass pill aesthetics (crisp layered sheen + specular rim + elevation)
    val glassPillBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                listOf(
                    Color(0xD82C3038),
                    Color(0xC81C1E24),
                    Color(0xD414161B)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color(0xE8FFFFFF),
                    Color(0xD9F1F4F9),
                    Color(0xE0E8EDF5)
                )
            )
        }
    }
    val glassPillBorderBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.30f),
                    Color.White.copy(alpha = 0.10f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.90f),
                    Color.Black.copy(alpha = 0.12f)
                )
            )
        }
    }
    val activeSegBg = if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.09f)
    val activeTextColor = if (isDark) Color.White else Color(0xFF0F172A)
    val inactiveTextColor = if (isDark) Color.White.copy(alpha = 0.72f) else Color(0xFF475569)

    val showBackspace = pagerState.currentPage == PAGE_EMOJI
    val backspaceAlpha by animateFloatAsState(
        targetValue = if (showBackspace) 1f else 0f,
        animationSpec = tween(durationMillis = 140),
        label = "tray_backspace_alpha"
    )
    val backspaceScale by animateFloatAsState(
        targetValue = if (showBackspace) 1f else 0.84f,
        animationSpec = tween(durationMillis = 140),
        label = "tray_backspace_scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(352.dp + safeNavBottom)
            .clip(TRAY_TOP_SHAPE)
            .background(opaqueTrayBg)
            .border(width = 0.75.dp, color = topRimColor, shape = TRAY_TOP_SHAPE)
            .testTag("sticker_keyboard_tray")
    ) {
        // Swipeable pages with emojis/GIFs/stickers scrolling cleanly behind the floating glass pill
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 0,
            key = { pageIdx -> TRAY_PAGES.getOrNull(pageIdx)?.id ?: pageIdx },
            modifier = Modifier
                .fillMaxSize()
                .testTag("sticker_tray_pager")
        ) { pageIdx ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(opaqueTrayBg)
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

        // Soft bottom fade keeping nav icons legible while scrolling items stay visible under the glass bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(safeNavBottom + 36.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            opaqueTrayBg.copy(alpha = 0.72f)
                        )
                    )
                )
        )

        // Floating Telegram-style frosted glass bottom bar: [ Emoji | GIFs | Stickers ] + [⌫]
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 10.dp, bottom = safeNavBottom + 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .shadow(elevation = 14.dp, shape = TRAY_PILL_SHAPE, clip = false)
                    .clip(TRAY_PILL_SHAPE)
                    .background(glassPillBrush)
                    .border(width = 1.dp, brush = glassPillBorderBrush, shape = TRAY_PILL_SHAPE)
            ) {
                // Inner subtle top glass highlight stripe
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isDark) 0.12f else 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(4.dp)
                ) {
                    TRAY_PAGES.forEachIndexed { idx, page ->
                        val selected = pagerState.currentPage == idx
                        val pillColor by animateColorAsState(
                            targetValue = if (selected) activeSegBg else Color.Transparent,
                            animationSpec = tween(140),
                            label = "tray_tab_pill_bg"
                        )
                        val labelColor by animateColorAsState(
                            targetValue = if (selected) activeTextColor else inactiveTextColor,
                            animationSpec = tween(140),
                            label = "tray_tab_pill_fg"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(36.dp)
                                .clip(TRAY_PILL_SHAPE)
                                .background(pillColor)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab
                                ) {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                }
                                .padding(horizontal = 16.dp)
                                .testTag(page.testTag)
                        ) {
                            Text(
                                text = page.label,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = labelColor,
                                maxLines = 1
                            )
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
                            enabled = showBackspace,
                            role = Role.Button,
                            onClickLabel = "Delete"
                        ) { onBackspaceEmoji() }
                        .testTag("emoji_floating_backspace_btn")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
                            .clip(CircleShape)
                            .background(glassPillBrush)
                            .border(1.dp, glassPillBorderBrush, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Delete",
                            tint = activeTextColor.copy(alpha = 0.92f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
