package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

private val badgeTextPaint by lazy {
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        style = Paint.Style.FILL
    }
}

internal fun DrawScope.drawBirthdayIcon(id: String, timeSec: Float, phaseIndex: Int) {
    val delay = (phaseIndex % 8) * 0.2f
    when (id) {
        "bi_happy" -> drawIconHappyBadge(timeSec, delay)
        "bi_candles3" -> drawIconThreeCandles(timeSec, delay)
        "bi_cake" -> drawIconBirthdayCake(timeSec, delay)
        "bi_slice" -> drawIconCakeSlice(timeSec, delay)
        "bi_gift" -> drawIconGiftBox(timeSec, delay)
        "bi_heartgift" -> drawIconHeartGift(timeSec, delay)
        "bi_popper" -> drawIconPartyPopper(timeSec, delay)
        "bi_hat" -> drawIconPartyHat(timeSec, delay)
        "bi_crown" -> drawIconCrown(timeSec, delay)
        "bi_star" -> drawIconShootingStar(timeSec, delay)
        "bi_fireworks" -> drawIconFireworks(timeSec, delay)
        "bi_sparkler" -> drawIconSparkler(timeSec, delay)
        "bi_disco" -> drawIconDiscoBall(timeSec, delay)
        "bi_balloon" -> drawIconHeartBalloon(timeSec, delay)
        "bi_bear" -> drawIconTeddyBear(timeSec, delay)
        "bi_champagne" -> drawIconChampagne(timeSec, delay)
        "bi_money" -> drawIconMoneyBag(timeSec, delay)
        "bi_rainbow" -> drawIconRainbow(timeSec, delay)
        "bi_clover" -> drawIconClover(timeSec, delay)
        "bi_rose" -> drawIconRose(timeSec, delay)
        "bi_icecream" -> drawIconIceCream(timeSec, delay)
        "bi_wine" -> drawIconWineGlass(timeSec, delay)
        "bi_bag" -> drawIconGiftBag(timeSec, delay)
        "bi_pinata" -> drawIconPinata(timeSec, delay)
        "bi_milkshake" -> drawIconMilkshake(timeSec, delay)
        "bi_sparkheart" -> drawIconSparklingHeart(timeSec, delay)
        "bi_candies" -> drawIconCandies(timeSec, delay)
        "bi_cat" -> drawIconCatBag(timeSec, delay)
        "bi_puppy" -> drawIconPuppyBox(timeSec, delay)
        "bi_kiss" -> drawIconKiss(timeSec, delay)
        "bi_clap" -> drawIconClap(timeSec, delay)
        "bi_fingerheart" -> drawIconFingerHeart(timeSec, delay)
    }
}

private inline fun DrawScope.withSwayBody(timeSec: Float, delay: Float, block: DrawScope.() -> Unit) {
    val p = cyclePhase(timeSec, 2.4f, delay)
    val rot = lerpKeyframes(p, floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), floatArrayOf(-6f, 0f, 6f, 0f, -6f))
    val sx = lerpKeyframes(p, floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), floatArrayOf(1.02f, 0.98f, 1.02f, 0.98f, 1.02f))
    val sy = lerpKeyframes(p, floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), floatArrayOf(0.98f, 1.03f, 0.98f, 1.03f, 0.98f))
    withTransform({
        rotate(rot, Offset(50f, 88f))
        scale(sx, sy, Offset(50f, 88f))
    }) { block() }
}

private inline fun DrawScope.withBounce(timeSec: Float, delay: Float, block: DrawScope.() -> Unit) {
    val p = cyclePhase(timeSec, 2.2f, delay)
    val ty = lerpKeyframes(p, floatArrayOf(0f, 0.30f, 0.55f, 0.80f, 1f), floatArrayOf(0f, -6f, 0f, -4f, 0f))
    val sx = lerpKeyframes(p, floatArrayOf(0f, 0.30f, 0.55f, 0.80f, 1f), floatArrayOf(1.04f, 0.96f, 1.04f, 0.97f, 1.04f))
    val sy = lerpKeyframes(p, floatArrayOf(0f, 0.30f, 0.55f, 0.80f, 1f), floatArrayOf(0.96f, 1.05f, 0.96f, 1.03f, 0.96f))
    val rot = lerpKeyframes(p, floatArrayOf(0f, 0.30f, 0.55f, 0.80f, 1f), floatArrayOf(-3f, 2f, 3f, -2f, -3f))
    withTransform({
        translate(0f, ty)
        rotate(rot, Offset(50f, 85f))
        scale(sx, sy, Offset(50f, 85f))
    }) { block() }
}

private inline fun DrawScope.withFloat(timeSec: Float, delay: Float, block: DrawScope.() -> Unit) {
    val p = cyclePhase(timeSec, 2.6f, delay)
    val ty = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(2f, -6f, 2f))
    val rot = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(-5f, 5f, -5f))
    withTransform({
        translate(0f, ty)
        rotate(rot, Offset(50f, 55f))
    }) { block() }
}

private inline fun DrawScope.withSwing(timeSec: Float, delay: Float, block: DrawScope.() -> Unit) {
    val p = cyclePhase(timeSec, 2.4f, delay)
    val rot = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(-9f, 9f, -9f))
    withTransform({
        rotate(rot, Offset(50f, 14f))
    }) { block() }
}

private inline fun DrawScope.withPulse(timeSec: Float, delay: Float, block: DrawScope.() -> Unit) {
    val p = cyclePhase(timeSec, 2.0f, delay)
    val sc = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.95f, 1.08f, 0.95f))
    val rot = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(-3f, 3f, -3f))
    withTransform({
        rotate(rot, Offset(50f, 52f))
        scale(sc, sc, Offset(50f, 52f))
    }) { block() }
}

private fun DrawScope.heartPath(): Path = Path().apply {
    moveTo(50f, 84f)
    cubicTo(20f, 64f, 12f, 44f, 16f, 30f)
    cubicTo(20f, 16f, 36f, 14f, 50f, 28f)
    cubicTo(64f, 14f, 80f, 16f, 84f, 30f)
    cubicTo(88f, 44f, 80f, 64f, 50f, 84f)
    close()
}

private fun DrawScope.drawIconHappyBadge(timeSec: Float, delay: Float) {
    drawOval(Color(0xFF1A1A1A).copy(alpha = 0.16f), Offset(20f, 85f), Size(60f, 10f))
    withSwayBody(timeSec, delay) {
        drawCandleFlame(50f, 24f, 0.9f, timeSec, delay)
        drawRoundRect(Color(0xFFCFD8DC), Offset(12f, 32f), Size(76f, 50f), CornerRadius(22f, 22f))
        drawRoundRect(Color(0xFFE3F2FD), Offset(10f, 29f), Size(76f, 50f), CornerRadius(22f, 22f))
        drawRoundRect(Color(0xFF42A5F5), Offset(10f, 29f), Size(76f, 50f), CornerRadius(22f, 22f), style = Stroke(4f))
        val nc = drawContext.canvas.nativeCanvas
        badgeTextPaint.textSize = 15.5f
        badgeTextPaint.color = Color(0xFFFF1744).toArgb()
        nc.drawText("HAPPY", 48f, 51f, badgeTextPaint)
        badgeTextPaint.textSize = 16f
        badgeTextPaint.color = Color(0xFF2962FF).toArgb()
        nc.drawText("B-DAY", 48f, 69f, badgeTextPaint)
        drawCircle(Color(0xFFFFAB00), 2.6f, Offset(22f, 40f))
        drawCircle(Color(0xFF00C853), 2.6f, Offset(74f, 42f))
        drawCircle(Color(0xFFFF4081), 2.6f, Offset(72f, 68f))
    }
}

