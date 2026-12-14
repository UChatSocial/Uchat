package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.UserProfile
import com.example.data.security.E2eeCryptoManager
import com.example.media.MediaUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.PI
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

private val SpringSmoothEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val PulseRingEasing = CubicBezierEasing(0.24f, 0.08f, 0.32f, 1f)

private val FallbackBlurPalettes = listOf(
    listOf(Color(0xFF283044), Color(0xFF1C1F26), Color(0xFF12151C)),
    listOf(Color(0xFF1C352E), Color(0xFF151E1C), Color(0xFF101514)),
    listOf(Color(0xFF222E3D), Color(0xFF181E27), Color(0xFF11151B)),
    listOf(Color(0xFF33263B), Color(0xFF1D1823), Color(0xFF120F17)),
    listOf(Color(0xFF3B2B22), Color(0xFF201A17), Color(0xFF141110))
)

/**
 * Creates a silky, heavily blurred low-resolution bokeh backdrop bitmap on every Android version
 * (including Android 8–11 where Compose `Modifier.blur` is a no-op). Downscaling to 56px +
 * 3-pass separable box blur runs in ~2ms and stretches smoothly with zero harsh edges.
 */
private fun createHeavyBlurredBackdrop(sourceBase64: String?): ImageBitmap? {
    if (sourceBase64.isNullOrBlank()) return null
    return try {
        val raw = sourceBase64.substringAfter("base64,", sourceBase64).trim()
        val bytes = android.util.Base64.decode(raw, android.util.Base64.DEFAULT)
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxDim / (sample * 2) >= 72) sample *= 2
        val decodeOpts = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: return null
        val targetW = 48
        val targetH = ((decoded.height.toFloat() / decoded.width.coerceAtLeast(1)) * targetW)
            .roundToInt().coerceIn(36, 72)
        val small = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        if (small !== decoded) decoded.recycle()

        val w = small.width
        val h = small.height
        val pix = IntArray(w * h)
        small.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        val radius = 5
        val div = radius * 2 + 1

        // 3 separable horizontal + vertical box-blur passes ≈ true Gaussian heavy bokeh blur
        repeat(3) {
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    for (k in -radius..radius) {
                        val nx = (x + k).coerceIn(0, w - 1)
                        val c = pix[row + nx]
                        rSum += (c ushr 16) and 0xFF
                        gSum += (c ushr 8) and 0xFF
                        bSum += c and 0xFF
                    }
                    tmp[row + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                }
            }
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    for (k in -radius..radius) {
                        val ny = (y + k).coerceIn(0, h - 1)
                        val c = tmp[ny * w + x]
                        rSum += (c ushr 16) and 0xFF
                        gSum += (c ushr 8) and 0xFF
                        bSum += c and 0xFF
                    }
                    pix[y * w + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                }
            }
        }
        small.setPixels(pix, 0, w, 0, 0, w, h)
        small.asImageBitmap()
    } catch (_: Exception) {
        MediaUtils.decodeBase64ToImageBitmap(sourceBase64)
    }
}

/**
 * Full-bleed ultra-blurred caller/callee profile photo backdrop used for both incoming and
 * outgoing/active voice calls, paired with a balanced dark atmospheric legibility vignette so
 * white typography and glass controls stay effortlessly readable over any bright or dark avatar.
 */
@Composable
fun IncomingVoiceBlurredBackground(
    peerDisplayName: String,
    peerAvatarBase64: String?,
    swipeAmbientBias: Float = 0f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isServiceMarker = peerAvatarBase64 == UserProfile.SERVICE_NOTIFICATION_AVATAR_MARKER ||
        peerAvatarBase64 == "__uchat_service_logo__"
    val isRemoteUrl = remember(peerAvatarBase64, isServiceMarker) {
        !isServiceMarker && !peerAvatarBase64.isNullOrBlank() &&
            (peerAvatarBase64.startsWith("https://") || peerAvatarBase64.startsWith("http://"))
    }
    val blurredBitmap = remember(peerAvatarBase64, isRemoteUrl, isServiceMarker) {
        if (isRemoteUrl || isServiceMarker) null else createHeavyBlurredBackdrop(peerAvatarBase64)
    }
    val remoteBlurRequest = remember(context, peerAvatarBase64, isRemoteUrl) {
        if (isRemoteUrl && !peerAvatarBase64.isNullOrBlank()) {
            ImageRequest.Builder(context)
                .data(peerAvatarBase64)
                .size(56, 56)
                .crossfade(false)
                .build()
        } else {
            null
        }
    }
    val fallbackColors = remember(peerDisplayName) {
        FallbackBlurPalettes[abs(peerDisplayName.hashCode()) % FallbackBlurPalettes.size]
    }
    val saturateFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.18f) })
    }
    val smoothBias by animateFloatAsState(
        targetValue = swipeAmbientBias.coerceIn(-1f, 1f),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "bg_completion_flash"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E121A))
    ) {
        // Fallback atmospheric gradient when avatar is not present
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(fallbackColors))
        )

        if (remoteBlurRequest != null) {
            AsyncImage(
                model = remoteBlurRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = saturateFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.28f)
                    .blur(64.dp)
            )
        } else if (blurredBitmap != null) {
            Image(
                bitmap = blurredBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = saturateFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.28f)
                    .blur(56.dp)
            )
        }

        // Balanced dark atmospheric legibility scrim so white text & glass pills pop crisply
        // over even pure-white or bright-pastel profile photos while preserving lush ambient color
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF060910).copy(alpha = 0.50f),
                            0.36f to Color(0xFF070B12).copy(alpha = 0.38f),
                            0.68f to Color(0xFF070B12).copy(alpha = 0.44f),
                            1.00f to Color(0xFF05080E).copy(alpha = 0.62f)
                        )
                    )
                )
        )

        // Subtle radial center-top readability cushion behind caller name & status labels
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF05080F).copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.36f),
                            radius = size.maxDimension * 0.46f
                        )
                    )
                }
        )

        // Soft expanding radial glass ripple aura on drag / accept / decline (circle at 50% 80%)
        if (abs(smoothBias) > 0.01f) {
            val auraColor = if (smoothBias > 0f) Color(0xFF34D399) else Color(0xFFF87171)
            val maxAlpha = if (smoothBias > 0f) 0.28f else 0.26f
            val alpha = (abs(smoothBias) * maxAlpha).coerceIn(0f, maxAlpha)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val center = Offset(size.width * 0.5f, size.height * 0.80f)
                        val radius = maxOf(size.width, size.height) * 0.68f
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    auraColor.copy(alpha = alpha),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = radius
                            )
                        )
                    }
            )
        }
    }
}

