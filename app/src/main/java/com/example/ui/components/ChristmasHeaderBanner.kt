package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class StarGlintSeed(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val phase: Float,
    val baseAlpha: Float
)

private data class IceCrystalSeed(
    val xFrac: Float,
    val yStart: Float,
    val speed: Float,
    val radiusDp: Float,
    val driftAmpDp: Float,
    val driftFreq: Float,
    val spinSpeed: Float,
    val phase: Float,
    val alpha: Float,
    val archetype: Int
)

private data class TrailSparkleSeed(
    val xFrac: Float,
    val yOffsetDp: Float,
    val sizeDp: Float,
    val phase: Float
)

/**
 * Premium animated Christmas winter header spanning seamlessly behind the Android status bar,
 * the "UChat" top bar row, and the scenic snowy horizon below where Santa Claus glides in his
 * ornate sleigh with three reindeer pulling a waving single-line "Wish You Merry Christmas" banner.
 *
 * Uses studio-illustrated raster artwork for the snowy pine night landscape and Santa/reindeer
 * sprite, layered with true 6-fold geometric ice-crystal snowflakes (no white circles/dots) and
 * GPU-translated animation with unbounded text layout so the banner never wraps or crashes at
 * screen edges.
 */
@Composable
fun ChristmasHeaderContainer(
    modifier: Modifier = Modifier,
    sceneHeightBelowBar: Dp = 74.dp,
    bottomFadeColor: Color = Color.Transparent,
    content: @Composable ColumnScope.() -> Unit
) {
    val starGlints = remember {
        val rng = Random(20261224)
        List(16) {
            StarGlintSeed(
                xFrac = 0.04f + rng.nextFloat() * 0.92f,
                yFrac = 0.05f + rng.nextFloat() * 0.44f,
                radiusDp = 1.8f + rng.nextFloat() * 2.1f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                baseAlpha = 0.30f + rng.nextFloat() * 0.48f
            )
        }
    }

    val iceCrystals = remember {
        val rng = Random(12252026)
        List(28) { idx ->
            IceCrystalSeed(
                xFrac = rng.nextFloat(),
                yStart = rng.nextFloat(),
                speed = 0.42f + rng.nextFloat() * 0.72f,
                radiusDp = when {
                    idx < 6 -> 6.2f + rng.nextFloat() * 2.4f   // Foreground crisp ornate dendrites
                    idx < 16 -> 3.8f + rng.nextFloat() * 2.0f  // Mid-depth star crystals
                    else -> 2.4f + rng.nextFloat() * 1.4f      // Distant fine ice prisms
                },
                driftAmpDp = 4f + rng.nextFloat() * 11f,
                driftFreq = 0.7f + rng.nextFloat() * 1.1f,
                spinSpeed = (if (rng.nextBoolean()) 1f else -1f) * (35f + rng.nextFloat() * 85f),
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = when {
                    idx < 6 -> 0.72f + rng.nextFloat() * 0.24f
                    idx < 16 -> 0.50f + rng.nextFloat() * 0.30f
                    else -> 0.34f + rng.nextFloat() * 0.28f
                },
                archetype = idx % 4
            )
        }
    }

    val trailSparkles = remember {
        val rng = Random(7772026)
        List(14) {
            TrailSparkleSeed(
                xFrac = rng.nextFloat(),
                yOffsetDp = (rng.nextFloat() - 0.5f) * 20f,
                sizeDp = 1.8f + rng.nextFloat() * 2.2f,
                phase = rng.nextFloat() * (2f * PI.toFloat())
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "christmas_header_premium")
    val snowPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "snow_phase"
    )
    val sleighProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 13_500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sleigh_progress"
    )
    val twinklePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "twinkle_phase"
    )
    val flightWave by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "flight_wave"
    )

    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
            .clipToBounds()
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }

        // 1. High-resolution painted winter night sky & snow-frosted pine hills
        Image(
            painter = painterResource(id = R.drawable.img_christmas_night_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.BottomCenter,
            modifier = Modifier.matchParentSize()
        )

        // 2. Subtle dark readability scrim over status bar & title + delicate lower edge blend
        Canvas(modifier = Modifier.matchParentSize()) {
            val h = size.height
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF010612).copy(alpha = 0.50f),
                        Color(0xFF020B1F).copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = h * 0.58f
                )
            )

            // Delicate twinkling 4-point diamond star glints in upper sky (no round white blobs)
            starGlints.forEach { star ->
                val pulse = 0.45f + 0.55f * sin(twinklePhase + star.phase)
                val alpha = (star.baseAlpha * pulse).coerceIn(0.12f, 0.92f)
                drawFourPointStar(
                    center = Offset(star.xFrac * size.width, star.yFrac * h),
                    radius = star.radiusDp.dp.toPx() * (0.78f + 0.25f * pulse),
                    color = Color(0xFFE9F5FF).copy(alpha = alpha)
                )
            }

            if (bottomFadeColor.alpha > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            bottomFadeColor.copy(alpha = 0.16f)
                        ),
                        startY = h - 7.dp.toPx(),
                        endY = h
                    )
                )
            }
        }

        // 3. Foreground content ("UChat" top bar row + scenic Santa & banner track directly below)
        Column(modifier = Modifier.fillMaxWidth()) {
            content()

            // Dedicated scenic track directly below "UChat" and above the snowy hills
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sceneHeightBelowBar)
                    .clipToBounds(),
                contentAlignment = Alignment.CenterStart
            ) {
                // Sprite dimensions match the exact cropped aspect ratio (901 x 291)
                val spriteHeight = 62.dp
                val spriteWidth = 192.dp
                val trailWidth = 44.dp
                val bannerWidth = 176.dp
                val cordWidth = 16.dp
                val totalTrainWidthDp = trailWidth + bannerWidth + cordWidth + spriteWidth
                val totalTrainWidthPx = with(density) { totalTrainWidthDp.toPx() }
                val edgePadPx = with(density) { 28.dp.toPx() }

                val startX = -totalTrainWidthPx - edgePadPx
                val endX = containerWidthPx + edgePadPx
                val translateX = startX + (endX - startX) * sleighProgress
                val bobYPx = with(density) { (sin(flightWave) * 3.0f).dp.toPx() }
                val pitchDeg = sin(flightWave - 0.6f) * 1.4f

                // Unbounded horizontal row so banner text NEVER wraps or crashes at screen edges
                Row(
                    modifier = Modifier
                        .wrapContentWidth(unbounded = true, align = Alignment.Start)
                        .graphicsLayer {
                            translationX = translateX
                            translationY = bobYPx
                            rotationZ = pitchDeg
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Subtle golden diamond stardust trailing behind the banner
                    Canvas(
                        modifier = Modifier
                            .width(trailWidth)
                            .height(34.dp)
                    ) {
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, Color(0xFFFFDA75).copy(alpha = 0.24f)),
                                startX = 0f,
                                endX = size.width
                            ),
                            start = Offset(0f, size.height * 0.5f),
                            end = Offset(size.width, size.height * 0.5f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        trailSparkles.forEach { sp ->
                            val x = sp.xFrac * size.width
                            val y = size.height * 0.5f + sp.yOffsetDp.dp.toPx() +
                                sin(twinklePhase + sp.phase) * 1.6.dp.toPx()
                            val fade = (sp.xFrac * 1.15f).coerceIn(0.05f, 1f)
                            val pulse = 0.45f + 0.55f * sin(twinklePhase * 1.5f + sp.phase)
                            drawFourPointStar(
                                center = Offset(x, y),
                                radius = sp.sizeDp.dp.toPx() * pulse,
                                color = Color(0xFFFFE7A0).copy(alpha = (fade * pulse).coerceIn(0f, 0.9f))
                            )
                        }
                    }

                    // Waving crimson-and-gold silk ribbon banner with crisp single-line Compose Text
                    Box(
                        modifier = Modifier
                            .width(bannerWidth)
                            .height(30.dp)
                            .graphicsLayer {
                                translationY = sin(flightWave + 0.9f) * 1.4.dp.toPx()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val w = size.width
                            val h = size.height
                            val topWave = sin(flightWave) * 1.8.dp.toPx()
                            val midWave = sin(flightWave + 1.3f) * 1.6.dp.toPx()
                            val notchX = 11.dp.toPx()

                            val ribbonPath = Path().apply {
                                moveTo(0f, 3.dp.toPx() + topWave)
                                quadraticTo(w * 0.5f, 1.dp.toPx() + midWave, w, 3.5.dp.toPx())
                                lineTo(w, h - 3.5.dp.toPx())
                                quadraticTo(w * 0.5f, h - 1.dp.toPx() + midWave, 0f, h - 3.dp.toPx() + topWave)
                                lineTo(notchX, h * 0.5f + topWave * 0.7f)
                                close()
                            }
                            drawPath(path = ribbonPath, color = Color(0xFF000000).copy(alpha = 0.40f))
                            drawPath(
                                path = ribbonPath,
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF8C0610),
                                        Color(0xFFD61922),
                                        Color(0xFFAC0915)
                                    ),
                                    startX = 0f,
                                    endX = w
                                )
                            )
                            drawPath(
                                path = ribbonPath,
                                color = Color(0xFFFFDA75),
                                style = Stroke(width = 1.25.dp.toPx(), join = StrokeJoin.Round)
                            )
                            // Thin gold leading baton edge
                            drawLine(
                                color = Color(0xFFFFEAB0),
                                start = Offset(w - 1.dp.toPx(), 2.dp.toPx()),
                                end = Offset(w - 1.dp.toPx(), h - 2.dp.toPx()),
                                strokeWidth = 1.8.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        Text(
                            text = "Wish You Merry Christmas",
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(
                                color = Color(0xFFFFF8E1),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.2.sp,
                                shadow = Shadow(
                                    color = Color(0xCC3A0005),
                                    offset = Offset(0f, 1.5f),
                                    blurRadius = 3f
                                )
                            ),
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp)
                        )
                    }

                    // Taut golden tow cords linking banner baton directly to Santa's carved sleigh back
                    Canvas(
                        modifier = Modifier
                            .width(cordWidth)
                            .height(34.dp)
                    ) {
                        val cordColor = Color(0xFFFFDC7A).copy(alpha = 0.92f)
                        val rightAnchorY = size.height * 0.50f
                        drawLine(
                            color = cordColor,
                            start = Offset(0f, 7.dp.toPx()),
                            end = Offset(size.width + 6.dp.toPx(), rightAnchorY - 1.dp.toPx()),
                            strokeWidth = 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = cordColor,
                            start = Offset(0f, size.height - 7.dp.toPx()),
                            end = Offset(size.width + 6.dp.toPx(), rightAnchorY + 2.dp.toPx()),
                            strokeWidth = 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Studio-illustrated 3D Santa Claus, carved sleigh & 3 leaping reindeer sprite
                    Box(
                        modifier = Modifier
                            .width(spriteWidth)
                            .height(spriteHeight)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_christmas_santa_sleigh),
                            contentDescription = "Santa Claus riding his sleigh with reindeer",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.matchParentSize()
                        )
                        // Subtle pulsing golden-red sparkle on Rudolph's leading nose
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val pulse = 0.65f + 0.35f * sin(twinklePhase * 2.2f)
                            val noseCenter = Offset(size.width * 0.968f, size.height * 0.275f)
                            drawFourPointStar(
                                center = noseCenter,
                                radius = 5.5.dp.toPx() * pulse,
                                color = Color(0xFFFF7A59).copy(alpha = 0.55f * pulse)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }

        // 4. Actual crystalline freezing snowflakes drifting gently across the entire header
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            iceCrystals.forEach { flake ->
                val yNorm = (flake.yStart + snowPhase * flake.speed) % 1f
                val yPx = yNorm * h
                val drift = sin((yNorm * 2f * PI.toFloat() * flake.driftFreq) + flake.phase) *
                    flake.driftAmpDp.dp.toPx()
                val xPx = ((flake.xFrac * w) + drift + w) % w
                val edgeFade = when {
                    yNorm < 0.08f -> yNorm / 0.08f
                    yNorm > 0.88f -> (1f - yNorm) / 0.12f
                    else -> 1f
                }
                val finalAlpha = (flake.alpha * edgeFade).coerceIn(0f, 1f)
                if (finalAlpha > 0.02f) {
                    drawFreezingIceCrystal(
                        center = Offset(xPx, yPx),
                        radius = flake.radiusDp.dp.toPx(),
                        alpha = finalAlpha,
                        rotationDeg = (snowPhase * flake.spinSpeed) + (flake.phase * 40f),
                        archetype = flake.archetype
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: Color
) {
    if (radius <= 0.4f) return
    val inner = radius * 0.22f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

/**
 * Draws crisp, true 6-fold hexagonal freezing ice-crystal snowflakes in 4 distinct natural
 * crystal archetypes (fern dendrite, stellar star crystal, hexagonal frost plate, ice needles).
 */
private fun DrawScope.drawFreezingIceCrystal(
    center: Offset,
    radius: Float,
    alpha: Float,
    rotationDeg: Float,
    archetype: Int
) {
    rotate(degrees = rotationDeg, pivot = center) {
        val primaryColor = Color(0xFFEAF7FF).copy(alpha = alpha)
        val frostTint = Color(0xFFAADFFF).copy(alpha = alpha * 0.78f)
        val stroke = (radius * 0.135f).coerceIn(0.65f, 1.35f)
        val thinStroke = (stroke * 0.78f).coerceAtLeast(0.55f)

        when (archetype) {
            0 -> {
                // Classic Fern Dendrite: 6 main arms + 2 tiered chevron side-branch pairs + frost ring
                val hexR = radius * 0.26f
                drawHexagonOutline(center, hexR, frostTint, thinStroke)
                for (i in 0 until 6) {
                    val angle = i * (PI / 3.0)
                    val tip = Offset(
                        center.x + cos(angle).toFloat() * radius,
                        center.y + sin(angle).toFloat() * radius
                    )
                    drawLine(primaryColor, center, tip, strokeWidth = stroke, cap = StrokeCap.Round)

                    // Inner & outer V-branches
                    drawBranchPair(center, angle, radius * 0.44f, radius * 0.34f, frostTint, thinStroke, 0.78)
                    drawBranchPair(center, angle, radius * 0.72f, radius * 0.24f, primaryColor, thinStroke, 0.72)
                }
            }
            1 -> {
                // Stellar Star Crystal: crisp inner hexagon + sharp arms + diamond side tips
                val innerHex = radius * 0.36f
                drawHexagonOutline(center, innerHex, frostTint, thinStroke)
                for (i in 0 until 6) {
                    val angle = i * (PI / 3.0)
                    val tip = Offset(
                        center.x + cos(angle).toFloat() * radius,
                        center.y + sin(angle).toFloat() * radius
                    )
                    drawLine(primaryColor, center, tip, strokeWidth = stroke, cap = StrokeCap.Round)
                    drawBranchPair(center, angle, radius * 0.60f, radius * 0.28f, primaryColor, thinStroke, 0.68)

                    // Tiny angled spur between main arms
                    val midAngle = angle + (PI / 6.0)
                    val spurTip = Offset(
                        center.x + cos(midAngle).toFloat() * (radius * 0.56f),
                        center.y + sin(midAngle).toFloat() * (radius * 0.56f)
                    )
                    drawLine(frostTint, center, spurTip, strokeWidth = thinStroke * 0.85f, cap = StrokeCap.Round)
                }
            }
            2 -> {
                // Hexagonal Frost Plate: outer & inner hollow ice hexagons + delicate radiating spears
                drawHexagonOutline(center, radius * 0.58f, primaryColor, stroke * 0.92f)
                drawHexagonOutline(center, radius * 0.28f, frostTint, thinStroke)
                for (i in 0 until 6) {
                    val angle = i * (PI / 3.0)
                    val tip = Offset(
                        center.x + cos(angle).toFloat() * radius,
                        center.y + sin(angle).toFloat() * radius
                    )
                    drawLine(primaryColor, center, tip, strokeWidth = stroke * 0.9f, cap = StrokeCap.Round)
                    drawBranchPair(center, angle, radius * 0.76f, radius * 0.22f, frostTint, thinStroke, 0.82)
                }
            }
            else -> {
                // Delicate Freezing Ice Needle Star (fine sharp distant crystal)
                for (i in 0 until 6) {
                    val angle = i * (PI / 3.0)
                    val tip = Offset(
                        center.x + cos(angle).toFloat() * radius,
                        center.y + sin(angle).toFloat() * radius
                    )
                    drawLine(primaryColor, center, tip, strokeWidth = stroke * 0.88f, cap = StrokeCap.Round)
                    drawBranchPair(center, angle, radius * 0.64f, radius * 0.26f, frostTint, thinStroke, 0.74)
                }
            }
        }
    }
}

private fun DrawScope.drawBranchPair(
    origin: Offset,
    angleRad: Double,
    distFromCenter: Float,
    branchLen: Float,
    color: Color,
    strokeWidth: Float,
    spreadRad: Double
) {
    val bx = origin.x + cos(angleRad).toFloat() * distFromCenter
    val by = origin.y + sin(angleRad).toFloat() * distFromCenter
    val base = Offset(bx, by)
    val leftAngle = angleRad - spreadRad
    val rightAngle = angleRad + spreadRad
    drawLine(
        color = color,
        start = base,
        end = Offset(
            bx + cos(leftAngle).toFloat() * branchLen,
            by + sin(leftAngle).toFloat() * branchLen
        ),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = base,
        end = Offset(
            bx + cos(rightAngle).toFloat() * branchLen,
            by + sin(rightAngle).toFloat() * branchLen
        ),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawHexagonOutline(
    center: Offset,
    radius: Float,
    color: Color,
    strokeWidth: Float
) {
    val path = Path()
    for (i in 0 until 6) {
        val angle = i * (PI / 3.0)
        val x = center.x + cos(angle).toFloat() * radius
        val y = center.y + sin(angle).toFloat() * radius
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color, style = Stroke(width = strokeWidth, join = StrokeJoin.Round))
}
