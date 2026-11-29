package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalUChatColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class DoodlePatternStyle {
    CLASSIC,
    STARS,
    HEARTS,
    BUBBLES,
    GEOMETRIC,
    WAVES,
    NONE
}

data class ChatWallpaperPreset(
    val id: String,
    val name: String,
    val lightGradient: List<Color>,
    val darkGradient: List<Color>,
    val strokeAccentLight: Color,
    val strokeAccentDark: Color,
    val patternStyle: DoodlePatternStyle
)

val UChatWallpaperPresets = listOf(
    ChatWallpaperPreset(
        id = "doodle",
        name = "Classic",
        lightGradient = listOf(Color(0xFFEFECE6), Color(0xFFE5ECE7), Color(0xFFECEAE2)),
        darkGradient = listOf(Color(0xFF070B0E), Color(0xFF0B1418), Color(0xFF070B0E)),
        strokeAccentLight = Color(0xFF3E6B5C),
        strokeAccentDark = Color(0xFF8CDAC1),
        patternStyle = DoodlePatternStyle.CLASSIC
    ),
    ChatWallpaperPreset(
        id = "doodle_mint",
        name = "Emerald",
        lightGradient = listOf(Color(0xFFD5F5E3), Color(0xFFB8EBD0), Color(0xFFE1F8DC)),
        darkGradient = listOf(Color(0xFF071D15), Color(0xFF0D2E22), Color(0xFF061611)),
        strokeAccentLight = Color(0xFF147A53),
        strokeAccentDark = Color(0xFF4CE0A8),
        patternStyle = DoodlePatternStyle.BUBBLES
    ),
    ChatWallpaperPreset(
        id = "doodle_ocean",
        name = "Ocean",
        lightGradient = listOf(Color(0xFFD4EEFF), Color(0xFFC2E2FC), Color(0xFFE0F4FF)),
        darkGradient = listOf(Color(0xFF07182B), Color(0xFF0D2845), Color(0xFF081424)),
        strokeAccentLight = Color(0xFF0E6BA8),
        strokeAccentDark = Color(0xFF6BC8FF),
        patternStyle = DoodlePatternStyle.WAVES
    ),
    ChatWallpaperPreset(
        id = "doodle_violet",
        name = "Cosmic",
        lightGradient = listOf(Color(0xFFEDE4FF), Color(0xFFDFD1FF), Color(0xFFF3EBFF)),
        darkGradient = listOf(Color(0xFF150C2B), Color(0xFF211342), Color(0xFF100920)),
        strokeAccentLight = Color(0xFF6B3FD9),
        strokeAccentDark = Color(0xFFB794FF),
        patternStyle = DoodlePatternStyle.STARS
    ),
    ChatWallpaperPreset(
        id = "doodle_sunset",
        name = "Sunset",
        lightGradient = listOf(Color(0xFFFFE5D4), Color(0xFFFFD3C4), Color(0xFFFFECD6)),
        darkGradient = listOf(Color(0xFF2B120C), Color(0xFF3B1A14), Color(0xFF1D0C0A)),
        strokeAccentLight = Color(0xFFD1542C),
        strokeAccentDark = Color(0xFFFF9E75),
        patternStyle = DoodlePatternStyle.BUBBLES
    ),
    ChatWallpaperPreset(
        id = "doodle_rose",
        name = "Rose",
        lightGradient = listOf(Color(0xFFFFE2EC), Color(0xFFFCD2E4), Color(0xFFFFECF4)),
        darkGradient = listOf(Color(0xFF290E1D), Color(0xFF3B142B), Color(0xFF1B0914)),
        strokeAccentLight = Color(0xFFC93B72),
        strokeAccentDark = Color(0xFFFF8AB7),
        patternStyle = DoodlePatternStyle.HEARTS
    ),
    ChatWallpaperPreset(
        id = "doodle_gold",
        name = "Golden",
        lightGradient = listOf(Color(0xFFFFF3CC), Color(0xFFFCE6A6), Color(0xFFFFF8DF)),
        darkGradient = listOf(Color(0xFF241B08), Color(0xFF33270C), Color(0xFF181205)),
        strokeAccentLight = Color(0xFFB07B10),
        strokeAccentDark = Color(0xFFFFD566),
        patternStyle = DoodlePatternStyle.GEOMETRIC
    ),
    ChatWallpaperPreset(
        id = "doodle_midnight",
        name = "Midnight",
        lightGradient = listOf(Color(0xFFDCE4F5), Color(0xFFC7D5F0), Color(0xFFE6ECFA)),
        darkGradient = listOf(Color(0xFF060B18), Color(0xFF111C38), Color(0xFF040812)),
        strokeAccentLight = Color(0xFF314D8C),
        strokeAccentDark = Color(0xFF8CB4FF),
        patternStyle = DoodlePatternStyle.STARS
    ),
    ChatWallpaperPreset(
        id = "doodle_aurora",
        name = "Aurora",
        lightGradient = listOf(Color(0xFFD4F5F0), Color(0xFFE3DBFF), Color(0xFFD9F3FF)),
        darkGradient = listOf(Color(0xFF071D24), Color(0xFF1C1338), Color(0xFF08222B)),
        strokeAccentLight = Color(0xFF1E7E8C),
        strokeAccentDark = Color(0xFF66F0E6),
        patternStyle = DoodlePatternStyle.GEOMETRIC
    ),
    ChatWallpaperPreset(
        id = "obsidian",
        name = "Clean",
        lightGradient = listOf(Color(0xFFF3F5F8), Color(0xFFECEFF4)),
        darkGradient = listOf(Color(0xFF06080B), Color(0xFF0A0D12)),
        strokeAccentLight = Color.Transparent,
        strokeAccentDark = Color.Transparent,
        patternStyle = DoodlePatternStyle.NONE
    )
)

