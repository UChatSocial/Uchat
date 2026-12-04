package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class HamsterStickerVariant {
    HAPPY_WAVE,
    SEED_MUNCH,
    IN_LOVE,
    SAD_TEARY,
    ROFL_LAUGH,
    STEAMING_MAD,
    COOL_BOSS,
    SLEEPY_ZZZ,
    MIND_BLOWN,
    WHEEL_ZOOMIES,
    SHY_BLUSH,
    PARTY_TIME,
    CURIOUS_THINK,
    DIZZY_WOOZY,
    MUSIC_VIBES,
    THUMBS_UP,
    BURROW_PEEK,
    COZY_RAMEN,
    DJ_TURNTABLE,
    ASTRO_FLOAT
}

private val FurLight = Color(0xFFFFD8A3)
private val FurMid = Color(0xFFF3A752)
private val FurDeep = Color(0xFFC97222)
private val FurShadow = Color(0xFF964B0F)
private val FurOutline = Color(0xFF7D3B06)

private val BellyWhite = Color(0xFFFFFDF9)
private val BellyCream = Color(0xFFFFECCF)
private val BellyShadow = Color(0xFFE5C496)

private val CheekLight = Color(0xFFFFB8CE)
private val CheekMid = Color(0xFFFF6D99)
private val CheekDeep = Color(0xFFD93668)

private val NosePink = Color(0xFFFF85A8)
private val NoseDeep = Color(0xFFB3204D)
private val EyeDark = Color(0xFF1F0D06)
private val MouthStroke = Color(0xFF5A2504)
private val MouthCavity = Color(0xFF6B1529)

/**
 * Native 60fps Jetpack Compose Canvas renderer for all 20 Telegram-style 3D Animated
 * Hamster stickers ("Hamster 3D" pack), faithfully ported from the 160x160 3D studio
 * SVG gradients and keyframe animations on a 100% transparent background.
 */
@Composable
fun AnimatedHamsterStickerView(
    variant: HamsterStickerVariant,
    label: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "hamster_3d_${variant.name}")
    val timeSec by transition.animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hamster_clock"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = label }
    ) {
        val scale = minOf(size.width, size.height) / 160f
        val ox = (size.width - 160f * scale) * 0.5f
        val oy = (size.height - 160f * scale) * 0.5f

        withTransform({
            translate(left = ox, top = oy)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            when (variant) {
                HamsterStickerVariant.HAPPY_WAVE -> drawHappyWave(timeSec)
                HamsterStickerVariant.SEED_MUNCH -> drawSeedMunch(timeSec)
                HamsterStickerVariant.IN_LOVE -> drawInLove(timeSec)
                HamsterStickerVariant.SAD_TEARY -> drawSadTeary(timeSec)
                HamsterStickerVariant.ROFL_LAUGH -> drawRoflLaugh(timeSec)
                HamsterStickerVariant.STEAMING_MAD -> drawSteamingMad(timeSec)
                HamsterStickerVariant.COOL_BOSS -> drawCoolBoss(timeSec)
                HamsterStickerVariant.SLEEPY_ZZZ -> drawSleepyZzz(timeSec)
                HamsterStickerVariant.MIND_BLOWN -> drawMindBlown(timeSec)
                HamsterStickerVariant.WHEEL_ZOOMIES -> drawWheelZoomies(timeSec)
                HamsterStickerVariant.SHY_BLUSH -> drawShyBlush(timeSec)
                HamsterStickerVariant.PARTY_TIME -> drawPartyTime(timeSec)
                HamsterStickerVariant.CURIOUS_THINK -> drawCuriousThink(timeSec)
                HamsterStickerVariant.DIZZY_WOOZY -> drawDizzyWoozy(timeSec)
                HamsterStickerVariant.MUSIC_VIBES -> drawMusicVibes(timeSec)
                HamsterStickerVariant.THUMBS_UP -> drawThumbsUp(timeSec)
                HamsterStickerVariant.BURROW_PEEK -> drawBurrowPeek(timeSec)
                HamsterStickerVariant.COZY_RAMEN -> drawCozyRamen(timeSec)
                HamsterStickerVariant.DJ_TURNTABLE -> drawDjTurntable(timeSec)
                HamsterStickerVariant.ASTRO_FLOAT -> drawAstroFloat(timeSec)
            }
        }
    }
}

private fun furBrush(center: Offset, radius: Float, angry: Boolean = false): Brush =
    if (angry) {
        Brush.radialGradient(
            colors = listOf(Color(0xFFFFB59E), Color(0xFFE85234), Color(0xFFB51B0C), Color(0xFF800D04)),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.30f),
            radius = radius * 1.25f
        )
    } else {
        Brush.radialGradient(
            colors = listOf(FurLight, FurMid, FurDeep, FurShadow),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.30f),
            radius = radius * 1.25f
        )
    }

private fun bellyBrush(center: Offset, radius: Float): Brush =
    Brush.radialGradient(
        colors = listOf(BellyWhite, BellyCream, BellyShadow),
        center = Offset(center.x - radius * 0.18f, center.y - radius * 0.28f),
        radius = radius * 1.2f
    )

private fun cheekBrush(center: Offset, radius: Float): Brush =
    Brush.radialGradient(
        colors = listOf(CheekLight, CheekMid, CheekDeep),
        center = Offset(center.x - radius * 0.2f, center.y - radius * 0.2f),
        radius = radius * 1.15f
    )

private fun DrawScope.drawFloorShadow(cx: Float = 80f, cy: Float = 143f, rx: Float = 40f, ry: Float = 9f) {
    drawOval(
        color = Color(0x38050814),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f)
    )
}

private fun DrawScope.drawHamsterEars(
    leftCenter: Offset = Offset(46f, 38f),
    rightCenter: Offset = Offset(114f, 38f),
    leftTilt: Float = 0f,
    rightTilt: Float = 0f,
    angry: Boolean = false
) {
    // White die-cut contour behind ears
    drawCircle(Color.White, radius = 21f, center = leftCenter)
    drawCircle(Color.White, radius = 21f, center = rightCenter)

    withTransform({ rotate(leftTilt, leftCenter) }) {
        drawCircle(brush = furBrush(leftCenter, 17f, angry), radius = 16.5f, center = leftCenter)
        drawCircle(color = FurOutline, radius = 16.5f, center = leftCenter, style = Stroke(width = 1.5f))
        drawCircle(brush = cheekBrush(Offset(leftCenter.x + 1f, leftCenter.y + 1f), 10f), radius = 9.5f, center = Offset(leftCenter.x + 1f, leftCenter.y + 1f))
    }
    withTransform({ rotate(rightTilt, rightCenter) }) {
        drawCircle(brush = furBrush(rightCenter, 17f, angry), radius = 16.5f, center = rightCenter)
        drawCircle(color = FurOutline, radius = 16.5f, center = rightCenter, style = Stroke(width = 1.5f))
        drawCircle(brush = cheekBrush(Offset(rightCenter.x - 1f, rightCenter.y + 1f), 10f), radius = 9.5f, center = Offset(rightCenter.x - 1f, rightCenter.y + 1f))
    }
}

