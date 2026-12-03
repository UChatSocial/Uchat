package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class TurtleStickerVariant {
    PANIC,
    HAPPY,
    LOVE,
    RAGE,
    CRY,
    ROFL,
    BOSS,
    SHOCK,
    SLEEP
}

private val InkColor = Color(0xFF0F172A)
private val TongueColor = Color(0xFFF87171)
private val HighlightGreen = Color(0xFFA7F3D0)
private val HighlightRage = Color(0xFFFECACA)

private fun parseSvgPath(d: String): Path = PathParser().parsePathString(d).toPath()

private object TurtleSvgPaths {
    // Shared Standard Body (T2..T8)
    val stdBackShell = parseSvgPath("M35 102 C32 128, 54 139, 80 139 C106 139, 128 128, 125 102 C122 80, 104 68, 80 68 C56 68, 38 80, 35 102 Z")
    val stdBellyCurve = parseSvgPath("M41 99 Q80 96 119 99")
    val stdHead = parseSvgPath("M44 48 C43 26, 60 17, 80 17 C100 17, 117 26, 116 48 C121 53, 120 63, 111 68 C99 74, 61 74, 49 68 C40 63, 39 53, 44 48 Z")
    val stdHeadHighlight = parseSvgPath("M57 25 A28 16 0 0 1 88 22")

    // T1 Panic (exact reference pose)
    val panicBackShell = parseSvgPath("M32 104 C28 134, 54 146, 84 146 C114 146, 136 130, 130 100 C126 78, 108 66, 80 66 C52 66, 36 78, 32 104 Z")
    val panicTorso = parseSvgPath("M30 94 C26 122, 50 136, 82 136 C114 136, 136 120, 132 92 C128 70, 106 62, 80 62 C54 62, 34 70, 30 94 Z")
    val panicBellyCurve = parseSvgPath("M39 95 Q81 91 123 95")
    val panicHead = parseSvgPath("M40 46 C38 24, 56 15, 76 15 C96 15, 111 23, 112 37 C118 42, 120 53, 112 61 C102 70, 52 70, 42 61 C36 55, 37 49, 40 46 Z")
    val panicHeadHighlight = parseSvgPath("M52 23 A28 16 0 0 1 82 20")
    val panicEyeL = parseSvgPath("M48 39 C47 28, 63 25, 66 35 C67 39, 63 42, 55 43 C50 43, 48 41, 48 39 Z")
    val panicEyeR = parseSvgPath("M72 34 C72 24, 88 23, 91 33 C92 38, 87 40, 79 40 C74 40, 72 37, 72 34 Z")
    val panicMouth = parseSvgPath("M55 51 C55 44, 68 47, 75 46 C83 45, 93 42, 95 50 C97 58, 86 64, 74 64 C62 64, 55 58, 55 51 Z")
    val panicTongue = parseSvgPath("M64 62 Q76 55 88 60 Q82 64 74 64 Q67 64 64 62 Z")
    val panicSweat = parseSvgPath("M32 46 C27 54, 23 60, 25 65 C27 68, 33 67, 34 63 C35 58, 33 52, 32 46 Z")
    val panicPawL = parseSvgPath("M36 92 C35 76, 48 67, 63 69 L61 74 L67 78 L62 82 L68 87 C58 93, 44 96, 36 92 Z")
    val panicPawR = parseSvgPath("M125 91 C126 75, 112 66, 96 68 L99 73 L93 77 L98 81 L92 86 C102 92, 117 95, 125 91 Z")
    val panicRearFootL = parseSvgPath("M40 112 C40 101, 49 97, 54 104 C57 107, 61 101, 66 105 C71 110, 68 124, 57 127 C46 129, 40 121, 40 112 Z")
    val panicRearFootR = parseSvgPath("M122 111 C122 100, 113 96, 108 103 C105 106, 101 100, 96 104 C91 109, 94 123, 105 126 C116 128, 122 120, 122 111 Z")

    // T2 Happy
    val happyTail = parseSvgPath("M123 116 L134 119 L121 125")
    val happyPawL = parseSvgPath("M44 92 C28 84, 21 67, 30 57 L34 62 L39 56 L42 62 L48 58 C52 69, 49 84, 44 92 Z")
    val happyPawR = parseSvgPath("M116 92 C132 84, 139 67, 130 57 L126 62 L121 56 L118 62 L112 58 C108 69, 111 84, 116 92 Z")
    val happyEyeL = parseSvgPath("M56 42 Q64 31 72 42")
    val happyEyeR = parseSvgPath("M88 42 Q96 31 104 42")
    val happyMouth = parseSvgPath("M59 50 Q80 48 101 50 Q99 67 80 67 Q61 67 59 50 Z")
    val happyTongue = parseSvgPath("M68 65 Q80 57 92 65 Q86 67 80 67 Q74 67 68 65 Z")
    val sparkle1 = parseSvgPath("M134 38 L136.2 43.8 L142 46 L136.2 48.2 L134 54 L131.8 48.2 L126 46 L131.8 43.8 Z")
    val sparkle2 = parseSvgPath("M26 44 L27.8 48.2 L32 50 L27.8 51.8 L26 56 L24.2 51.8 L20 50 L24.2 48.2 Z")

    // T3 Love
    val lovePawL = parseSvgPath("M38 96 C37 81, 49 73, 64 75 L62 80 L68 84 L63 88 L69 93 C59 98, 46 100, 38 96 Z")
    val lovePawR = parseSvgPath("M122 96 C123 81, 111 73, 96 75 L98 80 L92 84 L97 88 L91 93 C101 98, 114 100, 122 96 Z")
    val heartFloat1 = parseSvgPath("M28 44 C28 36, 17 36, 17 44 C17 52, 28 60, 28 60 C28 60, 39 52, 39 44 C39 36, 28 36, 28 44 Z")
    val heartFloat2 = parseSvgPath("M132 40 C132 32, 121 32, 121 40 C121 48, 132 56, 132 56 C132 56, 143 48, 143 40 C143 32, 132 32, 132 40 Z")
    val heartFloat3 = parseSvgPath("M80 18 C80 11, 71 11, 71 18 C71 25, 80 32, 80 32 C80 32, 89 25, 89 18 C89 11, 80 11, 80 18 Z")
    val heartEyeL = parseSvgPath("M63 35 C63 28, 52 28, 52 36 C52 43, 63 49, 63 49 C63 49, 74 43, 74 36 C74 28, 63 28, 63 35 Z")
    val heartEyeR = parseSvgPath("M97 35 C97 28, 86 28, 86 36 C86 43, 97 49, 97 49 C97 49, 108 43, 108 36 C108 28, 97 28, 97 35 Z")
    val loveSmile = parseSvgPath("M71 57 Q80 65 89 57")

