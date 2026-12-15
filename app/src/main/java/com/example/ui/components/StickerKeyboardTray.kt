package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.klipy.KlipyMediaItem
import com.example.data.klipy.KlipyMediaKind
import com.example.ui.theme.LocalUChatColors

private enum class TrayTab { STICKERS, GIFS, EMOJIS }
private const val PACK_KLIPY_STICKERS = "klipy_online_stickers"

/**
 * Keyboard-height sticker, GIF, and animated-emoji picker tray docked directly beneath
 * the chat composer like WhatsApp and Telegram, with top pack switchers, KLIPY online
 * GIFs & Stickers, and a bottom Stickers / GIFs / Emojis tab strip.
 */
@Composable
fun StickerKeyboardTray(
    customerId: String,
    onSelectSticker: (ChatSticker) -> Unit,
    onSelectAnimatedEmoji: (AnimatedEmojiItem) -> Unit,
    onSelectKlipyGif: (KlipyMediaItem) -> Unit,
    onSelectKlipySticker: (KlipyMediaItem) -> Unit,
    onSwitchToKeyboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(TrayTab.STICKERS) }
    var selectedStickerPackId by remember { mutableStateOf(UChatStickerPack.packs.first().id) }
    var selectedEmojiPackId by remember { mutableStateOf(UChatAnimatedEmojiPacks.packs.first().id) }

    val activeStickerPack = remember(selectedStickerPackId) {
        UChatStickerPack.packs.firstOrNull { it.id == selectedStickerPackId }
            ?: UChatStickerPack.packs.first()
    }
    val activeEmojiPack = remember(selectedEmojiPackId) {
        UChatAnimatedEmojiPacks.packs.firstOrNull { it.id == selectedEmojiPackId }
            ?: UChatAnimatedEmojiPacks.packs.first()
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .height(324.dp)
            .testTag("sticker_keyboard_tray")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            HorizontalDivider(color = LocalUChatColors.current.divider)

            // Top Pack Switcher Bar (for Stickers and Emojis tabs; GIFs uses search + category bar inside KlipyMediaTrayContent)
            when (activeTab) {
                TrayTab.STICKERS -> {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .padding(vertical = 6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(UChatStickerPack.packs, key = { it.id }) { pack ->
                            val selected = selectedStickerPackId == pack.id
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else LocalUChatColors.current.divider,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedStickerPackId = pack.id }
                                    .testTag("sticker_pack_tab_${pack.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (pack.tabDrawableRes != null) {
                                        Image(
                                            painter = painterResource(id = pack.tabDrawableRes),
                                            contentDescription = pack.title,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    } else {
                                        Text(text = pack.tabIconEmoji, fontSize = 16.sp)
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = pack.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Online KLIPY Stickers pack tab
                        item(key = PACK_KLIPY_STICKERS) {
                            val selected = selectedStickerPackId == PACK_KLIPY_STICKERS
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else LocalUChatColors.current.divider,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedStickerPackId = PACK_KLIPY_STICKERS }
                                    .testTag("sticker_pack_tab_$PACK_KLIPY_STICKERS")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = "✨", fontSize = 16.sp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Online Stickers",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = LocalUChatColors.current.divider.copy(alpha = 0.6f))
                }
                TrayTab.EMOJIS -> {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .padding(vertical = 6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(UChatAnimatedEmojiPacks.packs, key = { it.id }) { pack ->
                            val selected = pack.id == activeEmojiPack.id
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else LocalUChatColors.current.divider,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedEmojiPackId = pack.id }
                                    .testTag("emoji_pack_tab_${pack.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val previewItem = pack.items.firstOrNull()
                                    if (previewItem != null) {
                                        AnimatedEmojiGlyph(
                                            item = previewItem,
                                            size = 24.dp
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = pack.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = LocalUChatColors.current.divider.copy(alpha = 0.6f))
                }
                TrayTab.GIFS -> Unit
            }

            // Main Grid Content
            when {
                activeTab == TrayTab.GIFS -> {
                    KlipyMediaTrayContent(
                        kind = KlipyMediaKind.GIFS,
                        customerId = customerId,
                        onSelectItem = onSelectKlipyGif,
                        modifier = Modifier.weight(1f)
                    )
                }
                activeTab == TrayTab.STICKERS && selectedStickerPackId == PACK_KLIPY_STICKERS -> {
                    KlipyMediaTrayContent(
                        kind = KlipyMediaKind.STICKERS,
                        customerId = customerId,
                        onSelectItem = onSelectKlipySticker,
                        modifier = Modifier.weight(1f)
                    )
                }
                activeTab == TrayTab.STICKERS -> {
                    val isAnimatedPack = activeStickerPack.id == UChatStickerPack.PACK_ANIMATED_TURTLE ||
                        activeStickerPack.id == UChatStickerPack.PACK_PINEAPPLE_ANNA
                    val gridColumns = if (isAnimatedPack) 3 else 4
                    var lastBurstStickerId by remember(activeStickerPack.id) { mutableStateOf<String?>(null) }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridColumns),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("sticker_pack_grid"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(activeStickerPack.stickers, key = { it.id }) { sticker ->
                            val isPineapple = sticker is ChatSticker.AnimatedPineappleSticker
                            var burstTick by remember(sticker.id) { mutableIntStateOf(0) }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .zIndex(if (isPineapple && lastBurstStickerId == sticker.id) 10f else 0f)
                                    .then(
                                        if (isPineapple) {
                                            Modifier.graphicsLayer { clip = false }
                                        } else {
                                            Modifier.clip(RoundedCornerShape(14.dp))
                                        }
                                    )
                                    .clickable(onClickLabel = "Send ${sticker.label} sticker") {
                                        if (isPineapple) {
                                            burstTick++
                                            lastBurstStickerId = sticker.id
                                        }
                                        onSelectSticker(sticker)
                                    }
                                    .padding(3.dp)
                                    .testTag("sticker_item_${sticker.id}")
                            ) {
                                StickerArtwork(
                                    sticker = sticker,
                                    burstSignal = burstTick,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("animated_emoji_grid"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(activeEmojiPack.items, key = { _, item -> item.id }) { _, item ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClickLabel = "Send ${item.label} GIF emoji") {
                                        onSelectAnimatedEmoji(item)
                                    }
                                    .padding(4.dp)
                                    .testTag("animated_emoji_item_${item.id}")
                            ) {
                                AnimatedEmojiGlyph(
                                    item = item,
                                    size = 62.dp
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = LocalUChatColors.current.divider)

            // Bottom Tab Bar: Stickers | GIFs | Emojis + Keyboard toggle (like Telegram & WhatsApp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TrayBottomTabPill(
                        label = stringResource(R.string.tray_tab_stickers),
                        selected = activeTab == TrayTab.STICKERS,
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.StickyNote2,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                        },
                        onClick = { activeTab = TrayTab.STICKERS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tray_tab_stickers")
                    )
                    TrayBottomTabPill(
                        label = stringResource(R.string.tray_tab_gifs),
                        selected = activeTab == TrayTab.GIFS,
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.GifBox,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                        },
                        onClick = { activeTab = TrayTab.GIFS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tray_tab_gifs")
                    )
                    TrayBottomTabPill(
                        label = stringResource(R.string.tray_tab_emojis),
                        selected = activeTab == TrayTab.EMOJIS,
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.EmojiEmotions,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                        },
                        onClick = { activeTab = TrayTab.EMOJIS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tray_tab_emojis")
                    )
                }

                Spacer(Modifier.width(6.dp))

                IconButton(
                    onClick = onSwitchToKeyboard,
                    modifier = Modifier.testTag("sticker_tray_keyboard_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Keyboard,
                        contentDescription = "Switch to keyboard",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TrayBottomTabPill(
    label: String,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        shape = RoundedCornerShape(50),
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            icon()
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