private fun DrawScope.drawIconThreeCandles(timeSec: Float, delay: Float) {
    drawOval(Color(0xFF1A1A1A).copy(alpha = 0.16f), Offset(20f, 86.5f), Size(60f, 9f))
    withSwayBody(timeSec, delay) {
        drawCandleFlame(26f, 29f, 0.78f, timeSec, delay)
        drawCandleFlame(50f, 22f, 0.85f, timeSec, delay)
        drawCandleFlame(74f, 29f, 0.78f, timeSec, delay)

        drawRoundRect(Color(0xFF29B6F6), Offset(19f, 34f), Size(14f, 52f), CornerRadius(5f, 5f))
        drawRoundRect(Color(0xFF0288D1), Offset(19f, 34f), Size(14f, 52f), CornerRadius(5f, 5f), style = Stroke(2.5f))
        drawLine(Color.White.copy(alpha = 0.7f), Offset(20f, 46f), Offset(32f, 42f), 3f)
        drawLine(Color.White.copy(alpha = 0.7f), Offset(20f, 58f), Offset(32f, 54f), 3f)
        drawLine(Color.White.copy(alpha = 0.7f), Offset(20f, 70f), Offset(32f, 66f), 3f)

        drawRoundRect(Color(0xFFFF4081), Offset(43f, 27f), Size(14f, 59f), CornerRadius(5f, 5f))
        drawRoundRect(Color(0xFFC2185B), Offset(43f, 27f), Size(14f, 59f), CornerRadius(5f, 5f), style = Stroke(2.5f))
        drawLine(Color(0xFFFFD54F), Offset(44f, 40f), Offset(56f, 36f), 3f)
        drawLine(Color(0xFFFFD54F), Offset(44f, 53f), Offset(56f, 49f), 3f)
        drawLine(Color(0xFFFFD54F), Offset(44f, 66f), Offset(56f, 62f), 3f)

        drawRoundRect(Color(0xFF66BB6A), Offset(67f, 34f), Size(14f, 52f), CornerRadius(5f, 5f))
        drawRoundRect(Color(0xFF2E7D32), Offset(67f, 34f), Size(14f, 52f), CornerRadius(5f, 5f), style = Stroke(2.5f))
        drawLine(Color.White.copy(alpha = 0.7f), Offset(68f, 46f), Offset(80f, 42f), 3f)
        drawLine(Color.White.copy(alpha = 0.7f), Offset(68f, 58f), Offset(80f, 54f), 3f)
        drawLine(Color.White.copy(alpha = 0.7f), Offset(68f, 70f), Offset(80f, 66f), 3f)
    }
}

private fun DrawScope.drawIconBirthdayCake(timeSec: Float, delay: Float) {
    drawOval(Color(0xFF1A1A1A).copy(alpha = 0.16f), Offset(16f, 86f), Size(68f, 10f))
    withBounce(timeSec, delay) {
        drawCandleFlame(36f, 22f, 0.65f, timeSec, delay)
        drawCandleFlame(50f, 19f, 0.72f, timeSec, delay)
        drawCandleFlame(64f, 22f, 0.65f, timeSec, delay)
        drawRoundRect(Color(0xFF42A5F5), Offset(34f, 24f), Size(4f, 14f), CornerRadius(2f, 2f))
        drawRoundRect(Color(0xFFFF5252), Offset(48f, 21f), Size(4f, 17f), CornerRadius(2f, 2f))
        drawRoundRect(Color(0xFF66BB6A), Offset(62f, 24f), Size(4f, 14f), CornerRadius(2f, 2f))
        // Plate
        drawOval(Color(0xFFECEFF1), Offset(12f, 76f), Size(76f, 16f))
        drawOval(Color(0xFFB0BEC5), Offset(12f, 76f), Size(76f, 16f), style = Stroke(2f))
        // Bottom tier
        drawRoundRect(Color(0xFFFFB3C6), Offset(18f, 56f), Size(64f, 27f), CornerRadius(8f, 8f))
        drawRoundRect(Color(0xFFEC407A), Offset(18f, 56f), Size(64f, 27f), CornerRadius(8f, 8f), style = Stroke(2.5f))
        val frosting1 = Path().apply {
            moveTo(18f, 62f)
            quadraticTo(26f, 70f, 34f, 62f)
            quadraticTo(42f, 70f, 50f, 62f)
            quadraticTo(58f, 70f, 66f, 62f)
            quadraticTo(74f, 70f, 82f, 62f)
            lineTo(82f, 56f); lineTo(18f, 56f); close()
        }
        drawPath(frosting1, Color(0xFFFFF5F8))
        // Top tier
        drawRoundRect(Color(0xFFFFD54F), Offset(27f, 36f), Size(46f, 22f), CornerRadius(7f, 7f))
        drawRoundRect(Color(0xFFFB8C00), Offset(27f, 36f), Size(46f, 22f), CornerRadius(7f, 7f), style = Stroke(2.5f))
        val frosting2 = Path().apply {
            moveTo(27f, 42f)
            quadraticTo(35f, 49f, 43f, 42f)
            quadraticTo(51f, 49f, 59f, 42f)
            quadraticTo(66f, 49f, 73f, 42f)
            lineTo(73f, 36f); lineTo(27f, 36f); close()
        }
        drawPath(frosting2, Color(0xFFFF80AB))
        drawCircle(Color(0xFFFF1744), 2.6f, Offset(34f, 72f))
        drawCircle(Color(0xFF2979FF), 2.6f, Offset(50f, 74f))
        drawCircle(Color(0xFF00C853), 2.6f, Offset(66f, 72f))
    }
}

private fun DrawScope.drawIconCakeSlice(timeSec: Float, delay: Float) {
    drawOval(Color(0xFF1A1A1A).copy(alpha = 0.16f), Offset(18f, 84f), Size(64f, 10f))
    withSwayBody(timeSec, delay) {
        drawCandleFlame(52f, 23f, 0.8f, timeSec, delay)
        drawRoundRect(Color(0xFFFF4081), Offset(49f, 26f), Size(6f, 18f), CornerRadius(3f, 3f))
        drawRoundRect(Color(0xFFC2185B), Offset(49f, 26f), Size(6f, 18f), CornerRadius(3f, 3f), style = Stroke(1.8f))
        drawOval(Color(0xFFECEFF1), Offset(14f, 76f), Size(72f, 14f))
        drawOval(Color(0xFFB0BEC5), Offset(14f, 76f), Size(72f, 14f), style = Stroke(2f))
        val body = Path().apply {
            moveTo(20f, 54f); lineTo(78f, 42f); lineTo(78f, 76f); lineTo(20f, 80f); close()
        }
        drawPath(body, Color(0xFFFFE082))
        drawPath(body, Color(0xFFF57C00), style = Stroke(2.5f, join = StrokeJoin.Round))
        val jam = Path().apply {
            moveTo(20f, 64f); lineTo(78f, 56f); lineTo(78f, 64f); lineTo(20f, 71f); close()
        }
        drawPath(jam, Color(0xFFFF5252))
        val top = Path().apply {
            moveTo(20f, 54f); lineTo(54f, 36f); lineTo(78f, 42f); lineTo(78f, 49f); lineTo(20f, 59f); close()
        }
        drawPath(top, Color.White)
        drawPath(top, Color(0xFFFF80AB), style = Stroke(2.5f, join = StrokeJoin.Round))
        drawCircle(Color(0xFFE53935), 6f, Offset(38f, 43f))
        drawCircle(Color(0xFFFFCDD2), 2f, Offset(36f, 41f))
    }
}

