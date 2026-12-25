package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.core.graphics.PathParser
import java.util.concurrent.ConcurrentHashMap

/**
 * Shared gradients, path cache, glow-tube helpers, and keyframe animations for the
 * bespoke 3D Neon Alphabet & Numbers collection (exact match to user-supplied SVG spec).
 */
internal object NeonAssets {
    private val pathCache = ConcurrentHashMap<String, Path>()

    fun svgPath(d: String, evenOdd: Boolean = false): Path {
        val key = if (evenOdd) "EO:$d" else d
        return pathCache.getOrPut(key) {
            val androidPath = runCatching { PathParser.createPathFromPathData(d) }.getOrNull()
                ?: android.graphics.Path()
            androidPath.asComposePath().apply {
                if (evenOdd) fillType = PathFillType.EvenOdd
            }
        }
    }

    val casingRed = Brush.linearGradient(
        colorStops = arrayOf(0f to Color(0xFFFF3B30), 0.55f to Color(0xFFB91C1C), 1f to Color(0xFF450A0A)),
        start = Offset(0f, 0f), end = Offset(100f, 100f)
    )
    val casingGold = Brush.linearGradient(
        colorStops = arrayOf(0f to Color(0xFFFDE047), 0.5f to Color(0xFFD97706), 1f to Color(0xFF78350F)),
        start = Offset(0f, 0f), end = Offset(0f, 100f)
    )
    val casingBlue = Brush.linearGradient(
        colorStops = arrayOf(0f to Color(0xFF38BDF8), 0.5f to Color(0xFF0369A1), 1f to Color(0xFF0C4A6E)),
        start = Offset(0f, 0f), end = Offset(100f, 100f)
    )
    val casingPink = Brush.linearGradient(
        colorStops = arrayOf(0f to Color(0xFFFF4DA6), 0.55f to Color(0xFFBE185D), 1f to Color(0xFF500724)),
        start = Offset(0f, 0f), end = Offset(100f, 100f)
    )
    val casingViolet = Brush.linearGradient(
        colorStops = arrayOf(0f to Color(0xFFC084FC), 0.55f to Color(0xFF6D28D9), 1f to Color(0xFF2E1065)),
        start = Offset(0f, 0f), end = Offset(100f, 100f)
    )
    val casingGreen = Brush.linearGradient(
        colorStops = arrayOf(0f to Color(0xFFA3E635), 0.55f to Color(0xFF16A34A), 1f to Color(0xFF052E16)),
        start = Offset(0f, 0f), end = Offset(0f, 100f)
    )
    val casing6 = Brush.linearGradient(
        colorStops = arrayOf(0f to Color(0xFF10B981), 0.55f to Color(0xFF0F766E), 1f to Color(0xFF064E3B)),
        start = Offset(0f, 0f), end = Offset(100f, 100f)
    )
    val casingOrange = Brush.linearGradient(
        colorStops = arrayOf(0f to Color(0xFFFBBF24), 0.55f to Color(0xFFEA580C), 1f to Color(0xFF7C2D12)),
        start = Offset(0f, 0f), end = Offset(100f, 100f)
    )
    val casingLime = Brush.linearGradient(
        colorStops = arrayOf(0f to Color(0xFFBEF264), 0.55f to Color(0xFF65A30D), 1f to Color(0xFF1A2E05)),
        start = Offset(0f, 0f), end = Offset(100f, 100f)
    )
    val capMetal = Brush.linearGradient(
        colorStops = arrayOf(0f to Color(0xFF1F2937), 0.45f to Color(0xFFD1D5DB), 1f to Color(0xFF111827)),
        start = Offset(0f, 0f), end = Offset(100f, 0f)
    )

    // Exact glow tint mapping for each SVG filter id
    val glowRed = Color(0xFFFF2D20)
    val glowBlue = Color(0xFF00D2FF)
    val glowGold = Color(0xFFFACC15)
    val glowPink = Color(0xFFFF4DA6)
    val glowGreen = Color(0xFF4ADE80)
    val glowPurple = Color(0xFFA855F7)
    val glowCyan = Color(0xFF22D3EE)
}

internal fun DrawScope.drawGlowPath(
    path: Path,
    tubeColor: Color,
    tubeWidth: Float,
    coreWidth: Float,
    glowColor: Color = tubeColor,
    alpha: Float = 1f,
    coreColor: Color = Color.White,
    join: StrokeJoin = StrokeJoin.Round,
    cap: StrokeCap = StrokeCap.Round,
    pathEffect: PathEffect? = null
) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0.01f) return
    drawPath(path, glowColor.copy(alpha = 0.24f * a), style = Stroke(tubeWidth * 2.15f, cap = cap, join = join, pathEffect = pathEffect))
    drawPath(path, glowColor.copy(alpha = 0.42f * a), style = Stroke(tubeWidth * 1.45f, cap = cap, join = join, pathEffect = pathEffect))
    drawPath(path, tubeColor.copy(alpha = a), style = Stroke(tubeWidth, cap = cap, join = join, pathEffect = pathEffect))
    if (coreWidth > 0f) {
        drawPath(path, coreColor.copy(alpha = a), style = Stroke(coreWidth, cap = cap, join = join, pathEffect = pathEffect))
    }
}

