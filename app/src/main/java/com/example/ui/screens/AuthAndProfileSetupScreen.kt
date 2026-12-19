package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.supabase.SupabaseConfig
import com.example.data.supabase.UChatAuthManager
import com.example.media.MediaUtils
import androidx.compose.ui.res.stringResource
import com.example.ui.components.AnimatedUChatHeroScene
import com.example.ui.components.EmeraldBurstRays
import com.example.ui.components.InAppLegalPage
import com.example.ui.components.InAppLegalWebViewDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.WelcomeGreenBright
import com.example.ui.components.WelcomeGreenDeep
import com.example.ui.components.WelcomeGreenVibrant
import com.example.ui.components.WelcomeMintWavesBackground
import com.example.viewmodel.UChatViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val AUTH_TERMS_URL = "https://uchatsocial.pages.dev/terms"
private const val AUTH_PRIVACY_URL = "https://uchatsocial.pages.dev/privacy"

private val AuthDisplayFont = FontFamily(Font(R.font.outfit, FontWeight.Normal))
private val AuthBodyFont = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))

private val AuthInkDark = Color(0xFF152922)
private val AuthInkMuted = Color(0xFF536B62)

private enum class AuthStage {
    WELCOME,
    LOGIN,
    RESET_REQUEST,
    RESET_OTP,
    RESET_NEW_PASSWORD,
    SIGN_UP_EMAIL,
    SIGN_UP_OTP,
    SIGN_UP_DETAILS
}

