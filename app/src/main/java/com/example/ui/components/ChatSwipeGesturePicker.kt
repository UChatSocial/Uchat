package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.SoundEffectConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoNotDisturbAlt
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.security.AppLockTimeout
import com.example.ui.theme.AppStrings
import com.example.ui.theme.ChatSwipeAction
import com.example.ui.theme.LocalUChatColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class SwipeDirection {
    LEFT_TO_RIGHT,
    RIGHT_TO_LEFT
}

data class ChatSwipeActionVisual(
    val label: String,
    val icon: ImageVector,
    val color: Color
)

fun swipeActionVisualFor(action: ChatSwipeAction, strings: AppStrings): ChatSwipeActionVisual = when (action) {
    ChatSwipeAction.NONE -> ChatSwipeActionVisual(
        label = strings.swipeNoAction,
        icon = Icons.Filled.DoNotDisturbAlt,
        color = Color(0xFF64748B)
    )
    ChatSwipeAction.MUTE -> ChatSwipeActionVisual(
        label = strings.swipeMute,
        icon = Icons.AutoMirrored.Filled.VolumeOff,
        color = Color(0xFFF59E0B)
    )
    ChatSwipeAction.DELETE -> ChatSwipeActionVisual(
        label = strings.swipeDelete,
        icon = Icons.Filled.Delete,
        color = Color(0xFFC87255)
    )
    ChatSwipeAction.ARCHIVE -> ChatSwipeActionVisual(
        label = strings.swipeArchive,
        icon = Icons.Filled.Archive,
        color = Color(0xFF38A1DB)
    )
    ChatSwipeAction.PIN -> ChatSwipeActionVisual(
        label = strings.swipePin,
        icon = Icons.Filled.PushPin,
        color = Color(0xFF22C55E)
    )
}

/**
 * Lightweight zero-latency mechanical watch-crown tick sound synthesizer.
 * Generates an ~11ms crisp tactile woody/metallic click PCM sample played via AudioTrack
 * with automatic fallback to standard Android View click feedback.
 */
class CrownTickSoundPlayer {
    private val sampleRate = 44_100
    private val pcmSamples: ShortArray = synthesizeCrownTick()
    private val audioTrack: AudioTrack? = runCatching {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val bufferBytes = pcmSamples.size * 2
        AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
            .apply {
                write(pcmSamples, 0, pcmSamples.size)
                setVolume(0.45f)
            }
    }.getOrNull()

    private fun synthesizeCrownTick(): ShortArray {
        val durationSec = 0.011 // 11 ms crisp mechanical tick
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            // Sharp attack + fast exponential decay simulating a precision watch crown detent
            val envelope = exp(-t * 420.0)
            val body = sin(2.0 * PI * 1850.0 * t) * 0.65 +
                sin(2.0 * PI * 3650.0 * t) * 0.35
            val transient = if (i < 16) (1.0 - i / 16.0) * 0.45 else 0.0
            val sample = ((body + transient) * envelope * 0.72).coerceIn(-1.0, 1.0)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    fun playTick(fallbackView: View?) {
        val played = runCatching {
            val track = audioTrack ?: return@runCatching false
            if (track.state != AudioTrack.STATE_INITIALIZED) return@runCatching false
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.reloadStaticData()
            track.play()
            true
        }.getOrDefault(false)
        if (!played) {
            runCatching { fallbackView?.playSoundEffect(SoundEffectConstants.CLICK) }
        }
    }

    fun release() {
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
    }
}

fun triggerCrownHapticTick(
    context: Context,
    haptic: HapticFeedback,
    heavy: Boolean = false
) {
    haptic.performHapticFeedback(
        if (heavy) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
    )
    runCatching {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val effectId = if (heavy) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK
                vibrator.vibrate(VibrationEffect.createPredefined(effectId))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(if (heavy) 24L else 12L, if (heavy) 190 else 130)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(if (heavy) 24L else 12L)
            }
        }
    }
}

/**
 * Telegram-inspired "Chat list swipe gesture" picker card featuring:
 * - Left: live animated mini chat row sliding to reveal the colored action tile & icon.
 * - Right: 3D cylindrical crowning wheel picker with dual accent divider rails,
 *          haptic ticks, and synthesized mechanical crown click sound on scroll.
 */
