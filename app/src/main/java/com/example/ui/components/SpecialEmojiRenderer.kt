package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val SHARED_CLOCK_DURATION_MS = 62_400

@Composable
fun rememberSpecialEmojiClockState(): State<Float> {
    val transition = rememberInfiniteTransition(label = "uchat_special_emoji_clock")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 62.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SHARED_CLOCK_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "special_emoji_time_sec"
    )
}

@Composable
fun rememberSpecialEmojiClockSec(): Float {
    val t by rememberSpecialEmojiClockState()
    return t
}

internal fun cyclePhase(timeSec: Float, periodSec: Float, delaySec: Float): Float {
    val raw = (timeSec + delaySec) % periodSec
    return (if (raw < 0f) raw + periodSec else raw) / periodSec
}

internal fun lerpKeyframes(p: Float, points: FloatArray, values: FloatArray): Float {
    if (p <= points[0]) return values[0]
    val last = points.lastIndex
    if (p >= points[last]) return values[last]
    for (i in 0 until last) {
        val p0 = points[i]
        val p1 = points[i + 1]
        if (p in p0..p1) {
            val f = if (p1 - p0 == 0f) 0f else (p - p0) / (p1 - p0)
            // smooth ease-in-out
            val eased = f * f * (3f - 2f * f)
            return values[i] + (values[i + 1] - values[i]) * eased
        }
    }
    return values[last]
}

private val CANDLE_DOT_COORDS = listOf(
    28f to 36f, 40f to 34f, 54f to 35f, 66f to 38f,
    34f to 48f, 48f to 47f, 62f to 49f, 30f to 60f,
    44f to 58f, 58f to 61f, 70f to 59f, 36f to 72f,
    50f to 73f, 64f to 71f, 42f to 80f, 56f to 81f
)

private val BOLD_TYPEFACE: Typeface by lazy {
    Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
}

@Composable
fun SpecialAnimatedEmoji(
    def: SpecialEmojiDef,
    size: Dp = 34.dp,
    sharedTimeSec: Float? = null,
    modifier: Modifier = Modifier
) {
    if (sharedTimeSec != null) {
        SpecialAnimatedEmoji(
            def = def,
            timeSecProvider = { sharedTimeSec },
            size = size,
            modifier = modifier
        )
    } else {
        val clockState = rememberSpecialEmojiClockState()
        SpecialAnimatedEmoji(
            def = def,
            timeSecProvider = { clockState.value },
            size = size,
            modifier = modifier
        )
    }
}

/**
 * Draw-phase-only animated emoji renderer: reads [timeSecProvider] strictly inside `Canvas`
 * so enclosing grids, pickers, and chat bubbles perform ZERO recompositions per animation frame.
 */
@Composable
fun SpecialAnimatedEmoji(
    def: SpecialEmojiDef,
    timeSecProvider: () -> Float,
    size: Dp = 34.dp,
    modifier: Modifier = Modifier
) {
    val strokePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = BOLD_TYPEFACE
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
    }
    val fillPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = BOLD_TYPEFACE
            style = Paint.Style.FILL
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val timeSec = timeSecProvider()
        val unit = minOf(this.size.width, this.size.height) / 100f
        if (!unit.isFinite() || unit <= 0f) return@Canvas
        runCatching {
            withTransform({
                scale(unit, unit, pivot = Offset.Zero)
            }) {
                when (def.kind) {
                    SpecialEmojiKind.FLASH_LETTER -> drawFlashLetter(def, timeSec, strokePaint, fillPaint)
                    SpecialEmojiKind.NEON_LETTER -> drawNeonLetter(def, timeSec, strokePaint, fillPaint)
                    SpecialEmojiKind.CANDLE_NUMBER -> drawCandleNumber(def, timeSec, strokePaint, fillPaint)
                    SpecialEmojiKind.BIRTHDAY_ICON -> drawBirthdayIcon(def.id, timeSec, def.phaseIndex)
                }
            }
        }.onFailure { err ->
            Log.e("SpecialEmoji", "Draw error for ${def.id}: ${err.message}", err)
        }
    }
}