    // T4 Rage
    val ragePawL = parseSvgPath("M40 94 C27 98, 25 113, 35 119 L39 114 L43 119 L46 114 L51 118 C54 108, 48 97, 40 94 Z")
    val ragePawR = parseSvgPath("M120 94 C133 98, 135 113, 125 119 L121 114 L117 119 L114 114 L109 118 C106 108, 112 97, 120 94 Z")
    val rageMouth = parseSvgPath("M61 55 Q80 48 99 55 Q97 68 80 68 Q63 68 61 55 Z")
    val rageTongue = parseSvgPath("M68 66 Q80 59 92 66 Q86 68 80 68 Q74 68 68 66 Z")

    // T5 Cry
    val cryBrowL = parseSvgPath("M53 31 Q61 27 69 31")
    val cryBrowR = parseSvgPath("M107 31 Q99 27 91 31")
    val cryWaterfallL = parseSvgPath("M56 46 C42 68, 41 108, 46 146")
    val cryWaterfallR = parseSvgPath("M104 46 C118 68, 119 108, 114 146")
    val cryFrown = parseSvgPath("M68 62 Q80 51 92 62")
    val cryPawL = parseSvgPath("M44 90 C31 79, 32 60, 44 52 L47 57 L52 52 L54 58 L60 55 C62 67, 53 82, 44 90 Z")
    val cryPawR = parseSvgPath("M116 90 C129 79, 128 60, 116 52 L113 57 L108 52 L106 58 L100 55 C98 67, 107 82, 116 90 Z")

    // T6 ROFL
    val roflTearL = parseSvgPath("M46 42 C34 36, 26 42, 29 50 C32 56, 42 50, 46 42 Z")
    val roflTearR = parseSvgPath("M114 38 C126 32, 134 38, 131 46 C128 52, 118 46, 114 38 Z")
    val roflPawL = parseSvgPath("M40 96 C41 82, 54 75, 68 78 L66 83 L71 87 L66 91 L71 96 C60 100, 46 101, 40 96 Z")
    val roflPawR = parseSvgPath("M120 96 C119 82, 106 75, 92 78 L94 83 L89 87 L94 91 L89 96 C100 100, 114 101, 120 96 Z")
    val roflEyeL = parseSvgPath("M54 34 L68 41 L54 48")
    val roflEyeR = parseSvgPath("M106 34 L92 41 L106 48")
    val roflMouth = parseSvgPath("M58 50 Q80 47 102 50 Q100 69 80 69 Q60 69 58 50 Z")
    val roflTongue = parseSvgPath("M67 67 Q80 58 93 67 Q86 69 80 69 Q74 69 67 67 Z")

    // T7 Boss
    val bossPawL = parseSvgPath("M40 96 C41 82, 58 76, 76 79 L74 84 L80 88 L74 92 L79 97 C64 101, 46 101, 40 96 Z")
    val bossPawR = parseSvgPath("M120 96 C119 82, 102 76, 84 79 L86 84 L80 88 L86 92 L81 97 C96 101, 114 101, 120 96 Z")
    val bossSmirk = parseSvgPath("M67 59 Q81 62 94 54")
    val bossBridge = parseSvgPath("M75 37 Q80 35 85 37")
    val bossStar = parseSvgPath("M122 24 L124.5 31.5 L132 34 L124.5 36.5 L122 44 L119.5 36.5 L112 34 L119.5 31.5 Z")

    // T8 Shock
    val shockPawL = parseSvgPath("M42 90 C28 80, 26 61, 35 50 L38 56 L43 50 L46 56 L51 52 C54 64, 48 80, 42 90 Z")
    val shockPawR = parseSvgPath("M118 90 C132 80, 134 61, 125 50 L122 56 L117 50 L114 56 L109 52 C106 64, 112 80, 118 90 Z")

    // T9 Sleep
    val sleepShell = parseSvgPath("M28 104 C26 70, 52 54, 80 54 C108 54, 134 70, 132 104 C130 132, 108 142, 80 142 C52 142, 30 132, 28 104 Z")
    val sleepBellyCurve = parseSvgPath("M39 108 Q80 105 121 108")
    val sleepHead = parseSvgPath("M46 66 C45 46, 61 38, 80 38 C99 38, 115 46, 114 66 C118 71, 117 80, 108 84 C97 89, 63 89, 52 84 C43 80, 42 71, 46 66 Z")
    val sleepHeadHighlight = parseSvgPath("M58 45 A26 14 0 0 1 88 42")
    val sleepEyeL = parseSvgPath("M57 62 Q64 69 71 62")
    val sleepEyeR = parseSvgPath("M89 62 Q96 69 103 62")
    val sleepMouth = parseSvgPath("M74 75 Q80 79 86 75")
    val sleepPawL = parseSvgPath("M40 104 C41 91, 52 84, 65 86 L63 91 L68 95 L63 99 L68 103 C58 107, 46 108, 40 104 Z")
    val sleepPawR = parseSvgPath("M120 104 C119 91, 108 84, 95 86 L97 91 L92 95 L97 99 L92 103 C102 107, 114 108, 120 104 Z")
}

private val TurtleGreenBrush = Brush.radialGradient(
    0.0f to Color(0xFF6EE7B7),
    0.24f to Color(0xFF22C55E),
    0.72f to Color(0xFF16A34A),
    1.0f to Color(0xFF15803D),
    center = Offset(58f, 44f),
    radius = 105f
)

private val TurtleBellyBrush = Brush.radialGradient(
    0.0f to Color(0xFFFEF9C3),
    0.30f to Color(0xFFFDE047),
    0.78f to Color(0xFFFACC15),
    1.0f to Color(0xFFEAB308),
    center = Offset(72f, 88f),
    radius = 58f
)

private val TurtleBackShellBrush = Brush.linearGradient(
    0.0f to Color(0xFF1E6B52),
    0.55f to Color(0xFF14533E),
    1.0f to Color(0xFF0B3B2B),
    start = Offset(34f, 68f),
    end = Offset(126f, 140f)
)

