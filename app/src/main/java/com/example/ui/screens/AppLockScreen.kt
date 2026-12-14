package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.security.AppLockManager
import com.example.data.security.AppLockMode
import com.example.ui.components.safeNavigationBarsPadding
import com.example.ui.components.safeStatusBarsPadding
import com.example.ui.components.triggerCrownHapticTick
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val APP_LOCK_PIN_LENGTH = 4

private data class KeypadDigit(
    val digit: Char,
    val letters: String
)

private val LiquidKeypadRows = listOf(
    listOf(
        KeypadDigit('1', ""),
        KeypadDigit('2', "ABC"),
        KeypadDigit('3', "DEF")
    ),
    listOf(
        KeypadDigit('4', "GHI"),
        KeypadDigit('5', "JKL"),
        KeypadDigit('6', "MNO")
    ),
    listOf(
        KeypadDigit('7', "PQRS"),
        KeypadDigit('8', "TUV"),
        KeypadDigit('9', "WXYZ")
    )
)

/**
 * Full-screen Liquid Glass 4-digit App Lock screen for UChat.
 * - Blocks screenshots, screen recordings, and recents previews via FLAG_SECURE across every mode
 *   (Unlock, Setup + Confirm, Change PIN, Disable Verification).
 * - Features frosted translucent Liquid Glass circular keypad buttons with specular rims, T9 sub-labels,
 *   glowing padlock header, haptic taps, and optional one-tap Fingerprint unlock on Android 9+.
 */