internal fun DrawScope.drawGlowLine(
    start: Offset,
    end: Offset,
    tubeColor: Color,
    tubeWidth: Float,
    coreWidth: Float,
    glowColor: Color = tubeColor,
    alpha: Float = 1f,
    coreColor: Color = Color.White,
    pathEffect: PathEffect? = null
) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0.01f) return
    drawLine(glowColor.copy(alpha = 0.24f * a), start, end, tubeWidth * 2.15f, StrokeCap.Round, pathEffect)
    drawLine(glowColor.copy(alpha = 0.42f * a), start, end, tubeWidth * 1.45f, StrokeCap.Round, pathEffect)
    drawLine(tubeColor.copy(alpha = a), start, end, tubeWidth, StrokeCap.Round, pathEffect)
    if (coreWidth > 0f) {
        drawLine(coreColor.copy(alpha = a), start, end, coreWidth, StrokeCap.Round, pathEffect)
    }
}

internal fun DrawScope.drawGlowBulb(
    center: Offset,
    radius: Float,
    color: Color,
    glowColor: Color,
    alpha: Float
) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0.01f) return
    drawCircle(glowColor.copy(alpha = 0.28f * a), radius * 2.2f, center)
    drawCircle(glowColor.copy(alpha = 0.55f * a), radius * 1.45f, center)
    drawCircle(color.copy(alpha = a), radius, center)
}

internal fun DrawScope.drawMetalCap(center: Offset, radius: Float = 3.6f, fill: Color = Color(0xFF111827)) {
    drawCircle(fill, radius, center)
}

internal fun DrawScope.drawCapMetalCircle(center: Offset, radius: Float = 3.6f, strokeColor: Color? = null, strokeW: Float = 1f) {
    drawCircle(NeonAssets.capMetal, radius, center)
    if (strokeColor != null) drawCircle(strokeColor, radius, center, style = Stroke(strokeW))
}

internal fun DrawScope.drawBespokeNeonChar(glyph: String, timeSec: Float) {
    when (glyph) {
        "A" -> drawNeonA(timeSec)
        "B" -> drawNeonB(timeSec)
        "C" -> drawNeonC(timeSec)
        "D" -> drawNeonD(timeSec)
        "E" -> drawNeonE(timeSec)
        "F" -> drawNeonF(timeSec)
        "G" -> drawNeonG(timeSec)
        "H" -> drawNeonH(timeSec)
        "I" -> drawNeonI(timeSec)
        "J" -> drawNeonJ(timeSec)
        "K" -> drawNeonK(timeSec)
        "L" -> drawNeonL(timeSec)
        "M" -> drawNeonM(timeSec)
        "N" -> drawNeonN(timeSec)
        "O" -> drawNeonO(timeSec)
        "P" -> drawNeonP(timeSec)
        "Q" -> drawNeonQ(timeSec)
        "R" -> drawNeonR(timeSec)
        "S" -> drawNeonS(timeSec)
        "T" -> drawNeonT(timeSec)
        "U" -> drawNeonU(timeSec)
        "V" -> drawNeonV(timeSec)
        "W" -> drawNeonW(timeSec)
        "X" -> drawNeonX(timeSec)
        "Y" -> drawNeonY(timeSec)
        "Z" -> drawNeonZ(timeSec)
        else -> drawBespokeNeonDigitOrSymbol(glyph, timeSec)
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = a.alpha + (b.alpha - a.alpha) * f
    )
}

private fun DrawScope.drawNeonA(t: Float) {
    val body = NeonAssets.svgPath("M42 12 H58 L82 88 H66 L60 68 H40 L34 88 H18 Z M43 54 H57 L50 30 Z", evenOdd = true)
    drawPath(body, NeonAssets.casingRed)
    drawPath(body, Color(0xFFFCA5A5), style = Stroke(2f, join = StrokeJoin.Round))
    drawLine(Color(0xFF220606), Offset(44f, 22f), Offset(28f, 79f), 9.5f, StrokeCap.Round)
    drawLine(Color(0xFF220606), Offset(56f, 22f), Offset(72f, 79f), 9.5f, StrokeCap.Round)
    drawLine(Color(0xFF220606), Offset(39f, 61f), Offset(61f, 61f), 9.5f, StrokeCap.Round)
    drawMetalCap(Offset(44f, 22f), 3.8f); drawMetalCap(Offset(28f, 79f), 3.8f)
    drawMetalCap(Offset(56f, 22f), 3.8f); drawMetalCap(Offset(72f, 79f), 3.8f)
    val aLeft = lerpKeyframes(cyclePhase(t, 1.9f, 0f), floatArrayOf(0f, 0.14f, 0.17f, 0.21f, 0.24f, 0.62f, 0.65f, 0.68f, 1f), floatArrayOf(1f, 0.22f, 1f, 0.3f, 1f, 1f, 0.35f, 1f, 1f))
    val aMain = lerpKeyframes(cyclePhase(t, 2.6f, 0f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.85f, 1f))
    drawGlowLine(Offset(43.5f, 23f), Offset(28.5f, 77f), Color(0xFFFF2D20), 6f, 2.5f, NeonAssets.glowRed, aLeft)
    drawGlowLine(Offset(56.5f, 23f), Offset(71.5f, 77f), Color(0xFFFF2D20), 6f, 2.5f, NeonAssets.glowRed, aMain)
    drawGlowLine(Offset(41f, 61f), Offset(59f, 61f), Color(0xFFFF2D20), 6f, 2.5f, NeonAssets.glowRed, aMain)
}