private fun DrawScope.drawHamsterBodyAndHead(
    cheekInflate: Float = 1f,
    angryHead: Boolean = false,
    drawFeet: Boolean = true
) {
    val bodyPath = Path().apply {
        moveTo(36f, 92f)
        cubicTo(30f, 128f, 46f, 140f, 80f, 140f)
        cubicTo(114f, 140f, 130f, 128f, 124f, 92f)
        close()
    }
    // White die-cut contour around body & head
    drawPath(bodyPath, color = Color.White, style = Stroke(width = 9f, join = StrokeJoin.Round))
    drawOval(
        color = Color.White,
        topLeft = Offset(34f - 4.5f, 24f - 4.5f),
        size = Size(92f + 9f, 76f + 9f)
    )

    // 3D Torso
    drawPath(bodyPath, brush = furBrush(Offset(80f, 114f), 50f, angry = false))
    drawPath(bodyPath, color = FurOutline, style = Stroke(width = 1.5f, join = StrokeJoin.Round))

    // Cream Belly
    drawOval(
        brush = bellyBrush(Offset(80f, 113f), 30f),
        topLeft = Offset(52f, 91f),
        size = Size(56f, 44f)
    )

    // Feet
    if (drawFeet) {
        drawOval(
            color = Color.White,
            topLeft = Offset(43f - 3f, 132f - 3f),
            size = Size(28f + 6f, 15f + 6f)
        )
        drawOval(
            color = Color.White,
            topLeft = Offset(89f - 3f, 132f - 3f),
            size = Size(28f + 6f, 15f + 6f)
        )
        drawOval(
            brush = cheekBrush(Offset(57f, 139f), 14f),
            topLeft = Offset(43f, 132f),
            size = Size(28f, 15f)
        )
        drawOval(
            color = Color(0xFFB34766),
            topLeft = Offset(43f, 132f),
            size = Size(28f, 15f),
            style = Stroke(width = 1.2f)
        )
        drawOval(
            brush = cheekBrush(Offset(103f, 139f), 14f),
            topLeft = Offset(89f, 132f),
            size = Size(28f, 15f)
        )
        drawOval(
            color = Color(0xFFB34766),
            topLeft = Offset(89f, 132f),
            size = Size(28f, 15f),
            style = Stroke(width = 1.2f)
        )
    }

    // 3D Head
    drawOval(
        brush = furBrush(Offset(80f, 62f), 48f, angry = angryHead),
        topLeft = Offset(34f, 24f),
        size = Size(92f, 76f)
    )
    drawOval(
        color = if (angryHead) Color(0xFF6B0F04) else FurOutline,
        topLeft = Offset(34f, 24f),
        size = Size(92f, 76f),
        style = Stroke(width = 1.5f)
    )

    // Cream Muzzle Patch
    val muzzleW = 70f * cheekInflate
    val muzzleH = 44f * (0.9f + 0.1f * cheekInflate)
    drawOval(
        brush = bellyBrush(Offset(80f, 73f), 36f * cheekInflate),
        topLeft = Offset(80f - muzzleW * 0.5f, 73f - muzzleH * 0.5f),
        size = Size(muzzleW, muzzleH)
    )

    // Chubby 3D Cheek Pouches
    val cheekRx = 14f * cheekInflate
    val cheekRy = 10.5f * cheekInflate
    drawOval(
        brush = cheekBrush(Offset(46f, 72f), cheekRx),
        topLeft = Offset(46f - cheekRx, 72f - cheekRy),
        size = Size(cheekRx * 2f, cheekRy * 2f),
        alpha = 0.78f
    )
    drawOval(
        brush = cheekBrush(Offset(114f, 72f), cheekRx),
        topLeft = Offset(114f - cheekRx, 72f - cheekRy),
        size = Size(cheekRx * 2f, cheekRy * 2f),
        alpha = 0.78f
    )

    // Head Tuft
    val tuft = Path().apply {
        moveTo(73f, 25f)
        quadraticTo(77f, 14f, 82f, 23f)
        quadraticTo(86f, 15f, 89f, 25f)
        close()
    }
    drawPath(tuft, color = FurMid)
    drawPath(tuft, color = FurOutline, style = Stroke(width = 1.2f, join = StrokeJoin.Round))
}

private fun DrawScope.drawGlossyEyes(
    leftX: Float = 60f,
    rightX: Float = 100f,
    y: Float = 56f,
    radius: Float = 8.5f,
    blinkScaleY: Float = 1f,
    winkRight: Boolean = false
) {
    // Left eye
    withTransform({
        scale(scaleX = 1f, scaleY = blinkScaleY.coerceAtLeast(0.12f), pivot = Offset(leftX, y))
    }) {
        drawCircle(color = EyeDark, radius = radius, center = Offset(leftX, y))
        drawCircle(color = Color.White, radius = radius * 0.36f, center = Offset(leftX - radius * 0.32f, y - radius * 0.35f))
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = radius * 0.16f, center = Offset(leftX + radius * 0.32f, y + radius * 0.32f))
    }
    // Right eye
    if (winkRight) {
        val winkPath = Path().apply {
            moveTo(rightX - 9f, y + 2f)
            quadraticTo(rightX, y - 8f, rightX + 9f, y + 2f)
        }
        drawPath(winkPath, color = EyeDark, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
    } else {
        withTransform({
            scale(scaleX = 1f, scaleY = blinkScaleY.coerceAtLeast(0.12f), pivot = Offset(rightX, y))
        }) {
            drawCircle(color = EyeDark, radius = radius, center = Offset(rightX, y))
            drawCircle(color = Color.White, radius = radius * 0.36f, center = Offset(rightX - radius * 0.32f, y - radius * 0.35f))
            drawCircle(color = Color.White.copy(alpha = 0.85f), radius = radius * 0.16f, center = Offset(rightX + radius * 0.32f, y + radius * 0.32f))
        }
    }
}

private fun DrawScope.drawNoseAndSmile(
    noseY: Float = 66f,
    openMouth: Boolean = true,
    showTooth: Boolean = true
) {
    // 3D Pink Nose
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFD1E0), NosePink, NoseDeep),
            center = Offset(79f, noseY - 1f),
            radius = 7f
        ),
        topLeft = Offset(74.5f, noseY - 4f),
        size = Size(11f, 8f)
    )
    drawOval(
        color = Color.White.copy(alpha = 0.78f),
        topLeft = Offset(76.5f, noseY - 2.6f),
        size = Size(4f, 2.2f)
    )

    // W-shaped hamster smile
    val wMouth = Path().apply {
        moveTo(71f, noseY + 6f)
        quadraticTo(75.5f, noseY + 11f, 80f, noseY + 6f)
        quadraticTo(84.5f, noseY + 11f, 89f, noseY + 6f)
    }
    if (openMouth) {
        val cavity = Path().apply {
            moveTo(74f, noseY + 7.5f)
            quadraticTo(80f, noseY + 19f, 86f, noseY + 7.5f)
            close()
        }
        drawPath(cavity, color = MouthCavity)
        drawOval(
            color = NosePink,
            topLeft = Offset(76f, noseY + 11f),
            size = Size(8f, 4.8f)
        )
    }
    drawPath(wMouth, color = MouthStroke, style = Stroke(width = 2.4f, cap = StrokeCap.Round))
    if (showTooth) {
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(77.5f, noseY + 7f),
            size = Size(5f, 4.5f),
            cornerRadius = CornerRadius(1.2f, 1.2f)
        )
    }
}

private fun DrawScope.drawStarSparkle(cx: Float, cy: Float, r: Float, color: Color, rotationDeg: Float = 0f) {
    withTransform({ rotate(rotationDeg, Offset(cx, cy)) }) {
        val p = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.32f, cy - r * 0.32f)
            lineTo(cx + r, cy)
            lineTo(cx + r * 0.32f, cy + r * 0.32f)
            lineTo(cx, cy + r)
            lineTo(cx - r * 0.32f, cy + r * 0.32f)
            lineTo(cx - r, cy)
            lineTo(cx - r * 0.32f, cy - r * 0.32f)
            close()
        }
        drawPath(p, color = Color.White, style = Stroke(width = 3f, join = StrokeJoin.Round))
        drawPath(p, color = color)
    }
}

private fun DrawScope.drawHeart3D(cx: Float, cy: Float, scale: Float, rotationDeg: Float = 0f, alpha: Float = 1f) {
    withTransform({
        translate(cx, cy)
        rotate(rotationDeg, Offset.Zero)
        scale(scale, scale, Offset.Zero)
    }) {
        val p = Path().apply {
            moveTo(0f, 7f)
            cubicTo(-2f, 5f, -12f, -2f, -12f, -8f)
            cubicTo(-12f, -13f, -7f, -16f, -3f, -13f)
            cubicTo(-1f, -11.5f, 0f, -9.5f, 0f, -9.5f)
            cubicTo(0f, -9.5f, 1f, -11.5f, 3f, -13f)
            cubicTo(7f, -16f, 12f, -13f, 12f, -8f)
            cubicTo(12f, -2f, 2f, 5f, 0f, 7f)
            close()
        }
        drawPath(p, color = Color.White.copy(alpha = alpha), style = Stroke(width = 3.5f, join = StrokeJoin.Round))
        drawPath(
            p,
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFF9EBB).copy(alpha = alpha), Color(0xFFFF2A6D).copy(alpha = alpha), Color(0xFFA80038).copy(alpha = alpha)),
                center = Offset(-3f, -8f),
                radius = 18f
            )
        )
        drawCircle(color = Color.White.copy(alpha = 0.75f * alpha), radius = 2.2f, center = Offset(-5f, -9.5f))
    }
}

private fun DrawScope.drawTeardrop3D(cx: Float, cy: Float, scale: Float = 1f, alpha: Float = 1f) {
    withTransform({
        translate(cx, cy)
        scale(scale, scale, Offset.Zero)
    }) {
        val p = Path().apply {
            moveTo(0f, -8f)
            cubicTo(5f, -1f, 6.5f, 3f, 0f, 7f)
            cubicTo(-6.5f, 3f, -5f, -1f, 0f, -8f)
            close()
        }
        drawPath(p, color = Color.White.copy(alpha = alpha), style = Stroke(width = 2.5f))
        drawPath(
            p,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFB8F2FF).copy(alpha = alpha), Color(0xFF28B5FF).copy(alpha = alpha), Color(0xFF0066CC).copy(alpha = alpha)),
                start = Offset(0f, -8f),
                end = Offset(0f, 7f)
            )
        )
    }
}

