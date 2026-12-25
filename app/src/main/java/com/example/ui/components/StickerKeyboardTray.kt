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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

/**
 * Telegram-style frosted-glass, swipeable media tray extending edge-to-edge behind the
 * transparent system navigation bar so emojis, GIFs, and stickers remain visible underneath.
 *
 * Tab order: Emoji -> GIFs -> Stickers (swipe horizontally or tap the floating glass pill).
 * Stickers open directly into KLIPY search & packs without legacy UChat Original / Online tags.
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
    onSelectSticker: (ChatSticker) -> Unit = {},
    onSelectAnimatedEmoji: (AnimatedEmojiItem) -> Unit = {},
    navBarBottomPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val isDark = LocalUChatColors.current.isDarkTheme
    val pagerState = rememberPagerState(initialPage = PAGE_EMOJI, pageCount = { TRAY_PAGES.size })
    val scope = rememberCoroutineScope()

    val trayShape = remember { RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp) }
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val trayBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xF0181B20),
                    0.55f to Color(0xE813161A),
                    1.00f to Color(0xD90E1013)
                )
            )
        } else {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xF2F7F9FC),
                    0.55f to Color(0xEBF2F5F9),
                    1.00f to Color(0xDFECEFF4)
                )
            )
        }
    }
    val topRimColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)

    val safeNavBottom = navBarBottomPadding.coerceAtLeast(0.dp)
    // Extra padding inside scrollable grids so the last row clears the floating glass pill AND nav bar
    val gridBottomPadding = safeNavBottom + 74.dp

    val glassPillBg = if (isDark) Color(0xCC24292E) else Color(0xDDEEF2F7)
    val glassPillBorder = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.09f)
    val activeSegBg = if (isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.92f)
    val activeTextColor = if (isDark) Color.White else Color(0xFF111827)
    val inactiveTextColor = if (isDark) Color.White.copy(alpha = 0.68f) else Color(0xFF4B5563)

    val showBackspace = pagerState.currentPage == PAGE_EMOJI
    val backspaceAlpha by animateFloatAsState(
        targetValue = if (showBackspace) 1f else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "tray_backspace_alpha"
    )
    val backspaceScale by animateFloatAsState(
        targetValue = if (showBackspace) 1f else 0.82f,
        animationSpec = tween(durationMillis = 150),
        label = "tray_backspace_scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(348.dp + safeNavBottom)
            .clip(trayShape)
            .background(trayBrush)
            .border(width = 0.75.dp, color = topRimColor, shape = trayShape)
            .testTag("sticker_keyboard_tray")
    ) {
        // Swipeable full-bleed pages extending behind both the floating glass pill and transparent nav bar
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 0,
            key = { pageIdx -> TRAY_PAGES.getOrNull(pageIdx)?.id ?: pageIdx },
            modifier = Modifier
                .fillMaxSize()
                .testTag("sticker_tray_pager")
        ) { pageIdx ->
            Box(modifier = Modifier.fillMaxSize()) {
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

        // Subtle soft bottom scrim so 3-button nav icons remain legible while emojis shine clearly through
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(safeNavBottom + 28.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            if (isDark) Color.Black.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.28f)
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
            Surface(
                color = glassPillBg,
                shape = pillShape,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .border(0.75.dp, glassPillBorder, pillShape)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(4.dp)
                ) {
                    TRAY_PAGES.forEachIndexed { idx, page ->
                        val selected = pagerState.currentPage == idx
                        val pillColor by animateColorAsState(
                            targetValue = if (selected) activeSegBg else Color.Transparent,
                            label = "tray_tab_pill_bg"
                        )
                        val labelColor by animateColorAsState(
                            targetValue = if (selected) activeTextColor else inactiveTextColor,
                            label = "tray_tab_pill_fg"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(36.dp)
                                .clip(pillShape)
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

            // Floating circular frosted-glass Backspace button on Emoji tab (no nested AnimatedVisibility)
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
                    Surface(
                        color = glassPillBg,
                        shape = CircleShape,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .size(42.dp)
                            .border(0.75.dp, glassPillBorder, CircleShape)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Delete",
                                tint = activeTextColor.copy(alpha = 0.9f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