private fun DrawScope.drawIconGiftBox(timeSec: Float, delay: Float) {
    drawOval(Color(0xFF1A1A1A).copy(alpha = 0.16f), Offset(20f, 86f), Size(60f, 10f))
    withBounce(timeSec, delay) {
        drawRoundRect(Color(0xFFFF2E55), Offset(20f, 45f), Size(60f, 42f), CornerRadius(7f, 7f))
        drawRoundRect(Color(0xFFC6002B), Offset(20f, 45f), Size(60f, 42f), CornerRadius(7f, 7f), style = Stroke(2.8f))
        drawRect(Color(0xFFFFD600), Offset(44f, 45f), Size(12f, 42f))

        val lidP = cyclePhase(timeSec, 2.2f, delay)
        val lidTy = lerpKeyframes(lidP, floatArrayOf(0f, 0.35f, 0.55f, 0.75f, 1f), floatArrayOf(0f, -7f, -5f, 0f, 0f))
        val lidRot = lerpKeyframes(lidP, floatArrayOf(0f, 0.35f, 0.55f, 0.75f, 1f), floatArrayOf(0f, -7f, 5f, 0f, 0f))
        withTransform({
            translate(0f, lidTy)
            rotate(lidRot, Offset(50f, 44f))
        }) {
            drawRoundRect(Color(0xFFFF4769), Offset(15f, 34f), Size(70f, 15f), CornerRadius(5f, 5f))
            drawRoundRect(Color(0xFFC6002B), Offset(15f, 34f), Size(70f, 15f), CornerRadius(5f, 5f), style = Stroke(2.8f))
            drawRect(Color(0xFFFFD600), Offset(44f, 34f), Size(12f, 15f))
            val bowL = Path().apply {
                moveTo(50f, 34f); cubicTo(35f, 14f, 20f, 24f, 34f, 34f); close()
            }
            val bowR = Path().apply {
                moveTo(50f, 34f); cubicTo(65f, 14f, 80f, 24f, 66f, 34f); close()
            }
            drawPath(bowL, Color(0xFFFFD600))
            drawPath(bowL, Color(0xFFF57F17), style = Stroke(2.2f))
            drawPath(bowR, Color(0xFFFFD600))
            drawPath(bowR, Color(0xFFF57F17), style = Stroke(2.2f))
            drawCircle(Color(0xFFFFAB00), 5f, Offset(50f, 33f))
        }
    }
}

private fun DrawScope.drawIconHeartGift(timeSec: Float, delay: Float) {
    withPulse(timeSec, delay) {
        val h = heartPath()
        drawPath(h, Color(0xFFAB47BC))
        drawPath(h, Color(0xFF6A1B9A), style = Stroke(3f))
        drawRect(Color(0xFFFFD54F), Offset(44f, 26f), Size(12f, 56f))
        drawRect(Color(0xFFFFD54F), Offset(16f, 44f), Size(68f, 10f))
        val bowL = Path().apply { moveTo(50f, 48f); cubicTo(34f, 34f, 26f, 48f, 40f, 54f); close() }
        val bowR = Path().apply { moveTo(50f, 48f); cubicTo(66f, 34f, 74f, 48f, 60f, 54f); close() }
        drawPath(bowL, Color(0xFFFFCA28)); drawPath(bowL, Color(0xFFF57F17), style = Stroke(2f))
        drawPath(bowR, Color(0xFFFFCA28)); drawPath(bowR, Color(0xFFF57F17), style = Stroke(2f))
        drawCircle(Color(0xFFFF8F00), 5.5f, Offset(50f, 49f))
    }
}

private fun DrawScope.drawIconPartyPopper(timeSec: Float, delay: Float) {
    withBounce(timeSec, delay) {
        val cone = Path().apply { moveTo(18f, 82f); lineTo(42f, 36f); lineTo(64f, 58f); close() }
        drawPath(cone, Color(0xFFFFB300))
        drawPath(cone, Color(0xFFE65100), style = Stroke(2.8f, join = StrokeJoin.Round))
        drawLine(Color(0xFFFF2E63), Offset(27f, 66f), Offset(54f, 66f), 4.5f)
        drawLine(Color(0xFF2979FF), Offset(34f, 52f), Offset(56f, 52f), 4.5f)
        withTransform({ rotate(45f, Offset(53f, 47f)) }) {
            drawOval(Color(0xFFD84315), Offset(38f, 41f), Size(30f, 12f))
        }
        val cp = cyclePhase(timeSec, 2.1f, delay)
        val cTx = lerpKeyframes(cp, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0f, 4f, 0f))
        val cTy = lerpKeyframes(cp, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0f, -6f, 0f))
        val cSc = lerpKeyframes(cp, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.85f, 1.12f, 0.85f))
        withTransform({
            translate(cTx, cTy)
            scale(cSc, cSc, Offset(50f, 50f))
        }) {
            drawPath(Path().apply { moveTo(56f, 38f); quadraticTo(64f, 20f, 76f, 22f) }, Color(0xFFFF1744), style = Stroke(4f, cap = StrokeCap.Round))
            drawPath(Path().apply { moveTo(62f, 46f); quadraticTo(78f, 36f, 86f, 46f) }, Color(0xFF00C853), style = Stroke(4f, cap = StrokeCap.Round))
            drawPath(Path().apply { moveTo(46f, 32f); quadraticTo(42f, 16f, 54f, 12f) }, Color(0xFF2979FF), style = Stroke(4f, cap = StrokeCap.Round))
            drawCircle(Color(0xFFFFD600), 4f, Offset(72f, 14f))
            drawCircle(Color(0xFFAB47BC), 3.5f, Offset(84f, 30f))
            drawCircle(Color(0xFF00B0FF), 3.5f, Offset(64f, 60f))
        }
    }
}

private fun DrawScope.drawIconPartyHat(timeSec: Float, delay: Float) {
    drawOval(Color(0xFF1A1A1A).copy(alpha = 0.16f), Offset(22f, 85f), Size(56f, 10f))
    withSwayBody(timeSec, delay) {
        val hat = Path().apply { moveTo(50f, 18f); lineTo(20f, 84f); lineTo(80f, 84f); close() }
        drawPath(hat, Color(0xFFC6FF00))
        drawPath(hat, Color(0xFF76A000), style = Stroke(3f, join = StrokeJoin.Round))
        drawOval(Color(0xFFAEEA00), Offset(20f, 78f), Size(60f, 12f))
        drawOval(Color(0xFF76A000), Offset(20f, 78f), Size(60f, 12f), style = Stroke(2.5f))
        drawCircle(Color(0xFFFF4081), 4.5f, Offset(50f, 45f))
        drawCircle(Color(0xFF2979FF), 5f, Offset(38f, 66f))
        drawCircle(Color(0xFFFF9100), 5f, Offset(62f, 64f))
        drawCircle(Color(0xFFAA00FF), 4.5f, Offset(50f, 74f))
        drawCircle(Color(0xFFFFD600), 8f, Offset(50f, 15f))
        drawCircle(Color(0xFFFF8F00), 8f, Offset(50f, 15f), style = Stroke(2f))
    }
}