private val TurtleRageBrush = Brush.radialGradient(
    0.0f to Color(0xFFFCA5A5),
    0.26f to Color(0xFFEF4444),
    0.72f to Color(0xFFDC2626),
    1.0f to Color(0xFF991B1B),
    center = Offset(66f, 32f),
    radius = 62f
)

private val SweatDropBrush = Brush.radialGradient(
    0.0f to Color(0xFFE0F2FE),
    0.32f to Color(0xFF7DD3FC),
    0.80f to Color(0xFF0284C7),
    1.0f to Color(0xFF0369A1),
    center = Offset(28f, 54f),
    radius = 16f
)

private val HeartBrush = Brush.radialGradient(
    0.0f to Color(0xFFFFD6E0),
    0.22f to Color(0xFFFF477E),
    0.72f to Color(0xFFD90429),
    1.0f to Color(0xFF8A001A),
    center = Offset(60f, 34f),
    radius = 28f
)

private val WaterBrush = Brush.linearGradient(
    0.0f to Color(0xFFE0F2FE),
    0.35f to Color(0xFF38BDF8),
    0.75f to Color(0xFF0284C7),
    1.0f to Color(0xFF7DD3FC),
    start = Offset(40f, 46f),
    end = Offset(120f, 146f)
)

private val LensBrush = Brush.linearGradient(
    0.0f to Color(0xFF475569),
    0.35f to Color(0xFF0F172A),
    0.85f to Color(0xFF020617),
    1.0f to Color(0xFF1E293B),
    start = Offset(46f, 32f),
    end = Offset(114f, 51f)
)

private fun contactShadowBrush(cx: Float, cy: Float, rx: Float) = Brush.radialGradient(
    0.0f to Color(0xFF0F172A).copy(alpha = 0.28f),
    0.62f to Color(0xFF0F172A).copy(alpha = 0.11f),
    1.0f to Color.Transparent,
    center = Offset(cx, cy),
    radius = rx
)

private fun blushBrush(cx: Float, cy: Float, rx: Float) = Brush.radialGradient(
    0.0f to Color(0xFFFF7A9E).copy(alpha = 0.72f),
    0.65f to Color(0xFFFF5C8A).copy(alpha = 0.32f),
    1.0f to Color.Transparent,
    center = Offset(cx, cy),
    radius = rx
)

private fun inkStroke(width: Float = 3.2f) = Stroke(
    width = width,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round
)

private fun whiteStickerHalo(width: Float = 9.5f) = Stroke(
    width = width,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round
)

private fun sinWave(phase: Float): Float = sin(phase * 2.0 * PI).toFloat()
private fun cosWave(phase: Float): Float = cos(phase * 2.0 * PI).toFloat()

/**
 * Native 60fps Jetpack Compose animated vector sticker renderer reproducing all 9
 * Telegram Animated Turtle stickers with exact SVG paths, studio gradients,
 * white die-cut sticker contour, and smooth keyframe animations.
 */
@Composable
fun AnimatedTurtleStickerView(
    variant: TurtleStickerVariant,
    label: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "turtle_${variant.name}")
    val tFast by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(480, easing = LinearEasing), RepeatMode.Restart),
        label = "tFast"
    )
    val tMed by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1050, easing = LinearEasing), RepeatMode.Restart),
        label = "tMed"
    )
    val tSlow by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "tSlow"
    )

    Canvas(
        modifier = modifier.semantics {
            contentDescription = label
        }
    ) {
        val side = minOf(size.width, size.height)
        val scaleFactor = side / 160f
        val offsetX = (size.width - side) / 2f
        val offsetY = (size.height - side) / 2f

        withTransform({
            translate(left = offsetX, top = offsetY)
            scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero)
        }) {
            when (variant) {
                TurtleStickerVariant.PANIC -> drawPanicTurtle(tFast, tMed)
                TurtleStickerVariant.HAPPY -> drawHappyTurtle(tMed, tSlow)
                TurtleStickerVariant.LOVE -> drawLoveTurtle(tMed, tSlow)
                TurtleStickerVariant.RAGE -> drawRageTurtle(tFast, tMed)
                TurtleStickerVariant.CRY -> drawCryTurtle(tFast, tMed)
                TurtleStickerVariant.ROFL -> drawRoflTurtle(tFast, tMed)
                TurtleStickerVariant.BOSS -> drawBossTurtle(tSlow)
                TurtleStickerVariant.SHOCK -> drawShockTurtle(tFast, tMed)
                TurtleStickerVariant.SLEEP -> drawSleepTurtle(tSlow)
            }
        }
    }
}

private fun DrawScope.drawOvalFillStroke(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    brush: Brush,
    strokeWidth: Float = 3.2f,
    drawHalo: Boolean = false
) {
    val topLeft = Offset(cx - rx, cy - ry)
    val ovalSize = Size(rx * 2f, ry * 2f)
    if (drawHalo) {
        drawOval(color = Color.White, topLeft = topLeft, size = ovalSize, style = whiteStickerHalo())
    }
    drawOval(brush = brush, topLeft = topLeft, size = ovalSize)
    if (strokeWidth > 0f) {
        drawOval(color = InkColor, topLeft = topLeft, size = ovalSize, style = inkStroke(strokeWidth))
    }
}

private fun DrawScope.drawStandardBodyAndFeet(includeFeet: Boolean = true) {
    // Die-cut white outer halo
    drawPath(TurtleSvgPaths.stdBackShell, color = Color.White, style = whiteStickerHalo())
    if (includeFeet) {
        drawOvalFillStroke(56f, 134f, 12f, 8f, TurtleGreenBrush, strokeWidth = 0f, drawHalo = true)
        drawOvalFillStroke(104f, 134f, 12f, 8f, TurtleGreenBrush, strokeWidth = 0f, drawHalo = true)
    }

    // Back shell
    drawPath(TurtleSvgPaths.stdBackShell, brush = TurtleBackShellBrush)
    drawPath(TurtleSvgPaths.stdBackShell, color = InkColor, style = inkStroke(3.2f))

    if (includeFeet) {
        drawOvalFillStroke(56f, 134f, 12f, 8f, TurtleGreenBrush, 3.2f)
        drawOvalFillStroke(104f, 134f, 12f, 8f, TurtleGreenBrush, 3.2f)
    }

    // Segmented Yellow Belly Plastron
    drawOvalFillStroke(80f, 100f, 40f, 31f, TurtleBellyBrush, 3.2f)
    drawLine(InkColor, Offset(80f, 69f), Offset(80f, 131f), strokeWidth = 3f, cap = StrokeCap.Round)
    drawPath(TurtleSvgPaths.stdBellyCurve, color = InkColor, style = inkStroke(3f))
}

