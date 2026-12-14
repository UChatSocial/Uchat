package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Paint
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.safeNavigationBarsPadding
import com.example.ui.components.safeStatusBarsPadding
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.UChatDeepLinks
import com.example.ui.theme.UChatUiPreferences
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

private enum class QrBottomPanelMode {
    NONE,
    COLOR_PALETTE,
    EMOJI_PICKER,
    GLASS_PRESETS
}

private enum class QrEmojiTab {
    PRESETS,
    RECENT
}

/**
 * Full-screen Telegram-inspired Profile QR Code studio featuring:
 * - Interactive infinite-panning emoji background (drag infinitely in any direction with momentum).
 * - Liquid Glass top controls (Close + Scan QR) and bottom controls (Share | Brush-Emoji-Theme | Download).
 * - Crisp white rounded QR card with UChat center logo & uppercase @USERNAME below.
 * - Built-in CameraX + ZXing QR scanner to open any scanned UChat user's chat immediately.
 */
@Composable
fun ProfileQrCodeScreen(
    username: String,
    displayName: String,
    onClose: () -> Unit,
    onScannedUsername: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val savedBgIndex by UChatUiPreferences.qrBackgroundIndex.collectAsStateWithLifecycle()
    val activeEmojis by UChatUiPreferences.qrEmojis.collectAsStateWithLifecycle()
    val recentEmojis by UChatUiPreferences.qrRecentEmojis.collectAsStateWithLifecycle()

    val safeThemeIndex = savedBgIndex.coerceIn(0, ProfileQrColorPalette.lastIndex)
    val theme = ProfileQrColorPalette[safeThemeIndex]

    val animatedTopBg by animateColorAsState(theme.topColor, tween(320), label = "qr_bg_top")
    val animatedBottomBg by animateColorAsState(theme.bottomColor, tween(320), label = "qr_bg_bottom")
    val animatedQrColor by animateColorAsState(theme.qrDotColor, tween(280), label = "qr_dot_color")

    var activePanel by remember { mutableStateOf(QrBottomPanelMode.NONE) }
    var emojiTab by remember { mutableStateOf(QrEmojiTab.PRESETS) }
    var showScanner by remember { mutableStateOf(false) }
    var isSavingImage by remember { mutableStateOf(false) }

    // Continuous 2D infinite pan offset (in pixels) + inertial velocity (px/sec)
    val tilePx = with(density) { 360.dp.toPx() }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var velX by remember { mutableFloatStateOf(0f) }
    var velY by remember { mutableFloatStateOf(0f) }
    var isDraggingBg by remember { mutableStateOf(false) }

    // Inertial coasting loop for buttery-smooth infinite panning in any direction
    LaunchedEffect(Unit) {
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastFrameNs != 0L && !isDraggingBg) {
                    val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (abs(velX) > 2f || abs(velY) > 2f) {
                        panX = positiveModulo(panX + velX * dt, tilePx)
                        panY = positiveModulo(panY + velY * dt, tilePx)
                        val damping = 0.93f
                        velX *= damping
                        velY *= damping
                    } else {
                        velX = 0f
                        velY = 0f
                    }
                }
                lastFrameNs = now
            }
        }
    }

    val cleanHandle = remember(username, displayName) {
        UChatDeepLinks.sanitizeUsername(username.ifBlank { displayName.ifBlank { "uchat" } })
    }
    val qrPayload = remember(cleanHandle) { UChatDeepLinks.profileWebLink(cleanHandle) }
    val qrMatrix = remember(qrPayload) { generateProfileQrMatrix(qrPayload) }

    BackHandler {
        when {
            showScanner -> showScanner = false
            activePanel != QrBottomPanelMode.NONE -> activePanel = QrBottomPanelMode.NONE
            else -> onClose()
        }
    }

    val emojiPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(animatedTopBg, animatedBottomBg)))
            .pointerInput(tilePx) {
                detectDragGestures(
                    onDragStart = {
                        isDraggingBg = true
                        velX = 0f
                        velY = 0f
                    },
                    onDragEnd = { isDraggingBg = false },
                    onDragCancel = { isDraggingBg = false },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        panX = positiveModulo(panX + dragAmount.x, tilePx)
                        panY = positiveModulo(panY + dragAmount.y, tilePx)
                        // Capture smooth throw velocity for gentle infinite coast
                        velX = (velX * 0.45f) + (dragAmount.x * 32f * 0.55f)
                        velY = (velY * 0.45f) + (dragAmount.y * 32f * 0.55f)
                    }
                )
            }
            .pointerInput(activePanel) {
                if (activePanel != QrBottomPanelMode.NONE) {
                    detectTapGestures(onTap = { activePanel = QrBottomPanelMode.NONE })
                }
            }
            .testTag("profile_qr_screen")
    ) {
        // 1. Seamless Infinitely-Panning Scattered Emoji Field
        if (activeEmojis.isNotEmpty()) {
            val baseEmojiPx = with(density) { 30.dp.toPx() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val shiftX = positiveModulo(panX, tilePx)
                val shiftY = positiveModulo(panY, tilePx)
                val cols = (w / tilePx).toInt() + 1
                val rows = (h / tilePx).toInt() + 1

                drawIntoCanvas { composeCanvas ->
                    val native = composeCanvas.nativeCanvas
                    for (ty in -1..rows) {
                        for (tx in -1..cols) {
                            QrEmojiTileLayout.forEachIndexed { idx, slot ->
                                val glyph = activeEmojis[(slot.emojiSlotIndex + idx) % activeEmojis.size]
                                val dx = tx * tilePx + slot.xFrac * tilePx + shiftX
                                val dy = ty * tilePx + slot.yFrac * tilePx + shiftY
                                if (dx >= -90f && dx <= w + 90f && dy >= -90f && dy <= h + 90f) {
                                    emojiPaint.textSize = baseEmojiPx * slot.scale
                                    native.save()
                                    native.rotate(slot.rotationDeg, dx, dy)
                                    native.drawText(glyph, dx, dy + emojiPaint.textSize * 0.35f, emojiPaint)
                                    native.restore()
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Top Liquid Glass Controls (Close X + Scan QR pill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            QrLiquidGlassCircleButton(
                icon = Icons.Filled.Close,
                contentDescription = "Close QR code",
                onClick = onClose,
                sizeDp = 46.dp,
                testTag = "profile_qr_close_button"
            )

            QrLiquidGlassPill(
                onClick = { showScanner = true },
                modifier = Modifier.testTag("profile_qr_scan_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.QrCodeScanner,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Scan QR",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 3. Centered White Rounded QR Card (gracefully lifts up when color/emoji sheet opens)
        val cardBottomOffset by animateDpAsState(
            targetValue = when (activePanel) {
                QrBottomPanelMode.NONE -> 0.dp
                QrBottomPanelMode.GLASS_PRESETS -> 205.dp
                QrBottomPanelMode.COLOR_PALETTE, QrBottomPanelMode.EMOJI_PICKER -> 285.dp
            },
            animationSpec = tween(260),
            label = "qr_card_lift"
        )
        val cardWidth by animateDpAsState(
            targetValue = if (activePanel == QrBottomPanelMode.NONE) 288.dp else 258.dp,
            animationSpec = tween(260),
            label = "qr_card_width"
        )

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = cardBottomOffset)
                .width(cardWidth)
                .shadow(
                    elevation = 20.dp,
                    shape = RoundedCornerShape(30.dp),
                    ambientColor = Color.Black.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.35f)
                )
                .clip(RoundedCornerShape(30.dp))
                .background(Color.White)
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .testTag("profile_qr_card"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Styled QR Code with UChat Logo Centered
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (qrMatrix != null) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val count = qrMatrix.width
                            val cell = size.minDimension / count.toFloat()
                            val dotCorner = CornerRadius(cell * 0.42f, cell * 0.42f)
                            val inset = cell * 0.06f

                            for (y in 0 until count) {
                                for (x in 0 until count) {
                                    if (!qrMatrix.get(x, y)) continue
                                    if (isFinderZone(x, y, count)) continue
                                    if (isCenterLogoCutout(x, y, count)) continue
                                    drawRoundRect(
                                        color = animatedQrColor,
                                        topLeft = Offset(x * cell + inset, y * cell + inset),
                                        size = Size(cell - inset * 2f, cell - inset * 2f),
                                        cornerRadius = dotCorner
                                    )
                                }
                            }

                            fun drawFinderEye(col: Int, row: Int) {
                                val fl = col * cell
                                val ft = row * cell
                                val outer = 7f * cell
                                drawRoundRect(
                                    color = animatedQrColor,
                                    topLeft = Offset(fl, ft),
                                    size = Size(outer, outer),
                                    cornerRadius = CornerRadius(cell * 2.1f, cell * 2.1f)
                                )
                                drawRoundRect(
                                    color = Color.White,
                                    topLeft = Offset(fl + cell, ft + cell),
                                    size = Size(outer - cell * 2f, outer - cell * 2f),
                                    cornerRadius = CornerRadius(cell * 1.35f, cell * 1.35f)
                                )
                                drawRoundRect(
                                    color = animatedQrColor,
                                    topLeft = Offset(fl + cell * 2f, ft + cell * 2f),
                                    size = Size(outer - cell * 4f, outer - cell * 4f),
                                    cornerRadius = CornerRadius(cell * 0.95f, cell * 0.95f)
                                )
                            }
                            drawFinderEye(0, 0)
                            drawFinderEye(count - 7, 0)
                            drawFinderEye(0, count - 7)
                        }
                    }

                    // UChat Logo in circular center badge
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(animatedQrColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = "UChat Logo",
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    scaleX = 1.28f
                                    scaleY = 1.28f
                                }
                        )
                    }
                }

                // Bold uppercase @USERNAME right below the QR code
                Text(
                    text = "@${cleanHandle.uppercase()}",
                    color = animatedQrColor,
                    fontSize = if (cleanHandle.length > 14) 18.sp else 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_qr_username_label")
                )
            }
        }

        // 4. Bottom Floating Liquid Glass Controls OR Active Customization Sheet
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .safeNavigationBarsPadding()
        ) {
            // Compact Liquid Glass Action Bar (Screenshots 3 & 4)
            AnimatedVisibility(
                visible = activePanel == QrBottomPanelMode.NONE,
                enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
                exit = fadeOut(tween(140)) + slideOutVertically { it / 2 }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Bottom-Left: Share QR Image + Always-in-app Link
                    QrLiquidGlassCircleButton(
                        icon = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = "Share QR code",
                        sizeDp = 52.dp,
                        flipHorizontal = true,
                        testTag = "profile_qr_share_button",
                        onClick = {
                            if (isSavingImage) return@QrLiquidGlassCircleButton
                            isSavingImage = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    val bmp = renderProfileQrCardBitmap(
                                        context = context,
                                        username = cleanHandle,
                                        theme = theme,
                                        emojis = activeEmojis,
                                        panXFrac = panX / tilePx,
                                        panYFrac = panY / tilePx
                                    )
                                    shareQrBitmapAndLink(context, bmp, cleanHandle).also {
                                        bmp.recycle()
                                    }
                                }
                                isSavingImage = false
                                result.onFailure {
                                    onShowMessage("Unable to share QR code")
                                }
                            }
                        }
                    )

                    // Bottom-Center: 3-Icon Liquid Glass Pill (Brush | Emoji | Gift/Presets)
                    QrLiquidGlassPill {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activePanel = QrBottomPanelMode.COLOR_PALETTE
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("profile_qr_brush_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Brush,
                                    contentDescription = "Change background color",
                                    tint = Color.White,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activePanel = QrBottomPanelMode.EMOJI_PICKER
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("profile_qr_emoji_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SentimentSatisfied,
                                    contentDescription = "Customize background emojis",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activePanel = QrBottomPanelMode.GLASS_PRESETS
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("profile_qr_presets_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CardGiftcard,
                                    contentDescription = "Liquid Glass QR themes",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    // Bottom-Right: Download QR Artwork PNG to Gallery
                    QrLiquidGlassCircleButton(
                        icon = Icons.Filled.Download,
                        contentDescription = "Download QR code",
                        sizeDp = 52.dp,
                        loading = isSavingImage,
                        testTag = "profile_qr_download_button",
                        onClick = {
                            if (isSavingImage) return@QrLiquidGlassCircleButton
                            isSavingImage = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    val bmp = renderProfileQrCardBitmap(
                                        context = context,
                                        username = cleanHandle,
                                        theme = theme,
                                        emojis = activeEmojis,
                                        panXFrac = panX / tilePx,
                                        panYFrac = panY / tilePx
                                    )
                                    saveQrBitmapToGallery(context, bmp, cleanHandle).also {
                                        bmp.recycle()
                                    }
                                }
                                isSavingImage = false
                                result.onSuccess { msg ->
                                    onShowMessage("QR code saved ($msg)")
                                }.onFailure { err ->
                                    onShowMessage(err.message ?: "Unable to save QR code")
                                }
                            }
                        }
                    )
                }
            }

            // Expanded Frosted Liquid Glass Customization Sheet (Color Palette / Emoji Picker / Presets)
            AnimatedVisibility(
                visible = activePanel != QrBottomPanelMode.NONE,
                enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
                exit = fadeOut(tween(140)) + slideOutVertically { it / 2 }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF42474D).copy(alpha = 0.86f),
                                    Color(0xFF282C30).copy(alpha = 0.92f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.34f),
                                    Color.White.copy(alpha = 0.10f)
                                )
                            ),
                            shape = RoundedCornerShape(28.dp)
                        )
                        // Consume taps inside the panel so they don't dismiss it
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    AnimatedContent(
                        targetState = activePanel,
                        transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                        label = "qr_panel_switch"
                    ) { panel ->
                        when (panel) {
                            QrBottomPanelMode.COLOR_PALETTE -> {
                                QrColorPaletteSheet(
                                    selectedIndex = safeThemeIndex,
                                    onSelectIndex = { idx ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        UChatUiPreferences.setQrBackgroundIndex(context, idx)
                                    }
                                )
                            }
                            QrBottomPanelMode.EMOJI_PICKER -> {
                                QrEmojiPickerSheet(
                                    activeTab = emojiTab,
                                    onTabSelected = { emojiTab = it },
                                    selectedEmojis = activeEmojis,
                                    recentEmojis = recentEmojis,
                                    onToggleEmoji = { emoji ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val next = if (emoji in activeEmojis) {
                                            activeEmojis.filterNot { it == emoji }
                                        } else {
                                            (activeEmojis + emoji).takeLast(5)
                                        }
                                        UChatUiPreferences.setQrEmojis(context, next)
                                        UChatUiPreferences.recordQrRecentEmoji(context, emoji)
                                    },
                                    onClearEmojis = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        UChatUiPreferences.setQrEmojis(context, emptyList())
                                    }
                                )
                            }
                            QrBottomPanelMode.GLASS_PRESETS -> {
                                QrGlassPresetsSheet(
                                    onApplyPreset = { combo ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        UChatUiPreferences.setQrBackgroundIndex(context, combo.themeIndex)
                                        UChatUiPreferences.setQrEmojis(context, combo.emojis)
                                        activePanel = QrBottomPanelMode.NONE
                                    }
                                )
                            }
                            QrBottomPanelMode.NONE -> Spacer(Modifier.height(1.dp))
                        }
                    }
                }
            }
        }

        // 5. Full-screen CameraX + ZXing QR Code Scanner Overlay
        if (showScanner) {
            ProfileQrScannerOverlay(
                onDismiss = { showScanner = false },
                onUsernameScanned = { scannedHandle ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showScanner = false
                    onScannedUsername(scannedHandle)
                }
            )
        }
    }
}