/**
 * Top-left circular liquid-glass back/minimize button matching `.glass-circle-btn`
 * (46dp circle, 145deg translucent white gradient, 1dp solid rgba(255,255,255,0.55) border,
 * top inner highlight, soft drop shadow, spring 0.90x press feedback).
 */
@Composable
fun IncomingVoiceGlassBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "glass_back_press_scale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("call_minimize_button")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(46.dp)
                .scale(pressScale)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height / 2f + 6.dp.toPx()),
                            radius = size.minDimension * 0.72f
                        ),
                        radius = size.minDimension * 0.72f,
                        center = Offset(size.width / 2f, size.height / 2f + 6.dp.toPx())
                    )
                }
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isPressed) 0.28f else 0.22f),
                            Color.White.copy(alpha = if (isPressed) 0.12f else 0.08f)
                        ),
                        start = Offset.Zero,
                        end = Offset(120f, 145f)
                    )
                )
                .drawWithContent {
                    drawContent()
                    // Inset top specular glint & subtle bottom inner bevel
                    drawArc(
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.65f), Color.Transparent)
                        ),
                        startAngle = 205f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                        size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.14f))
                        ),
                        startAngle = 25f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                        size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Minimize call",
                tint = Color.White,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

/**
 * Centered incoming voice call profile section matching the PDF specification:
 * - Circular portrait avatar (`142.dp` frosted liquid-glass halo with breathing glow + 2 staggered
 *   pulse rings at `2.6s`, `1.3s` offset + `130.dp` inner crisp circular photo).
 * - Zero-shadow `INCOMING CALL` uppercase eyebrow (`12.5.sp`, `700`, `0.22em` tracking, `0.78` white).
 * - Zero-artifact `SourceAlpha` Liquid-Glass caller name (perimeter-only rim, top specular bevel,
 *   soft clipped inner glow, and masked diagonal shimmer sweep, strictly zero dark shadows).
 * - Clean zero-shadow `@username` handle (`18.sp`, `500`, `0.84` white).
 * - Crystal liquid-glass `End-to-End Encrypted` pill with glowing green radial lock badge.
 */
@Composable
fun IncomingVoiceCallerHeader(
    peerDisplayName: String,
    peerUsername: String,
    peerAvatarBase64: String?,
    callVerification: E2eeCryptoManager.CallSecurityVerification,
    onShowEncryptionDialog: () -> Unit,
    modifier: Modifier = Modifier,
    eyebrowText: String = "INCOMING CALL",
    eyebrowColor: Color = Color.White.copy(alpha = 0.88f),
    showPulseRings: Boolean = true,
    statusContent: (@Composable () -> Unit)? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "incoming_header_animations")

    // Dual staggered pulse rings: 2.6s cubic-bezier(0.24, 0.08, 0.32, 1)
    val pulseRaw by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "avatar_pulse_clock"
    )
    // Avatar halo breathing glow: 3.2s ease-in-out
    val haloBreathe by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatar_halo_breathe"
    )
    // Diagonal shimmer clock: 4.8s cycle (0..20% hold left, 20..55% glide across, 55..100% hold right)
    val shimmerClock by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquid_text_shimmer_clock"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        // Avatar wrapper with dual staggered rings + breathing glass halo
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(188.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseHaloRadius = 71.dp.toPx()

                fun drawStaggeredPulse(phase: Float) {
                    val eased = PulseRingEasing.transform(phase)
                    val scale = if (eased <= 0.72f) {
                        val f = eased / 0.72f
                        0.94f + (1.26f - 0.94f) * f
                    } else {
                        val f = (eased - 0.72f) / 0.28f
                        1.26f + (1.30f - 1.26f) * f
                    }
                    val ringOpacity = if (eased <= 0.72f) {
                        0.78f * (1f - eased / 0.72f)
                    } else {
                        0f
                    }
                    if (ringOpacity > 0.005f) {
                        val ringRadius = (baseHaloRadius + 7.dp.toPx()) * scale
                        drawCircle(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0.45f to Color.White.copy(alpha = 0.22f * ringOpacity),
                                    0.74f to Color.Transparent
                                ),
                                center = center,
                                radius = ringRadius
                            ),
                            radius = ringRadius,
                            center = center
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.65f * ringOpacity),
                            radius = ringRadius,
                            center = center,
                            style = Stroke(width = 1.25.dp.toPx())
                        )
                    }
                }

                if (showPulseRings) {
                    drawStaggeredPulse(pulseRaw)
                    drawStaggeredPulse((pulseRaw + 0.5f) % 1f)
                }

                // Soft breathing outer ambient drop shadow + white halo glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.24f + 0.02f * haloBreathe),
                            Color.Transparent
                        ),
                        center = Offset(center.x, center.y + (10 + 2 * haloBreathe).dp.toPx()),
                        radius = baseHaloRadius + (22 + 4 * haloBreathe).dp.toPx()
                    ),
                    radius = baseHaloRadius + (22 + 4 * haloBreathe).dp.toPx(),
                    center = Offset(center.x, center.y + (10 + 2 * haloBreathe).dp.toPx())
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f + 0.14f * haloBreathe),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseHaloRadius + (18 + 10 * haloBreathe).dp.toPx()
                    ),
                    radius = baseHaloRadius + (18 + 10 * haloBreathe).dp.toPx(),
                    center = center
                )
            }

            // `.avatar-halo` (142dp circle, 6dp padding, 145deg frosted glass, 1dp white 0.68 border)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(142.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.38f),
                                Color.White.copy(alpha = 0.12f)
                            ),
                            start = Offset.Zero,
                            end = Offset(320f, 380f)
                        )
                    )
                    .drawWithContent {
                        drawContent()
                        // Top inner specular rim (`inset 0 1.5px 3px rgba(255,255,255,0.78..0.88)`)
                        drawArc(
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.78f + 0.10f * haloBreathe),
                                    Color.Transparent
                                )
                            ),
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                            size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    .border(1.dp, Color.White.copy(alpha = 0.68f), CircleShape)
                    .padding(6.dp)
            ) {
                // `.avatar-inner` (130dp crisp circular photo, #272a33 base, 1dp white 0.45 border)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(Color(0xFF272A33))
                        .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                ) {
                    UserAvatar(
                        name = peerDisplayName,
                        avatarBase64 = peerAvatarBase64,
                        size = 130.dp
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Uppercase eyebrow label (INCOMING CALL / CALLING / VOICE CALL / BUSY)
        Text(
            text = eyebrowText,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.8.sp,
            color = eyebrowColor,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(6.dp))

        // Zero-artifact SourceAlpha Liquid-Glass Caller Name with masked diagonal shimmer
        SourceAlphaLiquidGlassName(
            text = peerDisplayName,
            shimmerClock = shimmerClock,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
        )

        if (peerUsername.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "@$peerUsername",
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.35.sp,
                color = Color.White.copy(alpha = 0.90f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (statusContent != null) {
            Spacer(Modifier.height(14.dp))
            statusContent()
            Spacer(Modifier.height(10.dp))
        } else {
            Spacer(Modifier.height(20.dp))
        }

        // `.encrypted-pill` (liquid-glass capsule pill + radiant emerald `.lock-badge`)
        val pillShape = RoundedCornerShape(50)
        Box(
            modifier = Modifier
                .clip(pillShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.20f),
                            Color.White.copy(alpha = 0.08f)
                        )
                    )
                )
                .drawWithContent {
                    drawContent()
                    // Inset top white highlight + subtle bottom hairline
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.65f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.10f, 1.dp.toPx()),
                        end = Offset(size.width * 0.90f, 1.dp.toPx()),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.15f, size.height - 1.dp.toPx()),
                        end = Offset(size.width * 0.85f, size.height - 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                .border(1.dp, Color.White.copy(alpha = 0.52f), pillShape)
                .clickable(onClick = onShowEncryptionDialog)
                .testTag("call_e2ee_badge")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 10.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)
            ) {
                // `.lock-badge` (22dp green radial orb with emerald glow)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(22.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF22C55E).copy(alpha = 0.52f),
                                        Color.Transparent
                                    ),
                                    radius = size.minDimension * 0.85f
                                ),
                                radius = size.minDimension * 0.85f
                            )
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF4ADE80), Color(0xFF16A34A)),
                                center = Offset(7.5f, 6.5f),
                                radius = 26f
                            )
                        )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "End-to-end encrypted call",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (callVerification.isVerifiedReady) {
                        callVerification.emojiStrip
                    } else {
                        "End-to-End Encrypted"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp,
                    color = Color.White
                )
            }
        }
    }
}