private fun DrawScope.drawNeonB(t: Float) {
    val casing = NeonAssets.svgPath("M23 14 H56 C72 14 79 22 79 32 C79 40 72 46 65 48 C75 50 81 58 81 68 C81 79 71 86 55 86 H23 Z")
    val top = NeonAssets.svgPath("M32 46 V21 H54 C65 21 71 26 71 33 C71 41 65 46 53 46 Z")
    val bot = NeonAssets.svgPath("M32 47 H55 C67 47 73 54 73 65 C73 75 66 80 54 80 H32 Z")
    drawPath(casing, NeonAssets.casingBlue)
    drawPath(casing, Color(0xFFBAE6FD), style = Stroke(2f, join = StrokeJoin.Round))
    drawPath(top, Color(0xFF1E1E26), style = Stroke(8f, join = StrokeJoin.Round))
    drawPath(bot, Color(0xFF1E1E26), style = Stroke(8f, join = StrokeJoin.Round))
    val p = cyclePhase(t, 2.2f, 0f)
    val aTop = lerpKeyframes(p, floatArrayOf(0f, 0.45f, 0.55f, 0.88f, 1f), floatArrayOf(1f, 1f, 0.32f, 0.32f, 1f))
    val aBot = lerpKeyframes(p, floatArrayOf(0f, 0.45f, 0.55f, 0.88f, 1f), floatArrayOf(0.32f, 0.32f, 1f, 1f, 0.32f))
    drawGlowPath(top, Color(0xFF00D2FF), 5.6f, 2.3f, NeonAssets.glowBlue, aTop)
    drawGlowPath(bot, Color(0xFF00D2FF), 5.6f, 2.3f, NeonAssets.glowBlue, aBot)
}

private fun DrawScope.drawNeonC(t: Float) {
    val c = NeonAssets.svgPath("M74 28 A30 30 0 1 0 74 72")
    drawPath(c, NeonAssets.casingGold, style = Stroke(21f, cap = StrokeCap.Round))
    drawPath(c, Color(0xFF1E1E26), style = Stroke(9.5f, cap = StrokeCap.Round))
    drawMetalCap(Offset(74f, 28f), 4.2f); drawMetalCap(Offset(74f, 72f), 4.2f)
    val phase = 185f - 370f * cyclePhase(t, 2.4f, 0f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(95f, 90f), phase)
    drawGlowPath(c, Color(0xFFFACC15), 6.5f, 2.6f, NeonAssets.glowGold, pathEffect = dash)
}

