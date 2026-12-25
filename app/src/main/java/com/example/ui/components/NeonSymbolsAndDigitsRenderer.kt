package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

/**
 * Bespoke animated 3D Neon digits (0-9) and symbols (+ - × / = # & % @ ! ?) matching
 * pages 28-39 of the user-supplied Neon Alphabet & Numbers specification.
 */
internal fun DrawScope.drawBespokeNeonDigitOrSymbol(glyph: String, timeSec: Float) {
    when (glyph) {
        "0" -> drawNeon0(timeSec)
        "1" -> drawNeon1(timeSec)
        "2" -> drawNeon2(timeSec)
        "3" -> drawNeon3(timeSec)
        "4" -> drawNeon4(timeSec)
        "5" -> drawNeon5(timeSec)
        "6" -> drawNeon6(timeSec)
        "7" -> drawNeon7(timeSec)
        "8" -> drawNeon8(timeSec)
        "9" -> drawNeon9(timeSec)
        "+" -> drawNeonPlus(timeSec)
        "-" -> drawNeonMinus(timeSec)
        "×" -> drawNeonMultiply(timeSec)
        "/" -> drawNeonSlash(timeSec)
        "=" -> drawNeonEquals(timeSec)
        "#" -> drawNeonHash(timeSec)
        "&" -> drawNeonAmp(timeSec)
        "%" -> drawNeonPercent(timeSec)
        "@" -> drawNeonAt(timeSec)
        "!" -> drawNeonExclamation(timeSec)
        "?" -> drawNeonQuestion(timeSec)
    }
}

private fun DrawScope.drawNeon0(t: Float) {
    drawRoundRect(NeonAssets.casingRed, Offset(23f, 15f), Size(54f, 70f), CornerRadius(18f, 18f))
    drawRoundRect(Color(0xFFFED7AA), Offset(23f, 15f), Size(54f, 70f), CornerRadius(18f, 18f), style = Stroke(2f))
    drawRoundRect(Color.White, Offset(37f, 29f), Size(26f, 42f), CornerRadius(8f, 8f))
    val bars = listOf(
        Triple(30f..70f, 22f, 0.8f),
        Triple(28f..33f, 36f, 0.6f), Triple(67f..72f, 36f, 0.6f),
        Triple(28f..33f, 50f, 0.4f), Triple(67f..72f, 50f, 0.4f),
        Triple(28f..33f, 64f, 0.2f), Triple(67f..72f, 64f, 0.2f),
        Triple(30f..70f, 78f, 0.0f)
    )
    bars.forEach { (xr, y, delay) ->
        val a = lerpKeyframes(cyclePhase(t, 1.4f, -delay), floatArrayOf(0f, 0.28f, 0.55f, 1f), floatArrayOf(0.2f, 1f, 1f, 0.2f))
        drawGlowLine(Offset(xr.start, y), Offset(xr.endInclusive, y), Color.White, 4.6f, 0f, NeonAssets.glowRed, a)
    }
}

private fun DrawScope.drawNeon1(t: Float) {
    val casing = NeonAssets.svgPath("M30 32 L55 14 V85 H40 V38 L30 46 Z")
    val p = cyclePhase(t, 2.2f, 0f)
    val bodyA = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.86f, 1f, 0.86f))
    val tubeA = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.48f, 1f, 0.48f))
    drawPath(casing, NeonAssets.casingGreen, alpha = bodyA)
    drawPath(casing, Color(0xFFFEF08A).copy(alpha = bodyA), style = Stroke(2.4f, join = StrokeJoin.Round))
    listOf(32f to 37f, 51f to 20f, 51f to 80f).forEach { (x, y) -> drawMetalCap(Offset(x, y), 3.6f, Color(0xFF14532D)) }
    drawGlowPath(NeonAssets.svgPath("M32 37 L51 20 V80"), Color(0xFFFACC15), 6.5f, 2.6f, NeonAssets.glowGold, tubeA)
}

