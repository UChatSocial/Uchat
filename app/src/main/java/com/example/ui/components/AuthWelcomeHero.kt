package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val WelcomeBgTop = Color(0xFFFBFFFC)
internal val WelcomeBgBottom = Color(0xFFF3FBF6)
internal val WelcomeGreenDeep = Color(0xFF0A6B41)
internal val WelcomeGreenVibrant = Color(0xFF07B153)
internal val WelcomeGreenBright = Color(0xFF20CE6D)
internal val WelcomeMintWaveLight = Color(0xFFD6F7E2)
internal val WelcomeMintWaveMid = Color(0xFFB3F0CA)

/**
 * Soft organic mint-green wave corners matching the bright UChat welcome layout.
 */
@Composable
fun WelcomeMintWavesBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(WelcomeBgTop, Color.White, WelcomeBgBottom)
            )
        )

        // Top-left outer pale mint wave
        val topOuter = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.44f, 0f)
            cubicTo(w * 0.34f, h * 0.085f, w * 0.14f, h * 0.075f, 0f, h * 0.175f)
            close()
        }
        drawPath(topOuter, color = WelcomeMintWaveLight.copy(alpha = 0.72f))

        // Top-left inner mint wave
        val topInner = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.34f, 0f)
            cubicTo(w * 0.25f, h * 0.062f, w * 0.09f, h * 0.055f, 0f, h * 0.135f)
            close()
        }
        drawPath(topInner, color = WelcomeMintWaveMid.copy(alpha = 0.75f))

        // Bottom-right outer pale mint wave
        val bottomOuter = Path().apply {
            moveTo(w, h)
            lineTo(w * 0.50f, h)
            cubicTo(w * 0.63f, h * 0.915f, w * 0.84f, h * 0.925f, w, h * 0.825f)
            close()
        }
        drawPath(bottomOuter, color = WelcomeMintWaveLight.copy(alpha = 0.72f))

        // Bottom-right inner mint wave
        val bottomInner = Path().apply {
            moveTo(w, h)
            lineTo(w * 0.62f, h)
            cubicTo(w * 0.72f, h * 0.942f, w * 0.89f, h * 0.945f, w, h * 0.875f)
            close()
        }
        drawPath(bottomInner, color = WelcomeMintWaveMid.copy(alpha = 0.75f))
    }
}

/**
 * Three playful emerald burst rays used beside "UChat" title and the Continue CTA.
 */
