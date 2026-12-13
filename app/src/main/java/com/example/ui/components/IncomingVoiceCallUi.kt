package com.example.ui.components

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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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

private val FallbackBlurPalettes = listOf(
    listOf(Color(0xFF2E2A25), Color(0xFF1A1917), Color(0xFF121514)),
    listOf(Color(0xFF1C352E), Color(0xFF101D1A), Color(0xFF0A110F)),
    listOf(Color(0xFF222E3D), Color(0xFF121922), Color(0xFF0B0F14)),
    listOf(Color(0xFF33263B), Color(0xFF1B1420), Color(0xFF100C14)),
    listOf(Color(0xFF3B2B22), Color(0xFF1F1612), Color(0xFF120D0A))
)

/**
 * Full-bleed blurred profile photo backdrop for incoming voice calls, with graceful fallback
 * gradient when the caller does not have a profile photo set.
 */
@Composable
fun IncomingVoiceBlurredBackground(
    peerDisplayName: String,
    peerAvatarBase64: String?,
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
                    .scale(1.12f)
                    .blur(26.dp)
            )
        } else if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.12f)
                    .blur(26.dp)
            )
        }

        // Soft editorial vignette scrim for crisp white text contrast without muting the portrait mood
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.36f),
                            0.42f to Color.Black.copy(alpha = 0.22f),
                            0.75f to Color.Black.copy(alpha = 0.34f),
                            1.0f to Color.Black.copy(alpha = 0.56f)
                        )
                    )
                )
        )
    }
}

/**
 * Centered incoming voice call portrait header: crisp circular avatar inside a frosted glass ring,
 * "INCOMING CALL" eyebrow label, bold caller name, @username, and subtle E2EE pill.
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
    val textShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.45f),
            offset = Offset(0f, 3f),
            blurRadius = 12f
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // Frosted glass-rimmed circular profile picture
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(146.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.32f),
                            Color.White.copy(alpha = 0.08f),
                            Color.White.copy(alpha = 0.24f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.72f),
                            Color.White.copy(alpha = 0.20f),
                            Color.White.copy(alpha = 0.55f)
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

        Spacer(Modifier.height(26.dp))

        Text(
            text = "INCOMING CALL",
            style = MaterialTheme.typography.labelLarge.copy(
                letterSpacing = 2.4.sp,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                shadow = textShadow
            ),
            color = Color.White.copy(alpha = 0.88f),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(6.dp))

        LiquidGlassText(
            text = peerDisplayName,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            ),
            strokeWidthPx = 2.6f,
            maxLines = 2
        )

        if (peerUsername.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            LiquidGlassText(
                text = "@$peerUsername",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp
                ),
                strokeWidthPx = 1.6f,
                maxLines = 1
            )
        }

        Spacer(Modifier.height(14.dp))

        Surface(
            color = Color.Black.copy(alpha = 0.30f),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                .clickable(onClick = onShowEncryptionDialog)
                .testTag("call_e2ee_badge")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "End-to-end encrypted call",
                    tint = Color(0xFF47E47D),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (callVerification.isVerifiedReady) {
                        callVerification.emojiStrip
                    } else {
                        "End-to-End Encrypted"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.92f),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/**
 * Multi-layered translucent liquid-glass typography:
 *  1. Soft dark refractive depth shadow behind the letters for contrast over any photo.
 *  2. Translucent frosted glass fill so the blurred background softly shines through.
 *  3. Specular liquid-glass rim stroke catching highlights along the top/bottom letter bevels.
 */
