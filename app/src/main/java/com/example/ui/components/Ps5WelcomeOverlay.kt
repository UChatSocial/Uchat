package com.example.ui.components

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.random.Random

private const val HELLO_SVG_PATH =
    "M 196 220 C 232 182, 282 96, 266 66 C 252 40, 224 72, 216 132 " +
        "C 208 182, 204 224, 202 246 C 214 204, 248 152, 284 156 " +
        "C 310 159, 298 214, 312 234 C 330 256, 378 226, 398 192 " +
        "C 414 164, 396 146, 374 160 C 348 176, 342 222, 372 240 " +
        "C 406 260, 460 204, 494 128 C 512 82, 504 56, 486 64 " +
        "C 464 74, 452 140, 452 204 C 452 242, 482 250, 514 222 " +
        "C 548 192, 580 132, 592 86 C 600 56, 582 50, 566 68 " +
        "C 544 92, 534 164, 538 214 C 542 246, 576 248, 606 218 " +
        "C 632 192, 650 160, 682 160 C 712 160, 724 190, 712 222 " +
        "C 696 248, 656 250, 642 224 C 630 198, 648 162, 680 162 " +
        "C 710 162, 724 190, 758 176"

private const val WELCOME_SVG_PATH =
    "M 68 174 C 78 202, 88 232, 108 230 C 126 228, 138 188, 144 166 " +
        "C 150 194, 160 232, 178 230 C 198 228, 210 186, 216 164 " +
        "C 230 186, 258 198, 280 182 C 296 170, 290 154, 272 162 " +
        "C 252 170, 246 210, 270 228 C 298 244, 342 198, 366 130 " +
        "C 380 92, 372 70, 358 78 C 340 86, 332 146, 334 200 " +
        "C 336 234, 362 240, 388 214 C 410 192, 424 164, 448 162 " +
        "C 464 160, 468 172, 456 176 C 434 164, 410 190, 416 216 " +
        "C 422 242, 456 238, 480 212 C 500 190, 514 162, 540 162 " +
        "C 566 162, 574 188, 564 216 C 552 240, 518 240, 508 218 " +
        "C 498 194, 512 164, 538 164 C 562 164, 576 184, 592 182 " +
        "C 602 170, 616 160, 628 166 C 640 172, 634 210, 630 228 " +
        "C 640 194, 658 160, 676 164 C 690 168, 684 210, 680 228 " +
        "C 690 194, 712 160, 730 166 C 744 172, 736 212, 744 226 " +
        "C 756 242, 790 220, 806 190 C 818 168, 806 154, 788 164 " +
        "C 770 174, 766 214, 790 230 C 810 242, 834 224, 848 208"

// Exact sequence timings from specification (seconds)
private const val HELLO_WRITE_SEC = 3.60f
private const val HELLO_HOLD_SEC = 1.80f
private const val WORD_FADE_SEC = 0.75f
private const val GAP_AFTER_HELLO_SEC = 0.22f
private const val WELCOME_WRITE_SEC = 4.60f
private const val WELCOME_HOLD_SEC = 2.00f
private const val GAP_AFTER_WELCOME_SEC = 0.28f

private const val HELLO_END_WRITE = HELLO_WRITE_SEC
private const val HELLO_END_HOLD = HELLO_END_WRITE + HELLO_HOLD_SEC
private const val HELLO_END_FADE = HELLO_END_HOLD + WORD_FADE_SEC
private const val WELCOME_START = HELLO_END_FADE + GAP_AFTER_HELLO_SEC
private const val WELCOME_END_WRITE = WELCOME_START + WELCOME_WRITE_SEC
private const val WELCOME_END_HOLD = WELCOME_END_WRITE + WELCOME_HOLD_SEC
private const val WELCOME_END_FADE = WELCOME_END_HOLD + WORD_FADE_SEC
private const val FULL_CYCLE_SEC = WELCOME_END_FADE + GAP_AFTER_WELCOME_SEC

