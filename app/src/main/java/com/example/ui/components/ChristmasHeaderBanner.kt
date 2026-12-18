package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class StarSeed(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val phase: Float,
    val baseAlpha: Float,
    val tintWarm: Boolean
)

private data class SnowSeed(
    val xFrac: Float,
    val yStart: Float,
    val speed: Float,
    val radiusDp: Float,
    val driftAmpDp: Float,
    val driftFreq: Float,
    val phase: Float,
    val alpha: Float,
    val isCrystal: Boolean
)

private data class SparkleSeed(
    val offsetX: Float,
    val offsetY: Float,
    val sizeDp: Float,
    val phase: Float
)

/**
 * Premium animated Christmas night-sky header spanning seamlessly behind the Android status bar,
 * the "UChat" top bar row, and a festive horizon strip directly below where Santa Claus rides
 * his sleigh with three reindeer pulling a waving "Wish You Merry Christmas" banner.
 */
@Composable
fun ChristmasHeaderContainer(
    modifier: Modifier = Modifier,
    sceneHeightBelowBar: Dp = 58.dp,
    bottomFadeColor: Color = Color.Transparent,
    content: @Composable ColumnScope.() -> Unit
) {
    val stars = remember {
        val rng = Random(20261225)
        List(72) {
            StarSeed(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat() * 0.78f,
                radiusDp = 0.7f + rng.nextFloat() * 1.45f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                baseAlpha = 0.35f + rng.nextFloat() * 0.55f,
                tintWarm = rng.nextFloat() < 0.25f
            )
        }
    }

    val snowflakes = remember {
        val rng = Random(12252026)
        List(44) { idx ->
            SnowSeed(
                xFrac = rng.nextFloat(),
                yStart = rng.nextFloat(),
                speed = 0.45f + rng.nextFloat() * 0.95f,
                radiusDp = if (idx < 5) 4.2f + rng.nextFloat() * 2.0f else 1.0f + rng.nextFloat() * 2.1f,
                driftAmpDp = 5f + rng.nextFloat() * 11f,
                driftFreq = 0.8f + rng.nextFloat() * 1.5f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = if (idx < 5) 0.58f + rng.nextFloat() * 0.28f else 0.42f + rng.nextFloat() * 0.48f,
                isCrystal = idx < 5
            )
        }
    }

    val sparkles = remember {
        val rng = Random(7771225)
        List(18) {
            SparkleSeed(
                offsetX = rng.nextFloat() * 140f,
                offsetY = (rng.nextFloat() - 0.5f) * 18f,
                sizeDp = 1.0f + rng.nextFloat() * 1.8f,
                phase = rng.nextFloat() * (2f * PI.toFloat())
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "christmas_header_anim")
    val snowPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "snow_phase"
    )
    val sleighProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14_500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sleigh_progress"
    )
    val twinklePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "twinkle_phase"
    )
    val gallopPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gallop_phase"
    )

    val textMeasurer = rememberTextMeasurer()
    val bannerText = "Wish You Merry Christmas"
    val bannerStyle = remember {
        TextStyle(
            color = Color(0xFFFFF8E1),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.25.sp
        )
    }
    val measuredBanner = remember(bannerText, bannerStyle, textMeasurer) {
        textMeasurer.measure(text = bannerText, style = bannerStyle)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val horizonBaseY = h - 10.dp.toPx()

            // 1. Deep midnight winter night sky gradient (inspired by sample)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF020714),
                        Color(0xFF061634),
                        Color(0xFF0C2B5B),
                        Color(0xFF10376E),
                        Color(0xFF081B3A)
                    ),
                    startY = 0f,
                    endY = h
                )
            )

            // Subtle icy radial horizon glow behind center twin pines
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF4CA3FF).copy(alpha = 0.26f),
                        Color(0xFF1E5799).copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.50f, horizonBaseY - 12.dp.toPx()),
                    radius = w * 0.42f
                ),
                center = Offset(w * 0.50f, horizonBaseY - 12.dp.toPx()),
                radius = w * 0.42f
            )

            // Soft aurora glow along top-right moonlit sky
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF8FD3FF).copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.84f, h * 0.22f),
                    radius = w * 0.26f
                ),
                center = Offset(w * 0.84f, h * 0.22f),
                radius = w * 0.26f
            )

            // 2. Twinkling starfield
            stars.forEach { star ->
                val pulse = 0.55f + 0.45f * sin(twinklePhase + star.phase)
                val alpha = (star.baseAlpha * pulse).coerceIn(0.15f, 1f)
                val starColor = if (star.tintWarm) Color(0xFFFFF3CC) else Color(0xFFDFF0FF)
                val cx = star.xFrac * w
                val cy = star.yFrac * h
                val r = star.radiusDp.dp.toPx()
                drawCircle(
                    color = starColor.copy(alpha = alpha * 0.35f),
                    radius = r * 2.2f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = starColor.copy(alpha = alpha),
                    radius = r,
                    center = Offset(cx, cy)
                )
            }

            // Delicate decorative winter crescent moon tucked subtly in top-right corner
            val moonCenter = Offset(w * 0.90f, h * 0.27f)
            val moonR = 9.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF5D6).copy(alpha = 0.28f), Color.Transparent),
                    center = moonCenter,
                    radius = moonR * 2.6f
                ),
                center = moonCenter,
                radius = moonR * 2.6f
            )
            drawCircle(
                color = Color(0xFFFFF3C7).copy(alpha = 0.82f),
                radius = moonR,
                center = moonCenter
            )
            drawCircle(
                color = Color(0xFF061634),
                radius = moonR * 0.86f,
                center = Offset(moonCenter.x - moonR * 0.36f, moonCenter.y - moonR * 0.20f)
            )

            // 3. Soft glowing snow-covered rolling hills (matching sample aesthetic)
            val backHillPath = Path().apply {
                moveTo(0f, h)
                lineTo(0f, horizonBaseY - 12.dp.toPx())
                cubicTo(
                    w * 0.22f, horizonBaseY - 22.dp.toPx(),
                    w * 0.38f, horizonBaseY - 4.dp.toPx(),
                    w * 0.56f, horizonBaseY - 15.dp.toPx()
                )
                cubicTo(
                    w * 0.74f, horizonBaseY - 26.dp.toPx(),
                    w * 0.88f, horizonBaseY - 8.dp.toPx(),
                    w, horizonBaseY - 16.dp.toPx()
                )
                lineTo(w, h)
                close()
            }
            drawPath(
                path = backHillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFEAF5FF).copy(alpha = 0.78f),
                        Color(0xFF7FAAD8).copy(alpha = 0.38f),
                        Color(0xFF0B2550)
                    ),
                    startY = horizonBaseY - 26.dp.toPx(),
                    endY = h
                )
            )

            val frontHillPath = Path().apply {
                moveTo(0f, h)
                lineTo(0f, horizonBaseY - 4.dp.toPx())
                cubicTo(
                    w * 0.18f, horizonBaseY - 12.dp.toPx(),
                    w * 0.42f, horizonBaseY - 20.dp.toPx(),
                    w * 0.55f, horizonBaseY - 10.dp.toPx()
                )
                cubicTo(
                    w * 0.72f, horizonBaseY + 2.dp.toPx(),
                    w * 0.86f, horizonBaseY - 11.dp.toPx(),
                    w, horizonBaseY - 3.dp.toPx()
                )
                lineTo(w, h)
                close()
            }
            drawPath(
                path = frontHillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF).copy(alpha = 0.92f),
                        Color(0xFFD5E9FF).copy(alpha = 0.65f),
                        Color(0xFF143566).copy(alpha = 0.55f)
                    ),
                    startY = horizonBaseY - 20.dp.toPx(),
                    endY = h
                )
            )

            // 4. Snow-dusted evergreen pine trees (twin center cluster + left & right edge trees)
            drawSnowPineTree(
                centerX = w * 0.468f,
                baseY = horizonBaseY - 10.dp.toPx(),
                height = 24.dp.toPx(),
                width = 16.dp.toPx(),
                alpha = 0.95f
            )
            drawSnowPineTree(
                centerX = w * 0.525f,
                baseY = horizonBaseY - 9.dp.toPx(),
                height = 28.dp.toPx(),
                width = 19.dp.toPx(),
                alpha = 0.98f
            )
            // Left framing pine
            drawSnowPineTree(
                centerX = w * 0.025f,
                baseY = horizonBaseY + 4.dp.toPx(),
                height = 56.dp.toPx(),
                width = 36.dp.toPx(),
                alpha = 0.96f
            )
            drawSnowPineTree(
                centerX = w * 0.095f,
                baseY = horizonBaseY + 1.dp.toPx(),
                height = 30.dp.toPx(),
                width = 20.dp.toPx(),
                alpha = 0.85f
            )
            // Right framing pine
            drawSnowPineTree(
                centerX = w * 0.975f,
                baseY = horizonBaseY + 4.dp.toPx(),
                height = 54.dp.toPx(),
                width = 36.dp.toPx(),
                alpha = 0.96f
            )
            drawSnowPineTree(
                centerX = w * 0.905f,
                baseY = horizonBaseY + 1.dp.toPx(),
                height = 28.dp.toPx(),
                width = 19.dp.toPx(),
                alpha = 0.84f
            )

            // 5. Santa Claus + Sleigh + 3 Galloping Reindeer + trailing "Wish You Merry Christmas" Flag
            val sceneHeightPx = sceneHeightBelowBar.toPx()
            val bandTopY = (h - sceneHeightPx).coerceAtLeast(h * 0.45f)
            val flightBaseY = bandTopY + sceneHeightPx * 0.48f
            val sleighBob = sin(gallopPhase) * 3.0.dp.toPx()

            val bannerPaddingH = 11.dp.toPx()
            val flagW = measuredBanner.size.width + bannerPaddingH * 2f + 12.dp.toPx()
            val flagH = measuredBanner.size.height + 8.dp.toPx()
            val cordLen = 14.dp.toPx()
            val sleighBodyW = 46.dp.toPx()
            val reindeerSpan = 90.dp.toPx()
            val totalTrainW = flagW + cordLen + sleighBodyW + reindeerSpan

            // Glide cleanly from fully off-screen left to fully off-screen right
            val startX = -totalTrainW - 24.dp.toPx()
            val endX = w + 24.dp.toPx()
            val trainLeftX = startX + (endX - startX) * sleighProgress
            val sleighRearX = trainLeftX + flagW + cordLen
            val sleighCenterY = flightBaseY + sleighBob

            // Golden magic stardust trail streaming behind the banner
            drawStardustTrail(
                originX = trainLeftX,
                originY = sleighCenterY - 1.dp.toPx(),
                sparkles = sparkles,
                twinklePhase = twinklePhase
            )

            // Trailing waving crimson & gold flag banner ("Wish You Merry Christmas")
            drawMerryChristmasBanner(
                leftX = trainLeftX,
                centerY = sleighCenterY - 1.5.dp.toPx(),
                flagW = flagW,
                flagH = flagH,
                sleighRearX = sleighRearX,
                sleighAnchorY = sleighCenterY - 2.dp.toPx(),
                wavePhase = gallopPhase,
                textMeasurer = textMeasurer,
                measuredText = measuredBanner,
                text = bannerText,
                style = bannerStyle
            )

            // Santa Claus & ornate crimson sleigh
            drawSantaAndSleigh(
                rearX = sleighRearX,
                baseY = sleighCenterY + 6.dp.toPx(),
                gallopPhase = gallopPhase
            )

            // Harness lines & 3 galloping reindeer (Rudolph leads with glowing red nose!)
            val reinsStart = Offset(sleighRearX + 36.dp.toPx(), sleighCenterY - 2.dp.toPx())
            val reindeerBasePositions = listOf(
                Triple(sleighRearX + 58.dp.toPx(), sleighCenterY + 3.dp.toPx() + sin(gallopPhase + 0.4f) * 2.2.dp.toPx(), false),
                Triple(sleighRearX + 86.dp.toPx(), sleighCenterY + 1.dp.toPx() + sin(gallopPhase + 1.2f) * 2.5.dp.toPx(), false),
                Triple(sleighRearX + 114.dp.toPx(), sleighCenterY - 1.dp.toPx() + sin(gallopPhase + 2.0f) * 2.8.dp.toPx(), true)
            )
            val harnessPath = Path().apply {
                moveTo(reinsStart.x, reinsStart.y)
                reindeerBasePositions.forEach { (rx, ry, _) ->
                    lineTo(rx + 6.dp.toPx(), ry - 6.dp.toPx())
                }
            }
            drawPath(
                path = harnessPath,
                color = Color(0xFFFFD56B).copy(alpha = 0.85f),
                style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
            )
            reindeerBasePositions.forEachIndexed { idx, (rx, ry, isRudolph) ->
                drawGallopingReindeer(
                    centerX = rx,
                    baseY = ry,
                    stridePhase = gallopPhase + idx * 0.9f,
                    isRudolph = isRudolph
                )
            }

            // 6. Multi-depth falling snow (drifting smoothly across status bar, title & horizon)
            snowflakes.forEach { flake ->
                val yNorm = (flake.yStart + snowPhase * flake.speed) % 1f
                val yPx = yNorm * h
                val drift = sin((yNorm * 2f * PI.toFloat() * flake.driftFreq) + flake.phase) * flake.driftAmpDp.dp.toPx()
                val xPx = ((flake.xFrac * w) + drift + w) % w
                val edgeFade = when {
                    yNorm < 0.06f -> yNorm / 0.06f
                    yNorm > 0.92f -> (1f - yNorm) / 0.08f
                    else -> 1f
                }
                val finalAlpha = (flake.alpha * edgeFade).coerceIn(0f, 1f)
                val r = flake.radiusDp.dp.toPx()
                if (flake.isCrystal) {
                    drawCrystalSnowflake(
                        center = Offset(xPx, yPx),
                        radius = r,
                        alpha = finalAlpha,
                        rotationDeg = (snowPhase * 120f + flake.phase * 40f)
                    )
                } else {
                    drawCircle(
                        color = Color.White.copy(alpha = finalAlpha * 0.28f),
                        radius = r * 1.9f,
                        center = Offset(xPx, yPx)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = finalAlpha),
                        radius = r,
                        center = Offset(xPx, yPx)
                    )
                }
            }

            // Subtle dark scrim near top edge so white status-bar icons & UChat text stay crisp
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF010510).copy(alpha = 0.48f),
                        Color(0xFF010510).copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = h * 0.62f
                )
            )

            // Optional crisp frosted lower edge
            if (bottomFadeColor.alpha > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, bottomFadeColor.copy(alpha = 0.20f)),
                        startY = h - 6.dp.toPx(),
                        endY = h
                    )
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            content()
            Spacer(modifier = Modifier.height(sceneHeightBelowBar))
        }
    }
}