@Composable
fun EmeraldBurstRays(
    mirrored: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(width = 28.dp, height = 34.dp)
            .graphicsLayer { scaleX = if (mirrored) -1f else 1f }
    ) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 4.6.dp.toPx(), cap = StrokeCap.Round)

        drawLine(
            color = WelcomeGreenBright,
            start = Offset(w * 0.22f, h * 0.28f),
            end = Offset(w * 0.82f, h * 0.14f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
        drawLine(
            color = WelcomeGreenVibrant,
            start = Offset(w * 0.18f, h * 0.54f),
            end = Offset(w * 0.92f, h * 0.52f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
        drawLine(
            color = WelcomeGreenBright,
            start = Offset(w * 0.26f, h * 0.78f),
            end = Offset(w * 0.72f, h * 0.90f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Animated Welcome Hero illustration faithfully matching the UChat welcome mockup:
 * - Animated floating 3D emerald phone showcasing the ORIGINAL UChat logo
 * - Animated ringing golden notification bell with pulsing chime sparks
 * - Animated gliding origami paper plane
 * - Surrounding floating 3D chat bubble, happy emoji, heart bubble, and people icon
 */
@Composable
fun AnimatedUChatHeroScene(
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "uchat_welcome_hero")

    // 1. Phone levitation + gentle tilt breathing
    val phoneFloatY by infinite.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "phone_float_y"
    )
    val phoneTilt by infinite.animateFloat(
        initialValue = -5.5f,
        targetValue = -1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "phone_tilt"
    )
    val shadowScale by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shadow_scale"
    )

    // 2. Notification Bell playful periodic ring + chime rays
    val bellRingAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2600
                0f at 0
                16f at 140
                -15f at 280
                12f at 420
                -10f at 560
                6f at 680
                -3f at 780
                0f at 900
                0f at 2600
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "bell_ring"
    )
    val bellSparkAlpha by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2600
                0.2f at 0
                1.0f at 160
                0.85f at 520
                0.2f at 920
                0.2f at 2600
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "bell_spark"
    )

    // 3. Paper Plane smooth diagonal glide + banking tilt
    val planePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "plane_phase"
    )
    val planeOffsetX = cos(planePhase) * 9f
    val planeOffsetY = sin(planePhase) * 8f
    val planeTilt = -8f + sin(planePhase) * 7f

    // 4. Secondary surrounding floating icons
    val bubbleFloat by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bubble_float"
    )
    val emojiFloat by infinite.animateFloat(
        initialValue = 5f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emoji_float"
    )
    val starPulse by infinite.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "star_pulse"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(324.dp),
        contentAlignment = Alignment.Center
    ) {
        // Soft mint cloud backdrop + dashed motion trails + stars
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f

            // Soft organic cloud circles
            drawCircle(
                color = WelcomeMintWaveLight.copy(alpha = 0.58f),
                radius = 120.dp.toPx(),
                center = Offset(cx - 8.dp.toPx(), cy + 4.dp.toPx())
            )
            drawCircle(
                color = WelcomeMintWaveMid.copy(alpha = 0.34f),
                radius = 78.dp.toPx(),
                center = Offset(cx + 68.dp.toPx(), cy - 12.dp.toPx())
            )
            drawCircle(
                color = WelcomeMintWaveMid.copy(alpha = 0.28f),
                radius = 74.dp.toPx(),
                center = Offset(cx - 78.dp.toPx(), cy + 16.dp.toPx())
            )

            // Dashed flight orbits
            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
            drawArc(
                color = WelcomeGreenBright.copy(alpha = 0.34f),
                startAngle = 140f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(cx - 146.dp.toPx(), cy - 92.dp.toPx()),
                size = Size(165.dp.toPx(), 165.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx(), pathEffect = dash, cap = StrokeCap.Round)
            )
            drawArc(
                color = WelcomeGreenBright.copy(alpha = 0.36f),
                startAngle = -35f,
                sweepAngle = 115f,
                useCenter = false,
                topLeft = Offset(cx - 10.dp.toPx(), cy - 36.dp.toPx()),
                size = Size(158.dp.toPx(), 134.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx(), pathEffect = dash, cap = StrokeCap.Round)
            )

            // Decorative dots
            drawCircle(
                color = WelcomeGreenBright.copy(alpha = 0.48f),
                radius = 4.dp.toPx(),
                center = Offset(cx - 134.dp.toPx(), cy - 82.dp.toPx())
            )
            drawCircle(
                color = WelcomeGreenVibrant.copy(alpha = 0.85f),
                radius = 4.5.dp.toPx(),
                center = Offset(cx + 80.dp.toPx(), cy + 48.dp.toPx())
            )

            // Ground drop shadow under levitating phone
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF097B48).copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy + 122.dp.toPx()),
                    radius = 74.dp.toPx() * shadowScale
                ),
                topLeft = Offset(cx - 64.dp.toPx() * shadowScale, cy + 112.dp.toPx()),
                size = Size(128.dp.toPx() * shadowScale, 20.dp.toPx())
            )
        }

        // Top phone crown sparks
        Canvas(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(x = 34.dp, y = (16f + phoneFloatY * 0.5f).dp)
                .size(46.dp, 28.dp)
        ) {
            drawLine(
                color = WelcomeGreenVibrant,
                start = Offset(size.width * 0.24f, size.height * 0.85f),
                end = Offset(size.width * 0.14f, size.height * 0.24f),
                strokeWidth = 4.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = WelcomeGreenBright,
                start = Offset(size.width * 0.54f, size.height * 0.72f),
                end = Offset(size.width * 0.58f, size.height * 0.08f),
                strokeWidth = 4.4.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = WelcomeGreenBright,
                start = Offset(size.width * 0.78f, size.height * 0.86f),
                end = Offset(size.width * 0.94f, size.height * 0.44f),
                strokeWidth = 4.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Top-Left 3D Green Chat Bubble (...)
        ChatBubbleBadge(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(x = (-92).dp, y = (24f + bubbleFloat).dp)
                .rotate(-12f)
        )

        // Mid-Left Warm Happy Emoji
        HappyEmojiBadge(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = (-116).dp, y = (-12f + emojiFloat).dp)
        )

        // Small Gold Star Left
        GoldStarBadge(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = (-142).dp, y = 40.dp)
                .scale(starPulse)
        )

        // Bottom-Left Community People Icon
        PeopleGroupBadge(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(x = (-116).dp, y = (-42f + bubbleFloat * 0.7f).dp)
                .rotate(-8f)
        )

        // Top-Right White Heart Chat Bubble
        HeartBubbleBadge(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(x = 112.dp, y = (40f - bubbleFloat).dp)
                .rotate(10f)
        )

        // Center-Right ANIMATED Golden Notification Bell
        AnimatedNotificationBell(
            ringAngle = bellRingAngle,
            sparkAlpha = bellSparkAlpha,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = 116.dp, y = 2.dp)
        )

        // Bottom-Right ANIMATED Origami Paper Plane
        AnimatedPaperPlane(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(x = (106f + planeOffsetX).dp, y = (-34f + planeOffsetY).dp)
                .rotate(planeTilt)
        )

        // Small Gold Star Bottom-Right
        GoldStarBadge(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(x = 68.dp, y = (-16).dp)
                .scale(2f - starPulse)
        )

        // CENTERPIECE: ANIMATED 3D Emerald Smartphone with ORIGINAL UChat Logo!
        AnimatedSmartphoneWithOriginalLogo(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = phoneFloatY.dp)
                .rotate(phoneTilt)
        )
    }
}

