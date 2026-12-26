package com.example.ui.components

import androidx.annotation.RawRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Renders animated live chat wallpapers:
 * - `live_shark`: Deep underwater ocean with caustic sun rays, bubbles, fish, and swimming sharks
 * - `live_bubbles`: Realistic Glass Bubbles with Fresnel shading, thin-film iridescence, drift & pop bursts
 * - `live_comets`: Realistic Blue Comets streaking across a 260-star night sky with plasma wake & sparks
 * - `gif_molten_prism`: Bundled animated GIF wallpaper (hardware decoded via ImageDecoder/GifDecoder)
 * - `gif_neon_wave`: Bundled animated GIF wallpaper
 * - `gif_indigo_silk`: Bundled animated GIF wallpaper
 * - `gif_emerald_meteors`: Silent animated GIF of emerald glowing tree under Milky Way with shooting meteors
 * - `gif_rainy_glass`: Silent animated GIF of rain droplets sliding down misty glass
 */
@Composable
fun LiveChatWallpaper(
    wallpaperId: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    when (wallpaperId.lowercase()) {
        "live_shark" -> LiveSharkOceanWallpaper(isDark, modifier)
        "live_bubbles" -> LiveGlassBubblesWallpaper(modifier)
        "live_comets" -> LiveBlueCometsWallpaper(modifier)
        "gif_molten_prism" -> LiveGifWallpaper(R.raw.wp_gif_molten_prism, modifier)
        "gif_neon_wave" -> LiveGifWallpaper(R.raw.wp_gif_neon_wave, modifier)
        "gif_indigo_silk" -> LiveGifWallpaper(R.raw.wp_gif_indigo_silk, modifier)
        "gif_emerald_meteors" -> LiveGifWallpaper(R.raw.wp_gif_emerald_meteors, modifier)
        "gif_rainy_glass" -> LiveGifWallpaper(R.raw.wp_gif_rainy_glass, modifier)
        else -> Box(modifier.fillMaxSize().background(Color.Black))
    }
}

@Composable
private fun LiveGifWallpaper(
    @RawRes rawResId: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val imageLoader = remember(context) { UChatGifImageLoader.get(context) }
    val request = remember(context, rawResId) {
        ImageRequest.Builder(context)
            .data(rawResId)
            .crossfade(false)
            .build()
    }
    AsyncImage(
        model = request,
        imageLoader = imageLoader,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    )
}

@Composable
private fun rememberWallpaperClock(durationMs: Int = 24_000): () -> Float {
    val transition = rememberInfiniteTransition(label = "live_wallpaper_clock")
    val state = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "live_wallpaper_phase"
    )
    return remember(state) { { state.value } }
}