private fun DrawScope.drawStandardHead(isRage: Boolean = false) {
    drawPath(TurtleSvgPaths.stdHead, color = Color.White, style = whiteStickerHalo())
    drawPath(TurtleSvgPaths.stdHead, brush = if (isRage) TurtleRageBrush else TurtleGreenBrush)
    drawPath(TurtleSvgPaths.stdHead, color = InkColor, style = inkStroke(3.2f))
    drawPath(
        TurtleSvgPaths.stdHeadHighlight,
        color = (if (isRage) HighlightRage else HighlightGreen).copy(alpha = 0.75f),
        style = inkStroke(2.6f)
    )
}

private fun DrawScope.drawPathFilledStroked(
    path: Path,
    brush: Brush,
    strokeWidth: Float = 3.2f,
    drawHalo: Boolean = false
) {
    if (drawHalo) {
        drawPath(path, color = Color.White, style = whiteStickerHalo())
    }
    drawPath(path, brush = brush)
    drawPath(path, color = InkColor, style = inkStroke(strokeWidth))
}

// ==================== T1. NERVOUS SWEAT / PANICKED ====================
private fun DrawScope.drawPanicTurtle(tFast: Float, tMed: Float) {
    drawOval(contactShadowBrush(80f, 147f, 38f), Offset(42f, 140.5f), Size(76f, 13f))

    val shakeX = sinWave(tFast * 2f) * 1.8f
    val shakeY = cosWave(tFast * 2f) * 0.8f
    val shakeRot = sinWave(tFast * 2f) * 1.2f
    val pupilX = sinWave(tMed) * 1.4f
    val pupilY = cosWave(tMed) * 0.55f
    val clutch = (1f - cosWave(tFast)) * 0.5f

    withTransform({
        translate(shakeX, shakeY)
        rotate(shakeRot, pivot = Offset(80f, 104f))
    }) {
        drawPathFilledStroked(TurtleSvgPaths.panicBackShell, TurtleBackShellBrush, 3.2f, drawHalo = true)
        drawLine(InkColor, Offset(48f, 134f), Offset(55f, 123f), 2.8f, StrokeCap.Round)
        drawLine(InkColor, Offset(92f, 145f), Offset(88f, 130f), 2.8f, StrokeCap.Round)
        drawLine(InkColor, Offset(122f, 126f), Offset(111f, 117f), 2.8f, StrokeCap.Round)

        drawPathFilledStroked(TurtleSvgPaths.panicTorso, TurtleGreenBrush, 3.2f, drawHalo = true)
        drawOvalFillStroke(81f, 96f, 43f, 33f, TurtleBellyBrush, 3.2f)
        drawLine(InkColor, Offset(80f, 63f), Offset(82f, 129f), 3f, StrokeCap.Round)
        drawPath(TurtleSvgPaths.panicBellyCurve, color = InkColor, style = inkStroke(3f))

        // Tilted head
        withTransform({ rotate(-11f, pivot = Offset(75f, 44f)) }) {
            drawPathFilledStroked(TurtleSvgPaths.panicHead, TurtleGreenBrush, 3.2f, drawHalo = true)
            drawPath(TurtleSvgPaths.panicHeadHighlight, HighlightGreen.copy(alpha = 0.75f), style = inkStroke(2.6f))

            drawPath(TurtleSvgPaths.panicEyeL, color = Color.White)
            drawPath(TurtleSvgPaths.panicEyeL, color = InkColor, style = inkStroke(3f))
            drawCircle(InkColor, 2.2f, Offset(57f + pupilX, 36.5f + pupilY))

            drawPath(TurtleSvgPaths.panicEyeR, color = Color.White)
            drawPath(TurtleSvgPaths.panicEyeR, color = InkColor, style = inkStroke(3f))
            drawCircle(InkColor, 2.2f, Offset(81f + pupilX, 34f + pupilY))

            drawPath(TurtleSvgPaths.panicMouth, color = InkColor)
            drawPath(TurtleSvgPaths.panicTongue, color = TongueColor)
        }

        // Dripping sweat drop
        val sweatY = -4f + tMed * 18f
        val sweatAlpha = when {
            tMed < 0.22f -> tMed / 0.22f
            tMed < 0.78f -> 1f
            else -> ((1f - tMed) / 0.22f).coerceIn(0f, 1f)
        }
        val sweatScale = 0.75f + 0.25f * sin(tMed * PI).toFloat()
        withTransform({
            translate(0f, sweatY)
            scale(sweatScale, sweatScale, pivot = Offset(28f, 58f))
        }) {
            drawPath(TurtleSvgPaths.panicSweat, brush = SweatDropBrush, alpha = sweatAlpha)
            drawPath(TurtleSvgPaths.panicSweat, color = InkColor.copy(alpha = sweatAlpha), style = inkStroke(2.6f))
            drawCircle(Color.White.copy(alpha = 0.88f * sweatAlpha), 1.6f, Offset(28.5f, 59f))
        }

        // Clutching front paws
        withTransform({
            translate(clutch * 1.5f, clutch * 1f)
            rotate(clutch * 3f, pivot = Offset(48f, 86f))
        }) {
            drawPathFilledStroked(TurtleSvgPaths.panicPawL, TurtleGreenBrush, 3.2f)
        }
        withTransform({
            translate(-clutch * 1.5f, clutch * 1f)
            rotate(-clutch * 3f, pivot = Offset(112f, 86f))
        }) {
            drawPathFilledStroked(TurtleSvgPaths.panicPawR, TurtleGreenBrush, 3.2f)
        }

        // Curled rear feet
        drawPathFilledStroked(TurtleSvgPaths.panicRearFootL, TurtleGreenBrush, 3.2f)
        drawPathFilledStroked(TurtleSvgPaths.panicRearFootR, TurtleGreenBrush, 3.2f)
    }
}

