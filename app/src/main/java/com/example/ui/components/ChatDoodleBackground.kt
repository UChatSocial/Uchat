package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.ui.theme.LocalUChatColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class DoodlePatternStyle {
    CLASSIC,
    NONE
}

data class ChatWallpaperPreset(
    val id: String,
    val name: String,
    val lightGradient: List<Color>,
    val darkGradient: List<Color>,
    val strokeAccentLight: Color,
    val strokeAccentDark: Color,
    val patternStyle: DoodlePatternStyle,
    val isLive: Boolean = false,
    val badgeLabel: String? = null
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
        id = "doodle_glass_noir",
        name = "Glass Noir",
        lightGradient = listOf(Color(0xFFF5F5F7), Color(0xFFECECEF)),
        darkGradient = listOf(Color(0xFF000000), Color(0xFF000000)),
        strokeAccentLight = Color(0xFFB5B5BC),
        strokeAccentDark = Color(0xFF3F3F46),
        patternStyle = DoodlePatternStyle.CLASSIC
    ),
    ChatWallpaperPreset(
        id = "live_earth",
        name = "Earth",
        lightGradient = listOf(Color(0xFF020617), Color(0xFF0B2545)),
        darkGradient = listOf(Color(0xFF000000), Color(0xFF020817)),
        strokeAccentLight = Color(0xFF38BDF8),
        strokeAccentDark = Color(0xFF38BDF8),
        patternStyle = DoodlePatternStyle.NONE,
        isLive = true,
        badgeLabel = "GYRO"
    ),
    ChatWallpaperPreset(
        id = "live_shark",
        name = "Shark Ocean",
        lightGradient = listOf(Color(0xFF0E7490), Color(0xFF082F49)),
        darkGradient = listOf(Color(0xFF04263B), Color(0xFF000810)),
        strokeAccentLight = Color(0xFF7DD3FC),
        strokeAccentDark = Color(0xFF38BDF8),
        patternStyle = DoodlePatternStyle.NONE,
        isLive = true,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "live_aurora",
        name = "Aurora Live",
        lightGradient = listOf(Color(0xFF0F172A), Color(0xFF0E7490)),
        darkGradient = listOf(Color(0xFF020817), Color(0xFF06283D)),
        strokeAccentLight = Color(0xFF2DD4BF),
        strokeAccentDark = Color(0xFF10B981),
        patternStyle = DoodlePatternStyle.NONE,
        isLive = true,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "live_stars",
        name = "Cosmic Live",
        lightGradient = listOf(Color(0xFF1E1B4B), Color(0xFF0F172A)),
        darkGradient = listOf(Color(0xFF050211), Color(0xFF12082E)),
        strokeAccentLight = Color(0xFFA78BFA),
        strokeAccentDark = Color(0xFF818CF8),
        patternStyle = DoodlePatternStyle.NONE,
        isLive = true,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "live_neon_grid",
        name = "Cyber Grid",
        lightGradient = listOf(Color(0xFF1E1B4B), Color(0xFF4C1D95)),
        darkGradient = listOf(Color(0xFF0A0218), Color(0xFF1A0633)),
        strokeAccentLight = Color(0xFFEC4899),
        strokeAccentDark = Color(0xFF22D3EE),
        patternStyle = DoodlePatternStyle.NONE,
        isLive = true,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "live_rain",
        name = "Night Rain",
        lightGradient = listOf(Color(0xFF1E293B), Color(0xFF0F172A)),
        darkGradient = listOf(Color(0xFF0A101B), Color(0xFF060A12)),
        strokeAccentLight = Color(0xFF93C5FD),
        strokeAccentDark = Color(0xFF60A5FA),
        patternStyle = DoodlePatternStyle.NONE,
        isLive = true,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "doodle_mint",
        name = "Emerald",
        lightGradient = listOf(Color(0xFFD5F5E3), Color(0xFFB8EBD0), Color(0xFFE1F8DC)),
        darkGradient = listOf(Color(0xFF071D15), Color(0xFF0D2E22), Color(0xFF061611)),
        strokeAccentLight = Color(0xFF147A53),
        strokeAccentDark = Color(0xFF4CE0A8),
        patternStyle = DoodlePatternStyle.CLASSIC
    ),
    ChatWallpaperPreset(
        id = "doodle_ocean",
        name = "Ocean",
        lightGradient = listOf(Color(0xFFD4EEFF), Color(0xFFC2E2FC), Color(0xFFE0F4FF)),
        darkGradient = listOf(Color(0xFF07182B), Color(0xFF0D2845), Color(0xFF081424)),
        strokeAccentLight = Color(0xFF0E6BA8),
        strokeAccentDark = Color(0xFF6BC8FF),
        patternStyle = DoodlePatternStyle.CLASSIC
    ),
    ChatWallpaperPreset(
        id = "doodle_violet",
        name = "Cosmic",
        lightGradient = listOf(Color(0xFFEDE4FF), Color(0xFFDFD1FF), Color(0xFFF3EBFF)),
        darkGradient = listOf(Color(0xFF150C2B), Color(0xFF211342), Color(0xFF100920)),
        strokeAccentLight = Color(0xFF6B3FD9),
        strokeAccentDark = Color(0xFFB794FF),
        patternStyle = DoodlePatternStyle.CLASSIC
    ),
    ChatWallpaperPreset(
        id = "doodle_sunset",
        name = "Sunset",
        lightGradient = listOf(Color(0xFFFFE5D4), Color(0xFFFFD3C4), Color(0xFFFFECD6)),
        darkGradient = listOf(Color(0xFF2B120C), Color(0xFF3B1A14), Color(0xFF1D0C0A)),
        strokeAccentLight = Color(0xFFD1542C),
        strokeAccentDark = Color(0xFFFF9E75),
        patternStyle = DoodlePatternStyle.CLASSIC
    ),
    ChatWallpaperPreset(
        id = "doodle_rose",
        name = "Rose",
        lightGradient = listOf(Color(0xFFFFE2EC), Color(0xFFFCD2E4), Color(0xFFFFECF4)),
        darkGradient = listOf(Color(0xFF290E1D), Color(0xFF3B142B), Color(0xFF1B0914)),
        strokeAccentLight = Color(0xFFC93B72),
        strokeAccentDark = Color(0xFFFF8AB7),
        patternStyle = DoodlePatternStyle.CLASSIC
    ),
    ChatWallpaperPreset(
        id = "doodle_gold",
        name = "Golden",
        lightGradient = listOf(Color(0xFFFFF3CC), Color(0xFFFCE6A6), Color(0xFFFFF8DF)),
        darkGradient = listOf(Color(0xFF241B08), Color(0xFF33270C), Color(0xFF181205)),
        strokeAccentLight = Color(0xFFB07B10),
        strokeAccentDark = Color(0xFFFFD566),
        patternStyle = DoodlePatternStyle.CLASSIC
    ),
    ChatWallpaperPreset(
        id = "doodle_midnight",
        name = "Midnight",
        lightGradient = listOf(Color(0xFFDCE4F5), Color(0xFFC7D5F0), Color(0xFFE6ECFA)),
        darkGradient = listOf(Color(0xFF060B18), Color(0xFF111C38), Color(0xFF040812)),
        strokeAccentLight = Color(0xFF314D8C),
        strokeAccentDark = Color(0xFF8CB4FF),
        patternStyle = DoodlePatternStyle.CLASSIC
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

private fun decodeSampledWallpaper(path: String, maxDim: Int = 1280): Bitmap? {
    return runCatching {
        val f = File(path)
        if (!f.exists() || f.length() == 0L) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
        )
    }.getOrNull()
}

