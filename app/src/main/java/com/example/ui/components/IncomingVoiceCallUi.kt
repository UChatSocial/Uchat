package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.UserProfile
import com.example.data.security.E2eeCryptoManager
import com.example.media.MediaUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class IncomingSwipeDirection {
    IDLE_ACCEPT,
    PRESS_ACCEPT,
    PRESS_REJECT
}

private enum class IncomingCommitOutcome {
    NONE,
    ACCEPTED,
    REJECTED
}

private val FallbackBlurPalettes = listOf(
    listOf(Color(0xFF2E2A25), Color(0xFF1A1917), Color(0xFF121514)),
    listOf(Color(0xFF1C352E), Color(0xFF101D1A), Color(0xFF0A110F)),
    listOf(Color(0xFF222E3D), Color(0xFF121922), Color(0xFF0B0F14)),
    listOf(Color(0xFF33263B), Color(0xFF1B1420), Color(0xFF100C14)),
    listOf(Color(0xFF3B2B22), Color(0xFF1F1612), Color(0xFF120D0A))
)

/**
 * Full-bleed blurred profile photo backdrop for incoming voice calls with editorial contrast
 * scrims and an optional live emerald/crimson ambient wash reacting to swipe progress.
 * [swipeAmbientBias] ranges from -1f (declining right) to +1f (accepting left).
 */
@Composable
fun IncomingVoiceBlurredBackground(
    peerDisplayName: String,
    peerAvatarBase64: String?,
    swipeAmbientBias: Float = 0f,
    modifier: Modifier = Modifier
) {
    val isServiceMarker = peerAvatarBase64 == UserProfile.SERVICE_NOTIFICATION_AVATAR_MARKER ||
        peerAvatarBase64 == "__uchat_service_logo__"
    val isRemoteUrl = remember(peerAvatarBase64, isServiceMarker) {
        !isServiceMarker && !peerAvatarBase64.isNullOrBlank() &&
            (peerAvatarBase64.startsWith("https://") || peerAvatarBase64.startsWith("http://"))
    }
    val bitmap = remember(peerAvatarBase64, isRemoteUrl, isServiceMarker) {
        if (isRemoteUrl || isServiceMarker) null else MediaUtils.decodeBase64ToImageBitmap(peerAvatarBase64)
    }
    val fallbackColors = remember(peerDisplayName) {
        FallbackBlurPalettes[abs(peerDisplayName.hashCode()) % FallbackBlurPalettes.size]
    }
    val smoothBias by animateFloatAsState(
        targetValue = swipeAmbientBias.coerceIn(-1f, 1f),
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "bg_swipe_ambient_bias"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Warm atmospheric base behind blurred photo or when avatar is unavailable
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(fallbackColors))
        )

        if (isRemoteUrl && !peerAvatarBase64.isNullOrBlank()) {
            AsyncImage(
                model = peerAvatarBase64,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.16f)
                    .blur(30.dp)
            )
        } else if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.16f)
                    .blur(30.dp)
            )
        }

        // Balanced editorial vignette so liquid-glass typography stays luminous over bright or dark photos
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.40f),
                            0.35f to Color.Black.copy(alpha = 0.28f),
                            0.68f to Color.Black.copy(alpha = 0.36f),
                            1.0f to Color.Black.copy(alpha = 0.62f)
                        )
                    )
                )
        )

        // Live reactive ambient wash radiating softly from the bottom swipe capsule
        if (abs(smoothBias) > 0.01f) {
            val washColor = if (smoothBias > 0f) Color(0xFF28E06B) else Color(0xFFFF453A)
            val washAlpha = (abs(smoothBias) * 0.34f).coerceIn(0f, 0.34f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    washColor.copy(alpha = washAlpha),
                                    washColor.copy(alpha = washAlpha * 0.35f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.90f),
                                radius = size.height * 0.65f
                            )
                        )
                    }
            )
        }
    }
}

/**
 * Matching liquid-glass circular minimize/back button for the incoming voice call top bar.
 */
@Composable
fun IncomingVoiceGlassBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to Color.White.copy(alpha = 0.24f),
                        0.5f to Color(0xFF14181F).copy(alpha = 0.32f),
                        1.0f to Color.White.copy(alpha = 0.14f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.65f),
                        Color.White.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.42f)
                    )
                ),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .testTag("call_minimize_button")
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Minimize call",
            tint = Color.White.copy(alpha = 0.94f),
            modifier = Modifier.size(21.dp)
        )
    }
}