/**
 * Pixel-accurate native Compose/Canvas port of the SVG `SourceAlpha` Liquid-Glass filter:
 *  1. Vertical translucent glass fill (`0.92 -> 0.52 -> 0.34 -> 0.78` pure white).
 *  2. Soft inner glow blurred from eroded alpha silhouette (`0.22` white), clipped strictly inside.
 *  3. Perimeter-only `~1px` outer glass rim (`SourceAlpha OUT eroded`, `0.85` white) — ZERO
 *     overlapping internal stroke lines or chalky outline artifacts.
 *  4. Razor-sharp top specular bevel catch-light (`SourceAlpha OUT offsetDown(1.4dp)`, `0.95` white).
 *  5. Animated diagonal glass shimmer sheen masked strictly to the text silhouette (`BlendMode.DstIn`).
 * Strictly zero dark drop-shadows.
 */
@Composable
private fun SourceAlphaLiquidGlassName(
    text: String,
    shimmerClock: Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val displayText = remember(text) { text.trim().ifBlank { "Caller" } }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier.semantics { contentDescription = displayText }
    ) {
        val maxWidthPx = with(density) { maxWidth.toPx().roundToInt().coerceAtLeast(120) }
        val baseTextSizePx = with(density) { 48.sp.toPx() }
        val densityVal = density.density

        val rendered = remember(displayText, maxWidthPx, baseTextSizePx, densityVal) {
            renderSourceAlphaLiquidGlassBitmaps(
                text = displayText,
                baseTextSizePx = baseTextSizePx,
                maxWidthPx = maxWidthPx,
                density = densityVal
            )
        }

        val widthDp = with(density) { rendered.glassBitmap.width.toDp() }
        val heightDp = with(density) { rendered.glassBitmap.height.toDp() }

        // Smooth ease-in-out sweep across 20%..55% of the 4.8s cycle (matches @keyframes textGlassShimmer)
        val sweepProgress = when {
            shimmerClock < 0.20f -> 0f
            shimmerClock > 0.55f -> 1f
            else -> {
                val u = (shimmerClock - 0.20f) / 0.35f
                FastOutSlowInEasing.transform(u)
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(widthDp)
                .height(heightDp)
        ) {
            // Base SourceAlpha Liquid-Glass composited bitmap
            Image(
                bitmap = rendered.glassBitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )

            // Animated diagonal shimmer sheen masked strictly to the text silhouette
            if (shimmerClock in 0.19f..0.56f) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                ) {
                    val shimmerBandW = size.width * 0.56f
                    val startX = -shimmerBandW + (size.width + shimmerBandW * 2f) * sweepProgress
                    val endX = startX + shimmerBandW
                    val endY = size.height * 0.28f

                    drawRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.35f to Color.Transparent,
                                0.50f to Color.White.copy(alpha = 0.55f),
                                0.65f to Color.Transparent,
                                1.00f to Color.Transparent
                            ),
                            start = Offset(startX, 0f),
                            end = Offset(endX, endY)
                        )
                    )
                    drawImage(
                        image = rendered.alphaMaskBitmap,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                        blendMode = BlendMode.DstIn
                    )
                }
            }
        }
    }
}

private data class LiquidGlassRenderedBitmaps(
    val glassBitmap: ImageBitmap,
    val alphaMaskBitmap: ImageBitmap
)

