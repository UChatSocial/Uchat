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
    modifier: Modifier = Modifier,
    sharedStrokePaint: Paint? = null,
    sharedFillPaint: Paint? = null
) {
    val strokePaint = sharedStrokePaint ?: remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = BOLD_TYPEFACE
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
    }
    val fillPaint = sharedFillPaint ?: remember {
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
                    SpecialEmojiKind.NEON_LETTER -> drawBespokeNeonChar(def.displayGlyph, timeSec)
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

private val SPARK_PTS = floatArrayOf(0f, 0.5f, 1f)
private val SPARK_OPACITY = floatArrayOf(0.25f, 1f, 0.25f)
private val SPARK_SCALE = floatArrayOf(0.55f, 1.2f, 0.55f)
private val SPARK_ROT = floatArrayOf(0f, 45f, 0f)

private val SMOKE_PTS = floatArrayOf(0f, 0.18f, 0.45f, 0.50f, 0.68f, 0.95f, 1f)
private val SMOKE_ALPHA = floatArrayOf(0f, 0.55f, 0f, 0f, 0.55f, 0f, 0f)
private val FLAME_PTS = floatArrayOf(0f, 0.2f, 0.35f, 0.5f, 0.7f, 0.85f, 1f)
private val FLAME_ROT = floatArrayOf(18f, 4f, -6f, -18f, -4f, 8f, 18f)
private val FLAME_SX = floatArrayOf(0.94f, 1.06f, 0.96f, 0.94f, 1.08f, 0.96f, 0.94f)
private val FLAME_SY = floatArrayOf(1.08f, 0.96f, 1.12f, 1.08f, 0.95f, 1.1f, 1.08f)

private val FLASH_SCALE_PTS = floatArrayOf(0f, 0.45f, 0.52f, 0.62f, 1f)
private val FLASH_SCALE_VAL = floatArrayOf(1f, 1.04f, 1.09f, 1.02f, 1f)
private val FLASH_AURA_PTS = floatArrayOf(0f, 0.5f, 1f)
private val FLASH_AURA_VAL = floatArrayOf(0.35f, 0.85f, 0.35f)
private val FLASH_SWEEP_X_PTS = floatArrayOf(0f, 0.30f, 0.62f, 1f)
private val FLASH_SWEEP_X_VAL = floatArrayOf(-110f, -110f, 110f, 110f)
private val FLASH_SWEEP_A_PTS = floatArrayOf(0f, 0.30f, 0.42f, 0.62f, 1f)
private val FLASH_SWEEP_A_VAL = floatArrayOf(0f, 0f, 0.95f, 0f, 0f)
private val FLASH_STAR_PTS = floatArrayOf(0f, 0.36f, 0.50f, 0.58f, 0.72f, 1f)
private val FLASH_STAR_ALPHA = floatArrayOf(0f, 0f, 1f, 0.8f, 0f, 0f)
private val FLASH_STAR_SCALE = floatArrayOf(0.2f, 0.2f, 1.15f, 0.85f, 0.2f, 0.2f)
private val FLASH_STAR_ROT = floatArrayOf(0f, 0f, 45f, 75f, 0f, 0f)

private val CANDLE_PTS = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
private val CANDLE_ROT = floatArrayOf(-6f, 0f, 6f, 0f, -6f)
private val CANDLE_SX = floatArrayOf(1.02f, 0.98f, 1.02f, 0.98f, 1.02f)
private val CANDLE_SY = floatArrayOf(0.98f, 1.03f, 0.98f, 1.03f, 0.98f)
private val CANDLE_SH_X = floatArrayOf(-3f, 0f, 3f, 0f, -3f)
private val CANDLE_SH_A = floatArrayOf(0.22f, 0.16f, 0.22f, 0.16f, 0.22f)

internal fun DrawScope.drawSparkTwinkle(cx: Float, cy: Float, size: Float, color: Color, timeSec: Float, delaySec: Float) {
    val p = cyclePhase(timeSec, 1.6f, delaySec)
    val opacity = lerpKeyframes(p, SPARK_PTS, SPARK_OPACITY)
    val sc = lerpKeyframes(p, SPARK_PTS, SPARK_SCALE)
    val rot = lerpKeyframes(p, SPARK_PTS, SPARK_ROT)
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
    val smokeAlpha = lerpKeyframes(p, SMOKE_PTS, SMOKE_ALPHA)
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
    val rot = lerpKeyframes(p, FLAME_PTS, FLAME_ROT)
    val sx = lerpKeyframes(p, FLAME_PTS, FLAME_SX)
    val sy = lerpKeyframes(p, FLAME_PTS, FLAME_SY)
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
    val wrapScale = lerpKeyframes(p, FLASH_SCALE_PTS, FLASH_SCALE_VAL)
    val auraAlpha = lerpKeyframes(p, FLASH_AURA_PTS, FLASH_AURA_VAL)
    val sweepX = lerpKeyframes(p, FLASH_SWEEP_X_PTS, FLASH_SWEEP_X_VAL)
    val sweepAlpha = lerpKeyframes(p, FLASH_SWEEP_A_PTS, FLASH_SWEEP_A_VAL)
    val starAlpha = lerpKeyframes(p, FLASH_STAR_PTS, FLASH_STAR_ALPHA)
    val starScale = lerpKeyframes(p, FLASH_STAR_PTS, FLASH_STAR_SCALE)
    val starRot = lerpKeyframes(p, FLASH_STAR_PTS, FLASH_STAR_ROT)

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

private fun DrawScope.drawCandleNumber(
    def: SpecialEmojiDef,
    timeSec: Float,
    strokePaint: Paint,
    fillPaint: Paint
) {
    val pal = def.candlePalette ?: CandlePalette(Color(0xFF8E44AD), Color(0xFF6C3483), 50f, 20f, 68f)
    val delay = (def.phaseIndex % 8) * 0.18f
    val p = cyclePhase(timeSec, 2.4f, delay)
    val swayRot = lerpKeyframes(p, CANDLE_PTS, CANDLE_ROT)
    val swaySx = lerpKeyframes(p, CANDLE_PTS, CANDLE_SX)
    val swaySy = lerpKeyframes(p, CANDLE_PTS, CANDLE_SY)
    val shX = lerpKeyframes(p, CANDLE_PTS, CANDLE_SH_X)
    val shAlpha = lerpKeyframes(p, CANDLE_PTS, CANDLE_SH_A)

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