// 1. HAPPY WAVE
private fun DrawScope.drawHappyWave(t: Float) {
    val phase = (t % 1.4f) / 1.4f
    val bounceY = -7f * sin(phase * PI.toFloat())
    val tilt = -2.5f * sin(phase * 2f * PI.toFloat())
    val waveRot = 24f * sin((t * 14f))
    val blink = if ((t % 3.6f) > 3.42f) 0.12f else 1f

    drawFloorShadow(rx = 40f - bounceY * 0.5f)
    withTransform({
        translate(0f, bounceY)
        rotate(tilt, Offset(80f, 110f))
    }) {
        drawHamsterEars(leftTilt = -4f * sin(t * 5f), rightTilt = 5f * sin(t * 5f))
        drawHamsterBodyAndHead()
        drawGlossyEyes(blinkScaleY = blink)
        drawNoseAndSmile(openMouth = true, showTooth = true)

        // Left resting paw
        drawOval(brush = furBrush(Offset(42f, 106f), 11f), topLeft = Offset(33f, 95f), size = Size(18f, 22f))
        drawOval(color = FurOutline, topLeft = Offset(33f, 95f), size = Size(18f, 22f), style = Stroke(width = 1.4f))

        // Right waving paw
        withTransform({ rotate(waveRot, Offset(118f, 96f)) }) {
            drawOval(color = Color.White, topLeft = Offset(113f - 3f, 66f - 3f), size = Size(20f + 6f, 30f + 6f))
            drawOval(brush = furBrush(Offset(123f, 81f), 15f), topLeft = Offset(113f, 66f), size = Size(20f, 30f))
            drawOval(color = FurOutline, topLeft = Offset(113f, 66f), size = Size(20f, 30f), style = Stroke(width = 1.4f))
            drawCircle(brush = cheekBrush(Offset(123f, 77f), 5f), radius = 4.2f, center = Offset(123f, 77f))
        }
    }
    val s1 = 0.7f + 0.45f * abs(sin(t * 4f))
    val s2 = 0.7f + 0.45f * abs(cos(t * 4f))
    drawStarSparkle(24f, 38f, 10f * s1, Color(0xFFFFD43B), rotationDeg = t * 40f)
    drawStarSparkle(138f, 36f, 8.5f * s2, Color(0xFF5CE1E6), rotationDeg = -t * 35f)
}