@Composable
fun AuthScreen(
    authManager: UChatAuthManager,
    onAuthSuccess: (isNewAccount: Boolean) -> Unit,
    onAuthModeChanged: (isSignUp: Boolean) -> Unit = {}
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val isTesterOnlyBuild = BuildConfig.TESTER_ONLY_BUILD
    var stage by remember { mutableStateOf(AuthStage.WELCOME) }
    val isSignUpMode = !isTesterOnlyBuild && (
        stage == AuthStage.SIGN_UP_EMAIL ||
            stage == AuthStage.SIGN_UP_OTP ||
            stage == AuthStage.SIGN_UP_DETAILS
        )

    LaunchedEffect(isSignUpMode) {
        onAuthModeChanged(isSignUpMode)
    }

    // Enforce dark status bar & navigation bar icons (time, network, battery) over bright white auth screens
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = true
            controller?.isAppearanceLightNavigationBars = true
        }
    }

    var email by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var verifiedEmailToken by remember { mutableStateOf("") }
    var resetToken by remember { mutableStateOf("") }
    var resendCooldownSec by remember { mutableIntStateOf(0) }

    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    var checkingUsername by remember { mutableStateOf(false) }
    var usernameAvailable by remember { mutableStateOf<Boolean?>(null) }
    var usernameHint by remember { mutableStateOf<String?>(null) }

    var activeLegalPage by remember { mutableStateOf<InAppLegalPage?>(null) }
    val termsTitle = stringResource(R.string.legal_terms_title)
    val privacyTitle = stringResource(R.string.legal_privacy_title)

    fun handleBack() {
        if (isLoading) return
        errorMessage = null
        infoMessage = null
        stage = when (stage) {
            AuthStage.WELCOME -> AuthStage.WELCOME
            AuthStage.LOGIN -> AuthStage.WELCOME
            AuthStage.RESET_REQUEST -> AuthStage.LOGIN
            AuthStage.RESET_OTP -> AuthStage.RESET_REQUEST
            AuthStage.RESET_NEW_PASSWORD -> AuthStage.RESET_REQUEST
            AuthStage.SIGN_UP_EMAIL -> AuthStage.LOGIN
            AuthStage.SIGN_UP_OTP -> AuthStage.SIGN_UP_EMAIL
            AuthStage.SIGN_UP_DETAILS -> AuthStage.SIGN_UP_EMAIL
        }
    }

    BackHandler(enabled = stage != AuthStage.WELCOME) {
        handleBack()
    }

    // Live 60s resend countdown on OTP verification step
    LaunchedEffect(resendCooldownSec) {
        if (resendCooldownSec > 0) {
            delay(1000L)
            resendCooldownSec -= 1
        }
    }

    LaunchedEffect(username, stage) {
        if (stage != AuthStage.SIGN_UP_DETAILS) {
            checkingUsername = false
            usernameAvailable = null
            usernameHint = null
            return@LaunchedEffect
        }
        val cleaned = username.trim().lowercase()
        if (cleaned.isEmpty()) {
            checkingUsername = false
            usernameAvailable = null
            usernameHint = "3–24 lowercase letters, numbers, or _"
            return@LaunchedEffect
        }
        val formatErr = authManager.validateUsernameFormat(cleaned)
        if (formatErr != null) {
            checkingUsername = false
            usernameAvailable = false
            usernameHint = formatErr
            return@LaunchedEffect
        }
        if (!SupabaseConfig.isConfigured) {
            checkingUsername = false
            usernameAvailable = null
            usernameHint = null
            return@LaunchedEffect
        }
        checkingUsername = true
        usernameHint = "Checking @$cleaned..."
        delay(350L)
        val res = authManager.checkUsernameAvailable(cleaned)
        checkingUsername = false
        res.onSuccess { avail ->
            usernameAvailable = avail
            usernameHint = if (avail) "@$cleaned is available" else "@$cleaned is not available"
        }.onFailure { err ->
            usernameAvailable = null
            usernameHint = err.message
        }
    }

    fun sendOtpCode(isResend: Boolean = false) {
        if (isLoading) return
        focusManager.clearFocus()
        errorMessage = null
        infoMessage = null
        val cleanedEmail = email.trim().lowercase()
        val emailErr = authManager.validateEmailFormat(cleanedEmail)
        if (emailErr != null) {
            errorMessage = emailErr
            return
        }
        isLoading = true
        scope.launch {
            val result = authManager.sendSignupOtp(cleanedEmail)
            isLoading = false
            result.onSuccess { sent ->
                email = sent.email
                otpCode = ""
                verifiedEmailToken = ""
                resendCooldownSec = sent.cooldownSeconds
                infoMessage = if (isResend) {
                    "A new verification code was sent to ${sent.email}."
                } else {
                    "We sent a 6-digit verification code to ${sent.email}."
                }
                stage = AuthStage.SIGN_UP_OTP
            }.onFailure { err ->
                errorMessage = err.message ?: "Unable to send verification code."
            }
        }
    }

    fun verifyOtpCode() {
        if (isLoading) return
        focusManager.clearFocus()
        errorMessage = null
        infoMessage = null
        val digits = otpCode.filter { it.isDigit() }
        if (digits.length != 6) {
            errorMessage = "Please enter the 6-digit code from your email."
            return
        }
        isLoading = true
        scope.launch {
            val result = authManager.verifySignupOtp(email.trim().lowercase(), digits)
            isLoading = false
            result.onSuccess { token ->
                verifiedEmailToken = token
                infoMessage = null
                stage = AuthStage.SIGN_UP_DETAILS
            }.onFailure { err ->
                errorMessage = err.message ?: "Invalid or expired verification code."
            }
        }
    }

    fun submitLogin() {
        if (isLoading) return
        focusManager.clearFocus()
        errorMessage = null
        infoMessage = null
        val cleanedUsername = username.trim().lowercase()
        if (cleanedUsername.isBlank()) {
            errorMessage = "Please enter your @username."
            return
        }
        if (password.length < 6) {
            errorMessage = "Password must be at least 6 characters."
            return
        }
        isLoading = true
        scope.launch {
            val result = authManager.signIn(cleanedUsername, password)
            isLoading = false
            result.onSuccess {
                onAuthSuccess(false)
            }.onFailure { err ->
                errorMessage = err.message ?: "Unable to log in."
            }
        }
    }

    fun submitSignUpDetails() {
        if (isLoading) return
        focusManager.clearFocus()
        errorMessage = null
        infoMessage = null
        val cleanedUsername = username.trim().lowercase()
        if (verifiedEmailToken.isBlank()) {
            errorMessage = "Please verify your email address again."
            stage = AuthStage.SIGN_UP_EMAIL
            return
        }
        if (displayName.trim().isBlank()) {
            errorMessage = "Please enter your name."
            return
        }
        val formatErr = authManager.validateUsernameFormat(cleanedUsername)
        if (formatErr != null) {
            errorMessage = formatErr
            return
        }
        if (password.length < 6) {
            errorMessage = "Password must be at least 6 characters."
            return
        }
        isLoading = true
        scope.launch {
            val result = authManager.signUp(
                rawUsername = cleanedUsername,
                rawDisplayName = displayName.trim(),
                password = password,
                rawEmail = email.trim().lowercase(),
                verificationToken = verifiedEmailToken
            )
            isLoading = false
            result.onSuccess {
                verifiedEmailToken = ""
                onAuthSuccess(true)
            }.onFailure { err ->
                val msg = err.message ?: "Unable to create account."
                errorMessage = msg
                if (msg.contains("verification has expired", ignoreCase = true) ||
                    msg.contains("verify your email", ignoreCase = true)
                ) {
                    verifiedEmailToken = ""
                    stage = AuthStage.SIGN_UP_EMAIL
                }
            }
        }
    }

    fun sendResetOtpCode(isResend: Boolean = false) {
        if (isLoading) return
        focusManager.clearFocus()
        errorMessage = null
        infoMessage = null
        val cleanedUsername = username.trim().lowercase().removePrefix("@")
        val usernameErr = authManager.validateUsernameFormat(cleanedUsername)
        if (usernameErr != null) {
            errorMessage = usernameErr
            return
        }
        val cleanedEmail = email.trim().lowercase()
        if (cleanedEmail.isBlank() || !cleanedEmail.contains("@") || !cleanedEmail.contains(".")) {
            errorMessage = "Please enter the valid email linked to your account."
            return
        }
        isLoading = true
        scope.launch {
            val result = authManager.sendPasswordResetOtp(cleanedUsername, cleanedEmail)
            isLoading = false
            result.onSuccess { sent ->
                email = sent.email
                otpCode = ""
                resetToken = ""
                resendCooldownSec = sent.cooldownSeconds
                infoMessage = if (isResend) {
                    "If that username and email match, a new 6-digit code was sent."
                } else {
                    "If that username and email match an account, a 6-digit code has been sent to ${sent.email}."
                }
                stage = AuthStage.RESET_OTP
            }.onFailure { err ->
                errorMessage = err.message ?: "Unable to send reset code."
            }
        }
    }

    fun verifyResetOtpCode() {
        if (isLoading) return
        focusManager.clearFocus()
        errorMessage = null
        infoMessage = null
        val digits = otpCode.filter { it.isDigit() }
        if (digits.length != 6) {
            errorMessage = "Please enter the 6-digit code from your email."
            return
        }
        isLoading = true
        scope.launch {
            val result = authManager.verifyPasswordResetOtp(
                rawUsername = username.trim().lowercase().removePrefix("@"),
                rawEmail = email.trim().lowercase(),
                rawCode = digits
            )
            isLoading = false
            result.onSuccess { token ->
                resetToken = token
                password = ""
                confirmPassword = ""
                showPassword = false
                showConfirmPassword = false
                infoMessage = null
                stage = AuthStage.RESET_NEW_PASSWORD
            }.onFailure { err ->
                errorMessage = err.message ?: "Invalid or expired verification code."
            }
        }
    }

    fun submitNewPassword() {
        if (isLoading) return
        focusManager.clearFocus()
        errorMessage = null
        infoMessage = null
        if (resetToken.isBlank()) {
            errorMessage = "Please verify your email code again."
            stage = AuthStage.RESET_REQUEST
            return
        }
        if (password.length < 6) {
            errorMessage = "Password must be at least 6 characters."
            return
        }
        if (password != confirmPassword) {
            errorMessage = "Passwords do not match."
            return
        }
        isLoading = true
        scope.launch {
            val result = authManager.resetPasswordWithToken(
                rawUsername = username.trim().lowercase().removePrefix("@"),
                rawEmail = email.trim().lowercase(),
                resetToken = resetToken,
                newPassword = password,
                confirmPassword = confirmPassword
            )
            isLoading = false
            result.onSuccess {
                resetToken = ""
                otpCode = ""
                password = ""
                confirmPassword = ""
                showPassword = false
                showConfirmPassword = false
                infoMessage = "Password updated! Please log in with your new password."
                stage = AuthStage.LOGIN
            }.onFailure { err ->
                val msg = err.message ?: "Unable to update password."
                errorMessage = msg
                if (msg.contains("expired", ignoreCase = true) ||
                    msg.contains("verify your email", ignoreCase = true)
                ) {
                    resetToken = ""
                    stage = AuthStage.RESET_REQUEST
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        WelcomeMintWavesBackground()

        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                if (forward) {
                    (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 4 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 4 } + fadeOut())
                }
            },
            label = "auth_stage_transition",
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) { currentStage ->
            when (currentStage) {
                AuthStage.WELCOME -> WelcomeLandingStage(
                    onContinue = {
                        errorMessage = null
                        infoMessage = null
                        stage = AuthStage.LOGIN
                    },
                    onOpenTerms = { activeLegalPage = InAppLegalPage(termsTitle, AUTH_TERMS_URL) },
                    onOpenPrivacy = { activeLegalPage = InAppLegalPage(privacyTitle, AUTH_PRIVACY_URL) }
                )
                AuthStage.LOGIN,
                AuthStage.RESET_REQUEST,
                AuthStage.RESET_OTP,
                AuthStage.RESET_NEW_PASSWORD,
                AuthStage.SIGN_UP_EMAIL,
                AuthStage.SIGN_UP_OTP,
                AuthStage.SIGN_UP_DETAILS -> AuthFormStage(
                    stage = currentStage,
                    allowSignUp = !isTesterOnlyBuild,
                    email = email,
                    onEmailChange = { raw ->
                        email = raw.trim().take(160)
                        if (verifiedEmailToken.isNotBlank()) verifiedEmailToken = ""
                        if (resetToken.isNotBlank()) resetToken = ""
                    },
                    otpCode = otpCode,
                    onOtpCodeChange = { raw ->
                        otpCode = raw.filter { it.isDigit() }.take(6)
                    },
                    resendCooldownSec = resendCooldownSec,
                    onResendOtp = {
                        if (currentStage == AuthStage.RESET_OTP) sendResetOtpCode(isResend = true)
                        else sendOtpCode(isResend = true)
                    },
                    onChangeEmail = {
                        errorMessage = null
                        infoMessage = null
                        otpCode = ""
                        if (currentStage == AuthStage.RESET_OTP || currentStage == AuthStage.RESET_NEW_PASSWORD) {
                            resetToken = ""
                            stage = AuthStage.RESET_REQUEST
                        } else {
                            verifiedEmailToken = ""
                            stage = AuthStage.SIGN_UP_EMAIL
                        }
                    },
                    username = username,
                    onUsernameChange = { raw ->
                        username = raw.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(24)
                    },
                    displayName = displayName,
                    onDisplayNameChange = { displayName = it.take(60) },
                    password = password,
                    onPasswordChange = { password = it.take(128) },
                    confirmPassword = confirmPassword,
                    onConfirmPasswordChange = { confirmPassword = it.take(128) },
                    showPassword = showPassword,
                    onTogglePassword = { showPassword = !showPassword },
                    showConfirmPassword = showConfirmPassword,
                    onToggleConfirmPassword = { showConfirmPassword = !showConfirmPassword },
                    checkingUsername = checkingUsername,
                    usernameAvailable = usernameAvailable,
                    usernameHint = usernameHint,
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    infoMessage = infoMessage,
                    onForgotPassword = {
                        errorMessage = null
                        infoMessage = null
                        otpCode = ""
                        resetToken = ""
                        stage = AuthStage.RESET_REQUEST
                    },
                    onSubmit = {
                        when (currentStage) {
                            AuthStage.LOGIN -> submitLogin()
                            AuthStage.RESET_REQUEST -> sendResetOtpCode(isResend = false)
                            AuthStage.RESET_OTP -> verifyResetOtpCode()
                            AuthStage.RESET_NEW_PASSWORD -> submitNewPassword()
                            AuthStage.SIGN_UP_EMAIL -> sendOtpCode(isResend = false)
                            AuthStage.SIGN_UP_OTP -> verifyOtpCode()
                            AuthStage.SIGN_UP_DETAILS -> submitSignUpDetails()
                            AuthStage.WELCOME -> {}
                        }
                    },
                    onBack = { handleBack() },
                    onToggleAuthMode = {
                        if (!isTesterOnlyBuild) {
                            errorMessage = null
                            infoMessage = null
                            stage = if (currentStage == AuthStage.LOGIN) {
                                if (verifiedEmailToken.isNotBlank()) AuthStage.SIGN_UP_DETAILS else AuthStage.SIGN_UP_EMAIL
                            } else {
                                AuthStage.LOGIN
                            }
                        }
                    },
                    onOpenTerms = { activeLegalPage = InAppLegalPage(termsTitle, AUTH_TERMS_URL) },
                    onOpenPrivacy = { activeLegalPage = InAppLegalPage(privacyTitle, AUTH_PRIVACY_URL) }
                )
            }
        }

        activeLegalPage?.let { legalPage ->
            InAppLegalWebViewDialog(
                page = legalPage,
                onDismiss = { activeLegalPage = null }
            )
        }
    }
}

