package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Blocks any tap, long-press, or drag on uncovered background regions of a full-screen overlay
 * from bleeding through to underlying screens (e.g., chat list or message bubbles).
 * Because children run [PointerEventPass.Main] before their parent, all interactive controls
 * inside the overlay continue working normally.
 */
fun Modifier.blockBackgroundTouches(): Modifier =
    this
        .semantics { isTraversalGroup = true }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    event.changes.forEach { it.consume() }
                }
            }
        }

/**
 * Zero-dependency real-time backdrop blur engine supporting ALL Android 8.0+ devices (API 26+):
 * - Android 12+ (API 31+): native GPU hardware [RenderEffect] blur via Compose GraphicsLayer.
 * - Android 8.0–11 (API 26–30): fast downsampled off-thread StackBlur rendered from the recorded
 *   Compose GraphicsLayer with bilinear upsampling for smooth frosted glass on older devices.
 *
 * IMPORTANT: Always apply [liquidGlassSource] to a SIBLING container behind [LiquidGlassSurface],
 * never an ancestor, to prevent recursive layer recording.
 */
@Stable
class LiquidGlassState internal constructor(
    internal val sourceLayer: GraphicsLayer?
) {
    internal var sourceOffsetInWindow by mutableStateOf(Offset.Zero)
    internal var sourceSizePx by mutableStateOf(IntSize.Zero)
    internal var hasRecorded by mutableStateOf(false)

    // Cross-version API 26–30 blurred bitmap snapshot
    internal var fallbackBlurredBitmap by mutableStateOf<ImageBitmap?>(null)
    internal var fallbackBlurredSizePx by mutableStateOf(IntSize.Zero)

    // Track active consumers so legacy blur loop consumes ZERO CPU when no glass surface is mounted
    internal var activeConsumers by mutableIntStateOf(0)
    internal val drawCounter = AtomicInteger(0)

    internal val supportsHardwareBlur: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && sourceLayer != null

    internal val supportsAnyRealBlur: Boolean
        get() = sourceLayer != null
}

@Composable
fun rememberLiquidGlassState(): LiquidGlassState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidGlassState(layer) }
}

/**
 * Records the live content (wallpaper, messages, emojis, contact cards) into [state]'s
 * GraphicsLayer so sibling [LiquidGlassSurface] overlays can sample and blur it live
 * on both Android 12+ (GPU RenderEffect) and Android 8–11 (downsampled StackBlur).
 */
fun Modifier.liquidGlassSource(state: LiquidGlassState): Modifier {
    val layer = state.sourceLayer ?: return this
    return this
        .onGloballyPositioned { coords ->
            state.sourceOffsetInWindow = coords.positionInWindow()
            state.sourceSizePx = coords.size
        }
        .drawWithContent {
            val recorded = runCatching {
                layer.record {
                    this@drawWithContent.drawContent()
                }
                true
            }.getOrDefault(false)
            if (recorded) {
                if (!state.hasRecorded) state.hasRecorded = true
                if (state.activeConsumers > 0 && !state.supportsHardwareBlur) {
                    state.drawCounter.incrementAndGet()
                }
                runCatching { drawLayer(layer) }.onFailure { drawContent() }
            } else {
                drawContent()
            }
        }
}

/**
 * Renders a clipped real-time blurred liquid glass surface sampling [glassState].
 * Works across Android 8.0–16+ (API 26+). Content inside [content] renders crisply
 * above the blurred backdrop, translucent tint, border, and specular highlights.
 */
