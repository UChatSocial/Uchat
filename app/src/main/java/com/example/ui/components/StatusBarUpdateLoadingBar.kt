package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.update.AppUpdateState

private val UpdateGreen = Color(0xFF22E584)
private val UpdateBlue = Color(0xFF2D9CFF)
private val UpdateViolet = Color(0xFF9B5CFF)

/**
 * Ultra-thin glowing Green -> Blue -> Violet gradient loading line pinned to the very top edge
 * of the Android status bar whenever an in-app update is actively checking, downloading, or
 * installing. Renders real-time animated progress during APK download (with a flowing gradient
 * and luminous leading tip) and a smooth indeterminate sweep while checking or installing.
 */
@Composable
fun StatusBarUpdateLoadingBar(
    updateState: AppUpdateState,
    modifier: Modifier = Modifier
) {
    val isUpdating = updateState is AppUpdateState.Checking ||
        updateState is AppUpdateState.Downloading ||
        updateState is AppUpdateState.Installing

    AnimatedVisibility(
        visible = isUpdating,
        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(360, easing = FastOutSlowInEasing)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_update_status_bar_loader")
    ) {
        val determinateProgress: Float? = when (updateState) {
            is AppUpdateState.Downloading -> {
                if (updateState.totalBytes > 0L && updateState.progress > 0f) {
                    updateState.progress.coerceIn(0.02f, 1f)
                } else {
                    null
                }
            }
            is AppUpdateState.Installing -> 1f
            else -> null
        }

        val smoothProgress by animateFloatAsState(
            targetValue = determinateProgress ?: 0f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            label = "update_bar_progress"
        )

        val infiniteTransition = rememberInfiniteTransition(label = "status_bar_update_gradient")
        val gradientShift by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "update_gradient_shift"
        )
        val indeterminateSweep by infiniteTransition.animateFloat(
            initialValue = -0.38f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "update_indeterminate_sweep"
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            val w = size.width
            if (w <= 0f) return@Canvas

            val barHeight = 4.5.dp.toPx()
            val glowHeight = 5.5.dp.toPx()
            val corner = CornerRadius(barHeight / 2f, barHeight / 2f)

            // Subtle translucent track line along the very top edge
            drawRect(
                color = Color.White.copy(alpha = 0.12f),
                topLeft = Offset.Zero,
                size = Size(w, barHeight)
            )

            // Continuously flowing Green -> Blue -> Violet spectrum
            val shiftPx = gradientShift * w
            val spectrumBrush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to UpdateGreen,
                    0.25f to UpdateBlue,
                    0.50f to UpdateViolet,
                    0.75f to UpdateBlue,
                    1.00f to UpdateGreen
                ),
                startX = -shiftPx,
                endX = w - shiftPx,
                tileMode = TileMode.Repeated
            )

            if (determinateProgress != null) {
                val fillW = (w * smoothProgress.coerceIn(0.02f, 1f)).coerceAtLeast(barHeight)

                // Soft feathered glow directly beneath the active gradient filament
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            UpdateBlue.copy(alpha = 0.42f),
                            Color.Transparent
                        ),
                        startY = barHeight,
                        endY = barHeight + glowHeight
                    ),
                    topLeft = Offset(0f, barHeight),
                    size = Size(fillW, glowHeight)
                )

                // Main crisp thickened Green -> Blue -> Violet loading bar
                drawRoundRect(
                    brush = spectrumBrush,
                    topLeft = Offset.Zero,
                    size = Size(fillW, barHeight),
                    cornerRadius = corner
                )

                // Luminous leading specular tip while actively downloading (< 100%)
                if (smoothProgress < 0.995f) {
                    val tipWidth = 22.dp.toPx().coerceAtMost(fillW)
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.72f)),
                            startX = (fillW - tipWidth).coerceAtLeast(0f),
                            endX = fillW
                        ),
                        topLeft = Offset((fillW - tipWidth).coerceAtLeast(0f), 0f),
                        size = Size(tipWidth, barHeight),
                        cornerRadius = corner
                    )
                }
            } else {
                // Indeterminate smooth gliding green-blue-violet light segment (checking / starting)
                val segWidth = w * 0.42f
                val segStart = indeterminateSweep * w
                val clampedStart = segStart.coerceIn(0f, w)
                val clampedEnd = (segStart + segWidth).coerceIn(0f, w)
                val visibleW = (clampedEnd - clampedStart).coerceAtLeast(0f)

                if (visibleW > 0f) {
                    val segmentBrush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.18f to UpdateGreen,
                            0.52f to UpdateBlue,
                            0.84f to UpdateViolet,
                            1.00f to Color.Transparent
                        ),
                        startX = segStart,
                        endX = segStart + segWidth
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                UpdateViolet.copy(alpha = 0.28f),
                                Color.Transparent
                            ),
                            startY = barHeight,
                            endY = barHeight + glowHeight
                        ),
                        topLeft = Offset(clampedStart, barHeight),
                        size = Size(visibleW, glowHeight)
                    )
                    drawRoundRect(
                        brush = segmentBrush,
                        topLeft = Offset(clampedStart, 0f),
                        size = Size(visibleW, barHeight),
                        cornerRadius = corner
                    )
                }
            }
        }
    }
}