@Composable
private fun WelcomeLandingStage(
    onContinue: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Brand Headline with fresh Outfit font + burst rays
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 18.dp)
            ) {
                Text(
                    text = "Welcome to",
                    fontFamily = AuthDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 31.sp,
                    letterSpacing = (-0.5).sp,
                    color = WelcomeGreenDeep
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    EmeraldBurstRays(mirrored = true)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "UChat",
                        fontFamily = AuthDisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 52.sp,
                        letterSpacing = (-1.2).sp,
                        color = WelcomeGreenVibrant
                    )
                    Spacer(Modifier.width(10.dp))
                    EmeraldBurstRays(mirrored = false)
                }
            }

            // Centerpiece Animated Hero Scene (phone with original logo + animated bell & paper plane)
            AnimatedUChatHeroScene(
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // Bottom CONTINUE CTA + Single-Line Terms & Privacy Policy Links
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .height(58.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = CircleShape,
                            ambientColor = WelcomeGreenVibrant.copy(alpha = 0.45f),
                            spotColor = WelcomeGreenVibrant.copy(alpha = 0.55f)
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(WelcomeGreenBright, WelcomeGreenVibrant, Color(0xFF049245))
                            )
                        )
                        .clickable(onClick = onContinue)
                        .testTag("auth_welcome_continue_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Spacer(Modifier.width(28.dp))
                        Text(
                            text = "CONTINUE",
                            fontFamily = AuthDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = 1.4.sp,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Continue",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                SingleLineTermsAndPrivacyText(
                    onOpenTerms = onOpenTerms,
                    onOpenPrivacy = onOpenPrivacy
                )
            }
        }
    }
}