private fun DrawScope.drawIconCrown(timeSec: Float, delay: Float) {
    withBounce(timeSec, delay) {
        val crown = Path().apply {
            moveTo(14f, 74f); lineTo(10f, 34f); lineTo(34f, 52f); lineTo(50f, 24f)
            lineTo(66f, 52f); lineTo(90f, 34f); lineTo(86f, 74f); close()
        }
        drawPath(crown, Color(0xFFFFD600))
        drawPath(crown, Color(0xFFE65100), style = Stroke(3f, join = StrokeJoin.Round))
        drawRoundRect(Color(0xFFFFAB00), Offset(14f, 72f), Size(72f, 10f), CornerRadius(4f, 4f))
        drawRoundRect(Color(0xFFE65100), Offset(14f, 72f), Size(72f, 10f), CornerRadius(4f, 4f), style = Stroke(2.5f))
        drawCircle(Color(0xFFFFD600), 5f, Offset(10f, 32f)); drawCircle(Color(0xFFE65100), 5f, Offset(10f, 32f), style = Stroke(2f))
        drawCircle(Color(0xFFFFD600), 5.5f, Offset(50f, 22f)); drawCircle(Color(0xFFE65100), 5.5f, Offset(50f, 22f), style = Stroke(2f))
        drawCircle(Color(0xFFFFD600), 5f, Offset(90f, 32f)); drawCircle(Color(0xFFE65100), 5f, Offset(90f, 32f), style = Stroke(2f))
        drawCircle(Color(0xFFFF1744), 6f, Offset(50f, 58f))
        drawCircle(Color(0xFF2979FF), 4.5f, Offset(31f, 62f))
        drawCircle(Color(0xFF00C853), 4.5f, Offset(69f, 62f))
        drawSparkTwinkle(78f, 22f, 8f, Color(0xFFFFAB00), timeSec, delay)
    }
}

private fun DrawScope.drawIconShootingStar(timeSec: Float, delay: Float) {
    withFloat(timeSec, delay) {
        drawPath(Path().apply { moveTo(40f, 42f); quadraticTo(64f, 56f, 84f, 82f) }, Color(0xFFFF4081).copy(alpha = 0.85f), style = Stroke(14f, cap = StrokeCap.Round))
        drawPath(Path().apply { moveTo(44f, 46f); quadraticTo(64f, 58f, 80f, 80f) }, Color(0xFF40C4FF), style = Stroke(8f, cap = StrokeCap.Round))
        drawPath(Path().apply { moveTo(46f, 48f); quadraticTo(64f, 60f, 77f, 78f) }, Color(0xFFB388FF), style = Stroke(4f, cap = StrokeCap.Round))
        val star = Path().apply {
            moveTo(36f, 14f); lineTo(43f, 29f); lineTo(60f, 31f); lineTo(47f, 42f); lineTo(51f, 58f)
            lineTo(36f, 50f); lineTo(21f, 58f); lineTo(25f, 42f); lineTo(12f, 31f); lineTo(29f, 29f); close()
        }
        drawPath(star, Color(0xFFFFD600))
        drawPath(star, Color(0xFFFF8F00), style = Stroke(2.8f, join = StrokeJoin.Round))
        drawSparkTwinkle(24f, 76f, 8f, Color(0xFFFFAB00), timeSec, delay)
    }
}

private fun DrawScope.drawIconFireworks(timeSec: Float, delay: Float) {
    val fp = cyclePhase(timeSec, 2.0f, delay)
    val sc = lerpKeyframes(fp, floatArrayOf(0f, 0.45f, 1f), floatArrayOf(0.45f, 1.08f, 1.16f))
    val rot = lerpKeyframes(fp, floatArrayOf(0f, 0.45f, 1f), floatArrayOf(0f, 12f, 20f))
    val alpha = lerpKeyframes(fp, floatArrayOf(0f, 0.45f, 1f), floatArrayOf(0.2f, 1f, 0.15f))
    val rays = listOf(
        Triple(Offset(50f, 12f), Offset(50f, 10f), Color(0xFFFF1744)),
        Triple(Offset(77f, 23f), Offset(80f, 20f), Color(0xFFFFD600)),
        Triple(Offset(88f, 50f), Offset(90f, 50f), Color(0xFF00B0FF)),
        Triple(Offset(77f, 77f), Offset(80f, 80f), Color(0xFFAA00FF)),
        Triple(Offset(50f, 88f), Offset(50f, 90f), Color(0xFF00E676)),
        Triple(Offset(23f, 77f), Offset(20f, 80f), Color(0xFFFF9100)),
        Triple(Offset(12f, 50f), Offset(10f, 50f), Color(0xFFFF4081)),
        Triple(Offset(23f, 23f), Offset(20f, 20f), Color(0xFF2979FF))
    )
    withTransform({
        rotate(rot, Offset(50f, 50f))
        scale(sc, sc, Offset(50f, 50f))
    }) {
        rays.forEach { (endPt, dotPt, col) ->
            val c = col.copy(alpha = alpha)
            drawLine(c, Offset(50f, 50f), endPt, 4.5f, cap = StrokeCap.Round)
            drawCircle(c, 4f, dotPt)
        }
    }
    drawCircle(Color.White, 9f, Offset(50f, 50f))
    drawCircle(Color(0xFFFFAB00), 9f, Offset(50f, 50f), style = Stroke(3f))
}

private fun DrawScope.drawIconSparkler(timeSec: Float, delay: Float) {
    drawLine(Color(0xFF78909C), Offset(22f, 86f), Offset(54f, 46f), 4.5f, cap = StrokeCap.Round)
    val p = cyclePhase(timeSec, 1.6f, delay)
    val sc = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.8f, 1.18f, 0.8f))
    val rot = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0f, 36f, 0f))
    withTransform({
        rotate(rot, Offset(54f, 46f))
        scale(sc, sc, Offset(54f, 46f))
    }) {
        val star = Path().apply {
            moveTo(56f, 10f); lineTo(62f, 36f); lineTo(88f, 30f); lineTo(68f, 48f)
            lineTo(86f, 68f); lineTo(60f, 58f); lineTo(54f, 84f); lineTo(46f, 58f)
            lineTo(20f, 64f); lineTo(40f, 46f); lineTo(22f, 26f); lineTo(48f, 36f); close()
        }
        drawPath(star, Color(0xFFFFD600))
        drawPath(star, Color(0xFFFF6D00), style = Stroke(2.5f, join = StrokeJoin.Round))
        drawCircle(Color.White, 10f, Offset(54f, 46f))
    }
}