/**
 * Centered incoming voice call portrait header: softly pulsing liquid-glass avatar halo,
 * refined eyebrow label, optical liquid-glass display name & @username, and frosted E2EE pill.
 */
@Composable
fun IncomingVoiceCallerHeader(
    peerDisplayName: String,
    peerUsername: String,
    peerAvatarBase64: String?,
    callVerification: E2eeCryptoManager.CallSecurityVerification,
    onShowEncryptionDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "incoming_voice_header_anim")
    val ringWave1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatar_pulse_1"
    )
    val ringWave2 by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatar_pulse_2"
    )
    val eyebrowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 0.96f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eyebrow_pulse"
    )
    val sheenPhase by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquid_glass_text_sheen"
    )

    val eyebrowShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.35f),
            offset = Offset(0f, 2f),
            blurRadius = 10f
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // Portrait avatar with concentric liquid-glass breathing ripples & precision glass bezel
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(182.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = 70.dp.toPx()
                val maxExpand = 21.dp.toPx()

                fun drawPulseRing(rawT: Float) {
                    val t = rawT % 1f
                    val radius = baseRadius + maxExpand * t
                    val alpha = (1f - t) * (1f - t) * 0.30f
                    drawCircle(
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = alpha * 1.25f),
                                Color(0xFFD6EEFF).copy(alpha = alpha * 0.6f),
                                Color.White.copy(alpha = alpha)
                            )
                        ),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }

                drawPulseRing(ringWave1)
                drawPulseRing(ringWave2)

                // Soft ambient shadow behind portrait bezel
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.34f),
                            Color.Black.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(center.x, center.y + 6.dp.toPx()),
                        radius = 82.dp.toPx()
                    ),
                    radius = 82.dp.toPx(),
                    center = Offset(center.x, center.y + 6.dp.toPx())
                )
            }

            // Frosted liquid-glass bezel around crisp circular avatar
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(144.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colorStops = arrayOf(
                                0.0f to Color.White.copy(alpha = 0.36f),
                                0.45f to Color.White.copy(alpha = 0.10f),
                                1.0f to Color(0xFFE3F2FF).copy(alpha = 0.26f)
                            )
                        )
                    )
                    .border(
                        width = 1.4.dp,
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.0f to Color.White.copy(alpha = 0.88f),
                                0.35f to Color.White.copy(alpha = 0.20f),
                                0.70f to Color.White.copy(alpha = 0.18f),
                                1.0f to Color.White.copy(alpha = 0.68f)
                            )
                        ),
                        shape = CircleShape
                    )
            ) {
                UserAvatar(
                    name = peerDisplayName,
                    avatarBase64 = peerAvatarBase64,
                    size = 132.dp
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = "INCOMING CALL",
            style = MaterialTheme.typography.labelLarge.copy(
                letterSpacing = 3.2.sp,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                shadow = eyebrowShadow
            ),
            color = Color.White.copy(alpha = eyebrowAlpha),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(6.dp))

        LiquidGlassText(
            text = peerDisplayName,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 40.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.7).sp
            ),
            rimWidth = 0.65.dp,
            sheenPhase = sheenPhase,
            maxLines = 2
        )

        if (peerUsername.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            LiquidGlassText(
                text = "@$peerUsername",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.5.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp
                ),
                rimWidth = 0.48.dp,
                sheenPhase = sheenPhase,
                maxLines = 1
            )
        }

        Spacer(Modifier.height(16.dp))

        // Frosted liquid-glass E2EE badge matching the bottom swipe capsule
        val pillShape = RoundedCornerShape(50)
        Box(
            modifier = Modifier
                .clip(pillShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.22f),
                            Color(0xFF10161D).copy(alpha = 0.24f),
                            Color.White.copy(alpha = 0.12f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White.copy(alpha = 0.68f),
                            0.42f to Color.White.copy(alpha = 0.16f),
                            0.75f to Color.White.copy(alpha = 0.22f),
                            1.0f to Color.White.copy(alpha = 0.56f)
                        )
                    ),
                    shape = pillShape
                )
                .clickable(onClick = onShowEncryptionDialog)
                .testTag("call_e2ee_badge")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF34E57A).copy(alpha = 0.22f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "End-to-end encrypted call",
                        tint = Color(0xFF5CF298),
                        modifier = Modifier.size(11.dp)
                    )
                }
                Spacer(Modifier.width(7.dp))
                Text(
                    text = if (callVerification.isVerifiedReady) {
                        callVerification.emojiStrip
                    } else {
                        "End-to-End Encrypted"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 0.2.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.White.copy(alpha = 0.92f)
                )
            }
        }
    }
}

