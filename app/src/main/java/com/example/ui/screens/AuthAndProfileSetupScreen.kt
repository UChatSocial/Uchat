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
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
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
    SIGN_UP
}

@Composable
fun AuthScreen(
    authManager: UChatAuthManager,
    onAuthSuccess: (isNewAccount: Boolean) -> Unit,
    onAuthModeChanged: (isSignUp: Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val isTesterOnlyBuild = BuildConfig.TESTER_ONLY_BUILD
    var stage by remember { mutableStateOf(AuthStage.WELCOME) }
    val isSignUpMode = !isTesterOnlyBuild && stage == AuthStage.SIGN_UP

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

    BackHandler(enabled = stage != AuthStage.WELCOME) {
        stage = if (!isTesterOnlyBuild && stage == AuthStage.SIGN_UP) AuthStage.LOGIN else AuthStage.WELCOME
    }

    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var checkingUsername by remember { mutableStateOf(false) }
    var usernameAvailable by remember { mutableStateOf<Boolean?>(null) }
    var usernameHint by remember { mutableStateOf<String?>(null) }

    var activeLegalPage by remember { mutableStateOf<InAppLegalPage?>(null) }
    val termsTitle = stringResource(R.string.legal_terms_title)
    val privacyTitle = stringResource(R.string.legal_privacy_title)

    LaunchedEffect(username, isSignUpMode) {
        if (!isSignUpMode) {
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

    fun submitAuth() {
        if (isLoading) return
        focusManager.clearFocus()
        errorMessage = null
        val cleanedUsername = username.trim().lowercase()
        val formatErr = authManager.validateUsernameFormat(cleanedUsername)
        if (isSignUpMode && formatErr != null) {
            errorMessage = formatErr
            return
        }
        if (!isSignUpMode && cleanedUsername.isBlank()) {
            errorMessage = "Please enter your @username."
            return
        }
        if (isSignUpMode && displayName.trim().isBlank()) {
            errorMessage = "Please enter your display name."
            return
        }
        if (password.length < 6) {
            errorMessage = "Password must be at least 6 characters."
            return
        }
        isLoading = true
        scope.launch {
            val result = if (isSignUpMode) {
                authManager.signUp(cleanedUsername, displayName.trim(), password)
            } else {
                authManager.signIn(cleanedUsername, password)
            }
            isLoading = false
            result.onSuccess {
                onAuthSuccess(isSignUpMode)
            }.onFailure { err ->
                errorMessage = err.message ?: "Unable to complete authentication."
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
                        stage = AuthStage.LOGIN
                    },
                    onOpenTerms = { activeLegalPage = InAppLegalPage(termsTitle, AUTH_TERMS_URL) },
                    onOpenPrivacy = { activeLegalPage = InAppLegalPage(privacyTitle, AUTH_PRIVACY_URL) }
                )
                AuthStage.LOGIN, AuthStage.SIGN_UP -> AuthFormStage(
                    isSignUpMode = !isTesterOnlyBuild && currentStage == AuthStage.SIGN_UP,
                    allowSignUp = !isTesterOnlyBuild,
                    username = username,
                    onUsernameChange = { raw ->
                        username = raw.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(24)
                    },
                    displayName = displayName,
                    onDisplayNameChange = { displayName = it.take(60) },
                    password = password,
                    onPasswordChange = { password = it.take(128) },
                    showPassword = showPassword,
                    onTogglePassword = { showPassword = !showPassword },
                    checkingUsername = checkingUsername,
                    usernameAvailable = usernameAvailable,
                    usernameHint = usernameHint,
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    onSubmit = { submitAuth() },
                    onBack = {
                        errorMessage = null
                        stage = if (!isTesterOnlyBuild && currentStage == AuthStage.SIGN_UP) AuthStage.LOGIN else AuthStage.WELCOME
                    },
                    onToggleAuthMode = {
                        if (!isTesterOnlyBuild) {
                            errorMessage = null
                            stage = if (currentStage == AuthStage.SIGN_UP) AuthStage.LOGIN else AuthStage.SIGN_UP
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
    isSignUpMode: Boolean,
    allowSignUp: Boolean = true,
    username: String,
    onUsernameChange: (String) -> Unit,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    showPassword: Boolean,
    onTogglePassword: () -> Unit,
    checkingUsername: Boolean,
    usernameAvailable: Boolean?,
    usernameHint: String?,
    isLoading: Boolean,
    errorMessage: String?,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    onToggleAuthMode: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val focusManager = LocalFocusManager.current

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
            // Top bar with Back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.92f),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .size(44.dp)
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
                com.example.ui.components.UChatBrandLogo(
                    contentDescription = "UChat logo",
                    defaultScale = ContentScale.Fit,
                    customScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = when {
                    !allowSignUp -> "Tester Sign In"
                    isSignUpMode -> "Create Account"
                    else -> "Welcome Back"
                },
                fontFamily = AuthDisplayFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 32.sp,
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
                    isSignUpMode -> "Pick your @username to join UChat"
                    else -> "Log in with your @username & password"
                },
                fontFamily = AuthBodyFont,
                fontSize = 14.sp,
                color = AuthInkMuted,
                textAlign = TextAlign.Center
            )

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

            Spacer(Modifier.height(24.dp))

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
                        supportingText = if (isSignUpMode) {
                            {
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
                            }
                        } else {
                            null
                        },
                        colors = fieldColors,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_username_input")
                    )

                    if (isSignUpMode) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = onDisplayNameChange,
                            label = { Text("Display Name", fontFamily = AuthBodyFont) },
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
                    }

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = onPasswordChange,
                        label = {
                            Text(
                                text = if (isSignUpMode) "Password (min 6 chars)" else "Password",
                                fontFamily = AuthBodyFont
                            )
                        },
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

                    // Vibrant emerald pill Login / Sign Up CTA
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
                                text = if (isSignUpMode) "SIGN UP" else "LOG IN",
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

                // Bottom toggle: "Don't have an account? Sign Up" / "Already have an account? Log In"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onToggleAuthMode)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag(if (isSignUpMode) "auth_switch_to_login" else "auth_switch_to_signup")
                ) {
                    Text(
                        text = if (isSignUpMode) "Already have an account? " else "Don't have an account? ",
                        fontFamily = AuthBodyFont,
                        fontSize = 14.sp,
                        color = AuthInkMuted
                    )
                    Text(
                        text = if (isSignUpMode) "Log In" else "Sign Up",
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
