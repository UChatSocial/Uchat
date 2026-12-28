package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ui.theme.LocalUChatColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class DoodlePatternStyle {
    CLASSIC,
    NONE
}

enum class WallpaperSection {
    DEFAULT,
    LIVE,
    STATIC
}

data class ChatWallpaperPreset(
    val id: String,
    val name: String,
    val lightGradient: List<Color>,
    val darkGradient: List<Color>,
    val strokeAccentLight: Color,
    val strokeAccentDark: Color,
    val patternStyle: DoodlePatternStyle,
    val section: WallpaperSection = WallpaperSection.DEFAULT,
    val isLive: Boolean = false,
    @DrawableRes val staticDrawableRes: Int? = null,
    @DrawableRes val previewThumbRes: Int? = null,
    val badgeLabel: String? = null
)

val UChatWallpaperPresets = listOf(
    // ===== 1. UChat Default =====
    ChatWallpaperPreset(
        id = "doodle",
        name = "Classic",
        lightGradient = listOf(Color(0xFFEFECE6), Color(0xFFE5ECE7), Color(0xFFECEAE2)),
        darkGradient = listOf(Color(0xFF070B0E), Color(0xFF0B1418), Color(0xFF070B0E)),
        strokeAccentLight = Color(0xFF3E6B5C),
        strokeAccentDark = Color(0xFF8CDAC1),
        patternStyle = DoodlePatternStyle.CLASSIC,
        section = WallpaperSection.DEFAULT
    ),
    ChatWallpaperPreset(
        id = "doodle_glass_noir",
        name = "Glass Noir",
        lightGradient = listOf(Color(0xFFF5F5F7), Color(0xFFECECEF)),
        darkGradient = listOf(Color(0xFF000000), Color(0xFF000000)),
        strokeAccentLight = Color(0xFFB5B5BC),
        strokeAccentDark = Color(0xFF3F3F46),
        patternStyle = DoodlePatternStyle.CLASSIC,
        section = WallpaperSection.DEFAULT
    ),
    ChatWallpaperPreset(
        id = "doodle_mint",
        name = "Emerald",
        lightGradient = listOf(Color(0xFFD5F5E3), Color(0xFFB8EBD0), Color(0xFFE1F8DC)),
        darkGradient = listOf(Color(0xFF071D15), Color(0xFF0D2E22), Color(0xFF061611)),
        strokeAccentLight = Color(0xFF147A53),
        strokeAccentDark = Color(0xFF4CE0A8),
        patternStyle = DoodlePatternStyle.CLASSIC,
        section = WallpaperSection.DEFAULT
    ),
    ChatWallpaperPreset(
        id = "doodle_ocean",
        name = "Ocean",
        lightGradient = listOf(Color(0xFFD4EEFF), Color(0xFFC2E2FC), Color(0xFFE0F4FF)),
        darkGradient = listOf(Color(0xFF07182B), Color(0xFF0D2845), Color(0xFF081424)),
        strokeAccentLight = Color(0xFF0E6BA8),
        strokeAccentDark = Color(0xFF6BC8FF),
        patternStyle = DoodlePatternStyle.CLASSIC,
        section = WallpaperSection.DEFAULT
    ),
    ChatWallpaperPreset(
        id = "doodle_violet",
        name = "Cosmic",
        lightGradient = listOf(Color(0xFFEDE4FF), Color(0xFFDFD1FF), Color(0xFFF3EBFF)),
        darkGradient = listOf(Color(0xFF150C2B), Color(0xFF211342), Color(0xFF100920)),
        strokeAccentLight = Color(0xFF6B3FD9),
        strokeAccentDark = Color(0xFFB794FF),
        patternStyle = DoodlePatternStyle.CLASSIC,
        section = WallpaperSection.DEFAULT
    ),
    ChatWallpaperPreset(
        id = "doodle_sunset",
        name = "Sunset",
        lightGradient = listOf(Color(0xFFFFE5D4), Color(0xFFFFD3C4), Color(0xFFFFECD6)),
        darkGradient = listOf(Color(0xFF2B120C), Color(0xFF3B1A14), Color(0xFF1D0C0A)),
        strokeAccentLight = Color(0xFFD1542C),
        strokeAccentDark = Color(0xFFFF9E75),
        patternStyle = DoodlePatternStyle.CLASSIC,
        section = WallpaperSection.DEFAULT
    ),
    ChatWallpaperPreset(
        id = "doodle_rose",
        name = "Rose",
        lightGradient = listOf(Color(0xFFFFE2EC), Color(0xFFFCD2E4), Color(0xFFFFECF4)),
        darkGradient = listOf(Color(0xFF290E1D), Color(0xFF3B142B), Color(0xFF1B0914)),
        strokeAccentLight = Color(0xFFC93B72),
        strokeAccentDark = Color(0xFFFF8AB7),
        patternStyle = DoodlePatternStyle.CLASSIC,
        section = WallpaperSection.DEFAULT
    ),
    ChatWallpaperPreset(
        id = "doodle_gold",
        name = "Golden",
        lightGradient = listOf(Color(0xFFFFF3CC), Color(0xFFFCE6A6), Color(0xFFFFF8DF)),
        darkGradient = listOf(Color(0xFF241B08), Color(0xFF33270C), Color(0xFF181205)),
        strokeAccentLight = Color(0xFFB07B10),
        strokeAccentDark = Color(0xFFFFD566),
        patternStyle = DoodlePatternStyle.CLASSIC,
        section = WallpaperSection.DEFAULT
    ),
    ChatWallpaperPreset(
        id = "doodle_midnight",
        name = "Midnight",
        lightGradient = listOf(Color(0xFFDCE4F5), Color(0xFFC7D5F0), Color(0xFFE6ECFA)),
        darkGradient = listOf(Color(0xFF060B18), Color(0xFF111C38), Color(0xFF040812)),
        strokeAccentLight = Color(0xFF314D8C),
        strokeAccentDark = Color(0xFF8CB4FF),
        patternStyle = DoodlePatternStyle.CLASSIC,
        section = WallpaperSection.DEFAULT
    ),
    ChatWallpaperPreset(
        id = "obsidian",
        name = "Clean",
        lightGradient = listOf(Color(0xFFF3F5F8), Color(0xFFECEFF4)),
        darkGradient = listOf(Color(0xFF06080B), Color(0xFF0A0D12)),
        strokeAccentLight = Color.Transparent,
        strokeAccentDark = Color.Transparent,
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.DEFAULT
    ),

    // ===== 2. Live Wallpapers (Shark Ocean + 2 Code Live + 3 GIF Live) =====
    ChatWallpaperPreset(
        id = "live_shark",
        name = "Shark Ocean",
        lightGradient = listOf(Color(0xFF0E7490), Color(0xFF082F49)),
        darkGradient = listOf(Color(0xFF04263B), Color(0xFF000810)),
        strokeAccentLight = Color(0xFF7DD3FC),
        strokeAccentDark = Color(0xFF38BDF8),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.LIVE,
        isLive = true,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "live_bubbles",
        name = "Glass Bubbles",
        lightGradient = listOf(Color(0xFF020617), Color(0xFF0A192F)),
        darkGradient = listOf(Color(0xFF000000), Color(0xFF000000)),
        strokeAccentLight = Color(0xFF7DD3FC),
        strokeAccentDark = Color(0xFFBAE6FD),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.LIVE,
        isLive = true,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "live_comets",
        name = "Blue Comets",
        lightGradient = listOf(Color(0xFF020617), Color(0xFF071330)),
        darkGradient = listOf(Color(0xFF000000), Color(0xFF000000)),
        strokeAccentLight = Color(0xFF60A5FA),
        strokeAccentDark = Color(0xFF93C5FD),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.LIVE,
        isLive = true,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "gif_molten_prism",
        name = "Molten Prism",
        lightGradient = listOf(Color(0xFF0A0A0C), Color(0xFF1E0A0A)),
        darkGradient = listOf(Color(0xFF000000), Color(0xFF090305)),
        strokeAccentLight = Color(0xFFF97316),
        strokeAccentDark = Color(0xFFFB923C),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.LIVE,
        isLive = true,
        previewThumbRes = R.drawable.thumb_wp_molten_prism,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "gif_neon_wave",
        name = "Neon Wave",
        lightGradient = listOf(Color(0xFF030D14), Color(0xFF072336)),
        darkGradient = listOf(Color(0xFF010508), Color(0xFF061A28)),
        strokeAccentLight = Color(0xFF22D3EE),
        strokeAccentDark = Color(0xFF38BDF8),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.LIVE,
        isLive = true,
        previewThumbRes = R.drawable.thumb_wp_neon_wave,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "gif_indigo_silk",
        name = "Indigo Silk",
        lightGradient = listOf(Color(0xFF030414), Color(0xFF111842)),
        darkGradient = listOf(Color(0xFF000000), Color(0xFF090C29)),
        strokeAccentLight = Color(0xFF6366F1),
        strokeAccentDark = Color(0xFF818CF8),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.LIVE,
        isLive = true,
        previewThumbRes = R.drawable.thumb_wp_indigo_silk,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "gif_emerald_meteors",
        name = "Emerald Meteors",
        lightGradient = listOf(Color(0xFF02110E), Color(0xFF072B22)),
        darkGradient = listOf(Color(0xFF000806), Color(0xFF041D17)),
        strokeAccentLight = Color(0xFF10B981),
        strokeAccentDark = Color(0xFF34D399),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.LIVE,
        isLive = true,
        previewThumbRes = R.drawable.thumb_wp_emerald_meteors,
        badgeLabel = "LIVE"
    ),
    ChatWallpaperPreset(
        id = "gif_rainy_glass",
        name = "Rainy Glass",
        lightGradient = listOf(Color(0xFF0A0F14), Color(0xFF1B2732)),
        darkGradient = listOf(Color(0xFF05080B), Color(0xFF101820)),
        strokeAccentLight = Color(0xFF94A3B8),
        strokeAccentDark = Color(0xFFCBD5E1),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.LIVE,
        isLive = true,
        previewThumbRes = R.drawable.thumb_wp_rainy_glass,
        badgeLabel = "LIVE"
    ),

    // ===== 3. Static Presets (Light, airy portrait wallpapers) =====
    ChatWallpaperPreset(
        id = "static_morning_mist",
        name = "Morning Mist",
        lightGradient = listOf(Color(0xFFF6F7EE), Color(0xFFE1F0F8)),
        darkGradient = listOf(Color(0xFFEDF2F7), Color(0xFFD8E8F2)),
        strokeAccentLight = Color(0xFF60A5FA),
        strokeAccentDark = Color(0xFF93C5FD),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.STATIC,
        staticDrawableRes = R.drawable.img_wp_light_morning_mist
    ),
    ChatWallpaperPreset(
        id = "static_sage_breeze",
        name = "Sage Breeze",
        lightGradient = listOf(Color(0xFFF7F6EF), Color(0xFFE6EFE8)),
        darkGradient = listOf(Color(0xFFECF2EC), Color(0xFFD9E6DC)),
        strokeAccentLight = Color(0xFF4ADE80),
        strokeAccentDark = Color(0xFF86EFAC),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.STATIC,
        staticDrawableRes = R.drawable.img_wp_light_sage_breeze
    ),
    ChatWallpaperPreset(
        id = "static_peach_clouds",
        name = "Peach Sky",
        lightGradient = listOf(Color(0xFFF2ECF8), Color(0xFFFDE6DA)),
        darkGradient = listOf(Color(0xFFECE6F2), Color(0xFFF6DDD0)),
        strokeAccentLight = Color(0xFFFDBA74),
        strokeAccentDark = Color(0xFFFBCFE8),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.STATIC,
        staticDrawableRes = R.drawable.img_wp_light_peach_clouds
    ),
    ChatWallpaperPreset(
        id = "static_pearl_waves",
        name = "Pearl Waves",
        lightGradient = listOf(Color(0xFFF8FAFC), Color(0xFFE4ECF7)),
        darkGradient = listOf(Color(0xFFEEF2F7), Color(0xFFDDE6F2)),
        strokeAccentLight = Color(0xFF94A3B8),
        strokeAccentDark = Color(0xFFCBD5E1),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.STATIC,
        staticDrawableRes = R.drawable.img_wp_light_pearl_waves
    ),
    ChatWallpaperPreset(
        id = "static_sand_dunes",
        name = "Sunlit Dunes",
        lightGradient = listOf(Color(0xFFFAF6EE), Color(0xFFEEDCC2)),
        darkGradient = listOf(Color(0xFFF2ECE0), Color(0xFFE3CEA9)),
        strokeAccentLight = Color(0xFFD97706),
        strokeAccentDark = Color(0xFFFCD34D),
        patternStyle = DoodlePatternStyle.NONE,
        section = WallpaperSection.STATIC,
        staticDrawableRes = R.drawable.img_wp_light_sand_dunes
    )
)

