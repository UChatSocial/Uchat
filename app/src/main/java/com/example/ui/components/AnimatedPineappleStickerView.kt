package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * All 20 animated 3D Pineapple Anna stickers with their exact tap-burst emoji symbols.
 */
enum class PineappleStickerVariant(
    val id: String,
    val label: String,
    val particles: List<String>
) {
    HAPPY_WAVE("sticker_pineapple_happy", "Happy Wave", listOf("✨", "⭐", "💛", "🍍")),
    ROFL("sticker_pineapple_rofl", "ROFL Laugh", listOf("😂", "💧", "🤣", "✨")),
    IN_LOVE("sticker_pineapple_love", "In Love", listOf("❤", "💖", "💕", "✨")),
    COOL_SWAG("sticker_pineapple_cool", "Cool Swag", listOf("😎", "⭐", "🤙", "✨")),
    ANGRY_FURIOUS("sticker_pineapple_angry", "Angry Furious", listOf("💢", "🔥", "😤", "💥")),
    CRYING_SAD("sticker_pineapple_sad", "Crying Sad", listOf("😢", "💧", "💙", "🌧")),
    SHOCKED("sticker_pineapple_shock", "Shocked", listOf("😱", "❗", "⚡", "💥")),
    WINKING_FLIRTY("sticker_pineapple_wink", "Winking", listOf("😉", "✌", "✨", "💛")),
    THINKING("sticker_pineapple_think", "Thinking", listOf("🤔", "❓", "💡", "✨")),
    SLEEPY("sticker_pineapple_sleep", "Sleepy", listOf("😴", "💤", "🌙", "✨")),
    PARTY("sticker_pineapple_party", "Party", listOf("🎉", "🎊", "🥳", "⭐")),
    NERVOUS("sticker_pineapple_nervous", "Nervous", listOf("😰", "💧", "😬", "⚡")),
    SILLY("sticker_pineapple_silly", "Silly", listOf("😜", "🤪", "✨", "🍍")),
    SHY_BLUSH("sticker_pineapple_shy", "Shy Blush", listOf("😳", "🌸", "💕", "✨")),
    DIZZY("sticker_pineapple_dizzy", "Dizzy", listOf("😵", "💫", "❓", "🌀")),
    PROUD_FLEX("sticker_pineapple_proud", "Proud Flex", listOf("💪", "✨", "⭐", "🏆")),
    DISGUSTED("sticker_pineapple_ew", "Disgusted", listOf("🤢", "😖", "💨", "✋")),
    SCARED("sticker_pineapple_scared", "Scared", listOf("😨", "💧", "⚡", "❗")),
    SMUG("sticker_pineapple_smug", "Smug", listOf("😏", "😈", "✨", "💛")),
    GRATEFUL_NAMASTE("sticker_pineapple_namaste", "Namaste", listOf("🙏", "✨", "💛", "🌸"))
}

private data class PineappleBurstParticle(
    val id: Long,
    val emoji: String,
    val txFactor: Float,
    val tyFactor: Float,
    val rotDeg: Float,
    val startTimeSec: Float
)

/**
 * Renders one of the 20 animated 3D Pineapple Anna stickers in a 240x240 vector coordinate
 * space with 60fps articulated animations, snappy `springPop` bounce on tap, and an
 * 8-symbol emoji micro-particle burst (`particleBurst`) matching the exact spec.
 */
