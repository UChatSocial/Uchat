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

data class ChatSwipeActionVisual(
    val label: String,
    val icon: ImageVector,
    val color: Color
)

fun swipeActionVisualFor(action: ChatSwipeAction, strings: AppStrings): ChatSwipeActionVisual = when (action) {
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

    val currentVisual = swipeActionVisualFor(options[centeredOptionIndex], strings)
    val animatedTileColor by animateColorAsState(
        targetValue = currentVisual.color,
        animationSpec = tween(220),
        label = "swipe_preview_tile_color"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag("chat_swipe_gesture_picker_card")
    ) {
        Text(
            text = strings.chatListSwipeGesture,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = titleAccentColor
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight * 3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left: Live animated mini chat preview card demonstrating Left-to-Right swipe
            val cardSurfaceBg = if (isDark) Color(0xFF141518) else Color(0xFFF3F6FA)
            val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
            val skeletonMuted = if (isDark) Color(0xFF2D2F34) else Color(0xFFD5DCE6)
            val bounceSlidePx = with(density) { (previewBounce.value * 8.dp.toPx()) }

            Box(
                modifier = Modifier
                    .weight(1.08f)
                    .height(68.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(animatedTileColor)
                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                    .clickable {
                        val nextVirtual = (centeredVirtualIndex + 1).coerceAtMost(totalVirtualItems - 1)
                        scope.launch { wheelState.animateScrollToItem(nextVirtual) }
                    }
                    .testTag("swipe_gesture_preview_tile")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left revealed colored swipe action icon block (Left-to-Right gesture)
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
                            label = "swipe_preview_icon"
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

                    // Right slid chat skeleton container (pushed right by left-to-right swipe)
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
                        // Circular avatar + message skeleton bars pushed rightward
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
                }
            }

            // Right: 3D Cylindrical Crowning Scroll Wheel Picker with dual horizontal accent lines
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(itemHeight * 3)
                    .testTag("swipe_gesture_crown_wheel"),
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
 * Interactive chat list row with Left-to-Right swipe-past-middle (>50%) gesture and wiping animation:
 * - Drag left-to-right past the midpoint (>50% of row width) to arm the action with haptic + crown tick
 *   and an expanding color wipe curtain from the left edge.
 * - Release past the midpoint to complete the wiping animation and immediately execute the configured action.
 * - Release before midpoint to smoothly spring back without firing.
 * - Leaves right-to-left swipes untouched so HorizontalPager tab navigation works seamlessly.
 */
@Composable
fun WipeSwipeChatRow(
    action: ChatSwipeAction,
    strings: AppStrings,
    removesRowOnTrigger: Boolean,
    onTriggerAction: () -> Unit,
    modifier: Modifier = Modifier,
    overrideLabel: String? = null,
    overrideIcon: ImageVector? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val visual = swipeActionVisualFor(action, strings)
    val displayLabel = overrideLabel ?: visual.label
    val displayIcon = overrideIcon ?: visual.icon
    val latestOnTrigger by rememberUpdatedState(onTriggerAction)
    val latestRemovesRow by rememberUpdatedState(removesRowOnTrigger)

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

    val iconScale by animateFloatAsState(
        targetValue = if (armedPastMiddle) 1.24f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "wipe_icon_scale"
    )

    val swipeProgress = if (rowWidthPx > 1f) (offsetX.value / rowWidthPx).coerceIn(0f, 1f) else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .onSizeChanged { size -> rowWidthPx = size.width.toFloat() }
    ) {
        // Wiping color backdrop revealed as user drags from left end past the middle
        if (offsetX.value > 1f || wipeFill.value > 0.01f) {
            val baseTint = visual.color.copy(alpha = 0.28f + 0.25f * (swipeProgress * 2f).coerceIn(0f, 1f))
            val vibrantColor = visual.color

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(baseTint)
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    val revealWidth = offsetX.value.coerceIn(0f, w)

                    // Expanding circular + horizontal wipe curtain anchored on the LEFT side
                    val wipeFraction = wipeFill.value
                    if (wipeFraction > 0.005f) {
                        val origin = Offset(x = 44.dp.toPx().coerceAtMost(revealWidth * 0.5f).coerceAtLeast(20f), y = h / 2f)
                        val maxRadius = hypot(w, h) * 1.05f
                        drawCircle(
                            color = vibrantColor,
                            radius = maxRadius * wipeFraction,
                            center = origin
                        )
                    }

                    // Diagonal wiping light sheen sweeping left-to-right during release animation
                    val sheen = wipeSheen.value
                    if (sheen > -0.35f && sheen < 1.35f) {
                        val bandW = w * 0.34f
                        val startX = w * sheen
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

                // Action icon + label anchored cleanly on the revealed LEFT side
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                    if (armedPastMiddle || swipeProgress > 0.32f) {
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

        // Foreground sliding chat row (slides rightward on Left-to-Right swipe)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .graphicsLayer {
                    // Subtle fade ONLY when row is wiping completely off-screen (Delete / Archive)
                    if (isWipingOut && latestRemovesRow && rowWidthPx > 1f) {
                        val outFrac = (offsetX.value / rowWidthPx).coerceIn(0f, 1f)
                        alpha = (1f - ((outFrac - 0.55f) / 0.45f).coerceIn(0f, 1f))
                    }
                }
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(action) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            if (isWipingOut) return@detectHorizontalDragGestures
                            armedPastMiddle = false
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (isWipingOut || rowWidthPx <= 1f) return@detectHorizontalDragGestures
                            // Only intercept Left-to-Right swipes (or returning an active swipe back left)
                            if (offsetX.value == 0f && dragAmount < 0f) return@detectHorizontalDragGestures
                            change.consume()
                            val next = (offsetX.value + dragAmount).coerceIn(0f, rowWidthPx * 0.92f)
                            val crossedPastMiddle = next > rowWidthPx * 0.50f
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
                            }
                        },
                        onDragEnd = {
                            if (isWipingOut) return@detectHorizontalDragGestures
                            val triggered = rowWidthPx > 1f && offsetX.value > rowWidthPx * 0.50f
                            if (triggered) {
                                isWipingOut = true
                                scope.launch {
                                    if (latestRemovesRow) {
                                        // Delete / Archive: expand wipe curtain, shimmer across, wipe off right edge, then remove immediately
                                        launch {
                                            wipeFill.animateTo(1f, tween(130, easing = FastOutSlowInEasing))
                                        }
                                        launch {
                                            wipeSheen.snapTo(-0.3f)
                                            wipeSheen.animateTo(1.3f, tween(260, easing = FastOutSlowInEasing))
                                        }
                                        offsetX.animateTo(
                                            targetValue = rowWidthPx,
                                            animationSpec = tween(150, easing = FastOutSlowInEasing)
                                        )
                                        latestOnTrigger()
                                    } else {
                                        // Mute / Pin: fire action immediately at 0ms with zero competing wipeFill races,
                                        // sweep confirm sheen, and glide smoothly back to rest!
                                        triggerCrownHapticTick(context, haptic, heavy = true)
                                        launch(Dispatchers.Default) { soundPlayer.playTick(view) }
                                        latestOnTrigger()
                                        launch {
                                            wipeSheen.snapTo(-0.3f)
                                            wipeSheen.animateTo(1.3f, tween(220, easing = FastOutSlowInEasing))
                                        }
                                        launch {
                                            wipeFill.animateTo(0f, tween(190, easing = FastOutSlowInEasing))
                                        }
                                        offsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(190, easing = FastOutSlowInEasing)
                                        )
                                        wipeFill.snapTo(0f)
                                        wipeSheen.snapTo(-0.4f)
                                        armedPastMiddle = false
                                        isWipingOut = false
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
                                }
                            }
                        }
                    )
                }
        ) {
            content()
        }
    }
}