// ==================== T2. HAPPY BOUNCE / EXCITED ====================
private fun DrawScope.drawHappyTurtle(tMed: Float, tSlow: Float) {
    val jump = (sin(tMed * PI).toFloat()).coerceAtLeast(0f)
    val shadowScaleX = 1.06f - 0.30f * jump
    withTransform({ scale(shadowScaleX, 1f, pivot = Offset(80f, 147f)) }) {
        drawOval(contactShadowBrush(80f, 147f, 38f), Offset(42f, 140.5f), Size(76f, 13f))
    }

    // Sparkles
    val sp1 = (sin(tSlow * 2.0 * PI).toFloat() * 0.5f + 0.5f)
    val sp2 = (sin((tSlow + 0.5f) * 2.0 * PI).toFloat() * 0.5f + 0.5f)
    withTransform({
        scale(sp1, sp1, pivot = Offset(134f, 46f))
        rotate(sp1 * 35f, pivot = Offset(134f, 46f))
    }) {
        drawPath(TurtleSvgPaths.sparkle1, color = Color(0xFFFACC15).copy(alpha = sp1))
        drawPath(TurtleSvgPaths.sparkle1, color = InkColor.copy(alpha = sp1), style = inkStroke(1.4f))
    }
    withTransform({
        scale(sp2, sp2, pivot = Offset(26f, 50f))
        rotate(sp2 * 35f, pivot = Offset(26f, 50f))
    }) {
        drawPath(TurtleSvgPaths.sparkle2, color = Color(0xFF38BDF8).copy(alpha = sp2))
        drawPath(TurtleSvgPaths.sparkle2, color = InkColor.copy(alpha = sp2), style = inkStroke(1.4f))
    }

    val dy = -10f * jump
    val sx = 1.03f - 0.06f * jump
    val sy = 0.96f + 0.08f * jump
    val rot = -2f + 4f * jump
    val wave = (1f - cosWave(tMed * 2f)) * 0.5f

    withTransform({
        translate(0f, dy)
        scale(sx, sy, pivot = Offset(80f, 140f))
        rotate(rot, pivot = Offset(80f, 140f))
    }) {
        drawPathFilledStroked(TurtleSvgPaths.happyTail, TurtleGreenBrush, 3f, drawHalo = true)
        drawStandardBodyAndFeet()

        withTransform({
            translate(0f, -2f * wave)
            rotate(-16f * wave, pivot = Offset(46f, 86f))
        }) {
            drawPathFilledStroked(TurtleSvgPaths.happyPawL, TurtleGreenBrush, 3.2f, drawHalo = true)
        }
        withTransform({
            translate(0f, -2f * wave)
            rotate(16f * wave, pivot = Offset(114f, 86f))
        }) {
            drawPathFilledStroked(TurtleSvgPaths.happyPawR, TurtleGreenBrush, 3.2f, drawHalo = true)
        }

        drawStandardHead()
        drawOval(blushBrush(53f, 54f, 6.5f), Offset(46.5f, 50.2f), Size(13f, 7.6f))
        drawOval(blushBrush(107f, 54f, 6.5f), Offset(100.5f, 50.2f), Size(13f, 7.6f))
        drawPath(TurtleSvgPaths.happyEyeL, InkColor, style = inkStroke(3.8f))
        drawPath(TurtleSvgPaths.happyEyeR, InkColor, style = inkStroke(3.8f))
        drawPath(TurtleSvgPaths.happyMouth, InkColor)
        drawPath(TurtleSvgPaths.happyTongue, TongueColor)
    }
}

// ==================== T3. IN LOVE ====================
private fun DrawScope.drawLoveTurtle(tMed: Float, tSlow: Float) {
    drawOval(contactShadowBrush(80f, 147f, 37f), Offset(43f, 140.5f), Size(74f, 13f))

    fun drawFloatingHeart(path: Path, pivot: Offset, phase: Float, rotSign: Float) {
        val p = phase % 1f
        val alpha = if (p < 0.35f) p / 0.35f else ((1f - p) / 0.65f).coerceIn(0f, 1f)
        val dy = 10f - p * 44f
        val sc = 0.45f + 0.6f * sin(p * PI).toFloat()
        withTransform({
            translate(0f, dy)
            scale(sc, sc, pivot = pivot)
            rotate(rotSign * (p * 16f - 8f), pivot = pivot)
        }) {
            drawPath(path, brush = HeartBrush, alpha = alpha)
            drawPath(path, color = InkColor.copy(alpha = alpha), style = inkStroke(2.2f))
        }
    }

    drawFloatingHeart(TurtleSvgPaths.heartFloat1, Offset(28f, 48f), tSlow, 1f)
    drawFloatingHeart(TurtleSvgPaths.heartFloat2, Offset(132f, 44f), tSlow + 0.33f, -1f)
    drawFloatingHeart(TurtleSvgPaths.heartFloat3, Offset(80f, 22f), tSlow + 0.66f, 1f)

    val sway = sinWave(tSlow)
    val heartPulse = 1f + 0.20f * ((sinWave(tMed) * 0.5f + 0.5f))

    withTransform({
        translate(0f, -4f * (sway * 0.5f + 0.5f))
        rotate(sway * 5f, pivot = Offset(80f, 140f))
    }) {
        drawStandardBodyAndFeet()
        drawPathFilledStroked(TurtleSvgPaths.lovePawL, TurtleGreenBrush, 3.2f)
        drawPathFilledStroked(TurtleSvgPaths.lovePawR, TurtleGreenBrush, 3.2f)
        drawStandardHead()
        drawOval(blushBrush(52f, 54f, 7.5f), Offset(44.5f, 49.5f), Size(15f, 9f))
        drawOval(blushBrush(108f, 54f, 7.5f), Offset(100.5f, 49.5f), Size(15f, 9f))

        withTransform({ scale(heartPulse, heartPulse, pivot = Offset(63f, 40f)) }) {
            drawPathFilledStroked(TurtleSvgPaths.heartEyeL, HeartBrush, 2.4f)
            drawCircle(Color.White.copy(alpha = 0.9f), 1.6f, Offset(58f, 34f))
        }
        withTransform({ scale(heartPulse, heartPulse, pivot = Offset(97f, 40f)) }) {
            drawPathFilledStroked(TurtleSvgPaths.heartEyeR, HeartBrush, 2.4f)
            drawCircle(Color.White.copy(alpha = 0.9f), 1.6f, Offset(92f, 34f))
        }
        drawPath(TurtleSvgPaths.loveSmile, InkColor, style = inkStroke(3.4f))
    }
}

