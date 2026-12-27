package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Zero-dependency real-time backdrop blur engine built on Compose 1.7 GraphicsLayer +
 * Android 12+ (API 31) GPU RenderEffect. Falls back cleanly to a higher-opacity frosted
 * surface on API 24-30 and non-hardware canvases (e.g., Robolectric).
 *
 * IMPORTANT: Always apply [liquidGlassSource] to a SIBLING container behind [LiquidGlassSurface],
 * never an ancestor, to prevent recursive layer recording.
 */
@Stable
class LiquidGlassState internal constructor(
    internal val sourceLayer: GraphicsLayer?
) {
    internal var sourceOffsetInWindow by mutableStateOf(Offset.Zero)
    internal var hasRecorded by mutableStateOf(false)
    internal val supportsRealBlur: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && sourceLayer != null
}

@Composable
fun rememberLiquidGlassState(): LiquidGlassState {
    val layer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        rememberGraphicsLayer()
    } else {
        null
    }
    return remember(layer) { LiquidGlassState(layer) }
}

/**
 * Records the live content (wallpaper, messages, emojis, contact cards) into [state]'s
 * GPU GraphicsLayer so sibling [LiquidGlassSurface] overlays can sample and blur it live.
 */
fun Modifier.liquidGlassSource(state: LiquidGlassState): Modifier {
    val layer = state.sourceLayer ?: return this
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    return this
        .onGloballyPositioned { coords ->
            state.sourceOffsetInWindow = coords.positionInWindow()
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
                runCatching { drawLayer(layer) }.onFailure { drawContent() }
            } else {
                drawContent()
            }
        }
}

/**
 * Renders a clipped real-time blurred liquid glass surface sampling [glassState].
 * Content inside [content] renders crisply on top of the blurred backdrop, tint, sheen,
 * border, and top specular rim highlight.
 */
@Composable
fun LiquidGlassSurface(
    glassState: LiquidGlassState?,
    shape: Shape,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 22.dp,
    tintColor: Color = Color(0x8C1C1C1E),
    fallbackTintColor: Color = Color(0xDF1C1C1E),
    tintBrush: Brush? = null,
    borderWidth: Dp = 1.dp,
    borderColor: Color = Color.White.copy(alpha = 0.16f),
    borderBrush: Brush? = null,
    topHighlightColor: Color = Color.White.copy(alpha = 0.20f),
    leftHighlightColor: Color = Color.Transparent,
    highlightInset: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val realBlurAvailable = glassState != null && glassState.supportsRealBlur
    val blurPx = remember(blurRadius, density) {
        with(density) { blurRadius.toPx().coerceAtLeast(1f) }
    }
    val composeBlurEffect = remember(blurPx, realBlurAvailable) {
        if (realBlurAvailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
    var overlayOffsetInWindow by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .clip(shape)
            .onGloballyPositioned { coords ->
                overlayOffsetInWindow = coords.positionInWindow()
            }
    ) {
        // Real-time GPU-blurred slice of the live content underneath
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
        }

        // Translucent frosted tint, specular rim highlights, and border
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    when {
                        tintBrush != null && composeBlurEffect != null -> Modifier.background(tintBrush)
                        composeBlurEffect != null -> Modifier.background(tintColor)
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