// =====================================================================
// 1. SHARK OCEAN LIVE WALLPAPER
// =====================================================================
@Composable
private fun LiveSharkOceanWallpaper(isDark: Boolean, modifier: Modifier = Modifier) {
    val clock = rememberWallpaperClock(18_000)
    val bgBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                listOf(Color(0xFF04263B), Color(0xFF031B2D), Color(0xFF01101C), Color(0xFF000810))
            )
        } else {
            Brush.verticalGradient(
                listOf(Color(0xFF0E7490), Color(0xFF0369A1), Color(0xFF0C4A6E), Color(0xFF082F49))
            )
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        val p = clock()
        val w = size.width
        val h = size.height

        for (i in 0 until 5) {
            val rayX = w * (0.12f + i * 0.2f) + sin((p + i * 0.21f) * 2f * PI.toFloat()) * 28f
            val rayAlpha = (if (isDark) 0.06f else 0.14f) * (0.6f + 0.4f * sin((p * 2f + i) * PI.toFloat()))
            val rayPath = Path().apply {
                moveTo(rayX - 24f, 0f)
                lineTo(rayX + 32f, 0f)
                lineTo(rayX + 120f, h * 0.78f)
                lineTo(rayX - 60f, h * 0.78f)
                close()
            }
            drawPath(
                path = rayPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF7DD3FC).copy(alpha = rayAlpha), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.78f
                )
            )
        }

        val fishBaseX = (1.25f - ((p * 1.4f) % 1.5f)) * w
        for (i in 0 until 10) {
            val fx = fishBaseX + (i % 4) * 22f + sin((p * 6f + i) * PI.toFloat()) * 5f
            val fy = h * 0.22f + (i / 3) * 18f + cos((p * 4f + i) * PI.toFloat()) * 4f
            drawOval(
                color = Color(0xFF93C5FD).copy(alpha = if (isDark) 0.22f else 0.34f),
                topLeft = Offset(fx, fy),
                size = Size(11f, 5f)
            )
        }

        val s2Progress = (p + 0.42f) % 1f
        val s2X = w * 1.28f - s2Progress * (w * 1.6f)
        val s2Y = h * 0.31f + sin(s2Progress * 2f * PI.toFloat() * 1.5f) * 18f
        drawSharkSilhouette(
            cx = s2X,
            cy = s2Y,
            scale = w / 920f * 0.78f,
            facingRight = false,
            tailWag = sin(p * 2f * PI.toFloat() * 10f) * 9f,
            bodyColor = if (isDark) Color(0xFF0A3955).copy(alpha = 0.62f) else Color(0xFF063854).copy(alpha = 0.45f)
        )

        val s1X = -w * 0.35f + p * (w * 1.72f)
        val s1Y = h * 0.56f + sin(p * 2f * PI.toFloat() * 2f) * 26f
        drawSharkSilhouette(
            cx = s1X,
            cy = s1Y,
            scale = w / 520f * 0.88f,
            facingRight = true,
            tailWag = sin(p * 2f * PI.toFloat() * 12f) * 12f,
            bodyColor = if (isDark) Color(0xFF0D4E70).copy(alpha = 0.86f) else Color(0xFF042D46).copy(alpha = 0.72f),
            highlightColor = Color(0xFF38BDF8).copy(alpha = if (isDark) 0.25f else 0.35f)
        )

        for (i in 0 until 24) {
            val speed = 0.8f + (i % 5) * 0.22f
            val bp = (p * speed + i * 0.137f) % 1f
            val bx = w * (((i * 97) % 100) / 100f) + sin((bp * 5f + i) * PI.toFloat()) * 14f
            val by = h * (1.05f - bp * 1.15f)
            val br = 2.5f + (i % 4) * 2.1f
            drawCircle(
                color = Color(0xFFBAE6FD).copy(alpha = (1f - bp) * (if (isDark) 0.32f else 0.48f)),
                radius = br,
                center = Offset(bx, by),
                style = Stroke(width = 1.2f)
            )
            drawCircle(
                color = Color.White.copy(alpha = (1f - bp) * 0.35f),
                radius = br * 0.28f,
                center = Offset(bx - br * 0.32f, by - br * 0.32f)
            )
        }

        val floor = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.91f)
            cubicTo(w * 0.28f, h * 0.87f, w * 0.52f, h * 0.95f, w, h * 0.89f)
            lineTo(w, h)
            close()
        }
        drawPath(floor, Color(0xFF010A12).copy(alpha = if (isDark) 0.7f else 0.35f))
    }
}