/**
 * Optical liquid-glass typography engineered without chunky outlines:
 *  1. Diffused dark depth shadow floating behind the letters so glass stays legible over bright skies.
 *  2. Translucent crystal-clear vertical gradient body allowing blurred portrait hues to refract through.
 *  3. Soft moving diagonal specular shimmer gliding across the liquid glass surface.
 *  4. Whisper-thin directional specular bevel highlight along the upper-left & bottom-right edges.
 */
@Composable
private fun LiquidGlassText(
    text: String,
    style: TextStyle,
    rimWidth: Dp,
    sheenPhase: Float,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val rimWidthPx = remember(density, rimWidth) {
        with(density) { rimWidth.toPx().coerceIn(0.85f, 1.55f) }
    }

    val ambientShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.36f),
            offset = Offset(0f, 5f),
            blurRadius = 24f
        )
    }

    val refractiveFillBrush = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = 0.70f),
                0.34f to Color(0xFFF0F8FF).copy(alpha = 0.30f),
                0.62f to Color(0xFFD8EEFF).copy(alpha = 0.24f),
                0.86f to Color.White.copy(alpha = 0.44f),
                1.00f to Color(0xFFF2FAFF).copy(alpha = 0.66f)
            )
        )
    }

    // Directional razor-thin specular rim that fades along the sides so it never looks like outline text
    val specularBevelBrush = remember {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = 0.94f),
                0.24f to Color.White.copy(alpha = 0.36f),
                0.50f to Color.White.copy(alpha = 0.06f),
                0.76f to Color(0xFFD9F0FF).copy(alpha = 0.26f),
                1.00f to Color.White.copy(alpha = 0.62f)
            )
        )
    }

    // Animated gliding specular light reflection across the liquid glass letters
    val sheenCenter = sheenPhase.coerceIn(-0.4f, 1.4f)
    val sheenStart = (sheenCenter - 0.22f).coerceIn(0f, 1f)
    val sheenMid = sheenCenter.coerceIn(0f, 1f)
    val sheenEnd = (sheenCenter + 0.22f).coerceIn(0f, 1f)
    val movingSheenBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to Color.Transparent,
            sheenStart to Color.Transparent,
            sheenMid to Color.White.copy(alpha = 0.46f),
            sheenEnd to Color.Transparent,
            1.0f to Color.Transparent
        )
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.padding(horizontal = 12.dp)
    ) {
        // Layer 1: Optical ambient shadow behind the floating glass letters
        Text(
            text = text,
            style = style.copy(
                color = Color.Black.copy(alpha = 0.04f),
                shadow = ambientShadow
            ),
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )

        // Layer 2: Translucent liquid-glass refractive body
        Text(
            text = text,
            style = style.copy(
                brush = refractiveFillBrush
            ),
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )

        // Layer 3: Gliding diagonal specular highlight sheen
        Text(
            text = text,
            style = style.copy(
                brush = movingSheenBrush
            ),
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )

        // Layer 4: Ultra-fine upper specular glass rim catchlight (shifted -0.45dp for 3D glass lip)
        Text(
            text = text,
            style = style.copy(
                brush = specularBevelBrush,
                drawStyle = Stroke(
                    width = rimWidthPx,
                    join = StrokeJoin.Round,
                    cap = StrokeCap.Round
                )
            ),
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.offset(y = (-0.45).dp)
        )
    }
}

/**
 * Polished liquid-glass bottom swipe capsule for incoming voice calls:
 * - Left: glossy 3D red decline orb — press or swipe RIGHT to decline.
 * - Right: glossy 3D green accept orb — press or swipe LEFT to accept.
 * - Center: animated directional chevron stream (`<<<<` default / green press, smoothly flips to
 *   `>>>>` when red is pressed) + dynamic tinted progress wake + tactile threshold feedback +
 *   fluid commit animation before firing [onAccept] or [onReject].
 */