private fun DrawScope.drawNeonD(t: Float) {
    val d = NeonAssets.svgPath("M25 18 C25 48 27 68 25 82 C62 82 80 68 80 49 C80 30 62 16 25 18 Z")
    drawPath(d, NeonAssets.casingPink, style = Stroke(19f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(d, Color(0xFF2D0A1A), style = Stroke(9.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val a = lerpKeyframes(cyclePhase(t, 2.4f, 0f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.48f, 1f))
    drawGlowPath(d, Color(0xFFFF4DA6), 6.8f, 2.6f, NeonAssets.glowPink, a)
}

private fun DrawScope.drawNeonE(t: Float) {
    val casing = NeonAssets.svgPath("M22 14 H78 V30 H38 V42 H72 V58 H38 V70 H78 V86 H22 Z")
    drawPath(casing, NeonAssets.casingBlue)
    drawPath(casing, Color(0xFF67E8F9), style = Stroke(2f, join = StrokeJoin.Round))
    val bars = listOf(Triple(22f, 72f, 0f), Triple(50f, 65f, 0.3f), Triple(78f, 72f, 0.6f))
    bars.forEach { (y, x2, delay) ->
        drawLine(Color(0xFF1E1E26), Offset(30f, y), Offset(x2, y), 8.2f, StrokeCap.Round)
        val a = lerpKeyframes(cyclePhase(t, 1.6f, delay), floatArrayOf(0f, 0.28f, 0.62f, 1f), floatArrayOf(0.25f, 1f, 1f, 0.25f))
        drawGlowLine(Offset(30f, y), Offset(x2, y), Color(0xFFFF4DA6), 5.8f, 2.4f, NeonAssets.glowPink, a)
    }
}

private fun DrawScope.drawNeonF(t: Float) {
    val casing = NeonAssets.svgPath("M18 11 H82 V33 H44 V46 H70 V66 H44 V89 H18 Z")
    val p = cyclePhase(t, 2.6f, 0f)
    val cAlpha = lerpKeyframes(p, floatArrayOf(0f, 0.12f, 0.45f, 0.88f, 1f), floatArrayOf(0.55f, 0.55f, 1f, 1f, 0.55f))
    drawPath(casing, NeonAssets.casingGold, alpha = cAlpha)
    drawPath(casing, Color(0xFFFDE047).copy(alpha = cAlpha), style = Stroke(2f, join = StrokeJoin.Round))
    val rows = listOf(
        Triple(84f, 36f, 0.00f), Triple(77.5f, 36f, 0.10f), Triple(69f, 36f, 0.20f),
        Triple(60.5f, 62f, 0.30f), Triple(52f, 62f, 0.40f), Triple(43.5f, 36f, 0.50f),
        Triple(35f, 36f, 0.60f), Triple(26.5f, 74f, 0.70f), Triple(18f, 74f, 0.80f)
    )
    rows.forEach { (y, x2, delay) ->
        drawCircle(Color(0xFF2A2012), 2.6f, Offset(25f, y))
        drawCircle(Color(0xFF2A2012), 2.6f, Offset(x2 + 1f, y))
        val a = lerpKeyframes(cyclePhase(t, 2.6f, -delay), floatArrayOf(0f, 0.10f, 0.20f, 0.84f, 0.94f, 1f), floatArrayOf(0.14f, 0.14f, 1f, 1f, 0.14f, 0.14f))
        drawGlowLine(Offset(26f, y), Offset(x2, y), Color(0xFFFACC15), 4.4f, 1.9f, NeonAssets.glowGold, a)
    }
}

private fun DrawScope.drawNeonG(t: Float) {
    val g = NeonAssets.svgPath("M74 28 L60 15 H36 L22 29 V71 L36 85 H65 L78 72 V49 H50")
    drawPath(g, NeonAssets.casingRed, style = Stroke(20f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(g, Color(0xFF1E1E26), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val dash = PathEffect.dashPathEffect(floatArrayOf(95f, 145f), 240f * (1f - cyclePhase(t, 2.0f, 0f)))
    drawGlowPath(g, Color(0xFFFF5A1F), 6.5f, 2.6f, NeonAssets.glowRed, pathEffect = dash)
}

private fun DrawScope.drawNeonH(t: Float) {
    val casing = NeonAssets.svgPath("M20 14 H37 V42 H63 V14 H80 V86 H63 V58 H37 V86 H20 Z")
    drawPath(casing, NeonAssets.casingGold)
    drawPath(casing, Color(0xFFFEF08A), style = Stroke(2f, join = StrokeJoin.Round))
    val ys = listOf(21f, 32.6f, 44.2f, 55.8f, 67.4f, 79f)
    var i = 0
    ys.forEach { y ->
        val a = lerpKeyframes(cyclePhase(t, 1.4f, -(i++) * 0.11f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.22f, 1f))
        drawGlowBulb(Offset(28.5f, y), 3.4f, Color.White, NeonAssets.glowGold, a)
    }
    ys.forEach { y ->
        val a = lerpKeyframes(cyclePhase(t, 1.4f, -(i++) * 0.11f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.22f, 1f))
        drawGlowBulb(Offset(71.5f, y), 3.4f, Color.White, NeonAssets.glowGold, a)
    }
    listOf(42f, 50f, 58f).forEach { x ->
        val a = lerpKeyframes(cyclePhase(t, 1.4f, -(i++) * 0.11f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.22f, 1f))
        drawGlowBulb(Offset(x, 50f), 3.4f, Color.White, NeonAssets.glowGold, a)
    }
}

private fun DrawScope.drawNeonI(t: Float) {
    val casing = NeonAssets.svgPath("M28 14 H72 V29 H58 V71 H72 V86 H28 V71 H42 V29 H28 Z")
    val tube = NeonAssets.svgPath("M35 21 H65 M50 21 V79 M35 79 H65")
    drawPath(casing, NeonAssets.casingGreen)
    drawPath(casing, Color(0xFFBBF7D0), style = Stroke(2f, join = StrokeJoin.Round))
    drawPath(tube, Color(0xFF0B2214), style = Stroke(9f, cap = StrokeCap.Round))
    val a = lerpKeyframes(cyclePhase(t, 1.9f, 0f), floatArrayOf(0f, 0.4f, 0.7f, 1f), floatArrayOf(0.35f, 1f, 1f, 0.35f))
    drawGlowPath(tube, Color(0xFF4ADE80), 6.2f, 2.5f, NeonAssets.glowGreen, a)
}

private fun DrawScope.drawNeonJ(t: Float) {
    drawRoundRect(NeonAssets.capMetal, Offset(53f, 8f), Size(20f, 14f), CornerRadius(3f, 3f))
    drawRoundRect(Color(0xFF111827), Offset(53f, 8f), Size(20f, 14f), CornerRadius(3f, 3f), style = Stroke(1.5f))
    drawLine(Color(0xFF374151), Offset(54f, 12f), Offset(72f, 12f), 1.2f)
    drawLine(Color(0xFF374151), Offset(54f, 17f), Offset(72f, 17f), 1.2f)
    val j = NeonAssets.svgPath("M63 23 V63 A18 18 0 0 1 27 63")
    drawPath(j, NeonAssets.casingGold, style = Stroke(19f, cap = StrokeCap.Round))
    drawPath(j, Color(0xFF1E1E26), style = Stroke(9f, cap = StrokeCap.Round))
    val a = lerpKeyframes(cyclePhase(t, 2.8f, 0f), floatArrayOf(0f, 0.14f, 0.38f, 0.78f, 0.92f, 1f), floatArrayOf(0.3f, 0.3f, 1f, 1f, 0.3f, 0.3f))
    drawGlowPath(j, Color(0xFFFACC15), 7f, 2.7f, NeonAssets.glowGold, a)
}

private fun DrawScope.drawNeonK(t: Float) {
    val casing = NeonAssets.svgPath("M20 12 H40 V40 L65 12 H85 L55 47 L85 88 H63 L40 55 V88 H20 Z")
    val wire = NeonAssets.svgPath("M30 18 C15 27 15 57 30 72 M30 18 C43 12 58 12 68 18")
    drawPath(casing, NeonAssets.casingPink)
    drawPath(casing, Color(0xFFFBCFE8), style = Stroke(2f, join = StrokeJoin.Round))
    drawPath(wire, Color(0xFF1F2937), style = Stroke(1.8f, cap = StrokeCap.Round))
    listOf(30f to 20f, 30f to 80f, 70f to 18f, 48f to 41f, 49f to 53f, 73f to 82f).forEach { (x, y) -> drawMetalCap(Offset(x, y)) }
    drawGlowLine(Offset(30f, 22f), Offset(30f, 78f), Color(0xFFFF4DA6), 6f, 2.5f, NeonAssets.glowPink)
    drawGlowLine(Offset(68f, 20f), Offset(50f, 39f), Color(0xFFFF4DA6), 6f, 2.5f, NeonAssets.glowPink)
    val kLeg = lerpKeyframes(cyclePhase(t, 2.3f, 0f), floatArrayOf(0f, 0.34f, 0.36f, 0.39f, 0.42f, 0.52f, 0.55f, 1f), floatArrayOf(1f, 1f, 0.12f, 0.95f, 0.1f, 0.15f, 1f, 1f))
    drawGlowPath(NeonAssets.svgPath("M51 54 Q63 63 72 80"), Color(0xFFFF4DA6), 6f, 2.5f, NeonAssets.glowPink, kLeg)
}

private fun DrawScope.drawNeonL(t: Float) {
    val casing = NeonAssets.svgPath("M24 14 H44 V68 H78 V86 H24 Z")
    val l = NeonAssets.svgPath("M34 21 V77 H71")
    drawPath(casing, NeonAssets.casingBlue)
    drawPath(casing, Color(0xFFBAE6FD), style = Stroke(2f, join = StrokeJoin.Round))
    drawPath(l, Color(0xFF1E1E26), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val offset = lerpKeyframes(cyclePhase(t, 2.2f, 0f), floatArrayOf(0f, 0.55f, 0.85f, 1f), floatArrayOf(140f, 0f, 0f, -140f))
    drawGlowPath(l, Color(0xFF22D3EE), 6.5f, 2.6f, NeonAssets.glowCyan, pathEffect = PathEffect.dashPathEffect(floatArrayOf(140f, 140f), offset))
}

private fun DrawScope.drawNeonM(t: Float) {
    val m = NeonAssets.svgPath("M14 78 L28 24 C29 19 35 19 36 24 L48 59 C49 62 51 62 52 59 L64 24 C65 19 71 19 72 24 L82 72 C83 78 88 80 91 76")
    drawPath(m, NeonAssets.casingPink, style = Stroke(16f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(m, Color(0xFF2B0818), style = Stroke(8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawMetalCap(Offset(14f, 78f), 3.4f); drawMetalCap(Offset(91f, 76f), 3.4f)
    val baseA = lerpKeyframes(cyclePhase(t, 2.6f, 0f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.72f, 1f))
    drawGlowPath(m, Color(0xFFFF2E93), 5.6f, 2.1f, NeonAssets.glowPink, baseA)
    val pulseOff = 240f - 480f * cyclePhase(t, 2.1f, 0f)
    drawPath(m, Color.White, style = Stroke(3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(70f, 170f), pulseOff)))
}

private fun DrawScope.drawNeonN(t: Float) {
    val n = NeonAssets.svgPath("M22 79 L34 22 C35 17 41 17 43 22 L59 77 C61 82 67 82 68 77 L80 21")
    drawPath(n, NeonAssets.casingViolet, style = Stroke(17f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(n, Color(0xFF180833), style = Stroke(8.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawMetalCap(Offset(22f, 79f)); drawMetalCap(Offset(80f, 21f))
    val baseA = lerpKeyframes(cyclePhase(t, 2.4f, 0f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.72f, 1f))
    drawGlowPath(n, Color(0xFFA855F7), 6f, 2.3f, NeonAssets.glowPurple, baseA)
    val surgeOff = 210f - 420f * cyclePhase(t, 1.95f, 0f)
    drawPath(n, Color(0xFFE9D5FF), style = Stroke(3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(65f, 145f), surgeOff)))
}

private fun DrawScope.drawNeonO(t: Float) {
    drawCircle(Color(0xFF0E7490), 28f, Offset(50f, 50f), style = Stroke(22f))
    drawCircle(Color(0xFF101827), 28f, Offset(50f, 50f), style = Stroke(10f))
    val bp = cyclePhase(t, 2.2f, 0f)
    val sc = lerpKeyframes(bp, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 1.05f, 1f))
    val a = lerpKeyframes(bp, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.65f, 1f))
    withTransform({ scale(sc, sc, Offset(50f, 50f)) }) {
        drawCircle(NeonAssets.glowCyan.copy(alpha = 0.25f * a), 28f, Offset(50f, 50f), style = Stroke(15f))
        drawCircle(Color(0xFF22D3EE).copy(alpha = a), 28f, Offset(50f, 50f), style = Stroke(7.5f))
        drawCircle(Color.White.copy(alpha = a), 28f, Offset(50f, 50f), style = Stroke(2.8f))
    }
    val rot = 360f * cyclePhase(t, 2.6f, 0f)
    withTransform({ rotate(rot, Offset(50f, 50f)) }) {
        drawGlowBulb(Offset(50f, 22f), 4f, Color.White, NeonAssets.glowCyan, 1f)
    }
}

private fun DrawScope.drawNeonP(t: Float) {
    val casing = NeonAssets.svgPath("M25 14 H56 C73 14 80 24 80 37 C80 50 72 60 56 60 H40 V86 H25 Z")
    val pPath = NeonAssets.svgPath("M33 80 V22 H56 C66 22 72 28 72 37 C72 46 66 52 56 52 H33")
    drawPath(casing, NeonAssets.casingGreen)
    drawPath(casing, Color(0xFFBBF7D0), style = Stroke(2f, join = StrokeJoin.Round))
    drawPath(pPath, Color(0xFF0B2214), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val a = lerpKeyframes(cyclePhase(t, 2.2f, 0f), floatArrayOf(0f, 0.2f, 0.22f, 0.24f, 0.6f, 0.62f, 0.64f, 1f), floatArrayOf(1f, 1f, 0.32f, 1f, 1f, 0.32f, 1f, 1f))
    drawGlowPath(pPath, Color(0xFF4ADE80), 6.2f, 2.5f, NeonAssets.glowGreen, a)
}

private fun DrawScope.drawNeonQ(t: Float) {
    val oval = NeonAssets.svgPath("M20 47 A28 31 0 1 0 76 47 A28 31 0 1 0 20 47 Z")
    drawPath(oval, NeonAssets.casingBlue, style = Stroke(18f))
    drawLine(Color(0xFF0369A1), Offset(57f, 62f), Offset(79f, 84f), 16f, StrokeCap.Round)
    drawPath(oval, Color(0xFF101827), style = Stroke(8.5f))
    val dash = PathEffect.dashPathEffect(floatArrayOf(80f, 105f), 185f * (1f - cyclePhase(t, 2.0f, 0f)))
    drawGlowPath(oval, Color(0xFF22D3EE), 6.5f, 2.4f, NeonAssets.glowCyan, pathEffect = dash)
    drawGlowLine(Offset(57f, 62f), Offset(79f, 84f), Color(0xFF38BDF8), 6.5f, 2.5f, NeonAssets.glowCyan)
}

private fun DrawScope.drawNeonR(t: Float) {
    val casing = NeonAssets.svgPath("M23 14 H56 C72 14 78 24 78 35 C78 45 72 52 63 55 L80 86 H62 L47 56 H38 V86 H23 Z")
    val rPath = NeonAssets.svgPath("M30 80 V20 H56 C66 20 71 27 71 35 C71 43 66 49 55 49 H30 M52 49 L70 80")
    drawPath(casing, NeonAssets.casingBlue)
    drawPath(casing, Color(0xFFBAE6FD), style = Stroke(2f, join = StrokeJoin.Round))
    drawPath(rPath, Color(0xFF101827), style = Stroke(8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val a = lerpKeyframes(cyclePhase(t, 2.3f, 0f), floatArrayOf(0f, 0.06f, 0.12f, 0.18f, 0.24f, 1f), floatArrayOf(1f, 0.32f, 1f, 0.32f, 1f, 1f))
    drawGlowPath(rPath, Color(0xFF22D3EE), 5.6f, 2.3f, NeonAssets.glowCyan, a)
}

private fun DrawScope.drawNeonS(t: Float) {
    val sBody = NeonAssets.svgPath("M23 73 C32 87 73 87 73 67 C73 45 20 43 27 28 C33 13 68 15 73 25")
    val sBorder = NeonAssets.svgPath("M23 73 C32 87 73 87 73 67 C73 45 20 43 27 28 C33 13 68 15 73 25 C65 11 26 9 19 26 C11 47 64 49 64 67 C64 78 36 79 30 68 Z")
    drawPath(sBody, Color(0xFF991B1B), style = Stroke(23f, cap = StrokeCap.Round))
    val p = cyclePhase(t, 5.0f, 0f)
    val fillT = lerpKeyframes(p, floatArrayOf(0f, 0.30f, 0.44f, 0.58f, 0.78f, 1f), floatArrayOf(0f, 0f, 1f, 1f, 0f, 0f))
    drawPath(sBody, lerpColor(Color(0xFFEF4444), Color(0xFF6B0F1A), fillT), style = Stroke(19f, cap = StrokeCap.Round))
    val bAlpha = lerpKeyframes(p, floatArrayOf(0f, 0.28f, 0.40f, 0.50f, 0.52f, 0.82f, 1f), floatArrayOf(1f, 1f, 0.18f, 0.18f, 1f, 1f, 1f))
    val bOff = lerpKeyframes(p, floatArrayOf(0f, 0.50f, 0.52f, 0.82f, 1f), floatArrayOf(0f, 0f, 320f, 0f, 0f))
    val dash = PathEffect.dashPathEffect(floatArrayOf(320f, 320f), bOff)
    drawGlowPath(sBorder, Color(0xFFF59E0B), 3.6f, 1.5f, NeonAssets.glowGold, bAlpha, Color(0xFFFEF08A), pathEffect = dash)
}

private fun DrawScope.drawNeonT(t: Float) {
    val casing = NeonAssets.svgPath("M13 14 H87 V35 H60 V88 H40 V35 H13 Z")
    drawPath(casing, NeonAssets.casingGreen)
    drawPath(casing, Color(0xFFECFCCB), style = Stroke(2f, join = StrokeJoin.Round))
    val bulbs = listOf(
        20f to 19f, 35f to 19f, 50f to 19f, 65f to 19f, 80f to 19f, 80f to 30f, 65f to 30f, 55f to 44f,
        55f to 58f, 55f to 72f, 50f to 83f, 45f to 72f, 45f to 58f, 45f to 44f, 35f to 30f, 20f to 30f
    )
    bulbs.forEachIndexed { idx, (x, y) ->
        val a = lerpKeyframes(cyclePhase(t, 1.2f, -idx * 0.08f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.22f, 1f))
        drawGlowBulb(Offset(x, y), 2f, Color(0xFFFEF08A), NeonAssets.glowGold, a)
    }
    val p = cyclePhase(t, 2.2f, 0f)
    val aTop = lerpKeyframes(p, floatArrayOf(0f, 0.4f, 0.55f, 0.8f, 1f), floatArrayOf(1f, 1f, 0.35f, 0.35f, 1f))
    val aStem = lerpKeyframes(p, floatArrayOf(0f, 0.35f, 0.5f, 0.88f, 1f), floatArrayOf(0.35f, 0.35f, 1f, 1f, 0.35f))
    drawGlowLine(Offset(23f, 24.5f), Offset(77f, 24.5f), Color(0xFFA3E635), 5.6f, 2.3f, NeonAssets.glowGreen, aTop)
    drawGlowLine(Offset(50f, 27f), Offset(50f, 78f), Color(0xFFA3E635), 5.6f, 2.3f, NeonAssets.glowGreen, aStem)
}

private fun DrawScope.drawNeonU(t: Float) {
    val casing = NeonAssets.svgPath("M17 17 H40 V57 C40 67 44 70 50 70 C56 70 60 67 60 57 V17 H83 V57 C83 78 69 90 50 90 C31 90 17 78 17 57 Z")
    val tube = NeonAssets.svgPath("M28.5 20 V57 C28.5 72 37.5 78 50 78 C62.5 78 71.5 72 71.5 57 V20")
    // Diamond cross-hatch u-mesh fill
    drawPath(casing, Color(0xFF6B21A8))
    runCatching {
        clipPath(casing) {
            withTransform({ rotate(45f, Offset(50f, 50f)) }) {
                var pos = -40f
                while (pos <= 140f) {
                    drawLine(Color(0xFFD8B4FE).copy(alpha = 0.72f), Offset(pos, -40f), Offset(pos, 140f), 1.3f)
                    drawLine(Color(0xFFD8B4FE).copy(alpha = 0.72f), Offset(-40f, pos), Offset(140f, pos), 1.3f)
                    pos += 10f
                }
            }
        }
    }
    drawPath(casing, Color(0xFFE9D5FF), style = Stroke(2.4f, join = StrokeJoin.Round))
    drawPath(tube, Color(0xFF2E0650), style = Stroke(9.5f, cap = StrokeCap.Round))
    val p = cyclePhase(t, 2.5f, 0f)
    val off = lerpKeyframes(p, floatArrayOf(0f, 0.52f, 0.78f, 0.92f, 1f), floatArrayOf(200f, 0f, 0f, 0f, 200f))
    val a = lerpKeyframes(p, floatArrayOf(0f, 0.52f, 0.78f, 0.92f, 1f), floatArrayOf(0.85f, 1f, 1f, 0.38f, 0.85f))
    drawGlowPath(tube, Color(0xFFFACC15), 7.2f, 2.8f, NeonAssets.glowGold, a, pathEffect = PathEffect.dashPathEffect(floatArrayOf(200f, 200f), off))
    drawOval(Color(0xFF4B5563), Offset(21.5f, 14.4f), Size(14f, 7.2f))
    drawOval(Color(0xFF111827), Offset(21.5f, 14.4f), Size(14f, 7.2f), style = Stroke(1.3f))
    drawOval(Color(0xFF4B5563), Offset(64.5f, 14.4f), Size(14f, 7.2f))
    drawOval(Color(0xFF111827), Offset(64.5f, 14.4f), Size(14f, 7.2f), style = Stroke(1.3f))
}

private fun DrawScope.drawNeonV(t: Float) {
    val outer = NeonAssets.svgPath("M18 17 L50 85 L82 17")
    val inner = NeonAssets.svgPath("M20 19 L50 82 L80 19")
    drawPath(outer, NeonAssets.casingRed, style = Stroke(20f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(inner, Color(0xFF220606), style = Stroke(9.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val a = lerpKeyframes(cyclePhase(t, 1.8f, 0f), floatArrayOf(0f, 0.38f, 0.72f, 1f), floatArrayOf(0.35f, 1f, 1f, 0.35f))
    drawGlowPath(inner, Color(0xFFFF5A1F), 6.8f, 2.6f, NeonAssets.glowRed, a)
}

private fun DrawScope.drawNeonW(t: Float) {
    val w = NeonAssets.svgPath("M15 27 C15 63 23 80 33 80 C42 80 48 63 50 47 C52 63 58 80 67 80 C77 80 85 63 85 27")
    drawPath(w, NeonAssets.casingPink, style = Stroke(18f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(w, Color(0xFF2B0818), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val dash = PathEffect.dashPathEffect(floatArrayOf(95f, 125f), 220f - 440f * cyclePhase(t, 2.2f, 0f))
    drawGlowPath(w, Color(0xFFF472B6), 7f, 2.6f, NeonAssets.glowPink, pathEffect = dash)
}

private fun DrawScope.drawNeonX(t: Float) {
    val casing = NeonAssets.svgPath("M15 14 H37 L50 33 L63 14 H85 L62 50 L85 86 H63 L50 67 L37 86 H15 L38 50 Z")
    drawPath(casing, NeonAssets.casingGold)
    drawPath(casing, Color(0xFFFEF08A), style = Stroke(2.2f, join = StrokeJoin.Round))
    val bulbs = listOf(26f to 22f, 38f to 37f, 50f to 50f, 62f to 63f, 74f to 78f, 74f to 22f, 62f to 37f, 38f to 63f, 26f to 78f)
    bulbs.forEachIndexed { idx, (x, y) ->
        val p = cyclePhase(t, 2.3f, -idx * 0.22f)
        val a = lerpKeyframes(p, floatArrayOf(0f, 0.72f, 0.82f, 0.92f, 1f), floatArrayOf(1f, 1f, 0.28f, 0.95f, 1f))
        val col = if (p in 0.77f..0.88f) Color(0xFFF59E0B) else if (p in 0.88f..0.96f) Color(0xFFFEF08A) else Color.White
        drawGlowBulb(Offset(x, y), 4.4f, col, NeonAssets.glowGold, a)
    }
}

private fun DrawScope.drawNeonY(t: Float) {
    val y = NeonAssets.svgPath("M20 17 L50 52 L80 17 M50 52 V85")
    drawPath(y, NeonAssets.casingBlue, style = Stroke(18f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(y, Color(0xFF101827), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val a = lerpKeyframes(cyclePhase(t, 2.0f, 0f), floatArrayOf(0f, 0.4f, 0.75f, 1f), floatArrayOf(0.38f, 1f, 1f, 0.38f))
    drawGlowPath(y, Color(0xFF22D3EE), 6.8f, 2.6f, NeonAssets.glowCyan, a)
}

private fun DrawScope.drawNeonZ(t: Float) {
    val z = NeonAssets.svgPath("M20 20 H80 L20 80 H80")
    val bolt = NeonAssets.svgPath("M23 20 H77 L23 80 H77")
    drawPath(z, NeonAssets.casingViolet, style = Stroke(19f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(z, Color(0xFF1E1E26), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    listOf(20f to 20f, 80f to 20f, 20f to 80f, 80f to 80f).forEach { (x, y) -> drawMetalCap(Offset(x, y)) }
    val a = lerpKeyframes(cyclePhase(t, 2.2f, 0f), floatArrayOf(0f, 0.58f, 0.64f, 0.76f, 0.8f, 0.85f, 1f), floatArrayOf(0.45f, 0.45f, 1f, 1f, 0.25f, 1f, 0.45f))
    drawGlowPath(bolt, Color(0xFFE879F9), 6.4f, 2.6f, NeonAssets.glowPurple, a)
}