// ==================== T4. MEGA RAGE ====================
private fun DrawScope.drawRageTurtle(tFast: Float, tMed: Float) {
    drawOval(contactShadowBrush(80f, 147f, 38f), Offset(42f, 140.5f), Size(76f, 13f))

    fun drawSteam(cx1: Float, cx2: Float, dir: Float, phase: Float) {
        val p = phase % 1f
        val alpha = if (p < 0.25f) p / 0.25f else ((1f - p) / 0.75f).coerceIn(0f, 1f)
        val sc = 0.35f + p * 0.95f
        withTransform({
            translate(dir * (p * 24f - 4f), 4f - p * 26f)
            scale(sc, sc, pivot = Offset(cx1, 48f))
        }) {
            drawCircle(Color.White.copy(alpha = alpha), 8f, Offset(cx1, 48f))
            drawCircle(InkColor.copy(alpha = alpha), 8f, Offset(cx1, 48f), style = inkStroke(2.4f))
            drawCircle(Color(0xFFF1F5F9).copy(alpha = alpha), 5.5f, Offset(cx2, 38f))
            drawCircle(InkColor.copy(alpha = alpha), 5.5f, Offset(cx2, 38f), style = inkStroke(2f))
        }
    }

    drawSteam(32f, 22f, -1f, tMed)
    drawSteam(128f, 138f, 1f, tMed + 0.5f)

    val vx = sinWave(tFast * 2f) * 2.5f
    val vy = cosWave(tFast * 2f) * 1.2f
    val vRot = sinWave(tFast * 2f) * 1.6f

    withTransform({
        translate(vx, vy)
        rotate(vRot, pivot = Offset(80f, 110f))
    }) {
        drawStandardBodyAndFeet()
        drawPathFilledStroked(TurtleSvgPaths.ragePawL, TurtleGreenBrush, 3.2f, drawHalo = true)
        drawPathFilledStroked(TurtleSvgPaths.ragePawR, TurtleGreenBrush, 3.2f, drawHalo = true)
        drawStandardHead(isRage = true)

        drawCircle(Color.White, 7.5f, Offset(63f, 42f))
        drawCircle(InkColor, 7.5f, Offset(63f, 42f), style = inkStroke(2.8f))
        drawCircle(InkColor, 2.3f, Offset(64.5f, 42f))

        drawCircle(Color.White, 7.5f, Offset(97f, 42f))
        drawCircle(InkColor, 7.5f, Offset(97f, 42f), style = inkStroke(2.8f))
        drawCircle(InkColor, 2.3f, Offset(95.5f, 42f))

        drawLine(InkColor, Offset(51f, 31f), Offset(73f, 40f), 4.8f, StrokeCap.Round)
        drawLine(InkColor, Offset(109f, 31f), Offset(87f, 40f), 4.8f, StrokeCap.Round)

        drawPath(TurtleSvgPaths.rageMouth, InkColor)
        drawPath(TurtleSvgPaths.rageTongue, TongueColor)
    }
}

// ==================== T5. WATERFALL CRY ====================
private fun DrawScope.drawCryTurtle(tFast: Float, tMed: Float) {
    val sob = (1f - cosWave(tMed * 1.6f)) * 0.5f
    val puddleScaleX = 0.92f + 0.22f * sob
    withTransform({ scale(puddleScaleX, 1f, pivot = Offset(80f, 147f)) }) {
        drawOval(WaterBrush, Offset(32f, 140f), Size(96f, 14f), alpha = 0.72f + 0.2f * sob)
        drawOval(InkColor.copy(alpha = 0.85f), Offset(32f, 140f), Size(96f, 14f), style = inkStroke(2.2f))
    }

    val dashPhase = (1f - tFast) * 32f
    val lipShake = sinWave(tFast * 3f) * 1.3f

    withTransform({
        translate(0f, 3.5f * sob)
        scale(1f + 0.03f * sob, 1f - 0.04f * sob, pivot = Offset(80f, 140f))
    }) {
        drawStandardBodyAndFeet()
        drawStandardHead()

        drawPath(TurtleSvgPaths.cryBrowL, InkColor, style = inkStroke(3f))
        drawPath(TurtleSvgPaths.cryBrowR, InkColor, style = inkStroke(3f))

        drawCircle(Color.White, 8f, Offset(63f, 41f))
        drawCircle(InkColor, 8f, Offset(63f, 41f), style = inkStroke(2.8f))
        drawCircle(InkColor, 2.4f, Offset(63f, 42.5f))

        drawCircle(Color.White, 8f, Offset(97f, 41f))
        drawCircle(InkColor, 8f, Offset(97f, 41f), style = inkStroke(2.8f))
        drawCircle(InkColor, 2.4f, Offset(97f, 42.5f))

        // Animated streaming waterfall tears
        val waterDash = Stroke(
            width = 7.5f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), dashPhase)
        )
        drawPath(TurtleSvgPaths.cryWaterfallL, InkColor, style = inkStroke(11f))
        drawPath(TurtleSvgPaths.cryWaterfallL, brush = WaterBrush, style = waterDash)
        drawPath(TurtleSvgPaths.cryWaterfallR, InkColor, style = inkStroke(11f))
        drawPath(TurtleSvgPaths.cryWaterfallR, brush = WaterBrush, style = waterDash)

        withTransform({ translate(lipShake, 0f) }) {
            drawPath(TurtleSvgPaths.cryFrown, InkColor, style = inkStroke(3.6f))
        }

        drawPathFilledStroked(TurtleSvgPaths.cryPawL, TurtleGreenBrush, 3.2f, drawHalo = true)
        drawPathFilledStroked(TurtleSvgPaths.cryPawR, TurtleGreenBrush, 3.2f, drawHalo = true)
    }
}

