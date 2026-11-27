package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppIconManager
import com.example.ui.theme.UChatAppIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class WelcomeParticle(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val speed: Float,
    val driftPhase: Float,
    val twinkleSpeed: Float,
    val isGold: Boolean,
    val depth: Float
)

/**
 * Full-screen PS5-inspired cinematic login welcome sequence:
 * sweeping luminous light waves, golden/emerald stardust particle field,
 * expanding halo pulse, orbital UChat emblem bloom, and smooth scale-through dissolve.
 */
@Composable
fun Ps5WelcomeOverlay(
    displayName: String,
    username: String,
    isNewAccount: Boolean,
    onFinished: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val activeAppIcon by AppIconManager.currentIcon.collectAsStateWithLifecycle()
    val accentPrimary = if (activeAppIcon == UChatAppIcon.DEFAULT) {
        MaterialTheme.colorScheme.primary
    } else {
        activeAppIcon.highlightColor
    }
    val cleanName = remember(displayName, username) {
        displayName.trim().ifBlank { username.trim().ifBlank { "UChat User" } }
    }
    val cleanHandle = remember(username) {
        username.trim().removePrefix("@")
    }

    // Deterministic luminous stardust field (72 golden + emerald motes)
    val particles = remember {
        val rng = Random(20261127)
        List(72) { idx ->
            val depth = 0.35f + rng.nextFloat() * 0.65f
            WelcomeParticle(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radiusDp = (1.1f + rng.nextFloat() * 2.5f) * depth,
                speed = (0.04f + rng.nextFloat() * 0.11f) * depth,
                driftPhase = rng.nextFloat() * (2f * PI).toFloat(),
                twinkleSpeed = 1.4f + rng.nextFloat() * 3.0f,
                isGold = idx % 3 != 0, // PS5 signature warm gold paired with UChat emerald
                depth = depth
            )
        }
    }

    val masterAlpha = remember { Animatable(0f) }
    val exitScale = remember { Animatable(1f) }
    val bgGlowProgress = remember { Animatable(0f) }
    val pulseRingProgress = remember { Animatable(0f) }
    val emblemAlpha = remember { Animatable(0f) }
    val emblemScale = remember { Animatable(0.72f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(28f) }
    val barProgress = remember { Animatable(0f) }

    var canSkip by remember { mutableStateOf(false) }
    var dismissing by remember { mutableStateOf(false) }

    val infinite = rememberInfiniteTransition(label = "ps5_ambient")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val shimmerShift by infinite.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val particleClock by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_clock"
    )

    fun triggerSmoothDismiss() {
        if (dismissing) return
        dismissing = true
        scope.launch {
            launch {
                exitScale.animateTo(
                    targetValue = 1.08f,
                    animationSpec = tween(durationMillis = 560, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                )
            }
            masterAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
            onFinished()
        }
    }

    LaunchedEffect(Unit) {
        // Phase 1: Silk abyssal fade-in & background atmospheric bloom
        launch {
            masterAlpha.animateTo(1f, animationSpec = tween(320, easing = FastOutSlowInEasing))
        }
        launch {
            bgGlowProgress.animateTo(1f, animationSpec = tween(1200, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
        }
        launch {
            delay(220L)
            pulseRingProgress.animateTo(1f, animationSpec = tween(1500, easing = CubicBezierEasing(0.12f, 0.85f, 0.25f, 1f)))
        }

        // Phase 2: Central UChat emblem bloom
        launch {
            delay(300L)
            launch { emblemAlpha.animateTo(1f, animationSpec = tween(680, easing = FastOutSlowInEasing)) }
            emblemScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(860, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f))
            )
        }

        // Phase 3: PS5-style typography rise & light-bar sweep
        launch {
            delay(820L)
            launch { textAlpha.animateTo(1f, animationSpec = tween(700, easing = FastOutSlowInEasing)) }
            launch {
                textOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(760, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f))
                )
            }
            barProgress.animateTo(1f, animationSpec = tween(1900, easing = CubicBezierEasing(0.25f, 0.8f, 0.25f, 1f)))
        }

        delay(1050L)
        canSkip = true

        delay(1900L)
        triggerSmoothDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = masterAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(Color(0xFF020608))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (canSkip) triggerSmoothDismiss()
            }
            .testTag("ps5_welcome_overlay")
    ) {
        // Atmospheric PS5 sweeping silk waves, golden/emerald stardust, and expanding halo pulse
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.44f
            val glow = bgGlowProgress.value

            // Deep cinematic radial backdrop
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0E3824).copy(alpha = 0.72f * glow),
                        Color(0xFF06161B).copy(alpha = 0.88f * glow),
                        Color(0xFF020508)
                    ),
                    center = Offset(cx, cy),
                    radius = size.maxDimension * 0.82f
                )
            )

            // Secondary warm PS5 golden rim aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFF6D58E).copy(alpha = 0.14f * glow),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.78f, h * 0.24f),
                    radius = size.minDimension * 0.65f
                ),
                radius = size.minDimension * 0.65f,
                center = Offset(w * 0.78f, h * 0.24f),
                blendMode = BlendMode.Plus
            )

            // 5 PS5-style flowing silk light ribbons undulating across the canvas
            val ribbonColors = listOf(
                accentPrimary.copy(alpha = 0.28f * glow),
                Color(0xFF00E5C4).copy(alpha = 0.22f * glow),
                Color(0xFFF7D794).copy(alpha = 0.24f * glow),
                accentPrimary.copy(alpha = 0.18f * glow),
                Color(0xFF9DF7C7).copy(alpha = 0.16f * glow)
            )
            ribbonColors.forEachIndexed { idx, ribbonColor ->
                val bandOffset = (idx - 2) * (h * 0.068f)
                val phase = wavePhase + idx * 0.95f
                val amp = h * (0.045f + idx * 0.011f)
                val path = Path().apply {
                    val startY = h * 0.52f + bandOffset + sin(phase) * amp
                    moveTo(-w * 0.15f, startY)
                    cubicTo(
                        w * 0.22f,
                        h * 0.34f + bandOffset + cos(phase * 0.9f) * amp * 1.4f,
                        w * 0.68f,
                        h * 0.68f + bandOffset - sin(phase * 1.1f) * amp * 1.3f,
                        w * 1.15f,
                        h * 0.42f + bandOffset + cos(phase) * amp
                    )
                }
                // Wide ambient glow stroke
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, ribbonColor, Color.Transparent)
                    ),
                    style = Stroke(width = (18.dp.toPx() - idx * 2.dp.toPx()).coerceAtLeast(6.dp.toPx()), cap = StrokeCap.Round),
                    blendMode = BlendMode.Plus
                )
                // Crisp inner silk filament
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, ribbonColor.copy(alpha = (ribbonColor.alpha * 1.9f).coerceAtMost(0.75f)), Color.Transparent)
                    ),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                    blendMode = BlendMode.Plus
                )
            }

            // Floating 3D-depth stardust particle field (signature PS5 gold + emerald)
            particles.forEach { p ->
                val yProg = ((p.yFrac - particleClock * p.speed * 4.5f) % 1f + 1f) % 1f
                val xDrift = sin(wavePhase + p.driftPhase) * 14.dp.toPx() * p.depth
                val px = p.xFrac * w + xDrift
                val py = yProg * h
                val twinkle = 0.35f + 0.65f * ((sin(wavePhase * p.twinkleSpeed + p.driftPhase) + 1f) * 0.5f)
                val baseColor = if (p.isGold) Color(0xFFFFE29A) else accentPrimary
                val rPx = p.radiusDp.dp.toPx()

                // Soft bokeh outer halo
                drawCircle(
                    color = baseColor.copy(alpha = 0.18f * twinkle * glow),
                    radius = rPx * 3.1f,
                    center = Offset(px, py),
                    blendMode = BlendMode.Plus
                )
                // Crisp bright core
                drawCircle(
                    color = Color.White.copy(alpha = 0.72f * twinkle * glow),
                    radius = rPx * 0.85f,
                    center = Offset(px, py),
                    blendMode = BlendMode.Plus
                )
            }

            // Expanding concentric energy halo pulse on emblem birth
            val ringP = pulseRingProgress.value
            if (ringP in 0.01f..0.99f) {
                val ringAlpha = (1f - ringP) * 0.55f
                val maxR = size.minDimension * 0.62f
                drawCircle(
                    color = accentPrimary.copy(alpha = ringAlpha),
                    radius = 44.dp.toPx() + maxR * ringP,
                    center = Offset(cx, cy),
                    style = Stroke(width = (3.5f * (1f - ringP) + 0.8f).dp.toPx()),
                    blendMode = BlendMode.Plus
                )
                drawCircle(
                    color = Color(0xFFF7D794).copy(alpha = ringAlpha * 0.65f),
                    radius = 28.dp.toPx() + maxR * 0.78f * ringP,
                    center = Offset(cx, cy),
                    style = Stroke(width = (2.dp.toPx() * (1f - ringP)).coerceAtLeast(0.6.dp.toPx())),
                    blendMode = BlendMode.Plus
                )
            }

            // Thin rotating orbital light ring around the emblem
            if (emblemAlpha.value > 0.02f) {
                val orbitR = 66.dp.toPx()
                rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                accentPrimary.copy(alpha = 0.8f * emblemAlpha.value),
                                Color(0xFFFFE29A).copy(alpha = 0.85f * emblemAlpha.value),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy)
                        ),
                        radius = orbitR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx()),
                        blendMode = BlendMode.Plus
                    )
                }
            }
        }

        // Foreground centered emblem + PS5 typography choreography
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.weight(0.95f))

            // Glassmorphic UChat Brand Emblem with luminous emerald core
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(112.dp)
                    .graphicsLayer {
                        alpha = emblemAlpha.value
                        scaleX = emblemScale.value
                        scaleY = emblemScale.value
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF123B26),
                                Color(0xFF0B2416)
                            )
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFFFE29A).copy(alpha = 0.65f),
                                accentPrimary.copy(alpha = 0.85f),
                                Color.White.copy(alpha = 0.25f)
                            )
                        ),
                        shape = CircleShape
                    )
            ) {
                if (activeAppIcon == UChatAppIcon.DEFAULT) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "UChat Logo",
                        modifier = Modifier.size(106.dp)
                    )
                } else {
                    Image(
                        painter = painterResource(id = activeAppIcon.previewRes),
                        contentDescription = "UChat ${activeAppIcon.displayName} Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(Modifier.height(34.dp))

            // PS5-Style Clean Minimal Welcome Greeting
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = textAlpha.value
                        translationY = textOffsetY.value.dp.toPx()
                    }
            ) {
                Text(
                    text = if (isNewAccount) "WELCOME TO UCHAT" else "WELCOME BACK",
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color(0xFFFFE29A).copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = cleanName,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )

                if (cleanHandle.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.border(
                            width = 1.dp,
                            color = accentPrimary.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(50)
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accentPrimary)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "@$cleanHandle",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1.05f))

            // Subtle PS5 bottom sweeping shimmer bar & hint
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 26.dp)
                    .alpha(textAlpha.value)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.56f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(barProgress.value.coerceIn(0f, 1f))
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        accentPrimary.copy(alpha = 0.4f),
                                        accentPrimary,
                                        Color(0xFFFFE29A)
                                    )
                                )
                            )
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = if (canSkip) "Tap anywhere to continue" else "Preparing your encrypted workspace...",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.2.sp
                    ),
                    color = Color.White.copy(alpha = 0.5f + 0.18f * (1f - kotlin.math.abs(shimmerShift - 0.5f)).coerceIn(0f, 1f)),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