@Composable
fun AppLockScreen(
    mode: AppLockMode,
    onSuccess: (String) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val biometricPrefEnabled by AppLockManager.biometricEnabled.collectAsStateWithLifecycle()
    val biometricReady = remember(context) { AppLockManager.isBiometricHardwareReady(context) }
    val showFingerprintKey = mode == AppLockMode.UNLOCK && biometricPrefEnabled && biometricReady

    // Prevent bypassing the Unlock screen with the system Back button
    BackHandler {
        if (mode == AppLockMode.UNLOCK) {
            context.findAppLockActivity()?.moveTaskToBack(true)
        } else {
            onCancel?.invoke()
        }
    }

    // Enforce FLAG_SECURE and crisp white system status/nav bar icons strictly while App Lock is shown
    DisposableEffect(context, view) {
        keyboardController?.hide()
        val window = context.findAppLockActivity()?.window
        val hadSecureBefore = window != null &&
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = insetsController?.isAppearanceLightStatusBars
        val prevLightNav = insetsController?.isAppearanceLightNavigationBars
        insetsController?.isAppearanceLightStatusBars = false
        insetsController?.isAppearanceLightNavigationBars = false
        onDispose {
            if (!hadSecureBefore) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            if (prevLightStatus != null) insetsController.isAppearanceLightStatusBars = prevLightStatus
            if (prevLightNav != null) insetsController.isAppearanceLightNavigationBars = prevLightNav
        }
    }

    // Step progression:
    // - UNLOCK / DISABLE_VERIFY: step 0 (verify existing 4-digit PIN)
    // - SETUP: step 1 (enter new PIN) -> step 2 (confirm new PIN)
    // - CHANGE_PIN: step 0 (verify current PIN) -> step 1 (enter new PIN) -> step 2 (confirm new PIN)
    var step by remember(mode) {
        mutableIntStateOf(if (mode == AppLockMode.SETUP) 1 else 0)
    }
    var firstEnteredPin by remember(mode) { mutableStateOf("") }
    var enteredDigits by remember(mode) { mutableStateOf("") }
    var errorMessage by remember(mode) { mutableStateOf<String?>(null) }
    var unlockedVisual by remember(mode) { mutableStateOf(false) }
    var busyTransition by remember(mode) { mutableStateOf(false) }

    val shakeOffset = remember { Animatable(0f) }

    fun triggerError(message: String) {
        errorMessage = message
        enteredDigits = ""
        triggerCrownHapticTick(context, haptic, heavy = true)
        scope.launch {
            for (delta in listOf(-20f, 20f, -15f, 15f, -8f, 8f, 0f)) {
                shakeOffset.animateTo(delta, animationSpec = tween(38))
            }
        }
    }

    fun launchBiometricPrompt() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !showFingerprintKey || busyTransition) return
        runCatching {
            val cancellationSignal = CancellationSignal()
            val prompt = BiometricPrompt.Builder(context)
                .setTitle("Unlock UChat")
                .setSubtitle("Use your fingerprint to unlock")
                .setNegativeButton("Use PIN", context.mainExecutor) { _, _ -> }
                .build()
            prompt.authenticate(
                cancellationSignal,
                context.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        scope.launch {
                            busyTransition = true
                            unlockedVisual = true
                            triggerCrownHapticTick(context, haptic, heavy = false)
                            delay(170L)
                            AppLockManager.unlock()
                            onSuccess("Unlocked")
                        }
                    }

                    override fun onAuthenticationFailed() {
                        triggerError("Fingerprint not recognized. Try again or enter PIN.")
                    }
                }
            )
        }.onFailure {
            errorMessage = "Enter your 4-digit PIN to unlock"
        }
    }

    fun handleCompletePin(pin: String) {
        when (mode) {
            AppLockMode.UNLOCK -> {
                if (AppLockManager.verifyPin(context, pin)) {
                    busyTransition = true
                    unlockedVisual = true
                    triggerCrownHapticTick(context, haptic, heavy = false)
                    scope.launch {
                        delay(170L)
                        AppLockManager.unlock()
                        onSuccess("Unlocked")
                    }
                } else {
                    triggerError("Incorrect PIN. Try again.")
                }
            }
            AppLockMode.DISABLE_VERIFY -> {
                if (AppLockManager.verifyPin(context, pin)) {
                    busyTransition = true
                    unlockedVisual = true
                    scope.launch {
                        delay(170L)
                        AppLockManager.disable(context)
                        onSuccess("App Lock turned off")
                    }
                } else {
                    triggerError("Incorrect PIN. Try again.")
                }
            }
            AppLockMode.SETUP -> {
                if (step == 1) {
                    firstEnteredPin = pin
                    busyTransition = true
                    scope.launch {
                        delay(140L)
                        enteredDigits = ""
                        errorMessage = null
                        step = 2
                        busyTransition = false
                    }
                } else {
                    if (pin == firstEnteredPin) {
                        busyTransition = true
                        unlockedVisual = true
                        AppLockManager.enableOrUpdatePin(context, pin)
                        scope.launch {
                            delay(190L)
                            onSuccess("App Lock enabled")
                        }
                    } else {
                        firstEnteredPin = ""
                        step = 1
                        triggerError("PINs didn't match. Enter a new 4-digit PIN.")
                    }
                }
            }
            AppLockMode.CHANGE_PIN -> {
                when (step) {
                    0 -> {
                        if (AppLockManager.verifyPin(context, pin)) {
                            busyTransition = true
                            scope.launch {
                                delay(140L)
                                enteredDigits = ""
                                errorMessage = null
                                step = 1
                                busyTransition = false
                            }
                        } else {
                            triggerError("Incorrect current PIN.")
                        }
                    }
                    1 -> {
                        firstEnteredPin = pin
                        busyTransition = true
                        scope.launch {
                            delay(140L)
                            enteredDigits = ""
                            errorMessage = null
                            step = 2
                            busyTransition = false
                        }
                    }
                    else -> {
                        if (pin == firstEnteredPin) {
                            busyTransition = true
                            unlockedVisual = true
                            AppLockManager.enableOrUpdatePin(context, pin)
                            scope.launch {
                                delay(190L)
                                onSuccess("App Lock PIN updated")
                            }
                        } else {
                            firstEnteredPin = ""
                            step = 1
                            triggerError("PINs didn't match. Enter your new 4-digit PIN.")
                        }
                    }
                }
            }
        }
    }

    fun onDigitTap(digit: Char) {
        if (busyTransition || enteredDigits.length >= APP_LOCK_PIN_LENGTH) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        val next = enteredDigits + digit
        enteredDigits = next
        if (next.length == APP_LOCK_PIN_LENGTH) {
            handleCompletePin(next)
        }
    }

    fun onBackspaceTap() {
        if (busyTransition || enteredDigits.isEmpty()) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        enteredDigits = enteredDigits.dropLast(1)
        errorMessage = null
    }

    fun onClearTap() {
        if (busyTransition || enteredDigits.isEmpty()) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        enteredDigits = ""
        errorMessage = null
    }

    // Auto-show biometric prompt subtly on unlock entry if available & enabled
    LaunchedEffect(mode, showFingerprintKey) {
        if (mode == AppLockMode.UNLOCK && showFingerprintKey) {
            delay(280L)
            launchBiometricPrompt()
        }
    }

    val headlineText = when (mode) {
        AppLockMode.UNLOCK -> "Unlock to use UChat"
        AppLockMode.DISABLE_VERIFY -> "Turn off App Lock"
        AppLockMode.SETUP -> if (step == 1) "Create App Lock PIN" else "Confirm your PIN"
        AppLockMode.CHANGE_PIN -> when (step) {
            0 -> "Verify current PIN"
            1 -> "Enter new PIN"
            else -> "Confirm new PIN"
        }
    }

    val subtitleText = when (mode) {
        AppLockMode.UNLOCK -> if (showFingerprintKey) {
            "Enter your PIN or use a fingerprint"
        } else {
            "Enter your 4-digit PIN"
        }
        AppLockMode.DISABLE_VERIFY -> "Enter your current 4-digit PIN"
        AppLockMode.SETUP -> if (step == 1) {
            "Choose a 4-digit PIN to lock UChat"
        } else {
            "Re-enter your 4-digit PIN to confirm"
        }
        AppLockMode.CHANGE_PIN -> when (step) {
            0 -> "Enter your current 4-digit PIN"
            1 -> "Choose a new 4-digit PIN"
            else -> "Re-enter your new 4-digit PIN"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_lock_screen")
    ) {
        // Atmospheric deep liquid-glass frosted slate/teal backdrop matching reference aesthetic
        LiquidGlassLockBackdrop()

        // Top controls for non-Unlock flows (Back button + Screenshots blocked badge)
        if (mode != AppLockMode.UNLOCK) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(42.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                ) {
                    IconButton(
                        onClick = { onCancel?.invoke() },
                        modifier = Modifier.testTag("app_lock_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                }

                Surface(
                    color = Color.White.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(50)
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VisibilityOff,
                            contentDescription = null,
                            tint = Color(0xFF8BE9FD),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Screenshots blocked",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeStatusBarsPadding()
                .safeNavigationBarsPadding()
                .align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
            // Top Glowing Padlock Icon (matching reference image)
            Box(
                modifier = Modifier
                    .padding(top = if (mode == AppLockMode.UNLOCK) 24.dp else 44.dp),
                contentAlignment = Alignment.Center
            ) {
                // Soft luminous halo behind padlock
                Canvas(modifier = Modifier.size(92.dp)) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (unlockedVisual) 0.28f else 0.16f),
                                Color.Transparent
                            )
                        )
                    )
                }
                AnimatedContent(
                    targetState = unlockedVisual,
                    transitionSpec = {
                        (scaleIn(initialScale = 0.7f, animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                            fadeIn(tween(150))) togetherWith
                            (scaleOut(targetScale = 0.8f, animationSpec = tween(110)) + fadeOut(tween(110)))
                    },
                    label = "padlock_icon_anim"
                ) { isOpen ->
                    Icon(
                        imageVector = if (isOpen) Icons.Filled.LockOpen else Icons.Filled.Lock,
                        contentDescription = if (isOpen) "Unlocked" else "App Locked",
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }

            // Middle: Title, Subtitle, 4 Liquid-Glass PIN Dots, Error Feedback
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = headlineText to subtitleText,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "lock_prompt_text"
                ) { (title, sub) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = sub,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Normal,
                            color = Color.White.copy(alpha = 0.84f),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // 4 Liquid Glass PIN indicator dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                        .testTag("app_lock_pin_dots")
                ) {
                    repeat(APP_LOCK_PIN_LENGTH) { idx ->
                        val filled = idx < enteredDigits.length
                        val dotScale by animateFloatAsState(
                            targetValue = if (filled) 1.18f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "lock_dot_scale_$idx"
                        )
                        val dotFill by animateColorAsState(
                            targetValue = when {
                                errorMessage != null -> Color(0xFFFF6B6B)
                                filled -> Color.White
                                else -> Color.White.copy(alpha = 0.14f)
                            },
                            animationSpec = tween(140),
                            label = "lock_dot_fill_$idx"
                        )
                        val dotBorder by animateColorAsState(
                            targetValue = when {
                                errorMessage != null -> Color(0xFFFF6B6B)
                                filled -> Color.White
                                else -> Color.White.copy(alpha = 0.48f)
                            },
                            animationSpec = tween(140),
                            label = "lock_dot_border_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer {
                                    scaleX = dotScale
                                    scaleY = dotScale
                                }
                                .clip(CircleShape)
                                .background(dotFill)
                                .border(1.4.dp, dotBorder, CircleShape)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier.height(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFF8A80),
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("app_lock_error_text")
                        )
                    }
                }
            }

            // Bottom: 3x4 Liquid Glass Circular Keypad (matching reference image)
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .testTag("app_lock_liquid_keypad")
            ) {
                LiquidKeypadRows.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEach { keySpec ->
                            LiquidGlassKeypadButton(
                                enabled = !busyTransition,
                                onClick = { onDigitTap(keySpec.digit) },
                                testTag = "app_lock_key_${keySpec.digit}"
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = keySpec.digit.toString(),
                                        fontSize = 29.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        lineHeight = 30.sp
                                    )
                                    if (keySpec.letters.isNotEmpty()) {
                                        Text(
                                            text = keySpec.letters,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            letterSpacing = 1.1.sp,
                                            color = Color.White.copy(alpha = 0.78f),
                                            lineHeight = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Row: Backspace | 0 (+) | Fingerprint (or Clear)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassKeypadButton(
                        enabled = !busyTransition && enteredDigits.isNotEmpty(),
                        dimmedWhenDisabled = false,
                        onClick = ::onBackspaceTap,
                        testTag = "app_lock_key_backspace"
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            tint = Color.White.copy(alpha = if (enteredDigits.isNotEmpty()) 0.96f else 0.55f),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    LiquidGlassKeypadButton(
                        enabled = !busyTransition,
                        onClick = { onDigitTap('0') },
                        testTag = "app_lock_key_0"
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "0",
                                fontSize = 29.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                lineHeight = 30.sp
                            )
                            Text(
                                text = "+",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.78f),
                                lineHeight = 12.sp
                            )
                        }
                    }

                    if (showFingerprintKey) {
                        LiquidGlassKeypadButton(
                            enabled = !busyTransition,
                            onClick = ::launchBiometricPrompt,
                            testTag = "app_lock_key_fingerprint"
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = "Unlock with fingerprint",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    } else {
                        LiquidGlassKeypadButton(
                            enabled = !busyTransition && enteredDigits.isNotEmpty(),
                            dimmedWhenDisabled = false,
                            onClick = ::onClearTap,
                            testTag = "app_lock_key_clear"
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear PIN",
                                tint = Color.White.copy(alpha = if (enteredDigits.isNotEmpty()) 0.92f else 0.45f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

/**
 * Multi-layered atmospheric deep dark-teal / frosted glass canvas matching the reference lock screen.
 */
@Composable
private fun LiquidGlassLockBackdrop() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Deep cool obsidian-slate base gradient
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF0A1014),
                    Color(0xFF152028),
                    Color(0xFF0F262E),
                    Color(0xFF091419)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )

        // Soft diffused bottom-right cyan/teal ambient refraction orb (seen behind keys 6/9/fingerprint)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF2B7A8C).copy(alpha = 0.42f),
                    Color(0xFF1A5263).copy(alpha = 0.18f),
                    Color.Transparent
                ),
                center = Offset(w * 0.92f, h * 0.80f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.92f, h * 0.80f)
        )

        // Subtle cool silver-blue mist top-left & center-left
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF476473).copy(alpha = 0.24f),
                    Color.Transparent
                ),
                center = Offset(w * 0.16f, h * 0.22f),
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = Offset(w * 0.16f, h * 0.22f)
        )

        // Soft center-bottom ambient frost behind keypad
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF3E6875).copy(alpha = 0.20f),
                    Color.Transparent
                ),
                center = Offset(w * 0.48f, h * 0.66f),
                radius = w * 0.68f
            ),
            radius = w * 0.68f,
            center = Offset(w * 0.48f, h * 0.66f)
        )
    }
}