@Composable
fun IncomingVoiceSwipeGlassDock(
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onSwipeAmbientBiasChanged: (Float) -> Unit = {},
    onCommitTransitionStarted: (accepted: Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val greenOffsetX = remember { Animatable(0f) }
    val redOffsetX = remember { Animatable(0f) }
    val commitGlowProgress = remember { Animatable(0f) }

    var activeDirection by remember { mutableStateOf(IncomingSwipeDirection.IDLE_ACCEPT) }
    var activeHintText by remember { mutableStateOf<String?>(null) }
    var isGreenPressed by remember { mutableStateOf(false) }
    var isRedPressed by remember { mutableStateOf(false) }
    var commitOutcome by remember { mutableStateOf(IncomingCommitOutcome.NONE) }
    var hintResetToken by remember { mutableIntStateOf(0) }
    var currentBias by remember { mutableFloatStateOf(0f) }

    val actionCommitted = commitOutcome != IncomingCommitOutcome.NONE

    LaunchedEffect(currentBias) {
        onSwipeAmbientBiasChanged(currentBias)
    }

    LaunchedEffect(hintResetToken, isGreenPressed, isRedPressed, actionCommitted) {
        if (!actionCommitted && !isGreenPressed && !isRedPressed && activeDirection != IncomingSwipeDirection.IDLE_ACCEPT) {
            delay(1_450L)
            if (!actionCommitted && !isGreenPressed && !isRedPressed) {
                activeDirection = IncomingSwipeDirection.IDLE_ACCEPT
                activeHintText = null
            }
        }
    }

    val greenScale by animateFloatAsState(
        targetValue = when {
            commitOutcome == IncomingCommitOutcome.ACCEPTED -> 1.06f
            isGreenPressed -> 1.09f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "green_orb_scale"
    )
    val redScale by animateFloatAsState(
        targetValue = when {
            commitOutcome == IncomingCommitOutcome.REJECTED -> 1.06f
            isRedPressed -> 1.09f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "red_orb_scale"
    )
    val dockScale by animateFloatAsState(
        targetValue = when (commitOutcome) {
            IncomingCommitOutcome.ACCEPTED -> 1.02f
            IncomingCommitOutcome.REJECTED -> 0.94f
            IncomingCommitOutcome.NONE -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "dock_commit_scale"
    )
    val dockAlpha by animateFloatAsState(
        targetValue = if (commitOutcome == IncomingCommitOutcome.REJECTED) 0.15f else 1f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "dock_commit_alpha"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 382.dp)
            .scale(dockScale)
            .alpha(dockAlpha)
            .testTag("incoming_voice_swipe_dock")
    ) {
        // Floating liquid-glass status / directional hint pill above the dock
        AnimatedVisibility(
            visible = !activeHintText.isNullOrBlank(),
            enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
            exit = fadeOut(tween(220)) + slideOutVertically(tween(200)) { it / 2 }
        ) {
            val hintAccent = when {
                commitOutcome == IncomingCommitOutcome.ACCEPTED || activeDirection == IncomingSwipeDirection.PRESS_ACCEPT ->
                    Color(0xFF7CFFB0)
                commitOutcome == IncomingCommitOutcome.REJECTED || activeDirection == IncomingSwipeDirection.PRESS_REJECT ->
                    Color(0xFFFF9E99)
                else -> Color.White
            }
            Box(
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.20f),
                                Color(0xFF10151C).copy(alpha = 0.34f)
                            )
                        )
                    )
                    .border(
                        width = 0.9.dp,
                        color = hintAccent.copy(alpha = 0.42f),
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = activeHintText.orEmpty(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.3.sp
                    ),
                    color = Color.White.copy(alpha = 0.95f)
                )
            }
        }

        val pillShape = RoundedCornerShape(46.dp)
        val buttonSize = 66.dp
        val horizontalInset = 10.dp

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .drawBehind {
                    // Diffused floating shadow under the glass capsule
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.32f),
                        topLeft = Offset(4.dp.toPx(), 10.dp.toPx()),
                        size = Size(size.width - 8.dp.toPx(), size.height),
                        cornerRadius = CornerRadius(46.dp.toPx(), 46.dp.toPx())
                    )
                }
                .clip(pillShape)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White.copy(alpha = 0.26f),
                            0.42f to Color(0xFF161C24).copy(alpha = 0.30f),
                            0.78f to Color(0xFF10141B).copy(alpha = 0.36f),
                            1.0f to Color.White.copy(alpha = 0.16f)
                        )
                    )
                )
                .drawWithContent {
                    val buttonPxLocal = buttonSize.toPx()
                    val insetPx = horizontalInset.toPx()
                    val trackW = (size.width - insetPx * 2f - buttonPxLocal).coerceAtLeast(1f)
                    val greenFrac = (abs(greenOffsetX.value) / trackW).coerceIn(0f, 1f)
                    val redFrac = (abs(redOffsetX.value) / trackW).coerceIn(0f, 1f)

                    // Luminous trailing progress wake inside the glass capsule
                    if (greenFrac > 0.01f) {
                        val wakeLeft = (size.width - insetPx - buttonPxLocal * 0.5f) - abs(greenOffsetX.value)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color(0xFF2FE672).copy(alpha = (0.34f * greenFrac + 0.16f * commitGlowProgress.value).coerceAtMost(0.56f)),
                                    0.55f to Color(0xFF28D665).copy(alpha = 0.22f * greenFrac),
                                    1.0f to Color(0xFF1EB854).copy(alpha = 0.08f * greenFrac)
                                ),
                                startX = wakeLeft.coerceAtLeast(0f),
                                endX = size.width
                            )
                        )
                    } else if (redFrac > 0.01f) {
                        val wakeRight = (insetPx + buttonPxLocal * 0.5f) + abs(redOffsetX.value)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color(0xFFD9261C).copy(alpha = 0.08f * redFrac),
                                    0.45f to Color(0xFFFF3B30).copy(alpha = 0.22f * redFrac),
                                    1.0f to Color(0xFFFF5950).copy(alpha = (0.34f * redFrac + 0.16f * commitGlowProgress.value).coerceAtMost(0.56f))
                                ),
                                startX = 0f,
                                endX = wakeRight.coerceAtMost(size.width)
                            )
                        )
                    }

                    drawContent()

                    // Clean internal top & bottom specular glass highlights (strictly inside clip)
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.24f to Color.White.copy(alpha = 0.70f),
                                0.55f to Color.White.copy(alpha = 0.18f),
                                0.85f to Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.12f, 1.dp.toPx()),
                        end = Offset(size.width * 0.88f, 1.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx()
                    )
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.18f to Color.Transparent,
                                0.62f to Color.White.copy(alpha = 0.44f),
                                0.88f to Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.12f, size.height - 1.dp.toPx()),
                        end = Offset(size.width * 0.88f, size.height - 1.dp.toPx()),
                        strokeWidth = 1.4.dp.toPx()
                    )
                }
                .border(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White.copy(alpha = 0.78f),
                            0.32f to Color.White.copy(alpha = 0.18f),
                            0.68f to Color.White.copy(alpha = 0.14f),
                            1.0f to Color.White.copy(alpha = 0.64f)
                        )
                    ),
                    shape = pillShape
                )
                .padding(horizontal = horizontalInset)
        ) {
            val buttonPx = with(density) { buttonSize.toPx() }
            val trackWidthPx = with(density) { maxWidth.toPx() }
            val maxDragPx = (trackWidthPx - buttonPx).coerceAtLeast(1f)
            val releaseCommitThresholdPx = maxDragPx * 0.46f
            val instantCommitThresholdPx = maxDragPx * 0.76f

            val greenDragFraction = (abs(greenOffsetX.value) / maxDragPx).coerceIn(0f, 1f)
            val redDragFraction = (abs(redOffsetX.value) / maxDragPx).coerceIn(0f, 1f)

            val activeDragFraction = maxOf(greenDragFraction, redDragFraction)
            val chevronsAlpha = (1f - activeDragFraction * 1.85f).coerceIn(0f, 1f)

            fun triggerAcceptCommit() {
                if (commitOutcome != IncomingCommitOutcome.NONE) return
                commitOutcome = IncomingCommitOutcome.ACCEPTED
                activeDirection = IncomingSwipeDirection.PRESS_ACCEPT
                activeHintText = "Connecting..."
                currentBias = 1f
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onCommitTransitionStarted(true)
                scope.launch {
                    launch {
                        commitGlowProgress.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
                    }
                    greenOffsetX.animateTo(
                        targetValue = -maxDragPx,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                    delay(120L)
                    onAccept()
                }
            }

            fun triggerRejectCommit() {
                if (commitOutcome != IncomingCommitOutcome.NONE) return
                commitOutcome = IncomingCommitOutcome.REJECTED
                activeDirection = IncomingSwipeDirection.PRESS_REJECT
                activeHintText = "Call declined"
                currentBias = -1f
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onCommitTransitionStarted(false)
                scope.launch {
                    launch {
                        commitGlowProgress.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
                    }
                    redOffsetX.animateTo(
                        targetValue = maxDragPx,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                    delay(160L)
                    onReject()
                }
            }

            // Center directional animated chevron wave with smooth AnimatedContent direction flip
            val pointRight = activeDirection == IncomingSwipeDirection.PRESS_REJECT
            val isPressedHighlight = activeDirection != IncomingSwipeDirection.IDLE_ACCEPT
            AnimatedContent(
                targetState = pointRight,
                transitionSpec = {
                    val slideDir = if (targetState) 1 else -1
                    (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { slideDir * it / 3 }) togetherWith
                        (fadeOut(tween(140)) + slideOutHorizontally(tween(160)) { -slideDir * it / 3 })
                },
                label = "chevron_direction_flip",
                modifier = Modifier
                    .align(Alignment.Center)
                    .alpha(chevronsAlpha)
                    .padding(
                        start = if (pointRight) 20.dp else 44.dp,
                        end = if (pointRight) 44.dp else 20.dp
                    )
            ) { rightDir ->
                AnimatedChevronStream(
                    pointRight = rightDir,
                    highlighted = isPressedHighlight,
                    tintColor = when {
                        rightDir -> Color(0xFFFFAEA8)
                        isPressedHighlight -> Color(0xFFA2FFC4)
                        else -> Color.White
                    }
                )
            }

            // Left: Glossy 3D Red Decline Orb — press or swipe RIGHT to reject
            val redAlpha = if (commitOutcome == IncomingCommitOutcome.ACCEPTED) {
                0f
            } else {
                (1f - greenDragFraction * 1.6f).coerceIn(0f, 1f)
            }
            val redCounterScale = (1f - greenDragFraction * 0.24f).coerceIn(0.76f, 1f)

            LiquidCallOrbButton(
                icon = if (commitOutcome == IncomingCommitOutcome.REJECTED) Icons.Filled.Close else Icons.Filled.CallEnd,
                contentDescription = "Swipe right to decline call",
                topColor = Color(0xFFFF756B),
                midColor = Color(0xFFFF3B30),
                bottomColor = Color(0xFFD11F15),
                glowColor = Color(0xFFFF3B30),
                isPressed = isRedPressed || commitOutcome == IncomingCommitOutcome.REJECTED,
                dragFraction = redDragFraction,
                iconRotationDeg = redDragFraction * 14f,
                buttonSize = buttonSize,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(redOffsetX.value.roundToInt(), 0) }
                    .scale(redScale * redCounterScale)
                    .alpha(redAlpha)
                    .pointerInput(maxDragPx, actionCommitted) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (commitOutcome != IncomingCommitOutcome.NONE) return@awaitEachGesture
                            isRedPressed = true
                            activeDirection = IncomingSwipeDirection.PRESS_REJECT
                            activeHintText = "Swipe right to decline"
                            currentBias = -0.18f
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                            var totalDrag = 0f
                            val pointerId = down.id
                            var crossedReleaseThreshold = false
                            var committedNow = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) break
                                val dx = change.position.x - change.previousPosition.x
                                if (dx != 0f) {
                                    change.consume()
                                    totalDrag = (totalDrag + dx).coerceIn(0f, maxDragPx)
                                    val frac = (totalDrag / maxDragPx).coerceIn(0f, 1f)
                                    currentBias = -(0.18f + frac * 0.82f)
                                    scope.launch { redOffsetX.snapTo(totalDrag) }

                                    if (totalDrag >= releaseCommitThresholdPx && !crossedReleaseThreshold) {
                                        crossedReleaseThreshold = true
                                        activeHintText = "Release to decline"
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (totalDrag < releaseCommitThresholdPx && crossedReleaseThreshold) {
                                        crossedReleaseThreshold = false
                                        activeHintText = "Swipe right to decline"
                                    }

                                    if (totalDrag >= instantCommitThresholdPx) {
                                        committedNow = true
                                        triggerRejectCommit()
                                        break
                                    }
                                }
                            }

                            isRedPressed = false
                            if (!committedNow && commitOutcome == IncomingCommitOutcome.NONE) {
                                if (totalDrag >= releaseCommitThresholdPx) {
                                    triggerRejectCommit()
                                } else {
                                    currentBias = 0f
                                    hintResetToken += 1
                                    activeHintText = "Swipe right to decline"
                                    scope.launch {
                                        if (totalDrag < maxDragPx * 0.10f) {
                                            redOffsetX.animateTo(
                                                targetValue = (maxDragPx * 0.16f).coerceAtMost(40f),
                                                animationSpec = tween(130, easing = FastOutSlowInEasing)
                                            )
                                        }
                                        redOffsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                    .testTag("call_reject_button")
            )

            // Right: Glossy 3D Green Accept Orb — press or swipe LEFT to accept
            val greenAlpha = if (commitOutcome == IncomingCommitOutcome.REJECTED) {
                0f
            } else {
                (1f - redDragFraction * 1.6f).coerceIn(0f, 1f)
            }
            val greenCounterScale = (1f - redDragFraction * 0.24f).coerceIn(0.76f, 1f)

            LiquidCallOrbButton(
                icon = if (commitOutcome == IncomingCommitOutcome.ACCEPTED) Icons.Filled.Check else Icons.Filled.Call,
                contentDescription = "Swipe left to accept call",
                topColor = Color(0xFF6CF296),
                midColor = Color(0xFF28D663),
                bottomColor = Color(0xFF15A847),
                glowColor = Color(0xFF28D663),
                isPressed = isGreenPressed || commitOutcome == IncomingCommitOutcome.ACCEPTED,
                dragFraction = greenDragFraction,
                iconRotationDeg = -greenDragFraction * 16f,
                buttonSize = buttonSize,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset { IntOffset(greenOffsetX.value.roundToInt(), 0) }
                    .scale(greenScale * greenCounterScale)
                    .alpha(greenAlpha)
                    .pointerInput(maxDragPx, actionCommitted) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (commitOutcome != IncomingCommitOutcome.NONE) return@awaitEachGesture
                            isGreenPressed = true
                            activeDirection = IncomingSwipeDirection.PRESS_ACCEPT
                            activeHintText = "Swipe left to accept"
                            currentBias = 0.18f
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                            var totalDrag = 0f
                            val pointerId = down.id
                            var crossedReleaseThreshold = false
                            var committedNow = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) break
                                val dx = change.position.x - change.previousPosition.x
                                if (dx != 0f) {
                                    change.consume()
                                    totalDrag = (totalDrag + dx).coerceIn(-maxDragPx, 0f)
                                    val absDrag = abs(totalDrag)
                                    val frac = (absDrag / maxDragPx).coerceIn(0f, 1f)
                                    currentBias = 0.18f + frac * 0.82f
                                    scope.launch { greenOffsetX.snapTo(totalDrag) }

                                    if (absDrag >= releaseCommitThresholdPx && !crossedReleaseThreshold) {
                                        crossedReleaseThreshold = true
                                        activeHintText = "Release to accept"
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (absDrag < releaseCommitThresholdPx && crossedReleaseThreshold) {
                                        crossedReleaseThreshold = false
                                        activeHintText = "Swipe left to accept"
                                    }

                                    if (absDrag >= instantCommitThresholdPx) {
                                        committedNow = true
                                        triggerAcceptCommit()
                                        break
                                    }
                                }
                            }

                            isGreenPressed = false
                            if (!committedNow && commitOutcome == IncomingCommitOutcome.NONE) {
                                if (abs(totalDrag) >= releaseCommitThresholdPx) {
                                    triggerAcceptCommit()
                                } else {
                                    currentBias = 0f
                                    hintResetToken += 1
                                    activeHintText = "Swipe left to accept"
                                    scope.launch {
                                        if (abs(totalDrag) < maxDragPx * 0.10f) {
                                            greenOffsetX.animateTo(
                                                targetValue = -(maxDragPx * 0.16f).coerceAtMost(40f),
                                                animationSpec = tween(130, easing = FastOutSlowInEasing)
                                            )
                                        }
                                        greenOffsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                    .testTag("call_accept_button")
            )
        }
    }
}

/**
 * Tactile 3D glossy liquid-gel circular call orb with soft colored ambient aura,
 * inner dome specular highlight, and smooth icon transition.
 */
@Composable
private fun LiquidCallOrbButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    topColor: Color,
    midColor: Color,
    bottomColor: Color,
    glowColor: Color,
    isPressed: Boolean,
    dragFraction: Float,
    iconRotationDeg: Float,
    buttonSize: Dp,
    modifier: Modifier = Modifier
) {
    val glowAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.56f else 0.30f,
        animationSpec = tween(180),
        label = "orb_glow_alpha"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(buttonSize)
            .drawBehind {
                // Soft colored liquid glow aura beneath the orb
                val auraRadius = size.minDimension * (0.76f + dragFraction * 0.18f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = glowAlpha),
                            glowColor.copy(alpha = glowAlpha * 0.28f),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height / 2f + 2.dp.toPx()),
                        radius = auraRadius
                    ),
                    radius = auraRadius,
                    center = Offset(size.width / 2f, size.height / 2f + 2.dp.toPx())
                )
            }
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to topColor,
                        0.48f to midColor,
                        1.0f to bottomColor
                    )
                )
            )
            .drawWithContent {
                // Subtle glossy upper dome sheen inside the gel orb
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.04f)
                        ),
                        startY = 2.dp.toPx(),
                        endY = size.height * 0.48f
                    ),
                    topLeft = Offset(size.width * 0.16f, 2.5.dp.toPx()),
                    size = Size(size.width * 0.68f, size.height * 0.36f)
                )
                drawContent()
            }
            .border(
                width = 1.25.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.68f),
                        Color.White.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.32f)
                    )
                ),
                shape = CircleShape
            )
    ) {
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                (fadeIn(tween(150)) + scaleIn(tween(180), initialScale = 0.72f)) togetherWith
                    (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.72f))
            },
            label = "orb_icon_swap"
        ) { currentIcon ->
            Icon(
                imageVector = currentIcon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier
                    .size(30.dp)
                    .rotate(iconRotationDeg)
            )
        }
    }
}