private fun DrawScope.drawSharkSilhouette(
    cx: Float,
    cy: Float,
    scale: Float,
    facingRight: Boolean,
    tailWag: Float,
    bodyColor: Color,
    highlightColor: Color? = null
) {
    withTransform({
        translate(cx, cy)
        scale(if (facingRight) scale else -scale, scale, Offset.Zero)
    }) {
        val body = Path().apply {
            moveTo(95f, 4f)
            cubicTo(72f, -18f, 36f, -24f, 12f, -20f)
            cubicTo(2f, -44f, -14f, -54f, -22f, -52f)
            cubicTo(-16f, -34f, -14f, -24f, -14f, -17f)
            cubicTo(-36f, -15f, -58f, -10f, -74f, -4f)
            cubicTo(-88f, -26f + tailWag * 0.6f, -108f, -36f + tailWag, -118f, -38f + tailWag)
            cubicTo(-104f, -14f + tailWag * 0.4f, -94f, -2f + tailWag * 0.2f, -92f, 2f)
            cubicTo(-98f, 14f + tailWag * 0.35f, -108f, 26f + tailWag * 0.8f, -112f, 32f + tailWag * 0.9f)
            cubicTo(-94f, 22f + tailWag * 0.4f, -80f, 10f, -72f, 6f)
            cubicTo(-48f, 14f, -28f, 16f, -14f, 16f)
            lineTo(-22f, 29f)
            lineTo(-2f, 18f)
            cubicTo(14f, 22f, 28f, 24f, 42f, 22f)
            lineTo(6f, 44f)
            cubicTo(14f, 36f, 26f, 26f, 34f, 20f)
            cubicTo(58f, 18f, 80f, 14f, 95f, 4f)
            close()
        }
        drawPath(body, color = bodyColor)
        if (highlightColor != null) {
            val dorsalSheen = Path().apply {
                moveTo(86f, 0f)
                cubicTo(62f, -16f, 30f, -20f, 8f, -17f)
                cubicTo(-18f, -13f, -48f, -9f, -68f, -3f)
            }
            drawPath(
                dorsalSheen,
                color = highlightColor,
                style = Stroke(width = 2.6f, cap = StrokeCap.Round)
            )
            for (g in 0..2) {
                val gx = 42f - g * 6.5f
                drawLine(
                    color = Color.Black.copy(alpha = 0.32f),
                    start = Offset(gx, -4f),
                    end = Offset(gx - 2.5f, 10f),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

// =====================================================================
// 2. REALISTIC GLASS BUBBLES LIVE WALLPAPER
//    Ported faithfully from user's glass_bubble_live_wallpaper.pdf
// =====================================================================
private const val BUBBLE_VIRTUAL_W = 540f
private const val BUBBLE_VIRTUAL_H = 960f
private const val BUBBLE_COUNT = 10
private const val TWO_PI_F = (2.0 * PI).toFloat()

private class GlassBubble(
    var baseX: Float,
    var x: Float,
    var y: Float,
    var r: Float,
    var speedY: Float,
    var driftAmp: Float,
    var driftSpeed: Float,
    var wobbleSpeed: Float,
    var wobbleAmp: Float,
    var phase: Float,
    var burstY: Float,
    var popping: Boolean = false,
    var popProgress: Float = 0f
)

private class BurstRing(
    val x: Float,
    val y: Float,
    var r: Float,
    val maxR: Float,
    var alpha: Float,
    val lineWidth: Float
)

private class BurstParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val r: Float,
    val alpha: Float,
    var age: Float = 0f,
    val maxLife: Float,
    val isCoolTint: Boolean
)

private class GlassBubbleSimulation {
    private val rng = Random(System.nanoTime())
    val bubbles = ArrayList<GlassBubble>(BUBBLE_COUNT)
    val burstRings = ArrayList<BurstRing>(12)
    val burstParticles = ArrayList<BurstParticle>(180)
    private var lastTimeSec = 0f
    var timeSec = 0f
        private set

    init {
        for (i in 0 until BUBBLE_COUNT) {
            bubbles.add(createBubble(spawnAtBottom = false, ignore = null))
        }
    }

    private fun randomRadius(): Float {
        val roll = rng.nextFloat()
        return when {
            roll < 0.35f -> 11f + rng.nextFloat() * 13f   // Tiny
            roll < 0.72f -> 26f + rng.nextFloat() * 24f   // Medium
            roll < 0.92f -> 52f + rng.nextFloat() * 26f   // Large
            else -> 80f + rng.nextFloat() * 26f           // Extra large
        }
    }

    private fun findSpacedPos(r: Float, spawnAtBottom: Boolean, ignore: GlassBubble?): Pair<Float, Float> {
        val padX = r + 18f
        var bestX = padX + rng.nextFloat() * (BUBBLE_VIRTUAL_W - padX * 2f)
        var bestY = if (spawnAtBottom) {
            BUBBLE_VIRTUAL_H + r + 30f + rng.nextFloat() * 220f
        } else {
            r + 30f + rng.nextFloat() * (BUBBLE_VIRTUAL_H - r * 2f - 60f)
        }
        var bestMinGap = Float.NEGATIVE_INFINITY
        for (attempt in 0 until 28) {
            val cx = padX + rng.nextFloat() * (BUBBLE_VIRTUAL_W - padX * 2f)
            val cy = if (spawnAtBottom) {
                BUBBLE_VIRTUAL_H + r + 30f + rng.nextFloat() * 240f
            } else {
                r + 30f + rng.nextFloat() * (BUBBLE_VIRTUAL_H - r * 2f - 60f)
            }
            var minGap = Float.POSITIVE_INFINITY
            for (other in bubbles) {
                if (other === ignore) continue
                val gap = hypot(cx - other.x, cy - other.y) - (r + other.r)
                if (gap < minGap) minGap = gap
            }
            if (minGap > 55f) return cx to cy
            if (minGap > bestMinGap) {
                bestMinGap = minGap
                bestX = cx
                bestY = cy
            }
        }
        return bestX to bestY
    }

    private fun createBubble(spawnAtBottom: Boolean, ignore: GlassBubble?): GlassBubble {
        val r = randomRadius()
        val (px, py) = findSpacedPos(r, spawnAtBottom, ignore)
        val willBurst = rng.nextFloat() < 0.72f
        val maxBurstY = if (spawnAtBottom) BUBBLE_VIRTUAL_H - r - 40f else minOf(py - 40f, BUBBLE_VIRTUAL_H - r - 40f)
        val minBurstY = r + 50f
        val burstY = if (willBurst && maxBurstY > minBurstY) {
            minBurstY + rng.nextFloat() * (maxBurstY - minBurstY)
        } else {
            -999f
        }
        return GlassBubble(
            baseX = px,
            x = px,
            y = py,
            r = r,
            speedY = 20f + (115f - minOf(r, 105f)) * 0.38f + rng.nextFloat() * 14f,
            driftAmp = 10f + rng.nextFloat() * 18f,
            driftSpeed = 0.4f + rng.nextFloat() * 0.55f,
            wobbleSpeed = 1.5f + rng.nextFloat() * 1.4f,
            wobbleAmp = 0.016f + rng.nextFloat() * 0.02f,
            phase = rng.nextFloat() * TWO_PI_F,
            burstY = burstY
        )
    }

    private fun respawnInto(target: GlassBubble) {
        val fresh = createBubble(spawnAtBottom = true, ignore = target)
        target.baseX = fresh.baseX
        target.x = fresh.x
        target.y = fresh.y
        target.r = fresh.r
        target.speedY = fresh.speedY
        target.driftAmp = fresh.driftAmp
        target.driftSpeed = fresh.driftSpeed
        target.wobbleSpeed = fresh.wobbleSpeed
        target.wobbleAmp = fresh.wobbleAmp
        target.phase = fresh.phase
        target.burstY = fresh.burstY
        target.popping = false
        target.popProgress = 0f
    }

    private fun triggerBurst(b: GlassBubble) {
        burstRings.add(
            BurstRing(
                x = b.x,
                y = b.y,
                r = b.r * 0.96f,
                maxR = b.r * 1.52f,
                alpha = 0.88f,
                lineWidth = maxOf(1.2f, b.r * 0.032f)
            )
        )
        val count = (16f + b.r * 0.34f).toInt().coerceAtMost(44)
        for (i in 0 until count) {
            val angle = (i.toFloat() / count) * TWO_PI_F + (rng.nextFloat() - 0.5f) * 0.25f
            val speed = (70f + rng.nextFloat() * 155f) * (0.55f + b.r / 115f)
            val startDist = b.r * (0.84f + rng.nextFloat() * 0.18f)
            burstParticles.add(
                BurstParticle(
                    x = b.x + cos(angle) * startDist,
                    y = b.y + sin(angle) * startDist,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 18f,
                    r = 0.85f + rng.nextFloat() * (if (b.r > 50f) 2.3f else 1.45f),
                    alpha = 0.95f,
                    maxLife = 0.3f + rng.nextFloat() * 0.38f,
                    isCoolTint = rng.nextFloat() > 0.35f
                )
            )
        }
        respawnInto(b)
    }

    fun step(nowNanos: Long) {
        val nowSec = nowNanos / 1_000_000_000f
        if (lastTimeSec == 0f) lastTimeSec = nowSec
        val dt = (nowSec - lastTimeSec).coerceIn(0.001f, 0.05f)
        lastTimeSec = nowSec
        timeSec = nowSec

        // Soft horizontal spacing
        for (i in bubbles.indices) {
            val a = bubbles[i]
            if (a.popping) continue
            for (j in i + 1 until bubbles.size) {
                val b = bubbles[j]
                if (b.popping) continue
                val dx = b.x - a.x
                val dy = b.y - a.y
                val dist = hypot(dx, dy).coerceAtLeast(0.001f)
                val minSpace = a.r + b.r + 36f
                if (dist < minSpace) {
                    val push = ((minSpace - dist) / minSpace) * 28f * dt
                    val nx = dx / dist
                    a.baseX = (a.baseX - nx * push).coerceIn(a.r + 14f, BUBBLE_VIRTUAL_W - a.r - 14f)
                    b.baseX = (b.baseX + nx * push).coerceIn(b.r + 14f, BUBBLE_VIRTUAL_W - b.r - 14f)
                }
            }
        }

        for (b in bubbles) {
            if (b.popping) {
                b.popProgress += dt * 16f
                if (b.popProgress >= 1f) {
                    triggerBurst(b)
                }
            } else {
                b.y -= b.speedY * dt
                b.x = b.baseX + sin(timeSec * b.driftSpeed + b.phase) * b.driftAmp
                if (b.burstY > 0f && b.y <= b.burstY) {
                    b.popping = true
                    b.popProgress = 0f
                } else if (b.y < -b.r - 20f) {
                    respawnInto(b)
                }
            }
        }

        // Update pop rings
        for (i in burstRings.size - 1 downTo 0) {
            val ring = burstRings[i]
            ring.r += (ring.maxR - ring.r) * minOf(1f, dt * 14f)
            ring.alpha -= dt * 3.4f
            if (ring.alpha <= 0.01f) burstRings.removeAt(i)
        }

        // Update spray droplets
        val dragX = 0.08.pow(dt.toDouble()).toFloat()
        val dragY = 0.12.pow(dt.toDouble()).toFloat()
        for (i in burstParticles.size - 1 downTo 0) {
            val p = burstParticles[i]
            p.age += dt
            if (p.age >= p.maxLife) {
                burstParticles.removeAt(i)
                continue
            }
            p.vx *= dragX
            p.vy = p.vy * dragY + 90f * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
    }
}

@Composable
private fun LiveGlassBubblesWallpaper(modifier: Modifier = Modifier) {
    val sim = remember { GlassBubbleSimulation() }
    val frameTick = remember { mutableLongStateOf(0L) }
    val clipPathObj = remember { Path() }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { nanos ->
                sim.step(nanos)
                frameTick.longValue = nanos
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Read tick to re-draw smoothly every frame
        @Suppress("UNUSED_VARIABLE")
        val t = frameTick.longValue
        val scale = maxOf(size.width / BUBBLE_VIRTUAL_W, size.height / BUBBLE_VIRTUAL_H)
        val offsetX = (size.width - BUBBLE_VIRTUAL_W * scale) * 0.5f
        val offsetY = (size.height - BUBBLE_VIRTUAL_H * scale) * 0.5f
        val timeSec = sim.timeSec

        withTransform({
            translate(offsetX, offsetY)
            scale(scale, scale, Offset.Zero)
        }) {
            for (b in sim.bubbles) {
                drawRealisticGlassBubble(b, timeSec, clipPathObj)
            }

            // Pop shockwave rings
            for (ring in sim.burstRings) {
                drawCircle(
                    color = Color(210, 242, 255).copy(alpha = ring.alpha.coerceIn(0f, 1f)),
                    radius = ring.r,
                    center = Offset(ring.x, ring.y),
                    style = Stroke(width = (ring.lineWidth * ring.alpha).coerceAtLeast(0.5f)),
                    blendMode = BlendMode.Plus
                )
            }

            // Radial glossy micro-droplets
            for (p in sim.burstParticles) {
                val life = (1f - p.age / p.maxLife).coerceIn(0f, 1f)
                val col = if (p.isCoolTint) Color(205, 240, 255) else Color.White
                drawCircle(
                    color = col.copy(alpha = (p.alpha * life).coerceIn(0f, 1f)),
                    radius = p.r * (0.45f + 0.55f * life),
                    center = Offset(p.x, p.y),
                    blendMode = BlendMode.Plus
                )
            }
        }
    }
}

private fun DrawScope.drawRealisticGlassBubble(b: GlassBubble, timeSec: Float, clipPath: Path) {
    val r = b.r * (if (b.popping) 1f + b.popProgress * 0.14f else 1f)
    val wobble = sin(timeSec * b.wobbleSpeed + b.phase) * b.wobbleAmp
    val scaleX = 1f + wobble
    val scaleY = 1f - wobble
    val alphaMul = if (b.popping) (1f - b.popProgress * 0.65f).coerceIn(0f, 1f) else 1f
    val reflShift = sin(timeSec * 0.8f + b.phase)
    val reflShiftCos = cos(timeSec * 0.7f + b.phase)

    withTransform({
        translate(b.x, b.y)
        scale(scaleX, scaleY, Offset.Zero)
    }) {
        clipPath.reset()
        clipPath.addOval(androidx.compose.ui.geometry.Rect(-r, -r, r, r))
        clipPath(clipPath) {
            // 1. Transparent Fresnel glass shading
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.66f to Color(18, 48, 78).copy(alpha = 0.08f * alphaMul),
                        0.84f to Color(65, 155, 225).copy(alpha = 0.22f * alphaMul),
                        0.94f to Color(165, 225, 255).copy(alpha = 0.48f * alphaMul),
                        1.0f to Color(240, 250, 255).copy(alpha = 0.86f * alphaMul)
                    ),
                    center = Offset(-r * 0.12f, -r * 0.12f),
                    radius = r
                ),
                radius = r,
                center = Offset.Zero
            )

            // 2. Thin-film iridescence arcs (top & bottom)
            withTransform({
                rotate(degrees = reflShift * 14.3f, pivot = Offset.Zero)
            }) {
                val topArcR = r * 0.91f
                drawArc(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0, 220, 255).copy(alpha = 0f),
                            0.3f to Color(80, 210, 255).copy(alpha = 0.26f * alphaMul),
                            0.6f to Color(185, 130, 255).copy(alpha = 0.22f * alphaMul),
                            0.85f to Color(255, 165, 210).copy(alpha = 0.16f * alphaMul),
                            1.0f to Color(255, 220, 150).copy(alpha = 0f)
                        ),
                        start = Offset(-r, -r * 0.6f),
                        end = Offset(r * 0.8f, -r * 0.2f)
                    ),
                    startAngle = 189f,
                    sweepAngle = 144f,
                    useCenter = false,
                    topLeft = Offset(-topArcR, -topArcR),
                    size = Size(topArcR * 2f, topArcR * 2f),
                    style = Stroke(width = maxOf(1.8f, r * 0.11f), cap = StrokeCap.Round),
                    blendMode = BlendMode.Plus
                )

                val botArcR = r * 0.92f
                drawArc(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color(90, 180, 255).copy(alpha = 0f),
                            0.4f to Color(100, 235, 225).copy(alpha = 0.22f * alphaMul),
                            0.75f to Color(155, 215, 255).copy(alpha = 0.28f * alphaMul),
                            1.0f to Color.White.copy(alpha = 0f)
                        ),
                        start = Offset(r * 0.6f, r * 0.8f),
                        end = Offset(r, r * 0.2f)
                    ),
                    startAngle = 14.4f,
                    sweepAngle = 126f,
                    useCenter = false,
                    topLeft = Offset(-botArcR, -botArcR),
                    size = Size(botArcR * 2f, botArcR * 2f),
                    style = Stroke(width = maxOf(1.5f, r * 0.09f), cap = StrokeCap.Round),
                    blendMode = BlendMode.Plus
                )
            }

            // 3. Soft moving surface sheen
            withTransform({
                translate(reflShift * r * 0.32f, -r * 0.18f + reflShiftCos * r * 0.14f)
                rotate(degrees = -31.5f, pivot = Offset.Zero)
                scale(1.45f, 0.45f, Offset.Zero)
            }) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(220, 245, 255).copy(alpha = 0.16f * alphaMul),
                            0.6f to Color(120, 200, 255).copy(alpha = 0.06f * alphaMul),
                            1.0f to Color(60, 140, 220).copy(alpha = 0f)
                        ),
                        center = Offset.Zero,
                        radius = r * 0.58f
                    ),
                    radius = r * 0.58f,
                    center = Offset.Zero,
                    blendMode = BlendMode.Plus
                )
            }

            // 4. Crisp specular window highlights
            withTransform({
                rotate(degrees = reflShift * 3.4f, pivot = Offset.Zero)
            }) {
                val hiR = r * 0.82f
                drawArc(
                    color = Color.White.copy(alpha = 0.94f * alphaMul),
                    startAngle = 212.4f,
                    sweepAngle = 46.8f,
                    useCenter = false,
                    topLeft = Offset(-hiR, -hiR),
                    size = Size(hiR * 2f, hiR * 2f),
                    style = Stroke(width = maxOf(1.5f, r * 0.065f), cap = StrokeCap.Round),
                    blendMode = BlendMode.Plus
                )
                val gx = cos(PI.toFloat() * 1.52f) * hiR
                val gy = sin(PI.toFloat() * 1.52f) * hiR
                drawCircle(
                    color = Color.White.copy(alpha = 0.92f * alphaMul),
                    radius = maxOf(1.1f, r * 0.038f),
                    center = Offset(gx, gy),
                    blendMode = BlendMode.Plus
                )
                val subR = r * 0.86f
                drawArc(
                    color = Color(185, 235, 255).copy(alpha = 0.65f * alphaMul),
                    startAngle = 32.4f,
                    sweepAngle = 43.2f,
                    useCenter = false,
                    topLeft = Offset(-subR, -subR),
                    size = Size(subR * 2f, subR * 2f),
                    style = Stroke(width = maxOf(1.1f, r * 0.042f), cap = StrokeCap.Round),
                    blendMode = BlendMode.Plus
                )
            }
        }

        // 5. Razor-sharp outer glass rim
        drawCircle(
            color = Color(210, 240, 255).copy(alpha = 0.68f * alphaMul),
            radius = r,
            center = Offset.Zero,
            style = Stroke(width = maxOf(0.85f, r * 0.015f))
        )
    }
}