@Composable
private fun LiquidGlassText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    strokeWidthPx: Float,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    val glassFillBrush = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.72f),
                0.46f to Color(0xFFD9EEFF).copy(alpha = 0.34f),
                0.76f to Color.White.copy(alpha = 0.46f),
                1.0f to Color(0xFFEAF6FF).copy(alpha = 0.62f)
            )
        )
    }
    val glassRimBrush = remember {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.90f),
                0.38f to Color.White.copy(alpha = 0.24f),
                0.68f to Color(0xFFCDE9FF).copy(alpha = 0.42f),
                1.0f to Color.White.copy(alpha = 0.78f)
            )
        )
    }
    val depthShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.42f),
            offset = Offset(0f, 4f),
            blurRadius = 16f
        )
    }
    val specularGlow = remember {
        Shadow(
            color = Color.White.copy(alpha = 0.26f),
            offset = Offset(0f, -1f),
            blurRadius = 6f
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        // Layer 1: Soft refractive drop shadow + translucent liquid-glass fill
        Text(
            text = text,
            style = style.copy(
                brush = glassFillBrush,
                shadow = depthShadow
            ),
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
        // Layer 2: Specular beveled glass rim highlight
        Text(
            text = text,
            style = style.copy(
                brush = glassRimBrush,
                drawStyle = Stroke(
                    width = strokeWidthPx,
                    join = StrokeJoin.Round,
                    cap = StrokeCap.Round
                ),
                shadow = specularGlow
            ),
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Liquid-glass bottom swipe capsule for incoming voice calls:
 * - Left: glossy red decline circle — press or swipe RIGHT to decline.
 * - Right: glossy green accept circle — press or swipe LEFT to accept.
 * - Center: animated directional chevron stream (defaults to green -> left <<<<; immediately
 *   switches to animated >>>> toward the right when the red button is pressed/dragged, and
 *   intensifies <<<< toward the left when the green button is pressed/dragged).
 */
@Composable
fun IncomingVoiceSwipeGlassDock(
    onAccept: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val greenOffsetX = remember { Animatable(0f) }
    val redOffsetX = remember { Animatable(0f) }

    var activeDirection by remember { mutableStateOf(IncomingSwipeDirection.IDLE_ACCEPT) }
    var activeHintText by remember { mutableStateOf<String?>(null) }
    var isGreenPressed by remember { mutableStateOf(false) }
    var isRedPressed by remember { mutableStateOf(false) }
    var actionCommitted by remember { mutableStateOf(false) }
    var hintResetToken by remember { mutableStateOf(0) }

    LaunchedEffect(hintResetToken, isGreenPressed, isRedPressed) {
        if (!isGreenPressed && !isRedPressed && activeDirection != IncomingSwipeDirection.IDLE_ACCEPT) {
            delay(1_500L)
            if (!isGreenPressed && !isRedPressed) {
                activeDirection = IncomingSwipeDirection.IDLE_ACCEPT
                activeHintText = null
            }
        }
    }

    val greenScale by animateFloatAsState(
        targetValue = if (isGreenPressed) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "green_btn_scale"
    )
    val redScale by animateFloatAsState(
        targetValue = if (isRedPressed) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "red_btn_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 380.dp)
            .testTag("incoming_voice_swipe_dock")
    ) {
        AnimatedVisibility(
            visible = !activeHintText.isNullOrBlank(),
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(250))
        ) {
            Text(
                text = activeHintText.orEmpty(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp
                ),
                color = Color.White.copy(alpha = 0.90f),
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }

        val pillShape = RoundedCornerShape(46.dp)
        val buttonSize = 66.dp
        val horizontalInset = 10.dp

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .clip(pillShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.24f),
                            Color(0xFF1B1F23).copy(alpha = 0.34f),
                            Color.White.copy(alpha = 0.14f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White.copy(alpha = 0.72f),
                            0.35f to Color.White.copy(alpha = 0.20f),
                            0.65f to Color.White.copy(alpha = 0.16f),
                            1.0f to Color.White.copy(alpha = 0.60f)
                        )
                    ),
                    shape = pillShape
                )
                .drawWithContent {
                    drawContent()
                    // Top & bottom subtle liquid-glass specular sheen lines
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.22f to Color.White.copy(alpha = 0.75f),
                                0.42f to Color.White.copy(alpha = 0.12f),
                                0.75f to Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.08f, 1.5f),
                        end = Offset(size.width * 0.92f, 1.5f),
                        strokeWidth = 2.2f
                    )
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.25f to Color.Transparent,
                                0.62f to Color.White.copy(alpha = 0.58f),
                                0.85f to Color.White.copy(alpha = 0.15f),
                                1.0f to Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.08f, size.height - 1.5f),
                        end = Offset(size.width * 0.92f, size.height - 1.5f),
                        strokeWidth = 2.0f
                    )
                }
                .padding(horizontal = horizontalInset)
        ) {
            val buttonPx = with(density) { buttonSize.toPx() }
            val trackWidthPx = with(density) { maxWidth.toPx() }
            val maxDragPx = (trackWidthPx - buttonPx).coerceAtLeast(1f)
            val triggerThresholdPx = maxDragPx * 0.56f

            val greenDragFraction = (abs(greenOffsetX.value) / maxDragPx).coerceIn(0f, 1f)
            val redDragFraction = (abs(redOffsetX.value) / maxDragPx).coerceIn(0f, 1f)

            // Center directional animated chevron wave (<<<< default / green press, >>>> red press)
            val pointRight = activeDirection == IncomingSwipeDirection.PRESS_REJECT
            val isPressedHighlight = activeDirection != IncomingSwipeDirection.IDLE_ACCEPT
            AnimatedChevronStream(
                pointRight = pointRight,
                highlighted = isPressedHighlight,
                tintColor = when (activeDirection) {
                    IncomingSwipeDirection.PRESS_ACCEPT -> Color(0xFF9CFFC0)
                    IncomingSwipeDirection.PRESS_REJECT -> Color(0xFFFFA5A0)
                    IncomingSwipeDirection.IDLE_ACCEPT -> Color.White
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(
                        start = if (pointRight) 22.dp else 44.dp,
                        end = if (pointRight) 44.dp else 22.dp
                    )
            )

            // Left: Glossy Red Decline Button — press or swipe RIGHT to reject
            val redAlpha = (1f - greenDragFraction * 1.45f).coerceIn(0.15f, 1f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(redOffsetX.value.roundToInt(), 0) }
                    .scale(redScale)
                    .alpha(redAlpha)
                    .size(buttonSize)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFFFF6961),
                                Color(0xFFFF3B30),
                                Color(0xFFD9261C)
                            )
                        )
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.52f),
                                Color.White.copy(alpha = 0.12f)
                            )
                        ),
                        shape = CircleShape
                    )
                    .pointerInput(maxDragPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (actionCommitted) return@awaitEachGesture
                            isRedPressed = true
                            activeDirection = IncomingSwipeDirection.PRESS_REJECT
                            activeHintText = "Swipe right to decline"
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                            var totalDrag = 0f
                            var pointerId = down.id
                            var completed = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) {
                                    break
                                }
                                val dx = change.position.x - change.previousPosition.x
                                if (dx != 0f) {
                                    change.consume()
                                    totalDrag = (totalDrag + dx).coerceIn(0f, maxDragPx)
                                    scope.launch { redOffsetX.snapTo(totalDrag) }
                                    if (totalDrag >= triggerThresholdPx && !actionCommitted) {
                                        completed = true
                                        actionCommitted = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        scope.launch {
                                            redOffsetX.animateTo(
                                                maxDragPx,
                                                tween(140, easing = FastOutSlowInEasing)
                                            )
                                            onReject()
                                        }
                                        break
                                    }
                                }
                            }

                            isRedPressed = false
                            if (!completed && !actionCommitted) {
                                hintResetToken += 1
                                scope.launch {
                                    if (totalDrag < maxDragPx * 0.12f) {
                                        // Gentle directional nudge to the right when tapped
                                        redOffsetX.animateTo(
                                            targetValue = (maxDragPx * 0.16f).coerceAtMost(42f),
                                            animationSpec = tween(140, easing = FastOutSlowInEasing)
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
                    .testTag("call_reject_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CallEnd,
                    contentDescription = "Swipe right to decline call",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }

            // Right: Glossy Green Accept Button — press or swipe LEFT to accept
            val greenAlpha = (1f - redDragFraction * 1.45f).coerceIn(0.15f, 1f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset { IntOffset(greenOffsetX.value.roundToInt(), 0) }
                    .scale(greenScale)
                    .alpha(greenAlpha)
                    .size(buttonSize)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF5CEB8A),
                                Color(0xFF2AD663),
                                Color(0xFF19B34D)
                            )
                        )
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.56f),
                                Color.White.copy(alpha = 0.14f)
                            )
                        ),
                        shape = CircleShape
                    )
                    .pointerInput(maxDragPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (actionCommitted) return@awaitEachGesture
                            isGreenPressed = true
                            activeDirection = IncomingSwipeDirection.PRESS_ACCEPT
                            activeHintText = "Swipe left to accept"
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                            var totalDrag = 0f
                            var pointerId = down.id
                            var completed = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) {
                                    break
                                }
                                val dx = change.position.x - change.previousPosition.x
                                if (dx != 0f) {
                                    change.consume()
                                    totalDrag = (totalDrag + dx).coerceIn(-maxDragPx, 0f)
                                    scope.launch { greenOffsetX.snapTo(totalDrag) }
                                    if (abs(totalDrag) >= triggerThresholdPx && !actionCommitted) {
                                        completed = true
                                        actionCommitted = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        scope.launch {
                                            greenOffsetX.animateTo(
                                                -maxDragPx,
                                                tween(140, easing = FastOutSlowInEasing)
                                            )
                                            onAccept()
                                        }
                                        break
                                    }
                                }
                            }

                            isGreenPressed = false
                            if (!completed && !actionCommitted) {
                                hintResetToken += 1
                                scope.launch {
                                    if (abs(totalDrag) < maxDragPx * 0.12f) {
                                        // Gentle directional nudge to the left when tapped
                                        greenOffsetX.animateTo(
                                            targetValue = -(maxDragPx * 0.16f).coerceAtMost(42f),
                                            animationSpec = tween(140, easing = FastOutSlowInEasing)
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
                    .testTag("call_accept_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = "Swipe left to accept call",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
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
                durationMillis = if (highlighted) 780 else 1350,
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
                durationMillis = if (highlighted) 680 else 1200,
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
        val chevronW = 10.dp.toPx()
        val chevronHalfH = 10.dp.toPx()
        val strokeWidth = if (highlighted) 3.4.dp.toPx() else 3.0.dp.toPx()
        val centerY = size.height / 2f
        val nudgePx = (if (highlighted) 5.dp.toPx() else 2.5.dp.toPx()) *
            (if (pointRight) slideOffset else -slideOffset)

        for (i in 0 until count) {
            // Order of sequential wave: right-to-left (3->2->1->0) for accept, left-to-right (0->1->2->3) for reject
            val orderPos = if (pointRight) i.toFloat() / count else (count - 1 - i).toFloat() / count
            var dist = wavePhase - orderPos
            if (dist < 0f) dist += 1f
            val glow = (1f - (dist / 0.55f)).coerceIn(0f, 1f)
            val baseAlpha = if (highlighted) 0.34f else 0.24f
            val peakAlpha = if (highlighted) 0.98f else 0.80f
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