@Composable
fun AnimatedPineappleStickerView(
    variant: PineappleStickerVariant,
    label: String,
    burstSignal: Int = 0,
    modifier: Modifier = Modifier
) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    var popStartSec by remember { mutableFloatStateOf(-10f) }
    var particleSeq by remember { mutableLongStateOf(0L) }
    val activeParticles = remember { mutableStateListOf<PineappleBurstParticle>() }

    // Continuous 60fps animation clock in elapsed seconds
    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val sec = (now - startNanos) / 1_000_000_000f
                timeSec = sec
                if (activeParticles.isNotEmpty()) {
                    var i = activeParticles.lastIndex
                    while (i >= 0) {
                        if (sec - activeParticles[i].startTimeSec >= 0.78f) {
                            activeParticles.removeAt(i)
                        }
                        i--
                    }
                }
            }
        }
    }

    // Trigger springPop (480ms) + 8-symbol micro-particle burst (780ms) whenever burstSignal increments
    LaunchedEffect(burstSignal) {
        if (burstSignal > 0) {
            val nowSec = timeSec
            popStartSec = nowSec
            val symbols = variant.particles
            val count = 8
            for (i in 0 until count) {
                val angle = (2.0 * PI * i) / count + (Random.nextDouble() - 0.5) * 0.45
                val dist = 46f + Random.nextFloat() * 44f
                val tx = (cos(angle) * dist).toFloat()
                val ty = (sin(angle) * dist).toFloat() - 16f
                val rot = (Random.nextFloat() - 0.5f) * 80f
                particleSeq += 1L
                activeParticles.add(
                    PineappleBurstParticle(
                        id = particleSeq,
                        emoji = symbols[i % symbols.size],
                        txFactor = tx,
                        tyFactor = ty,
                        rotDeg = rot,
                        startTimeSec = nowSec
                    )
                )
            }
        }
    }

    // Compute springPop transform (0.48s cubic-bezier(0.34, 1.56, 0.64, 1))
    val popElapsed = timeSec - popStartSec
    val popScale: Float
    val popRot: Float
    if (popElapsed in 0f..0.48f) {
        val p = (popElapsed / 0.48f).coerceIn(0f, 1f)
        popScale = evalKeyframes(
            p = p,
            easing = ::pineEaseSpringPop,
            stops = listOf(
                0f to 1f,
                0.25f to 0.84f,
                0.60f to 1.16f,
                0.82f to 0.97f,
                1f to 1f
            )
        )
        popRot = evalKeyframes(
            p = p,
            easing = ::pineEaseSpringPop,
            stops = listOf(
                0f to 0f,
                0.25f to -4f,
                0.60f to 3f,
                0.82f to -1f,
                1f to 0f
            )
        )
    } else {
        popScale = 1f
        popRot = 0f
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer { clip = false }
            .semantics { contentDescription = label }
    ) {
        val minDimPx = constraints.maxWidth.coerceAtMost(constraints.maxHeight).coerceAtLeast(1)
        val particleScalePx = (minDimPx / 180f).coerceIn(0.65f, 1.35f)
        val emojiFontSp = (20f * (minDimPx / 420f).coerceIn(0.72f, 1.15f)).sp

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = popScale
                    scaleY = popScale
                    rotationZ = popRot
                    clip = false
                }
        ) {
            val scale = minOf(size.width, size.height) / 240f
            val ox = (size.width - 240f * scale) * 0.5f
            val oy = (size.height - 240f * scale) * 0.5f
            withTransform({
                translate(ox, oy)
                scale(scale, scale, Offset.Zero)
            }) {
                drawPineappleEmotion(variant = variant, timeSec = timeSec)
            }
        }

        // Unclipped 8-emoji micro-particle burst overlay
        if (activeParticles.isNotEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { clip = false }
            ) {
                activeParticles.forEach { particle ->
                    val rawP = ((timeSec - particle.startTimeSec) / 0.78f).coerceIn(0f, 1f)
                    val eased = pineEaseParticleBurst(rawP)
                    val pAlpha = if (rawP <= 0.70f) 1f else ((1f - rawP) / 0.30f).coerceIn(0f, 1f)
                    val pScale = 0.35f + (1.15f - 0.35f) * eased
                    Text(
                        text = particle.emoji,
                        fontSize = emojiFontSp,
                        modifier = Modifier.graphicsLayer {
                            translationX = particle.txFactor * particleScalePx * eased
                            translationY = particle.tyFactor * particleScalePx * eased
                            scaleX = pScale
                            scaleY = pScale
                            rotationZ = particle.rotDeg * eased
                            alpha = pAlpha
                        }
                    )
                }
            }
        }
    }
}