private fun DrawScope.drawIconDiscoBall(timeSec: Float, delay: Float) {
    drawLine(Color(0xFF90A4AE), Offset(50f, 4f), Offset(50f, 20f), 3f)
    withSwing(timeSec, delay) {
        drawCircle(Color(0xFFB39DDB), 34f, Offset(50f, 54f))
        drawCircle(Color(0xFF5E35B1), 34f, Offset(50f, 54f), style = Stroke(2.8f))
        drawOval(Color(0xFFEDE7F6), Offset(28f, 20f), Size(44f, 68f), style = Stroke(2f))
        drawOval(Color(0xFFEDE7F6), Offset(40f, 20f), Size(20f, 68f), style = Stroke(2f))
        drawLine(Color(0xFFEDE7F6), Offset(16f, 54f), Offset(84f, 54f), 2f)
        drawLine(Color(0xFFEDE7F6), Offset(20f, 38f), Offset(80f, 38f), 2f)
        drawLine(Color(0xFFEDE7F6), Offset(20f, 70f), Offset(80f, 70f), 2f)
        val gp = cyclePhase(timeSec, 2.4f, delay)
        val ga = lerpKeyframes(gp, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.3f, 1f, 0.3f))
        drawRoundRect(Color.White.copy(alpha = ga), Offset(34f, 40f), Size(9f, 12f), CornerRadius(1.5f, 1.5f))
        drawRoundRect(Color(0xFF80D8FF).copy(alpha = ga), Offset(55f, 56f), Size(9f, 12f), CornerRadius(1.5f, 1.5f))
        drawSparkTwinkle(22f, 28f, 8f, Color(0xFFFFD600), timeSec, delay)
        drawSparkTwinkle(80f, 80f, 8f, Color(0xFFFF4081), timeSec, delay + 0.5f)
    }
}

private fun DrawScope.drawIconHeartBalloon(timeSec: Float, delay: Float) {
    withFloat(timeSec, delay) {
        drawPath(Path().apply { moveTo(50f, 66f); quadraticTo(44f, 78f, 52f, 92f) }, Color(0xFF90A4AE), style = Stroke(2.5f, cap = StrokeCap.Round))
        drawPath(Path().apply { moveTo(46f, 66f); lineTo(54f, 66f); lineTo(50f, 60f); close() }, Color(0xFFEC407A))
        val hp = Path().apply {
            moveTo(50f, 62f)
            cubicTo(26f, 48f, 18f, 32f, 22f, 20f)
            cubicTo(26f, 9f, 40f, 9f, 50f, 21f)
            cubicTo(60f, 9f, 74f, 9f, 78f, 20f)
            cubicTo(82f, 32f, 74f, 48f, 50f, 62f)
            close()
        }
        drawPath(hp, Color(0xFFFF4081))
        drawPath(hp, Color(0xFFC2185B), style = Stroke(2.8f))
        withTransform({ rotate(-25f, Offset(34f, 24f)) }) {
            drawOval(Color.White.copy(alpha = 0.5f), Offset(29f, 16f), Size(10f, 16f))
        }
    }
}

private fun DrawScope.drawIconTeddyBear(timeSec: Float, delay: Float) {
    withSwayBody(timeSec, delay) {
        drawCircle(Color(0xFFC67C48), 11f, Offset(28f, 24f)); drawCircle(Color(0xFF7B431C), 11f, Offset(28f, 24f), style = Stroke(2.5f))
        drawCircle(Color(0xFFC67C48), 11f, Offset(72f, 24f)); drawCircle(Color(0xFF7B431C), 11f, Offset(72f, 24f), style = Stroke(2.5f))
        drawCircle(Color(0xFFF3C6A5), 5f, Offset(28f, 24f))
        drawCircle(Color(0xFFF3C6A5), 5f, Offset(72f, 24f))
        drawOval(Color(0xFFC67C48), Offset(28f, 48f), Size(44f, 40f)); drawOval(Color(0xFF7B431C), Offset(28f, 48f), Size(44f, 40f), style = Stroke(2.5f))
        drawOval(Color(0xFFF3C6A5), Offset(37f, 58f), Size(26f, 24f))
        withTransform({ rotate(20f, Offset(26f, 62f)) }) {
            drawOval(Color(0xFFC67C48), Offset(18f, 51f), Size(16f, 22f)); drawOval(Color(0xFF7B431C), Offset(18f, 51f), Size(16f, 22f), style = Stroke(2.2f))
        }
        withTransform({ rotate(-20f, Offset(74f, 62f)) }) {
            drawOval(Color(0xFFC67C48), Offset(66f, 51f), Size(16f, 22f)); drawOval(Color(0xFF7B431C), Offset(66f, 51f), Size(16f, 22f), style = Stroke(2.2f))
        }
        drawCircle(Color(0xFFC67C48), 9f, Offset(34f, 84f)); drawCircle(Color(0xFF7B431C), 9f, Offset(34f, 84f), style = Stroke(2.2f))
        drawCircle(Color(0xFFC67C48), 9f, Offset(66f, 84f)); drawCircle(Color(0xFF7B431C), 9f, Offset(66f, 84f), style = Stroke(2.2f))
        drawCircle(Color(0xFFD48952), 22f, Offset(50f, 40f)); drawCircle(Color(0xFF7B431C), 22f, Offset(50f, 40f), style = Stroke(2.5f))
        drawOval(Color(0xFFF7D5BC), Offset(40f, 38.5f), Size(20f, 15f))
        drawCircle(Color(0xFF212121), 3f, Offset(42f, 36f))
        drawCircle(Color(0xFF212121), 3f, Offset(58f, 36f))
        drawOval(Color(0xFF4E2A0E), Offset(46f, 40.2f), Size(8f, 5.6f))
        drawPath(Path().apply { moveTo(50f, 59f); lineTo(38f, 53f); lineTo(38f, 65f); close() }, Color(0xFFFF1744))
        drawPath(Path().apply { moveTo(50f, 59f); lineTo(62f, 53f); lineTo(62f, 65f); close() }, Color(0xFFFF1744))
        drawCircle(Color(0xFFB71C1C), 3.5f, Offset(50f, 59f))
    }
}

private fun DrawScope.drawIconChampagne(timeSec: Float, delay: Float) {
    withBounce(timeSec, delay) {
        withTransform({ rotate(-38f, Offset(50f, 56f)) }) {
            drawRoundRect(Color(0xFF2E7D32), Offset(38f, 38f), Size(24f, 48f), CornerRadius(8f, 8f))
            drawRoundRect(Color(0xFF1B5E20), Offset(38f, 38f), Size(24f, 48f), CornerRadius(8f, 8f), style = Stroke(2.5f))
            drawRoundRect(Color(0xFF388E3C), Offset(44f, 18f), Size(12f, 24f), CornerRadius(4f, 4f))
            drawRoundRect(Color(0xFF1B5E20), Offset(44f, 18f), Size(12f, 24f), CornerRadius(4f, 4f), style = Stroke(2.5f))
            drawRoundRect(Color(0xFFFFD600), Offset(44f, 16f), Size(12f, 10f), CornerRadius(2f, 2f))
            drawRoundRect(Color(0xFFFFF8E1), Offset(40f, 54f), Size(20f, 14f), CornerRadius(2f, 2f))
        }
        val cp = cyclePhase(timeSec, 2.1f, delay)
        val cTy = lerpKeyframes(cp, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0f, -6f, 0f))
        val cTx = lerpKeyframes(cp, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0f, 4f, 0f))
        withTransform({ translate(cTx, cTy) }) {
            drawCircle(Color(0xFFFFD54F), 5f, Offset(28f, 24f))
            drawCircle(Color(0xFFFFE082), 3.5f, Offset(18f, 34f))
            drawCircle(Color(0xFFFFAB00), 3.5f, Offset(38f, 14f))
        }
    }
}