@Composable
private fun QrColorPaletteSheet(
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(6),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(296.dp)
            .testTag("profile_qr_color_grid")
    ) {
        itemsIndexed(ProfileQrColorPalette) { index, swatch ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .then(
                        if (selected) {
                            Modifier
                                .border(2.5.dp, Color.White, CircleShape)
                                .padding(4.dp)
                        } else {
                            Modifier
                        }
                    )
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(swatch.topColor, swatch.bottomColor)))
                    .border(
                        width = 0.8.dp,
                        color = Color.White.copy(alpha = if (selected) 0.45f else 0.14f),
                        shape = CircleShape
                    )
                    .clickable { onSelectIndex(index) }
                    .testTag("qr_color_swatch_$index")
            )
        }
    }
}

@Composable
private fun QrEmojiPickerSheet(
    activeTab: QrEmojiTab,
    onTabSelected: (QrEmojiTab) -> Unit,
    selectedEmojis: List<String>,
    recentEmojis: List<String>,
    onToggleEmoji: (String) -> Unit,
    onClearEmojis: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(310.dp)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag("profile_qr_emoji_sheet")
    ) {
        // Top rounded glass tab bar matching Screenshot 1 (Star Presets | Clock Recent | Clear pill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.14f))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (activeTab == QrEmojiTab.PRESETS) Color.White.copy(alpha = 0.24f) else Color.Transparent
                        )
                        .clickable { onTabSelected(QrEmojiTab.PRESETS) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Presets",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (activeTab == QrEmojiTab.RECENT) Color.White.copy(alpha = 0.24f) else Color.Transparent
                        )
                        .clickable { onTabSelected(QrEmojiTab.RECENT) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccessTime,
                        contentDescription = "Recently Used",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(end = 4.dp)
            ) {
                if (selectedEmojis.isNotEmpty()) {
                    Text(
                        text = selectedEmojis.joinToString(" "),
                        fontSize = 15.sp,
                        maxLines = 1
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onClearEmojis)
                            .testTag("qr_emoji_clear_button")
                    ) {
                        Text(
                            text = "Clear",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Tap emojis to scatter",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activeTab == QrEmojiTab.PRESETS) {
                Text(
                    text = "Presets",
                    color = Color.White.copy(alpha = 0.76f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                ProfileQrEmojiPresets.chunked(7).forEach { rowEmojis ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowEmojis.forEach { emoji ->
                            QrEmojiCell(
                                emoji = emoji,
                                selected = emoji in selectedEmojis,
                                onClick = { onToggleEmoji(emoji) }
                            )
                        }
                        repeat(7 - rowEmojis.size) {
                            Spacer(Modifier.size(40.dp))
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Recently Used",
                    color = Color.White.copy(alpha = 0.76f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                recentEmojis.chunked(7).forEach { rowEmojis ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowEmojis.forEach { emoji ->
                            QrEmojiCell(
                                emoji = emoji,
                                selected = emoji in selectedEmojis,
                                onClick = { onToggleEmoji(emoji) }
                            )
                        }
                        repeat(7 - rowEmojis.size) {
                            Spacer(Modifier.size(40.dp))
                        }
                    }
                }
            } else {
                Text(
                    text = "Recently Used",
                    color = Color.White.copy(alpha = 0.76f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                recentEmojis.chunked(7).forEach { rowEmojis ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowEmojis.forEach { emoji ->
                            QrEmojiCell(
                                emoji = emoji,
                                selected = emoji in selectedEmojis,
                                onClick = { onToggleEmoji(emoji) }
                            )
                        }
                        repeat(7 - rowEmojis.size) {
                            Spacer(Modifier.size(40.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QrEmojiCell(
    emoji: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White.copy(alpha = 0.24f) else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) Color.White.copy(alpha = 0.75f) else Color.Transparent,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = emoji, fontSize = 24.sp)
    }
}

@Composable
private fun QrGlassPresetsSheet(
    onApplyPreset: (QrGlassPresetCombo) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .testTag("profile_qr_presets_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Liquid Glass QR Themes",
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Drag anywhere on the background to glide emojis infinitely in any direction",
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.bodySmall
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(ProfileQrGlassCombos) { combo ->
                val swatch = ProfileQrColorPalette[combo.themeIndex.coerceIn(0, ProfileQrColorPalette.lastIndex)]
                Column(
                    modifier = Modifier
                        .width(104.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.verticalGradient(listOf(swatch.topColor, swatch.bottomColor)))
                        .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(18.dp))
                        .clickable { onApplyPreset(combo) }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (combo.emojis.isEmpty()) "✦" else combo.emojis.joinToString(""),
                        fontSize = 18.sp,
                        maxLines = 1
                    )
                    Text(
                        text = combo.name,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun QrLiquidGlassPill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val baseMod = modifier
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color.Black.copy(alpha = 0.24f)
                )
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.12f)
                )
            ),
            shape = shape
        )
    Box(
        modifier = if (onClick != null) baseMod.clickable(onClick = onClick) else baseMod,
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun QrLiquidGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    sizeDp: androidx.compose.ui.unit.Dp,
    flipHorizontal: Boolean = false,
    loading: Boolean = false,
    testTag: String
) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.Black.copy(alpha = 0.26f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.42f),
                        Color.White.copy(alpha = 0.12f)
                    )
                ),
                shape = CircleShape
            )
            .clickable(enabled = !loading, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        if (flipHorizontal) scaleX = -1f
                    }
            )
        }
    }
}

/**
 * Full-screen CameraX + ZXing QR Scanner for scanning another user's UChat Profile QR code
 * and jumping directly into a chat with them.
 */
@Composable
private fun ProfileQrScannerOverlay(
    onDismiss: () -> Unit,
    onUsernameScanned: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val primaryColor = MaterialTheme.colorScheme.primary

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var invalidHint by remember { mutableStateOf<String?>(null) }
    val detectedOnce = remember { AtomicBoolean(false) }
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            runCatching { boundProvider?.unbindAll() }
            boundCamera = null
            boundProvider = null
            analyzerExecutor.shutdown()
        }
    }

    val laserAnim = rememberInfiniteTransition(label = "profile_qr_laser")
    val laserProgress by laserAnim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "profile_qr_laser_progress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("profile_qr_scanner_overlay")
    ) {
        if (!hasCameraPermission) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.QrCodeScanner,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(52.dp)
                )
                Text(
                    text = "Camera permission needed",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Allow camera access to scan a UChat profile QR code and message instantly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Allow Camera")
                }
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        try {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val reader = MultiFormatReader().apply {
                                setHints(
                                    mapOf(
                                        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                                        DecodeHintType.TRY_HARDER to true
                                    )
                                )
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                            analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                                decodeProfileQrFromImageProxy(imageProxy, reader)?.let { rawText ->
                                    val handle = UChatDeepLinks.extractProfileUsername(rawText, allowBareHandle = true)
                                    if (handle != null) {
                                        if (detectedOnce.compareAndSet(false, true)) {
                                            previewView.post { onUsernameScanned(handle) }
                                        }
                                    } else {
                                        previewView.post {
                                            invalidHint = "Not a UChat profile QR — scan a UChat user's QR code"
                                        }
                                    }
                                }
                            }
                            cameraProvider.unbindAll()
                            boundProvider = cameraProvider
                            boundCamera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                        } catch (e: Exception) {
                            Log.w("ProfileQrScanner", "Unable to start QR scanner: ${e.message}")
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                }
            )

            // Reticle overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frameSize = size.minDimension * 0.68f
                val left = (size.width - frameSize) / 2f
                val top = (size.height - frameSize) / 2f
                val cornerLen = 34.dp.toPx()
                val strokeW = 4.dp.toPx()

                val scrim = Color.Black.copy(alpha = 0.56f)
                drawRect(scrim, Offset.Zero, Size(size.width, top))
                drawRect(scrim, Offset(0f, top + frameSize), Size(size.width, size.height - top - frameSize))
                drawRect(scrim, Offset(0f, top), Size(left, frameSize))
                drawRect(scrim, Offset(left + frameSize, top), Size(size.width - left - frameSize, frameSize))

                drawRoundRect(
                    color = Color.White.copy(alpha = 0.25f),
                    topLeft = Offset(left, top),
                    size = Size(frameSize, frameSize),
                    cornerRadius = CornerRadius(18.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )

                val r = left + frameSize
                val b = top + frameSize
                drawLine(primaryColor, Offset(left, top + cornerLen), Offset(left, top), strokeW, StrokeCap.Round)
                drawLine(primaryColor, Offset(left, top), Offset(left + cornerLen, top), strokeW, StrokeCap.Round)
                drawLine(primaryColor, Offset(r - cornerLen, top), Offset(r, top), strokeW, StrokeCap.Round)
                drawLine(primaryColor, Offset(r, top), Offset(r, top + cornerLen), strokeW, StrokeCap.Round)
                drawLine(primaryColor, Offset(left, b - cornerLen), Offset(left, b), strokeW, StrokeCap.Round)
                drawLine(primaryColor, Offset(left, b), Offset(left + cornerLen, b), strokeW, StrokeCap.Round)
                drawLine(primaryColor, Offset(r - cornerLen, b), Offset(r, b), strokeW, StrokeCap.Round)
                drawLine(primaryColor, Offset(r, b), Offset(r, b - cornerLen), strokeW, StrokeCap.Round)

                val laserY = top + 14.dp.toPx() + (frameSize - 28.dp.toPx()) * laserProgress
                drawLine(
                    color = primaryColor.copy(alpha = 0.85f),
                    start = Offset(left + 12.dp.toPx(), laserY),
                    end = Offset(r - 12.dp.toPx(), laserY),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Top Liquid Glass Scanner Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .safeStatusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            QrLiquidGlassCircleButton(
                icon = Icons.Filled.Close,
                contentDescription = "Close scanner",
                onClick = onDismiss,
                sizeDp = 44.dp,
                testTag = "profile_qr_scanner_close"
            )
            Text(
                text = "Scan UChat Profile QR",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            QrLiquidGlassCircleButton(
                icon = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                contentDescription = "Toggle flashlight",
                onClick = {
                    torchEnabled = !torchEnabled
                    boundCamera?.cameraControl?.enableTorch(torchEnabled)
                },
                sizeDp = 44.dp,
                testTag = "profile_qr_scanner_torch"
            )
        }

        // Bottom hint pill
        Surface(
            color = Color.Black.copy(alpha = 0.72f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeNavigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Text(
                text = invalidHint ?: "Point your camera at any UChat user's QR code to message them instantly",
                style = MaterialTheme.typography.bodySmall,
                color = if (invalidHint != null) MaterialTheme.colorScheme.error else Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

private fun decodeProfileQrFromImageProxy(
    imageProxy: ImageProxy,
    reader: MultiFormatReader
): String? {
    return try {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val data = ByteArray(buffer.remaining())
        buffer.get(data)
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride

        val yBytes = if (rowStride == width) {
            data
        } else {
            ByteArray(width * height).also { out ->
                for (row in 0 until height) {
                    val srcOffset = row * rowStride
                    if (srcOffset + width <= data.size) {
                        System.arraycopy(data, srcOffset, out, row * width, width)
                    }
                }
            }
        }
        val source = PlanarYUVLuminanceSource(
            yBytes,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(bitmap).text
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
        imageProxy.close()
    }
}