private fun DrawScope.drawNeon2(t: Float) {
    val outer = NeonAssets.svgPath("M24 32 C24 12 76 12 76 34 C76 52 27 64 24 82 H76")
    val inner = NeonAssets.svgPath("M25 32 C25 14 75 14 75 34 C75 52 27 64 25 82 H75")
    drawPath(outer, NeonAssets.casingViolet, style = Stroke(21f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(outer, Color(0xFF1E1038), style = Stroke(9.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val a = lerpKeyframes(cyclePhase(t, 3.0f, 0f), floatArrayOf(0f, 0.42f, 0.46f, 0.62f, 0.65f, 0.68f, 0.72f, 1f), floatArrayOf(1f, 1f, 0.12f, 0.12f, 0.95f, 0.2f, 1f, 1f))
    drawGlowPath(inner, Color(0xFF00F0FF), 6.6f, 2.6f, NeonAssets.glowCyan, a)
}

private fun DrawScope.drawNeon3(t: Float) {
    val casing = NeonAssets.svgPath("M25 19 H62 C73 19 73 48 48 48 C77 48 77 81 52 81 H25")
    drawPath(casing, NeonAssets.casingViolet, style = Stroke(23f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawGlowPath(casing, Color(0xFFFACC15), 4.2f, 0f, NeonAssets.glowGold)
    val bulbs = listOf(
        30f to 19f, 45f to 19f, 60f to 19f, 68f to 30f, 65f to 43f, 50f to 48f,
        66f to 55f, 71f to 68f, 62f to 80f, 45f to 81f, 30f to 81f
    )
    bulbs.forEachIndexed { idx, (x, y) ->
        val a = lerpKeyframes(cyclePhase(t, 1.5f, -idx * 0.12f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.22f, 1f))
        drawGlowBulb(Offset(x, y), 3.4f, Color(0xFFFDF4FF), NeonAssets.glowPurple, a)
    }
}

private fun DrawScope.drawNeon4(t: Float) {
    val path = NeonAssets.svgPath("M62 85 V17 L20 62 H77")
    drawPath(path, Color(0xFF0F766E), style = Stroke(19f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, Color(0xFF0B221C), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val a = lerpKeyframes(cyclePhase(t, 2.0f, 0f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.36f, 1f))
    drawGlowPath(path, Color(0xFF2DD4BF), 6.8f, 2.6f, NeonAssets.glowCyan, a)
}

private fun DrawScope.drawNeon5(t: Float) {
    val path = NeonAssets.svgPath("M72 19 H28 V45 H58 C75 45 75 81 55 81 H27")
    drawPath(path, Color(0xFF1E1B4B), style = Stroke(21f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val a = lerpKeyframes(cyclePhase(t, 1.8f, 0f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.28f, 1f))
    drawGlowPath(path, Color(0xFF38BDF8), 10f, 0f, NeonAssets.glowCyan, a)
    drawPath(path, Color(0xFFA78BFA).copy(alpha = a), style = Stroke(5.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, Color.White.copy(alpha = a), style = Stroke(2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawNeon6(t: Float) {
    val path = NeonAssets.svgPath("M67 20 C42 16 25 32 25 58 C25 76 36 85 51 85 C67 85 76 74 76 60 C76 47 66 39 51 39 C38 39 29 46 27 56")
    drawPath(path, NeonAssets.casing6, style = Stroke(20f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, Color(0xFF062820), style = Stroke(9.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCapMetalCircle(Offset(67f, 20f), 4f, Color(0xFF0F172A))
    drawCapMetalCircle(Offset(27f, 56f), 4f, Color(0xFF0F172A))
    val loopA = lerpKeyframes(cyclePhase(t, 1.8f, 0f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.55f, 1f, 0.55f))
    drawGlowPath(path, Color(0xFF10B981), 6.8f, 2.4f, NeonAssets.glowGreen, loopA, Color(0xFFD1FAE5))
    val dash = PathEffect.dashPathEffect(floatArrayOf(85f, 165f), 250f - 500f * cyclePhase(t, 2.1f, 0f))
    drawGlowPath(path, Color(0xFF22D3EE), 5.2f, 2.2f, NeonAssets.glowCyan, pathEffect = dash)
}

private fun DrawScope.drawNeon7(t: Float) {
    val path = NeonAssets.svgPath("M22 19 H77 L38 85")
    drawPath(path, NeonAssets.casingGreen, style = Stroke(19f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, Color(0xFF0B2214), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val dash = PathEffect.dashPathEffect(floatArrayOf(75f, 75f), 150f - 300f * cyclePhase(t, 1.8f, 0f))
    drawGlowPath(path, Color(0xFF4ADE80), 6.8f, 2.6f, NeonAssets.glowGreen, pathEffect = dash)
}

private fun DrawScope.drawNeon8(t: Float) {
    drawCircle(NeonAssets.casingPink, 17.5f, Offset(50f, 32f), style = Stroke(15f))
    drawCircle(NeonAssets.casingPink, 20f, Offset(50f, 67f), style = Stroke(15f))
    val bulbs = listOf(
        50f to 14.5f, 62.4f to 19.6f, 67.5f to 32f, 62.4f to 44.4f, 50f to 49.5f, 37.6f to 44.4f, 32.5f to 32f, 37.6f to 19.6f,
        64.1f to 52.9f, 70f to 67f, 64.1f to 81.1f, 50f to 87f, 35.9f to 81.1f, 30f to 67f, 35.9f to 52.9f, 50f to 47f
    )
    bulbs.forEachIndexed { idx, (x, y) ->
        val a = lerpKeyframes(cyclePhase(t, 1.3f, -idx * 0.08f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.22f, 1f))
        drawGlowBulb(Offset(x, y), 2.8f, Color(0xFFFFF1F2), NeonAssets.glowPink, a)
    }
}

private fun DrawScope.drawNeon9(t: Float) {
    val tail = NeonAssets.svgPath("M69.5 37 C69.5 62 60 82 35 85")
    drawCircle(NeonAssets.casingViolet, 21.5f, Offset(48f, 37f), style = Stroke(16f))
    drawPath(tail, NeonAssets.casingViolet, style = Stroke(16f, cap = StrokeCap.Round))
    drawCircle(Color(0xFF180833), 21.5f, Offset(48f, 37f), style = Stroke(8f))
    drawPath(tail, Color(0xFF180833), style = Stroke(8f, cap = StrokeCap.Round))
    val dash = PathEffect.dashPathEffect(floatArrayOf(95f, 105f), 200f - 400f * cyclePhase(t, 2.1f, 0f))
    drawCircle(Color(0xFFF472B6), 21.5f, Offset(48f, 37f), style = Stroke(6.4f, pathEffect = dash))
    drawCircle(Color.White, 21.5f, Offset(48f, 37f), style = Stroke(2.4f, pathEffect = dash))
    drawGlowPath(tail, Color(0xFFE879F9), 6.4f, 2.4f, NeonAssets.glowPink, pathEffect = dash)
}

private fun DrawScope.drawNeonPlus(t: Float) {
    val casing = NeonAssets.svgPath("M36 14 H64 V36 H86 V64 H64 V86 H36 V64 H14 V36 H36 Z")
    val tube = NeonAssets.svgPath("M43 21 H57 V43 H79 V57 H57 V79 H43 V57 H21 V43 H43 Z")
    drawPath(casing, NeonAssets.casingOrange)
    drawPath(casing, Color(0xFFFEF08A), style = Stroke(2.2f, join = StrokeJoin.Round))
    drawPath(tube, Color(0xFF451A03), style = Stroke(9f, join = StrokeJoin.Round))
    val p = cyclePhase(t, 2.4f, 0f)
    val off = lerpKeyframes(p, floatArrayOf(0f, 0.45f, 0.92f, 1f), floatArrayOf(260f, 0f, 0f, 260f))
    val a = lerpKeyframes(p, floatArrayOf(0f, 0.45f, 0.72f, 0.82f, 0.92f, 1f), floatArrayOf(0.9f, 1f, 1f, 0.14f, 0.14f, 0.9f))
    drawGlowPath(tube, Color(0xFFF59E0B), 6.4f, 2.5f, NeonAssets.glowGold, a, pathEffect = PathEffect.dashPathEffect(floatArrayOf(260f, 260f), off))
}

private fun DrawScope.drawNeonMinus(t: Float) {
    drawRoundRect(NeonAssets.casingViolet, Offset(10f, 34f), Size(80f, 32f), CornerRadius(16f, 16f))
    drawRoundRect(Color(0xFF60A5FA), Offset(10f, 34f), Size(80f, 32f), CornerRadius(16f, 16f), style = Stroke(2.2f))
    drawLine(Color(0xFF1E1B4B), Offset(20f, 50f), Offset(80f, 50f), 11f, StrokeCap.Round)
    drawCapMetalCircle(Offset(20f, 50f), 4.6f, Color(0xFF0F172A))
    drawCapMetalCircle(Offset(80f, 50f), 4.6f, Color(0xFF0F172A))
    val p = cyclePhase(t, 2.0f, 0f)
    val off = lerpKeyframes(p, floatArrayOf(0f, 0.28f, 0.75f, 0.86f, 1f), floatArrayOf(66f, 0f, 0f, 66f, 66f))
    val a = lerpKeyframes(p, floatArrayOf(0f, 0.28f, 0.75f, 0.86f, 1f), floatArrayOf(0.6f, 1f, 1f, 0.25f, 0.25f))
    drawGlowLine(Offset(22f, 50f), Offset(78f, 50f), Color(0xFF38BDF8), 7.4f, 3.2f, NeonAssets.glowCyan, a, pathEffect = PathEffect.dashPathEffect(floatArrayOf(66f, 66f), off))
}

private fun DrawScope.drawNeonMultiply(t: Float) {
    val casing = NeonAssets.svgPath("M22 14 L50 42 L78 14 L86 22 L58 50 L86 78 L78 86 L50 58 L22 86 L14 78 L42 50 L14 22 Z")
    val wire = NeonAssets.svgPath("M41 41 Q50 50 59 41 M41 59 Q50 50 59 59")
    drawPath(casing, NeonAssets.casingPink)
    drawPath(casing, Color(0xFFFBCFE8), style = Stroke(2f, join = StrokeJoin.Round))
    drawPath(wire, Color(0xFF310A1E), style = Stroke(1.5f))
    listOf(23f to 23f, 43f to 43f, 77f to 23f, 57f to 43f, 23f to 77f, 43f to 57f, 77f to 77f, 57f to 57f).forEach { (x, y) ->
        drawCapMetalCircle(Offset(x, y), 3.4f)
    }
    val a = lerpKeyframes(cyclePhase(t, 2.1f, 0f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.34f, 1f))
    listOf(
        Offset(24f, 24f) to Offset(42f, 42f), Offset(76f, 24f) to Offset(58f, 42f),
        Offset(24f, 76f) to Offset(42f, 58f), Offset(76f, 76f) to Offset(58f, 58f)
    ).forEach { (s, e) -> drawGlowLine(s, e, Color(0xFFEC4899), 6.4f, 2.6f, NeonAssets.glowPink, a) }
}

private fun DrawScope.drawNeonSlash(t: Float) {
    withTransform({ rotate(24f, Offset(50f, 50f)) }) {
        drawRoundRect(NeonAssets.casingLime, Offset(35f, 6f), Size(30f, 88f), CornerRadius(15f, 15f))
        drawRoundRect(Color(0xFFECFCCB), Offset(35f, 6f), Size(30f, 88f), CornerRadius(15f, 15f), style = Stroke(2.2f))
        drawLine(Color(0xFF1A2E05), Offset(40f, 36f), Offset(60f, 36f), 5f, StrokeCap.Round)
        drawLine(Color(0xFF1A2E05), Offset(40f, 64f), Offset(60f, 64f), 5f, StrokeCap.Round)
        drawMetalCap(Offset(50f, 18f), 3.4f, Color(0xFF1A2E05))
        drawMetalCap(Offset(50f, 82f), 3.4f, Color(0xFF1A2E05))
        val a = lerpKeyframes(cyclePhase(t, 2.3f, 0f), floatArrayOf(0f, 0.38f, 0.44f, 0.64f, 0.68f, 1f), floatArrayOf(1f, 1f, 0.14f, 0.14f, 1f, 1f))
        drawGlowLine(Offset(50f, 19f), Offset(50f, 81f), Color(0xFFFACC15), 6.8f, 2.8f, NeonAssets.glowGold, a)
    }
}

private fun DrawScope.drawNeonEquals(t: Float) {
    drawRoundRect(NeonAssets.casingGreen, Offset(10f, 24f), Size(80f, 52f), CornerRadius(10f, 10f))
    drawRoundRect(Color(0xFFBBF7D0), Offset(10f, 24f), Size(80f, 52f), CornerRadius(10f, 10f), style = Stroke(2.2f))
    drawRoundRect(Color(0xFF064E3B), Offset(16f, 30f), Size(68f, 40f), CornerRadius(6f, 6f))
    listOf(24f to 41f, 76f to 41f, 24f to 59f, 76f to 59f).forEach { (x, y) -> drawCapMetalCircle(Offset(x, y), 4f) }
    val a = lerpKeyframes(cyclePhase(t, 2.2f, 0f), floatArrayOf(0f, 0.5f, 1f), floatArrayOf(1f, 0.45f, 1f))
    drawGlowLine(Offset(25f, 41f), Offset(75f, 41f), Color(0xFF2DD4BF), 7f, 3f, NeonAssets.glowCyan, a)
    drawGlowLine(Offset(25f, 59f), Offset(75f, 59f), Color(0xFF2DD4BF), 7f, 3f, NeonAssets.glowCyan, a)
}

private fun DrawScope.drawNeonHash(t: Float) {
    val casing = NeonAssets.svgPath(
        "M38 14 H51 L46 34 H61 L66 14 H79 L74 34 H87 V47 H71 L67 61 H81 V74 H64 L59 88 H46 L51 74 H36 L31 88 H18 L23 74 H11 V61 H26 L30 47 H15 V34 H33 Z M43 47 L39 61 H54 L58 47 Z",
        evenOdd = true
    )
    drawPath(casing, NeonAssets.casingBlue)
    drawPath(casing, Color(0xFFBAE6FD), style = Stroke(1.8f, join = StrokeJoin.Round))
    val p = cyclePhase(t, 2.6f, 0f)
    val aA = lerpKeyframes(p, floatArrayOf(0f, 0.16f, 0.22f, 0.78f, 0.86f, 1f), floatArrayOf(0.14f, 0.14f, 1f, 1f, 0.14f, 0.14f))
    val aB = lerpKeyframes(p, floatArrayOf(0f, 0.40f, 0.46f, 0.78f, 0.86f, 1f), floatArrayOf(0.14f, 0.14f, 1f, 1f, 0.14f, 0.14f))
    drawGlowLine(Offset(43f, 18f), Offset(26f, 84f), Color(0xFF00D2FF), 6f, 2.4f, NeonAssets.glowCyan, aA)
    drawGlowLine(Offset(18f, 40.5f), Offset(82f, 40.5f), Color(0xFF00D2FF), 6f, 2.4f, NeonAssets.glowCyan, aA)
    drawGlowLine(Offset(72f, 18f), Offset(55f, 84f), Color(0xFF00D2FF), 6f, 2.4f, NeonAssets.glowCyan, aB)
    drawGlowLine(Offset(14f, 67.5f), Offset(78f, 67.5f), Color(0xFF00D2FF), 6f, 2.4f, NeonAssets.glowCyan, aB)
}

private fun DrawScope.drawNeonAmp(t: Float) {
    val path = NeonAssets.svgPath("M75 78 L36 37 C28 29 31 16 44 16 C56 16 61 25 56 35 C50 46 21 53 21 70 C21 82 34 86 48 82 C61 78 72 65 78 51")
    drawPath(path, NeonAssets.casingViolet, style = Stroke(20f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, Color(0xFF1E0838), style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawMetalCap(Offset(75f, 78f), 3.4f); drawMetalCap(Offset(78f, 51f), 3.4f)
    val a = lerpKeyframes(cyclePhase(t, 2.5f, 0f), floatArrayOf(0f, 0.36f, 0.44f, 0.64f, 0.72f, 1f), floatArrayOf(1f, 1f, 0.16f, 0.16f, 1f, 1f))
    drawGlowPath(path, Color(0xFFE879F9), 6.4f, 2.4f, NeonAssets.glowPink, a)
}

private fun DrawScope.drawNeonPercent(t: Float) {
    drawCircle(NeonAssets.casingBlue, 16f, Offset(29f, 29f), style = Stroke(14f))
    drawCircle(NeonAssets.casingBlue, 16f, Offset(71f, 71f), style = Stroke(14f))
    drawLine(NeonAssets.casingBlue, Offset(77f, 20f), Offset(23f, 80f), 15f, StrokeCap.Round)
    val a = lerpKeyframes(cyclePhase(t, 2.2f, 0f), floatArrayOf(0f, 0.42f, 0.50f, 0.66f, 0.70f, 1f), floatArrayOf(1f, 1f, 0.28f, 0.28f, 1f, 1f))
    drawCircle(NeonAssets.glowGold.copy(alpha = 0.32f * a), 15f, Offset(29f, 29f), style = Stroke(12f))
    drawCircle(Color(0xFFFACC15).copy(alpha = a), 15f, Offset(29f, 29f), style = Stroke(6f))
    drawCircle(Color.White.copy(alpha = a), 15f, Offset(29f, 29f), style = Stroke(2.2f))
    drawCircle(NeonAssets.glowGold.copy(alpha = 0.32f * a), 15f, Offset(71f, 71f), style = Stroke(12f))
    drawCircle(Color(0xFFFACC15).copy(alpha = a), 15f, Offset(71f, 71f), style = Stroke(6f))
    drawCircle(Color.White.copy(alpha = a), 15f, Offset(71f, 71f), style = Stroke(2.2f))
    drawGlowLine(Offset(77f, 20f), Offset(23f, 80f), Color(0xFFFACC15), 6.4f, 2.4f, NeonAssets.glowGold, a)
}

private fun DrawScope.drawNeonAt(t: Float) {
    drawCircle(NeonAssets.casingRed, 40f, Offset(50f, 50f))
    drawCircle(Color(0xFFFCA5A5), 40f, Offset(50f, 50f), style = Stroke(2.4f))
    drawCircle(Color(0xFF7F1D1D), 34f, Offset(50f, 50f), style = Stroke(2.5f))
    val at = NeonAssets.svgPath("M62 56 C58 64 46 66 40 59 C33 52 35 38 45 34 C54 30 63 36 63 47 C63 58 69 62 74 56 C79 49 77 27 56 22 C35 17 19 33 21 55 C23 75 44 83 63 75")
    drawPath(at, Color(0xFF450A0A), style = Stroke(8f, cap = StrokeCap.Round))
    val dash = PathEffect.dashPathEffect(floatArrayOf(215f, 95f), 310f - 620f * cyclePhase(t, 2.4f, 0f))
    drawGlowPath(at, Color(0xFFFF2D20), 5.6f, 2.3f, NeonAssets.glowRed, pathEffect = dash)
}

private fun DrawScope.drawNeonExclamation(t: Float) {
    val casing = NeonAssets.svgPath("M30 18 C30 11 70 11 70 18 L63 74 C61 88 39 88 37 74 Z")
    val stem = NeonAssets.svgPath("M41 24 H59 L55 56 C54 61 46 61 45 56 Z")
    drawPath(casing, NeonAssets.casingRed)
    drawPath(casing, Color(0xFFFCA5A5), style = Stroke(2.2f, join = StrokeJoin.Round))
    drawPath(stem, Color(0xFF450A0A), style = Stroke(8f, join = StrokeJoin.Round))
    drawCircle(Color(0xFF450A0A), 7.5f, Offset(50f, 74f), style = Stroke(7f))
    val p = cyclePhase(t, 2.6f, 0f)
    val aStem = lerpKeyframes(p, floatArrayOf(0f, 0.26f, 0.34f, 0.58f, 0.66f, 1f), floatArrayOf(1f, 1f, 0.18f, 0.18f, 1f, 1f))
    val aDot = lerpKeyframes(p, floatArrayOf(0f, 0.26f, 0.34f, 0.58f, 0.66f, 0.94f, 1f), floatArrayOf(1f, 1f, 1f, 1f, 0.18f, 0.18f, 1f))
    drawGlowPath(stem, Color(0xFFFF3B6B), 5.4f, 2.2f, NeonAssets.glowRed, aStem)
    drawCircle(NeonAssets.glowRed.copy(alpha = 0.30f * aDot), 7.5f, Offset(50f, 74f), style = Stroke(11f))
    drawCircle(Color(0xFFFF3B6B).copy(alpha = aDot), 7.5f, Offset(50f, 74f), style = Stroke(5.4f))
    drawCircle(Color.White.copy(alpha = aDot), 7.5f, Offset(50f, 74f), style = Stroke(2.2f))
}

private fun DrawScope.drawNeonQuestion(t: Float) {
    val casing = NeonAssets.svgPath("M18 36 C18 14 82 14 82 36 C82 52 67 57 67 66 C67 74 68 88 50 88 C32 88 33 74 33 66 C33 58 26 53 26 48 C19 45 18 41 18 36 Z")
    val hook = NeonAssets.svgPath("M31 37 C31 23 69 23 69 36 C69 47 50 48 50 61")
    val hookInner = NeonAssets.svgPath("M38 38 C38 30 61 30 61 37 C61 42 50 44 50 53")
    val p = cyclePhase(t, 2.25f, 0f)
    val cAlpha = lerpKeyframes(p, floatArrayOf(0f, 0.20f, 0.32f, 0.86f, 1f), floatArrayOf(0.55f, 0.55f, 1f, 1f, 0.55f))
    val dAlpha = lerpKeyframes(p, floatArrayOf(0f, 0.18f, 0.28f, 0.85f, 0.95f, 1f), floatArrayOf(0.16f, 0.16f, 1f, 1f, 0.16f, 0.16f))
    val hAlpha = lerpKeyframes(p, floatArrayOf(0f, 0.30f, 0.48f, 0.84f, 0.96f, 1f), floatArrayOf(0.15f, 0.15f, 1f, 1f, 0.15f, 0.15f))
    drawPath(casing, NeonAssets.casingViolet, alpha = cAlpha)
    drawPath(casing, Color(0xFFE879F9).copy(alpha = cAlpha), style = Stroke(2.4f, join = StrokeJoin.Round))
    drawPath(hook, Color(0xFF2E0650), style = Stroke(11f, cap = StrokeCap.Round))
    drawCircle(Color(0xFF2E0650), 7.5f, Offset(50f, 76f), style = Stroke(7f))
    drawCapMetalCircle(Offset(31f, 37f), 3.4f)
    drawCapMetalCircle(Offset(50f, 61f), 3.4f)
    drawGlowPath(hook, Color(0xFFF59E0B), 6.8f, 2.5f, NeonAssets.glowGold, hAlpha, Color(0xFFFEF08A))
    drawGlowPath(hookInner, Color(0xFFF472B6), 3.6f, 1.4f, NeonAssets.glowPink, hAlpha)
    drawCircle(NeonAssets.glowGold.copy(alpha = 0.30f * dAlpha), 6.8f, Offset(50f, 76f), style = Stroke(9.5f))
    drawCircle(Color(0xFFFACC15).copy(alpha = dAlpha), 6.8f, Offset(50f, 76f), style = Stroke(4.4f))
    drawCircle(Color.White.copy(alpha = dAlpha), 6.8f, Offset(50f, 76f), style = Stroke(1.8f))
}