/**
 * Renders static doodle, animated live (Shark Ocean, Gyroscope Half-Earth, Aurora, Cosmic,
 * Cyber Grid, Night Rain), or locally stored device-uploaded chat wallpapers with smooth
 * brightness control.
 */
@Composable
fun ChatDoodleBackground(
    modifier: Modifier = Modifier,
    wallpaperStyle: String = "doodle",
    patternAlpha: Float? = null,
    canvasColor: Color? = null,
    customWallpaperPath: String? = null,
    brightness: Float = 1.0f
) {
    val extended = LocalUChatColors.current
    val isDark = extended.isDarkTheme
    val clampedBrightness = brightness.coerceIn(0.2f, 1.0f)

    val isCustom = wallpaperStyle == "custom" && !customWallpaperPath.isNullOrBlank()
    val customBitmap by produceState<Bitmap?>(initialValue = null, isCustom, customWallpaperPath) {
        value = if (isCustom && customWallpaperPath != null) {
            withContext(Dispatchers.IO) { decodeSampledWallpaper(customWallpaperPath) }
        } else {
            null
        }
    }

    val preset = remember(wallpaperStyle) { wallpaperPresetForId(wallpaperStyle) }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            customBitmap != null -> {
                Image(
                    bitmap = customBitmap!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            preset.isLive -> {
                LiveChatWallpaper(
                    wallpaperId = preset.id,
                    isDark = isDark,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                val gradientColors = if (isDark) preset.darkGradient else preset.lightGradient
                val bgBrush = remember(gradientColors, canvasColor) {
                    if (canvasColor != null && preset.id == "doodle") {
                        Brush.verticalGradient(listOf(canvasColor, canvasColor))
                    } else {
                        Brush.linearGradient(colors = gradientColors)
                    }
                }
                val resolvedAlpha = patternAlpha ?: if (preset.id == "doodle_glass_noir" && isDark) {
                    0.55f
                } else if (isDark) {
                    0.16f
                } else {
                    0.14f
                }
                val strokeColor = if (isDark) {
                    lerp(preset.strokeAccentDark, MaterialTheme.colorScheme.primary, if (preset.id == "doodle_glass_noir") 0f else 0.2f)
                } else {
                    lerp(preset.strokeAccentLight, MaterialTheme.colorScheme.primary, if (preset.id == "doodle_glass_noir") 0f else 0.18f)
                }
                val colorFilter = remember(strokeColor, resolvedAlpha) {
                    val r = strokeColor.red * 255f
                    val g = strokeColor.green * 255f
                    val b = strokeColor.blue * 255f
                    val lumScale = resolvedAlpha / 3f
                    ColorFilter.colorMatrix(
                        ColorMatrix(
                            floatArrayOf(
                                0f, 0f, 0f, 0f, r,
                                0f, 0f, 0f, 0f, g,
                                0f, 0f, 0f, 0f, b,
                                lumScale, lumScale, lumScale, 0f, 0f
                            )
                        )
                    )
                }
                Box(
                    modifier = Modifier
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
                    }
                }
            }
        }

        // Brightness adjustment scrim (1.0f = full brightness, 0.2f = deep dim for high message contrast)
        if (clampedBrightness < 0.999f) {
            val dimAlpha = (1f - clampedBrightness).coerceIn(0f, 0.85f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimAlpha))
            )
        }
    }
}