fun wallpaperPresetForId(id: String?): ChatWallpaperPreset {
    val normalized = id?.trim()?.lowercase().orEmpty()
    UChatWallpaperPresets.firstOrNull { it.id.equals(normalized, ignoreCase = true) }?.let { return it }
    // Gracefully map retired dark static preset IDs to bright light equivalents
    val legacyMapped = when (normalized) {
        "static_aurora_peaks", "static_bioluminescent" -> "static_morning_mist"
        "static_emerald_mist" -> "static_sage_breeze"
        "static_midnight_cherry" -> "static_peach_clouds"
        "static_velvet_nebula", "static_obsidian_prism", "static_cosmic_eclipse" -> "static_pearl_waves"
        "static_amber_dunes" -> "static_sand_dunes"
        else -> null
    }
    if (legacyMapped != null) {
        UChatWallpaperPresets.firstOrNull { it.id == legacyMapped }?.let { return it }
    }
    return UChatWallpaperPresets.first()
}

/**
 * Returns true when the active chat wallpaper surface appears visually dark so the floating
 * composer pill, icons, placeholder, and bottom scrim stay harmonious even in Light Theme.
 */
fun isWallpaperVisuallyDark(
    wallpaperStyle: String?,
    appIsDark: Boolean,
    brightness: Float = 1.0f
): Boolean {
    if (appIsDark) return true
    if (brightness.coerceIn(0.2f, 1.0f) < 0.56f) return true
    if (wallpaperStyle.equals("custom", ignoreCase = true)) return false
    val preset = wallpaperPresetForId(wallpaperStyle)
    if (preset.isLive) return true
    val colors = preset.lightGradient
    if (colors.isEmpty()) return false
    val avgLum = colors.map { 0.2126f * it.red + 0.7152f * it.green + 0.0722f * it.blue }.average().toFloat()
    return avgLum < 0.42f
}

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
 * Lightweight static thumbnail renderer for the Wallpaper Selection Grid so browsing
 * all categories (Default, Live, Static) stays silky-smooth at 60-120fps without lag.
 */