/**
 * Tactile circular Liquid Glass keypad button featuring layered translucent sheen,
 * refractive top-rim highlight, diagonal specular glass border, and spring press compression.
 */
@Composable
private fun LiquidGlassKeypadButton(
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    dimmedWhenDisabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "liquid_key_scale"
    )
    val glassFillAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.30f else 0.14f,
        animationSpec = tween(90),
        label = "liquid_key_fill"
    )
    val rimAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.72f else 0.36f,
        animationSpec = tween(90),
        label = "liquid_key_rim"
    )

    val glassFillBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = glassFillAlpha + 0.07f),
            Color.White.copy(alpha = glassFillAlpha * 0.72f),
            Color.White.copy(alpha = glassFillAlpha + 0.03f)
        )
    )
    val specularRimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = rimAlpha + 0.14f),
            Color.White.copy(alpha = rimAlpha * 0.34f),
            Color.White.copy(alpha = rimAlpha * 0.78f)
        )
    )

    Box(
        modifier = Modifier
            .size(76.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                alpha = if (!enabled && dimmedWhenDisabled) 0.65f else 1f
            }
            .clip(CircleShape)
            .background(glassFillBrush)
            .border(width = 1.15.dp, brush = specularRimBrush, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        // Subtle top-inner liquid specular sheen arc
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (pressed) 0.24f else 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.34f, size.height * 0.20f),
                    radius = size.width * 0.56f
                )
            )
        }
        content()
    }
}

private tailrec fun Context.findAppLockActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findAppLockActivity()
    else -> null
}