@Composable
fun LiquidGlassSurface(
    glassState: LiquidGlassState?,
    shape: Shape,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 22.dp,
    tintColor: Color = Color(0x801C1C1E),
    fallbackTintColor: Color = Color(0xD21C1C1E),
    tintBrush: Brush? = null,
    borderWidth: Dp = 1.dp,
    borderColor: Color = Color.White.copy(alpha = 0.18f),
    borderBrush: Brush? = null,
    topHighlightColor: Color = Color.White.copy(alpha = 0.24f),
    leftHighlightColor: Color = Color.Transparent,
    highlightInset: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val hardwareBlur = glassState != null && glassState.supportsHardwareBlur
    val legacyBlurSupported = glassState != null && !hardwareBlur && glassState.supportsAnyRealBlur

    // Register active consumer lifecycle so legacy API 26–30 blur loop sleeps when unused
    DisposableEffect(glassState) {
        if (glassState != null) {
            glassState.activeConsumers += 1
        }
        onDispose {
            if (glassState != null) {
                glassState.activeConsumers = (glassState.activeConsumers - 1).coerceAtLeast(0)
            }
        }
    }

    // Legacy Android 8.0–11 (API 26–30) real backdrop blur loop (downsampled StackBlur on Default dispatcher)
    if (legacyBlurSupported && glassState != null) {
        val stackRadius = remember(blurRadius) {
            (blurRadius.value / 3.2f).roundToInt().coerceIn(5, 10)
        }
        LaunchedEffect(glassState, stackRadius) {
            val layer = glassState.sourceLayer ?: return@LaunchedEffect
            var lastProcessedDraw = -1
            var firstCapture = true
            while (glassState.activeConsumers > 0) {
                // Wait for the recorded frame to settle before reading pixels
                withFrameNanos { }
                val currentDraw = glassState.drawCounter.get()
                val sizeNow = glassState.sourceSizePx
                if (glassState.hasRecorded &&
                    sizeNow.width > 16 &&
                    sizeNow.height > 16 &&
                    (firstCapture || currentDraw != lastProcessedDraw)
                ) {
                    firstCapture = false
                    lastProcessedDraw = currentDraw
                    val rawImage = runCatching { layer.toImageBitmap() }.getOrNull()
                    if (rawImage != null) {
                        val blurred = withContext(Dispatchers.Default) {
                            runCatching {
                                buildDownsampledStackBlur(rawImage, radius = stackRadius)
                            }.getOrNull()
                        }
                        if (blurred != null) {
                            glassState.fallbackBlurredBitmap = blurred
                            glassState.fallbackBlurredSizePx = sizeNow
                        }
                    }
                }
                delay(96L)
            }
        }
    }

    val blurPx = remember(blurRadius, density) {
        with(density) { blurRadius.toPx().coerceAtLeast(1f) }
    }
    val composeBlurEffect = remember(blurPx, hardwareBlur) {
        if (hardwareBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                RenderEffect.createBlurEffect(
                    blurPx,
                    blurPx,
                    Shader.TileMode.CLAMP
                ).asComposeRenderEffect()
            }.getOrNull()
        } else {
            null
        }
    }

    val legacyBlurredBmp = if (legacyBlurSupported && glassState != null) {
        glassState.fallbackBlurredBitmap
    } else {
        null
    }
    val hasLiveBlur = composeBlurEffect != null || legacyBlurredBmp != null

    var overlayOffsetInWindow by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .clip(shape)
            .onGloballyPositioned { coords ->
                overlayOffsetInWindow = coords.positionInWindow()
            }
    ) {
        // Real-time GPU-blurred backdrop (Android 12+ / API 31+)
        if (composeBlurEffect != null && glassState != null) {
            val srcLayer = glassState.sourceLayer
            if (srcLayer != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            renderEffect = composeBlurEffect
                            clip = true
                            this.shape = shape
                        }
                        .drawBehind {
                            if (glassState.hasRecorded) {
                                val dx = overlayOffsetInWindow.x - glassState.sourceOffsetInWindow.x
                                val dy = overlayOffsetInWindow.y - glassState.sourceOffsetInWindow.y
                                translate(left = -dx, top = -dy) {
                                    runCatching { drawLayer(srcLayer) }
                                }
                            }
                        }
                )
            }
        } else if (legacyBlurredBmp != null && glassState != null) {
            // Downsampled StackBlur backdrop aligned to source coordinates (Android 8.0–11 / API 26–30)
            val srcSize = glassState.fallbackBlurredSizePx
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        if (srcSize.width > 0 && srcSize.height > 0) {
                            val dx = overlayOffsetInWindow.x - glassState.sourceOffsetInWindow.x
                            val dy = overlayOffsetInWindow.y - glassState.sourceOffsetInWindow.y
                            drawImage(
                                image = legacyBlurredBmp,
                                dstOffset = IntOffset((-dx).roundToInt(), (-dy).roundToInt()),
                                dstSize = srcSize,
                                filterQuality = FilterQuality.Medium
                            )
                        }
                    }
            )
        }

        // Translucent frosted tint, specular rim highlights, and border
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    when {
                        tintBrush != null && hasLiveBlur -> Modifier.background(tintBrush)
                        hasLiveBlur -> Modifier.background(tintColor)
                        else -> Modifier.background(fallbackTintColor)
                    }
                )
                .then(
                    if (borderBrush != null) {
                        Modifier.border(borderWidth, borderBrush, shape)
                    } else {
                        Modifier.border(borderWidth, borderColor, shape)
                    }
                )
                .drawBehind {
                    val insetPx = highlightInset.toPx().coerceAtMost(size.width * 0.4f)
                    if (topHighlightColor.alpha > 0.005f && size.width > insetPx * 2f) {
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    topHighlightColor,
                                    Color.Transparent
                                )
                            ),
                            start = Offset(insetPx, 0.8.dp.toPx()),
                            end = Offset(size.width - insetPx, 0.8.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    if (leftHighlightColor.alpha > 0.005f && size.height > insetPx * 2f) {
                        drawLine(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    leftHighlightColor,
                                    Color.Transparent,
                                    leftHighlightColor.copy(alpha = leftHighlightColor.alpha * 0.35f)
                                )
                            ),
                            start = Offset(0.8.dp.toPx(), insetPx),
                            end = Offset(0.8.dp.toPx(), size.height - insetPx),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
        )

        // Foreground controls / text rendered crisply above the blur
        content()
    }
}