@Composable
private fun AuthFormStage(
    stage: AuthStage,
    allowSignUp: Boolean = true,
    email: String,
    onEmailChange: (String) -> Unit,
    otpCode: String,
    onOtpCodeChange: (String) -> Unit,
    resendCooldownSec: Int,
    onResendOtp: () -> Unit,
    onChangeEmail: () -> Unit,
    username: String,
    onUsernameChange: (String) -> Unit,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    confirmPassword: String,
    onConfirmPasswordChange: (String) -> Unit,
    showPassword: Boolean,
    onTogglePassword: () -> Unit,
    showConfirmPassword: Boolean,
    onToggleConfirmPassword: () -> Unit,
    checkingUsername: Boolean,
    usernameAvailable: Boolean?,
    usernameHint: String?,
    isLoading: Boolean,
    errorMessage: String?,
    infoMessage: String?,
    onForgotPassword: () -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    onToggleAuthMode: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val isResetFlow = stage == AuthStage.RESET_REQUEST ||
        stage == AuthStage.RESET_OTP ||
        stage == AuthStage.RESET_NEW_PASSWORD
    val isSignUpFlow = allowSignUp && stage != AuthStage.LOGIN && !isResetFlow

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = WelcomeGreenVibrant,
        unfocusedBorderColor = Color(0xFFCDE7D7),
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White.copy(alpha = 0.94f),
        focusedTextColor = AuthInkDark,
        unfocusedTextColor = AuthInkDark,
        focusedLabelColor = WelcomeGreenDeep,
        unfocusedLabelColor = AuthInkMuted,
        focusedLeadingIconColor = WelcomeGreenVibrant,
        unfocusedLeadingIconColor = AuthInkMuted,
        focusedTrailingIconColor = AuthInkMuted,
        unfocusedTrailingIconColor = AuthInkMuted,
        cursorColor = WelcomeGreenVibrant
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with accessible 48.dp Back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.92f),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, Color(0xFFD5EFE0), CircleShape)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("auth_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = WelcomeGreenDeep
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Original UChat Logo Badge
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = RoundedCornerShape(24.dp),
                        ambientColor = WelcomeGreenVibrant.copy(alpha = 0.35f),
                        spotColor = WelcomeGreenVibrant.copy(alpha = 0.35f)
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF0B2418))
                    .border(2.dp, Color.White, RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "UChat logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = when {
                    !allowSignUp -> "Tester Sign In"
                    stage == AuthStage.RESET_REQUEST -> "Reset Password"
                    stage == AuthStage.RESET_OTP -> "Verify Code"
                    stage == AuthStage.RESET_NEW_PASSWORD -> "New Password"
                    stage == AuthStage.SIGN_UP_EMAIL -> "Verify Your Email"
                    stage == AuthStage.SIGN_UP_OTP -> "Enter Code"
                    stage == AuthStage.SIGN_UP_DETAILS -> "Create Account"
                    else -> "Welcome Back"
                },
                fontFamily = AuthDisplayFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 31.sp,
                letterSpacing = (-0.6).sp,
                color = WelcomeGreenDeep
            )

            if (!allowSignUp) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = WelcomeGreenVibrant.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(
                        1.dp,
                        WelcomeGreenVibrant.copy(alpha = 0.32f),
                        RoundedCornerShape(50)
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = WelcomeGreenDeep,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Exclusive Early Tester Build",
                            fontFamily = AuthBodyFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = WelcomeGreenDeep
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = when {
                    !allowSignUp -> "Sign in with your admin-issued Test ID.\nYour account locks to this device on first login."
                    stage == AuthStage.RESET_REQUEST -> "Enter your @username and linked email to receive a reset code"
                    stage == AuthStage.RESET_OTP -> "Enter the 6-digit reset code sent to $email"
                    stage == AuthStage.RESET_NEW_PASSWORD -> "Choose a strong new password for @$username"
                    stage == AuthStage.SIGN_UP_EMAIL -> "Enter a valid email address to receive your verification code"
                    stage == AuthStage.SIGN_UP_OTP -> "Enter the 6-digit code sent to $email"
                    stage == AuthStage.SIGN_UP_DETAILS -> "Add your name, pick a @username, and set a password"
                    else -> "Log in with your @username & password"
                },
                fontFamily = AuthBodyFont,
                fontSize = 14.sp,
                color = AuthInkMuted,
                textAlign = TextAlign.Center
            )

            if (isSignUpFlow || isResetFlow) {
                Spacer(Modifier.height(14.dp))
                val stepIndex = when (stage) {
                    AuthStage.SIGN_UP_EMAIL, AuthStage.RESET_REQUEST -> 0
                    AuthStage.SIGN_UP_OTP, AuthStage.RESET_OTP -> 1
                    else -> 2
                }
                val stepLabels = if (isResetFlow) {
                    listOf("Account", "Verify", "Password")
                } else {
                    listOf("Email", "Verify", "Profile")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag(if (isResetFlow) "auth_reset_stepper" else "auth_signup_stepper")
                ) {
                    stepLabels.forEachIndexed { idx, label ->
                        val active = idx <= stepIndex
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (idx == stepIndex) 10.dp else 8.dp)
                                    .clip(CircleShape)
                                    .background(if (active) WelcomeGreenVibrant else Color(0xFFCDE7D7))
                            )
                            Text(
                                text = label,
                                fontFamily = AuthBodyFont,
                                fontSize = 12.sp,
                                fontWeight = if (idx == stepIndex) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) WelcomeGreenDeep else AuthInkMuted
                            )
                        }
                        if (idx < 2) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(2.dp)
                                    .background(if (idx < stepIndex) WelcomeGreenVibrant else Color(0xFFD6EDE0))
                            )
                        }
                    }
                }
            }

            if (!allowSignUp) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = Color(0xFFFFF8E1),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFFFCA28).copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .testTag("auth_tester_seven_day_notice")
                ) {
                    Text(
                        text = "Notice: Test accounts are automatically suspended and deleted from the server after 7 days (Admin can also delete anytime). Profile editing, Linked Devices, and login on other devices or the main UChat app are disabled.",
                        fontFamily = AuthBodyFont,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = Color(0xFF7C4A03),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            if (!SupabaseConfig.isConfigured) {
                Surface(
                    color = Color(0xFFFFEBEE),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Error,
                            contentDescription = null,
                            tint = Color(0xFFD32F2F),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Supabase secrets are not configured in this build.",
                            fontFamily = AuthBodyFont,
                            fontSize = 12.sp,
                            color = Color(0xFFC62828)
                        )
                    }
                }
            }

            // Clean elevated white card holding inputs
            Surface(
                color = Color.White.copy(alpha = 0.94f),
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFFD8F0E2), RoundedCornerShape(26.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (stage) {
                        AuthStage.RESET_REQUEST -> {
                            OutlinedTextField(
                                value = username,
                                onValueChange = onUsernameChange,
                                label = { Text("Username", fontFamily = AuthBodyFont) },
                                placeholder = { Text("your_username", fontFamily = AuthBodyFont) },
                                leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                colors = fieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_reset_username_input")
                            )

                            Spacer(Modifier.height(12.dp))

                            OutlinedTextField(
                                value = email,
                                onValueChange = onEmailChange,
                                label = { Text("Linked email address", fontFamily = AuthBodyFont) },
                                placeholder = { Text("you@example.com", fontFamily = AuthBodyFont) },
                                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { onSubmit() }
                                ),
                                colors = fieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_reset_email_input")
                            )
                        }

                        AuthStage.RESET_NEW_PASSWORD -> {
                            Surface(
                                color = Color(0xFFF0FBF5),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFFBCE8CF), RoundedCornerShape(50))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Code verified",
                                        tint = WelcomeGreenVibrant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "@$username • Verified",
                                        fontFamily = AuthBodyFont,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WelcomeGreenDeep,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            OutlinedTextField(
                                value = password,
                                onValueChange = onPasswordChange,
                                label = { Text("New password (min 6 chars)", fontFamily = AuthBodyFont) },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = onTogglePassword) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showPassword) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                colors = fieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_reset_new_password_input")
                            )

                            Spacer(Modifier.height(12.dp))

                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = onConfirmPasswordChange,
                                label = { Text("Confirm new password", fontFamily = AuthBodyFont) },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = onToggleConfirmPassword) {
                                        Icon(
                                            imageVector = if (showConfirmPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showConfirmPassword) "Hide confirm password" else "Show confirm password"
                                        )
                                    }
                                },
                                singleLine = true,
                                isError = confirmPassword.isNotEmpty() && confirmPassword != password,
                                supportingText = if (confirmPassword.isNotEmpty() && confirmPassword != password) {
                                    { Text("Passwords do not match", color = Color(0xFFD32F2F), fontSize = 11.5.sp) }
                                } else null,
                                visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { onSubmit() }
                                ),
                                colors = fieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_reset_confirm_password_input")
                            )
                        }

                        AuthStage.SIGN_UP_EMAIL -> {
                            OutlinedTextField(
                                value = email,
                                onValueChange = onEmailChange,
                                label = { Text("Email address", fontFamily = AuthBodyFont) },
                                placeholder = { Text("you@example.com", fontFamily = AuthBodyFont) },
                                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { onSubmit() }
                                ),
                                colors = fieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_signup_email_input")
                            )
                        }

                        AuthStage.SIGN_UP_OTP, AuthStage.RESET_OTP -> {
                            Surface(
                                color = Color(0xFFF0FBF5),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFFBCE8CF), RoundedCornerShape(14.dp))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MarkEmailRead,
                                        contentDescription = null,
                                        tint = WelcomeGreenVibrant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = email,
                                        fontFamily = AuthBodyFont,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WelcomeGreenDeep,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = onChangeEmail,
                                        enabled = !isLoading,
                                        modifier = Modifier.testTag("auth_change_email_button")
                                    ) {
                                        Text(
                                            text = "Change",
                                            fontFamily = AuthBodyFont,
                                            fontWeight = FontWeight.Bold,
                                            color = WelcomeGreenVibrant
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            OutlinedTextField(
                                value = otpCode,
                                onValueChange = onOtpCodeChange,
                                label = { Text("6-digit verification code", fontFamily = AuthBodyFont) },
                                placeholder = { Text("123456", fontFamily = AuthBodyFont) },
                                leadingIcon = { Icon(Icons.Filled.Pin, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { onSubmit() }
                                ),
                                colors = fieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_otp_code_input")
                            )

                            Spacer(Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Check Inbox or Spam folder",
                                    fontFamily = AuthBodyFont,
                                    fontSize = 11.5.sp,
                                    color = AuthInkMuted
                                )
                                TextButton(
                                    onClick = onResendOtp,
                                    enabled = !isLoading && resendCooldownSec == 0,
                                    modifier = Modifier.testTag("auth_resend_otp_button")
                                ) {
                                    Text(
                                        text = if (resendCooldownSec > 0) "Resend in ${resendCooldownSec}s" else "Resend Code",
                                        fontFamily = AuthBodyFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = if (resendCooldownSec > 0) AuthInkMuted else WelcomeGreenVibrant
                                    )
                                }
                            }
                        }

                        AuthStage.SIGN_UP_DETAILS -> {
                            Surface(
                                color = Color(0xFFF0FBF5),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFFBCE8CF), RoundedCornerShape(50))
                                    .testTag("auth_verified_email_badge")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Email verified",
                                        tint = WelcomeGreenVibrant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = email,
                                        fontFamily = AuthBodyFont,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WelcomeGreenDeep,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Verified",
                                        fontFamily = AuthBodyFont,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WelcomeGreenVibrant
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            OutlinedTextField(
                                value = displayName,
                                onValueChange = onDisplayNameChange,
                                label = { Text("Full Name", fontFamily = AuthBodyFont) },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                colors = fieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_display_name_input")
                            )

                            Spacer(Modifier.height(12.dp))

                            OutlinedTextField(
                                value = username,
                                onValueChange = onUsernameChange,
                                label = { Text("Username", fontFamily = AuthBodyFont) },
                                leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                supportingText = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (checkingUsername) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(12.dp),
                                                strokeWidth = 1.5.dp,
                                                color = WelcomeGreenVibrant
                                            )
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = usernameHint ?: "3–24 lowercase letters, numbers, or _",
                                            fontFamily = AuthBodyFont,
                                            color = when (usernameAvailable) {
                                                true -> WelcomeGreenVibrant
                                                false -> Color(0xFFD32F2F)
                                                null -> AuthInkMuted
                                            }
                                        )
                                    }
                                },
                                colors = fieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_username_input")
                            )

                            Spacer(Modifier.height(10.dp))

                            OutlinedTextField(
                                value = password,
                                onValueChange = onPasswordChange,
                                label = { Text("Choose Password (min 6 chars)", fontFamily = AuthBodyFont) },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = onTogglePassword) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showPassword) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { onSubmit() }
                                ),
                                colors = fieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_password_input")
                            )
                        }

                        AuthStage.LOGIN, AuthStage.WELCOME -> {
                            OutlinedTextField(
                                value = username,
                                onValueChange = onUsernameChange,
                                label = { Text("Username", fontFamily = AuthBodyFont) },
                                leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                colors = fieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_username_input")
                            )

                            Spacer(Modifier.height(12.dp))

                            OutlinedTextField(
                                value = password,
                                onValueChange = onPasswordChange,
                                label = { Text("Password", fontFamily = AuthBodyFont) },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = onTogglePassword) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showPassword) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { onSubmit() }
                                ),
                                colors = fieldColors,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_password_input")
                            )

                            if (allowSignUp) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = onForgotPassword,
                                        enabled = !isLoading,
                                        modifier = Modifier.testTag("auth_forgot_password_button")
                                    ) {
                                        Text(
                                            text = "Forgot password?",
                                            fontFamily = AuthBodyFont,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WelcomeGreenVibrant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (infoMessage != null) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = Color(0xFFEAF9F0),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = WelcomeGreenVibrant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = infoMessage,
                                    fontFamily = AuthBodyFont,
                                    fontSize = 12.sp,
                                    color = WelcomeGreenDeep
                                )
                            }
                        }
                    }

                    if (errorMessage != null) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = Color(0xFFFFEBEE),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Error,
                                    contentDescription = null,
                                    tint = Color(0xFFD32F2F),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = errorMessage,
                                    fontFamily = AuthBodyFont,
                                    fontSize = 12.sp,
                                    color = Color(0xFFC62828)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    val ctaLabel = when (stage) {
                        AuthStage.RESET_REQUEST -> "SEND CODE"
                        AuthStage.RESET_OTP -> "VERIFY CODE"
                        AuthStage.RESET_NEW_PASSWORD -> "UPDATE PASSWORD"
                        AuthStage.SIGN_UP_EMAIL -> "CONTINUE"
                        AuthStage.SIGN_UP_OTP -> "VERIFY CODE"
                        AuthStage.SIGN_UP_DETAILS -> "CREATE ACCOUNT"
                        AuthStage.LOGIN, AuthStage.WELCOME -> "LOG IN"
                    }

                    // Vibrant emerald pill primary CTA
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .shadow(
                                elevation = 10.dp,
                                shape = CircleShape,
                                ambientColor = WelcomeGreenVibrant.copy(alpha = 0.40f),
                                spotColor = WelcomeGreenVibrant.copy(alpha = 0.50f)
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(WelcomeGreenBright, WelcomeGreenVibrant, Color(0xFF049245))
                                )
                            )
                            .clickable(enabled = !isLoading, onClick = onSubmit)
                            .testTag("auth_submit_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Text(
                                text = ctaLabel,
                                fontFamily = AuthDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                letterSpacing = 1.2.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            if (allowSignUp) {
                Spacer(Modifier.height(20.dp))

                // Bottom toggle between Log In (no OTP) and Sign Up (email OTP required)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onToggleAuthMode)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag(
                            if (isSignUpFlow || isResetFlow) "auth_switch_to_login"
                            else "auth_switch_to_signup"
                        )
                ) {
                    Text(
                        text = when {
                            isResetFlow -> "Remembered your password? "
                            isSignUpFlow -> "Already have an account? "
                            else -> "Don't have an account? "
                        },
                        fontFamily = AuthBodyFont,
                        fontSize = 14.sp,
                        color = AuthInkMuted
                    )
                    Text(
                        text = if (isSignUpFlow || isResetFlow) "Log In" else "Sign Up",
                        fontFamily = AuthDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = WelcomeGreenVibrant
                    )
                }
            } else {
                Spacer(Modifier.height(14.dp))
            }

            Spacer(Modifier.height(10.dp))

            SingleLineTermsAndPrivacyText(
                onOpenTerms = onOpenTerms,
                onOpenPrivacy = onOpenPrivacy
            )

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SingleLineTermsAndPrivacyText(
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val linkStyle = TextLinkStyles(
        style = SpanStyle(
            color = WelcomeGreenVibrant,
            fontWeight = FontWeight.Bold
        ),
        pressedStyle = SpanStyle(
            color = WelcomeGreenDeep,
            fontWeight = FontWeight.Bold
        )
    )

    val annotated = buildAnnotatedString {
        append("By continuing you agree to our ")
        withLink(
            LinkAnnotation.Clickable(
                tag = "terms",
                styles = linkStyle,
                linkInteractionListener = { onOpenTerms() }
            )
        ) {
            append("Terms")
        }
        append(" & ")
        withLink(
            LinkAnnotation.Clickable(
                tag = "privacy",
                styles = linkStyle,
                linkInteractionListener = { onOpenPrivacy() }
            )
        ) {
            append("Privacy Policy")
        }
        append(".")
    }

    Text(
        text = annotated,
        fontFamily = AuthBodyFont,
        fontSize = 11.5.sp,
        letterSpacing = (-0.2).sp,
        color = AuthInkMuted,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .testTag("auth_terms_privacy_single_line")
    )
}