// ============================================================
// CSS Cubic-Bezier & Keyframe Evaluation Helpers
// ============================================================

internal fun pinePhase(timeSec: Float, durationSec: Float, delaySec: Float = 0f): Float {
    val shifted = (timeSec - delaySec) % durationSec
    val positive = if (shifted < 0f) shifted + durationSec else shifted
    return (positive / durationSec).coerceIn(0f, 1f)
}

internal fun solveCubicBezier(t: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    if (t <= 0f) return 0f
    if (t >= 1f) return 1f
    var u = t
    for (iter in 0 until 6) {
        val inv = 1f - u
        val x = 3f * inv * inv * u * x1 + 3f * inv * u * u * x2 + u * u * u
        val dx = 3f * inv * inv * x1 + 6f * inv * u * (x2 - x1) + 3f * u * u * (1f - x2)
        if (abs(dx) < 1e-5f) break
        val next = u - (x - t) / dx
        u = next.coerceIn(0f, 1f)
    }
    val inv = 1f - u
    return 3f * inv * inv * u * y1 + 3f * inv * u * u * y2 + u * u * u
}

internal fun pineEaseLinear(t: Float): Float = t.coerceIn(0f, 1f)
internal fun pineEaseInOut(t: Float): Float = solveCubicBezier(t, 0.42f, 0f, 0.58f, 1f)
internal fun pineEaseOut(t: Float): Float = solveCubicBezier(t, 0f, 0f, 0.58f, 1f)
internal fun pineEaseIn(t: Float): Float = solveCubicBezier(t, 0.42f, 0f, 1f, 1f)
internal fun pineEaseSpringPop(t: Float): Float = solveCubicBezier(t, 0.34f, 1.56f, 0.64f, 1f)
internal fun pineEaseParticleBurst(t: Float): Float = solveCubicBezier(t, 0.16f, 1f, 0.3f, 1f)

internal fun evalKeyframes(
    p: Float,
    easing: (Float) -> Float,
    stops: List<Pair<Float, Float>>
): Float {
    if (p <= stops.first().first) return stops.first().second
    if (p >= stops.last().first) return stops.last().second
    for (i in 0 until stops.lastIndex) {
        val (t0, v0) = stops[i]
        val (t1, v1) = stops[i + 1]
        if (p in t0..t1) {
            val span = (t1 - t0).coerceAtLeast(1e-5f)
            val local = ((p - t0) / span).coerceIn(0f, 1f)
            return v0 + (v1 - v0) * easing(local)
        }
    }
    return stops.last().second
}

internal fun parsePinePath(d: String): Path = PathParser().parsePathString(d).toPath()

// ============================================================
// Shared 3D Realistic Pineapple Colors, Paths & Primitives
// ============================================================

internal object PineColors {
    val BodyOutline = Color(0xFF7C2D12)
    val AngryOutline = Color(0xFF7F1D1D)
    val LeafMidStroke = Color(0xFF14532D)
    val LeafFrontStroke = Color(0xFF15803D)
    val EyeStroke = Color(0xFF334155)
    val PupilDark = Color(0xFF0F172A)
    val LineEyeDark = Color(0xFF1E293B)
    val BrowBrown = Color(0xFF5C1D0C)
    val MouthDark = Color(0xFF450A0A)
    val MouthInside = Color(0xFF7F1D1D)
    val BlushPink = Color(0xFFFB7185)
    val BlushRose = Color(0xFFF43F5E)
    val TearStroke = Color(0xFF0284C7)

    val HandGrad = Brush.linearGradient(
        0.00f to Color(0xFFFEF08A),
        0.48f to Color(0xFFF59E0B),
        1.00f to Color(0xFFB45309),
        start = Offset(40f, 80f),
        end = Offset(200f, 200f)
    )

    val LeafBackGrad = Brush.linearGradient(
        0.00f to Color(0xFF15803D),
        1.00f to Color(0xFF052E16),
        start = Offset(120f, 24f),
        end = Offset(120f, 104f)
    )

