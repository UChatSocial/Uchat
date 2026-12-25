package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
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

private val BUBBLE_COLOR_SWATCHES_OUTGOING = listOf(
    null, // Theme default
    0xFF005C4B, // WhatsApp Emerald Dark
    0xFF2EA6FF, // Telegram Electric Blue
    0xFF1E3A8A, // Deep Sapphire
    0xFF4C1D95, // Royal Violet
    0xFF9D174D, // Rose Berry
    0xFF0F766E, // Deep Teal
    0xFFB45309, // Amber Bronze
    0xFF1C1C1E, // Matte Noir
    0xFFDCF8C6, // Classic Mint Light
    0xFFDBEAFE, // Soft Sky Light
    0xFFFCE7F3  // Soft Blush Light
)

private val BUBBLE_COLOR_SWATCHES_INCOMING = listOf(
    null, // Theme default
    0xFF1F242B, // Charcoal
    0xFF18222D, // Slate Blue Dark
    0xFF1E1B4B, // Midnight Indigo
    0xFF142620, // Forest Dark
    0xFF2B1927, // Plum Dark
    0xFF111827, // Deep Obsidian
    0xFFFFFFFF, // Pure White
    0xFFF1F5F9, // Cool Mist
    0xFFFEF3C7, // Warm Cream
    0xFFE0F2FE  // Ice Blue
)

private fun autoTextColorForBubble(bg: Color): Color =
    if (bg.luminance() > 0.48f) Color(0xFF111827) else Color.White

