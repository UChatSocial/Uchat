package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders animated live chat wallpapers:
 * - `live_earth`: Realistic tilted half-Earth with live gyroscope / rotation-vector parallax tilt
 * - `live_shark`: Deep underwater ocean with caustic sun rays, bubbles, fish, and swimming sharks
 * - `live_aurora`: Flowing shimmering aurora borealis ribbons over starry sky
 * - `live_stars`: Deep cosmic starfield with drifting nebula & shooting stars
 * - `live_neon_grid`: Retro-modern scrolling perspective grid
 * - `live_rain`: Moody dark bokeh glass rain streaks
 */
@Composable
fun LiveChatWallpaper(
    wallpaperId: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    when (wallpaperId.lowercase()) {
        "live_earth" -> LiveEarthGyroWallpaper(modifier)
        "live_shark" -> LiveSharkOceanWallpaper(isDark, modifier)
        "live_aurora" -> LiveAuroraWallpaper(modifier)
        "live_stars" -> LiveCosmicStarsWallpaper(modifier)
        "live_neon_grid" -> LiveNeonGridWallpaper(modifier)
        "live_rain" -> LiveRainWallpaper(modifier)
        else -> Box(modifier.fillMaxSize().background(Color.Black))
    }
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

/**
 * Realistic half-Earth live wallpaper that responds smoothly to device tilt using
 * `SensorManager` (`TYPE_ROTATION_VECTOR` fallback to `TYPE_GRAVITY`/`TYPE_ACCELEROMETER`)
 * and `DisplayManager` rotation remapping per Android API 24-37 guidelines.
 */
@Composable
private fun LiveEarthGyroWallpaper(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val tiltX = remember { mutableFloatStateOf(0f) }
    val tiltY = remember { mutableFloatStateOf(0f) }
    val clock = rememberWallpaperClock(32_000)

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val rotMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var smoothX = 0f
        var smoothY = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                var targetX = 0f
                var targetY = 0f
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        val (axisX, axisY) = when (rotation) {
                            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                        }
                        SensorManager.remapCoordinateSystem(rotMatrix, axisX, axisY, remappedMatrix)
                        SensorManager.getOrientation(remappedMatrix, orientation)
                        // orientation[2] = roll, orientation[1] = pitch
                        targetX = (orientation[2] / (PI.toFloat() / 5f)).coerceIn(-1f, 1f)
                        targetY = ((orientation[1] + 0.65f) / (PI.toFloat() / 5f)).coerceIn(-1f, 1f)
                    }
                    else -> {
                        val ax = event.values.getOrElse(0) { 0f }
                        val ay = event.values.getOrElse(1) { 0f }
                        val (rx, ry) = when (rotation) {
                            Surface.ROTATION_90 -> -ay to ax
                            Surface.ROTATION_180 -> -ax to -ay
                            Surface.ROTATION_270 -> ay to -ax
                            else -> ax to ay
                        }
                        targetX = (-rx / 6.5f).coerceIn(-1f, 1f)
                        targetY = ((ry - 4.5f) / 6.5f).coerceIn(-1f, 1f)
                    }
                }
                val alpha = 0.08f
                smoothX += (targetX - smoothX) * alpha
                smoothY += (targetY - smoothY) * alpha
                tiltX.floatValue = smoothX
                tiltY.floatValue = smoothY
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (sensorManager != null && rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Real NASA-grade half-Earth hemisphere with 3D gyroscope tilt, scale, and parallax
        Image(
            painter = painterResource(id = R.drawable.wallpaper_earth_realistic),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = clock()
                    val driftX = sin(p * 2f * PI.toFloat()) * 10f
                    val driftY = cos(p * 2f * PI.toFloat()) * 6f
                    scaleX = 1.18f
                    scaleY = 1.18f
                    translationX = tiltX.floatValue * 46f + driftX
                    translationY = tiltY.floatValue * 34f + driftY
                    rotationZ = tiltX.floatValue * 5.5f + sin(p * 2f * PI.toFloat()) * 1.4f
                    rotationY = tiltX.floatValue * 9f
                    rotationX = -tiltY.floatValue * 7f
                    cameraDistance = 14f * density
                }
        )

        // Subtle animated star twinkle + breathing cyan atmospheric sheen responding to tilt
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = clock()
            val tX = tiltX.floatValue
            val tY = tiltY.floatValue

            // Parallax twinkling stars in upper-left deep space
            for (i in 0 until 38) {
                val seed = (i * 7919 + 104729) % 1000
                val sx = ((seed * 37) % 1000) / 1000f * size.width * 0.92f - tX * (10f + (i % 4) * 5f)
                val sy = ((seed * 53) % 1000) / 1000f * size.height * 0.65f - tY * (8f + (i % 4) * 4f)
                val twinkle = 0.25f + 0.75f * ((sin((p * 12f + i * 0.9f) * 2f * PI.toFloat()) + 1f) * 0.5f)
                drawCircle(
                    color = Color.White.copy(alpha = twinkle * 0.78f),
                    radius = if (i % 9 == 0) 2.2f else 1.2f,
                    center = Offset(sx, sy)
                )
            }

            // Atmospheric luminous cyan rim pulse hugging the curved limb
            val glowAlpha = 0.14f + 0.08f * sin(p * 2f * PI.toFloat() * 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00D4FF).copy(alpha = glowAlpha),
                        Color(0xFF0077FF).copy(alpha = glowAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.78f + tX * 28f, size.height * 0.62f + tY * 22f),
                    radius = size.width * 0.95f
                ),
                radius = size.width * 0.95f,
                center = Offset(size.width * 0.78f + tX * 28f, size.height * 0.62f + tY * 22f)
            )
        }
    }
}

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

        // Shimmering sunlight rays filtering down from ocean surface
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

        // Distant school of fish drifting right-to-left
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

        // Secondary distant shark silhouette (swimming right-to-left high)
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

        // Hero shark gliding majestically left-to-right across the middle depth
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

        // Rising luminous bubbles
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

        // Gentle seabed silhouette at bottom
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
            // Snout (right edge = +95)
            moveTo(95f, 4f)
            cubicTo(72f, -18f, 36f, -24f, 12f, -20f)
            // Dorsal fin
            cubicTo(2f, -44f, -14f, -54f, -22f, -52f)
            cubicTo(-16f, -34f, -14f, -24f, -14f, -17f)
            // Back tapering to tail peduncle
            cubicTo(-36f, -15f, -58f, -10f, -74f, -4f)
            // Animated caudal tail fin
            cubicTo(-88f, -26f + tailWag * 0.6f, -108f, -36f + tailWag, -118f, -38f + tailWag)
            cubicTo(-104f, -14f + tailWag * 0.4f, -94f, -2f + tailWag * 0.2f, -92f, 2f)
            cubicTo(-98f, 14f + tailWag * 0.35f, -108f, 26f + tailWag * 0.8f, -112f, 32f + tailWag * 0.9f)
            cubicTo(-94f, 22f + tailWag * 0.4f, -80f, 10f, -72f, 6f)
            // Belly curve + pelvic & pectoral fins
            cubicTo(-48f, 14f, -28f, 16f, -14f, 16f)
            lineTo(-22f, 29f)
            lineTo(-2f, 18f)
            cubicTo(14f, 22f, 28f, 24f, 42f, 22f)
            // Large pectoral fin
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
            // Gill slits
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