/**
 * Downsamples [source] to ~196px max edge and runs an in-place StackBlur for silky smooth,
 * fast (<1ms) frosted glass on Android 8.0–11 devices without hardware RenderEffect.
 */
private fun buildDownsampledStackBlur(source: ImageBitmap, radius: Int): ImageBitmap? {
    val srcBmp = runCatching { source.asAndroidBitmap() }.getOrNull() ?: return null
    if (srcBmp.width <= 1 || srcBmp.height <= 1) return null

    val maxDim = 196f
    val scale = (maxDim / max(srcBmp.width, srcBmp.height).toFloat()).coerceIn(0.06f, 0.25f)
    val dstW = (srcBmp.width * scale).roundToInt().coerceAtLeast(16)
    val dstH = (srcBmp.height * scale).roundToInt().coerceAtLeast(16)

    // Ensure software ARGB_8888 bitmap for direct pixel access
    val swBmp = if (srcBmp.config == Bitmap.Config.HARDWARE) {
        srcBmp.copy(Bitmap.Config.ARGB_8888, false) ?: return null
    } else {
        srcBmp
    }
    val scaled = Bitmap.createScaledBitmap(swBmp, dstW, dstH, true)
    val mutable = if (scaled.isMutable && scaled.config == Bitmap.Config.ARGB_8888) {
        scaled
    } else {
        val copy = scaled.copy(Bitmap.Config.ARGB_8888, true) ?: run {
            if (swBmp !== srcBmp) swBmp.recycle()
            if (scaled !== swBmp) scaled.recycle()
            return null
        }
        if (scaled !== swBmp) scaled.recycle()
        copy
    }
    if (swBmp !== srcBmp && swBmp !== mutable) {
        swBmp.recycle()
    }

    stackBlurInPlace(mutable, radius.coerceIn(2, 12))
    return mutable.asImageBitmap()
}

/**
 * Fast O(W*H) StackBlur (Mario Klingemann algorithm) modifying [bitmap] pixels in-place.
 */