// 2. SEED MUNCH
private fun DrawScope.drawSeedMunch(t: Float) {
    val chew = sin(t * 16f)
    val pouchScale = 1.08f + 0.14f * abs(chew)
    val bounceY = 2.5f * abs(chew)

    drawFloorShadow()
    withTransform({ translate(0f, bounceY) }) {
        drawHamsterEars()
        drawHamsterBodyAndHead(cheekInflate = pouchScale)
        // Happy squinted eyes
        val leftEye = Path().apply {
            moveTo(51f, 56f)
            quadraticTo(60f, 47f, 69f, 56f)
        }
        val rightEye = Path().apply {
            moveTo(91f, 56f)
            quadraticTo(100f, 47f, 109f, 56f)
        }
        drawPath(leftEye, color = EyeDark, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        drawPath(rightEye, color = EyeDark, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        drawNoseAndSmile(noseY = 64f + chew * 1.5f, openMouth = false, showTooth = true)

        // 3D Striped Sunflower Seed held at center
        val seedY = 86f + chew * 2.5f
        val seedPath = Path().apply {
            moveTo(80f, seedY - 12f)
            cubicTo(90f, seedY - 6f, 91f, seedY + 11f, 80f, seedY + 15f)
            cubicTo(69f, seedY + 11f, 70f, seedY - 6f, 80f, seedY - 12f)
            close()
        }
        drawPath(seedPath, color = Color(0xFF2B231D))
        drawPath(seedPath, color = Color.White, style = Stroke(width = 1.5f))
        drawLine(Color(0xFFEFE6DD), Offset(80f, seedY - 10f), Offset(80f, seedY + 13f), strokeWidth = 2.2f)

        // Both paws holding seed
        drawCircle(brush = furBrush(Offset(66f, seedY + 3f), 11f), radius = 10f, center = Offset(66f, seedY + 3f))
        drawCircle(color = FurOutline, radius = 10f, center = Offset(66f, seedY + 3f), style = Stroke(width = 1.3f))
        drawCircle(brush = furBrush(Offset(94f, seedY + 3f), 11f), radius = 10f, center = Offset(94f, seedY + 3f))
        drawCircle(color = FurOutline, radius = 10f, center = Offset(94f, seedY + 3f), style = Stroke(width = 1.3f))

        // Flying crumbs
        val crumbSpread = (t * 3.5f) % 1f
        drawCircle(Color(0xFFD9A05B), radius = 2.3f, center = Offset(66f - crumbSpread * 16f, 77f + crumbSpread * 14f), alpha = 1f - crumbSpread)
        drawCircle(Color(0xFFFFE5B4), radius = 2.0f, center = Offset(94f + crumbSpread * 16f, 76f + crumbSpread * 15f), alpha = 1f - crumbSpread)
    }
}

// 3. IN LOVE
private fun DrawScope.drawInLove(t: Float) {
    val sway = 4f * sin(t * 3.2f)
    val eyePulse = 0.88f + 0.22f * abs(sin(t * 7f))

    drawFloorShadow()
    withTransform({ rotate(sway, Offset(80f, 118f)) }) {
        drawHamsterEars()
        drawHamsterBodyAndHead(cheekInflate = 1.05f)
        // Pulsing 3D Heart Eyes
        drawHeart3D(59f, 57f, scale = 0.92f * eyePulse, rotationDeg = -8f)
        drawHeart3D(101f, 57f, scale = 0.92f * eyePulse, rotationDeg = 8f)
        drawNoseAndSmile(openMouth = true, showTooth = false)

        // Clasped paws on chest
        drawOval(brush = furBrush(Offset(69f, 102f), 12f), topLeft = Offset(58f, 92f), size = Size(22f, 18f))
        drawOval(color = FurOutline, topLeft = Offset(58f, 92f), size = Size(22f, 18f), style = Stroke(width = 1.3f))
        drawOval(brush = furBrush(Offset(91f, 102f), 12f), topLeft = Offset(80f, 92f), size = Size(22f, 18f))
        drawOval(color = FurOutline, topLeft = Offset(80f, 92f), size = Size(22f, 18f), style = Stroke(width = 1.3f))
    }

    // Floating hearts above
    for (i in 0..2) {
        val p = ((t * 0.55f) + i * 0.33f) % 1f
        val hx = when (i) {
            0 -> 28f
            1 -> 132f
            else -> 80f
        }
        val hy = 46f - p * 28f
        val a = sin(p * PI.toFloat()).coerceIn(0f, 1f)
        drawHeart3D(hx, hy, scale = 0.72f + p * 0.25f, rotationDeg = (i - 1) * 14f, alpha = a)
    }
}

// 4. SAD TEARY
private fun DrawScope.drawSadTeary(t: Float) {
    val shiverX = 1.4f * sin(t * 28f)
    drawFloorShadow()
    withTransform({ translate(shiverX, 3f) }) {
        drawHamsterEars(leftCenter = Offset(42f, 46f), rightCenter = Offset(118f, 46f), leftTilt = -22f, rightTilt = 22f)
        drawHamsterBodyAndHead()
        drawGlossyEyes(y = 58f, radius = 10.2f)
        // Sad eyebrows
        drawLine(FurOutline, Offset(47f, 48f), Offset(65f, 43f), strokeWidth = 3f, cap = StrokeCap.Round)
        drawLine(FurOutline, Offset(113f, 48f), Offset(95f, 43f), strokeWidth = 3f, cap = StrokeCap.Round)

        // Quivering frown
        val frown = Path().apply {
            moveTo(71f, 79f)
            quadraticTo(80f, 71f, 89f, 79f)
        }
        drawPath(frown, color = MouthStroke, style = Stroke(width = 2.6f, cap = StrokeCap.Round))

        // Paws together
        drawOval(brush = furBrush(Offset(58f, 110f), 11f), topLeft = Offset(48f, 100f), size = Size(20f, 18f))
        drawOval(brush = furBrush(Offset(102f, 110f), 11f), topLeft = Offset(92f, 100f), size = Size(20f, 18f))
    }

    // Falling 3D teardrops
    val tear1 = (t * 0.75f) % 1f
    val tear2 = ((t * 0.75f) + 0.5f) % 1f
    drawTeardrop3D(50f, 68f + tear1 * 48f, scale = 0.9f, alpha = (1f - tear1).coerceIn(0f, 1f))
    drawTeardrop3D(110f, 68f + tear2 * 48f, scale = 0.9f, alpha = (1f - tear2).coerceIn(0f, 1f))
}

// 5. ROFL LAUGH
private fun DrawScope.drawRoflLaugh(t: Float) {
    val rock = -10f + 9f * sin(t * 14f)
    val bounceY = -5f * abs(sin(t * 14f))

    drawFloorShadow()
    withTransform({
        translate(0f, bounceY)
        rotate(rock, Offset(80f, 115f))
    }) {
        drawHamsterEars()
        drawHamsterBodyAndHead(drawFeet = false)

        // Tightly squinted "> <" laughing eyes
        val leftSquint = Path().apply {
            moveTo(49f, 50f)
            lineTo(66f, 56f)
            lineTo(49f, 63f)
        }
        val rightSquint = Path().apply {
            moveTo(111f, 50f)
            lineTo(94f, 56f)
            lineTo(111f, 63f)
        }
        drawPath(leftSquint, color = EyeDark, style = Stroke(width = 3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(rightSquint, color = EyeDark, style = Stroke(width = 3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Giant laughing mouth
        val mouth = Path().apply {
            moveTo(58f, 70f)
            cubicTo(58f, 94f, 102f, 94f, 102f, 70f)
            close()
        }
        drawPath(mouth, color = MouthCavity)
        drawOval(color = NosePink, topLeft = Offset(70f, 79f), size = Size(20f, 10f))
        drawPath(mouth, color = MouthStroke, style = Stroke(width = 2.4f))
        drawRoundRect(Color.White, topLeft = Offset(75f, 70f), size = Size(10f, 5.5f), cornerRadius = CornerRadius(1.5f, 1.5f))

        // Slapping belly paws
        drawOval(brush = furBrush(Offset(54f, 106f), 13f), topLeft = Offset(42f, 97f), size = Size(24f, 18f))
        drawOval(brush = furBrush(Offset(106f, 106f), 13f), topLeft = Offset(94f, 97f), size = Size(24f, 18f))

        // Kicking feet
        val kick = 14f * sin(t * 20f)
        drawOval(brush = cheekBrush(Offset(52f, 134f + kick * 0.4f), 14f), topLeft = Offset(38f, 127f + kick * 0.4f), size = Size(28f, 15f))
        drawOval(brush = cheekBrush(Offset(108f, 134f - kick * 0.4f), 14f), topLeft = Offset(94f, 127f - kick * 0.4f), size = Size(28f, 15f))

        // Tears of joy on corners of eyes
        drawTeardrop3D(41f, 60f, scale = 0.85f)
        drawTeardrop3D(119f, 60f, scale = 0.85f)
    }
}

// 6. STEAMING MAD
private fun DrawScope.drawSteamingMad(t: Float) {
    val shakeX = 2.8f * sin(t * 36f)
    val stompY = -3f * abs(cos(t * 18f))

    drawFloorShadow()
    withTransform({ translate(shakeX, stompY) }) {
        drawHamsterEars(angry = true)
        drawHamsterBodyAndHead(angryHead = true)

        // Fierce V-brows & glowing eyes
        drawGlossyEyes(y = 58f, radius = 7.8f)
        drawLine(Color(0xFF3B0802), Offset(46f, 44f), Offset(69f, 53f), strokeWidth = 4.5f, cap = StrokeCap.Round)
        drawLine(Color(0xFF3B0802), Offset(114f, 44f), Offset(91f, 53f), strokeWidth = 4.5f, cap = StrokeCap.Round)

        // Gritted teeth snarl
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(66f, 73f),
            size = Size(28f, 11f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = Color(0xFF4A0A03),
            topLeft = Offset(66f, 73f),
            size = Size(28f, 11f),
            cornerRadius = CornerRadius(4f, 4f),
            style = Stroke(width = 2.2f)
        )
        drawLine(Color(0xFF4A0A03), Offset(73f, 73f), Offset(73f, 84f), strokeWidth = 1.6f)
        drawLine(Color(0xFF4A0A03), Offset(80f, 73f), Offset(80f, 84f), strokeWidth = 1.6f)
        drawLine(Color(0xFF4A0A03), Offset(87f, 73f), Offset(87f, 84f), strokeWidth = 1.6f)

        // Clenched fists
        drawCircle(brush = furBrush(Offset(38f, 102f), 12f, angry = true), radius = 11f, center = Offset(38f, 102f))
        drawCircle(color = FurOutline, radius = 11f, center = Offset(38f, 102f), style = Stroke(width = 1.5f))
        drawCircle(brush = furBrush(Offset(122f, 102f), 12f, angry = true), radius = 11f, center = Offset(122f, 102f))
        drawCircle(color = FurOutline, radius = 11f, center = Offset(122f, 102f), style = Stroke(width = 1.5f))
    }

    // Shooting steam clouds from both sides
    val p = (t * 0.9f) % 1f
    val alpha = (1f - p).coerceIn(0f, 1f)
    val leftSteam = Offset(26f - p * 14f, 34f - p * 18f)
    val rightSteam = Offset(134f + p * 14f, 34f - p * 18f)
    drawCircle(Color.White.copy(alpha = alpha * 0.9f), radius = 7f + p * 6f, center = leftSteam)
    drawCircle(Color.White.copy(alpha = alpha * 0.9f), radius = 5f + p * 5f, center = Offset(leftSteam.x - 6f, leftSteam.y + 4f))
    drawCircle(Color.White.copy(alpha = alpha * 0.9f), radius = 7f + p * 6f, center = rightSteam)
    drawCircle(Color.White.copy(alpha = alpha * 0.9f), radius = 5f + p * 5f, center = Offset(rightSteam.x + 6f, rightSteam.y + 4f))
}

// 7. COOL BOSS
private fun DrawScope.drawCoolBoss(t: Float) {
    val nodY = 2.5f * sin(t * 3.5f)
    val glassesY = -2f * abs(sin(t * 2.5f))

    drawFloorShadow()
    withTransform({ translate(0f, nodY) }) {
        drawHamsterEars()
        drawHamsterBodyAndHead()
        // Confident smirk
        drawOval(brush = cheekBrush(Offset(80f, 66f), 6f), topLeft = Offset(75f, 62f), size = Size(10f, 7f))
        val smirk = Path().apply {
            moveTo(72f, 76f)
            quadraticTo(83f, 80f, 94f, 71f)
        }
        drawPath(smirk, color = MouthStroke, style = Stroke(width = 2.8f, cap = StrokeCap.Round))

        // Crossed arms
        drawRoundRect(
            brush = furBrush(Offset(80f, 104f), 28f),
            topLeft = Offset(48f, 95f),
            size = Size(64f, 18f),
            cornerRadius = CornerRadius(9f, 9f)
        )
        drawRoundRect(
            color = FurOutline,
            topLeft = Offset(48f, 95f),
            size = Size(64f, 18f),
            cornerRadius = CornerRadius(9f, 9f),
            style = Stroke(width = 1.5f)
        )

        // 3D Dark Aviator/Wayfarer Sunglasses
        withTransform({ translate(0f, glassesY) }) {
            drawLine(Color(0xFF141824), Offset(34f, 52f), Offset(126f, 52f), strokeWidth = 4f, cap = StrokeCap.Round)
            // Left lens
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(39f, 45f),
                size = Size(36f, 22f),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 3f)
            )
            drawRoundRect(
                color = Color(0xFF10131C),
                topLeft = Offset(39f, 45f),
                size = Size(36f, 22f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            // Right lens
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(85f, 45f),
                size = Size(36f, 22f),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 3f)
            )
            drawRoundRect(
                color = Color(0xFF10131C),
                topLeft = Offset(85f, 45f),
                size = Size(36f, 22f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            // Cyan reflection sheen
            drawLine(Color(0xCC5CE1E6), Offset(45f, 62f), Offset(58f, 48f), strokeWidth = 3.2f, cap = StrokeCap.Round)
            drawLine(Color(0xCC5CE1E6), Offset(91f, 62f), Offset(104f, 48f), strokeWidth = 3.2f, cap = StrokeCap.Round)
        }
    }
    drawStarSparkle(128f, 44f, 8f * (0.6f + 0.4f * abs(sin(t * 4f))), Color(0xFF5CE1E6), rotationDeg = t * 30f)
}

// 8. SLEEPY ZZZ
private fun DrawScope.drawSleepyZzz(t: Float) {
    val breath = 1f + 0.045f * sin(t * 2.2f)
    drawFloorShadow(cy = 136f, rx = 46f * breath, ry = 10f)

    // Curled sleeping hamster ball
    withTransform({
        scale(scaleX = breath, scaleY = 2f - breath, pivot = Offset(80f, 125f))
    }) {
        drawHamsterEars(leftCenter = Offset(44f, 64f), rightCenter = Offset(112f, 62f))
        drawOval(
            color = Color.White,
            topLeft = Offset(28f - 4.5f, 56f - 4.5f),
            size = Size(104f + 9f, 76f + 9f)
        )
        drawOval(
            brush = furBrush(Offset(80f, 94f), 54f),
            topLeft = Offset(28f, 56f),
            size = Size(104f, 76f)
        )
        drawOval(
            color = FurOutline,
            topLeft = Offset(28f, 56f),
            size = Size(104f, 76f),
            style = Stroke(width = 1.6f)
        )
        drawOval(
            brush = bellyBrush(Offset(76f, 103f), 36f),
            topLeft = Offset(42f, 82f),
            size = Size(68f, 44f)
        )
        // Closed peaceful eyes
        val eyeL = Path().apply {
            moveTo(48f, 84f)
            quadraticTo(58f, 92f, 68f, 84f)
        }
        val eyeR = Path().apply {
            moveTo(86f, 84f)
            quadraticTo(96f, 92f, 106f, 84f)
        }
        drawPath(eyeL, color = EyeDark, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
        drawPath(eyeR, color = EyeDark, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
        drawOval(brush = cheekBrush(Offset(44f, 94f), 11f), topLeft = Offset(33f, 86f), size = Size(22f, 15f), alpha = 0.75f)
        drawOval(brush = cheekBrush(Offset(110f, 94f), 11f), topLeft = Offset(99f, 86f), size = Size(22f, 15f), alpha = 0.75f)
        drawOval(color = NosePink, topLeft = Offset(72f, 88f), size = Size(9f, 6.5f))

        // Expanding iridescent snot/dream bubble
        val bubbleR = 8f + 5.5f * (0.5f + 0.5f * sin(t * 2.2f))
        val bx = 88f + bubbleR * 0.7f
        val by = 88f - bubbleR * 0.5f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xCCFFFFFF), Color(0x887EE8FA), Color(0x663B82F6)),
                center = Offset(bx - bubbleR * 0.3f, by - bubbleR * 0.3f),
                radius = bubbleR * 1.2f
            ),
            radius = bubbleR,
            center = Offset(bx, by)
        )
        drawCircle(Color.White, radius = bubbleR, center = Offset(bx, by), style = Stroke(width = 1.5f))
    }

    // Floating Zzz vectors
    for (i in 0..2) {
        val p = ((t * 0.35f) + i * 0.33f) % 1f
        val zx = 104f + p * 24f + sin(p * 5f) * 4f
        val zy = 56f - p * 36f
        val s = 6f + p * 6f
        val a = sin(p * PI.toFloat()).coerceIn(0f, 1f)
        val zPath = Path().apply {
            moveTo(zx - s, zy - s)
            lineTo(zx + s, zy - s)
            lineTo(zx - s, zy + s)
            lineTo(zx + s, zy + s)
        }
        drawPath(zPath, color = Color.White.copy(alpha = a), style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(zPath, color = Color(0xFF6366F1).copy(alpha = a), style = Stroke(width = 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

// 9. MIND BLOWN
private fun DrawScope.drawMindBlown(t: Float) {
    val joltY = -5f * abs(sin(t * 8f))
    val pulse = 0.85f + 0.25f * abs(sin(t * 10f))

    drawFloorShadow()
    // Shockwave burst lines around head
    for (i in 0 until 8) {
        val angle = (i * 45f) * (PI.toFloat() / 180f)
        val r1 = 56f * pulse
        val r2 = 70f * pulse
        val p1 = Offset(80f + cos(angle) * r1, 60f + sin(angle) * r1)
        val p2 = Offset(80f + cos(angle) * r2, 60f + sin(angle) * r2)
        drawLine(Color.White, p1, p2, strokeWidth = 5.5f, cap = StrokeCap.Round)
        drawLine(if (i % 2 == 0) Color(0xFFFFB703) else Color(0xFFFB5607), p1, p2, strokeWidth = 3.2f, cap = StrokeCap.Round)
    }

    withTransform({ translate(0f, joltY) }) {
        drawHamsterEars(leftCenter = Offset(44f, 34f), rightCenter = Offset(116f, 34f))
        drawHamsterBodyAndHead()
        // Huge startled white sclera eyes with tiny pupils
        drawCircle(Color.White, radius = 12f, center = Offset(58f, 55f))
        drawCircle(EyeDark, radius = 12f, center = Offset(58f, 55f), style = Stroke(width = 2f))
        drawCircle(EyeDark, radius = 4.2f, center = Offset(58f, 55f))
        drawCircle(Color.White, radius = 1.6f, center = Offset(56.5f, 53.5f))

        drawCircle(Color.White, radius = 12f, center = Offset(102f, 55f))
        drawCircle(EyeDark, radius = 12f, center = Offset(102f, 55f), style = Stroke(width = 2f))
        drawCircle(EyeDark, radius = 4.2f, center = Offset(102f, 55f))
        drawCircle(Color.White, radius = 1.6f, center = Offset(100.5f, 53.5f))

        // Tall O-mouth jaw drop
        drawOval(Color(0xFF590D22), topLeft = Offset(72f, 70f), size = Size(16f, 22f))
        drawOval(MouthStroke, topLeft = Offset(72f, 70f), size = Size(16f, 22f), style = Stroke(width = 2.4f))

        // Paws pressed on cheeks (Home Alone pose)
        drawOval(brush = furBrush(Offset(40f, 78f), 14f), topLeft = Offset(29f, 64f), size = Size(20f, 28f))
        drawOval(color = FurOutline, topLeft = Offset(29f, 64f), size = Size(20f, 28f), style = Stroke(width = 1.4f))
        drawOval(brush = furBrush(Offset(120f, 78f), 14f), topLeft = Offset(111f, 64f), size = Size(20f, 28f))
        drawOval(color = FurOutline, topLeft = Offset(111f, 64f), size = Size(20f, 28f), style = Stroke(width = 1.4f))
    }
}

// 10. WHEEL ZOOMIES
private fun DrawScope.drawWheelZoomies(t: Float) {
    val bobY = 3.5f * sin(t * 28f)
    val wheelAngle = (t * 720f) % 360f

    // Speed lines behind
    for (i in 0..2) {
        val p = ((t * 3f) + i * 0.33f) % 1f
        val lx = 36f - p * 26f
        val ly = 52f + i * 28f
        drawLine(
            color = Color(0xCC38BDF8),
            start = Offset(lx, ly),
            end = Offset(lx - 18f, ly),
            strokeWidth = 3.5f,
            cap = StrokeCap.Round
        )
    }

    drawFloorShadow(cy = 144f, rx = 44f, ry = 8f)

    // Spinning feet motion-blur wheel
    withTransform({ rotate(wheelAngle, Offset(80f, 128f)) }) {
        drawCircle(
            color = Color(0x66FF758F),
            radius = 16f,
            center = Offset(80f, 128f),
            style = Stroke(width = 6f)
        )
        for (k in 0 until 4) {
            val a = (k * 90f) * (PI.toFloat() / 180f)
            val fx = 80f + cos(a) * 14f
            val fy = 128f + sin(a) * 14f
            drawCircle(brush = cheekBrush(Offset(fx, fy), 8f), radius = 7.5f, center = Offset(fx, fy))
        }
    }

    // Forward-leaning sprinting hamster
    withTransform({
        translate(4f, bobY)
        rotate(11f, Offset(80f, 95f))
    }) {
        drawHamsterEars(leftTilt = -16f, rightTilt = -12f)
        drawHamsterBodyAndHead(drawFeet = false)
        drawGlossyEyes(leftX = 64f, rightX = 104f, y = 55f)
        drawNoseAndSmile(openMouth = true, showTooth = true)

        val armSwing = 16f * sin(t * 28f)
        drawOval(brush = furBrush(Offset(50f + armSwing, 98f), 12f), topLeft = Offset(40f + armSwing, 90f), size = Size(22f, 15f))
        drawOval(brush = furBrush(Offset(110f - armSwing, 98f), 12f), topLeft = Offset(98f - armSwing, 90f), size = Size(22f, 15f))
    }
}

// 11. SHY BLUSH
private fun DrawScope.drawShyBlush(t: Float) {
    val peek = 9f * (0.5f + 0.5f * sin(t * 3.2f))
    val sway = 3f * sin(t * 2.5f)

    drawFloorShadow()
    withTransform({ rotate(sway, Offset(80f, 120f)) }) {
        drawHamsterEars(leftTilt = -10f, rightTilt = 10f)
        drawHamsterBodyAndHead(cheekInflate = 1.12f)
        // Extra glowing rosy blush
        drawCircle(Color(0x88FF3366), radius = 17f, center = Offset(45f, 70f))
        drawCircle(Color(0x88FF3366), radius = 17f, center = Offset(115f, 70f))

        drawGlossyEyes(y = 56f, radius = 8.8f)
        drawNoseAndSmile(openMouth = false, showTooth = false)

        // Mitten paws sliding open & closed over eyes
        val leftPawX = 63f - peek
        val rightPawX = 97f + peek
        drawOval(color = Color.White, topLeft = Offset(leftPawX - 15f, 47f), size = Size(28f, 36f))
        drawOval(brush = furBrush(Offset(leftPawX, 65f), 18f), topLeft = Offset(leftPawX - 13f, 49f), size = Size(24f, 32f))
        drawOval(color = FurOutline, topLeft = Offset(leftPawX - 13f, 49f), size = Size(24f, 32f), style = Stroke(width = 1.4f))

        drawOval(color = Color.White, topLeft = Offset(rightPawX - 13f, 47f), size = Size(28f, 36f))
        drawOval(brush = furBrush(Offset(rightPawX, 65f), 18f), topLeft = Offset(rightPawX - 11f, 49f), size = Size(24f, 32f))
        drawOval(color = FurOutline, topLeft = Offset(rightPawX - 11f, 49f), size = Size(24f, 32f), style = Stroke(width = 1.4f))
    }
}

// 12. PARTY TIME
private fun DrawScope.drawPartyTime(t: Float) {
    val jumpY = -9f * abs(sin(t * 5.5f))
    val hornUnroll = 0.3f + 0.7f * (0.5f + 0.5f * sin(t * 7f))

    drawFloorShadow(rx = 38f + jumpY)
    withTransform({ translate(0f, jumpY) }) {
        drawHamsterEars()
        drawHamsterBodyAndHead()
        drawGlossyEyes(winkRight = true)
        drawNoseAndSmile(openMouth = true, showTooth = false)

        // 3D Striped Party Cone Hat
        val hat = Path().apply {
            moveTo(80f, 4f)
            lineTo(63f, 32f)
            lineTo(97f, 32f)
            close()
        }
        drawPath(hat, color = Color.White, style = Stroke(width = 5f, join = StrokeJoin.Round))
        drawPath(
            hat,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFF59E0B)),
                start = Offset(63f, 4f),
                end = Offset(97f, 32f)
            )
        )
        drawCircle(Color(0xFFFFD43B), radius = 5.5f, center = Offset(80f, 4f))

        // Unrolling party blower horn
        val hornLen = 14f + 26f * hornUnroll
        drawRoundRect(
            color = Color(0xFFFF2A85),
            topLeft = Offset(82f, 72f),
            size = Size(hornLen, 8f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawCircle(
            color = Color(0xFFFFD43B),
            radius = 6f * (1.2f - 0.5f * hornUnroll),
            center = Offset(82f + hornLen, 76f)
        )

        // Raised cheering paws
        drawOval(brush = furBrush(Offset(35f, 78f), 13f), topLeft = Offset(26f, 64f), size = Size(18f, 26f))
        drawOval(brush = furBrush(Offset(125f, 78f), 13f), topLeft = Offset(116f, 64f), size = Size(18f, 26f))
    }

    // Popping confetti dots
    val confettiColors = listOf(Color(0xFFFF2A85), Color(0xFF00F5D4), Color(0xFFFEE440), Color(0xFF9B5DE5))
    for (i in 0 until 6) {
        val p = ((t * 0.8f) + i * 0.16f) % 1f
        val cx = 22f + i * 23f
        val cy = 20f + p * 45f
        drawCircle(confettiColors[i % confettiColors.size], radius = 3.5f, center = Offset(cx, cy), alpha = 1f - p * 0.7f)
    }
}

// 13. CURIOUS THINK
private fun DrawScope.drawCuriousThink(t: Float) {
    val headTilt = 9f * sin(t * 2.4f)
    val tapY = 2.5f * sin(t * 9f)

    drawFloorShadow()
    drawHamsterBodyAndHead()
    withTransform({ rotate(headTilt, Offset(80f, 70f)) }) {
        drawHamsterEars()
        drawGlossyEyes(leftX = 62f, rightX = 102f, y = 54f)
        // Raised inquisitive brow on right, low brow on left
        drawLine(FurOutline, Offset(49f, 46f), Offset(67f, 47f), strokeWidth = 3f, cap = StrokeCap.Round)
        drawLine(FurOutline, Offset(93f, 41f), Offset(112f, 38f), strokeWidth = 3.4f, cap = StrokeCap.Round)
        drawNoseAndSmile(openMouth = false, showTooth = false)
    }

    // Left resting paw
    drawOval(brush = furBrush(Offset(44f, 108f), 11f), topLeft = Offset(35f, 98f), size = Size(18f, 20f))
    // Right paw tapping chin
    drawOval(color = Color.White, topLeft = Offset(82f - 2f, 75f + tapY - 2f), size = Size(22f + 4f, 20f + 4f))
    drawOval(brush = furBrush(Offset(93f, 85f + tapY), 12f), topLeft = Offset(82f, 75f + tapY), size = Size(22f, 20f))
    drawOval(color = FurOutline, topLeft = Offset(82f, 75f + tapY), size = Size(22f, 20f), style = Stroke(width = 1.4f))

    // Floating 3D Question Mark
    val qBob = 4f * sin(t * 4f)
    val qHook = Path().apply {
        moveTo(123f, 22f + qBob)
        cubicTo(123f, 13f + qBob, 139f, 13f + qBob, 139f, 23f + qBob)
        cubicTo(139f, 29f + qBob, 131f, 30f + qBob, 131f, 37f + qBob)
    }
    drawPath(qHook, color = Color.White, style = Stroke(width = 8f, cap = StrokeCap.Round))
    drawPath(qHook, color = Color(0xFFFF6D00), style = Stroke(width = 4.5f, cap = StrokeCap.Round))
    drawCircle(Color.White, radius = 4.5f, center = Offset(131f, 46f + qBob))
    drawCircle(Color(0xFFFF6D00), radius = 2.8f, center = Offset(131f, 46f + qBob))
}

// 14. DIZZY WOOZY
private fun DrawScope.drawDizzyWoozy(t: Float) {
    val wobble = 7f * sin(t * 4f)
    val spiralRot = (t * 260f) % 360f

    drawFloorShadow()
    withTransform({ rotate(wobble, Offset(80f, 118f)) }) {
        drawHamsterEars()
        drawHamsterBodyAndHead()

        // Spinning spiral eyes
        for (ex in listOf(60f, 100f)) {
            drawCircle(Color.White, radius = 11f, center = Offset(ex, 56f))
            drawCircle(EyeDark, radius = 11f, center = Offset(ex, 56f), style = Stroke(width = 2f))
            withTransform({ rotate(spiralRot, Offset(ex, 56f)) }) {
                val sp = Path().apply {
                    moveTo(ex, 56f)
                    cubicTo(ex + 4f, 52f, ex + 6f, 60f, ex, 61f)
                    cubicTo(ex - 7f, 61f, ex - 8f, 50f, ex, 49f)
                    cubicTo(ex + 9f, 49f, ex + 9f, 63f, ex, 64f)
                }
                drawPath(sp, color = EyeDark, style = Stroke(width = 2.3f, cap = StrokeCap.Round))
            }
        }

        // Wavy dizzy mouth
        val wavy = Path().apply {
            moveTo(66f, 77f)
            quadraticTo(73f, 71f, 80f, 77f)
            quadraticTo(87f, 83f, 94f, 77f)
        }
        drawPath(wavy, color = MouthStroke, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
    }

    // Orbiting 3D halo & stars above head
    drawOval(
        color = Color(0x88FFD43B),
        topLeft = Offset(34f, 10f),
        size = Size(92f, 18f),
        style = Stroke(width = 2f)
    )
    for (i in 0..2) {
        val a = t * 4.5f + i * (2f * PI.toFloat() / 3f)
        val sx = 80f + cos(a) * 44f
        val sy = 19f + sin(a) * 8f
        drawStarSparkle(sx, sy, 7.5f, Color(0xFFFFD43B), rotationDeg = t * 80f)
    }
}

// 15. MUSIC VIBES
private fun DrawScope.drawMusicVibes(t: Float) {
    val grooveY = 4f * abs(sin(t * 7f))
    val grooveTilt = 6f * sin(t * 3.5f)

    drawFloorShadow()
    withTransform({
        translate(0f, grooveY)
        rotate(grooveTilt, Offset(80f, 115f))
    }) {
        drawHamsterEars()
        drawHamsterBodyAndHead()

        // 3D Pastel-Aqua Over-Ear Headphones
        val band = Path().apply {
            moveTo(28f, 60f)
            cubicTo(28f, 10f, 132f, 10f, 132f, 60f)
        }
        drawPath(band, color = Color.White, style = Stroke(width = 11f, cap = StrokeCap.Round))
        drawPath(band, color = Color(0xFF00BBF9), style = Stroke(width = 7f, cap = StrokeCap.Round))

        // Ear cups
        drawRoundRect(Color.White, topLeft = Offset(19f, 44f), size = Size(18f, 30f), cornerRadius = CornerRadius(9f, 9f))
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFF00F5D4), Color(0xFF00BBF9))),
            topLeft = Offset(21f, 46f),
            size = Size(14f, 26f),
            cornerRadius = CornerRadius(7f, 7f)
        )
        drawRoundRect(Color.White, topLeft = Offset(123f, 44f), size = Size(18f, 30f), cornerRadius = CornerRadius(9f, 9f))
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFF00F5D4), Color(0xFF00BBF9))),
            topLeft = Offset(125f, 46f),
            size = Size(14f, 26f),
            cornerRadius = CornerRadius(7f, 7f)
        )

        // Happy closed grooving eyes
        val eyeL = Path().apply {
            moveTo(51f, 57f)
            quadraticTo(60f, 49f, 69f, 57f)
        }
        val eyeR = Path().apply {
            moveTo(91f, 57f)
            quadraticTo(100f, 49f, 109f, 57f)
        }
        drawPath(eyeL, color = EyeDark, style = Stroke(width = 3.4f, cap = StrokeCap.Round))
        drawPath(eyeR, color = EyeDark, style = Stroke(width = 3.4f, cap = StrokeCap.Round))
        drawNoseAndSmile(openMouth = true, showTooth = true)
    }

    // Floating musical notes
    for (i in 0..1) {
        val p = ((t * 0.55f) + i * 0.5f) % 1f
        val nx = if (i == 0) 20f else 138f
        val ny = 42f - p * 26f
        val a = sin(p * PI.toFloat()).coerceIn(0f, 1f)
        val noteColor = if (i == 0) Color(0xFFFF2A85) else Color(0xFF00BBF9)
        drawCircle(Color.White.copy(alpha = a), radius = 6.5f, center = Offset(nx, ny))
        drawCircle(noteColor.copy(alpha = a), radius = 4.5f, center = Offset(nx, ny))
        drawLine(noteColor.copy(alpha = a), Offset(nx + 3.5f, ny), Offset(nx + 3.5f, ny - 14f), strokeWidth = 3f, cap = StrokeCap.Round)
        drawLine(noteColor.copy(alpha = a), Offset(nx + 3.5f, ny - 14f), Offset(nx + 11f, ny - 11f), strokeWidth = 3.5f, cap = StrokeCap.Round)
    }
}

// 16. THUMBS UP
private fun DrawScope.drawThumbsUp(t: Float) {
    val hopY = -6f * abs(sin(t * 5f))
    val thumbScale = 1f + 0.14f * abs(sin(t * 5f))

    drawFloorShadow()
    withTransform({ translate(0f, hopY) }) {
        drawHamsterEars()
        drawHamsterBodyAndHead()
        drawGlossyEyes(winkRight = true)
        drawNoseAndSmile(openMouth = true, showTooth = true)

        // Left resting paw
        drawOval(brush = furBrush(Offset(42f, 106f), 11f), topLeft = Offset(33f, 96f), size = Size(18f, 20f))

        // Big 3D Thumbs-Up Mitten Paw on right
        withTransform({ scale(thumbScale, thumbScale, Offset(126f, 88f)) }) {
            // White contour
            drawCircle(Color.White, radius = 17f, center = Offset(126f, 92f))
            drawRoundRect(Color.White, topLeft = Offset(117f, 67f), size = Size(14f, 20f), cornerRadius = CornerRadius(7f, 7f))
            // Thumb up
            drawRoundRect(
                brush = furBrush(Offset(124f, 77f), 12f),
                topLeft = Offset(119f, 69f),
                size = Size(10f, 18f),
                cornerRadius = CornerRadius(5f, 5f)
            )
            drawRoundRect(
                color = FurOutline,
                topLeft = Offset(119f, 69f),
                size = Size(10f, 18f),
                cornerRadius = CornerRadius(5f, 5f),
                style = Stroke(width = 1.5f)
            )
            // Fist
            drawCircle(brush = furBrush(Offset(126f, 92f), 14f), radius = 13.5f, center = Offset(126f, 92f))
            drawCircle(color = FurOutline, radius = 13.5f, center = Offset(126f, 92f), style = Stroke(width = 1.5f))
            drawCircle(brush = cheekBrush(Offset(126f, 92f), 6f), radius = 5f, center = Offset(126f, 92f))
        }
    }
    drawStarSparkle(136f, 52f, 9f, Color(0xFFFFD43B), rotationDeg = t * 45f)
}

// 17. BURROW PEEK
private fun DrawScope.drawBurrowPeek(t: Float) {
    // 2.6s pop-up / peek / duck cycle
    val cycle = (t % 2.6f) / 2.6f
    val popOffset = when {
        cycle < 0.2f -> (1f - cycle / 0.2f) * 28f
        cycle < 0.72f -> 0f
        cycle < 0.88f -> ((cycle - 0.72f) / 0.16f) * 28f
        else -> 28f
    }
    val lookTurn = if (cycle in 0.25f..0.68f) 4f * sin((cycle - 0.25f) * 14f) else 0f

    // Back rim of 3D dug-out soil mound
    val moundPath = Path().apply {
        moveTo(16f, 126f)
        cubicTo(18f, 102f, 46f, 96f, 80f, 96f)
        cubicTo(114f, 96f, 142f, 102f, 144f, 126f)
        cubicTo(144f, 142f, 118f, 148f, 80f, 148f)
        cubicTo(42f, 148f, 16f, 142f, 16f, 126f)
        close()
    }
    drawPath(moundPath, color = Color.White, style = Stroke(width = 8f, join = StrokeJoin.Round))
    drawPath(
        moundPath,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFA46A3E), Color(0xFF7A4924), Color(0xFF4F2C12)),
            start = Offset(80f, 96f),
            end = Offset(80f, 148f)
        )
    )
    // Dark burrow hole pit
    drawOval(
        color = Color(0xFF211005),
        topLeft = Offset(32f, 102f),
        size = Size(96f, 28f)
    )

    // Popping hamster from inside the burrow
    withTransform({
        clipRect(left = 0f, top = 0f, right = 160f, bottom = 122f)
        translate(lookTurn, popOffset)
    }) {
        drawHamsterEars(leftCenter = Offset(46f, 46f), rightCenter = Offset(114f, 46f))
        drawHamsterBodyAndHead(drawFeet = false)
        drawGlossyEyes(leftX = 60f + lookTurn * 0.4f, rightX = 100f + lookTurn * 0.4f, y = 62f)
        drawNoseAndSmile(noseY = 72f, openMouth = true, showTooth = true)
    }

    // Front soil lip & pebbles overlapping the burrow rim
    val frontLip = Path().apply {
        moveTo(22f, 118f)
        quadraticTo(80f, 134f, 138f, 118f)
        quadraticTo(136f, 144f, 80f, 146f)
        quadraticTo(24f, 144f, 22f, 118f)
        close()
    }
    drawPath(
        frontLip,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF9C6236), Color(0xFF5E3416)),
            start = Offset(80f, 116f),
            end = Offset(80f, 146f)
        )
    )
    drawCircle(Color(0xFFB57C4E), radius = 4.5f, center = Offset(44f, 132f))
    drawCircle(Color(0xFF6B3D1A), radius = 3.5f, center = Offset(112f, 134f))
    drawCircle(Color(0xFFB57C4E), radius = 3.2f, center = Offset(82f, 137f))

    // Paws gripping the front dirt edge
    if (popOffset < 20f) {
        drawOval(brush = furBrush(Offset(54f, 119f), 11f), topLeft = Offset(44f, 111f), size = Size(20f, 16f))
        drawOval(color = FurOutline, topLeft = Offset(44f, 111f), size = Size(20f, 16f), style = Stroke(width = 1.4f))
        drawOval(brush = furBrush(Offset(106f, 119f), 11f), topLeft = Offset(96f, 111f), size = Size(20f, 16f))
        drawOval(color = FurOutline, topLeft = Offset(96f, 111f), size = Size(20f, 16f), style = Stroke(width = 1.4f))
    }
}