private fun DrawScope.drawIconMoneyBag(timeSec: Float, delay: Float) {
    drawOval(Color(0xFF1A1A1A).copy(alpha = 0.16f), Offset(22f, 85f), Size(56f, 10f))
    withBounce(timeSec, delay) {
        val top = Path().apply { moveTo(36f, 28f); lineTo(44f, 16f); lineTo(50f, 22f); lineTo(56f, 16f); lineTo(64f, 28f); close() }
        drawPath(top, Color(0xFF66BB6A)); drawPath(top, Color(0xFF2E7D32), style = Stroke(2.5f))
        val bag = Path().apply {
            moveTo(36f, 30f)
            cubicTo(16f, 44f, 14f, 78f, 30f, 85f)
            lineTo(70f, 85f)
            cubicTo(86f, 78f, 84f, 44f, 64f, 30f)
            close()
        }
        drawPath(bag, Color(0xFF4CAF50)); drawPath(bag, Color(0xFF2E7D32), style = Stroke(2.8f))
        drawRoundRect(Color(0xFFFFD600), Offset(35f, 28f), Size(30f, 7f), CornerRadius(3.5f, 3.5f))
        drawRoundRect(Color(0xFFF57F17), Offset(35f, 28f), Size(30f, 7f), CornerRadius(3.5f, 3.5f), style = Stroke(2f))
        val nc = drawContext.canvas.nativeCanvas
        badgeTextPaint.textSize = 34f
        badgeTextPaint.color = Color(0xFFFFD600).toArgb()
        nc.drawText("$", 50f, 72f, badgeTextPaint)
    }
}

private fun DrawScope.drawIconRainbow(timeSec: Float, delay: Float) {
    withFloat(timeSec, delay) {
        drawArc(Color(0xFFFF1744), 180f, 180f, false, Offset(14f, 36f), Size(72f, 72f), style = Stroke(9f, cap = StrokeCap.Round))
        drawArc(Color(0xFFFFD600), 180f, 180f, false, Offset(22f, 44f), Size(56f, 56f), style = Stroke(8f, cap = StrokeCap.Round))
        drawArc(Color(0xFF00E676), 180f, 180f, false, Offset(29f, 51f), Size(42f, 42f), style = Stroke(7.5f, cap = StrokeCap.Round))
        drawArc(Color(0xFF2979FF), 180f, 180f, false, Offset(36f, 58f), Size(28f, 28f), style = Stroke(7f, cap = StrokeCap.Round))
        drawCircle(Color.White, 10f, Offset(20f, 74f)); drawCircle(Color(0xFFB0BEC5), 10f, Offset(20f, 74f), style = Stroke(2f))
        drawCircle(Color.White, 10f, Offset(80f, 74f)); drawCircle(Color(0xFFB0BEC5), 10f, Offset(80f, 74f), style = Stroke(2f))
    }
}

private fun DrawScope.drawIconClover(timeSec: Float, delay: Float) {
    withSwayBody(timeSec, delay) {
        drawPath(Path().apply { moveTo(50f, 54f); quadraticTo(52f, 74f, 42f, 88f) }, Color(0xFF2E7D32), style = Stroke(5f, cap = StrokeCap.Round))
        listOf(
            Triple(38f, 36f, Color(0xFF43A047)),
            Triple(62f, 36f, Color(0xFF66BB6A)),
            Triple(38f, 58f, Color(0xFF66BB6A)),
            Triple(62f, 58f, Color(0xFF43A047))
        ).forEach { (cx, cy, c) ->
            drawCircle(c, 15f, Offset(cx, cy))
            drawCircle(Color(0xFF1B5E20), 15f, Offset(cx, cy), style = Stroke(2.5f))
        }
        drawSparkTwinkle(78f, 24f, 8f, Color(0xFFFFD600), timeSec, delay)
    }
}