private fun DrawScope.drawStar4(cx: Float, cy: Float, outer: Float, inner: Float, fill: Color, stroke: Color? = null, strokeW: Float = 1.2f) {
    val p = Path().apply {
        moveTo(cx, cy - outer)
        lineTo(cx + inner, cy - inner)
        lineTo(cx + outer, cy)
        lineTo(cx + inner, cy + inner)
        lineTo(cx, cy + outer)
        lineTo(cx - inner, cy + inner)
        lineTo(cx - outer, cy)
        lineTo(cx - inner, cy - inner)
        close()
    }
    drawPath(p, color = fill)
    if (stroke != null) {
        drawPath(p, color = stroke, style = Stroke(width = strokeW))
    }
}

internal fun DrawScope.drawSparkTwinkle(cx: Float, cy: Float, size: Float, color: Color, timeSec: Float, delaySec: Float) {
    val p = cyclePhase(timeSec, 1.6f, delaySec)
    val opacity = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.25f, 1f, 0.25f))
    val sc = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.55f, 1.2f, 0.55f))
    val rot = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0f, 45f, 0f))
    withTransform({
        translate(cx, cy)
        rotate(rot, Offset.Zero)
        scale(sc, sc, Offset.Zero)
    }) {
        drawStar4(0f, 0f, size, size * 0.25f, color.copy(alpha = (color.alpha * opacity).coerceIn(0f, 1f)))
    }
}

internal fun DrawScope.drawCandleFlame(fx: Float, fy: Float, scaleFactor: Float, timeSec: Float, delaySec: Float) {
    val p = cyclePhase(timeSec, 2.4f, delaySec)
    // Smoke wisp
    val smokeAlpha = lerpKeyframes(p, floatArrayOf(0f, 0.18f, 0.45f, 0.50f, 0.68f, 0.95f, 1f), floatArrayOf(0f, 0.55f, 0f, 0f, 0.55f, 0f, 0f))
    if (smokeAlpha > 0.02f) {
        val smokePath = Path().apply {
            moveTo(fx - 2f, fy - 6f)
            quadraticTo(fx - 16f, fy - 12f, fx - 24f, fy - 3f)
        }
        drawPath(
            path = smokePath,
            color = Color(0xFFB0B7C3).copy(alpha = smokeAlpha),
            style = Stroke(width = 2.2f, cap = StrokeCap.Round)
        )
    }
    // Wick
    drawLine(
        color = Color(0xFF3E2723),
        start = Offset(fx, fy + 4f),
        end = Offset(fx, fy - 2f),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round
    )
    // Flickering flame
    val rot = lerpKeyframes(
        p,
        floatArrayOf(0f, 0.2f, 0.35f, 0.5f, 0.7f, 0.85f, 1f),
        floatArrayOf(18f, 4f, -6f, -18f, -4f, 8f, 18f)
    )
    val sx = lerpKeyframes(
        p,
        floatArrayOf(0f, 0.2f, 0.35f, 0.5f, 0.7f, 0.85f, 1f),
        floatArrayOf(0.94f, 1.06f, 0.96f, 0.94f, 1.08f, 0.96f, 0.94f)
    )
    val sy = lerpKeyframes(
        p,
        floatArrayOf(0f, 0.2f, 0.35f, 0.5f, 0.7f, 0.85f, 1f),
        floatArrayOf(1.08f, 0.96f, 1.12f, 1.08f, 0.95f, 1.1f, 1.08f)
    )
    withTransform({
        translate(fx, fy)
        rotate(rot, Offset.Zero)
        scale(sx * scaleFactor, sy * scaleFactor, Offset.Zero)
    }) {
        drawOval(
            color = Color(0xFFFFB300).copy(alpha = 0.28f),
            topLeft = Offset(-9f, -21f),
            size = Size(18f, 24f)
        )
        val outerFlame = Path().apply {
            moveTo(0f, 0f)
            cubicTo(-7f, -1f, -8f, -9f, -2f, -17f)
            cubicTo(-0.5f, -19.5f, 0.5f, -19.5f, 2f, -17f)
            cubicTo(8f, -9f, 7f, -1f, 0f, 0f)
            close()
        }
        drawPath(outerFlame, Color(0xFFFF7000))
        val innerFlame = Path().apply {
            moveTo(0f, -1f)
            cubicTo(-4.5f, -2f, -5f, -8f, -1f, -14f)
            cubicTo(-0.5f, -15.5f, 0.5f, -15.5f, 1.2f, -14f)
            cubicTo(5f, -8f, 4.5f, -2f, 0f, -1f)
            close()
        }
        drawPath(innerFlame, Color(0xFFFFD600))
        drawOval(
            color = Color(0xFFFFFDE7),
            topLeft = Offset(-2f, -8.8f),
            size = Size(4f, 7.6f)
        )
    }
}