// =====================================================================
// 3. REALISTIC BLUE COMETS LIVE WALLPAPER
//    Ported faithfully from user's commits_live_wallpaper.pdf
// =====================================================================
private const val COMET_STAR_COUNT = 260
private const val MAX_COMETS = 7

private class SkyStar(
    val nx: Float,
    val ny: Float,
    val radius: Float,
    val baseAlpha: Float,
    val twinkleSpeed: Float,
    val phase: Float,
    val isBlueTint: Boolean
)

private class BlueComet(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val angle: Float,
    val depth: Float,
    val length: Float,
    val headSize: Float,
    var age: Float = 0f,
    val maxLife: Float,
    val flickerPhase: Float
)

private class CometSpark(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    var age: Float = 0f,
    val maxLife: Float,
    val alpha: Float
)

private class BlueCometSimulation {
    private val rng = Random(System.nanoTime())
    val stars = Array(COMET_STAR_COUNT) {
        val depth = rng.nextFloat()
        SkyStar(
            nx = rng.nextFloat(),
            ny = rng.nextFloat(),
            radius = 0.35f + depth.pow(2f) * 1.45f,
            baseAlpha = 0.2f + depth * 0.75f,
            twinkleSpeed = 0.6f + rng.nextFloat() * 2.2f,
            phase = rng.nextFloat() * TWO_PI_F,
            isBlueTint = rng.nextFloat() > 0.75f
        )
    }
    val comets = ArrayList<BlueComet>(MAX_COMETS + 1)
    val sparks = ArrayList<CometSpark>(200)
    private var lastTimeSec = 0f
    private var spawnTimerMs = 0f
    private var nextSpawnDelayMs = 500f
    private var seeded = false
    var timeSec = 0f
        private set