private object LiquidGlassGreetingAssets {
    val helloPath: AndroidPath by lazy {
        PathParser().parsePathString(HELLO_SVG_PATH).toPath().asAndroidPath()
    }
    val welcomePath: AndroidPath by lazy {
        PathParser().parsePathString(WELCOME_SVG_PATH).toPath().asAndroidPath()
    }
    val helloLength: Float by lazy {
        PathMeasure(helloPath, false).length.takeIf { it > 0f } ?: 2400f
    }
    val welcomeLength: Float by lazy {
        PathMeasure(welcomePath, false).length.takeIf { it > 0f } ?: 2400f
    }
    val filmGrainShader: BitmapShader by lazy {
        val size = 180
        val pixels = IntArray(size * size)
        val rng = Random(20261213)
        for (i in pixels.indices) {
            val v = rng.nextInt(256)
            pixels[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
}

private fun easeInOutCubic(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return if (x < 0.5f) {
        4f * x * x * x
    } else {
        1f - (-2f * x + 2f).pow(3) / 2f
    }
}

private fun easeOutExpoSmooth(t: Float): Float {
    // Matches cubic-bezier(0.22, 1, 0.36, 1)
    val x = t.coerceIn(0f, 1f)
    return 1f - (1f - x).pow(3.2f)
}

private fun easeRipple(t: Float): Float {
    // Matches cubic-bezier(0.16, 1, 0.3, 1)
    val x = t.coerceIn(0f, 1f)
    return 1f - (1f - x).pow(4.2f)
}

private fun smoothWave01(timeSec: Float, periodSec: Float): Float {
    val p = (timeSec % periodSec) / periodSec
    return (1f - cos(p * 2f * PI.toFloat())) * 0.5f
}

/**
 * Full-screen Apple Liquid Glass "hello" & "welcome" deep olive green studio animation
 * shown after Login and Sign Up. Continuously loops "hello" -> "welcome", fades in
 * "Press anywhere to continue" right after the first "hello" + "welcome" completes,
 * and smoothly opens the Home page when the user taps anywhere.
 */
@Composable
fun Ps5WelcomeOverlay(
    displayName: String,
    username: String,
    isNewAccount: Boolean,
    onFinished: () -> Unit
) {
    // Suppress unused parameter lints while keeping existing call-site signature stable
    @Suppress("UNUSED_VARIABLE")
    val unusedMetadata = displayName.length + username.length + (if (isNewAccount) 1 else 0)

    val view = LocalView.current
    val scope = rememberCoroutineScope()

    // Ensure truly transparent edge-to-edge status & navigation bars with crisp white icons
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            window.statusBarColor = AndroidColor.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = AndroidColor.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
        }
        onDispose {
            if (controller != null) {
                if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
                if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
            }
        }
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    var promptRevealed by remember { mutableStateOf(false) }
    var promptRevealTimeSec by remember { mutableFloatStateOf(0f) }
    var dismissing by remember { mutableStateOf(false) }
    var tapRipplePos by remember { mutableStateOf<Offset?>(null) }
    var tapRippleStartSec by remember { mutableFloatStateOf(-10f) }

    val masterAlpha = remember { Animatable(0f) }

    // Continuous 60fps clock
    LaunchedEffect(Unit) {
        launch {
            masterAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
            )
        }
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val elapsed = (now - startNanos) / 1_000_000_000f
                timeSec = elapsed
                if (!promptRevealed && elapsed >= WELCOME_END_FADE) {
                    promptRevealed = true
                    promptRevealTimeSec = elapsed
                }
            }
        }
    }

    // Reusable native Paint & Path objects for zero-allocation 60fps Liquid Glass rendering
    val helloMeasure = remember { PathMeasure(LiquidGlassGreetingAssets.helloPath, false) }
    val welcomeMeasure = remember { PathMeasure(LiquidGlassGreetingAssets.welcomePath, false) }
    val segmentPath = remember { AndroidPath() }
    val filmGrainPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LiquidGlassGreetingAssets.filmGrainShader
            alpha = (255 * 0.045f).toInt()
        }
    }
    val shadowPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 21f
            color = AndroidColor.argb((255 * 0.58f).toInt(), 6, 10, 3)
            maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL)
        }
    }
    val causticPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 26f
            color = AndroidColor.argb((255 * 0.28f).toInt(), 205, 240, 150)
            maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL)
        }
    }
    val glassBodyPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 19f
            shader = LinearGradient(
                0f, 45f, 0f, 255f,
                intArrayOf(
                    AndroidColor.argb((255 * 0.58f).toInt(), 255, 255, 255),
                    AndroidColor.argb((255 * 0.28f).toInt(), 235, 248, 215),
                    AndroidColor.argb((255 * 0.20f).toInt(), 210, 232, 175),
                    AndroidColor.argb((255 * 0.44f).toInt(), 255, 255, 255)
                ),
                floatArrayOf(0f, 0.45f, 0.75f, 1f),
                Shader.TileMode.CLAMP
            )
        }
    }
    val domeGlossPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 16f
            shader = LinearGradient(
                0f, 60f, 0f, 255f,
                intArrayOf(
                    AndroidColor.argb((255 * 0.55f).toInt(), 255, 255, 255),
                    AndroidColor.argb((255 * 0.16f).toInt(), 255, 255, 255),
                    AndroidColor.argb(0, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
    }
    val bevelOuterPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 20.5f
            shader = LinearGradient(
                0f, 0f, 920f, 340f,
                intArrayOf(
                    AndroidColor.argb((255 * 0.98f).toInt(), 255, 255, 255),
                    AndroidColor.argb((255 * 0.45f).toInt(), 230, 248, 200),
                    AndroidColor.argb((255 * 0.82f).toInt(), 255, 255, 255)
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
    }
    val bevelInnerKnockoutPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 16.8f
            color = AndroidColor.BLACK
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
    }
    val sheenPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 19f
        }
    }

    // Current loop word state: "hello" -> "welcome" -> repeat
    val cycleTime = timeSec % FULL_CYCLE_SEC
    val isHelloActive = cycleTime < HELLO_END_FADE
    val isWelcomeActive = cycleTime >= WELCOME_START && cycleTime < WELCOME_END_FADE

    val activeMeasure: PathMeasure?
    val activeTotalLen: Float
    val activeDrawProgress: Float
    val activeWordAlpha: Float

    when {
        isHelloActive -> {
            activeMeasure = helloMeasure
            activeTotalLen = LiquidGlassGreetingAssets.helloLength
            activeDrawProgress = easeInOutCubic((cycleTime / HELLO_WRITE_SEC).coerceIn(0f, 1f))
            activeWordAlpha = if (cycleTime <= HELLO_END_HOLD) {
                1f
            } else {
                1f - easeOutExpoSmooth(((cycleTime - HELLO_END_HOLD) / WORD_FADE_SEC).coerceIn(0f, 1f))
            }
        }
        isWelcomeActive -> {
            val wt = cycleTime - WELCOME_START
            activeMeasure = welcomeMeasure
            activeTotalLen = LiquidGlassGreetingAssets.welcomeLength
            activeDrawProgress = easeInOutCubic((wt / WELCOME_WRITE_SEC).coerceIn(0f, 1f))
            activeWordAlpha = if (wt <= WELCOME_WRITE_SEC + WELCOME_HOLD_SEC) {
                1f
            } else {
                1f - easeOutExpoSmooth(((wt - (WELCOME_WRITE_SEC + WELCOME_HOLD_SEC)) / WORD_FADE_SEC).coerceIn(0f, 1f))
            }
        }
        else -> {
            activeMeasure = null
            activeTotalLen = 0f
            activeDrawProgress = 0f
            activeWordAlpha = 0f
        }
    }

    // Bottom prompt fade-in (1.1s) + continuous breathing (3.2s: 0.62 <-> 0.98)
    val promptAlpha: Float
    val promptTranslateYDp: Float
    if (promptRevealed) {
        val elapsedSinceReveal = (timeSec - promptRevealTimeSec).coerceAtLeast(0f)
        if (elapsedSinceReveal < 1.1f) {
            val p = easeOutExpoSmooth(elapsedSinceReveal / 1.1f)
            promptAlpha = p
            promptTranslateYDp = 10f * (1f - p)
        } else {
            val breathWave = smoothWave01(elapsedSinceReveal - 1.1f, 3.2f)
            promptAlpha = 0.62f + (0.98f - 0.62f) * breathWave
            promptTranslateYDp = 0f
        }
    } else {
        promptAlpha = 0f
        promptTranslateYDp = 10f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = masterAlpha.value }
            .background(Color(0xFF111608))
            .pointerInput(promptRevealed, dismissing) {
                detectTapGestures { tapOffset ->
                    if (!promptRevealed || dismissing) return@detectTapGestures
                    dismissing = true
                    tapRipplePos = tapOffset
                    tapRippleStartSec = timeSec
                    scope.launch {
                        delay(180L)
                        masterAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = 380,
                                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                            )
                        )
                        onFinished()
                    }
                }
            }
            .testTag("ps5_welcome_overlay")
    ) {
        // 1. Deep Olive Green Studio Backdrop + 4 Drifting Ambient Light Orbs + Film Grain + Tap Ripple
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawOliveStudioBackdrop(timeSec = timeSec, filmGrainPaint = filmGrainPaint)

            // Expanding translucent liquid-glass ripple on tap
            val rippleCenter = tapRipplePos
            if (rippleCenter != null) {
                val rElapsed = timeSec - tapRippleStartSec
                if (rElapsed in 0f..0.85f) {
                    val rp = easeRipple(rElapsed / 0.85f)
                    val radius = (13.dp.toPx()) * (0.4f + 15.6f * rp)
                    val rAlpha = (0.96f * (1f - rp)).coerceIn(0f, 1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.00f to Color.White.copy(alpha = 0.24f * rAlpha),
                            0.55f to Color(0xFFD7F8AF).copy(alpha = 0.10f * rAlpha),
                            0.75f to Color.Transparent,
                            center = rippleCenter,
                            radius = radius.coerceAtLeast(1f)
                        ),
                        radius = radius,
                        center = rippleCenter
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.80f * rAlpha),
                        radius = radius,
                        center = rippleCenter,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }

        // 2. Centered Bold Apple-Style 6-Layer Liquid Glass Cursive SVG Stage (920x340, overflow visible)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val measure = activeMeasure
            if (measure != null && activeDrawProgress > 0.001f && activeWordAlpha > 0.005f) {
                val stageWidth = minOf(size.width * 0.92f, 940.dp.toPx())
                val stageHeight = stageWidth * (340f / 920f)
                val scale = stageWidth / 920f
                val ox = (size.width - stageWidth) * 0.5f
                val oy = (size.height - stageHeight) * 0.5f

                segmentPath.rewind()
                measure.getSegment(0f, activeTotalLen * activeDrawProgress, segmentPath, true)
                // Android hardware-accelerated Canvas quirk fix for PathMeasure.getSegment
                segmentPath.rLineTo(0f, 0f)

                val sheenPhase = (timeSec % 4.4f) / 4.4f
                val sheenTx = -380f + (1100f - (-380f)) * sheenPhase
                sheenPaint.shader = LinearGradient(
                    sheenTx, 0f, sheenTx + 320f, 140f,
                    intArrayOf(
                        AndroidColor.argb(0, 255, 255, 255),
                        AndroidColor.argb((255 * 0.65f).toInt(), 255, 255, 255),
                        AndroidColor.argb(0, 255, 255, 255)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )

                drawIntoCanvas { canvas ->
                    val nc = canvas.nativeCanvas
                    val wordLayerAlpha = (activeWordAlpha * 255f).toInt().coerceIn(0, 255)
                    val masterLayer = nc.saveLayerAlpha(0f, 0f, size.width, size.height, wordLayerAlpha)
                    nc.translate(ox, oy)
                    nc.scale(scale, scale)

                    // Layer 1: Floating 3D Shadow (translate 0, 14)
                    nc.save()
                    nc.translate(0f, 14f)
                    nc.drawPath(segmentPath, shadowPaint)
                    nc.restore()

                    // Layer 2: Warm Olive Caustic Glow (translate 0, 5)
                    nc.save()
                    nc.translate(0f, 5f)
                    nc.drawPath(segmentPath, causticPaint)
                    nc.restore()

                    // Layer 3: Bright Frosted Liquid Glass Body (stroke-width 19)
                    nc.drawPath(segmentPath, glassBodyPaint)

                    // Layer 4: 3D Rounded Wet-Glass Upper Dome Gloss (translate 0, -2, stroke-width 16)
                    nc.save()
                    nc.translate(0f, -2f)
                    nc.drawPath(segmentPath, domeGlossPaint)
                    nc.restore()

                    // Layer 5: True Hollow Perimeter-Only Glass Bevel Rim (outer 20.5 - inner 16.8 knockout)
                    val rimLayer = nc.saveLayer(-40f, -40f, 960f, 380f, null)
                    nc.drawPath(segmentPath, bevelOuterPaint)
                    nc.drawPath(segmentPath, bevelInnerKnockoutPaint)
                    nc.restoreToCount(rimLayer)

                    // Layer 6: Sweeping Diagonal Liquid-Glass Sheen (stroke-width 19)
                    nc.drawPath(segmentPath, sheenPaint)

                    nc.restoreToCount(masterLayer)
                }
            }
        }

        // 3. Bottom Apple-Style Frosted Liquid-Glass "Press anywhere to continue" Prompt
        if (promptAlpha > 0.005f) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 34.dp)
                    .graphicsLayer {
                        alpha = promptAlpha
                        translationY = promptTranslateYDp.dp.toPx()
                    }
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.White.copy(alpha = 0.05f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.20f)
                            )
                        ),
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 24.dp, vertical = 10.dp)
                    .testTag("welcome_press_anywhere_prompt")
            ) {
                Text(
                    text = "Press anywhere to continue",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.5.sp,
                    color = Color.White.copy(alpha = 0.92f)
                )
            }
        }
    }
}