// 18. COZY RAMEN
private fun DrawScope.drawCozyRamen(t: Float) {
    val liftY = -10f * (0.5f + 0.5f * sin(t * 4.5f))

    drawFloorShadow(cy = 144f, rx = 46f, ry = 8f)
    drawHamsterEars()
    drawHamsterBodyAndHead(drawFeet = false)

    // Red/white Japanese chef hachimaki headband
    val band = Path().apply {
        moveTo(35f, 43f)
        quadraticTo(80f, 34f, 125f, 43f)
    }
    drawPath(band, color = Color.White, style = Stroke(width = 8.5f, cap = StrokeCap.Round))
    drawPath(band, color = Color(0xFFE11D48), style = Stroke(width = 4f, cap = StrokeCap.Round))

    drawGlossyEyes(y = 56f)
    drawNoseAndSmile(noseY = 66f, openMouth = true, showTooth = false)

    // Lifting chopsticks & golden noodle strands
    withTransform({ translate(0f, liftY) }) {
        // Golden wavy noodle strands hanging into the bowl
        for (nx in listOf(73f, 80f, 87f)) {
            val noodle = Path().apply {
                moveTo(nx, 76f)
                quadraticTo(nx - 4f, 88f, nx, 100f - liftY)
            }
            drawPath(noodle, color = Color(0xFFFFD166), style = Stroke(width = 3.4f, cap = StrokeCap.Round))
        }
        // Chopsticks
        drawLine(Color(0xFF8D5524), Offset(66f, 74f), Offset(124f, 66f), strokeWidth = 3.5f, cap = StrokeCap.Round)
        drawLine(Color(0xFF8D5524), Offset(66f, 79f), Offset(124f, 75f), strokeWidth = 3.5f, cap = StrokeCap.Round)
        // Right paw holding chopsticks
        drawCircle(brush = furBrush(Offset(112f, 74f), 11f), radius = 10.5f, center = Offset(112f, 74f))
        drawCircle(color = FurOutline, radius = 10.5f, center = Offset(112f, 74f), style = Stroke(width = 1.4f))
    }

    // 3D Glossy Orange Ceramic Ramen Bowl in foreground
    val bowlPath = Path().apply {
        moveTo(32f, 100f)
        lineTo(128f, 100f)
        cubicTo(124f, 134f, 104f, 142f, 80f, 142f)
        cubicTo(56f, 142f, 36f, 134f, 32f, 100f)
        close()
    }
    drawPath(bowlPath, color = Color.White, style = Stroke(width = 6f, join = StrokeJoin.Round))
    drawPath(
        bowlPath,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFF6B35), Color(0xFFD9381E), Color(0xFF8F1D0B)),
            start = Offset(32f, 100f),
            end = Offset(128f, 142f)
        )
    )
    // Gold rim band + Narutomaki fishcake swirl
    drawLine(Color(0xFFFFD166), Offset(36f, 108f), Offset(124f, 108f), strokeWidth = 2.8f)
    drawCircle(Color.White, radius = 8f, center = Offset(56f, 99f))
    drawCircle(Color(0xFFFF4D8D), radius = 3.5f, center = Offset(56f, 99f), style = Stroke(width = 2f))
    drawCircle(Color(0xFF2EC4B6), radius = 4f, center = Offset(98f, 99f))
}