@Composable
fun ChatWallpaperThumbnail(
    preset: ChatWallpaperPreset,
    modifier: Modifier = Modifier
) {
    val extended = LocalUChatColors.current
    val isDark = extended.isDarkTheme
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current

    when {
        preset.staticDrawableRes != null -> {
            val previewPainter = if (isInspection) painterResource(preset.staticDrawableRes) else null
            val req = remember(context, preset.staticDrawableRes) {
                ImageRequest.Builder(context)
                    .data(preset.staticDrawableRes)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = preset.name,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = modifier.fillMaxSize()
            )
        }
        preset.previewThumbRes != null -> {
            val previewPainter = if (isInspection) painterResource(preset.previewThumbRes) else null
            AsyncImage(
                model = preset.previewThumbRes,
                contentDescription = preset.name,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = modifier.fillMaxSize()
            )
        }
        preset.id == "live_shark" -> {
            Canvas(
                modifier = modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF04263B), Color(0xFF01101C), Color(0xFF000810))))
            ) {
                val w = size.width
                val h = size.height
                drawLine(Color(0xFF7DD3FC).copy(alpha = 0.14f), Offset(w * 0.25f, 0f), Offset(w * 0.55f, h * 0.72f), strokeWidth = w * 0.28f)
                val body = Path().apply {
                    moveTo(w * 0.80f, h * 0.52f)
                    cubicTo(w * 0.65f, h * 0.44f, w * 0.45f, h * 0.44f, w * 0.34f, h * 0.48f)
                    lineTo(w * 0.26f, h * 0.36f)
                    lineTo(w * 0.29f, h * 0.49f)
                    lineTo(w * 0.10f, h * 0.44f)
                    lineTo(w * 0.18f, h * 0.54f)
                    lineTo(w * 0.12f, h * 0.62f)
                    lineTo(w * 0.32f, h * 0.56f)
                    cubicTo(w * 0.48f, h * 0.60f, w * 0.66f, h * 0.59f, w * 0.80f, h * 0.52f)
                    close()
                }
                drawPath(body, Color(0xFF0E5C85))
                for (i in 0..6) {
                    val bx = w * (0.18f + (i * 0.12f))
                    val by = h * (0.20f + ((i * 29) % 70) / 100f)
                    drawCircle(Color(0xFFBAE6FD).copy(alpha = 0.45f), 2.5f + (i % 3) * 1.6f, Offset(bx, by), style = Stroke(1.2f))
                }
            }
        }
        preset.id == "live_bubbles" -> {
            Canvas(modifier = modifier.fillMaxSize().background(Color.Black)) {
                val w = size.width
                val h = size.height
                val specs = listOf(
                    Triple(0.32f, 0.36f, w * 0.22f),
                    Triple(0.70f, 0.56f, w * 0.28f),
                    Triple(0.36f, 0.76f, w * 0.14f),
                    Triple(0.72f, 0.22f, w * 0.11f)
                )
                specs.forEach { (cxF, cyF, r) ->
                    val cx = w * cxF
                    val cy = h * cyF
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.72f to Color(65, 155, 225).copy(alpha = 0.25f),
                                0.94f to Color(185, 150, 255).copy(alpha = 0.45f),
                                1f to Color(240, 250, 255).copy(alpha = 0.85f)
                            ),
                            center = Offset(cx - r * 0.12f, cy - r * 0.12f),
                            radius = r
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                    drawArc(
                        color = Color.White.copy(alpha = 0.85f),
                        startAngle = 212f,
                        sweepAngle = 48f,
                        useCenter = false,
                        topLeft = Offset(cx - r * 0.8f, cy - r * 0.8f),
                        size = Size(r * 1.6f, r * 1.6f),
                        style = Stroke(width = 2.2f, cap = StrokeCap.Round)
                    )
                }
            }
        }
        preset.id == "live_comets" -> {
            Canvas(modifier = modifier.fillMaxSize().background(Color.Black)) {
                val w = size.width
                val h = size.height
                for (i in 0 until 26) {
                    val sx = ((i * 197 + 19) % 100) / 100f * w
                    val sy = ((i * 313 + 31) % 100) / 100f * h
                    drawCircle(Color.White.copy(alpha = 0.35f + (i % 4) * 0.18f), if (i % 6 == 0) 2.2f else 1.1f, Offset(sx, sy))
                }
                val trails = listOf(
                    Triple(Offset(w * 0.14f, h * 0.22f), Offset(w * 0.62f, h * 0.56f), 4.5f),
                    Triple(Offset(w * 0.42f, h * 0.12f), Offset(w * 0.86f, h * 0.44f), 3.2f),
                    Triple(Offset(w * 0.08f, h * 0.58f), Offset(w * 0.48f, h * 0.86f), 2.8f)
                )
                trails.forEach { (start, end, headR) ->
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color(59, 130, 246).copy(alpha = 0.55f), Color.White),
                            start = start,
                            end = end
                        ),
                        start = start,
                        end = end,
                        strokeWidth = headR * 1.15f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color.White, Color(56, 189, 248).copy(alpha = 0.4f), Color.Transparent), center = end, radius = headR * 3.8f),
                        radius = headR * 3.8f,
                        center = end
                    )
                }
            }
        }
        else -> {
            ChatDoodleBackground(
                wallpaperStyle = preset.id,
                brightness = 1f,
                modifier = modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Full-screen chat wallpaper renderer supporting UChat defaults, live animated shaders/GIFs,
 * AI-generated static presets, and uploaded device photos with smooth brightness control.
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
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current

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
            preset.staticDrawableRes != null -> {
                val previewPainter = if (isInspection) painterResource(preset.staticDrawableRes) else null
                val req = remember(context, preset.staticDrawableRes) {
                    ImageRequest.Builder(context)
                        .data(preset.staticDrawableRes)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = null,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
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