private fun DrawScope.drawCrystalSnowflake(
    center: Offset,
    radius: Float,
    alpha: Float,
    rotationDeg: Float
) {
    rotate(degrees = rotationDeg, pivot = center) {
        val stroke = (radius * 0.19f).coerceAtLeast(0.8f)
        val color = Color(0xFFEBF6FF).copy(alpha = alpha)
        for (i in 0 until 6) {
            val angle = i * (PI / 3.0)
            val dx = cos(angle).toFloat() * radius
            val dy = sin(angle).toFloat() * radius
            drawLine(
                color = color,
                start = center,
                end = Offset(center.x + dx, center.y + dy),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            val branchDist = radius * 0.58f
            val branchLen = radius * 0.30f
            val bx = center.x + cos(angle).toFloat() * branchDist
            val by = center.y + sin(angle).toFloat() * branchDist
            for (side in listOf(-1f, 1f)) {
                val bAngle = angle + side * (PI / 4.2)
                drawLine(
                    color = color,
                    start = Offset(bx, by),
                    end = Offset(
                        bx + cos(bAngle).toFloat() * branchLen,
                        by + sin(bAngle).toFloat() * branchLen
                    ),
                    strokeWidth = stroke * 0.8f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

private fun DrawScope.drawSnowPineTree(
    centerX: Float,
    baseY: Float,
    height: Float,
    width: Float,
    alpha: Float
) {
    // Trunk
    drawRect(
        color = Color(0xFF1F2B3D).copy(alpha = alpha),
        topLeft = Offset(centerX - width * 0.08f, baseY - height * 0.10f),
        size = Size(width * 0.16f, height * 0.14f)
    )

    // 4 layered pine tiers with bright snow-dusted tops
    val tiers = listOf(
        Triple(0.06f, 0.42f, 0.52f),
        Triple(0.28f, 0.62f, 0.42f),
        Triple(0.50f, 0.80f, 0.32f),
        Triple(0.70f, 1.00f, 0.21f)
    )
    tiers.forEach { (bottomFrac, topFrac, halfWFrac) ->
        val yBottom = baseY - height * bottomFrac
        val yTop = baseY - height * topFrac
        val hw = width * halfWFrac
        val tierPath = Path().apply {
            moveTo(centerX, yTop)
            lineTo(centerX - hw, yBottom)
            quadraticTo(centerX, yBottom + height * 0.04f, centerX + hw, yBottom)
            close()
        }
        drawPath(
            path = tierPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF1B5A7A).copy(alpha = alpha),
                    Color(0xFF0A2A43).copy(alpha = alpha)
                ),
                startY = yTop,
                endY = yBottom
            )
        )
        // Bright snow frosting cap on upper slope of each tier
        val snowCapPath = Path().apply {
            moveTo(centerX, yTop)
            lineTo(centerX - hw * 0.78f, yTop + (yBottom - yTop) * 0.56f)
            lineTo(centerX - hw * 0.26f, yTop + (yBottom - yTop) * 0.44f)
            lineTo(centerX, yTop + (yBottom - yTop) * 0.62f)
            lineTo(centerX + hw * 0.28f, yTop + (yBottom - yTop) * 0.42f)
            lineTo(centerX + hw * 0.78f, yTop + (yBottom - yTop) * 0.56f)
            close()
        }
        drawPath(
            path = snowCapPath,
            color = Color(0xFFEAF6FF).copy(alpha = alpha * 0.90f)
        )
    }
}

private fun DrawScope.drawStardustTrail(
    originX: Float,
    originY: Float,
    sparkles: List<SparkleSeed>,
    twinklePhase: Float
) {
    val trailLen = 84.dp.toPx()
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, Color(0xFFFFD970).copy(alpha = 0.28f)),
            startX = originX - trailLen,
            endX = originX + 2.dp.toPx()
        ),
        start = Offset(originX - trailLen, originY),
        end = Offset(originX + 2.dp.toPx(), originY),
        strokeWidth = 6.dp.toPx(),
        cap = StrokeCap.Round
    )
    sparkles.forEach { sp ->
        val dist = sp.offsetX.dp.toPx() * 0.58f
        val x = originX - dist
        val y = originY + sp.offsetY.dp.toPx() * 0.65f + sin(twinklePhase + sp.phase) * 2.dp.toPx()
        val a = (0.35f + 0.65f * (0.5f + 0.5f * sin(twinklePhase * 1.4f + sp.phase))) *
            (1f - (dist / trailLen).coerceIn(0f, 1f))
        if (a > 0.05f) {
            drawCircle(
                color = Color(0xFFFFE590).copy(alpha = a),
                radius = sp.sizeDp.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}

private fun DrawScope.drawMerryChristmasBanner(
    leftX: Float,
    centerY: Float,
    flagW: Float,
    flagH: Float,
    sleighRearX: Float,
    sleighAnchorY: Float,
    wavePhase: Float,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    measuredText: androidx.compose.ui.text.TextLayoutResult,
    text: String,
    style: TextStyle
) {
    val halfH = flagH / 2f
    val rightX = leftX + flagW
    val waveLeft = sin(wavePhase) * 2.4.dp.toPx()
    val waveMid = sin(wavePhase + 1.2f) * 1.8.dp.toPx()
    val notchX = leftX + 10.dp.toPx()

    // Two taut golden tow cords connecting the right banner corners to Santa's sleigh
    val cordColor = Color(0xFFFFD86B).copy(alpha = 0.92f)
    drawLine(
        color = cordColor,
        start = Offset(rightX - 1.dp.toPx(), centerY - halfH * 0.56f),
        end = Offset(sleighRearX + 4.dp.toPx(), sleighAnchorY),
        strokeWidth = 1.2.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = cordColor,
        start = Offset(rightX - 1.dp.toPx(), centerY + halfH * 0.56f),
        end = Offset(sleighRearX + 4.dp.toPx(), sleighAnchorY + 3.dp.toPx()),
        strokeWidth = 1.2.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Soft golden glow behind the crimson banner
    val bannerPath = Path().apply {
        moveTo(leftX, centerY - halfH + waveLeft)
        quadraticTo(leftX + flagW * 0.5f, centerY - halfH + waveMid, rightX, centerY - halfH * 0.88f)
        lineTo(rightX, centerY + halfH * 0.88f)
        quadraticTo(leftX + flagW * 0.5f, centerY + halfH + waveMid, leftX, centerY + halfH + waveLeft)
        // Festive swallowtail notch on trailing left edge
        lineTo(notchX, centerY + waveLeft * 0.8f)
        close()
    }
    drawPath(
        path = bannerPath,
        color = Color(0xFF000000).copy(alpha = 0.35f)
    )
    drawPath(
        path = bannerPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFFA8040C),
                Color(0xFFD9141C),
                Color(0xFFB50712)
            ),
            startX = leftX,
            endX = rightX
        )
    )
    drawPath(
        path = bannerPath,
        color = Color(0xFFFFD86B),
        style = Stroke(width = 1.25.dp.toPx(), join = StrokeJoin.Round)
    )

    // Subtle tiny vertical gold baton pole at the leading edge
    drawLine(
        color = Color(0xFFFFE599),
        start = Offset(rightX, centerY - halfH * 0.96f),
        end = Offset(rightX, centerY + halfH * 0.96f),
        strokeWidth = 1.8.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Crisp centered "Wish You Merry Christmas" text inside the waving banner
    val textX = leftX + 12.dp.toPx() + (flagW - 16.dp.toPx() - measuredText.size.width) / 2f
    val textY = centerY - measuredText.size.height / 2f + waveMid * 0.45f
    drawText(
        textMeasurer = textMeasurer,
        text = text,
        topLeft = Offset(textX + 0.6.dp.toPx(), textY + 0.8.dp.toPx()),
        style = style.copy(color = Color(0xFF3E0003).copy(alpha = 0.65f))
    )
    drawText(
        textMeasurer = textMeasurer,
        text = text,
        topLeft = Offset(textX, textY),
        style = style
    )
}

private fun DrawScope.drawSantaAndSleigh(
    rearX: Float,
    baseY: Float,
    gallopPhase: Float
) {
    val runnerY = baseY + 5.dp.toPx()
    val gold = Color(0xFFFFD66B)
    val darkGold = Color(0xFFC9932A)
    val red = Color(0xFFE0161E)
    val darkRed = Color(0xFF9E060E)

    // Overflowing festive toy sack on the back of the sleigh
    drawCircle(
        color = Color(0xFF7D4E2D),
        radius = 8.dp.toPx(),
        center = Offset(rearX + 11.dp.toPx(), baseY - 7.dp.toPx())
    )
    // Tiny gift boxes poking out
    drawRoundRect(
        color = Color(0xFF15A36A),
        topLeft = Offset(rearX + 6.dp.toPx(), baseY - 17.dp.toPx()),
        size = Size(5.5.dp.toPx(), 5.5.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx())
    )
    drawRoundRect(
        color = gold,
        topLeft = Offset(rearX + 12.dp.toPx(), baseY - 18.dp.toPx()),
        size = Size(5.dp.toPx(), 5.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx())
    )

    // Santa Claus torso, fluffy beard, face & iconic red hat with bobbing pom-pom
    val santaX = rearX + 24.dp.toPx()
    // Red coat body
    drawCircle(
        color = red,
        radius = 7.dp.toPx(),
        center = Offset(santaX, baseY - 7.dp.toPx())
    )
    // White fur collar trim
    drawLine(
        color = Color.White,
        start = Offset(santaX - 5.dp.toPx(), baseY - 12.dp.toPx()),
        end = Offset(santaX + 5.dp.toPx(), baseY - 12.dp.toPx()),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Santa head (facing right)
    val headCenter = Offset(santaX + 1.dp.toPx(), baseY - 16.dp.toPx())
    drawCircle(
        color = Color(0xFFFFD8BE),
        radius = 4.2.dp.toPx(),
        center = headCenter
    )
    // Fluffy white beard blowing slightly back
    drawCircle(
        color = Color.White,
        radius = 3.2.dp.toPx(),
        center = Offset(headCenter.x + 2.2.dp.toPx(), headCenter.y + 2.6.dp.toPx())
    )
    // Red hat curving back with white brim & pom-pom
    val hatBounce = sin(gallopPhase + 0.8f) * 1.4.dp.toPx()
    val hatPath = Path().apply {
        moveTo(headCenter.x - 4.2.dp.toPx(), headCenter.y - 1.5.dp.toPx())
        quadraticTo(
            headCenter.x - 3.dp.toPx(), headCenter.y - 9.dp.toPx(),
            headCenter.x - 9.5.dp.toPx(), headCenter.y - 5.dp.toPx() + hatBounce
        )
        lineTo(headCenter.x + 3.8.dp.toPx(), headCenter.y - 1.8.dp.toPx())
        close()
    }
    drawPath(hatPath, color = red)
    drawLine(
        color = Color.White,
        start = Offset(headCenter.x - 4.2.dp.toPx(), headCenter.y - 1.6.dp.toPx()),
        end = Offset(headCenter.x + 4.2.dp.toPx(), headCenter.y - 1.6.dp.toPx()),
        strokeWidth = 2.2.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color.White,
        radius = 2.dp.toPx(),
        center = Offset(headCenter.x - 9.8.dp.toPx(), headCenter.y - 5.dp.toPx() + hatBounce)
    )

    // Raised red arm holding reins
    drawLine(
        color = red,
        start = Offset(santaX + 4.dp.toPx(), baseY - 9.dp.toPx()),
        end = Offset(rearX + 36.dp.toPx(), baseY - 8.dp.toPx()),
        strokeWidth = 2.8.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Ornate curved crimson sleigh body
    val sleighPath = Path().apply {
        moveTo(rearX + 1.dp.toPx(), baseY - 12.dp.toPx())
        cubicTo(
            rearX - 2.dp.toPx(), baseY - 2.dp.toPx(),
            rearX + 6.dp.toPx(), baseY + 1.5.dp.toPx(),
            rearX + 18.dp.toPx(), baseY + 1.5.dp.toPx()
        )
        lineTo(rearX + 35.dp.toPx(), baseY + 1.5.dp.toPx())
        cubicTo(
            rearX + 43.dp.toPx(), baseY + 1.5.dp.toPx(),
            rearX + 45.dp.toPx(), baseY - 8.dp.toPx(),
            rearX + 38.dp.toPx(), baseY - 10.dp.toPx()
        )
        cubicTo(
            rearX + 34.dp.toPx(), baseY - 5.dp.toPx(),
            rearX + 28.dp.toPx(), baseY - 5.5.dp.toPx(),
            rearX + 19.dp.toPx(), baseY - 5.5.dp.toPx()
        )
        quadraticTo(rearX + 8.dp.toPx(), baseY - 5.5.dp.toPx(), rearX + 1.dp.toPx(), baseY - 12.dp.toPx())
        close()
    }
    drawPath(
        path = sleighPath,
        brush = Brush.verticalGradient(
            colors = listOf(red, darkRed),
            startY = baseY - 12.dp.toPx(),
            endY = baseY + 2.dp.toPx()
        )
    )
    drawPath(
        path = sleighPath,
        color = gold,
        style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round)
    )

    // Golden sleigh runner & vertical struts
    drawLine(
        color = darkGold,
        start = Offset(rearX + 11.dp.toPx(), baseY + 1.dp.toPx()),
        end = Offset(rearX + 11.dp.toPx(), runnerY),
        strokeWidth = 1.8.dp.toPx()
    )
    drawLine(
        color = darkGold,
        start = Offset(rearX + 29.dp.toPx(), baseY + 1.dp.toPx()),
        end = Offset(rearX + 29.dp.toPx(), runnerY),
        strokeWidth = 1.8.dp.toPx()
    )
    val runnerPath = Path().apply {
        moveTo(rearX + 1.dp.toPx(), runnerY)
        lineTo(rearX + 37.dp.toPx(), runnerY)
        cubicTo(
            rearX + 45.dp.toPx(), runnerY,
            rearX + 48.dp.toPx(), runnerY - 7.dp.toPx(),
            rearX + 43.dp.toPx(), runnerY - 9.dp.toPx()
        )
    }
    drawPath(
        path = runnerPath,
        color = gold,
        style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawGallopingReindeer(
    centerX: Float,
    baseY: Float,
    stridePhase: Float,
    isRudolph: Boolean
) {
    val bodyColor = Color(0xFF9E6234)
    val darkBrown = Color(0xFF6E4020)
    val legSwing = sin(stridePhase) * 3.8.dp.toPx()

    val pivotOffset = Offset(centerX, baseY - 6.dp.toPx())

    // Subtle body shadow & chestnut coat silhouette
    withTransform({
        rotate(degrees = sin(stridePhase) * 5f, pivot = pivotOffset)
    }) {
        // Back legs
        drawLine(
            color = darkBrown,
            start = Offset(centerX - 6.dp.toPx(), baseY - 4.dp.toPx()),
            end = Offset(centerX - 9.5.dp.toPx() - legSwing * 0.7f, baseY + 4.dp.toPx()),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = bodyColor,
            start = Offset(centerX - 4.5.dp.toPx(), baseY - 4.dp.toPx()),
            end = Offset(centerX - 6.5.dp.toPx() + legSwing * 0.6f, baseY + 4.5.dp.toPx()),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Front legs
        drawLine(
            color = darkBrown,
            start = Offset(centerX + 4.5.dp.toPx(), baseY - 4.dp.toPx()),
            end = Offset(centerX + 8.5.dp.toPx() + legSwing * 0.8f, baseY + 3.dp.toPx()),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = bodyColor,
            start = Offset(centerX + 6.dp.toPx(), baseY - 4.dp.toPx()),
            end = Offset(centerX + 10.5.dp.toPx() - legSwing * 0.6f, baseY + 3.8.dp.toPx()),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Torso oval
        drawOval(
            color = bodyColor,
            topLeft = Offset(centerX - 8.5.dp.toPx(), baseY - 9.dp.toPx()),
            size = Size(16.5.dp.toPx(), 7.2.dp.toPx())
        )
        // Cream tiny fluffy tail
        drawCircle(
            color = Color(0xFFF6E7D4),
            radius = 1.6.dp.toPx(),
            center = Offset(centerX - 8.8.dp.toPx(), baseY - 7.5.dp.toPx())
        )
        // Red festive collar with tiny golden bell
        drawLine(
            color = Color(0xFFE0161E),
            start = Offset(centerX + 4.8.dp.toPx(), baseY - 9.2.dp.toPx()),
            end = Offset(centerX + 8.4.dp.toPx(), baseY - 5.8.dp.toPx()),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color(0xFFFFD66B),
            radius = 1.1.dp.toPx(),
            center = Offset(centerX + 7.2.dp.toPx(), baseY - 5.4.dp.toPx())
        )

        // Neck & head
        val headX = centerX + 9.8.dp.toPx()
        val headY = baseY - 12.2.dp.toPx()
        drawLine(
            color = bodyColor,
            start = Offset(centerX + 5.8.dp.toPx(), baseY - 6.8.dp.toPx()),
            end = Offset(headX - 1.dp.toPx(), headY + 1.dp.toPx()),
            strokeWidth = 3.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawOval(
            color = bodyColor,
            topLeft = Offset(headX - 2.2.dp.toPx(), headY - 2.2.dp.toPx()),
            size = Size(6.8.dp.toPx(), 4.2.dp.toPx())
        )

        // Branching antlers
        val antlerColor = Color(0xFFE6C89E)
        val antlerStroke = 1.1.dp.toPx()
        drawLine(
            color = antlerColor,
            start = Offset(headX + 0.2.dp.toPx(), headY - 1.6.dp.toPx()),
            end = Offset(headX - 3.6.dp.toPx(), headY - 7.4.dp.toPx()),
            strokeWidth = antlerStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = antlerColor,
            start = Offset(headX - 1.6.dp.toPx(), headY - 4.5.dp.toPx()),
            end = Offset(headX + 1.2.dp.toPx(), headY - 6.8.dp.toPx()),
            strokeWidth = antlerStroke * 0.9f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = antlerColor,
            start = Offset(headX + 1.2.dp.toPx(), headY - 1.8.dp.toPx()),
            end = Offset(headX - 0.6.dp.toPx(), headY - 6.8.dp.toPx()),
            strokeWidth = antlerStroke * 0.9f,
            cap = StrokeCap.Round
        )

        // Rudolph's glowing red nose!
        val noseCenter = Offset(headX + 4.8.dp.toPx(), headY - 0.2.dp.toPx())
        if (isRudolph) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF3B3B).copy(alpha = 0.85f), Color.Transparent),
                    center = noseCenter,
                    radius = 5.5.dp.toPx()
                ),
                center = noseCenter,
                radius = 5.5.dp.toPx()
            )
            drawCircle(
                color = Color(0xFFFF2424),
                radius = 1.7.dp.toPx(),
                center = noseCenter
            )
        } else {
            drawCircle(
                color = Color(0xFF2B170D),
                radius = 1.1.dp.toPx(),
                center = noseCenter
            )
        }
    }
}