    val LeafMidGrad = Brush.linearGradient(
        0.00f to Color(0xFF4ADE80),
        0.52f to Color(0xFF16A34A),
        1.00f to Color(0xFF14532D),
        start = Offset(66f, 12f),
        end = Offset(174f, 102f)
    )

    val LeafFrontGrad = Brush.linearGradient(
        0.00f to Color(0xFFBEF264),
        0.42f to Color(0xFF22C55E),
        1.00f to Color(0xFF15803D),
        start = Offset(120f, 32f),
        end = Offset(120f, 107f)
    )

    val PineBodyGrad = Brush.radialGradient(
        0.00f to Color(0xFFFEF08A),
        0.28f to Color(0xFFFACC15),
        0.62f to Color(0xFFEA580C),
        0.88f to Color(0xFF9A3412),
        1.00f to Color(0xFF6C220B),
        center = Offset(104f, 127f),
        radius = 82f
    )

    val PineAngryGrad = Brush.radialGradient(
        0.00f to Color(0xFFFCA5A5),
        0.28f to Color(0xFFEF4444),
        0.65f to Color(0xFFDC2626),
        1.00f to Color(0xFF7F1D1D),
        center = Offset(105.6f, 126.5f),
        radius = 81.2f
    )

    val PineSpecularGrad = Brush.radialGradient(
        0.00f to Color(0xFFFFFFFF).copy(alpha = 0.62f),
        0.45f to Color(0xFFFEF9C3).copy(alpha = 0.18f),
        1.00f to Color(0xFFFFFFFF).copy(alpha = 0f),
        center = Offset(92.6f, 113f),
        radius = 36.5f
    )

    val PineAoTopGrad = Brush.linearGradient(
        0.00f to Color(0xFF451A03).copy(alpha = 0.62f),
        0.55f to Color(0xFF78350F).copy(alpha = 0.18f),
        1.00f to Color(0xFF78350F).copy(alpha = 0f),
        start = Offset(120f, 94f),
        end = Offset(120f, 120f)
    )

    val ShadesGrad = Brush.linearGradient(
        0.00f to Color(0xFF475569),
        0.45f to Color(0xFF0F172A),
        1.00f to Color(0xFF020617),
        start = Offset(80f, 133f),
        end = Offset(160f, 157f)
    )

    val AuraGrad = Brush.radialGradient(
        0.00f to Color(0xFFFEF08A).copy(alpha = 0.70f),
        0.65f to Color(0xFFFDE047).copy(alpha = 0.22f),
        1.00f to Color(0xFFFEF08A).copy(alpha = 0f),
        center = Offset(120f, 145f),
        radius = 78f
    )
}

internal object PineSharedPaths {
    // 11 Multi-layered 3D Crown Leaves
    val crownBack = listOf(
        parsePinePath("M120 96 C106 64, 88 38, 74 26 C92 42, 106 60, 113 96 Z"),
        parsePinePath("M120 96 C134 64, 152 38, 166 26 C148 42, 134 60, 127 96 Z"),
        parsePinePath("M111 98 C90 78, 68 62, 54 57 C74 66, 92 80, 104 103 Z"),
        parsePinePath("M129 98 C150 78, 172 62, 186 57 C166 66, 148 80, 136 103 Z")
    )
    val crownMid = listOf(
        parsePinePath("M120 98 C102 70, 84 48, 66 42 C86 56, 102 74, 112 102 Z"),
        parsePinePath("M120 98 C138 70, 156 48, 174 42 C154 56, 138 74, 128 102 Z"),
        parsePinePath("M120 96 C115 60, 115 32, 120 12 C125 32, 125 60, 120 96 Z")
    )
    val crownFront = listOf(
        parsePinePath("M114 102 C98 84, 82 74, 65 74 C85 81, 98 92, 108 107 Z"),
        parsePinePath("M126 102 C142 84, 158 74, 175 74 C155 81, 142 92, 132 107 Z"),
        parsePinePath("M118 104 C111 74, 107 50, 100 32 C111 52, 118 74, 122 104 Z"),
        parsePinePath("M122 104 C129 74, 133 50, 140 32 C129 52, 122 74, 118 104 Z")
    )