@Composable
private fun LiveAuroraWallpaper(modifier: Modifier = Modifier) {
    val clock = rememberWallpaperClock(20_000)
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF020817), Color(0xFF061626), Color(0xFF050A14)))
            )
    ) {
        val p = clock()
        val w = size.width
        val h = size.height

        for (i in 0 until 32) {
            val sx = ((i * 197 + 41) % 1000) / 1000f * w
            val sy = ((i * 313 + 79) % 1000) / 1000f * h * 0.65f
            val alpha = 0.3f + 0.55f * ((sin((p * 8f + i) * PI.toFloat()) + 1f) * 0.5f)
            drawCircle(Color.White.copy(alpha = alpha), if (i % 7 == 0) 2f else 1.2f, Offset(sx, sy))
        }

        val bands = listOf(
            Color(0xFF10B981) to 0.32f,
            Color(0xFF06B6D4) to 0.44f,
            Color(0xFF8B5CF6) to 0.54f
        )
        bands.forEachIndexed { idx, (col, baseY) ->
            val path = Path().apply {
                moveTo(0f, h * baseY)
                var x = 0f
                while (x <= w + 40f) {
                    val nx = x / w
                    val y = h * baseY + sin((nx * 3.5f + p * 2f + idx * 0.6f) * PI.toFloat()) * (h * 0.08f)
                    lineTo(x, y)
                    x += 36f
                }
                lineTo(w, h * (baseY + 0.28f))
                lineTo(0f, h * (baseY + 0.28f))
                close()
            }
            drawPath(
                path,
                brush = Brush.verticalGradient(
                    colors = listOf(col.copy(alpha = 0.0f), col.copy(alpha = 0.26f), col.copy(alpha = 0.0f)),
                    startY = h * (baseY - 0.1f),
                    endY = h * (baseY + 0.28f)
                )
            )
        }
    }
}