@Composable
private fun AnimatedSmartphoneWithOriginalLogo(modifier: Modifier = Modifier) {
    // 3D depth chassis (emerald green bevel behind the front face)
    Box(modifier = modifier.size(width = 148.dp, height = 244.dp)) {
        // Right & bottom 3D extruded emerald body
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = 5.dp, y = 5.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF0A8F4A), Color(0xFF065E33))
                    )
                )
        )

        // Side volume/power button accent
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 6.dp, y = (-26).dp)
                .size(width = 4.dp, height = 34.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF06522C))
        )

        // Front emerald bezel frame
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(30.dp),
                    ambientColor = Color(0xFF0A8F4A).copy(alpha = 0.35f),
                    spotColor = Color(0xFF0A8F4A).copy(alpha = 0.40f)
                )
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF23D170), Color(0xFF0BA352), Color(0xFF087B3E))
                    )
                )
                .padding(7.dp)
        ) {
            // Inner glossy display glass
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(23.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFFFFFFF),
                                Color(0xFFF3FBF7),
                                Color(0xFFE1F6EC)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(23.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Subtle diagonal glass glare
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val glare = Path().apply {
                        moveTo(size.width * 0.55f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width * 0.45f, size.height)
                        lineTo(size.width * 0.08f, size.height)
                        close()
                    }
                    drawPath(glare, color = Color.White.copy(alpha = 0.45f))
                }

                // Dynamic Island / Top earpiece notch
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                        .size(width = 40.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0C5D39))
                )

                // ORIGINAL UChat Logo framed cleanly on the phone screen (replaces the generic U bubble!)
                Box(
                    modifier = Modifier
                        .size(98.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(28.dp),
                            ambientColor = WelcomeGreenVibrant.copy(alpha = 0.35f),
                            spotColor = WelcomeGreenVibrant.copy(alpha = 0.35f)
                        )
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xFF0B2418))
                        .border(
                            width = 2.5.dp,
                            color = Color.White,
                            shape = RoundedCornerShape(28.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "UChat original logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedNotificationBell(
    ringAngle: Float,
    sparkAlpha: Float,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(74.dp), contentAlignment = Alignment.Center) {
        // Pulsing chime rays beside the bell
        Canvas(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 2.dp, y = 4.dp)
                .size(22.dp)
        ) {
            drawLine(
                color = Color(0xFFFFB800).copy(alpha = sparkAlpha),
                start = Offset(2.dp.toPx(), size.height * 0.42f),
                end = Offset(size.width * 0.80f, size.height * 0.14f),
                strokeWidth = 3.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFFF9500).copy(alpha = sparkAlpha),
                start = Offset(4.dp.toPx(), size.height * 0.78f),
                end = Offset(size.width * 0.92f, size.height * 0.72f),
                strokeWidth = 3.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Swinging 3D Golden Bell pivoted from top handle
        Canvas(
            modifier = Modifier
                .size(58.dp)
                .graphicsLayer {
                    rotationZ = ringAngle
                    transformOrigin = TransformOrigin(0.5f, 0.14f)
                }
        ) {
            val w = size.width
            val h = size.height

            // Top ring handle
            drawCircle(
                color = Color(0xFFFFCA28),
                radius = 4.5.dp.toPx(),
                center = Offset(w * 0.5f, h * 0.14f),
                style = Stroke(width = 3.dp.toPx())
            )

            // Bottom clapper ball
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFB74D), Color(0xFFE65100)),
                    center = Offset(w * 0.48f, h * 0.84f),
                    radius = 8.dp.toPx()
                ),
                radius = 6.5.dp.toPx(),
                center = Offset(w * 0.5f, h * 0.84f)
            )

            // Bell dome body
            val bellPath = Path().apply {
                moveTo(w * 0.50f, h * 0.18f)
                cubicTo(w * 0.25f, h * 0.19f, w * 0.22f, h * 0.46f, w * 0.14f, h * 0.68f)
                cubicTo(w * 0.10f, h * 0.76f, w * 0.18f, h * 0.80f, w * 0.50f, h * 0.80f)
                cubicTo(w * 0.82f, h * 0.80f, w * 0.90f, h * 0.76f, w * 0.86f, h * 0.68f)
                cubicTo(w * 0.78f, h * 0.46f, w * 0.75f, h * 0.19f, w * 0.50f, h * 0.18f)
                close()
            }
            drawPath(
                path = bellPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFE066), Color(0xFFFFB300), Color(0xFFF57C00)),
                    start = Offset(w * 0.2f, h * 0.15f),
                    end = Offset(w * 0.85f, h * 0.85f)
                )
            )

            // Bell bottom rim highlight
            drawOval(
                color = Color(0xFFE65100).copy(alpha = 0.35f),
                topLeft = Offset(w * 0.16f, h * 0.72f),
                size = Size(w * 0.68f, h * 0.10f)
            )

            // Glossy curved specular highlight on left shoulder
            drawArc(
                color = Color.White.copy(alpha = 0.65f),
                startAngle = 195f,
                sweepAngle = 55f,
                useCenter = false,
                topLeft = Offset(w * 0.26f, h * 0.25f),
                size = Size(w * 0.46f, h * 0.44f),
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun AnimatedPaperPlane(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(64.dp)) {
        val w = size.width
        val h = size.height

        // Top bright wing
        val topWing = Path().apply {
            moveTo(w * 0.06f, h * 0.46f)
            lineTo(w * 0.94f, h * 0.12f)
            lineTo(w * 0.44f, h * 0.62f)
            close()
        }
        drawPath(
            path = topWing,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF28E07B), Color(0xFF0DB55A))
            )
        )

        // Bottom-right wing
        val bottomWing = Path().apply {
            moveTo(w * 0.44f, h * 0.62f)
            lineTo(w * 0.94f, h * 0.12f)
            lineTo(w * 0.74f, h * 0.88f)
            close()
        }
        drawPath(
            path = bottomWing,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF0FB65C), Color(0xFF088743))
            )
        )

        // Inner shadow fold
        val fold = Path().apply {
            moveTo(w * 0.44f, h * 0.62f)
            lineTo(w * 0.56f, h * 0.74f)
            lineTo(w * 0.40f, h * 0.86f)
            close()
        }
        drawPath(path = fold, color = Color(0xFF056030))
    }
}