    // Pineapple Body Clip, Scales & Shadows
    val bodyScalesClip = Path().apply {
        addOval(Rect(120f - 47.2f, 152f - 57.2f, 120f + 47.2f, 152f + 57.2f))
    }
    val scaleCrevice = parsePinePath("M12 0 L24 11 L12 22 L0 11 Z")
    val scaleBevel = parsePinePath("M12 2.2 L21.5 11 L12 19.5 L2.5 11 Z")
    val scaleBract = parsePinePath("M9.4 12.2 Q12 7.2 14.6 12.2 Q12 13.8 9.4 12.2 Z")
    val bodyAoTop = parsePinePath("M84 105 Q120 120 156 105 Q142 94 120 94 Q98 94 84 105 Z")
    val bodyRimShadow = parsePinePath("M74 166 A48 58 0 0 0 166 166 A54 36 0 0 1 74 166 Z")

    // Open Hand Fingers
    val openFinger1 = parsePinePath("M-8 -3 C-13 -11, -7 -16, -3 -9")
    val openFinger2 = parsePinePath("M-3 -10 C-4 -18, 2 -18, 2 -10")
    val openFinger3 = parsePinePath("M3 -9 C6 -17, 11 -14, 7 -6")
}

internal fun DrawScope.drawFloorShadow(scale: Float = 1f, alphaMul: Float = 1f) {
    withTransform({
        scale(scale, scale, pivot = Offset(120f, 218f))
    }) {
        withTransform({
            translate(120f, 218f)
            scale(1f, 9.5f / 44f, pivot = Offset.Zero)
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to Color(0xFF0F172A).copy(alpha = 0.32f * alphaMul),
                    0.65f to Color(0xFF0F172A).copy(alpha = 0.12f * alphaMul),
                    1.00f to Color(0xFF0F172A).copy(alpha = 0f),
                    center = Offset.Zero,
                    radius = 44f
                ),
                radius = 44f,
                center = Offset.Zero
            )
        }
    }
}

internal fun DrawScope.drawPineCrown() {
    PineSharedPaths.crownBack.forEach { path ->
        drawPath(path = path, brush = PineColors.LeafBackGrad)
    }
    PineSharedPaths.crownMid.forEach { path ->
        drawPath(path = path, brush = PineColors.LeafMidGrad)
        drawPath(path = path, color = PineColors.LeafMidStroke, style = Stroke(width = 0.9f))
    }
    PineSharedPaths.crownFront.forEach { path ->
        drawPath(path = path, brush = PineColors.LeafFrontGrad)
        drawPath(path = path, color = PineColors.LeafFrontStroke, style = Stroke(width = 0.8f))
    }
}