private fun DrawScope.drawIconRose(timeSec: Float, delay: Float) {
    withSwayBody(timeSec, delay) {
        drawLine(Color(0xFF2E7D32), Offset(50f, 52f), Offset(50f, 88f), 5f, cap = StrokeCap.Round)
        withTransform({ rotate(-30f, Offset(38f, 70f)) }) {
            drawOval(Color(0xFF4CAF50), Offset(27f, 64f), Size(22f, 12f)); drawOval(Color(0xFF1B5E20), Offset(27f, 64f), Size(22f, 12f), style = Stroke(2f))
        }
        withTransform({ rotate(30f, Offset(62f, 64f)) }) {
            drawOval(Color(0xFF4CAF50), Offset(51f, 58f), Size(22f, 12f)); drawOval(Color(0xFF1B5E20), Offset(51f, 58f), Size(22f, 12f), style = Stroke(2f))
        }
        drawCircle(Color(0xFFE53935), 20f, Offset(50f, 36f)); drawCircle(Color(0xFFB71C1C), 20f, Offset(50f, 36f), style = Stroke(2.5f))
        drawPath(
            Path().apply {
                moveTo(40f, 34f)
                cubicTo(40f, 24f, 60f, 24f, 60f, 36f)
                cubicTo(60f, 44f, 44f, 46f, 44f, 36f)
                cubicTo(44f, 31f, 53f, 31f, 53f, 36f)
            },
            Color(0xFFFF8A80),
            style = Stroke(3f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawIconIceCream(timeSec: Float, delay: Float) {
    withSwayBody(timeSec, delay) {
        val cone = Path().apply { moveTo(32f, 48f); lineTo(68f, 48f); lineTo(50f, 90f); close() }
        drawPath(cone, Color(0xFFFFB74D)); drawPath(cone, Color(0xFFE65100), style = Stroke(2.5f, join = StrokeJoin.Round))
        drawLine(Color(0xFFEF6C00), Offset(38f, 60f), Offset(62f, 60f), 2f)
        drawLine(Color(0xFFEF6C00), Offset(43f, 72f), Offset(57f, 72f), 2f)
        drawCircle(Color(0xFFFF80AB), 14f, Offset(39f, 40f)); drawCircle(Color(0xFFC2185B), 14f, Offset(39f, 40f), style = Stroke(2.2f))
        drawCircle(Color(0xFF80D8FF), 14f, Offset(61f, 40f)); drawCircle(Color(0xFF0288D1), 14f, Offset(61f, 40f), style = Stroke(2.2f))
        drawCircle(Color(0xFFFFF59D), 15f, Offset(50f, 27f)); drawCircle(Color(0xFFF9A825), 15f, Offset(50f, 27f), style = Stroke(2.2f))
        drawCircle(Color(0xFFFF1744), 5f, Offset(50f, 14f))
    }
}

private fun DrawScope.drawIconWineGlass(timeSec: Float, delay: Float) {
    withSwayBody(timeSec, delay) {
        val glass = Path().apply {
            moveTo(30f, 20f); lineTo(70f, 20f); lineTo(66f, 48f)
            cubicTo(64f, 60f, 36f, 60f, 34f, 48f); close()
        }
        drawPath(glass, Color(0xFFE1F5FE)); drawPath(glass, Color(0xFF90A4AE), style = Stroke(2.8f))
        val wine = Path().apply {
            moveTo(33f, 36f); lineTo(67f, 36f); lineTo(65f, 48f)
            cubicTo(63f, 58f, 37f, 58f, 35f, 48f); close()
        }
        drawPath(wine, Color(0xFFD81B60))
        drawLine(Color(0xFF90A4AE), Offset(50f, 58f), Offset(50f, 84f), 4f)
        drawOval(Color(0xFFCFD8DC), Offset(32f, 81.5f), Size(36f, 9f))
        drawOval(Color(0xFF90A4AE), Offset(32f, 81.5f), Size(36f, 9f), style = Stroke(2f))
    }
}

private fun DrawScope.drawIconGiftBag(timeSec: Float, delay: Float) {
    withSwing(timeSec, delay) {
        drawPath(Path().apply { moveTo(36f, 32f); cubicTo(36f, 14f, 64f, 14f, 64f, 32f) }, Color(0xFFFFAB00), style = Stroke(4.5f, cap = StrokeCap.Round))
        val bag = Path().apply { moveTo(22f, 30f); lineTo(78f, 30f); lineTo(82f, 86f); lineTo(18f, 86f); close() }
        drawPath(bag, Color(0xFFEC407A)); drawPath(bag, Color(0xFFAD1457), style = Stroke(2.8f, join = StrokeJoin.Round))
        drawCircle(Color(0xFFFFD54F), 4f, Offset(38f, 52f))
        drawCircle(Color(0xFF80D8FF), 4f, Offset(62f, 48f))
        drawCircle(Color.White, 5f, Offset(50f, 68f))
    }
}

private fun DrawScope.drawIconPinata(timeSec: Float, delay: Float) {
    drawLine(Color(0xFF90A4AE), Offset(50f, 4f), Offset(50f, 24f), 2.5f)
    withSwing(timeSec, delay) {
        drawRoundRect(Color(0xFF29B6F6), Offset(28f, 42f), Size(46f, 26f), CornerRadius(10f, 10f))
        drawRoundRect(Color(0xFF1565C0), Offset(28f, 42f), Size(46f, 26f), CornerRadius(10f, 10f), style = Stroke(2.5f))
        drawRect(Color(0xFFFFD600), Offset(30f, 50f), Size(42f, 7f))
        drawRect(Color(0xFFFF4081), Offset(30f, 58f), Size(42f, 6f))
        drawRoundRect(Color(0xFFAB47BC), Offset(24f, 26f), Size(18f, 24f), CornerRadius(8f, 8f))
        drawRoundRect(Color(0xFF6A1B9A), Offset(24f, 26f), Size(18f, 24f), CornerRadius(8f, 8f), style = Stroke(2.5f))
        drawRoundRect(Color(0xFF00E676), Offset(32f, 66f), Size(8f, 18f), CornerRadius(4f, 4f))
        drawRoundRect(Color(0xFFFF9100), Offset(58f, 66f), Size(8f, 18f), CornerRadius(4f, 4f))
        drawCircle(Color.White, 3f, Offset(31f, 34f))
        drawCircle(Color(0xFF212121), 1.5f, Offset(31f, 34f))
    }
}

private fun DrawScope.drawIconMilkshake(timeSec: Float, delay: Float) {
    withSwayBody(timeSec, delay) {
        drawLine(Color(0xFFFF4081), Offset(60f, 12f), Offset(52f, 40f), 4.5f, cap = StrokeCap.Round)
        val cup = Path().apply { moveTo(30f, 42f); lineTo(70f, 42f); lineTo(62f, 80f); lineTo(38f, 80f); close() }
        drawPath(cup, Color(0xFFCE93D8)); drawPath(cup, Color(0xFF7B1FA2), style = Stroke(2.8f, join = StrokeJoin.Round))
        drawOval(Color(0xFFCFD8DC), Offset(34f, 79f), Size(32f, 10f))
        drawOval(Color(0xFF78909C), Offset(34f, 79f), Size(32f, 10f), style = Stroke(2f))
        val cream = Path().apply { moveTo(28f, 42f); cubicTo(28f, 24f, 72f, 24f, 72f, 42f); close() }
        drawPath(cream, Color.White); drawPath(cream, Color(0xFFE0E0E0), style = Stroke(2f))
        drawCircle(Color(0xFFFF1744), 5.5f, Offset(48f, 22f))
    }
}

private fun DrawScope.drawIconSparklingHeart(timeSec: Float, delay: Float) {
    withPulse(timeSec, delay) {
        val h = heartPath()
        drawPath(h, Color(0xFFFF1744))
        drawPath(h, Color(0xFFB71C1C), style = Stroke(2.8f))
        withTransform({ rotate(-25f, Offset(32f, 32f)) }) {
            drawOval(Color.White.copy(alpha = 0.4f), Offset(26f, 22f), Size(12f, 20f))
        }
        drawSparkTwinkle(22f, 75f, 11f, Color(0xFFFFD600), timeSec, delay)
        drawSparkTwinkle(80f, 26f, 8f, Color(0xFFFFD600), timeSec, delay + 0.45f)
    }
}

private fun DrawScope.drawIconCandies(timeSec: Float, delay: Float) {
    withFloat(timeSec, delay) {
        drawLine(Color(0xFFB0BEC5), Offset(68f, 46f), Offset(68f, 86f), 4f, cap = StrokeCap.Round)
        drawCircle(Color(0xFFFF4081), 16f, Offset(68f, 36f)); drawCircle(Color(0xFFAD1457), 16f, Offset(68f, 36f), style = Stroke(2.5f))
        drawArc(Color.White, 180f, 180f, false, Offset(60f, 28f), Size(16f, 16f), style = Stroke(3.5f, cap = StrokeCap.Round))
        withTransform({ rotate(-35f, Offset(34f, 62f)) }) {
            drawPath(Path().apply { moveTo(10f, 54f); lineTo(22f, 62f); lineTo(10f, 70f); close() }, Color(0xFF00B0FF))
            drawPath(Path().apply { moveTo(58f, 54f); lineTo(46f, 62f); lineTo(58f, 70f); close() }, Color(0xFF00B0FF))
            drawOval(Color(0xFFFFD600), Offset(19f, 52f), Size(30f, 20f))
            drawOval(Color(0xFFF57F17), Offset(19f, 52f), Size(30f, 20f), style = Stroke(2.2f))
            drawLine(Color(0xFFFF1744), Offset(28f, 53f), Offset(28f, 71f), 3.5f)
            drawLine(Color(0xFF00C853), Offset(40f, 53f), Offset(40f, 71f), 3.5f)
        }
    }
}

private fun DrawScope.drawIconCatBag(timeSec: Float, delay: Float) {
    withBounce(timeSec, delay) {
        drawPath(Path().apply { moveTo(28f, 44f); lineTo(32f, 20f); lineTo(46f, 34f); close() }, Color(0xFF546E7A))
        drawPath(Path().apply { moveTo(72f, 44f); lineTo(68f, 20f); lineTo(54f, 34f); close() }, Color(0xFF546E7A))
        drawOval(Color(0xFF607D8B), Offset(28f, 28f), Size(44f, 36f)); drawOval(Color(0xFF263238), Offset(28f, 28f), Size(44f, 36f), style = Stroke(2.5f))
        drawCircle(Color(0xFFFFD600), 4f, Offset(42f, 42f)); drawCircle(Color(0xFF212121), 2f, Offset(42f, 42f))
        drawCircle(Color(0xFFFFD600), 4f, Offset(58f, 42f)); drawCircle(Color(0xFF212121), 2f, Offset(58f, 42f))
        drawPath(Path().apply { moveTo(47f, 48f); lineTo(53f, 48f); lineTo(50f, 51f); close() }, Color(0xFFFF80AB))
        drawRoundRect(Color(0xFF29B6F6), Offset(22f, 54f), Size(56f, 34f), CornerRadius(6f, 6f))
        drawRoundRect(Color(0xFF0277BD), Offset(22f, 54f), Size(56f, 34f), CornerRadius(6f, 6f), style = Stroke(2.8f))
        drawPath(Path().apply { moveTo(40f, 54f); cubicTo(40f, 66f, 60f, 66f, 60f, 54f) }, Color.White, style = Stroke(3.5f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawIconPuppyBox(timeSec: Float, delay: Float) {
    withBounce(timeSec, delay) {
        drawOval(Color(0xFF8D6E63), Offset(19f, 27f), Size(18f, 30f)); drawOval(Color(0xFF4E342E), Offset(19f, 27f), Size(18f, 30f), style = Stroke(2.5f))
        drawOval(Color(0xFF8D6E63), Offset(63f, 27f), Size(18f, 30f)); drawOval(Color(0xFF4E342E), Offset(63f, 27f), Size(18f, 30f), style = Stroke(2.5f))
        drawCircle(Color.White, 19f, Offset(50f, 40f)); drawCircle(Color(0xFF8D6E63), 19f, Offset(50f, 40f), style = Stroke(2.5f))
        drawCircle(Color(0xFF212121), 3f, Offset(42f, 36f))
        drawCircle(Color(0xFF212121), 3f, Offset(58f, 36f))
        drawOval(Color(0xFF3E2723), Offset(45.5f, 40f), Size(9f, 6f))
        drawPath(Path().apply { moveTo(46f, 49f); quadraticTo(50f, 54f, 54f, 49f) }, Color(0xFFFF4081), style = Stroke(3f, cap = StrokeCap.Round))
        drawRoundRect(Color(0xFF76FF03), Offset(22f, 56f), Size(56f, 32f), CornerRadius(6f, 6f))
        drawRoundRect(Color(0xFF33691E), Offset(22f, 56f), Size(56f, 32f), CornerRadius(6f, 6f), style = Stroke(2.8f))
        drawRect(Color(0xFFFF4081), Offset(45f, 56f), Size(10f, 32f))
    }
}

private fun DrawScope.drawIconKiss(timeSec: Float, delay: Float) {
    withPulse(timeSec, delay) {
        val lips = Path().apply {
            moveTo(18f, 52f)
            cubicTo(28f, 36f, 42f, 36f, 50f, 45f)
            cubicTo(58f, 36f, 72f, 36f, 82f, 52f)
            cubicTo(70f, 68f, 30f, 68f, 18f, 52f); close()
        }
        drawPath(lips, Color(0xFFFF1744)); drawPath(lips, Color(0xFFB71C1C), style = Stroke(2.5f))
        drawPath(Path().apply { moveTo(26f, 52f); quadraticTo(50f, 58f, 74f, 52f) }, Color.White, style = Stroke(3f, cap = StrokeCap.Round))
        drawSparkTwinkle(78f, 30f, 8f, Color(0xFFFFD600), timeSec, delay)
        drawSparkTwinkle(24f, 76f, 8f, Color(0xFFFFD600), timeSec, delay + 0.4f)
    }
}

private fun DrawScope.drawIconClap(timeSec: Float, delay: Float) {
    withBounce(timeSec, delay) {
        withTransform({ rotate(-18f, Offset(46f, 56f)) }) {
            drawRoundRect(Color(0xFFFFCA28), Offset(28f, 42f), Size(24f, 36f), CornerRadius(10f, 10f))
            drawRoundRect(Color(0xFFF57F17), Offset(28f, 42f), Size(24f, 36f), CornerRadius(10f, 10f), style = Stroke(2.5f))
            drawLine(Color(0xFFF57F17), Offset(34f, 42f), Offset(34f, 24f), 6f, cap = StrokeCap.Round)
            drawLine(Color(0xFFF57F17), Offset(42f, 40f), Offset(42f, 20f), 6f, cap = StrokeCap.Round)
            drawLine(Color(0xFFF57F17), Offset(50f, 42f), Offset(50f, 24f), 6f, cap = StrokeCap.Round)
        }
        withTransform({ rotate(14f, Offset(58f, 60f)) }) {
            drawRoundRect(Color(0xFFFFD54F), Offset(44f, 44f), Size(24f, 36f), CornerRadius(10f, 10f))
            drawRoundRect(Color(0xFFF57F17), Offset(44f, 44f), Size(24f, 36f), CornerRadius(10f, 10f), style = Stroke(2.5f))
            drawLine(Color(0xFFFFCA28), Offset(50f, 44f), Offset(50f, 26f), 6f, cap = StrokeCap.Round)
            drawLine(Color(0xFFFFCA28), Offset(58f, 42f), Offset(58f, 22f), 6f, cap = StrokeCap.Round)
            drawLine(Color(0xFFFFCA28), Offset(66f, 44f), Offset(66f, 26f), 6f, cap = StrokeCap.Round)
        }
        val cp = cyclePhase(timeSec, 2.1f, delay)
        val alpha = lerpKeyframes(cp, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.5f, 1f, 0.5f))
        drawLine(Color(0xFFFF1744).copy(alpha = alpha), Offset(20f, 20f), Offset(28f, 28f), 3.5f, cap = StrokeCap.Round)
        drawLine(Color(0xFF2979FF).copy(alpha = alpha), Offset(50f, 10f), Offset(50f, 18f), 3.5f, cap = StrokeCap.Round)
        drawLine(Color(0xFF00C853).copy(alpha = alpha), Offset(80f, 20f), Offset(72f, 28f), 3.5f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawIconFingerHeart(timeSec: Float, delay: Float) {
    withBounce(timeSec, delay) {
        val h = Path().apply {
            moveTo(50f, 38f)
            cubicTo(38f, 28f, 34f, 18f, 39f, 13f)
            cubicTo(43f, 9f, 48f, 12f, 50f, 17f)
            cubicTo(52f, 12f, 57f, 9f, 61f, 13f)
            cubicTo(66f, 18f, 62f, 28f, 50f, 38f); close()
        }
        val tp = cyclePhase(timeSec, 1.6f, delay)
        val sc = lerpKeyframes(tp, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.9f, 1.15f, 0.9f))
        withTransform({ scale(sc, sc, Offset(50f, 24f)) }) {
            drawPath(h, Color(0xFFFF4081)); drawPath(h, Color(0xFFC2185B), style = Stroke(2f))
        }
        drawRoundRect(Color(0xFFFFCA28), Offset(34f, 48f), Size(32f, 38f), CornerRadius(14f, 14f))
        drawRoundRect(Color(0xFFE65100), Offset(34f, 48f), Size(32f, 38f), CornerRadius(14f, 14f), style = Stroke(2.5f))
        drawLine(Color(0xFFFFCA28), Offset(42f, 54f), Offset(56f, 38f), 11f, cap = StrokeCap.Round)
        drawLine(Color(0xFFFFD54F), Offset(58f, 54f), Offset(46f, 38f), 11f, cap = StrokeCap.Round)
    }
}