// 19. DJ TURNTABLE
private fun DrawScope.drawDjTurntable(t: Float) {
    val headBob = 3.5f * abs(sin(t * 8f))
    val spinDeg = (t * 360f) % 360f
    val scratchX = 5f * sin(t * 16f)

    drawFloorShadow(cy = 145f, rx = 50f, ry = 8f)

    // Floating Neon Equalizer Bars in background
    val eqColors = listOf(Color(0xFF00F5D4), Color(0xFFFF2A85), Color(0xFFFEE440), Color(0xFF00BBF9))
    for (i in 0..3) {
        val bx = if (i < 2) 16f + i * 10f else 124f + (i - 2) * 10f
        val bh = 12f + 18f * abs(sin(t * (7f + i * 2f) + i))
        drawRoundRect(
            color = eqColors[i],
            topLeft = Offset(bx, 90f - bh),
            size = Size(6f, bh),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }

    withTransform({ translate(0f, headBob) }) {
        drawHamsterEars()
        drawHamsterBodyAndHead(drawFeet = false)

        // Red Studio DJ Headphones
        val band = Path().apply {
            moveTo(28f, 58f)
            cubicTo(28f, 8f, 132f, 8f, 132f, 58f)
        }
        drawPath(band, color = Color(0xFFE11D48), style = Stroke(width = 7f, cap = StrokeCap.Round))
        drawRoundRect(Color(0xFFE11D48), topLeft = Offset(20f, 44f), size = Size(14f, 26f), cornerRadius = CornerRadius(7f, 7f))
        drawRoundRect(Color(0xFFE11D48), topLeft = Offset(126f, 44f), size = Size(14f, 26f), cornerRadius = CornerRadius(7f, 7f))

        // Glowing Cyber Visor Shades
        val visor = Path().apply {
            moveTo(38f, 47f)
            lineTo(122f, 47f)
            lineTo(114f, 65f)
            lineTo(80f, 60f)
            lineTo(46f, 65f)
            close()
        }
        drawPath(visor, color = Color.White, style = Stroke(width = 3.5f, join = StrokeJoin.Round))
        drawPath(
            visor,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFF007F), Color(0xFF7928CA), Color(0xFF00F5D4)),
                start = Offset(38f, 47f),
                end = Offset(122f, 65f)
            )
        )
        drawNoseAndSmile(noseY = 69f, openMouth = true, showTooth = true)
    }

    // 3D DJ Turntable Deck at bottom
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(22f - 3f, 106f - 3f),
        size = Size(116f + 6f, 34f + 6f),
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF0F172A))),
        topLeft = Offset(22f, 106f),
        size = Size(116f, 34f),
        cornerRadius = CornerRadius(8f, 8f)
    )
    // Spinning Vinyl Record Disc
    withTransform({ rotate(spinDeg, Offset(66f, 123f)) }) {
        drawCircle(Color(0xFF111827), radius = 14f, center = Offset(66f, 123f))
        drawCircle(Color(0xFF38BDF8), radius = 14f, center = Offset(66f, 123f), style = Stroke(width = 1.4f))
        drawCircle(Color(0xFFFF2A85), radius = 5f, center = Offset(66f, 123f))
        drawLine(Color.White.copy(alpha = 0.6f), Offset(55f, 123f), Offset(77f, 123f), strokeWidth = 1.5f)
    }
    // Right paw scratching vinyl
    drawOval(
        brush = furBrush(Offset(74f + scratchX, 114f), 11f),
        topLeft = Offset(64f + scratchX, 106f),
        size = Size(20f, 16f)
    )
}

