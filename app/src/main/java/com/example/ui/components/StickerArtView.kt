package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SpaceGroteskFontFamily

/**
 * Renders any ChatSticker — either a bundled transparent WebP image sticker or a
 * glossy die-cut vector art sticker — seamlessly on a 100% transparent background
 * just like WhatsApp and Telegram stickers.
 */
@Composable
fun StickerArtwork(
    sticker: ChatSticker,
    modifier: Modifier = Modifier,
    burstSignal: Int = 0
) {
    when (sticker) {
        is ChatSticker.ImageSticker -> {
            Image(
                painter = painterResource(id = sticker.drawableRes),
                contentDescription = sticker.label,
                contentScale = ContentScale.Fit,
                modifier = modifier
            )
        }
        is ChatSticker.DieCutArtSticker -> {
            DieCutVectorSticker(sticker = sticker, modifier = modifier)
        }
        is ChatSticker.AnimatedTurtleSticker -> {
            AnimatedTurtleStickerView(
                variant = sticker.variant,
                label = sticker.label,
                modifier = modifier
            )
        }
        is ChatSticker.AnimatedPineappleSticker -> {
            AnimatedPineappleStickerView(
                variant = sticker.variant,
                label = sticker.label,
                burstSignal = burstSignal,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun DieCutVectorSticker(
    sticker: ChatSticker.DieCutArtSticker,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        val minDimDp = minOf(maxWidth, maxHeight).value.coerceAtLeast(48f)
        val scale = minDimDp / 160f

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .rotate(sticker.tiltDegrees)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val outlineStroke = (w * 0.085f).coerceIn(4f, 16f)
                val shadowOffset = (w * 0.025f).coerceIn(1.5f, 5f)
                val gradient = Brush.linearGradient(
                    colors = listOf(sticker.startColor, sticker.endColor),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )

                when (sticker.shapeStyle) {
                    StickerShapeStyle.SPEECH_BUBBLE -> {
                        val pad = w * 0.08f
                        val bubbleH = h * 0.68f
                        val bubbleTop = h * 0.14f
                        val corner = w * 0.22f
                        val tailPath = Path().apply {
                            moveTo(w * 0.26f, bubbleTop + bubbleH - 4f)
                            lineTo(w * 0.16f, h * 0.92f)
                            lineTo(w * 0.44f, bubbleTop + bubbleH - 4f)
                            close()
                        }
                        // Drop shadow
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.20f),
                            topLeft = Offset(pad, bubbleTop + shadowOffset),
                            size = Size(w - pad * 2f, bubbleH),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                        // White die-cut sticker outline
                        drawPath(
                            path = tailPath,
                            color = Color.White,
                            style = Stroke(width = outlineStroke * 1.4f, join = StrokeJoin.Round)
                        )
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(pad - outlineStroke * 0.55f, bubbleTop - outlineStroke * 0.55f),
                            size = Size(w - pad * 2f + outlineStroke * 1.1f, bubbleH + outlineStroke * 1.1f),
                            cornerRadius = CornerRadius(corner + outlineStroke * 0.4f, corner + outlineStroke * 0.4f)
                        )
                        // Glossy gradient body
                        drawPath(path = tailPath, brush = gradient)
                        drawRoundRect(
                            brush = gradient,
                            topLeft = Offset(pad, bubbleTop),
                            size = Size(w - pad * 2f, bubbleH),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                        // Subtle top gloss highlight
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.22f),
                            topLeft = Offset(pad + w * 0.08f, bubbleTop + h * 0.04f),
                            size = Size(w - pad * 2f - w * 0.16f, bubbleH * 0.26f),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                    }

                    StickerShapeStyle.STARBURST_TAG -> {
                        val padX = w * 0.07f
                        val padY = h * 0.14f
                        val bodyW = w - padX * 2f
                        val bodyH = h - padY * 2f
                        val corner = w * 0.24f

                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.20f),
                            topLeft = Offset(padX, padY + shadowOffset),
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                        // White die-cut sticker outline
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(padX - outlineStroke * 0.55f, padY - outlineStroke * 0.55f),
                            size = Size(bodyW + outlineStroke * 1.1f, bodyH + outlineStroke * 1.1f),
                            cornerRadius = CornerRadius(corner + outlineStroke * 0.4f, corner + outlineStroke * 0.4f)
                        )
                        drawRoundRect(
                            brush = gradient,
                            topLeft = Offset(padX, padY),
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                        // Comic inner dashed/solid highlight ring
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.28f),
                            topLeft = Offset(padX + w * 0.045f, padY + h * 0.045f),
                            size = Size(bodyW - w * 0.09f, bodyH - h * 0.09f),
                            cornerRadius = CornerRadius(corner * 0.8f, corner * 0.8f),
                            style = Stroke(width = (w * 0.018f).coerceAtLeast(1.5f))
                        )
                    }

                    StickerShapeStyle.MOOD_CLOUD -> {
                        val cx = w / 2f
                        val cy = h / 2f
                        val rMain = w * 0.36f
                        val lobes = listOf(
                            Offset(cx, cy) to rMain,
                            Offset(cx - w * 0.20f, cy + h * 0.04f) to w * 0.24f,
                            Offset(cx + w * 0.20f, cy + h * 0.04f) to w * 0.24f,
                            Offset(cx - w * 0.12f, cy - h * 0.13f) to w * 0.23f,
                            Offset(cx + w * 0.13f, cy - h * 0.12f) to w * 0.22f
                        )
                        // Shadow
                        lobes.forEach { (center, rad) ->
                            drawCircle(
                                color = Color.Black.copy(alpha = 0.16f),
                                radius = rad + outlineStroke * 0.55f,
                                center = Offset(center.x, center.y + shadowOffset)
                            )
                        }
                        // White die-cut outline
                        lobes.forEach { (center, rad) ->
                            drawCircle(
                                color = Color.White,
                                radius = rad + outlineStroke * 0.55f,
                                center = center
                            )
                        }
                        // Colored cloud fill
                        lobes.forEach { (center, rad) ->
                            drawCircle(
                                brush = gradient,
                                radius = rad,
                                center = center
                            )
                        }
                    }

                    StickerShapeStyle.LOVE_HEART_PILL -> {
                        val padX = w * 0.08f
                        val padY = h * 0.15f
                        val bodyW = w - padX * 2f
                        val bodyH = h - padY * 2f
                        val corner = w * 0.32f

                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.18f),
                            topLeft = Offset(padX, padY + shadowOffset),
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(padX - outlineStroke * 0.55f, padY - outlineStroke * 0.55f),
                            size = Size(bodyW + outlineStroke * 1.1f, bodyH + outlineStroke * 1.1f),
                            cornerRadius = CornerRadius(corner + outlineStroke * 0.4f, corner + outlineStroke * 0.4f)
                        )
                        drawRoundRect(
                            brush = gradient,
                            topLeft = Offset(padX, padY),
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.24f),
                            topLeft = Offset(padX + w * 0.08f, padY + h * 0.05f),
                            size = Size(bodyW - w * 0.16f, bodyH * 0.24f),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                    }
                }
            }

            // Floating mini accent badge (top-right corner like die-cut stickers)
            Text(
                text = sticker.accentEmoji,
                fontSize = (22f * scale).coerceIn(11f, 26f).sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-6 * scale).dp, y = (4 * scale).dp)
            )

            // Main Hero Emoji + Bold Playful Sticker Typography
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = (14 * scale).dp)
            ) {
                Text(
                    text = sticker.heroEmoji,
                    fontSize = (42f * scale).coerceIn(19f, 48f).sp
                )
                val mainFontSize = when {
                    sticker.headline.length >= 8 -> (19f * scale).coerceIn(9.5f, 22f)
                    sticker.subline != null -> (20f * scale).coerceIn(10f, 24f)
                    else -> (23f * scale).coerceIn(11f, 26f)
                }
                Text(
                    text = sticker.headline,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = mainFontSize.sp,
                    lineHeight = (mainFontSize * 1.05f).sp,
                    color = sticker.textColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                if (!sticker.subline.isNullOrBlank()) {
                    Text(
                        text = sticker.subline,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = mainFontSize.sp,
                        lineHeight = (mainFontSize * 1.05f).sp,
                        color = sticker.textColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