    private fun spawnComet(w: Float, h: Float) {
        val startX = rng.nextFloat() * w * 1.15f - w * 0.1f
        val startY = rng.nextFloat() * h * 0.5f - h * 0.08f
        val angle = (PI.toFloat() / 5.2f) + (rng.nextFloat() * 0.28f - 0.14f)
        val depth = 0.55f + rng.nextFloat() * 0.45f
        val speed = (260f + rng.nextFloat() * 280f) * depth
        comets.add(
            BlueComet(
                x = startX,
                y = startY,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                angle = angle,
                depth = depth,
                length = (110f + rng.nextFloat() * 110f) * depth,
                headSize = (1.8f + rng.nextFloat() * 1.6f) * depth,
                maxLife = 1.1f + rng.nextFloat() * 1.3f,
                flickerPhase = rng.nextFloat() * TWO_PI_F
            )
        )
    }

    private fun spawnSpark(c: BlueComet, opacity: Float) {
        if (sparks.size > 220) return
        val spread = (rng.nextFloat() - 0.5f) * 0.28f
        val backAngle = c.angle + PI.toFloat() + spread
        val driftSpeed = (20f + rng.nextFloat() * 55f) * c.depth
        sparks.add(
            CometSpark(
                x = c.x - cos(c.angle) * (rng.nextFloat() * 8f),
                y = c.y - sin(c.angle) * (rng.nextFloat() * 8f),
                vx = cos(backAngle) * driftSpeed,
                vy = sin(backAngle) * driftSpeed,
                radius = (0.4f + rng.nextFloat() * 0.9f) * c.depth,
                maxLife = 0.25f + rng.nextFloat() * 0.45f,
                alpha = opacity * (0.45f + rng.nextFloat() * 0.4f)
            )
        )
    }