internal fun DrawScope.drawPineBody(angry: Boolean = false) {
    val bodyTopLeft = Offset(120f - 48f, 152f - 58f)
    val bodySize = Size(96f, 116f)
    drawOval(
        brush = if (angry) PineColors.PineAngryGrad else PineColors.PineBodyGrad,
        topLeft = bodyTopLeft,
        size = bodySize
    )
    drawOval(
        color = if (angry) PineColors.AngryOutline else PineColors.BodyOutline,
        topLeft = bodyTopLeft,
        size = bodySize,
        style = Stroke(width = 1.6f)
    )

    // Detailed 3D Hexagonal/Diamond Pineapple Scale Texture (24x22 userSpaceOnUse)
    clipPath(PineSharedPaths.bodyScalesClip) {
        val creviceColor = Color(0xFF7C2D12).copy(alpha = 0.62f)
        val bevelColor = Color(0xFFFEF08A).copy(alpha = 0.52f)
        val bractColor = Color(0xFF5C1D0C).copy(alpha = 0.72f)
        val dotColor = Color(0xFFFEF9C3).copy(alpha = 0.75f)
        val creviceStroke = Stroke(width = 1.8f)
        val bevelStroke = Stroke(width = 1.05f)
        for (tx in 72..144 step 24) {
            for (ty in 88..198 step 22) {
                withTransform({ translate(tx.toFloat(), ty.toFloat()) }) {
                    drawPath(PineSharedPaths.scaleCrevice, color = creviceColor, style = creviceStroke)
                    drawPath(PineSharedPaths.scaleBevel, color = bevelColor, style = bevelStroke)
                    drawPath(PineSharedPaths.scaleBract, color = bractColor)
                    drawCircle(color = dotColor, radius = 1.05f, center = Offset(12f, 9.2f))
                }
            }
        }
    }

    // Glossy 3D Specular Highlight rotated -14 deg around (102, 132)
    withTransform({
        rotate(-14f, pivot = Offset(102f, 132f))
    }) {
        drawOval(
            brush = PineColors.PineSpecularGrad,
            topLeft = Offset(102f - 26f, 132f - 38f),
            size = Size(52f, 76f)
        )
    }

    // Ambient Occlusion beneath Crown
    drawPath(path = PineSharedPaths.bodyAoTop, brush = PineColors.PineAoTopGrad)

    // Bottom 3D Rim Shadow
    drawPath(
        path = PineSharedPaths.bodyRimShadow,
        color = if (angry) Color(0xFF450A0A).copy(alpha = 0.34f) else Color(0xFF451A03).copy(alpha = 0.30f)
    )
}

internal fun DrawScope.drawHumanEye(
    cx: Float,
    cy: Float,
    rx: Float = 10.5f,
    ry: Float = 12f,
    px: Float = 0f,
    py: Float = 0f,
    pupilR: Float = 5.4f,
    blink: Boolean = true,
    timeSec: Float = 0f
) {
    val blinkScaleY = if (blink) {
        val p = pinePhase(timeSec, 4.2f)
        evalKeyframes(
            p = p,
            easing = ::pineEaseInOut,
            stops = listOf(0f to 1f, 0.92f to 1f, 0.96f to 0.08f, 1f to 1f)
        )
    } else {
        1f
    }

    withTransform({
        if (blinkScaleY != 1f) {
            scale(1f, blinkScaleY, pivot = Offset(cx, cy))
        }
    }) {
        val scleraBrush = Brush.radialGradient(
            0.00f to Color(0xFFFFFFFF),
            0.72f to Color(0xFFF1F5F9),
            1.00f to Color(0xFFCBD5E1),
            center = Offset(cx - rx + rx * 2f * 0.42f, cy - ry + ry * 2f * 0.38f),
            radius = maxOf(rx, ry) * 1.2f
        )
        drawOval(
            brush = scleraBrush,
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f)
        )
        drawOval(
            color = PineColors.EyeStroke,
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 1.6f)
        )

        val irisR = pupilR + 1.4f
        val irisCenter = Offset(cx + px, cy + py)
        val irisBrush = Brush.radialGradient(
            0.00f to Color(0xFF92400E),
            0.55f to Color(0xFF451A03),
            1.00f to Color(0xFF1E1B18),
            center = Offset(irisCenter.x - irisR * 0.16f, irisCenter.y - irisR * 0.24f),
            radius = irisR * 1.16f
        )
        drawCircle(brush = irisBrush, radius = irisR, center = irisCenter)
        drawCircle(color = PineColors.PupilDark, radius = pupilR * 0.62f, center = irisCenter)
        drawCircle(
            color = Color.White,
            radius = 2.6f,
            center = Offset(cx + px - 2.3f, cy + py - 2.6f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.88f),
            radius = 1.2f,
            center = Offset(cx + px + 2.4f, cy + py + 2.2f)
        )
    }
}