private fun renderSourceAlphaLiquidGlassBitmaps(
    text: String,
    baseTextSizePx: Float,
    maxWidthPx: Int,
    density: Float
): LiquidGlassRenderedBitmaps {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        letterSpacing = -0.02f
        textAlign = Paint.Align.CENTER
        textSize = baseTextSizePx
    }

    val padX = (14f * density).roundToInt()
    val padY = (10f * density).roundToInt()
    val availableW = (maxWidthPx - padX * 2).coerceAtLeast(80)

    val rawMeasured = paint.measureText(text).coerceAtLeast(1f)
    if (rawMeasured > availableW) {
        val ratio = (availableW / rawMeasured).coerceIn(0.45f, 1f)
        paint.textSize = (baseTextSizePx * ratio).coerceAtLeast(22f * density)
    }

    val finalMeasuredW = paint.measureText(text)
    val fm = paint.fontMetrics
    val glyphHeight = (fm.descent - fm.ascent).coerceAtLeast(16f)

    val bmpW = (ceil(finalMeasuredW).toInt() + padX * 2).coerceIn(16, maxWidthPx.coerceAtLeast(64))
    val bmpH = (ceil(glyphHeight).toInt() + padY * 2).coerceAtLeast(16)
    val centerX = bmpW / 2f
    val baselineY = padY - fm.ascent

    // 1. Render crisp SourceAlpha silhouette bitmap
    val sourceAlphaBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val alphaCanvas = android.graphics.Canvas(sourceAlphaBmp)
    paint.color = android.graphics.Color.WHITE
    paint.shader = null
    alphaCanvas.drawText(text, centerX, baselineY, paint)

    // 2. Morphological inward erosion (radius ~ 0.9dp) via fast separable 1D min pass on alpha channel
    val erodeRadius = (0.9f * density).roundToInt().coerceIn(1, 3)
    val srcPixels = IntArray(bmpW * bmpH)
    sourceAlphaBmp.getPixels(srcPixels, 0, bmpW, 0, 0, bmpW, bmpH)
    val horizAlpha = IntArray(bmpW * bmpH)
    val erodedPixels = IntArray(bmpW * bmpH)

    for (y in 0 until bmpH) {
        val rowOffset = y * bmpW
        for (x in 0 until bmpW) {
            var minA = 255
            val xStart = (x - erodeRadius).coerceAtLeast(0)
            val xEnd = (x + erodeRadius).coerceAtMost(bmpW - 1)
            for (nx in xStart..xEnd) {
                val a = (srcPixels[rowOffset + nx] ushr 24) and 0xFF
                if (a < minA) minA = a
                if (minA == 0) break
            }
            horizAlpha[rowOffset + x] = minA
        }
    }
    for (y in 0 until bmpH) {
        val rowOffset = y * bmpW
        val yStart = (y - erodeRadius).coerceAtLeast(0)
        val yEnd = (y + erodeRadius).coerceAtMost(bmpH - 1)
        for (x in 0 until bmpW) {
            var minA = 255
            for (ny in yStart..yEnd) {
                val a = horizAlpha[ny * bmpW + x]
                if (a < minA) minA = a
                if (minA == 0) break
            }
            erodedPixels[rowOffset + x] = if (minA == 0) 0 else (minA shl 24) or 0x00FFFFFF
        }
    }

    val erodedBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    erodedBmp.setPixels(erodedPixels, 0, bmpW, 0, 0, bmpW, bmpH)

    // 3. Final composited liquid-glass bitmap (strictly zero dark shadows)
    val resultBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val outCanvas = android.graphics.Canvas(resultBmp)

    // Layer A: High-clarity vertical translucent liquid-glass fill (0.98 -> 0.80 -> 0.68 -> 0.92 white)
    val topY = baselineY + fm.ascent
    val bottomY = baselineY + fm.descent
    paint.shader = LinearGradient(
        0f, topY, 0f, bottomY,
        intArrayOf(
            android.graphics.Color.argb((0.98f * 255).roundToInt(), 255, 255, 255),
            android.graphics.Color.argb((0.80f * 255).roundToInt(), 255, 255, 255),
            android.graphics.Color.argb((0.68f * 255).roundToInt(), 255, 255, 255),
            android.graphics.Color.argb((0.92f * 255).roundToInt(), 255, 255, 255)
        ),
        floatArrayOf(0f, 0.38f, 0.68f, 1f),
        Shader.TileMode.CLAMP
    )
    outCanvas.drawText(text, centerX, baselineY, paint)
    paint.shader = null

    val dstOutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }
    val dstInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }

    // Layer B: Soft inner highlight glow (blur 2.2dp on eroded alpha, 0.22 white, clipped to SourceAlpha)
    val glowBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val glowCanvas = android.graphics.Canvas(glowBmp)
    val erodedAlphaOnly = erodedBmp.extractAlpha()
    val blurPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb((0.22f * 255).roundToInt(), 255, 255, 255)
        maskFilter = BlurMaskFilter((2.2f * density).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
    }
    glowCanvas.drawBitmap(erodedAlphaOnly, 0f, 0f, blurPaint)
    glowCanvas.drawBitmap(sourceAlphaBmp, 0f, 0f, dstInPaint)
    outCanvas.drawBitmap(glowBmp, 0f, 0f, null)
    erodedAlphaOnly.recycle()
    glowBmp.recycle()

    // Layer C: Perimeter-only outer glass rim (SourceAlpha OUT eroded, 0.85 white)
    val rimBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val rimCanvas = android.graphics.Canvas(rimBmp)
    rimCanvas.drawBitmap(sourceAlphaBmp, 0f, 0f, null)
    rimCanvas.drawBitmap(erodedBmp, 0f, 0f, dstOutPaint)
    val rimBlendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        alpha = (0.85f * 255).roundToInt()
    }
    outCanvas.drawBitmap(rimBmp, 0f, 0f, rimBlendPaint)
    rimBmp.recycle()
    erodedBmp.recycle()

    // Layer D: Top specular glass bevel catch-light (SourceAlpha OUT SourceAlpha shifted down 1.4dp, 0.95 white)
    val bevelBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val bevelCanvas = android.graphics.Canvas(bevelBmp)
    bevelCanvas.drawBitmap(sourceAlphaBmp, 0f, 0f, null)
    bevelCanvas.drawBitmap(sourceAlphaBmp, 0f, 1.4f * density, dstOutPaint)
    val bevelBlendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        alpha = (0.95f * 255).roundToInt()
    }
    outCanvas.drawBitmap(bevelBmp, 0f, 0f, bevelBlendPaint)
    bevelBmp.recycle()

    return LiquidGlassRenderedBitmaps(
        glassBitmap = resultBmp.asImageBitmap(),
        alphaMaskBitmap = sourceAlphaBmp.asImageBitmap()
    )
}