@Composable
private fun LiveCosmicStarsWallpaper(modifier: Modifier = Modifier) {
    val clock = rememberWallpaperClock(16_000)
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(listOf(Color(0xFF050211), Color(0xFF12082E), Color(0xFF060B1E)))
            )
    ) {
        val p = clock()
        val w = size.width
        val h = size.height

        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF6366F1).copy(alpha = 0.20f), Color.Transparent),
                center = Offset(w * 0.25f, h * 0.30f),
                radius = w * 0.7f
            ),
            radius = w * 0.7f,
            center = Offset(w * 0.25f, h * 0.30f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFEC4899).copy(alpha = 0.15f), Color.Transparent),
                center = Offset(w * 0.78f, h * 0.65f),
                radius = w * 0.65f
            ),
            radius = w * 0.65f,
            center = Offset(w * 0.78f, h * 0.65f)
        )

        for (i in 0 until 54) {
            val sx = ((i * 257 + 19) % 1000) / 1000f * w
            val sy = ((i * 409 + 63) % 1000) / 1000f * h
            val tw = 0.2f + 0.8f * ((sin((p * 6f + i * 0.7f) * 2f * PI.toFloat()) + 1f) * 0.5f)
            drawCircle(Color.White.copy(alpha = tw * 0.82f), if (i % 10 == 0) 2.4f else 1.25f, Offset(sx, sy))
        }

        // Occasional shooting star streaking across
        val shootPhase = (p * 2f) % 1f
        if (shootPhase < 0.24f) {
            val sp = shootPhase / 0.24f
            val sx = w * (0.1f + sp * 0.9f)
            val sy = h * (0.15f + sp * 0.35f)
            drawLine(
                brush = Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = (1f - sp) * 0.9f)),
                    start = Offset(sx - 90f, sy - 35f),
                    end = Offset(sx, sy)
                ),
                start = Offset(sx - 90f, sy - 35f),
                end = Offset(sx, sy),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun LiveNeonGridWallpaper(modifier: Modifier = Modifier) {
    val clock = rememberWallpaperClock(6_000)
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A0218), Color(0xFF1A0633), Color(0xFF090416))))
    ) {
        val p = clock()
        val w = size.width
        val h = size.height
        val horizonY = h * 0.46f

        // Glowing horizon line
        drawLine(Color(0xFFEC4899).copy(alpha = 0.65f), Offset(0f, horizonY), Offset(w, horizonY), 3f)
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFEC4899).copy(alpha = 0.24f), Color.Transparent),
                startY = horizonY,
                endY = horizonY + h * 0.16f
            ),
            topLeft = Offset(0f, horizonY),
            size = Size(w, h * 0.16f)
        )

        // Perspective radial lines
        val vp = Offset(w * 0.5f, horizonY)
        for (i in -5..5) {
            drawLine(
                color = Color(0xFF22D3EE).copy(alpha = 0.28f),
                start = vp,
                end = Offset(w * 0.5f + i * (w * 0.24f), h),
                strokeWidth = 1.6f
            )
        }

        // Scrolling horizontal grid lines
        for (i in 0 until 10) {
            val z = ((i / 10f) + p) % 1f
            val y = horizonY + (z * z) * (h - horizonY)
            drawLine(
                color = Color(0xFF38BDF8).copy(alpha = (z * 0.45f).coerceAtLeast(0.05f)),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.5f
            )
        }
    }
}

@Composable
private fun LiveRainWallpaper(modifier: Modifier = Modifier) {
    val clock = rememberWallpaperClock(5_000)
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A101B), Color(0xFF0E1726), Color(0xFF060A12))))
    ) {
        val p = clock()
        val w = size.width
        val h = size.height

        // Soft out-of-focus city bokeh circles
        val bokeh = listOf(
            Triple(0.2f, 0.3f, Color(0xFF38BDF8)),
            Triple(0.75f, 0.25f, Color(0xFFF59E0B)),
            Triple(0.55f, 0.6f, Color(0xFF6366F1)),
            Triple(0.18f, 0.78f, Color(0xFFEC4899))
        )
        bokeh.forEach { (bx, by, c) ->
            drawCircle(c.copy(alpha = 0.11f), radius = w * 0.22f, center = Offset(w * bx, h * by))
        }

        for (i in 0 until 40) {
            val rx = ((i * 89 + 23) % 1000) / 1000f * w
            val speed = 0.8f + (i % 5) * 0.28f
            val ry = ((p * speed + i * 0.17f) % 1.2f) * h - h * 0.1f
            val len = 18f + (i % 4) * 14f
            drawLine(
                color = Color(0xFFBAE6FD).copy(alpha = 0.18f + (i % 3) * 0.08f),
                start = Offset(rx, ry),
                end = Offset(rx - 4f, ry + len),
                strokeWidth = 1.4f,
                cap = StrokeCap.Round
            )
        }
    }
}
