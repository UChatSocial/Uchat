package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.safeNavigationBarsPadding
import com.example.ui.components.safeStatusBarsPadding
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val ADMIN_PIN_LENGTH = 6

/**
 * Piracy-proof 6-digit numeric passcode screen for the @UChat Admin Panel.
 * - Applies WindowManager.LayoutParams.FLAG_SECURE while displayed to block screenshots,
 *   screen recordings, and task-switcher preview captures.
 * - Uses a built-in numeric keypad exclusively (0-9, Clear, Backspace) so no system
 *   alphanumeric keyboard is opened.
 */
@Composable
fun AdminPasscodeScreen(
    onVerifyPasscode: (String, (Result<Boolean>) -> Unit) -> Unit,
    onUnlocked: () -> Unit,
    onCancel: () -> Unit
) {
    BackHandler(onBack = onCancel)

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    // Enforce FLAG_SECURE and opaque dark system bars strictly while the passcode screen is active
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(context, view) {
        keyboardController?.hide()
        val activity = context.findHostActivity()
        val window = activity?.window
        val hadSecureBefore = window != null &&
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val insetsController = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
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

    var enteredDigits by remember { mutableStateOf("") }
    var verifying by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }

    fun triggerErrorShake(message: String) {
        errorMessage = message
        enteredDigits = ""
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            for (delta in listOf(-18f, 18f, -14f, 14f, -8f, 8f, 0f)) {
                shakeOffset.animateTo(delta, animationSpec = tween(42))
            }
        }
    }

    fun onDigitPressed(digit: Char) {
        if (verifying || enteredDigits.length >= ADMIN_PIN_LENGTH) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        val updated = enteredDigits + digit
        enteredDigits = updated
        if (updated.length == ADMIN_PIN_LENGTH) {
            verifying = true
            onVerifyPasscode(updated) { result ->
                verifying = false
                result.onSuccess { valid ->
                    if (valid) {
                        onUnlocked()
                    } else {
                        triggerErrorShake("Incorrect 6-digit passcode. Try again.")
                    }
                }.onFailure { err ->
                    triggerErrorShake(err.message ?: "Unable to verify passcode right now.")
                }
            }
        }
    }

    fun onBackspace() {
        if (verifying || enteredDigits.isEmpty()) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        enteredDigits = enteredDigits.dropLast(1)
        errorMessage = null
    }

    fun onClear() {
        if (verifying) return
        enteredDigits = ""
        errorMessage = null
    }

    val primary = MaterialTheme.colorScheme.primary
    val opaqueBlack = Color.Black
    val onBlackPrimary = Color.White
    val onBlackSecondary = Color(0xFFA0A6B0)
    val errorRed = Color(0xFFFF5252)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(opaqueBlack)
            .safeStatusBarsPadding()
            .safeNavigationBarsPadding()
            .testTag("admin_passcode_screen")
    ) {
        // Top navigation bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("admin_passcode_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Settings",
                    tint = onBlackPrimary
                )
            }
            Surface(
                color = Color(0xFF14181D),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .padding(end = 10.dp)
                    .border(1.dp, primary.copy(alpha = 0.4f), RoundedCornerShape(50))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VisibilityOff,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Screen capture blocked",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = primary
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 56.dp, bottom = 12.dp)
                .align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
            // Header & PIN dots
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Surface(
                    color = Color(0xFF12161C),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(72.dp)
                        .border(1.5.dp, primary.copy(alpha = 0.55f), CircleShape)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = "Admin security lock",
                            tint = primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Admin Verification",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = onBlackPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Enter your 6-digit admin passcode to unlock UChat Control Center",
                    style = MaterialTheme.typography.bodySmall,
                    color = onBlackSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(28.dp))

                // 6-digit PIN dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                        .testTag("admin_passcode_dots")
                ) {
                    repeat(ADMIN_PIN_LENGTH) { idx ->
                        val filled = idx < enteredDigits.length
                        val dotColor by animateColorAsState(
                            targetValue = when {
                                errorMessage != null -> errorRed
                                filled -> primary
                                else -> Color(0xFF4B525E)
                            },
                            animationSpec = spring(),
                            label = "pin_dot_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .size(if (filled) 18.dp else 16.dp)
                                .clip(CircleShape)
                                .background(if (filled) dotColor else Color.Transparent)
                                .border(2.dp, dotColor, CircleShape)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Box(
                    modifier = Modifier.height(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        verifying -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Verifying passcode...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = onBlackSecondary
                                )
                            }
                        }
                        errorMessage != null -> {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = errorRed,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("admin_passcode_error")
                            )
                        }
                        else -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = onBlackSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "Protected numeric keypad only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onBlackSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Dedicated Numeric Keypad (0-9 + Clear + Backspace)
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("admin_passcode_numpad")
            ) {
                val rows = listOf(
                    listOf('1', '2', '3'),
                    listOf('4', '5', '6'),
                    listOf('7', '8', '9')
                )
                rows.forEach { rowDigits ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowDigits.forEach { d ->
                            NumberPadKey(
                                label = d.toString(),
                                enabled = !verifying,
                                testTag = "admin_numpad_key_$d",
                                onClick = { onDigitPressed(d) }
                            )
                        }
                    }
                }

                // Bottom Row: Clear | 0 | Backspace
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Transparent,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !verifying && enteredDigits.isNotEmpty(), onClick = ::onClear)
                            .testTag("admin_numpad_clear")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (enteredDigits.isNotEmpty()) primary
                                else onBlackSecondary.copy(alpha = 0.5f)
                            )
                        }
                    }

                    NumberPadKey(
                        label = "0",
                        enabled = !verifying,
                        testTag = "admin_numpad_key_0",
                        onClick = { onDigitPressed('0') }
                    )

                    Surface(
                        color = Color.Transparent,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !verifying && enteredDigits.isNotEmpty(), onClick = ::onBackspace)
                            .testTag("admin_numpad_backspace")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Delete last digit",
                                tint = if (enteredDigits.isNotEmpty()) onBlackPrimary
                                else onBlackSecondary.copy(alpha = 0.45f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun NumberPadKey(
    label: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0xFF141416),
        shape = CircleShape,
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .border(1.dp, Color(0xFF2B2C30), CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