/**
 * Crystal-clear luminous white liquid-glass bottom swipe dock matching `.liquid-capsule`,
 * `.orb-red`, `.orb-green`, `.chevrons-track`, and elastic swipe physics from the PDF,
 * combined with our press-direction arrow flip (`<<<<` green->left default & green press,
 * `>>>>` red->right on red press) and smooth accept/decline commit transition flow.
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
    val confirmRippleProgress = remember { Animatable(0f) }

    var activeDirection by remember { mutableStateOf(IncomingSwipeDirection.IDLE_ACCEPT) }
    var isGreenPressed by remember { mutableStateOf(false) }
    var isRedPressed by remember { mutableStateOf(false) }
    var commitOutcome by remember { mutableStateOf(IncomingCommitOutcome.NONE) }
    var directionResetToken by remember { mutableIntStateOf(0) }
    var currentBias by remember { mutableFloatStateOf(0f) }

    val actionCommitted = commitOutcome != IncomingCommitOutcome.NONE

    LaunchedEffect(currentBias) {
        onSwipeAmbientBiasChanged(currentBias)
    }

    LaunchedEffect(directionResetToken, isGreenPressed, isRedPressed, actionCommitted) {
        if (!actionCommitted && !isGreenPressed && !isRedPressed && activeDirection != IncomingSwipeDirection.IDLE_ACCEPT) {
            delay(1_450L)
            if (!actionCommitted && !isGreenPressed && !isRedPressed) {
                activeDirection = IncomingSwipeDirection.IDLE_ACCEPT
            }
        }
    }

    // Idle breathing green pulse (`greenIdlePulse 2.4s ease-in-out infinite`)
    val infiniteTransition = rememberInfiniteTransition(label = "dock_idle_animations")
    val greenIdlePulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "green_idle_pulse"
    )

    val pillShape = RoundedCornerShape(9999.dp)
    val buttonSize = 70.dp
    val capsulePadding = 10.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 384.dp)
            .height(92.dp)
            .clip(pillShape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.White.copy(alpha = 0.28f),
                        0.5f to Color.White.copy(alpha = 0.14f),
                        1.0f to Color.White.copy(alpha = 0.20f)
                    )
                )
            )
            .drawWithContent {
                drawContent()

                // Delicate inner luminous glass rim (`inset 0 0 18px rgba(255,255,255,0.16)`)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.18f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.10f)
                        )
                    ),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    style = Stroke(width = 6.dp.toPx())
                )

                // `.liquid-capsule::before` — Top-left optical edge-glint specular highlight
                val topGlintLeft = size.width * 0.08f
                val topGlintWidth = size.width * 0.52f
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.40f to Color.White.copy(alpha = 0.96f),
                            0.78f to Color.White.copy(alpha = 0.45f),
                            1.00f to Color.Transparent
                        ),
                        startX = topGlintLeft,
                        endX = topGlintLeft + topGlintWidth
                    ),
                    topLeft = Offset(topGlintLeft, 1.dp.toPx()),
                    size = Size(topGlintWidth, 2.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )

                // `.liquid-capsule::after` — Bottom-right optical edge-glint specular highlight
                val botGlintWidth = size.width * 0.48f
                val botGlintLeft = size.width - size.width * 0.10f - botGlintWidth
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.55f to Color.White.copy(alpha = 0.78f),
                            1.00f to Color.Transparent
                        ),
                        startX = botGlintLeft,
                        endX = botGlintLeft + botGlintWidth
                    ),
                    topLeft = Offset(botGlintLeft, size.height - 2.5.dp.toPx()),
                    size = Size(botGlintWidth, 1.5.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
            .border(1.25.dp, Color.White.copy(alpha = 0.55f), pillShape)
            .padding(capsulePadding)
            .testTag("incoming_voice_swipe_dock")
    ) {
        val buttonPx = with(density) { buttonSize.toPx() }
        val innerWidthPx = with(density) { maxWidth.toPx() }
        val maxTravelPx = (innerWidthPx - buttonPx).coerceAtLeast(80f)
        val releaseCommitThresholdPx = maxTravelPx * 0.45f
        val instantCommitThresholdPx = maxTravelPx * 0.78f

        val greenDragFraction = (abs(greenOffsetX.value) / maxTravelPx).coerceIn(0f, 1f)
        val redDragFraction = (abs(redOffsetX.value) / maxTravelPx).coerceIn(0f, 1f)
        val activeProgress = maxOf(greenDragFraction, redDragFraction)

        val chevronsAlpha = if (actionCommitted) {
            0f
        } else {
            (1f - activeProgress * 1.9f).coerceIn(0f, 1f)
        }

        fun triggerAcceptCommit() {
            if (commitOutcome != IncomingCommitOutcome.NONE) return
            commitOutcome = IncomingCommitOutcome.ACCEPTED
            activeDirection = IncomingSwipeDirection.PRESS_ACCEPT
            currentBias = 1f
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onCommitTransitionStarted(true)
            scope.launch {
                launch {
                    confirmRippleProgress.snapTo(0f)
                    confirmRippleProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 480, easing = SpringSmoothEasing)
                    )
                }
                greenOffsetX.animateTo(
                    targetValue = -(maxTravelPx * 0.5f),
                    animationSpec = tween(durationMillis = 320, easing = SpringSmoothEasing)
                )
                delay(110L)
                onAccept()
            }
        }

        fun triggerRejectCommit() {
            if (commitOutcome != IncomingCommitOutcome.NONE) return
            commitOutcome = IncomingCommitOutcome.REJECTED
            activeDirection = IncomingSwipeDirection.PRESS_REJECT
            currentBias = -1f
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onCommitTransitionStarted(false)
            scope.launch {
                launch {
                    confirmRippleProgress.snapTo(0f)
                    confirmRippleProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 480, easing = SpringSmoothEasing)
                    )
                }
                redOffsetX.animateTo(
                    targetValue = maxTravelPx * 0.5f,
                    animationSpec = tween(durationMillis = 320, easing = SpringSmoothEasing)
                )
                delay(140L)
                onReject()
            }
        }

        // Center cascading chevrons (`<<<<` default / green press, smoothly flips to `>>>>` on red press)
        val pointRight = activeDirection == IncomingSwipeDirection.PRESS_REJECT
        val isPressedHighlight = activeDirection != IncomingSwipeDirection.IDLE_ACCEPT
        AnimatedContent(
            targetState = pointRight,
            transitionSpec = {
                val dir = if (targetState) 1 else -1
                (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { dir * it / 3 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(160)) { -dir * it / 3 })
            },
            label = "chevron_direction_transition",
            modifier = Modifier
                .align(Alignment.Center)
                .alpha(chevronsAlpha)
                .padding(
                    start = if (pointRight) 0.dp else 16.dp,
                    end = if (pointRight) 16.dp else 0.dp
                )
        ) { rightDir ->
            PdfCascadingChevrons(
                pointRight = rightDir,
                highlighted = isPressedHighlight,
                tintColor = when {
                    rightDir -> Color(0xFFFFB4AE)
                    isPressedHighlight -> Color(0xFFA7F3D0)
                    else -> Color.White.copy(alpha = 0.92f)
                }
            )
        }

        // Left: Glossy Red Decline Orb (`.orb-red`) — press shows >>>> arrows, swipe RIGHT to decline
        val redOtherFade = if (commitOutcome == IncomingCommitOutcome.ACCEPTED) {
            0f
        } else {
            (1f - greenDragFraction * 0.78f).coerceIn(0.22f, 1f)
        }
        val redOtherScale = if (commitOutcome == IncomingCommitOutcome.ACCEPTED) {
            0.82f
        } else {
            1f - greenDragFraction * 0.14f
        }
        val redScaleX = when {
            commitOutcome == IncomingCommitOutcome.REJECTED -> 1.08f
            isRedPressed -> 1f + redDragFraction * 0.08f
            else -> redOtherScale
        }
        val redScaleY = when {
            commitOutcome == IncomingCommitOutcome.REJECTED -> 1.08f
            isRedPressed -> 1f + redDragFraction * 0.03f
            else -> redOtherScale
        }

        PdfGlossyCallOrb(
            icon = Icons.Filled.CallEnd,
            iconSizeDp = 30,
            contentDescription = "Swipe right to decline call",
            radialColors = listOf(Color(0xFFFF6B57), Color(0xFFEF3829), Color(0xFFD42014)),
            glowColor = Color(0xFFEF3829),
            bottomInnerShade = Color(0xFFB91C1C),
            idlePulse = 0f,
            confirmRippleProgress = if (commitOutcome == IncomingCommitOutcome.REJECTED) confirmRippleProgress.value else 0f,
            confirmRippleColor = Color(0xFFF87171),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset(redOffsetX.value.roundToInt(), 0) }
                .graphicsLayer {
                    scaleX = redScaleX
                    scaleY = redScaleY
                    alpha = redOtherFade
                }
                .pointerInput(maxTravelPx, actionCommitted) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (commitOutcome != IncomingCommitOutcome.NONE) return@awaitEachGesture
                        isRedPressed = true
                        activeDirection = IncomingSwipeDirection.PRESS_REJECT
                        currentBias = -0.15f
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        var totalDrag = 0f
                        val pointerId = down.id
                        var crossedThreshold = false
                        var committedNow = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break
                            val dx = change.position.x - change.previousPosition.x
                            if (dx != 0f) {
                                change.consume()
                                totalDrag = (totalDrag + dx).coerceIn(0f, maxTravelPx)
                                val frac = (totalDrag / maxTravelPx).coerceIn(0f, 1f)
                                currentBias = -(0.15f + frac * 0.85f)
                                scope.launch { redOffsetX.snapTo(totalDrag) }

                                if (totalDrag >= releaseCommitThresholdPx && !crossedThreshold) {
                                    crossedThreshold = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (totalDrag < releaseCommitThresholdPx && crossedThreshold) {
                                    crossedThreshold = false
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
                                directionResetToken += 1
                                scope.launch {
                                    if (totalDrag < maxTravelPx * 0.10f) {
                                        redOffsetX.animateTo(
                                            targetValue = (maxTravelPx * 0.16f).coerceAtMost(38f),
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

        // Right: Glossy Green Accept Orb (`.orb-green`) — press intensifies <<<< arrows, swipe LEFT to accept
        val greenOtherFade = if (commitOutcome == IncomingCommitOutcome.REJECTED) {
            0f
        } else {
            (1f - redDragFraction * 0.78f).coerceIn(0.22f, 1f)
        }
        val greenOtherScale = if (commitOutcome == IncomingCommitOutcome.REJECTED) {
            0.82f
        } else {
            1f - redDragFraction * 0.14f
        }
        val greenScaleX = when {
            commitOutcome == IncomingCommitOutcome.ACCEPTED -> 1.08f
            isGreenPressed -> 1f + greenDragFraction * 0.08f
            else -> greenOtherScale
        }
        val greenScaleY = when {
            commitOutcome == IncomingCommitOutcome.ACCEPTED -> 1.08f
            isGreenPressed -> 1f + greenDragFraction * 0.03f
            else -> greenOtherScale
        }

        PdfGlossyCallOrb(
            icon = Icons.Filled.Call,
            iconSizeDp = 28,
            contentDescription = "Swipe left to accept call",
            radialColors = listOf(Color(0xFF5EE87D), Color(0xFF24C652), Color(0xFF159E3C)),
            glowColor = Color(0xFF24C652),
            bottomInnerShade = Color(0xFF15803D),
            idlePulse = if (!actionCommitted && !isGreenPressed && !isRedPressed) greenIdlePulse else 0f,
            confirmRippleProgress = if (commitOutcome == IncomingCommitOutcome.ACCEPTED) confirmRippleProgress.value else 0f,
            confirmRippleColor = Color(0xFF4ADE80),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset { IntOffset(greenOffsetX.value.roundToInt(), 0) }
                .graphicsLayer {
                    scaleX = greenScaleX
                    scaleY = greenScaleY
                    alpha = greenOtherFade
                }
                .pointerInput(maxTravelPx, actionCommitted) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (commitOutcome != IncomingCommitOutcome.NONE) return@awaitEachGesture
                        isGreenPressed = true
                        activeDirection = IncomingSwipeDirection.PRESS_ACCEPT
                        currentBias = 0.15f
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        var totalDrag = 0f
                        val pointerId = down.id
                        var crossedThreshold = false
                        var committedNow = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break
                            val dx = change.position.x - change.previousPosition.x
                            if (dx != 0f) {
                                change.consume()
                                totalDrag = (totalDrag + dx).coerceIn(-maxTravelPx, 0f)
                                val absDrag = abs(totalDrag)
                                val frac = (absDrag / maxTravelPx).coerceIn(0f, 1f)
                                currentBias = 0.15f + frac * 0.85f
                                scope.launch { greenOffsetX.snapTo(totalDrag) }

                                if (absDrag >= releaseCommitThresholdPx && !crossedThreshold) {
                                    crossedThreshold = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (absDrag < releaseCommitThresholdPx && crossedThreshold) {
                                    crossedThreshold = false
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
                                directionResetToken += 1
                                scope.launch {
                                    if (abs(totalDrag) < maxTravelPx * 0.10f) {
                                        greenOffsetX.animateTo(
                                            targetValue = -(maxTravelPx * 0.16f).coerceAtMost(38f),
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

/**
 * Glossy 70dp circular orb matching `.call-orb`, `.orb-red`, `.orb-green`, top specular highlight
 * (`::before`), idle emerald pulse ring (`greenIdlePulse`), and expanding confirmation ripple (`::after`).
 */