private fun DrawScope.drawOliveStudioBackdrop(
    timeSec: Float,
    filmGrainPaint: Paint
) {
    val w = size.width
    val h = size.height

    // Base deep olive fill (#111608)
    drawRect(color = Color(0xFF111608))

    // Radial gradient 1: ellipse 75% 65% at 50% 38%, #2E3A1B 0%, #1D2510 52%, #111608 100%
    withTransform({
        translate(w * 0.50f, h * 0.38f)
        scale(1f, (h * 0.65f) / (w * 0.75f).coerceAtLeast(1f), pivot = Offset.Zero)
    }) {
        val rx = (w * 0.75f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to Color(0xFF2E3A1B),
                0.52f to Color(0xFF1D2510),
                1.00f to Color(0xFF111608),
                center = Offset.Zero,
                radius = rx
            ),
            radius = rx,
            center = Offset.Zero
        )
    }

    // Radial gradient 2: circle at 22% 24%, rgba(165, 190, 100, 0.16) 0%, transparent 55%
    val r2 = size.maxDimension * 0.55f
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color(0xFFA5BE64).copy(alpha = 0.16f),
            1.00f to Color.Transparent,
            center = Offset(w * 0.22f, h * 0.24f),
            radius = r2
        ),
        radius = r2,
        center = Offset(w * 0.22f, h * 0.24f)
    )

    // Radial gradient 3: circle at 78% 76%, rgba(10, 14, 5, 0.72) 0%, transparent 62%
    val r3 = size.maxDimension * 0.62f
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color(0xFF0A0E05).copy(alpha = 0.72f),
            1.00f to Color.Transparent,
            center = Offset(w * 0.78f, h * 0.76f),
            radius = r3
        ),
        radius = r3,
        center = Offset(w * 0.78f, h * 0.76f)
    )

    // 4 large slow-drifting ambient studio light orbs (smooth blurred radial falloff)
    // Orb 1: orb-sage (14s)
    val pSage = smoothWave01(timeSec, 14f)
    drawAmbientOrb(
        cx = w * 0.18f + minOf(w * 0.68f, 760.dp.toPx()) * 0.5f + 36.dp.toPx() * pSage,
        cy = h * 0.26f + minOf(h * 0.44f, 420.dp.toPx()) * 0.5f - 22.dp.toPx() * pSage,
        rx = minOf(w * 0.68f, 760.dp.toPx()) * 0.65f * (0.96f + 0.10f * pSage),
        ry = minOf(h * 0.44f, 420.dp.toPx()) * 0.65f * (0.96f + 0.10f * pSage),
        centerColor = Color(0xFF7C9A46).copy(alpha = 0.42f * (0.85f + 0.15f * pSage)),
        midColor = Color(0xFF7C9A46).copy(alpha = 0.12f * (0.85f + 0.15f * pSage)),
        midStop = 0.55f
    )

    // Orb 2: orb-gold (16s)
    val pGold = smoothWave01(timeSec, 16f)
    val goldW = minOf(w * 0.54f, 620.dp.toPx())
    val goldH = minOf(h * 0.40f, 380.dp.toPx())
    drawAmbientOrb(
        cx = w * 0.90f - goldW * 0.5f - 44.dp.toPx() * pGold,
        cy = h * 0.08f + goldH * 0.5f + 28.dp.toPx() * pGold,
        rx = goldW * 0.65f * (1.0f + 0.08f * pGold),
        ry = goldH * 0.65f * (1.0f + 0.08f * pGold),
        centerColor = Color(0xFFA5BE64).copy(alpha = 0.34f * (0.78f + 0.20f * pGold)),
        midColor = Color(0xFFA5BE64).copy(alpha = 0.08f * (0.78f + 0.20f * pGold)),
        midStop = 0.58f
    )

    // Orb 3: orb-lime (18s)
    val pLime = smoothWave01(timeSec, 18f)
    val limeW = minOf(w * 0.56f, 640.dp.toPx())
    val limeH = minOf(h * 0.36f, 340.dp.toPx())
    drawAmbientOrb(
        cx = w * 0.12f + limeW * 0.5f + 42.dp.toPx() * pLime,
        cy = h * 0.90f - limeH * 0.5f - 26.dp.toPx() * pLime,
        rx = limeW * 0.65f * (1.0f + 0.07f * pLime),
        ry = limeH * 0.65f * (1.0f + 0.07f * pLime),
        centerColor = Color(0xFFC9DF8A).copy(alpha = 0.28f * (0.74f + 0.21f * pLime)),
        midColor = Color(0xFFA5BE64).copy(alpha = 0.08f * (0.74f + 0.21f * pLime)),
        midStop = 0.56f
    )

    // Orb 4: orb-core (13s)
    val pCore = smoothWave01(timeSec, 13f)
    val coreW = minOf(w * 0.72f, 800.dp.toPx())
    val coreH = minOf(h * 0.26f, 260.dp.toPx())
    drawAmbientOrb(
        cx = w * 0.14f + coreW * 0.5f + (-28f + 60f * pCore).dp.toPx(),
        cy = h * 0.38f + coreH * 0.5f + (10f - 22f * pCore).dp.toPx(),
        rx = coreW * 0.66f * (0.97f + 0.08f * pCore),
        ry = coreH * 0.72f * (0.97f + 0.08f * pCore),
        centerColor = Color(0xFFC9DF8A).copy(alpha = 0.26f * (0.72f + 0.28f * pCore)),
        midColor = Color(0xFF7C9A46).copy(alpha = 0.18f * (0.72f + 0.28f * pCore)),
        midStop = 0.52f,
        rotationDeg = -5f + 3f * pCore
    )

    // Subtle fine studio film grain overlay (opacity 0.045)
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawRect(0f, 0f, w, h, filmGrainPaint)
    }
}

private fun DrawScope.drawAmbientOrb(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    centerColor: Color,
    midColor: Color,
    midStop: Float,
    rotationDeg: Float = 0f
) {
    val safeRx = rx.coerceAtLeast(1f)
    val safeRy = ry.coerceAtLeast(1f)
    withTransform({
        translate(cx, cy)
        if (abs(rotationDeg) > 0.01f) rotate(rotationDeg, pivot = Offset.Zero)
        scale(1f, safeRy / safeRx, pivot = Offset.Zero)
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to centerColor,
                midStop to midColor,
                1.00f to Color.Transparent,
                center = Offset.Zero,
                radius = safeRx
            ),
            radius = safeRx,
            center = Offset.Zero
        )
    }
}