internal fun DrawScope.drawArmPath(path: Path, strokeColor: Color = PineColors.BodyOutline) {
    drawPath(
        path = path,
        color = strokeColor,
        style = Stroke(width = 11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        brush = PineColors.HandGrad,
        style = Stroke(width = 7.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

internal fun DrawScope.drawHandCircle(cx: Float, cy: Float, r: Float, strokeWidth: Float = 1.5f) {
    val localBrush = localHandBrush(cx - r, cy - r, r * 2f, r * 2f)
    drawCircle(brush = localBrush, radius = r, center = Offset(cx, cy))
    drawCircle(color = PineColors.BodyOutline, radius = r, center = Offset(cx, cy), style = Stroke(width = strokeWidth))
}

internal fun DrawScope.drawHandEllipse(cx: Float, cy: Float, rx: Float, ry: Float, rotDeg: Float = 0f, strokeWidth: Float = 1.5f) {
    withTransform({
        if (rotDeg != 0f) rotate(rotDeg, pivot = Offset(cx, cy))
    }) {
        val localBrush = localHandBrush(cx - rx, cy - ry, rx * 2f, ry * 2f)
        drawOval(brush = localBrush, topLeft = Offset(cx - rx, cy - ry), size = Size(rx * 2f, ry * 2f))
        drawOval(
            color = PineColors.BodyOutline,
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = strokeWidth)
        )
    }
}

internal fun DrawScope.drawOpenHand(x: Float, y: Float, rot: Float = 0f) {
    withTransform({
        translate(x, y)
        rotate(rot, pivot = Offset.Zero)
    }) {
        val palmBrush = localHandBrush(-9.5f, -10.5f, 19f, 21f)
        drawOval(brush = palmBrush, topLeft = Offset(-9.5f, -10.5f), size = Size(19f, 21f))
        drawOval(
            color = PineColors.BodyOutline,
            topLeft = Offset(-9.5f, -10.5f),
            size = Size(19f, 21f),
            style = Stroke(width = 1.5f)
        )
        val fBrush = localHandBrush(-13f, -18f, 24f, 18f)
        drawPath(PineSharedPaths.openFinger1, brush = fBrush)
        drawPath(PineSharedPaths.openFinger1, color = PineColors.BodyOutline, style = Stroke(width = 1.3f))
        drawPath(PineSharedPaths.openFinger2, brush = fBrush)
        drawPath(PineSharedPaths.openFinger2, color = PineColors.BodyOutline, style = Stroke(width = 1.3f))
        drawPath(PineSharedPaths.openFinger3, brush = fBrush)
        drawPath(PineSharedPaths.openFinger3, color = PineColors.BodyOutline, style = Stroke(width = 1.3f))
    }
}

internal fun DrawScope.drawFistHand(x: Float, y: Float, rot: Float = 0f) {
    withTransform({
        translate(x, y)
        rotate(rot, pivot = Offset.Zero)
    }) {
        val fistBrush = localHandBrush(-9f, -8f, 18f, 16f)
        drawRoundRect(
            brush = fistBrush,
            topLeft = Offset(-9f, -8f),
            size = Size(18f, 16f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color = PineColors.BodyOutline,
            topLeft = Offset(-9f, -8f),
            size = Size(18f, 16f),
            cornerRadius = CornerRadius(6f, 6f),
            style = Stroke(width = 1.6f)
        )
        drawLine(
            color = PineColors.BodyOutline,
            start = Offset(-5f, -2f),
            end = Offset(5f, -2f),
            strokeWidth = 1.3f,
            cap = StrokeCap.Round
        )
    }
}

internal fun localHandBrush(x: Float, y: Float, w: Float, h: Float): Brush =
    Brush.linearGradient(
        0.00f to Color(0xFFFEF08A),
        0.48f to Color(0xFFF59E0B),
        1.00f to Color(0xFFB45309),
        start = Offset(x, y),
        end = Offset(x + w, y + h)
    )

internal fun localTearBrush(cx: Float, cy: Float, r: Float): Brush =
    Brush.radialGradient(
        0.00f to Color(0xFFE0F2FE),
        0.50f to Color(0xFF38BDF8),
        1.00f to Color(0xFF0284C7),
        center = Offset(cx - r * 0.3f, cy - r * 0.4f),
        radius = r * 1.3f
    )