@Composable
private fun PdfGlossyCallOrb(
    icon: ImageVector,
    iconSizeDp: Int,
    contentDescription: String,
    radialColors: List<Color>,
    glowColor: Color,
    bottomInnerShade: Color,
    idlePulse: Float,
    confirmRippleProgress: Float,
    confirmRippleColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(70.dp)
            .drawBehind {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseR = size.minDimension / 2f

                // Outer soft colored drop glow (`0 6px 18px rgba(..., 0.32..0.44)`)
                val glowAlpha = 0.32f + 0.12f * idlePulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = glowAlpha),
                            Color.Transparent
                        ),
                        center = Offset(center.x, center.y + 5.dp.toPx()),
                        radius = baseR + 14.dp.toPx()
                    ),
                    radius = baseR + 14.dp.toPx(),
                    center = Offset(center.x, center.y + 5.dp.toPx())
                )

                // Idle green pulse ring (`0 0 0 0..7px rgba(74, 222, 128, 0.45..0)`)
                if (idlePulse > 0.01f) {
                    drawCircle(
                        color = Color(0xFF4ADE80).copy(alpha = 0.45f * (1f - idlePulse)),
                        radius = baseR + 7.dp.toPx() * idlePulse,
                        center = center,
                        style = Stroke(width = (1.5f + 2f * (1f - idlePulse)).dp.toPx())
                    )
                }

                // Expanding confirmation glass ripple ring (`orbRipple`: scale 0.95 -> 1.70, alpha 0.92 -> 0)
                if (confirmRippleProgress > 0.01f && confirmRippleProgress < 0.99f) {
                    val rippleScale = 0.95f + (1.70f - 0.95f) * confirmRippleProgress
                    val rippleAlpha = 0.82f * (1f - confirmRippleProgress)
                    drawCircle(
                        color = confirmRippleColor.copy(alpha = rippleAlpha),
                        radius = (baseR + 4.dp.toPx()) * rippleScale,
                        center = center,
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
            }
            .clip(CircleShape)
            .drawBehind {
                // `radial-gradient(circle at 50% 28%, ...)`
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.00f to radialColors[0],
                            0.62f to radialColors[1],
                            1.00f to radialColors[2]
                        ),
                        center = Offset(size.width * 0.50f, size.height * 0.28f),
                        radius = size.maxDimension * 0.82f
                    )
                )
            }
            .drawWithContent {
                // `.call-orb::before` — Top specular highlight dome (`top 4dp, left/right 12dp, height 24dp`)
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.62f),
                            Color.Transparent
                        ),
                        startY = 4.dp.toPx(),
                        endY = 28.dp.toPx()
                    ),
                    topLeft = Offset(12.dp.toPx(), 4.dp.toPx()),
                    size = Size(size.width - 24.dp.toPx(), 24.dp.toPx())
                )
                // Subtle bottom inner depth arc (`inset 0 -3px 6px rgba(..., 0.22)`)
                drawArc(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, bottomInnerShade.copy(alpha = 0.28f))
                    ),
                    startAngle = 25f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                    size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawContent()
            }
            .border(1.dp, Color.White.copy(alpha = 0.60f), CircleShape)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSizeDp.dp)
        )
    }
}