@Composable
private fun ChatBubbleBadge(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 74.dp, height = 56.dp)) {
        val w = size.width
        val h = size.height
        // Soft shadow
        drawRoundRect(
            color = Color(0xFF0A8F4A).copy(alpha = 0.22f),
            topLeft = Offset(3.dp.toPx(), 6.dp.toPx()),
            size = Size(w - 4.dp.toPx(), h * 0.76f),
            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
        )
        // Main 3D pill
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF2BE37D), Color(0xFF07A54F))
            ),
            topLeft = Offset(0f, 0f),
            size = Size(w - 4.dp.toPx(), h * 0.76f),
            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
        )
        // Tail
        val tail = Path().apply {
            moveTo(w * 0.62f, h * 0.72f)
            lineTo(w * 0.82f, h * 0.94f)
            lineTo(w * 0.78f, h * 0.68f)
            close()
        }
        drawPath(tail, color = Color(0xFF08A750))
        // Three white dots
        val dotY = h * 0.38f
        val r = 4.2.dp.toPx()
        drawCircle(Color.White, r, Offset(w * 0.26f, dotY))
        drawCircle(Color.White, r, Offset(w * 0.47f, dotY))
        drawCircle(Color.White, r, Offset(w * 0.68f, dotY))
    }
}

@Composable
private fun HappyEmojiBadge(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(62.dp)) {
        val w = size.width
        val h = size.height
        val r = w * 0.46f

        // Drop shadow
        drawCircle(
            color = Color(0xFFF59E0B).copy(alpha = 0.24f),
            radius = r,
            center = Offset(w * 0.5f, h * 0.56f)
        )
        // Glossy warm yellow sphere
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFF176), Color(0xFFFFCA28), Color(0xFFFFA000)),
                center = Offset(w * 0.36f, h * 0.32f),
                radius = w * 0.64f
            ),
            radius = r,
            center = Offset(w * 0.5f, h * 0.5f)
        )
        // Rosy cheeks
        drawCircle(Color(0xFFFF7043).copy(alpha = 0.42f), 5.5.dp.toPx(), Offset(w * 0.26f, h * 0.57f))
        drawCircle(Color(0xFFFF7043).copy(alpha = 0.42f), 5.5.dp.toPx(), Offset(w * 0.74f, h * 0.57f))
        // Smiling closed eyes
        val eyeStroke = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = Color(0xFF4E2A00),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.24f, h * 0.37f),
            size = Size(w * 0.18f, h * 0.14f),
            style = eyeStroke
        )
        drawArc(
            color = Color(0xFF4E2A00),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.58f, h * 0.37f),
            size = Size(w * 0.18f, h * 0.14f),
            style = eyeStroke
        )
        // Happy open smile
        val mouth = Path().apply {
            moveTo(w * 0.36f, h * 0.57f)
            quadraticTo(w * 0.50f, h * 0.76f, w * 0.64f, h * 0.57f)
            close()
        }
        drawPath(mouth, color = Color(0xFF5D2E00))
    }
}