// 20. ASTRO FLOAT (SPACE FLOAT)
private fun DrawScope.drawAstroFloat(t: Float) {
    val floatY = 6f * sin(t * 2.2f)
    val floatRot = -4f + 6f * sin(t * 1.6f)

    // Twinkling space stars around astronaut
    drawStarSparkle(22f, 34f, 7f * (0.6f + 0.4f * abs(sin(t * 3f))), Color(0xFFFFD43B), rotationDeg = t * 25f)
    drawStarSparkle(138f, 44f, 8f * (0.6f + 0.4f * abs(cos(t * 3.5f))), Color(0xFF38BDF8), rotationDeg = -t * 30f)
    drawCircle(Color(0xFFA855F7), radius = 4f, center = Offset(24f, 112f))

    // Jetpack thruster puffs
    val puff = (t * 1.1f) % 1f
    drawCircle(
        color = Color(0xAA7EE8FA),
        radius = 5f + puff * 8f,
        center = Offset(34f - puff * 12f, 124f + puff * 10f),
        alpha = (1f - puff).coerceIn(0f, 1f)
    )
    drawCircle(
        color = Color(0xAA7EE8FA),
        radius = 5f + puff * 8f,
        center = Offset(126f + puff * 12f, 124f + puff * 10f),
        alpha = (1f - puff).coerceIn(0f, 1f)
    )

    withTransform({
        translate(0f, floatY)
        rotate(floatRot, Offset(80f, 84f))
    }) {
        // 3D White Astronaut Space Suit Body
        val suitPath = Path().apply {
            moveTo(38f, 92f)
            cubicTo(32f, 126f, 48f, 138f, 80f, 138f)
            cubicTo(112f, 138f, 128f, 126f, 122f, 92f)
            close()
        }
        drawPath(suitPath, color = Color.White, style = Stroke(width = 8f, join = StrokeJoin.Round))
        drawPath(
            suitPath,
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFF94A3B8)),
                center = Offset(72f, 104f),
                radius = 56f
            )
        )
        drawPath(suitPath, color = Color(0xFF475569), style = Stroke(width = 1.6f))
        // Chest mission control module
        drawRoundRect(Color(0xFF1E293B), topLeft = Offset(66f, 106f), size = Size(28f, 16f), cornerRadius = CornerRadius(4f, 4f))
        drawCircle(Color(0xFF22C55E), radius = 2.6f, center = Offset(73f, 114f))
        drawCircle(Color(0xFFEF4444), radius = 2.6f, center = Offset(80f, 114f))
        drawCircle(Color(0xFF38BDF8), radius = 2.6f, center = Offset(87f, 114f))

        // Floating Space Boots & Gloves
        drawOval(Color(0xFFE2E8F0), topLeft = Offset(24f, 88f), size = Size(18f, 16f))
        drawOval(Color(0xFF475569), topLeft = Offset(24f, 88f), size = Size(18f, 16f), style = Stroke(width = 1.4f))
        drawOval(Color(0xFFE2E8F0), topLeft = Offset(118f, 88f), size = Size(18f, 16f))
        drawOval(Color(0xFF475569), topLeft = Offset(118f, 88f), size = Size(18f, 16f), style = Stroke(width = 1.4f))

        drawOval(Color(0xFF38BDF8), topLeft = Offset(44f, 131f), size = Size(24f, 13f))
        drawOval(Color(0xFF38BDF8), topLeft = Offset(92f, 131f), size = Size(24f, 13f))

        // Hamster Head Inside Crystal-Clear Helmet
        drawCircle(Color.White, radius = 55f, center = Offset(80f, 58f))
        drawHamsterEars(leftCenter = Offset(48f, 38f), rightCenter = Offset(112f, 38f))
        drawOval(
            brush = furBrush(Offset(80f, 60f), 44f),
            topLeft = Offset(38f, 26f),
            size = Size(84f, 68f)
        )
        drawOval(
            brush = bellyBrush(Offset(80f, 70f), 32f),
            topLeft = Offset(48f, 52f),
            size = Size(64f, 38f)
        )
        drawOval(brush = cheekBrush(Offset(49f, 70f), 11f), topLeft = Offset(38f, 61f), size = Size(22f, 17f), alpha = 0.78f)
        drawOval(brush = cheekBrush(Offset(111f, 70f), 11f), topLeft = Offset(100f, 61f), size = Size(22f, 17f), alpha = 0.78f)
        drawGlossyEyes(y = 55f, radius = 8.5f)
        drawNoseAndSmile(noseY = 65f, openMouth = true, showTooth = true)

        // Metallic Helmet Neck Ring
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFF94A3B8), Color(0xFFE2E8F0), Color(0xFF64748B))),
            topLeft = Offset(36f, 88f),
            size = Size(88f, 11f),
            cornerRadius = CornerRadius(5.5f, 5.5f)
        )
        drawRoundRect(
            color = Color(0xFF334155),
            topLeft = Offset(36f, 88f),
            size = Size(88f, 11f),
            cornerRadius = CornerRadius(5.5f, 5.5f),
            style = Stroke(width = 1.5f)
        )

        // Crystal-Clear Glass Bubble Dome & Specular Highlights (leaves face 100% crisp)
        drawCircle(
            color = Color(0x227EE8FA),
            radius = 51f,
            center = Offset(80f, 58f)
        )
        drawCircle(
            color = Color(0xFF67E8F9),
            radius = 51f,
            center = Offset(80f, 58f),
            style = Stroke(width = 2.6f)
        )
        // Curved glass rim highlight arc
        val glassHighlight = Path().apply {
            moveTo(41f, 44f)
            cubicTo(48f, 22f, 70f, 14f, 92f, 17f)
        }
        drawPath(glassHighlight, color = Color.White.copy(alpha = 0.85f), style = Stroke(width = 4.5f, cap = StrokeCap.Round))
    }
}