private fun stackBlurInPlace(bitmap: Bitmap, radius: Int) {
    if (radius < 1) return
    val w = bitmap.width
    val h = bitmap.height
    val wm = w - 1
    val hm = h - 1
    val wh = w * h
    val div = radius + radius + 1

    val pix = IntArray(wh)
    bitmap.getPixels(pix, 0, w, 0, 0, w, h)

    val r = IntArray(wh)
    val g = IntArray(wh)
    val b = IntArray(wh)
    val vmin = IntArray(max(w, h))

    var divsum = (div + 1) shr 1
    divsum *= divsum
    val dv = IntArray(256 * divsum) { it / divsum }

    val stack = Array(div) { IntArray(3) }
    val r1 = radius + 1

    var yw = 0
    var yi = 0

    for (y in 0 until h) {
        var rsum = 0; var gsum = 0; var bsum = 0
        var routsum = 0; var goutsum = 0; var boutsum = 0
        var rinsum = 0; var ginsum = 0; var binsum = 0

        for (i in -radius..radius) {
            val p = pix[yi + min(wm, max(i, 0))]
            val sir = stack[i + radius]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            val rbs = r1 - abs(i)
            rsum += sir[0] * rbs
            gsum += sir[1] * rbs
            bsum += sir[2] * rbs
            if (i > 0) {
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
            } else {
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
            }
        }
        var stackpointer = radius
        for (x in 0 until w) {
            r[yi] = dv[rsum]
            g[yi] = dv[gsum]
            b[yi] = dv[bsum]
            rsum -= routsum
            gsum -= goutsum
            bsum -= boutsum

            val stackstart = stackpointer - radius + div
            var sir = stack[stackstart % div]
            routsum -= sir[0]
            goutsum -= sir[1]
            boutsum -= sir[2]

            if (y == 0) vmin[x] = min(x + radius + 1, wm)
            val p = pix[yw + vmin[x]]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            rinsum += sir[0]
            ginsum += sir[1]
            binsum += sir[2]
            rsum += rinsum
            gsum += ginsum
            bsum += binsum

            stackpointer = (stackpointer + 1) % div
            sir = stack[stackpointer]
            routsum += sir[0]
            goutsum += sir[1]
            boutsum += sir[2]
            rinsum -= sir[0]
            ginsum -= sir[1]
            binsum -= sir[2]
            yi++
        }
        yw += w
    }

    for (x in 0 until w) {
        var rsum = 0; var gsum = 0; var bsum = 0
        var routsum = 0; var goutsum = 0; var boutsum = 0
        var rinsum = 0; var ginsum = 0; var binsum = 0
        var yp = -radius * w

        for (i in -radius..radius) {
            yi = max(0, yp) + x
            val sir = stack[i + radius]
            sir[0] = r[yi]
            sir[1] = g[yi]
            sir[2] = b[yi]
            val rbs = r1 - abs(i)
            rsum += r[yi] * rbs
            gsum += g[yi] * rbs
            bsum += b[yi] * rbs
            if (i > 0) {
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
            } else {
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
            }
            if (i < hm) yp += w
        }
        yi = x
        var stackpointer = radius
        for (y in 0 until h) {
            pix[yi] = (pix[yi] and -0x1000000) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
            rsum -= routsum
            gsum -= goutsum
            bsum -= boutsum

            val stackstart = stackpointer - radius + div
            var sir = stack[stackstart % div]
            routsum -= sir[0]
            goutsum -= sir[1]
            boutsum -= sir[2]

            if (x == 0) vmin[y] = min(y + r1, hm) * w
            val p = x + vmin[y]
            sir[0] = r[p]
            sir[1] = g[p]
            sir[2] = b[p]
            rinsum += sir[0]
            ginsum += sir[1]
            binsum += sir[2]
            rsum += rinsum
            gsum += ginsum
            bsum += binsum

            stackpointer = (stackpointer + 1) % div
            sir = stack[stackpointer]
            routsum += sir[0]
            goutsum += sir[1]
            boutsum += sir[2]
            rinsum -= sir[0]
            ginsum -= sir[1]
            binsum -= sir[2]
            yi += w
        }
    }

    bitmap.setPixels(pix, 0, w, 0, 0, w, h)
}