/**
 * Full-screen per-chat theme & wallpaper customizer:
 * - Live interactive preview (including live Shark Ocean & Gyroscope Half-Earth!) with:
 *   Incoming: "What Are You Doing?"
 *   Outgoing: "Nothing , just using UChat."
 * - Preset wallpapers (Classic, Glass Noir, Earth Gyro, Shark Ocean, Aurora, Cosmic, Cyber Grid, Night Rain, gradients)
 * - Upload custom wallpaper from device (Photo Picker, stored locally only)
 * - Wallpaper brightness slider (20% - 100%)
 * - Sender & receiver bubble container color customization
 * - Reset to original button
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

    var draft by remember(conversationId, initialTheme, defaultWallpaperStyle) {
        mutableStateOf(
            initialTheme ?: PerChatTheme(
                wallpaperId = defaultWallpaperStyle,
                brightness = 1.0f
            )
        )
    }
    var isSavingImage by remember { mutableStateOf(false) }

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
                }
            }
        }
    }

    val previewIncomingBg = draft.incomingBubbleArgb?.let { Color(it.toInt()) } ?: extended.incomingBubble
    val previewOutgoingBg = draft.outgoingBubbleArgb?.let { Color(it.toInt()) } ?: extended.outgoingBubble
    val previewIncomingFg = if (draft.incomingBubbleArgb != null) autoTextColorForBubble(previewIncomingBg) else extended.onIncomingBubble
    val previewOutgoingFg = if (draft.outgoingBubbleArgb != null) autoTextColorForBubble(previewOutgoingBg) else extended.onOutgoingBubble

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ConfigureEdgeToEdgeDialogWindow()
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
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close chat theme")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chat Theme",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = chatTitle,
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
                        Icon(Icons.Filled.RestartAlt, contentDescription = "Reset to original")
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Live Preview Card with requested sample conversation
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(256.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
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
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(Color.Black.copy(alpha = 0.42f))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (draft.wallpaperId == "live_earth") "Tilt phone for 3D gyroscope effect" else "Live Preview",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // Incoming preview bubble
                                Surface(
                                    color = previewIncomingBg,
                                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 5.dp),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.align(Alignment.Start)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
                                        Text(
                                            text = "What Are You Doing?",
                                            color = previewIncomingFg,
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            text = "10:15 am",
                                            color = previewIncomingFg.copy(alpha = 0.65f),
                                            fontSize = 10.sp,
                                            modifier = Modifier.align(Alignment.End)
                                        )
                                    }
                                }

                                // Outgoing preview bubble
                                Surface(
                                    color = previewOutgoingBg,
                                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 5.dp),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
                                        Text(
                                            text = "Nothing , just using UChat.",
                                            color = previewOutgoingFg,
                                            fontSize = 15.sp
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier.align(Alignment.End)
                                        ) {
                                            Text(
                                                text = "10:16 am",
                                                color = previewOutgoingFg.copy(alpha = 0.68f),
                                                fontSize = 10.sp
                                            )
                                            Icon(
                                                imageVector = Icons.Filled.DoneAll,
                                                contentDescription = null,
                                                tint = Color(0xFF38BDF8),
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Upload Custom Wallpaper from Device (Photo Picker, local-only)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isSavingImage,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_theme_upload_wallpaper_btn")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isSavingImage) "Saving..." else "Choose from device (local)")
                        }
                    }

                    // Wallpaper Presets Strip
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Wallpapers & Live Backgrounds",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UChatWallpaperPresets.forEach { preset ->
                                val selected = draft.wallpaperId.equals(preset.id, ignoreCase = true)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clickable {
                                            draft = draft.copy(wallpaperId = preset.id)
                                        }
                                        .testTag("wallpaper_preset_${preset.id}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 74.dp, height = 112.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    ) {
                                        ChatDoodleBackground(
                                            wallpaperStyle = preset.id,
                                            brightness = 1f,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (preset.badgeLabel != null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(4.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        if (preset.badgeLabel == "GYRO") Color(0xFF0284C7) else Color(0xFF10B981)
                                                    )
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = preset.badgeLabel,
                                                    color = Color.White,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        if (selected) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(5.dp)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            ) {
                                                Icon(
                                                    Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Brightness Slider
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Brightness6, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Wallpaper Brightness",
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
                            onValueChange = { draft = draft.copy(brightness = it.coerceIn(0.2f, 1.0f)) },
                            valueRange = 0.2f..1.0f,
                            modifier = Modifier.testTag("chat_theme_brightness_slider")
                        )
                    }

                    // Sender (Outgoing) Bubble Color Picker
                    BubbleSwatchRow(
                        title = "Your Message Bubble (Sender)",
                        swatches = BUBBLE_COLOR_SWATCHES_OUTGOING,
                        selectedArgb = draft.outgoingBubbleArgb,
                        fallbackColor = extended.outgoingBubble,
                        onSelect = { argb ->
                            val fg = argb?.let { autoTextColorForBubble(Color(it.toInt())).toArgb().toLong() }
                            draft = draft.copy(outgoingBubbleArgb = argb, outgoingTextArgb = fg)
                        }
                    )

                    // Receiver (Incoming) Bubble Color Picker
                    BubbleSwatchRow(
                        title = "Friend Message Bubble (Receiver)",
                        swatches = BUBBLE_COLOR_SWATCHES_INCOMING,
                        selectedArgb = draft.incomingBubbleArgb,
                        fallbackColor = extended.incomingBubble,
                        onSelect = { argb ->
                            val fg = argb?.let { autoTextColorForBubble(Color(it.toInt())).toArgb().toLong() }
                            draft = draft.copy(incomingBubbleArgb = argb, incomingTextArgb = fg)
                        }
                    )

                    Spacer(Modifier.height(8.dp))
                }

                // Bottom Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            draft = PerChatTheme(wallpaperId = defaultWallpaperStyle, brightness = 1.0f)
                            onReset()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reset")
                    }
                    Button(
                        onClick = { onApply(draft) },
                        modifier = Modifier
                            .weight(1.6f)
                            .testTag("chat_theme_apply_btn")
                    ) {
                        Text("Apply to Chat")
                    }
                }
            }
        }
    }
}

@Composable
private fun BubbleSwatchRow(
    title: String,
    swatches: List<Long?>,
    selectedArgb: Long?,
    fallbackColor: Color,
    onSelect: (Long?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            swatches.forEachIndexed { idx, argb ->
                val color = if (argb != null) Color(argb.toInt()) else fallbackColor
                val selected = selectedArgb == argb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.45f),
                            shape = CircleShape
                        )
                        .clickable { onSelect(argb) }
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = autoTextColorForBubble(color),
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (idx == 0) {
                        Text(
                            text = "Def",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = autoTextColorForBubble(color)
                        )
                    }
                }
            }
        }
    }
}