fun wallpaperPresetForId(id: String?): ChatWallpaperPreset =
    UChatWallpaperPresets.firstOrNull { it.id.equals(id, ignoreCase = true) }
        ?: UChatWallpaperPresets.first()

/**
 * Renders Telegram-inspired multi-color gradient + doodle chat wallpapers seamlessly across
 * Light Mode and Dark Mode. Uses both the clean logo-free monoline doodle asset and custom
 * vector pattern overlays (stars, hearts, bubbles, geometric diamonds, waves).
 */
@Composable
fun ChatDoodleBackground(
    modifier: Modifier = Modifier,
    wallpaperStyle: String = "doodle",
    patternAlpha: Float? = null,
    canvasColor: Color? = null
) {
    val extended = LocalUChatColors.current
    val isDark = extended.isDarkTheme
    val preset = remember(wallpaperStyle) { wallpaperPresetForId(wallpaperStyle) }

    val gradientColors = if (isDark) preset.darkGradient else preset.lightGradient
    val bgBrush = remember(gradientColors, canvasColor) {
        if (canvasColor != null && preset.id == "doodle") {
            Brush.verticalGradient(listOf(canvasColor, canvasColor))
        } else {
            Brush.linearGradient(colors = gradientColors)
        }
    }

    val resolvedAlpha = patternAlpha ?: if (isDark) 0.16f else 0.14f
    val strokeColor = if (isDark) {
        lerp(preset.strokeAccentDark, MaterialTheme.colorScheme.primary, 0.2f)
    } else {
        lerp(preset.strokeAccentLight, MaterialTheme.colorScheme.primary, 0.18f)
    }

    val colorFilter = remember(strokeColor, resolvedAlpha) {
        val r = strokeColor.red * 255f
        val g = strokeColor.green * 255f
        val b = strokeColor.blue * 255f
        val lumScale = resolvedAlpha / 3f
        val matrix = ColorMatrix(
            floatArrayOf(
                0f, 0f, 0f, 0f, r,
                0f, 0f, 0f, 0f, g,
                0f, 0f, 0f, 0f, b,
                lumScale, lumScale, lumScale, 0f, 0f
            )
        )
        ColorFilter.colorMatrix(matrix)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        if (preset.patternStyle != DoodlePatternStyle.NONE) {
            Image(
                painter = painterResource(id = R.drawable.img_chat_wallpaper_doodle_v2),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
            if (preset.patternStyle != DoodlePatternStyle.CLASSIC) {
                CustomVectorDoodleOverlay(
                    style = preset.patternStyle,
                    tint = strokeColor.copy(alpha = if (isDark) 0.16f else 0.15f),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun CustomVectorDoodleOverlay(
    style: DoodlePatternStyle,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val step = 92.dp.toPx()
        val stroke = Stroke(width = 1.4.dp.toPx())
        val cols = (size.width / step).toInt() + 2
        val rows = (size.height / step).toInt() + 2

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val offsetX = if (r % 2 == 0) 0f else step * 0.5f
                val cx = c * step + offsetX
                val cy = r * step
                val seed = (r * 31 + c * 17) % 5

                when (style) {
                    DoodlePatternStyle.STARS -> {
                        val radius = (7 + seed * 1.8f).dp.toPx()
                        drawSparkleStar(Offset(cx, cy), radius, tint)
                        if (seed % 2 == 0) {
                            drawCircle(
                                color = tint.copy(alpha = tint.alpha * 0.7f),
                                radius = 2.dp.toPx(),
                                center = Offset(cx + step * 0.28f, cy + step * 0.34f)
                            )
                        }
                    }
                    DoodlePatternStyle.HEARTS -> {
                        val s = (7 + seed * 1.5f).dp.toPx()
                        drawMiniHeart(Offset(cx, cy), s, tint, stroke)
                    }
                    DoodlePatternStyle.BUBBLES -> {
                        val rad = (8 + seed * 3.5f).dp.toPx()
                        drawCircle(
                            color = tint,
                            radius = rad,
                            center = Offset(cx, cy),
                            style = stroke
                        )
                        drawCircle(
                            color = tint.copy(alpha = tint.alpha * 0.55f),
                            radius = rad * 0.28f,
                            center = Offset(cx - rad * 0.3f, cy - rad * 0.3f)
                        )
                    }
                    DoodlePatternStyle.GEOMETRIC -> {
                        val d = (9 + seed * 2f).dp.toPx()
                        val path = Path().apply {
                            moveTo(cx, cy - d)
                            lineTo(cx + d, cy)
                            lineTo(cx, cy + d)
                            lineTo(cx - d, cy)
                            close()
                        }
                        drawPath(path = path, color = tint, style = stroke)
                    }
                    DoodlePatternStyle.WAVES -> {
                        val w = 22.dp.toPx()
                        val h = 6.dp.toPx()
                        val path = Path().apply {
                            moveTo(cx - w, cy)
                            quadraticTo(cx - w * 0.5f, cy - h, cx, cy)
                            quadraticTo(cx + w * 0.5f, cy + h, cx + w, cy)
                        }
                        drawPath(path = path, color = tint, style = stroke)
                    }
                    else -> Unit
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSparkleStar(
    center: Offset,
    radius: Float,
    color: Color
) {
    val path = Path()
    val points = 4
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) radius else radius * 0.32f
        val angle = (i * PI / points) - PI / 2.0
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiniHeart(
    center: Offset,
    size: Float,
    color: Color,
    stroke: Stroke
) {
    val path = Path().apply {
        moveTo(center.x, center.y + size * 0.7f)
        cubicTo(
            center.x - size * 1.1f, center.y,
            center.x - size * 0.6f, center.y - size * 0.9f,
            center.x, center.y - size * 0.25f
        )
        cubicTo(
            center.x + size * 0.6f, center.y - size * 0.9f,
            center.x + size * 1.1f, center.y,
            center.x, center.y + size * 0.7f
        )
        close()
    }
    drawPath(path = path, color = color, style = stroke)
}