@Composable
fun ProfileSetupScreen(
    viewModel: UChatViewModel,
    suggestedDisplayName: String,
    suggestedUsername: String,
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by remember {
        mutableStateOf(suggestedDisplayName.ifBlank { suggestedUsername.ifBlank { "UChat User" } }.take(60))
    }
    var username by remember {
        val base = suggestedUsername
            .lowercase()
            .replace(Regex("[^a-z0-9_]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(24)
            .let { if (it.length < 3) "uchat_user" else it }
        mutableStateOf(base)
    }
    var about by remember { mutableStateOf("Hey there! I am using UChat.") }
    var avatarBase64 by remember { mutableStateOf<String?>(null) }

    var availabilityStatus by remember { mutableStateOf<String?>(null) }
    var isAvailable by remember { mutableStateOf<Boolean?>(null) }
    var checkingAvailability by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = MediaUtils.compressProfilePhotoToBase64(context, uri)
                if (compressed != null) avatarBase64 = compressed
            }
        }
    }

    LaunchedEffect(username) {
        val cleaned = username.trim().lowercase()
        val err = viewModel.validateUsername(cleaned)
        if (err != null) {
            isAvailable = false
            availabilityStatus = err
            checkingAvailability = false
            return@LaunchedEffect
        }
        checkingAvailability = true
        availabilityStatus = "Checking @$cleaned..."
        delay(350L)
        val result = viewModel.checkUsernameAvailable(cleaned)
        checkingAvailability = false
        result.onSuccess { avail ->
            isAvailable = avail
            availabilityStatus = if (avail) "@$cleaned is available" else "@$cleaned is already taken"
        }.onFailure { ex ->
            isAvailable = false
            availabilityStatus = ex.message ?: "Unable to verify username"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Create your UChat ID",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Choose a globally unique @username and profile photo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))

            Box(
                modifier = Modifier
                    .clickable {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("setup_avatar_picker")
            ) {
                UserAvatar(
                    name = displayName.ifBlank { username.ifBlank { "U" } },
                    avatarBase64 = avatarBase64,
                    size = 96.dp
                )
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(32.dp)
                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = "Choose profile photo",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
            )

            OutlinedTextField(
                value = username,
                onValueChange = { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(24) },
                label = { Text("Unique username") },
                leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                supportingText = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (checkingAvailability) {
                            CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = availabilityStatus ?: "3–24 lowercase letters, numbers, or _",
                            color = when (isAvailable) {
                                true -> MaterialTheme.colorScheme.primary
                                false -> MaterialTheme.colorScheme.error
                                null -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_username_input")
            )

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text("Display name") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_display_name_input")
            )

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = about,
                onValueChange = { about = it.take(160) },
                label = { Text("About / Status") },
                maxLines = 2,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_about_input")
            )

            if (submitError != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = submitError ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    submitError = null
                    saving = true
                    scope.launch {
                        val res = viewModel.completeProfileSetup(username, displayName, about, avatarBase64)
                        saving = false
                        res.onFailure { ex -> submitError = ex.message ?: "Failed to create profile" }
                    }
                },
                enabled = !saving && isAvailable == true && displayName.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("setup_complete_button")
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = "Enter UChat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            TextButton(
                onClick = onSignOut,
                modifier = Modifier.testTag("setup_sign_out_button")
            ) {
                Text("Use a different account", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