private fun DrawScope.drawFlashLetter(
    def: SpecialEmojiDef,
    timeSec: Float,
    strokePaint: Paint,
    fillPaint: Paint
) {
    val delay = (def.phaseIndex % 10) * 0.16f
    val p = cyclePhase(timeSec, 2.6f, delay)
    val wrapScale = lerpKeyframes(p, floatArrayOf(0f, 0.45f, 0.52f, 0.62f, 1f), floatArrayOf(1f, 1.04f, 1.09f, 1.02f, 1f))
    val auraAlpha = lerpKeyframes(p, floatArrayOf(0f, 0.5f, 1f), floatArrayOf(0.35f, 0.85f, 0.35f))
    val sweepX = lerpKeyframes(p, floatArrayOf(0f, 0.30f, 0.62f, 1f), floatArrayOf(-110f, -110f, 110f, 110f))
    val sweepAlpha = lerpKeyframes(p, floatArrayOf(0f, 0.30f, 0.42f, 0.62f, 1f), floatArrayOf(0f, 0f, 0.95f, 0f, 0f))
    val starAlpha = lerpKeyframes(p, floatArrayOf(0f, 0.36f, 0.50f, 0.58f, 0.72f, 1f), floatArrayOf(0f, 0f, 1f, 0.8f, 0f, 0f))
    val starScale = lerpKeyframes(p, floatArrayOf(0f, 0.36f, 0.50f, 0.58f, 0.72f, 1f), floatArrayOf(0.2f, 0.2f, 1.15f, 0.85f, 0.2f, 0.2f))
    val starRot = lerpKeyframes(p, floatArrayOf(0f, 0.36f, 0.50f, 0.58f, 0.72f, 1f), floatArrayOf(0f, 0f, 45f, 75f, 0f, 0f))

    val fs = if (def.displayGlyph.length > 1) 56f else 72f
    val tx = 50f
    val ty = 75f
    val ch = def.displayGlyph

    strokePaint.textSize = fs
    fillPaint.textSize = fs

    withTransform({
        scale(wrapScale, wrapScale, Offset(50f, 55f))
    }) {
        val nc = drawContext.canvas.nativeCanvas

        // Electric blue outer halo
        strokePaint.strokeWidth = 19f
        strokePaint.color = Color(0xFF00B4FF).copy(alpha = 0.28f * auraAlpha + 0.14f).toArgb()
        nc.drawText(ch, tx, ty, strokePaint)

        strokePaint.strokeWidth = 11f
        strokePaint.color = Color(0xFF0084FF).copy(alpha = 0.62f).toArgb()
        nc.drawText(ch, tx, ty, strokePaint)

        strokePaint.strokeWidth = 4.5f
        strokePaint.color = Color(0xFF006BE6).toArgb()
        nc.drawText(ch, tx, ty, strokePaint)

        // Crisp pure white letter face
        fillPaint.color = Color.White.toArgb()
        nc.drawText(ch, tx, ty, fillPaint)

        // Animated diagonal flash sweep clipped cleanly to letter glyph path using Compose clipPath
        if (sweepAlpha > 0.05f && ch.isNotEmpty()) {
            runCatching {
                val androidPath = android.graphics.Path()
                fillPaint.getTextPath(ch, 0, ch.length, tx, ty, androidPath)
                if (!androidPath.isEmpty) {
                    val sheenAlpha = (0.88f * sweepAlpha).coerceIn(0f, 1f)
                    clipPath(androidPath.asComposePath()) {
                        val sheenBrush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0f),
                                Color.White.copy(alpha = sheenAlpha),
                                Color(0xFFCCF4FF).copy(alpha = sheenAlpha),
                                Color.White.copy(alpha = 0f)
                            ),
                            start = Offset(sweepX, 0f),
                            end = Offset(sweepX + 44f, 100f)
                        )
                        drawRect(brush = sheenBrush, topLeft = Offset(0f, 0f), size = Size(100f, 100f))
                    }
                }
            }
        }

        // Corner flash star glint
        if (starAlpha > 0.05f) {
            withTransform({
                translate(76f, 22f)
                rotate(starRot, Offset.Zero)
                scale(starScale, starScale, Offset.Zero)
            }) {
                drawStar4(
                    cx = 0f,
                    cy = 0f,
                    outer = 12f,
                    inner = 2.8f,
                    fill = Color.White.copy(alpha = starAlpha),
                    stroke = Color(0xFF00AAFF).copy(alpha = starAlpha),
                    strokeW = 1.4f
                )
            }
        }
    }
}