    fun step(nowNanos: Long, w: Float, h: Float) {
        if (w <= 1f || h <= 1f) return
        val nowSec = nowNanos / 1_000_000_000f
        if (!seeded) {
            seeded = true
            spawnComet(w, h)
        }
        if (lastTimeSec == 0f) lastTimeSec = nowSec
        val dt = (nowSec - lastTimeSec).coerceIn(0.001f, 0.05f)
        lastTimeSec = nowSec
        timeSec = nowSec

        spawnTimerMs += dt * 1000f
        if (spawnTimerMs >= nextSpawnDelayMs && comets.size < MAX_COMETS) {
            spawnComet(w, h)
            spawnTimerMs = 0f
            nextSpawnDelayMs = 450f + rng.nextFloat() * 950f
        }

        for (i in comets.size - 1 downTo 0) {
            val c = comets[i]
            c.age += dt
            c.x += c.vx * dt
            c.y += c.vy * dt
            val lifeRatio = c.age / c.maxLife
            if (lifeRatio >= 1f || c.x - c.length > w + 120f || c.y - c.length > h + 120f) {
                comets.removeAt(i)
                continue
            }
            val baseOpacity = when {
                lifeRatio < 0.14f -> lifeRatio / 0.14f
                lifeRatio > 0.65f -> (1f - lifeRatio) / 0.35f
                else -> 1f
            }
            val shimmer = 0.92f + 0.08f * sin(timeSec * 28f + c.flickerPhase)
            val op = (baseOpacity * shimmer).coerceIn(0f, 1f)
            if (rng.nextFloat() < 0.55f) spawnSpark(c, op)
        }

        for (i in sparks.size - 1 downTo 0) {
            val p = sparks[i]
            p.age += dt
            if (p.age >= p.maxLife) {
                sparks.removeAt(i)
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
    }
}

@Composable
private fun LiveBlueCometsWallpaper(modifier: Modifier = Modifier) {
    val sim = remember { BlueCometSimulation() }
    val frameTick = remember { mutableLongStateOf(0L) }
    val sizeHolder = remember { FloatArray(2) { 1f } }
    val wakePath = remember { Path() }
    val tailPath = remember { Path() }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { nanos ->
                sim.step(nanos, sizeHolder[0], sizeHolder[1])
                frameTick.longValue = nanos
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        sizeHolder[0] = size.width
        sizeHolder[1] = size.height
        @Suppress("UNUSED_VARIABLE")
        val t = frameTick.longValue
        val timeSec = sim.timeSec
        val w = size.width
        val h = size.height

        // 260 depth-layered twinkling stars
        for (s in sim.stars) {
            val twinkle = sin(timeSec * s.twinkleSpeed + s.phase) * 0.25f
            val alpha = (s.baseAlpha + twinkle).coerceIn(0.1f, 1f)
            val col = if (s.isBlueTint) Color(215, 232, 255) else Color.White
            drawCircle(
                color = col.copy(alpha = alpha),
                radius = s.radius,
                center = Offset(s.nx * w, s.ny * h)
            )
        }

        // Blue comets (4-layer plasma wake, core ion tail, radial coma glow, hot white nucleus)
        for (c in sim.comets) {
            val lifeRatio = (c.age / c.maxLife).coerceIn(0f, 1f)
            val baseOpacity = when {
                lifeRatio < 0.14f -> lifeRatio / 0.14f
                lifeRatio > 0.65f -> (1f - lifeRatio) / 0.35f
                else -> 1f
            }
            val shimmer = 0.92f + 0.08f * sin(timeSec * 28f + c.flickerPhase)
            val op = (baseOpacity * shimmer).coerceIn(0f, 1f)

            withTransform({
                translate(c.x, c.y)
                rotate(degrees = c.angle * (180f / PI.toFloat()), pivot = Offset.Zero)
            }) {
                // 1. Wide outer blue plasma wake
                val wakeLen = c.length * 1.15f
                val wakeW = c.headSize * 2.4f
                wakePath.reset()
                wakePath.moveTo(-wakeLen, 0f)
                wakePath.quadraticTo(-wakeLen * 0.25f, -wakeW, 0f, -c.headSize * 1.2f)
                wakePath.lineTo(0f, c.headSize * 1.2f)
                wakePath.quadraticTo(-wakeLen * 0.25f, wakeW, -wakeLen, 0f)
                wakePath.close()
                drawPath(
                    path = wakePath,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color(15, 70, 200).copy(alpha = 0f),
                            0.5f to Color(30, 120, 255).copy(alpha = 0.16f * op),
                            0.88f to Color(95, 185, 255).copy(alpha = 0.42f * op),
                            1.0f to Color(200, 235, 255).copy(alpha = 0.65f * op)
                        ),
                        start = Offset(-wakeLen, 0f),
                        end = Offset(c.headSize, 0f)
                    ),
                    blendMode = BlendMode.Plus
                )

                // 2. Crisp bright inner ion tail
                val coreLen = c.length * 0.72f
                tailPath.reset()
                tailPath.moveTo(-coreLen, 0f)
                tailPath.quadraticTo(-coreLen * 0.15f, -c.headSize * 0.75f, 0f, -c.headSize * 0.65f)
                tailPath.lineTo(0f, c.headSize * 0.65f)
                tailPath.quadraticTo(-coreLen * 0.15f, c.headSize * 0.75f, -coreLen, 0f)
                tailPath.close()
                drawPath(
                    path = tailPath,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color(60, 160, 255).copy(alpha = 0f),
                            0.65f to Color(130, 210, 255).copy(alpha = 0.55f * op),
                            0.92f to Color(220, 245, 255).copy(alpha = 0.92f * op),
                            1.0f to Color.White.copy(alpha = op)
                        ),
                        start = Offset(-coreLen, 0f),
                        end = Offset(c.headSize, 0f)
                    ),
                    blendMode = BlendMode.Plus
                )

                // 3. Soft blue coma glow
                val comaR = c.headSize * 6.5f
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White.copy(alpha = 0.95f * op),
                            0.18f to Color(165, 225, 255).copy(alpha = 0.75f * op),
                            0.45f to Color(40, 135, 255).copy(alpha = 0.28f * op),
                            1.0f to Color(10, 60, 200).copy(alpha = 0f)
                        ),
                        center = Offset.Zero,
                        radius = comaR
                    ),
                    radius = comaR,
                    center = Offset.Zero,
                    blendMode = BlendMode.Plus
                )

                // 4. White-hot nucleus
                drawCircle(
                    color = Color.White.copy(alpha = op),
                    radius = c.headSize * 0.75f,
                    center = Offset.Zero,
                    blendMode = BlendMode.Plus
                )
            }
        }

        // Faint ionized dust sparks
        for (p in sim.sparks) {
            val life = (1f - p.age / p.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = Color(140, 210, 255).copy(alpha = (p.alpha * life).coerceIn(0f, 1f)),
                radius = p.radius * life,
                center = Offset(p.x, p.y),
                blendMode = BlendMode.Plus
            )
        }
    }
}