/**
 * Smooth 4-chevron directional arrow stream drawn with rounded vector strokes:
 * - When [pointRight] is false: draws `<<<<` pulsing sequentially from right (green) to left.
 * - When [pointRight] is true: draws `>>>>` pulsing sequentially from left (red) to right.
 */
@Composable
private fun AnimatedChevronStream(
    pointRight: Boolean,
    highlighted: Boolean,
    tintColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "incoming_chevron_stream")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (highlighted) 720 else 1320,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "chevron_wave_phase"
    )
    val slideOffset by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (highlighted) 640 else 1180,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chevron_slide_nudge"
    )

    Canvas(
        modifier = modifier
            .width(86.dp)
            .height(28.dp)
    ) {
        val count = 4
        val spacing = size.width / count
        val chevronW = 9.5.dp.toPx()
        val chevronHalfH = 9.5.dp.toPx()
        val strokeWidth = if (highlighted) 3.3.dp.toPx() else 2.8.dp.toPx()
        val centerY = size.height / 2f
        val nudgePx = (if (highlighted) 5.dp.toPx() else 2.4.dp.toPx()) *
            (if (pointRight) slideOffset else -slideOffset)

        for (i in 0 until count) {
            val orderPos = if (pointRight) i.toFloat() / count else (count - 1 - i).toFloat() / count
            var dist = wavePhase - orderPos
            if (dist < 0f) dist += 1f
            val glow = (1f - (dist / 0.56f)).coerceIn(0f, 1f)
            val baseAlpha = if (highlighted) 0.30f else 0.20f
            val peakAlpha = if (highlighted) 0.98f else 0.78f
            val alpha = baseAlpha + (peakAlpha - baseAlpha) * glow

            val cx = spacing * i + spacing * 0.5f + nudgePx
            val path = Path().apply {
                if (pointRight) {
                    moveTo(cx - chevronW * 0.5f, centerY - chevronHalfH)
                    lineTo(cx + chevronW * 0.5f, centerY)
                    lineTo(cx - chevronW * 0.5f, centerY + chevronHalfH)
                } else {
                    moveTo(cx + chevronW * 0.5f, centerY - chevronHalfH)
                    lineTo(cx - chevronW * 0.5f, centerY)
                    lineTo(cx + chevronW * 0.5f, centerY + chevronHalfH)
                }
            }
            drawPath(
                path = path,
                color = tintColor.copy(alpha = alpha),
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