private fun DrawScope.drawNeonLetter(
    def: SpecialEmojiDef,
    timeSec: Float,
    strokePaint: Paint,
    fillPaint: Paint
) {
    val palette = def.neonPalette ?: NeonColorPalette(Color(0xFFFF1744), Color(0xFFFF5252), Color(0xFFFFCDD2))
    val delay = (def.phaseIndex % 10) * 0.19f
    val p = cyclePhase(timeSec, 3.1f, delay)
    val wrapScale = lerpKeyframes(
        p,
        floatArrayOf(0f, 0.44f, 0.48f, 0.51f, 0.55f, 0.64f, 1f),
        floatArrayOf(1f, 1.03f, 1.08f, 1.02f, 1.07f, 1f, 1f)
    )
    val wrapRot = lerpKeyframes(
        p,
        floatArrayOf(0f, 0.44f, 0.48f, 0.51f, 0.55f, 0.64f, 1f),
        floatArrayOf(0f, -1.5f, 1.5f, 0f, -1f, 0f, 0f)
    )
    val coreAlpha = lerpKeyframes(
        p,
        floatArrayOf(0f, 0.44f, 0.48f, 0.51f, 0.55f, 0.62f, 1f),
        floatArrayOf(0.88f, 0.88f, 1f, 0.45f, 1f, 0.88f, 0.88f)
    )
    val glintAlpha = lerpKeyframes(p, floatArrayOf(0f, 0.36f, 0.50f, 0.58f, 0.72f, 1f), floatArrayOf(0f, 0f, 1f, 0.8f, 0f, 0f))
    val glintScale = lerpKeyframes(p, floatArrayOf(0f, 0.36f, 0.50f, 0.58f, 0.72f, 1f), floatArrayOf(0.2f, 0.2f, 1.1f, 0.85f, 0.2f, 0.2f))
    val glintRot = lerpKeyframes(p, floatArrayOf(0f, 0.36f, 0.50f, 0.58f, 0.72f, 1f), floatArrayOf(0f, 0f, 45f, 75f, 0f, 0f))

    val ch = def.displayGlyph
    val fs = if (ch == "@" || ch == "%") 64f else 72f
    strokePaint.textSize = fs
    fillPaint.textSize = fs

    withTransform({
        rotate(wrapRot, Offset(50f, 55f))
        scale(wrapScale, wrapScale, Offset(50f, 55f))
    }) {
        val nc = drawContext.canvas.nativeCanvas
        val tx = 50f
        val ty = 75f

        // Outer neon glow
        strokePaint.strokeWidth = 18f
        strokePaint.color = palette.outer.copy(alpha = 0.28f).toArgb()
        nc.drawText(ch, tx, ty, strokePaint)

        // Saturated glass tube
        strokePaint.strokeWidth = 10f
        strokePaint.color = palette.outer.toArgb()
        nc.drawText(ch, tx, ty, strokePaint)
        fillPaint.color = palette.mid.toArgb()
        nc.drawText(ch, tx, ty, fillPaint)

        // Mid glowing gas
        strokePaint.strokeWidth = 4f
        strokePaint.color = palette.mid.toArgb()
        nc.drawText(ch, tx, ty, strokePaint)
        fillPaint.color = palette.light.toArgb()
        nc.drawText(ch, tx, ty, fillPaint)

        // Hot white filament core
        strokePaint.strokeWidth = 2.4f
        strokePaint.color = Color.White.copy(alpha = coreAlpha).toArgb()
        nc.drawText(ch, tx, ty, strokePaint)

        if (def.phaseIndex % 3 == 0) {
            drawCircle(Color.White.copy(alpha = 0.9f), radius = 2.2f, center = Offset(32f, 30f))
            drawCircle(Color.White.copy(alpha = 0.9f), radius = 2.2f, center = Offset(68f, 68f))
        }

        if (glintAlpha > 0.05f) {
            withTransform({
                translate(78f, 22f)
                rotate(glintRot, Offset.Zero)
                scale(glintScale, glintScale, Offset.Zero)
            }) {
                drawStar4(0f, 0f, 9f, 2f, Color.White.copy(alpha = glintAlpha), palette.outer.copy(alpha = glintAlpha), 1.2f)
            }
        }
    }
}