@Composable
private fun HeartBubbleBadge(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 62.dp, height = 56.dp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = Color(0xFF0A8F4A).copy(alpha = 0.12f),
            topLeft = Offset(2.dp.toPx(), 5.dp.toPx()),
            size = Size(w - 4.dp.toPx(), h * 0.76f),
            cornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx())
        )
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFEDF6F1))),
            topLeft = Offset(0f, 0f),
            size = Size(w - 4.dp.toPx(), h * 0.76f),
            cornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx())
        )
        val tail = Path().apply {
            moveTo(w * 0.28f, h * 0.72f)
            lineTo(w * 0.14f, h * 0.92f)
            lineTo(w * 0.44f, h * 0.72f)
            close()
        }
        drawPath(tail, color = Color(0xFFEDF6F1))
        // Emerald heart
        val heart = Path().apply {
            val cx = w * 0.47f
            val cy = h * 0.36f
            val s = 10.dp.toPx()
            moveTo(cx, cy + s * 0.85f)
            cubicTo(cx - s * 1.4f, cy + s * 0.05f, cx - s * 1.1f, cy - s * 0.95f, cx, cy - s * 0.25f)
            cubicTo(cx + s * 1.1f, cy - s * 0.95f, cx + s * 1.4f, cy + s * 0.05f, cx, cy + s * 0.85f)
            close()
        }
        drawPath(
            path = heart,
            brush = Brush.verticalGradient(listOf(WelcomeGreenBright, WelcomeGreenDeep))
        )
    }
}

@Composable
private fun PeopleGroupBadge(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 62.dp, height = 50.dp)) {
        val w = size.width
        val h = size.height
        val brush = Brush.linearGradient(listOf(Color(0xFF25D366), Color(0xFF0A8A4B)))
        // Left person
        drawCircle(brush = brush, radius = 9.5.dp.toPx(), center = Offset(w * 0.30f, h * 0.34f))
        val leftBody = Path().apply {
            moveTo(w * 0.06f, h * 0.92f)
            cubicTo(w * 0.06f, h * 0.56f, w * 0.54f, h * 0.56f, w * 0.54f, h * 0.92f)
            close()
        }
        drawPath(leftBody, brush = brush)
        // Right person
        drawCircle(brush = brush, radius = 10.dp.toPx(), center = Offset(w * 0.68f, h * 0.28f))
        val rightBody = Path().apply {
            moveTo(w * 0.42f, h * 0.90f)
            cubicTo(w * 0.42f, h * 0.50f, w * 0.94f, h * 0.50f, w * 0.94f, h * 0.90f)
            close()
        }
        drawPath(rightBody, brush = brush)
    }
}

@Composable
private fun GoldStarBadge(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.48f
        val innerR = outerR * 0.48f
        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outerR else innerR
            val angle = (-90.0 + i * 36.0) * PI / 180.0
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(
            path = path,
            brush = Brush.verticalGradient(listOf(Color(0xFFFFE57F), Color(0xFFFFB300)))
        )
        drawPath(
            path = path,
            color = Color(0xFFF59E0B),
            style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
        )
    }
}