@Composable
fun ChatSwipeGesturePickerCard(
    selectedAction: ChatSwipeAction,
    strings: AppStrings,
    onActionSelected: (ChatSwipeAction) -> Unit,
    modifier: Modifier = Modifier,
    direction: SwipeDirection = SwipeDirection.LEFT_TO_RIGHT,
    title: String = strings.chatListSwipeGesture,
    subtitle: String? = null,
    testTagPrefix: String = "swipe_ltr"
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isDark = LocalUChatColors.current.isDarkTheme
    val density = LocalDensity.current

    val soundPlayer = remember { CrownTickSoundPlayer() }
    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }

    val options = ChatSwipeAction.entries
    val optionCount = options.size
    val loopCycles = 2000
    val totalVirtualItems = optionCount * loopCycles
    val centerBase = (loopCycles / 2) * optionCount
    val initialVirtualIndex = remember {
        centerBase + options.indexOf(selectedAction).coerceAtLeast(0)
    }
    val wheelState = rememberLazyListState(initialFirstVisibleItemIndex = initialVirtualIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = wheelState)

    val itemHeight = 44.dp
    val accentLineColor = if (isDark) Color(0xFF569CD6) else MaterialTheme.colorScheme.primary
    val titleAccentColor = if (isDark) Color(0xFF6AB2F2) else MaterialTheme.colorScheme.primary

    // Determine whichever virtual wheel slot is closest to the center rail
    val centeredVirtualIndex by remember {
        derivedStateOf {
            val layoutInfo = wheelState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) {
                wheelState.firstVisibleItemIndex.coerceIn(0, totalVirtualItems - 1)
            } else {
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visible.minByOrNull { item ->
                    abs((item.offset + item.size / 2) - viewportCenter)
                }?.index?.coerceIn(0, totalVirtualItems - 1)
                    ?: wheelState.firstVisibleItemIndex.coerceIn(0, totalVirtualItems - 1)
            }
        }
    }
    val centeredOptionIndex = ((centeredVirtualIndex % optionCount) + optionCount) % optionCount

    // Track last announced virtual index so every crown step plays crisp haptic + tick sound infinitely
    var lastNotifiedVirtualIndex by remember { mutableIntStateOf(initialVirtualIndex) }
    val previewBounce = remember { Animatable(0f) }

    LaunchedEffect(centeredVirtualIndex) {
        if (centeredVirtualIndex != lastNotifiedVirtualIndex) {
            lastNotifiedVirtualIndex = centeredVirtualIndex
            val nextAction = options[((centeredVirtualIndex % optionCount) + optionCount) % optionCount]
            triggerCrownHapticTick(context, haptic, heavy = false)
            scope.launch(Dispatchers.Default) {
                soundPlayer.playTick(view)
            }
            onActionSelected(nextAction)
            previewBounce.snapTo(1f)
            previewBounce.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    // Sync wheel if external preference changes while on screen (shortest circular delta)
    LaunchedEffect(selectedAction) {
        val targetMod = options.indexOf(selectedAction).coerceAtLeast(0)
        if (targetMod != centeredOptionIndex && !wheelState.isScrollInProgress) {
            var delta = targetMod - centeredOptionIndex
            if (delta > optionCount / 2) delta -= optionCount
            if (delta < -optionCount / 2) delta += optionCount
            val targetVirtual = (centeredVirtualIndex + delta).coerceIn(0, totalVirtualItems - 1)
            lastNotifiedVirtualIndex = targetVirtual
            wheelState.animateScrollToItem(targetVirtual)
        }
    }

    val currentOption = options[centeredOptionIndex]
    val currentVisual = swipeActionVisualFor(currentOption, strings)
    val animatedTileColor by animateColorAsState(
        targetValue = currentVisual.color,
        animationSpec = tween(220),
        label = "swipe_preview_tile_color"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag("${testTagPrefix}_picker_card")
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = titleAccentColor
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight * 3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left: Live animated mini chat preview card demonstrating the chosen direction (or Off for No Action)
            val cardSurfaceBg = if (isDark) Color(0xFF141518) else Color(0xFFF3F6FA)
            val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
            val skeletonMuted = if (isDark) Color(0xFF2D2F34) else Color(0xFFD5DCE6)
            val bounceSlidePx = with(density) { (previewBounce.value * 8.dp.toPx()) }

            Box(
                modifier = Modifier
                    .weight(1.08f)
                    .height(68.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (currentOption == ChatSwipeAction.NONE) cardSurfaceBg else animatedTileColor)
                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                    .clickable {
                        val nextVirtual = (centeredVirtualIndex + 1).coerceAtMost(totalVirtualItems - 1)
                        scope.launch { wheelState.animateScrollToItem(nextVirtual) }
                    }
                    .testTag("${testTagPrefix}_preview_tile")
            ) {
                if (currentOption == ChatSwipeAction.NONE) {
                    // Calm non-sliding preview when No Action is selected
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(skeletonMuted)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(skeletonMuted)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(58.dp)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(skeletonMuted)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Filled.DoNotDisturbAlt,
                            contentDescription = strings.swipeNoAction,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (direction == SwipeDirection.LEFT_TO_RIGHT) {
                            // Action block revealed on LEFT, chat skeleton slides RIGHT
                            Box(
                                modifier = Modifier
                                    .weight(0.38f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedContent(
                                    targetState = currentVisual,
                                    transitionSpec = {
                                        (scaleIn(
                                            initialScale = 0.65f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        ) + fadeIn(tween(150))) togetherWith
                                            (scaleOut(targetScale = 0.7f, animationSpec = tween(120)) + fadeOut(tween(120)))
                                    },
                                    label = "swipe_preview_icon_ltr"
                                ) { visual ->
                                    Icon(
                                        imageVector = visual.icon,
                                        contentDescription = visual.label,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .graphicsLayer {
                                                val bump = 1f + previewBounce.value * 0.14f
                                                scaleX = bump
                                                scaleY = bump
                                            }
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(0.62f)
                                    .fillMaxHeight()
                                    .graphicsLayer { translationX = bounceSlidePx }
                                    .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
                                    .background(cardSurfaceBg)
                                    .border(
                                        width = 0.8.dp,
                                        color = cardBorder,
                                        shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)
                                    )
                                    .clipToBounds()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .padding(start = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(skeletonMuted)
                                    )
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                        modifier = Modifier.padding(end = 6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(34.dp)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(skeletonMuted)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(56.dp)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(skeletonMuted)
                                        )
                                    }
                                }
                            }
                        } else {
                            // RIGHT_TO_LEFT: Chat skeleton slides LEFT, action block revealed on RIGHT
                            Box(
                                modifier = Modifier
                                    .weight(0.62f)
                                    .fillMaxHeight()
                                    .graphicsLayer { translationX = -bounceSlidePx }
                                    .clip(RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
                                    .background(cardSurfaceBg)
                                    .border(
                                        width = 0.8.dp,
                                        color = cardBorder,
                                        shape = RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp)
                                    )
                                    .clipToBounds()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .padding(start = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(skeletonMuted)
                                    )
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                        modifier = Modifier.padding(end = 6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(34.dp)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(skeletonMuted)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(56.dp)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(skeletonMuted)
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(0.38f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedContent(
                                    targetState = currentVisual,
                                    transitionSpec = {
                                        (scaleIn(
                                            initialScale = 0.65f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        ) + fadeIn(tween(150))) togetherWith
                                            (scaleOut(targetScale = 0.7f, animationSpec = tween(120)) + fadeOut(tween(120)))
                                    },
                                    label = "swipe_preview_icon_rtl"
                                ) { visual ->
                                    Icon(
                                        imageVector = visual.icon,
                                        contentDescription = visual.label,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .graphicsLayer {
                                                val bump = 1f + previewBounce.value * 0.14f
                                                scaleX = bump
                                                scaleY = bump
                                            }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Right: 3D Cylindrical Crowning Scroll Wheel Picker with dual horizontal accent lines
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(itemHeight * 3)
                    .testTag("${testTagPrefix}_crown_wheel"),
                contentAlignment = Alignment.Center
            ) {
                // Top & bottom center selection divider rails
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .align(Alignment.Center)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.8.dp)
                            .align(Alignment.TopCenter)
                            .background(accentLineColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.8.dp)
                            .align(Alignment.BottomCenter)
                            .background(accentLineColor)
                    )
                }

                LazyColumn(
                    state = wheelState,
                    flingBehavior = flingBehavior,
                    contentPadding = PaddingValues(vertical = itemHeight),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(count = totalVirtualItems, key = { it }) { virtualIdx ->
                        val option = options[((virtualIdx % optionCount) + optionCount) % optionCount]
                        val visual = swipeActionVisualFor(option, strings)
                        // Continuous 3D crown curvature computed from live scroll offset
                        val distanceFromCenter by remember {
                            derivedStateOf {
                                val layoutInfo = wheelState.layoutInfo
                                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
                                val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == virtualIdx }
                                if (itemInfo == null || itemInfo.size == 0) {
                                    (virtualIdx - centeredVirtualIndex).toFloat().coerceIn(-1.5f, 1.5f)
                                } else {
                                    val itemCenter = itemInfo.offset + itemInfo.size / 2f
                                    ((itemCenter - viewportCenter) / itemInfo.size.toFloat()).coerceIn(-1.5f, 1.5f)
                                }
                            }
                        }
                        val absDist = abs(distanceFromCenter)
                        val isCenter = absDist < 0.42f

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(itemHeight)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    scope.launch {
                                        wheelState.animateScrollToItem(virtualIdx)
                                    }
                                }
                                .graphicsLayer {
                                    cameraDistance = 12f * density.density
                                    rotationX = (-distanceFromCenter * 34f).coerceIn(-48f, 48f)
                                    val scale = (1f - absDist * 0.14f).coerceIn(0.76f, 1f)
                                    scaleX = scale
                                    scaleY = (1f - absDist * 0.18f).coerceIn(0.72f, 1f)
                                    alpha = (1f - absDist * 0.58f).coerceIn(0.28f, 1f)
                                }
                                .testTag(
                                    if (isCenter) "swipe_action_${option.id}" else "swipe_action_${option.id}_$virtualIdx"
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = visual.label,
                                fontSize = if (isCenter) 18.sp else 16.sp,
                                fontWeight = if (isCenter) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCenter) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Auto-Lock Timer picker card featuring the exact same 3D cylindrical infinite-looping
 * crowning scroll wheel, haptic detents, and synthesized mechanical crown click sound as the
 * Chat List Swipe Gesture picker.
 */
@Composable
fun AutoLockTimerCrownPickerCard(
    selectedTimeout: AppLockTimeout,
    onTimeoutSelected: (AppLockTimeout) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isDark = LocalUChatColors.current.isDarkTheme
    val density = LocalDensity.current

    val soundPlayer = remember { CrownTickSoundPlayer() }
    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }

    val options = AppLockTimeout.entries
    val optionCount = options.size
    val loopCycles = 2000
    val totalVirtualItems = optionCount * loopCycles
    val centerBase = (loopCycles / 2) * optionCount
    val initialVirtualIndex = remember {
        centerBase + options.indexOf(selectedTimeout).coerceAtLeast(0)
    }
    val wheelState = rememberLazyListState(initialFirstVisibleItemIndex = initialVirtualIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = wheelState)

    val itemHeight = 44.dp
    val accentLineColor = if (isDark) Color(0xFF569CD6) else MaterialTheme.colorScheme.primary
    val titleAccentColor = if (isDark) Color(0xFF6AB2F2) else MaterialTheme.colorScheme.primary

    val centeredVirtualIndex by remember {
        derivedStateOf {
            val layoutInfo = wheelState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) {
                wheelState.firstVisibleItemIndex.coerceIn(0, totalVirtualItems - 1)
            } else {
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visible.minByOrNull { item ->
                    abs((item.offset + item.size / 2) - viewportCenter)
                }?.index?.coerceIn(0, totalVirtualItems - 1)
                    ?: wheelState.firstVisibleItemIndex.coerceIn(0, totalVirtualItems - 1)
            }
        }
    }
    val centeredOptionIndex = ((centeredVirtualIndex % optionCount) + optionCount) % optionCount

    var lastNotifiedVirtualIndex by remember { mutableIntStateOf(initialVirtualIndex) }
    val previewBounce = remember { Animatable(0f) }

    LaunchedEffect(centeredVirtualIndex) {
        if (centeredVirtualIndex != lastNotifiedVirtualIndex) {
            lastNotifiedVirtualIndex = centeredVirtualIndex
            val nextTimeout = options[((centeredVirtualIndex % optionCount) + optionCount) % optionCount]
            triggerCrownHapticTick(context, haptic, heavy = false)
            scope.launch(Dispatchers.Default) {
                soundPlayer.playTick(view)
            }
            onTimeoutSelected(nextTimeout)
            previewBounce.snapTo(1f)
            previewBounce.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    LaunchedEffect(selectedTimeout) {
        val targetMod = options.indexOf(selectedTimeout).coerceAtLeast(0)
        if (targetMod != centeredOptionIndex && !wheelState.isScrollInProgress) {
            var delta = targetMod - centeredOptionIndex
            if (delta > optionCount / 2) delta -= optionCount
            if (delta < -optionCount / 2) delta += optionCount
            val targetVirtual = (centeredVirtualIndex + delta).coerceIn(0, totalVirtualItems - 1)
            lastNotifiedVirtualIndex = targetVirtual
            wheelState.animateScrollToItem(targetVirtual)
        }
    }

    val currentOption = options[centeredOptionIndex]

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("auto_lock_timer_crown_card")
    ) {
        Text(
            text = "Auto-Lock Timer",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = titleAccentColor
        )
        Text(
            text = "Scroll to choose how long UChat waits in background before locking",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight * 3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left: Animated glass timer status tile
            val tileBg = if (isDark) Color(0xFF141822) else Color(0xFFF0F4FA)
            val tileBorder = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(82.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.16f),
                                tileBg
                            )
                        )
                    )
                    .border(1.dp, tileBorder, RoundedCornerShape(16.dp))
                    .clickable {
                        val nextVirtual = (centeredVirtualIndex + 1).coerceAtMost(totalVirtualItems - 1)
                        scope.launch { wheelState.animateScrollToItem(nextVirtual) }
                    }
                    .testTag("auto_lock_timer_preview_tile"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer {
                                val bump = 1f + previewBounce.value * 0.14f
                                scaleX = bump
                                scaleY = bump
                            }
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LockClock,
                            contentDescription = "Auto-lock timer",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Lock after",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AnimatedContent(
                            targetState = currentOption.label,
                            transitionSpec = {
                                (scaleIn(initialScale = 0.85f, animationSpec = tween(140)) + fadeIn(tween(140))) togetherWith
                                    (scaleOut(targetScale = 0.85f, animationSpec = tween(110)) + fadeOut(tween(110)))
                            },
                            label = "auto_lock_timer_label"
                        ) { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Right: 3D Cylindrical Infinite Crowning Scroll Wheel
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(itemHeight * 3)
                    .testTag("auto_lock_timer_crown_wheel"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .align(Alignment.Center)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.8.dp)
                            .align(Alignment.TopCenter)
                            .background(accentLineColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.8.dp)
                            .align(Alignment.BottomCenter)
                            .background(accentLineColor)
                    )
                }

                LazyColumn(
                    state = wheelState,
                    flingBehavior = flingBehavior,
                    contentPadding = PaddingValues(vertical = itemHeight),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(count = totalVirtualItems, key = { it }) { virtualIdx ->
                        val option = options[((virtualIdx % optionCount) + optionCount) % optionCount]
                        val distanceFromCenter by remember {
                            derivedStateOf {
                                val layoutInfo = wheelState.layoutInfo
                                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
                                val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == virtualIdx }
                                if (itemInfo == null || itemInfo.size == 0) {
                                    (virtualIdx - centeredVirtualIndex).toFloat().coerceIn(-1.5f, 1.5f)
                                } else {
                                    val itemCenter = itemInfo.offset + itemInfo.size / 2f
                                    ((itemCenter - viewportCenter) / itemInfo.size.toFloat()).coerceIn(-1.5f, 1.5f)
                                }
                            }
                        }
                        val absDist = abs(distanceFromCenter)
                        val isCenter = absDist < 0.42f

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(itemHeight)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    scope.launch { wheelState.animateScrollToItem(virtualIdx) }
                                }
                                .graphicsLayer {
                                    cameraDistance = 12f * density.density
                                    rotationX = (-distanceFromCenter * 34f).coerceIn(-48f, 48f)
                                    val scale = (1f - absDist * 0.14f).coerceIn(0.76f, 1f)
                                    scaleX = scale
                                    scaleY = (1f - absDist * 0.18f).coerceIn(0.72f, 1f)
                                    alpha = (1f - absDist * 0.58f).coerceIn(0.28f, 1f)
                                }
                                .testTag(
                                    if (isCenter) "auto_lock_option_${option.id}" else "auto_lock_option_${option.id}_$virtualIdx"
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                fontSize = if (isCenter) 18.sp else 16.sp,
                                fontWeight = if (isCenter) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCenter) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Bidirectional interactive chat list row supporting independent Left-to-Right and Right-to-Left
 * swipe-past-middle (>50%) gestures with a unified full-width wiping animation:
 * - Either side can be configured to Mute, Pin, Archive, Delete, or No Action.
 * - If a side is set to No Action, drags in that direction are never intercepted (so HorizontalPager works).
 * - On release past 50%, BOTH removing actions (Delete/Archive) and in-place actions (Mute/Pin)
 *   perform the exact same full-width wipe sweep + luminous sheen; for Mute/Pin the action fires at
 *   the peak of the wipe behind the solid color curtain and the updated row glides cleanly back to rest
 *   with zero stuck or retained offset even when Pin reorders the list.
 */
@Composable
fun WipeSwipeChatRow(
    leftToRightAction: ChatSwipeAction,
    rightToLeftAction: ChatSwipeAction,
    strings: AppStrings,
    leftToRightRemovesRow: Boolean,
    rightToLeftRemovesRow: Boolean,
    onTriggerLeftToRight: () -> Unit,
    onTriggerRightToLeft: () -> Unit,
    modifier: Modifier = Modifier,
    stateResetKey: Any? = null,
    leftToRightOverrideLabel: String? = null,
    leftToRightOverrideIcon: ImageVector? = null,
    rightToLeftOverrideLabel: String? = null,
    rightToLeftOverrideIcon: ImageVector? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val ltrVisual = swipeActionVisualFor(leftToRightAction, strings)
    val rtlVisual = swipeActionVisualFor(rightToLeftAction, strings)

    val latestOnTriggerLtr by rememberUpdatedState(onTriggerLeftToRight)
    val latestOnTriggerRtl by rememberUpdatedState(onTriggerRightToLeft)
    val latestLtrRemoves by rememberUpdatedState(leftToRightRemovesRow)
    val latestRtlRemoves by rememberUpdatedState(rightToLeftRemovesRow)
    val latestLtrAction by rememberUpdatedState(leftToRightAction)
    val latestRtlAction by rememberUpdatedState(rightToLeftAction)

    val soundPlayer = remember { CrownTickSoundPlayer() }
    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }

    var rowWidthPx by remember { mutableFloatStateOf(0f) }
    val offsetX = remember { Animatable(0f) }
    val wipeFill = remember { Animatable(0f) }
    val wipeSheen = remember { Animatable(-0.4f) }
    var armedPastMiddle by remember { mutableStateOf(false) }
    var isWipingOut by remember { mutableStateOf(false) }
    // +1 = Left-to-Right active, -1 = Right-to-Left active, 0 = idle
    var activeDir by remember { mutableIntStateOf(0) }

    // Safety reset if LazyColumn reorders/updates this row (e.g., after Pin/Unpin or Mute/Unmute)
    LaunchedEffect(stateResetKey) {
        if (!isWipingOut && offsetX.value != 0f) {
            offsetX.snapTo(0f)
            wipeFill.snapTo(0f)
            wipeSheen.snapTo(-0.4f)
            armedPastMiddle = false
            activeDir = 0
        }
    }

    val iconScale by animateFloatAsState(
        targetValue = if (armedPastMiddle) 1.24f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "wipe_icon_scale"
    )

    val isRtlVisual = activeDir < 0 || (activeDir == 0 && offsetX.value < -1f)
    val activeVisual = if (isRtlVisual) rtlVisual else ltrVisual
    val displayLabel = if (isRtlVisual) {
        rightToLeftOverrideLabel ?: rtlVisual.label
    } else {
        leftToRightOverrideLabel ?: ltrVisual.label
    }
    val displayIcon = if (isRtlVisual) {
        rightToLeftOverrideIcon ?: rtlVisual.icon
    } else {
        leftToRightOverrideIcon ?: ltrVisual.icon
    }
    val absOffset = abs(offsetX.value)
    val swipeProgress = if (rowWidthPx > 1f) (absOffset / rowWidthPx).coerceIn(0f, 1f) else 0f
    val anyActionEnabled = leftToRightAction != ChatSwipeAction.NONE || rightToLeftAction != ChatSwipeAction.NONE

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .onSizeChanged { size -> rowWidthPx = size.width.toFloat() }
    ) {
        // Wiping color backdrop revealed as user drags from either enabled edge past the middle
        if (absOffset > 1f || wipeFill.value > 0.01f) {
            val baseTint = activeVisual.color.copy(alpha = 0.28f + 0.25f * (swipeProgress * 2f).coerceIn(0f, 1f))
            val vibrantColor = activeVisual.color

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(baseTint)
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    val revealWidth = absOffset.coerceIn(0f, w)

                    // Expanding circular + horizontal wipe curtain anchored on the revealed edge
                    val wipeFraction = wipeFill.value
                    if (wipeFraction > 0.005f) {
                        val edgeInset = 44.dp.toPx().coerceAtMost(revealWidth * 0.5f).coerceAtLeast(20f)
                        val originX = if (isRtlVisual) w - edgeInset else edgeInset
                        val origin = Offset(x = originX, y = h / 2f)
                        val maxRadius = hypot(w, h) * 1.05f
                        drawCircle(
                            color = vibrantColor,
                            radius = maxRadius * wipeFraction,
                            center = origin
                        )
                    }

                    // Diagonal wiping light sheen sweeping across during release animation
                    val sheen = wipeSheen.value
                    if (sheen > -0.35f && sheen < 1.35f) {
                        val bandW = w * 0.34f
                        val startX = if (isRtlVisual) w * (1f - sheen) else w * sheen
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.36f),
                                    Color.Transparent
                                ),
                                startX = startX - bandW,
                                endX = startX + bandW
                            )
                        )
                    }
                }

                // Action icon + label anchored cleanly on whichever side was swiped open
                Row(
                    modifier = Modifier
                        .align(if (isRtlVisual) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isRtlVisual && (armedPastMiddle || swipeProgress > 0.32f)) {
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.graphicsLayer {
                                alpha = ((swipeProgress - 0.18f) / 0.28f).coerceIn(0f, 1f)
                            }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (armedPastMiddle) 0.24f else 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = displayIcon,
                            contentDescription = displayLabel,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (!isRtlVisual && (armedPastMiddle || swipeProgress > 0.32f)) {
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.graphicsLayer {
                                alpha = ((swipeProgress - 0.18f) / 0.28f).coerceIn(0f, 1f)
                            }
                        )
                    }
                }
            }
        }

        // Foreground sliding chat row
        val dragModifier = if (anyActionEnabled) {
            Modifier.pointerInput(leftToRightAction, rightToLeftAction) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        if (isWipingOut) return@detectHorizontalDragGestures
                        armedPastMiddle = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (isWipingOut || rowWidthPx <= 1f) return@detectHorizontalDragGestures
                        // Determine or lock direction on initial movement
                        if (activeDir == 0) {
                            when {
                                dragAmount > 0f && latestLtrAction != ChatSwipeAction.NONE -> activeDir = 1
                                dragAmount < 0f && latestRtlAction != ChatSwipeAction.NONE -> activeDir = -1
                                else -> return@detectHorizontalDragGestures
                            }
                        }
                        change.consume()
                        val next = if (activeDir > 0) {
                            (offsetX.value + dragAmount).coerceIn(0f, rowWidthPx * 0.92f)
                        } else {
                            (offsetX.value + dragAmount).coerceIn(-rowWidthPx * 0.92f, 0f)
                        }
                        if (next == 0f) {
                            activeDir = 0
                        }
                        val crossedPastMiddle = abs(next) > rowWidthPx * 0.50f
                        if (crossedPastMiddle && !armedPastMiddle) {
                            armedPastMiddle = true
                            triggerCrownHapticTick(context, haptic, heavy = true)
                            scope.launch(Dispatchers.Default) { soundPlayer.playTick(view) }
                            scope.launch {
                                wipeFill.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                                )
                            }
                        } else if (!crossedPastMiddle && armedPastMiddle) {
                            armedPastMiddle = false
                            triggerCrownHapticTick(context, haptic, heavy = false)
                            scope.launch {
                                wipeFill.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(160, easing = FastOutSlowInEasing)
                                )
                            }
                        }
                        scope.launch { offsetX.snapTo(next) }
                    },
                    onDragCancel = {
                        if (isWipingOut) return@detectHorizontalDragGestures
                        armedPastMiddle = false
                        scope.launch {
                            wipeFill.animateTo(0f, tween(160))
                        }
                        scope.launch {
                            offsetX.animateTo(
                                0f,
                                spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                            activeDir = 0
                        }
                    },
                    onDragEnd = {
                        if (isWipingOut) return@detectHorizontalDragGestures
                        val dir = activeDir
                        val triggered = dir != 0 && rowWidthPx > 1f && abs(offsetX.value) > rowWidthPx * 0.50f
                        if (triggered) {
                            isWipingOut = true
                            val removesRow = if (dir > 0) latestLtrRemoves else latestRtlRemoves
                            val targetEdge = if (dir > 0) rowWidthPx else -rowWidthPx
                            scope.launch {
                                try {
                                    // Unified full-width wipe sweep + light sheen for ALL actions (Delete, Archive, Mute, Pin)
                                    launch {
                                        wipeFill.animateTo(1f, tween(120, easing = FastOutSlowInEasing))
                                    }
                                    launch {
                                        wipeSheen.snapTo(-0.3f)
                                        wipeSheen.animateTo(1.3f, tween(240, easing = FastOutSlowInEasing))
                                    }
                                    offsetX.animateTo(
                                        targetValue = targetEdge,
                                        animationSpec = tween(145, easing = FastOutSlowInEasing)
                                    )

                                    if (removesRow) {
                                        // Delete / Archive: remove immediately at the exact end of the wipe sweep
                                        if (dir > 0) latestOnTriggerLtr() else latestOnTriggerRtl()
                                    } else {
                                        // Mute / Pin: execute action right behind the full wipe curtain,
                                        // then glide the freshly updated row cleanly back into rest!
                                        if (dir > 0) latestOnTriggerLtr() else latestOnTriggerRtl()
                                        launch {
                                            wipeFill.animateTo(0f, tween(190, easing = FastOutSlowInEasing))
                                        }
                                        offsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(190, easing = FastOutSlowInEasing)
                                        )
                                    }
                                } finally {
                                    // Always reset cleanly so rows NEVER stay offset/retained even on Pin list reorder
                                    offsetX.snapTo(0f)
                                    wipeFill.snapTo(0f)
                                    wipeSheen.snapTo(-0.4f)
                                    armedPastMiddle = false
                                    isWipingOut = false
                                    activeDir = 0
                                }
                            }
                        } else {
                            armedPastMiddle = false
                            scope.launch { wipeFill.animateTo(0f, tween(160)) }
                            scope.launch {
                                offsetX.animateTo(
                                    0f,
                                    spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                                activeDir = 0
                            }
                        }
                    }
                )
            }
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .graphicsLayer {
                    // Subtle fade as row sweeps completely off-screen during wipe-out
                    if (isWipingOut && rowWidthPx > 1f) {
                        val outFrac = (abs(offsetX.value) / rowWidthPx).coerceIn(0f, 1f)
                        alpha = (1f - ((outFrac - 0.55f) / 0.45f).coerceIn(0f, 1f))
                    }
                }
                .background(MaterialTheme.colorScheme.background)
                .then(dragModifier)
        ) {
            content()
        }
    }
}