private fun DrawScope.drawCandleNumber(
    def: SpecialEmojiDef,
    timeSec: Float,
    strokePaint: Paint,
    fillPaint: Paint
) {
    val pal = def.candlePalette ?: CandlePalette(Color(0xFF8E44AD), Color(0xFF6C3483), 50f, 20f, 68f)
    val delay = (def.phaseIndex % 8) * 0.18f
    val p = cyclePhase(timeSec, 2.4f, delay)
    val swayRot = lerpKeyframes(p, floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), floatArrayOf(-6f, 0f, 6f, 0f, -6f))
    val swaySx = lerpKeyframes(p, floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), floatArrayOf(1.02f, 0.98f, 1.02f, 0.98f, 1.02f))
    val swaySy = lerpKeyframes(p, floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), floatArrayOf(0.98f, 1.03f, 0.98f, 1.03f, 0.98f))
    val shX = lerpKeyframes(p, floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), floatArrayOf(-3f, 0f, 3f, 0f, -3f))
    val shAlpha = lerpKeyframes(p, floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), floatArrayOf(0.22f, 0.16f, 0.22f, 0.16f, 0.22f))

    // Soft ground shadow
    drawOval(
        color = Color(0xFF1A1A1A).copy(alpha = shAlpha),
        topLeft = Offset(24f + shX, 86f),
        size = Size(52f, 10f)
    )

    val label = def.displayGlyph
    strokePaint.textSize = pal.fontSize
    fillPaint.textSize = pal.fontSize

    withTransform({
        rotate(swayRot, Offset(50f, 88f))
        scale(swaySx, swaySy, Offset(50f, 88f))
    }) {
        drawCandleFlame(pal.flameX, pal.flameY, 1f, timeSec, delay)

        val nc = drawContext.canvas.nativeCanvas
        // 3D extruded wax depth
        strokePaint.strokeWidth = 11f
        strokePaint.color = pal.side.toArgb()
        nc.drawText(label, 53f, 85f, strokePaint)
        fillPaint.color = pal.side.toArgb()
        nc.drawText(label, 53f, 85f, fillPaint)

        strokePaint.strokeWidth = 9.5f
        strokePaint.color = Color(0xFFD9DDE6).toArgb()
        nc.drawText(label, 51f, 83.5f, strokePaint)
        fillPaint.color = Color(0xFFE6E9EF).toArgb()
        nc.drawText(label, 51f, 83.5f, fillPaint)

        // Colored frosting rim
        strokePaint.strokeWidth = 8.5f
        strokePaint.color = pal.rim.toArgb()
        nc.drawText(label, 48f, 82f, strokePaint)

        // White wax front face
        fillPaint.color = Color.White.toArgb()
        nc.drawText(label, 48f, 82f, fillPaint)

        // Sprinkles clipped inside the front number face using Compose clipPath
        if (label.isNotEmpty()) {
            runCatching {
                val maskPath = android.graphics.Path()
                fillPaint.getTextPath(label, 0, label.length, 48f, 82f, maskPath)
                if (!maskPath.isEmpty) {
                    clipPath(maskPath.asComposePath()) {
                        CANDLE_DOT_COORDS.forEachIndexed { i, (cx, cy) ->
                            val col = SpecialEmojiCatalog.DOT_COLORS[(i + def.phaseIndex * 2) % SpecialEmojiCatalog.DOT_COLORS.size]
                            drawCircle(color = col, radius = 3.1f, center = Offset(cx, cy))
                        }
                        drawRect(color = Color.White.copy(alpha = 0.28f), topLeft = Offset(16f, 24f), size = Size(68f, 14f))
                    }
                }
            }
        }
    }
}