// ==================== T6. ROFL / HYSTERICAL LAUGH ====================
private fun DrawScope.drawRoflTurtle(tFast: Float, tMed: Float) {
    drawOval(contactShadowBrush(80f, 147f, 38f), Offset(42f, 140.5f), Size(76f, 13f))

    fun drawFlyingTear(path: Path, dir: Float, phase: Float) {
        val p = phase % 1f
        val alpha = if (p < 0.3f) p / 0.3f else ((1f - p) / 0.7f).coerceIn(0f, 1f)
        val sc = 0.45f + p * 0.6f
        withTransform({
            translate(dir * p * 24f, -p * 16f)
            scale(sc, sc, pivot = Offset(if (dir < 0) 40f else 120f, 42f))
        }) {
            drawPath(path, brush = WaterBrush, alpha = alpha)
            drawPath(path, color = InkColor.copy(alpha = alpha), style = inkStroke(2.2f))
        }
    }
    drawFlyingTear(TurtleSvgPaths.roflTearL, -1f, tMed)
    drawFlyingTear(TurtleSvgPaths.roflTearR, 1f, tMed + 0.35f)

    val rock = sinWave(tFast)
    val rot = -11f - rock * 7f
    val dy = -2f - rock * 4f
    val kickL = (1f - cosWave(tFast * 2f)) * 0.5f
    val kickR = (1f - cosWave(tFast * 2f + 0.5f)) * 0.5f

    withTransform({
        translate(0f, dy)
        rotate(rot, pivot = Offset(80f, 136f))
    }) {
        drawStandardBodyAndFeet(includeFeet = false)

        // Kicking stubby feet
        withTransform({
            translate(0f, -3f * kickL)
            rotate(-18f - 16f * kickL, pivot = Offset(52f, 124f))
        }) {
            drawOvalFillStroke(52f, 126f, 13f, 9f, TurtleGreenBrush, 3.2f, drawHalo = true)
        }
        withTransform({
            translate(0f, -3f * kickR)
            rotate(22f + 16f * kickR, pivot = Offset(108f, 122f))
        }) {
            drawOvalFillStroke(108f, 124f, 13f, 9f, TurtleGreenBrush, 3.2f, drawHalo = true)
        }

        drawPathFilledStroked(TurtleSvgPaths.roflPawL, TurtleGreenBrush, 3.2f)
        withTransform({
            translate(2f * kickL, 3f * kickL)
            rotate(-24f * kickL, pivot = Offset(114f, 92f))
        }) {
            drawPathFilledStroked(TurtleSvgPaths.roflPawR, TurtleGreenBrush, 3.2f)
        }

        drawStandardHead()
        drawPath(TurtleSvgPaths.roflEyeL, InkColor, style = inkStroke(4f))
        drawPath(TurtleSvgPaths.roflEyeR, InkColor, style = inkStroke(4f))
        drawPath(TurtleSvgPaths.roflMouth, InkColor)
        drawPath(TurtleSvgPaths.roflTongue, TongueColor)
    }
}

// ==================== T7. COOL BOSS SHADES ====================
private fun DrawScope.drawBossTurtle(tSlow: Float) {
    drawOval(contactShadowBrush(80f, 147f, 37f), Offset(43f, 140.5f), Size(74f, 13f))

    val nod = sinWave(tSlow)
    val glintPhase = (tSlow * 1.1f) % 1f
    val glintAlpha = if (glintPhase in 0.2f..0.65f) sin((glintPhase - 0.2f) / 0.45f * PI).toFloat() else 0f
    val glintDx = -12f + (glintPhase - 0.2f).coerceIn(0f, 0.45f) / 0.45f * 20f
    val starScale = (sin(((tSlow + 0.2f) % 1f) * 2.0 * PI).toFloat()).coerceAtLeast(0f)

    withTransform({
        translate(0f, nod * 2.5f)
        rotate(nod * 2.5f, pivot = Offset(80f, 140f))
    }) {
        drawStandardBodyAndFeet()
        drawPathFilledStroked(TurtleSvgPaths.bossPawL, TurtleGreenBrush, 3.2f)
        drawPathFilledStroked(TurtleSvgPaths.bossPawR, TurtleGreenBrush, 3.2f)
        drawStandardHead()

        drawPath(TurtleSvgPaths.bossSmirk, InkColor, style = inkStroke(3.6f))

        // Sunglasses
        drawRoundRect(LensBrush, Offset(46f, 32f), Size(30f, 19f), CornerRadius(5f, 5f))
        drawRoundRect(InkColor, Offset(46f, 32f), Size(30f, 19f), CornerRadius(5f, 5f), style = inkStroke(3f))
        drawRoundRect(LensBrush, Offset(84f, 32f), Size(30f, 19f), CornerRadius(5f, 5f))
        drawRoundRect(InkColor, Offset(84f, 32f), Size(30f, 19f), CornerRadius(5f, 5f), style = inkStroke(3f))
        drawPath(TurtleSvgPaths.bossBridge, InkColor, style = inkStroke(4f))
        drawLine(InkColor, Offset(42f, 36f), Offset(47f, 36f), 3.5f, StrokeCap.Round)
        drawLine(InkColor, Offset(113f, 36f), Offset(118f, 36f), 3.5f, StrokeCap.Round)

        if (glintAlpha > 0.02f) {
            val glintColor = Color(0xFF7DD3FC).copy(alpha = 0.92f * glintAlpha)
            drawLine(glintColor, Offset((54f + glintDx).coerceIn(49f, 72f), 47f), Offset((64f + glintDx).coerceIn(51f, 74f), 35f), 3f, StrokeCap.Round)
            drawLine(glintColor, Offset((92f + glintDx).coerceIn(87f, 110f), 47f), Offset((102f + glintDx).coerceIn(89f, 112f), 35f), 3f, StrokeCap.Round)
        }

        if (starScale > 0.02f) {
            withTransform({
                scale(starScale * 1.1f, starScale * 1.1f, pivot = Offset(122f, 34f))
                rotate(starScale * 45f, pivot = Offset(122f, 34f))
            }) {
                drawPath(TurtleSvgPaths.bossStar, color = Color(0xFF38BDF8))
                drawPath(TurtleSvgPaths.bossStar, color = InkColor, style = inkStroke(1.4f))
            }
        }
    }
}