/**
 * Cascading 4-chevron wave matching `.chevrons-track` & `@keyframes chevronWave`
 * (`18dp × 28dp`, `4dp` gap, `2.6dp` stroke, `1.5s` staggered `0.16s`, opacity `0.22 -> 0.96`,
 * `±2dp` glide), supporting both right-to-left (`<<<<`) and left-to-right (`>>>>`) when red is pressed.
 */
@Composable
private fun PdfCascadingChevrons(
    pointRight: Boolean,
    highlighted: Boolean,
    tintColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pdf_chevron_wave")
    val clock by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (highlighted) 950 else 1500,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "pdf_chevron_clock"
    )

    Canvas(
        modifier = modifier
            .width(84.dp)
            .height(28.dp)
    ) {
        val count = 4
        val itemW = 18.dp.toPx()
        val gap = 4.dp.toPx()
        val totalW = count * itemW + (count - 1) * gap
        val startX = (size.width - totalW) / 2f
        val strokeW = (if (highlighted) 2.9f else 2.6f).dp.toPx()
        val chevronW = 8.dp.toPx()
        val chevronHalfH = 9.dp.toPx()
        val centerY = size.height / 2f
        val staggerFraction = 0.16f / 1.50f

        for (i in 0 until count) {
            // Right-to-left stagger (3->2->1->0) for accept, left-to-right (0->1->2->3) for reject
            val orderIndex = if (pointRight) i else (count - 1 - i)
            var t = (clock - orderIndex * staggerFraction) % 1f
            if (t < 0f) t += 1f

            // Peak at 45% (matching @keyframes chevronWave 0%->45%->100% ease-in-out)
            val wave = if (t <= 0.45f) {
                val u = t / 0.45f
                0.5f - 0.5f * cos(u * PI).toFloat()
            } else {
                val u = (t - 0.45f) / 0.55f
                0.5f + 0.5f * cos(u * PI).toFloat()
            }

            val minAlpha = if (highlighted) 0.30f else 0.22f
            val alpha = minAlpha + (0.96f - minAlpha) * wave
            val shiftPx = (if (highlighted) 3.dp.toPx() else 2.dp.toPx()) * (1f - 2f * wave) *
                (if (pointRight) -1f else 1f)

            val cx = startX + i * (itemW + gap) + itemW * 0.5f + shiftPx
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
                    width = strokeW,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

/**
 * Translucent glassmorphism container for active & outgoing voice/video call controls,
 * matching the crystal optical highlights and luminous rim of the incoming liquid-glass dock.
 */
@Composable
fun GlassmorphismCallControlContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val dockShape = RoundedCornerShape(36.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 400.dp)
            .clip(dockShape)
            // Subtle dark-frosted depth layer so buttons & white labels stay crisp on bright blurred photos
            .background(Color(0xFF0A0F1A).copy(alpha = 0.36f))
            // Layered translucent glass sheen gradient
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.White.copy(alpha = 0.24f),
                        0.45f to Color.White.copy(alpha = 0.10f),
                        1.00f to Color.White.copy(alpha = 0.16f)
                    )
                )
            )
            .drawWithContent {
                drawContent()
                val cr = 36.dp.toPx()
                // Soft inner luminous glass rim
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.18f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.10f)
                        )
                    ),
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(width = 4.dp.toPx())
                )
                // Top-left optical specular edge glint
                val topLeftX = size.width * 0.08f
                val topGlintW = size.width * 0.56f
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.38f to Color.White.copy(alpha = 0.88f),
                            0.78f to Color.White.copy(alpha = 0.38f),
                            1.00f to Color.Transparent
                        ),
                        startX = topLeftX,
                        endX = topLeftX + topGlintW
                    ),
                    topLeft = Offset(topLeftX, 1.dp.toPx()),
                    size = Size(topGlintW, 1.8.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                // Bottom-right specular catch-light
                val botGlintW = size.width * 0.44f
                val botLeftX = size.width - size.width * 0.10f - botGlintW
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.55f to Color.White.copy(alpha = 0.65f),
                            1.00f to Color.Transparent
                        ),
                        startX = botLeftX,
                        endX = botLeftX + botGlintW
                    ),
                    topLeft = Offset(botLeftX, size.height - 2.2.dp.toPx()),
                    size = Size(botGlintW, 1.4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
            .border(1.2.dp, Color.White.copy(alpha = 0.46f), dockShape)
    ) {
        content()
    }
}