// ==================== T8. MIND BLOWN / SHOCKED ====================
private fun DrawScope.drawShockTurtle(tFast: Float, tMed: Float) {
    drawOval(contactShadowBrush(80f, 147f, 37f), Offset(43f, 140.5f), Size(74f, 13f))

    val burst = sin(tMed * PI).toFloat().coerceAtLeast(0f)
    withTransform({ scale(0.6f + 0.52f * burst, 0.6f + 0.52f * burst, pivot = Offset(80f, 44f)) }) {
        val alpha = burst.coerceIn(0f, 1f)
        drawLine(InkColor.copy(alpha = alpha), Offset(34f, 24f), Offset(24f, 16f), 3.2f, StrokeCap.Round)
        drawLine(InkColor.copy(alpha = alpha), Offset(28f, 38f), Offset(16f, 36f), 3.2f, StrokeCap.Round)
        drawLine(InkColor.copy(alpha = alpha), Offset(126f, 24f), Offset(136f, 16f), 3.2f, StrokeCap.Round)
        drawLine(InkColor.copy(alpha = alpha), Offset(132f, 38f), Offset(144f, 36f), 3.2f, StrokeCap.Round)
        drawLine(Color(0xFFF59E0B).copy(alpha = alpha), Offset(80f, 11f), Offset(80f, 2f), 3.4f, StrokeCap.Round)
    }

    val pop = sinWave(tFast)
    withTransform({
        translate(pop * 2f, -pop * 1.5f)
        scale(1f - pop * 0.03f, 1f + pop * 0.04f, pivot = Offset(80f, 140f))
    }) {
        drawStandardBodyAndFeet()
        drawPathFilledStroked(TurtleSvgPaths.shockPawL, TurtleGreenBrush, 3.2f, drawHalo = true)
        drawPathFilledStroked(TurtleSvgPaths.shockPawR, TurtleGreenBrush, 3.2f, drawHalo = true)
        drawStandardHead()

        drawCircle(Color.White, 10.5f, Offset(62f, 38f))
        drawCircle(InkColor, 10.5f, Offset(62f, 38f), style = inkStroke(3f))
        drawCircle(InkColor, 2.4f, Offset(62f, 38f))

        drawCircle(Color.White, 10.5f, Offset(98f, 38f))
        drawCircle(InkColor, 10.5f, Offset(98f, 38f), style = inkStroke(3f))
        drawCircle(InkColor, 2.4f, Offset(98f, 38f))

        drawOval(InkColor, Offset(69f, 47f), Size(22f, 24f))
        drawOval(TongueColor, Offset(73.5f, 61f), Size(13f, 8f))
    }
}

// ==================== T9. SLEEPY ZZZ ====================
private fun DrawScope.drawSleepTurtle(tSlow: Float) {
    drawOval(contactShadowBrush(80f, 147f, 40f), Offset(40f, 140.5f), Size(80f, 13f))

    fun drawFloatingZ(origin: Offset, sizePx: Float, color: Color, phase: Float, dxMax: Float, dyMax: Float) {
        val p = phase % 1f
        val alpha = if (p < 0.35f) p / 0.35f else ((1f - p) / 0.65f).coerceIn(0f, 1f)
        val sc = 0.55f + p * 0.7f
        val zPath = Path().apply {
            moveTo(origin.x, origin.y)
            lineTo(origin.x + sizePx, origin.y)
            lineTo(origin.x, origin.y + sizePx)
            lineTo(origin.x + sizePx, origin.y + sizePx)
        }
        withTransform({
            translate(dxMax * p, 6f - dyMax * p)
            scale(sc, sc, pivot = origin)
            rotate(-8f + 16f * p, pivot = origin)
        }) {
            drawPath(zPath, InkColor.copy(alpha = alpha), style = inkStroke(4.6f))
            drawPath(zPath, color.copy(alpha = alpha), style = inkStroke(2.8f))
        }
    }

    drawFloatingZ(Offset(102f, 40f), 8f, Color(0xFF38BDF8), tSlow, 14f, 26f)
    drawFloatingZ(Offset(112f, 28f), 10.5f, Color(0xFF6366F1), tSlow + 0.33f, 20f, 32f)
    drawFloatingZ(Offset(122f, 16f), 13f, Color(0xFF818CF8), tSlow + 0.66f, 22f, 36f)

    val breathe = (1f - cosWave(tSlow)) * 0.5f
    withTransform({
        translate(0f, 2.5f * breathe)
        scale(1f + 0.03f * breathe, 1f - 0.04f * breathe, pivot = Offset(80f, 138f))
    }) {
        drawPathFilledStroked(TurtleSvgPaths.sleepShell, TurtleBackShellBrush, 3.2f, drawHalo = true)
        drawLine(InkColor, Offset(52f, 62f), Offset(62f, 76f), 2.8f, StrokeCap.Round)
        drawLine(InkColor, Offset(108f, 62f), Offset(98f, 76f), 2.8f, StrokeCap.Round)
        drawLine(InkColor, Offset(33f, 94f), Offset(49f, 96f), 2.8f, StrokeCap.Round)
        drawLine(InkColor, Offset(127f, 94f), Offset(111f, 96f), 2.8f, StrokeCap.Round)

        drawOvalFillStroke(80f, 108f, 42f, 27f, TurtleBellyBrush, 3.2f)
        drawLine(InkColor, Offset(80f, 81f), Offset(80f, 135f), 3f, StrokeCap.Round)
        drawPath(TurtleSvgPaths.sleepBellyCurve, InkColor, style = inkStroke(3f))

        drawOvalFillStroke(52f, 134f, 12f, 7.5f, TurtleGreenBrush, 3.2f, drawHalo = true)
        drawOvalFillStroke(108f, 134f, 12f, 7.5f, TurtleGreenBrush, 3.2f, drawHalo = true)

        drawPathFilledStroked(TurtleSvgPaths.sleepHead, TurtleGreenBrush, 3.2f, drawHalo = true)
        drawPath(TurtleSvgPaths.sleepHeadHighlight, HighlightGreen.copy(alpha = 0.75f), style = inkStroke(2.4f))

        drawPath(TurtleSvgPaths.sleepEyeL, InkColor, style = inkStroke(3.6f))
        drawPath(TurtleSvgPaths.sleepEyeR, InkColor, style = inkStroke(3.6f))
        drawPath(TurtleSvgPaths.sleepMouth, InkColor, style = inkStroke(3f))

        drawPathFilledStroked(TurtleSvgPaths.sleepPawL, TurtleGreenBrush, 3.2f)
        drawPathFilledStroked(TurtleSvgPaths.sleepPawR, TurtleGreenBrush, 3.2f)
    }
}