/**
 * Liquid-glass circular option button for voice/video call controls (Mute, Speaker, Video, Flip, End Call).
 * Features translucent crystal fill, top specular highlight dome, rim lighting, and spring press feedback.
 */
@Composable
fun LiquidGlassCallOptionButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    activeAccent: Color? = null,
    destructive: Boolean = false,
    buttonSizeDp: Int = 60,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "liquid_option_scale"
    )

    val iconTint = when {
        destructive -> Color.White
        active && activeAccent == null -> Color(0xFF0A101B)
        active && activeAccent != null -> Color.White
        else -> Color.White
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(buttonSizeDp.dp)
                .scale(pressScale)
                .drawBehind {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val r = size.minDimension / 2f
                    val glowTint = when {
                        destructive -> Color(0xFFEF3829)
                        active && activeAccent != null -> activeAccent
                        active -> Color.White
                        else -> Color.Black
                    }
                    val glowAlpha = when {
                        destructive -> 0.40f
                        active -> 0.30f
                        else -> 0.22f
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowTint.copy(alpha = glowAlpha), Color.Transparent),
                            center = Offset(center.x, center.y + 4.dp.toPx()),
                            radius = r + 12.dp.toPx()
                        ),
                        radius = r + 12.dp.toPx(),
                        center = Offset(center.x, center.y + 4.dp.toPx())
                    )
                }
                .clip(CircleShape)
                .drawBehind {
                    when {
                        destructive -> {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0.00f to Color(0xFFFF6B57),
                                        0.62f to Color(0xFFEF3829),
                                        1.00f to Color(0xFFD42014)
                                    ),
                                    center = Offset(size.width * 0.50f, size.height * 0.28f),
                                    radius = size.maxDimension * 0.82f
                                )
                            )
                        }
                        active && activeAccent != null -> {
                            drawCircle(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        activeAccent.copy(alpha = 0.72f),
                                        activeAccent.copy(alpha = 0.42f)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height)
                                )
                            )
                        }
                        active -> {
                            // Luminous frosted pearl liquid glass when toggled on
                            drawCircle(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.95f),
                                        Color(0xFFE6EEF8).copy(alpha = 0.82f)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height)
                                )
                            )
                        }
                        else -> {
                            // Translucent frosted liquid glass orb
                            drawCircle(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (isPressed) 0.34f else 0.26f),
                                        Color.White.copy(alpha = if (isPressed) 0.16f else 0.10f)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height)
                                )
                            )
                        }
                    }
                }
                .drawWithContent {
                    // Top liquid-glass specular dome highlight
                    drawOval(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (destructive) 0.56f else if (active && activeAccent == null) 0.70f else 0.48f),
                                Color.Transparent
                            ),
                            startY = 3.dp.toPx(),
                            endY = (buttonSizeDp * 0.38f).dp.toPx()
                        ),
                        topLeft = Offset((buttonSizeDp * 0.18f).dp.toPx(), 3.dp.toPx()),
                        size = Size(size.width - (buttonSizeDp * 0.36f).dp.toPx(), (buttonSizeDp * 0.34f).dp.toPx())
                    )
                    // Subtle bottom inner depth arc
                    drawArc(
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                if (destructive) Color(0xFFB91C1C).copy(alpha = 0.30f) else Color.White.copy(alpha = 0.16f)
                            )
                        ),
                        startAngle = 25f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                        size = Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawContent()
                }
                .border(
                    width = 1.1.dp,
                    color = when {
                        destructive -> Color.White.copy(alpha = 0.60f)
                        active && activeAccent != null -> Color.White.copy(alpha = 0.72f)
                        active -> Color.White.copy(alpha = 0.88f)
                        else -> Color.White.copy(alpha = 0.52f)
                    },
                    shape = CircleShape
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size((buttonSizeDp * 0.44f).dp)
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.94f),
            maxLines = 1
        )
    }
}

/**
 * Frosted liquid-glass status capsule pill for live call timer, ringing status, or busy alert.
 */
@Composable
fun LiquidGlassStatusPill(
    dotColor: Color,
    isAlert: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val pillShape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(pillShape)
            .background(
                if (isAlert) Color(0xFF3A1214).copy(alpha = 0.56f)
                else Color(0xFF0A0F1A).copy(alpha = 0.34f)
            )
            .background(
                Brush.verticalGradient(
                    listOf(
                        if (isAlert) Color(0xFFFF6B57).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.22f),
                        if (isAlert) Color(0xFFFF453A).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.08f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = if (isAlert) Color(0xFFFF8A80).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.48f),
                shape = pillShape
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(8.dp))
            content()
        }
    }
}
