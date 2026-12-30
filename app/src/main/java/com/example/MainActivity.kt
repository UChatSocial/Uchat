package com.example

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import com.example.data.ServiceNotificationManager
import com.example.data.UChatDeepLinks
import com.example.data.cache.LocalChatCache
import com.example.data.local.LocalMediaStore
import com.example.data.local.UChatDatabase
import com.example.data.model.CallRecord
import com.example.data.model.MainTab
import com.example.data.model.UiState
import com.example.data.repository.AdminRepository
import com.example.data.repository.CallRepository
import com.example.data.repository.ChannelRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.LinkedDeviceRepository
import com.example.data.repository.ProfileRepository
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.UChatAuthManager
import com.example.data.update.AppUpdateChecker
import com.example.data.update.AppUpdateState
import com.example.media.AttachmentPolicy
import com.example.media.CloudflareRealtimeClient
import com.example.media.IncomingShareHelper
import com.example.media.IncomingSharePayload
import com.example.ui.components.blockBackgroundTouches
import com.example.media.NotificationHelper
import com.example.media.StorageAccessManager
import com.example.service.UChatAppVisibility
import com.example.service.UChatRealtimeService
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.CircleShape
import com.example.data.security.AppLockManager
import com.example.data.security.AppLockMode
import com.example.data.supabase.UChatSession
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FullScreenViewerHost
import com.example.ui.components.MediaEditorOverlayHost
import com.example.ui.components.Ps5WelcomeOverlay
import com.example.ui.components.StatusBarBlurOverlay
import com.example.ui.components.StatusBarUpdateLoadingBar
import com.example.ui.components.UChatSplashOverlay
import com.example.ui.screens.ActiveCallOverlay
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AdminPasscodeScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallsTabScreen
import com.example.ui.screens.ChannelDetailScreen
import com.example.ui.screens.ChannelsTabScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsTabScreen
import com.example.ui.screens.ProfileQrCodeScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.RestoreFromDriveScreen
import com.example.ui.screens.SettingsTabScreen
import com.example.ui.screens.ShareTargetPickerScreen
import com.example.ui.theme.AppIconManager
import com.example.ui.theme.AppLanguageManager
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalUChatColors
import com.example.ui.theme.SeasonalUiManager
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemeModeManager
import com.example.ui.theme.UChatTheme
import com.example.ui.theme.UChatUiPreferences
import com.example.viewmodel.UChatViewModel
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private val _pendingNotificationIntent = MutableStateFlow<Intent?>(null)
    private val pendingNotificationIntent: StateFlow<Intent?> = _pendingNotificationIntent.asStateFlow()

    private val _pendingSharePayload = MutableStateFlow<IncomingSharePayload?>(null)
    private val pendingSharePayload: StateFlow<IncomingSharePayload?> = _pendingSharePayload.asStateFlow()

    private val _pendingProfileUsername = MutableStateFlow<String?>(null)
    private val pendingProfileUsername: StateFlow<String?> = _pendingProfileUsername.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.util.CrashLogger.install(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Immediately hand off to our single theme-aware UChat splash screen (no double splash)
            splashScreen.setOnExitAnimationListener { splashView -> splashView.remove() }
        }
        ThemeModeManager.initialize(this)
        val systemNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val darkLaunch = when (ThemeModeManager.themeMode.value) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> systemNight
        }
        window.setBackgroundDrawable(ColorDrawable(if (darkLaunch) AndroidColor.BLACK else AndroidColor.WHITE))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        @Suppress("DEPRECATION")
        window.clearFlags(
            WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
        )
        @Suppress("DEPRECATION")
        window.statusBarColor = AndroidColor.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = AndroidColor.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.navigationBarDividerColor = AndroidColor.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        AppIconManager.initialize(this)
        SeasonalUiManager.initialize(this)
        StorageAccessManager.initialize(this)
        UChatUiPreferences.init(this)
        AppLockManager.init(this)
        AppLanguageManager.init(this)
        com.example.data.security.E2eeCryptoManager.init(this)
        lifecycleScope.launch(Dispatchers.IO) {
            NotificationHelper.ensureChannels(this@MainActivity)
            AppIconManager.syncFromPackageManager(this@MainActivity)
            com.example.data.klipy.KlipyClient.warmUpAsync(this@MainActivity)
            com.example.ui.components.EmojiBaseRepository.ensureLoaded(this@MainActivity)
        }
        applyCallLockscreenFlags(intent)
        captureIncomingIntent(intent)
        setContent {
            UChatAppRoot(
                pendingIntentFlow = pendingNotificationIntent,
                onConsumePendingIntent = { _pendingNotificationIntent.value = null },
                pendingShareFlow = pendingSharePayload,
                onConsumePendingShare = {
                    IncomingShareHelper.cleanupPayload(_pendingSharePayload.value)
                    _pendingSharePayload.value = null
                },
                pendingProfileUsernameFlow = pendingProfileUsername,
                onConsumePendingProfileUsername = { _pendingProfileUsername.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyCallLockscreenFlags(intent)
        captureIncomingIntent(intent)
    }

    private fun applyCallLockscreenFlags(intent: Intent?) {
        val isCallIntent = intent?.hasExtra(NotificationHelper.EXTRA_CALL_ID) == true ||
            intent?.hasExtra(NotificationHelper.EXTRA_ACCEPT_CALL_ID) == true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            if (isCallIntent && intent?.hasExtra(NotificationHelper.EXTRA_ACCEPT_CALL_ID) == true) {
                val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                if (km?.isKeyguardLocked == true) {
                    runCatching { km.requestDismissKeyguard(this, null) }
                }
            }
        } else if (isCallIntent) {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
    }

    private fun extractProfileUsernameFromIntent(intent: Intent): String? {
        if (intent.action != Intent.ACTION_VIEW) return null
        val uriString = intent.data?.toString() ?: return null
        return UChatDeepLinks.extractProfileUsername(uriString)
    }

    private fun captureIncomingIntent(intent: Intent?) {
        if (intent == null) return
        extractProfileUsernameFromIntent(intent)?.let { targetUsername ->
            _pendingProfileUsername.value = targetUsername
            return
        }
        if (IncomingShareHelper.isShareIntent(intent)) {
            val copy = Intent(intent)
            lifecycleScope.launch {
                val payload = IncomingShareHelper.extractFromIntent(this@MainActivity, copy)
                if (payload != null) {
                    IncomingShareHelper.cleanupPayload(_pendingSharePayload.value)
                    _pendingSharePayload.value = payload
                }
            }
            return
        }
        val hasTarget = intent.hasExtra(NotificationHelper.EXTRA_CONVERSATION_ID) ||
            intent.hasExtra(NotificationHelper.EXTRA_CALL_ID) ||
            intent.hasExtra(NotificationHelper.EXTRA_ACCEPT_CALL_ID) ||
            intent.hasExtra(NotificationHelper.EXTRA_REOPEN_CALL)
        if (hasTarget) {
            _pendingNotificationIntent.value = Intent(intent)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (com.example.ui.components.StoryVolumeController.handleKeyEvent(this, event.keyCode, event.action)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        com.example.ui.components.FullScreenVideoPlayerController.onPipModeChanged(isInPictureInPictureMode)
    }
}

@Composable
fun UChatAppRoot(
    pendingIntentFlow: StateFlow<Intent?>,
    onConsumePendingIntent: () -> Unit,
    pendingShareFlow: StateFlow<IncomingSharePayload?>,
    onConsumePendingShare: () -> Unit,
    pendingProfileUsernameFlow: StateFlow<String?>,
    onConsumePendingProfileUsername: () -> Unit
) {
    val context = LocalContext.current
    val authManager = remember(context) { UChatAuthManager(context.applicationContext) }
    val supabase = remember(authManager) { SupabaseClient(authManager) }

    val session by authManager.session.collectAsStateWithLifecycle()
    val savedAccounts by authManager.savedAccounts.collectAsStateWithLifecycle()
    val initializing by authManager.initializing.collectAsStateWithLifecycle()
    val appLockEnabled by AppLockManager.isEnabled.collectAsStateWithLifecycle()
    val appLockLocked by AppLockManager.isLocked.collectAsStateWithLifecycle()
    val activeLockFlow by AppLockManager.activeFlowMode.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val rootScope = rememberCoroutineScope()
    var sawLoggedOutState by remember { mutableStateOf(false) }
    var showWelcomeOverlay by remember { mutableStateOf(false) }
    var showPostLoginRestoreOverlay by remember { mutableStateOf(false) }
    var welcomeIsNewAccount by remember { mutableStateOf(false) }
    var newlyCreatedUserId by remember { mutableStateOf<String?>(null) }
    var freshlySignedInUserId by remember { mutableStateOf<String?>(null) }
    var showAddAccountOverlay by remember { mutableStateOf(false) }
    var showLaunchSplash by remember { mutableStateOf(true) }

    // Track background/foreground transitions against the configured Auto-Lock timer (1 min default)
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> AppLockManager.onAppBackgrounded(context)
                Lifecycle.Event.ON_START -> {
                    AppLockManager.onAppForegrounded(context)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(initializing, session) {
        if (!initializing) {
            if (session == null) {
                sawLoggedOutState = true
                showWelcomeOverlay = false
                showPostLoginRestoreOverlay = false
                showAddAccountOverlay = false
            } else if (sawLoggedOutState) {
                sawLoggedOutState = false
                if (!showPostLoginRestoreOverlay && !showWelcomeOverlay) {
                    showWelcomeOverlay = true
                }
            }
        }
    }

    val pendingIntentForCall by pendingIntentFlow.collectAsStateWithLifecycle()
    val hasIncomingOrOngoingCallIntent = remember(pendingIntentForCall, UChatAppVisibility.activeCallId) {
        pendingIntentForCall?.hasExtra(NotificationHelper.EXTRA_CALL_ID) == true ||
            pendingIntentForCall?.hasExtra(NotificationHelper.EXTRA_ACCEPT_CALL_ID) == true ||
            pendingIntentForCall?.getBooleanExtra(NotificationHelper.EXTRA_REOPEN_CALL, false) == true ||
            !UChatAppVisibility.activeCallId.isNullOrBlank()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (appLockEnabled && appLockLocked && !hasIncomingOrOngoingCallIntent) {
            UChatTheme {
                AppLockScreen(
                    mode = AppLockMode.UNLOCK,
                    onSuccess = { /* AppLockManager.unlock() already triggered */ }
                )
            }
        } else if (initializing) {
            UChatTheme {
                val initBg = if (LocalUChatColors.current.isDarkTheme) Color.Black else Color.White
                Box(
                    modifier = Modifier.fillMaxSize().background(initBg),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
        val activeSession = session
        if (activeSession == null) {
        UChatTheme(forceLightStatusBars = true) {
            Box(modifier = Modifier.fillMaxSize()) {
                AuthScreen(
                    authManager = authManager,
                    onAuthSuccess = { isNew ->
                        sawLoggedOutState = false
                        welcomeIsNewAccount = isNew
                        val uid = authManager.currentUserId()
                        newlyCreatedUserId = if (isNew) uid else null
                        freshlySignedInUserId = if (!isNew) uid else null
                        if (isNew) {
                            showPostLoginRestoreOverlay = false
                            showWelcomeOverlay = true
                        } else {
                            showWelcomeOverlay = false
                            showPostLoginRestoreOverlay = true
                        }
                    },
                    onAuthModeChanged = { isSignUp ->
                        welcomeIsNewAccount = isSignUp
                    }
                )
            }
        }
        } else if (showPostLoginRestoreOverlay) {
            val postLoginBackupProgress by com.example.data.backup.ChatBackupCoordinator.opProgress.collectAsStateWithLifecycle()
            UChatTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    RestoreFromDriveScreen(
                        userId = activeSession.userId,
                        displayName = activeSession.displayName,
                        onDone = { showPostLoginRestoreOverlay = false },
                        onCancel = { showPostLoginRestoreOverlay = false }
                    )
                    StatusBarUpdateLoadingBar(
                        updateState = AppUpdateState.Idle,
                        backupProgress = postLoginBackupProgress,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        } else {
        Box(modifier = Modifier.fillMaxSize()) {
            key(activeSession.userId) {
                AuthenticatedUChatApp(
                    currentUserId = activeSession.userId,
                    suggestedDisplayName = activeSession.displayName,
                    suggestedUsername = activeSession.username,
                    isNewlyCreatedAccount = newlyCreatedUserId == activeSession.userId,
                    onConsumedNewAccountFlag = {
                        if (newlyCreatedUserId == activeSession.userId) {
                            newlyCreatedUserId = null
                        }
                    },
                    isFreshSignIn = freshlySignedInUserId == activeSession.userId,
                    onConsumedFreshSignInFlag = {
                        if (freshlySignedInUserId == activeSession.userId) {
                            freshlySignedInUserId = null
                        }
                    },
                    supabase = supabase,
                    savedAccounts = savedAccounts,
                    onSwitchAccount = { target ->
                        rootScope.launch {
                            CloudflareRealtimeClient.clearCache()
                            authManager.switchAccount(target)
                        }
                    },
                    onAddAccount = { showAddAccountOverlay = true },
                    onSignOutCurrentAccount = { beforeCleanup ->
                        rootScope.launch {
                            UChatRealtimeService.stop(context)
                            UChatAppVisibility.activeConversationId = null
                            UChatAppVisibility.activeCallId = null
                            CloudflareRealtimeClient.clearCache()
                            supabase.disconnectRealtime()
                            authManager.signOutCurrentAccount(
                                switchToNextIfAvailable = true,
                                beforeSignOut = beforeCleanup
                            )
                        }
                    },
                    onSignOutSpecificAccount = { target, beforeCleanupIfCurrent ->
                        rootScope.launch {
                            if (target.userId == activeSession.userId) {
                                UChatRealtimeService.stop(context)
                                UChatAppVisibility.activeConversationId = null
                                UChatAppVisibility.activeCallId = null
                                CloudflareRealtimeClient.clearCache()
                                supabase.disconnectRealtime()
                            }
                            authManager.signOutSpecificAccount(target, beforeCleanupIfCurrent)
                        }
                    },
                    onSignOutAllAccounts = { beforeCleanup ->
                        rootScope.launch {
                            UChatRealtimeService.stop(context)
                            UChatAppVisibility.activeConversationId = null
                            UChatAppVisibility.activeCallId = null
                            CloudflareRealtimeClient.clearCache()
                            supabase.disconnectRealtime()
                            authManager.signOutAllAccounts(beforeCleanup)
                        }
                    },
                    pendingIntentFlow = pendingIntentFlow,
                    onConsumePendingIntent = onConsumePendingIntent,
                    pendingShareFlow = pendingShareFlow,
                    onConsumePendingShare = onConsumePendingShare,
                    pendingProfileUsernameFlow = pendingProfileUsernameFlow,
                    onConsumePendingProfileUsername = onConsumePendingProfileUsername
                )
            }
            if (showAddAccountOverlay) {
                UChatTheme(forceLightStatusBars = true) {
                    BackHandler { showAddAccountOverlay = false }
                    Box(modifier = Modifier.fillMaxSize()) {
                        AuthScreen(
                            authManager = authManager,
                            onAuthSuccess = { isNew ->
                                sawLoggedOutState = false
                                showAddAccountOverlay = false
                                welcomeIsNewAccount = isNew
                                val uid = authManager.currentUserId()
                                newlyCreatedUserId = if (isNew) uid else null
                                freshlySignedInUserId = if (!isNew) uid else null
                                if (isNew) {
                                    showPostLoginRestoreOverlay = false
                                    showWelcomeOverlay = true
                                } else {
                                    showWelcomeOverlay = false
                                    showPostLoginRestoreOverlay = true
                                }
                            },
                            onAuthModeChanged = { isSignUp ->
                                welcomeIsNewAccount = isSignUp
                            }
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .padding(14.dp)
                                .size(42.dp)
                        ) {
                            IconButton(onClick = { showAddAccountOverlay = false }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel add account",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
            if (showWelcomeOverlay) {
                UChatTheme(forceLightStatusBars = false) {
                    Ps5WelcomeOverlay(
                        displayName = activeSession.displayName,
                        username = activeSession.username,
                        isNewAccount = welcomeIsNewAccount,
                        onFinished = { showWelcomeOverlay = false }
                    )
                }
            }
        }
        }
        }

        // Full-screen Setup / Change PIN / Disable Verify overlay above everything (including bottom nav)
        val lockFlowMode = activeLockFlow
        if (lockFlowMode != null) {
            UChatTheme {
                AppLockScreen(
                    mode = lockFlowMode,
                    onSuccess = { AppLockManager.closeFlow() },
                    onCancel = { AppLockManager.closeFlow() }
                )
            }
        }

        // Universal branded splash screen on cold launch across all Android devices
        if (showLaunchSplash && !hasIncomingOrOngoingCallIntent) {
            UChatSplashOverlay(
                isAppReady = !initializing,
                onFinished = { showLaunchSplash = false }
            )
        }

        // One-time diagnostic dialog shown ONLY if the previous session ended with an uncaught crash
        var pendingCrashReport by remember(context) {
            mutableStateOf(com.example.util.CrashLogger.getPendingCrash(context))
        }
        val crashReportText = pendingCrashReport
        if (crashReportText != null && !showLaunchSplash) {
            UChatTheme {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = {
                        com.example.util.CrashLogger.clearPendingCrash(context)
                        pendingCrashReport = null
                    },
                    title = {
                        Text(
                            text = "Crash Report",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = "UChat closed unexpectedly last time. Copy this report to fix it quickly:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            androidx.compose.foundation.text.selection.SelectionContainer {
                                Text(
                                    text = crashReportText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("UChat Crash Report", crashReportText))
                                com.example.util.CrashLogger.clearPendingCrash(context)
                                pendingCrashReport = null
                            }
                        ) {
                            Text("Copy & Dismiss")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                com.example.util.CrashLogger.clearPendingCrash(context)
                                pendingCrashReport = null
                            }
                        ) {
                            Text("Dismiss")
                        }
                    }
                )
            }
        }
    }
}

private data class NavTabSpec(
    val tab: MainTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val UChatTabs = listOf(
    NavTabSpec(MainTab.CHATS, "Chats", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    NavTabSpec(MainTab.CHANNELS, "Channels", Icons.Filled.Campaign, Icons.Outlined.Campaign),
    NavTabSpec(MainTab.CALLS, "Calls", Icons.Filled.Call, Icons.Outlined.Call),
    NavTabSpec(MainTab.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
private fun AuthenticatedUChatApp(
    currentUserId: String,
    suggestedDisplayName: String,
    suggestedUsername: String,
    isNewlyCreatedAccount: Boolean,
    onConsumedNewAccountFlag: () -> Unit,
    isFreshSignIn: Boolean,
    onConsumedFreshSignInFlag: () -> Unit,
    supabase: SupabaseClient,
    savedAccounts: List<UChatSession>,
    onSwitchAccount: (UChatSession) -> Unit,
    onAddAccount: () -> Unit,
    onSignOutCurrentAccount: (suspend () -> Unit) -> Unit,
    onSignOutSpecificAccount: (UChatSession, suspend () -> Unit) -> Unit,
    onSignOutAllAccounts: (suspend () -> Unit) -> Unit,
    pendingIntentFlow: StateFlow<Intent?>,
    onConsumePendingIntent: () -> Unit,
    pendingShareFlow: StateFlow<IncomingSharePayload?>,
    onConsumePendingShare: () -> Unit,
    pendingProfileUsernameFlow: StateFlow<String?>,
    onConsumePendingProfileUsername: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val localCache = remember(context) { LocalChatCache(context.applicationContext) }
    val localDatabase = remember(context) { UChatDatabase.getInstance(context.applicationContext) }
    val localMediaStore = remember(context, localDatabase, supabase) {
        LocalMediaStore(context.applicationContext, localDatabase, supabase)
    }
    val updateChecker = remember(context, supabase) {
        AppUpdateChecker(context.applicationContext, supabase.httpClient)
    }

    val viewModel: UChatViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                UChatViewModel(
                    currentUserId = currentUserId,
                    profileRepo = ProfileRepository(supabase, localCache),
                    chatRepo = ChatRepository(supabase, localCache, localDatabase, localMediaStore, context.applicationContext),
                    channelRepo = ChannelRepository(supabase, localCache),
                    callRepo = CallRepository(supabase, localCache),
                    linkedDeviceRepo = LinkedDeviceRepository(supabase, localDatabase, context.applicationContext),
                    localCache = localCache,
                    updateChecker = updateChecker,
                    adminRepo = AdminRepository(supabase),
                    storyRepo = com.example.data.repository.StoryRepository(supabase, context.applicationContext)
                )
            }
        }
    )

    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeChannelId by viewModel.activeChannelId.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val chatPrefs by viewModel.chatPrefsState.collectAsStateWithLifecycle()
    val channelsState by viewModel.channelsState.collectAsStateWithLifecycle()
    val followedChannelIds by viewModel.followedChannelIdsState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val backupProgress by com.example.data.backup.ChatBackupCoordinator.opProgress.collectAsStateWithLifecycle()
    val pendingNotificationIntent by pendingIntentFlow.collectAsStateWithLifecycle()
    val pendingSharePayload by pendingShareFlow.collectAsStateWithLifecycle()
    val pendingProfileUsername by pendingProfileUsernameFlow.collectAsStateWithLifecycle()
    val discoverableProfilesState by viewModel.discoverableProfilesState.collectAsStateWithLifecycle()
    val presenceByUid by viewModel.presenceByUidState.collectAsStateWithLifecycle()
    val grantedStorageUri by StorageAccessManager.grantedTreeUri.collectAsStateWithLifecycle()
    val hasAppUpdate = updateState is AppUpdateState.UpdateAvailable ||
        updateState is AppUpdateState.Downloading ||
        updateState is AppUpdateState.ReadyToInstall ||
        updateState is AppUpdateState.NeedsInstallPermission

    // Keep cached auth session & saved-account switcher synced whenever the user renames their profile
    val loadedMyProfile = (myProfileState as? UiState.Success)?.data
    LaunchedEffect(loadedMyProfile?.userId, loadedMyProfile?.displayName, loadedMyProfile?.username) {
        val p = loadedMyProfile ?: return@LaunchedEffect
        if (p.displayName.isNotBlank() || p.username.isNotBlank()) {
            supabase.auth.updateLocalSessionProfile(p.userId, p.username, p.displayName)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var pendingAutoAcceptCallId by remember { mutableStateOf<String?>(null) }
    var sendingIncomingShare by remember { mutableStateOf(false) }
    // 0 = normal app, 1 = piracy-proof 6-digit passcode prompt, 2 = 3-tab Admin Panel
    var adminOverlayStage by remember { mutableStateOf(0) }
    var showProfileQrOverlay by remember { mutableStateOf(false) }
    var showStorageAccessDialog by remember {
        mutableStateOf(
            grantedStorageUri == null && !StorageAccessManager.hasPromptedOnce(context)
        )
    }

    val storageFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        StorageAccessManager.markPromptHandled(context)
        showStorageAccessDialog = false
        if (treeUri != null) {
            StorageAccessManager.saveGrantedTreeUri(context, treeUri)
            viewModel.showStatus("Storage folder access granted")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        UChatRealtimeService.start(context)
    }

    // If an incoming share had ONLY blocked videos/unsupported items, alert the user immediately
    LaunchedEffect(pendingSharePayload?.id) {
        val share = pendingSharePayload ?: return@LaunchedEffect
        if (!share.hasSendableContent) {
            val msg = share.rejectedReasons.firstOrNull() ?: AttachmentPolicy.BLOCKED_VIDEO_MESSAGE
            viewModel.showStatus(msg)
            onConsumePendingShare()
        }
    }

    var inactivityCheckPassed by remember(currentUserId) { mutableStateOf(false) }

    // Enforce 7-day inactivity auto-deletion BEFORE updating online presence, then publish E2EE key & start services
    LaunchedEffect(currentUserId) {
        val deletedForInactivity = viewModel.checkSevenDayInactivityDeletion()
        if (deletedForInactivity) {
            android.widget.Toast.makeText(
                context,
                "Your UChat account was deleted after 7 days of inactivity.",
                android.widget.Toast.LENGTH_LONG
            ).show()
            onSignOutCurrentAccount {
                viewModel.purgeCurrentAccountLocalBackup()
            }
            return@LaunchedEffect
        }
        inactivityCheckPassed = true
        com.example.data.backup.ChatBackupScheduler.syncSchedule(context, currentUserId)
        viewModel.publishMyE2eePublicKey()
        launch {
            val authEvent = supabase.auth.consumePendingAuthEvent(currentUserId)
            when {
                isNewlyCreatedAccount || authEvent?.kind == com.example.data.supabase.AuthEventKind.SIGN_UP -> {
                    ServiceNotificationManager.notifyNewAccountCreated(
                        context = context,
                        supabase = supabase,
                        username = suggestedUsername,
                        userId = currentUserId
                    )
                    onConsumedNewAccountFlag()
                }
                isFreshSignIn || authEvent?.kind == com.example.data.supabase.AuthEventKind.SIGN_IN -> {
                    if (isFreshSignIn) onConsumedFreshSignInFlag()
                    if (authEvent?.serverAlertSent == true) {
                        ServiceNotificationManager.confirmOrSendLoginAlert(
                            context = context,
                            supabase = supabase,
                            userId = currentUserId,
                            preCollectedInfo = authEvent.loginInfo
                        )
                    } else {
                        ServiceNotificationManager.recordLoginAndNotify(
                            context = context,
                            supabase = supabase,
                            isExplicitLogin = true,
                            preCollectedInfo = authEvent?.loginInfo
                        )
                    }
                }
                else -> {
                    ServiceNotificationManager.recordLoginAndNotify(
                        context = context,
                        supabase = supabase,
                        isExplicitLogin = false
                    )
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        UChatRealtimeService.start(context)
        com.example.service.UChatCallWatchdogJobService.scheduleWatchdog(context)
        // Prompt once for battery optimization exemption so incoming calls arrive when app is closed
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val prefs = context.getSharedPreferences("uchat_bg_call_prefs", Context.MODE_PRIVATE)
                val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                if (pm != null &&
                    !pm.isIgnoringBatteryOptimizations(context.packageName) &&
                    !prefs.getBoolean("prompted_battery_opt_v1", false)
                ) {
                    prefs.edit().putBoolean("prompted_battery_opt_v1", true).apply()
                    val optIntent = Intent(
                        android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        android.net.Uri.parse("package:${context.packageName}")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(optIntent)
                }
            }
        }
        viewModel.checkForAppUpdate(silent = true)
    }

    // Handle deep links from incoming message, lockscreen call & ongoing-call notifications
    var reopenCallSignal by remember { mutableLongStateOf(0L) }
    LaunchedEffect(pendingNotificationIntent) {
        val intent = pendingNotificationIntent ?: return@LaunchedEffect
        val convId = intent.getStringExtra(NotificationHelper.EXTRA_CONVERSATION_ID)
        val acceptCallId = intent.getStringExtra(NotificationHelper.EXTRA_ACCEPT_CALL_ID)
        val callId = intent.getStringExtra(NotificationHelper.EXTRA_CALL_ID)
        val reopenCall = intent.getBooleanExtra(NotificationHelper.EXTRA_REOPEN_CALL, false)
        if (!convId.isNullOrBlank()) {
            NotificationHelper.clearConversationNotification(context, convId)
            viewModel.selectTab(MainTab.CHATS)
            viewModel.openConversation(convId)
        }
        if (!acceptCallId.isNullOrBlank()) {
            pendingAutoAcceptCallId = acceptCallId
            reopenCallSignal = System.currentTimeMillis()
            NotificationHelper.cancelCallNotification(context, acceptCallId)
        } else if (!callId.isNullOrBlank() || reopenCall) {
            reopenCallSignal = System.currentTimeMillis()
            if (!callId.isNullOrBlank()) {
                NotificationHelper.cancelCallNotification(context, callId)
            }
        }
        onConsumePendingIntent()
    }

    // Handle shared UChat profile links (https://uchatsocial.pages.dev/u/<username> or uchat://u/<username>)
    // Waits until loadedMyProfile is ready so even a brand-new user who signs up after tapping the link
    // immediately opens the chat with the person whose profile link they clicked.
    LaunchedEffect(pendingProfileUsername, loadedMyProfile?.userId) {
        val targetUsername = pendingProfileUsername ?: return@LaunchedEffect
        if (loadedMyProfile == null) return@LaunchedEffect
        viewModel.openDirectChatByUsername(targetUsername)
        onConsumePendingProfileUsername()
    }

    fun performSignOut(markOffline: Boolean) {
        onSignOutCurrentAccount {
            if (markOffline) {
                viewModel.markOfflineBeforeSignOut()
            } else {
                viewModel.clearUserLocalCache()
            }
        }
    }

    fun performSignOutSpecific(target: UChatSession) {
        onSignOutSpecificAccount(target) {
            viewModel.markOfflineBeforeSignOut()
        }
        if (target.userId != currentUserId) {
            localCache.clearUserCache(target.userId)
            viewModel.showStatus("Logged out @${target.username}")
        }
    }

    fun performSignOutAll() {
        val allIds = savedAccounts.map { it.userId }.toSet() + currentUserId
        allIds.forEach { uid -> localCache.clearUserCache(uid) }
        onSignOutAllAccounts {
            viewModel.markOfflineBeforeSignOut()
        }
    }

    // Keep visibility and Supabase presence synced with lifecycle
    DisposableEffect(lifecycleOwner, currentUserId, inactivityCheckPassed) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    UChatAppVisibility.isForeground = true
                    if (inactivityCheckPassed) {
                        viewModel.setPresenceOnline(true)
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.resumePendingInstallIfPermitted()
                    viewModel.sweepDueVideoDeletionsNow()
                }
                Lifecycle.Event.ON_STOP -> {
                    UChatAppVisibility.isForeground = false
                    if (inactivityCheckPassed) {
                        viewModel.setPresenceOnline(false)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            UChatAppVisibility.isForeground = false
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(activeConversationId) {
        UChatAppVisibility.activeConversationId = activeConversationId
        activeConversationId?.let { NotificationHelper.clearConversationNotification(context, it) }
    }

    // Periodic foreground heartbeat so stale sessions flip to offline automatically
    LaunchedEffect(lifecycleOwner, currentUserId, inactivityCheckPassed) {
        if (!inactivityCheckPassed) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.setPresenceOnline(true)
                delay(75_000L)
            }
        }
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatus()
        }
    }

    // Real-time incoming call notification trigger, active call pinning, busy auto-reply & ongoing-call notification
    val allCalls = (callsState as? UiState.Success)?.data ?: emptyList()
    val activeCalls = remember(allCalls) { allCalls.filter { it.activeCall() && !it.isStaleRinging() } }
    var pinnedActiveCallId by remember { mutableStateOf<String?>(null) }
    var busyOverlayCall by remember { mutableStateOf<CallRecord?>(null) }
    var lastTrackedOutgoingCallId by remember { mutableStateOf<String?>(null) }
    val autoBusyRepliedIds = remember { mutableSetOf<String>() }
    val shownBusyOverlayIds = remember { mutableSetOf<String>() }

    // Keep the user's primary active call pinned so a newer incoming call can NEVER hijack an ongoing call
    val activeCall = remember(activeCalls, pinnedActiveCallId) {
        val pinned = pinnedActiveCallId?.let { id -> activeCalls.firstOrNull { it.id == id } }
        pinned
            ?: activeCalls.firstOrNull { it.status == "connected" || it.status == "connecting" }
            ?: activeCalls.lastOrNull()
    }

    LaunchedEffect(activeCall?.id) {
        pinnedActiveCallId = activeCall?.id
        if (activeCall != null) {
            busyOverlayCall = null
            if (activeCall.outgoing(currentUserId)) {
                lastTrackedOutgoingCallId = activeCall.id
            }
        }
    }

    // Automatically reply BUSY to any secondary incoming call while already in a call
    LaunchedEffect(activeCall?.id, activeCalls) {
        val primary = activeCall ?: return@LaunchedEffect
        activeCalls
            .filter { other ->
                other.id != primary.id &&
                    !other.outgoing(currentUserId) &&
                    other.status == "ringing" &&
                    other.id !in autoBusyRepliedIds
            }
            .forEach { secondary ->
                autoBusyRepliedIds.add(secondary.id)
                NotificationHelper.cancelCallNotification(context, secondary.id)
                viewModel.markCallBusy(secondary.id)
            }
    }

    // Detect when our outgoing call receives a BUSY response from a peer who is on another call
    LaunchedEffect(allCalls, activeCall?.id, lastTrackedOutgoingCallId) {
        val trackedId = lastTrackedOutgoingCallId
        if (activeCall == null) {
            val trackedFinished = trackedId?.let { id -> allCalls.firstOrNull { it.id == id } }
            val recentInstantBusy = if (trackedFinished == null) {
                val nowMs = System.currentTimeMillis()
                allCalls.firstOrNull { c ->
                    c.outgoing(currentUserId) &&
                        c.isBusySignal() &&
                        c.id !in shownBusyOverlayIds &&
                        ((c.createdAt?.epochMillis?.let { nowMs - it in 0L..12_000L }) == true)
                }
            } else {
                null
            }
            val busyTarget = when {
                trackedFinished != null && trackedFinished.isBusySignal() && trackedFinished.id !in shownBusyOverlayIds -> trackedFinished
                recentInstantBusy != null -> recentInstantBusy
                else -> null
            }
            if (busyTarget != null) {
                shownBusyOverlayIds.add(busyTarget.id)
                busyOverlayCall = busyTarget
                lastTrackedOutgoingCallId = null
            } else if (trackedFinished != null && !trackedFinished.activeCall()) {
                lastTrackedOutgoingCallId = null
            }
        }
    }

    // Safety cap on pendingAutoAcceptCallId when resuming from a notification if the call already ended
    LaunchedEffect(pendingAutoAcceptCallId, activeCall?.id) {
        if (pendingAutoAcceptCallId != null && activeCall == null) {
            delay(4_000L)
            pendingAutoAcceptCallId = null
        }
    }

    val displayedCall = activeCall ?: busyOverlayCall
    val isDisplayedCallPeerBusy = activeCall == null && busyOverlayCall != null

    var lastNotifiedCallId by remember { mutableStateOf<String?>(null) }
    var isCallMinimized by remember(activeCall?.id) { mutableStateOf(false) }
    val ongoingCallElapsedSecFlow = remember(activeCall?.id) { MutableStateFlow(0L) }
    var ongoingCallConnected by remember(activeCall?.id) { mutableStateOf(false) }
    var ongoingCallIncomingRinging by remember(activeCall?.id) { mutableStateOf(false) }
    var ongoingCallConnectedAtMs by remember(activeCall?.id) { mutableLongStateOf(0L) }
    var ongoingCallMuted by remember(activeCall?.id) { mutableStateOf(false) }
    var ongoingCallSpeakerOn by remember(activeCall?.id) { mutableStateOf(activeCall?.callType.equals("video", ignoreCase = true)) }
    var ongoingMuteToggleSignal by remember(activeCall?.id) { mutableLongStateOf(0L) }
    var ongoingSpeakerToggleSignal by remember(activeCall?.id) { mutableLongStateOf(0L) }

    LaunchedEffect(reopenCallSignal) {
        if (reopenCallSignal > 0L) {
            isCallMinimized = false
        }
    }

    LaunchedEffect(activeCall?.id, ongoingCallConnected) {
        if (activeCall != null && ongoingCallConnected && ongoingCallConnectedAtMs == 0L) {
            ongoingCallConnectedAtMs = System.currentTimeMillis() - (ongoingCallElapsedSecFlow.value * 1000L)
        }
    }

    val allProfilesForCall = (discoverableProfilesState as? UiState.Success)?.data ?: emptyList()
    val liveCallProfiles = remember(allProfilesForCall, presenceByUid) {
        buildMap {
            allProfilesForCall.forEach { put(it.userId, it) }
            putAll(presenceByUid)
        }
    }
    val liveCallPeerName = displayedCall?.peerName(currentUserId, liveCallProfiles).orEmpty()
    val liveCallPeerProfile = displayedCall?.let { liveCallProfiles[it.peerUid(currentUserId)] }
    val liveCallPeerAvatar = liveCallPeerProfile?.takeIf { it.showProfilePhoto }?.avatarBase64

    LaunchedEffect(activeCall?.id, activeCall?.status, ongoingCallConnected, ongoingCallConnectedAtMs, ongoingCallIncomingRinging, liveCallPeerName) {
        UChatAppVisibility.activeCallId = activeCall?.id
        if (activeCall == null) {
            lastNotifiedCallId?.let { NotificationHelper.cancelCallNotification(context, it) }
            NotificationHelper.cancelOngoingCallNotification(context)
            lastNotifiedCallId = null
        } else {
            if (activeCall.status != "ringing") {
                NotificationHelper.cancelCallNotification(context, activeCall.id)
                if (pendingAutoAcceptCallId == activeCall.id) {
                    pendingAutoAcceptCallId = null
                }
            } else if (!activeCall.outgoing(currentUserId) &&
                settings.callNotif &&
                lastNotifiedCallId != activeCall.id &&
                !UChatAppVisibility.isForeground
            ) {
                lastNotifiedCallId = activeCall.id
                NotificationHelper.notifyIncomingCall(
                    context = context,
                    callId = activeCall.id,
                    callerName = activeCall.callerName,
                    callerUsername = activeCall.callerUsername,
                    callType = activeCall.callType,
                    soundEnabled = settings.soundEnabled
                )
            }

            // Show live WhatsApp-style green ongoing call banner/chip whenever a call is active/outgoing
            val isStillIncomingRinging = activeCall.status == "ringing" &&
                !activeCall.outgoing(currentUserId) &&
                ongoingCallIncomingRinging
            if (!isStillIncomingRinging) {
                NotificationHelper.showOngoingCallNotification(
                    context = context,
                    callId = activeCall.id,
                    peerName = liveCallPeerName.ifBlank { activeCall.peerName(currentUserId) },
                    callType = activeCall.callType,
                    isConnected = ongoingCallConnected || activeCall.status == "connected",
                    connectedSinceMs = ongoingCallConnectedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                )
            }
        }
    }

    UChatTheme(
        accentHex = settings.accentHex,
        fontScale = settings.fontScale.toFloat()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        when (val pState = myProfileState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = "Connection issue",
                        body = pState.message,
                        action = {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(
                                    onClick = { viewModel.retryProfileSync() },
                                    modifier = Modifier.testTag("profile_error_retry_button")
                                ) {
                                    Text("Retry")
                                }
                                OutlinedButton(
                                    onClick = { performSignOut(markOffline = false) },
                                    modifier = Modifier.testTag("profile_error_sign_out_button")
                                ) {
                                    Text("Sign Out")
                                }
                            }
                        }
                    )
                }
            }
            is UiState.Success -> {
                if (pState.data == null) {
                    ProfileSetupScreen(
                        viewModel = viewModel,
                        suggestedDisplayName = suggestedDisplayName,
                        suggestedUsername = suggestedUsername,
                        onSignOut = { performSignOut(markOffline = false) }
                    )
                } else {
                    val conversations = (conversationsState as? UiState.Success)?.data ?: emptyList()
                    val activeConversation = conversations.firstOrNull { it.id == activeConversationId }
                    val channels = (channelsState as? UiState.Success)?.data ?: emptyList()
                    val activeChannel = channels.firstOrNull { it.id == activeChannelId }
                    val totalUnreadCount = remember(conversations, chatPrefs, activeConversationId) {
                        conversations.sumOf { conv ->
                            if (conv.id == activeConversationId) {
                                0L
                            } else {
                                val pref = chatPrefs[conv.id]
                                if (pref?.archived == true || pref?.hidden == true) 0L else (pref?.unreadCount ?: 0L)
                            }
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        val isExpanded = maxWidth >= 700.dp

                        val appStrings = LocalAppStrings.current
                        val isDark = LocalUChatColors.current.isDarkTheme
                        val hostView = LocalView.current
                        val activeLockFlowOverlay by AppLockManager.activeFlowMode.collectAsStateWithLifecycle()
                        val christmasHeaderEnabled by SeasonalUiManager.christmasHeaderEnabled.collectAsStateWithLifecycle()
                        val isChristmasHeaderVisible = christmasHeaderEnabled &&
                            selectedTab == MainTab.CHATS &&
                            activeChannel == null &&
                            (isExpanded || activeConversation == null)
                        val showMinimizedGreenBar = activeCall != null && isCallMinimized
                        val isAlwaysDarkOverlay = adminOverlayStage == 1 ||
                            (displayedCall != null && !isCallMinimized) ||
                            (pendingAutoAcceptCallId != null && activeCall == null) ||
                            showMinimizedGreenBar ||
                            activeLockFlowOverlay != null ||
                            showProfileQrOverlay
                        SideEffect {
                            val window = (hostView.context as? Activity)?.window
                            if (window != null) {
                                val controller = WindowCompat.getInsetsController(window, hostView)
                                val useDarkNavIcons = if (isAlwaysDarkOverlay) false else !isDark
                                val useDarkStatusIcons = if (isAlwaysDarkOverlay || isChristmasHeaderVisible) false else !isDark
                                controller.isAppearanceLightStatusBars = useDarkStatusIcons
                                controller.isAppearanceLightNavigationBars = useDarkNavIcons
                            }
                        }
                        fun localizedTabLabel(tab: MainTab): String = when (tab) {
                            MainTab.CHATS -> appStrings.tabChats
                            MainTab.CHANNELS -> appStrings.tabChannels
                            MainTab.CALLS -> appStrings.tabCalls
                            MainTab.SETTINGS -> appStrings.tabSettings
                        }

                        val telegramEase = remember { CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f) }
                        Column(modifier = Modifier.fillMaxSize()) {
                            // WhatsApp-style green top call timer bar when the user presses Back on a running call
                            AnimatedVisibility(
                                visible = showMinimizedGreenBar,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                val runningCall = activeCall
                                if (runningCall != null) {
                                    MinimizedCallGreenTopBar(
                                        peerName = liveCallPeerName.ifBlank { runningCall.peerName(currentUserId) },
                                        isVideo = runningCall.callType.equals("video", ignoreCase = true),
                                        isConnected = ongoingCallConnected || runningCall.status == "connected",
                                        isMuted = ongoingCallMuted,
                                        isSpeakerOn = ongoingCallSpeakerOn,
                                        elapsedSecFlow = ongoingCallElapsedSecFlow,
                                        onToggleMute = { ongoingMuteToggleSignal += 1L },
                                        onToggleSpeaker = { ongoingSpeakerToggleSignal += 1L },
                                        onReturnToCall = { isCallMinimized = false },
                                        onEndCall = {
                                            NotificationHelper.cancelCallNotification(context, runningCall.id)
                                            NotificationHelper.cancelOngoingCallNotification(context)
                                            val terminal = if (runningCall.status == "ringing") "cancelled" else "ended"
                                            viewModel.finishCall(runningCall.id, terminal, ongoingCallElapsedSecFlow.value)
                                        }
                                    )
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        var lastActiveConversation by remember { mutableStateOf(activeConversation) }
                        var lastActiveChannel by remember { mutableStateOf(activeChannel) }
                        if (activeConversation != null) lastActiveConversation = activeConversation
                        if (activeChannel != null) lastActiveChannel = activeChannel
                        val compactRouteKey = when {
                            isExpanded -> "expanded"
                            activeConversation != null -> "chat:${activeConversation.id}"
                            activeChannel != null -> "channel:${activeChannel.id}"
                            else -> "home"
                        }
                        AnimatedContent(
                            targetState = compactRouteKey,
                            transitionSpec = {
                                val enteringDetail = targetState.startsWith("chat:") || targetState.startsWith("channel:")
                                val leavingDetail = initialState.startsWith("chat:") || initialState.startsWith("channel:")
                                when {
                                    enteringDetail && !leavingDetail -> {
                                        (slideInHorizontally(tween(240, easing = telegramEase)) { fullWidth -> (fullWidth * 0.28f).toInt() } +
                                            fadeIn(tween(180, easing = telegramEase))) togetherWith
                                            (slideOutHorizontally(tween(240, easing = telegramEase)) { fullWidth -> -(fullWidth * 0.14f).toInt() } +
                                                fadeOut(tween(180, easing = telegramEase)))
                                    }
                                    leavingDetail && !enteringDetail -> {
                                        (slideInHorizontally(tween(220, easing = telegramEase)) { fullWidth -> -(fullWidth * 0.14f).toInt() } +
                                            fadeIn(tween(180, easing = telegramEase))) togetherWith
                                            (slideOutHorizontally(tween(220, easing = telegramEase)) { fullWidth -> (fullWidth * 0.30f).toInt() } +
                                                fadeOut(tween(160, easing = telegramEase)))
                                    }
                                    else -> {
                                        fadeIn(tween(180, easing = telegramEase)) togetherWith
                                            fadeOut(tween(140, easing = telegramEase))
                                    }
                                }
                            },
                            label = "uchat_main_route_transition"
                        ) { routeKey ->
                        val renderedConv = if (routeKey.startsWith("chat:")) {
                            val id = routeKey.removePrefix("chat:")
                            conversations.firstOrNull { it.id == id } ?: lastActiveConversation?.takeIf { it.id == id }
                        } else null
                        val renderedChan = if (routeKey.startsWith("channel:")) {
                            val id = routeKey.removePrefix("channel:")
                            channels.firstOrNull { it.id == id } ?: lastActiveChannel?.takeIf { it.id == id }
                        } else null
                        if (renderedConv != null) {
                            // Full-screen Chat Detail on compact mobile with Telegram slide transition
                            ChatDetailScreen(
                                conversation = renderedConv,
                                viewModel = viewModel,
                                showBackButton = true,
                                onBack = { viewModel.openConversation(null) }
                            )
                        } else if (renderedChan != null) {
                            // Full-screen Channel Detail on compact mobile with Telegram slide transition
                            ChannelDetailScreen(
                                channel = renderedChan,
                                following = renderedChan.id in followedChannelIds,
                                viewModel = viewModel,
                                showBackButton = true,
                                onBack = { viewModel.openChannel(null) }
                            )
                        } else if (isExpanded) {
                            // Tablet / Foldable Expanded Adaptive Layout: NavigationRail + List-Detail
                            Scaffold(
                                containerColor = MaterialTheme.colorScheme.background,
                                snackbarHost = {
                                    SnackbarHost(
                                        hostState = snackbarHostState,
                                        modifier = Modifier.navigationBarsPadding()
                                    )
                                },
                                contentWindowInsets = WindowInsets(0, 0, 0, 0)
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                        .consumeWindowInsets(innerPadding)
                                ) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        NavigationRail(
                                            containerColor = if (isDark) Color(0xFF0E121A).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.88f),
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .statusBarsPadding()
                                                .navigationBarsPadding()
                                        ) {
                                            UChatTabs.forEach { spec ->
                                                val selected = selectedTab == spec.tab
                                                val tabLabel = localizedTabLabel(spec.tab)
                                                NavigationRailItem(
                                                    selected = selected,
                                                    onClick = { viewModel.selectTab(spec.tab) },
                                                    icon = {
                                                        val showDot = spec.tab == MainTab.SETTINGS && hasAppUpdate
                                                        val showUnread = spec.tab == MainTab.CHATS && totalUnreadCount > 0L
                                                        BadgedBox(
                                                            badge = {
                                                                if (showUnread) {
                                                                    Badge(
                                                                        containerColor = Color(0xFF25D366),
                                                                        contentColor = Color(0xFF03150A)
                                                                    ) {
                                                                        Text(
                                                                            text = if (totalUnreadCount > 99L) "99+" else totalUnreadCount.toString(),
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            fontWeight = FontWeight.Bold
                                                                        )
                                                                    }
                                                                } else if (showDot) {
                                                                    Badge(
                                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                                        modifier = Modifier.size(8.dp)
                                                                    )
                                                                }
                                                            }
                                                        ) {
                                                            Icon(
                                                                imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                                                contentDescription = tabLabel
                                                            )
                                                        }
                                                    },
                                                    label = { Text(tabLabel) },
                                                    colors = NavigationRailItemDefaults.colors(
                                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                    ),
                                                    modifier = Modifier.testTag("nav_rail_${spec.tab.name.lowercase()}")
                                                )
                                            }
                                        }
                                        VerticalDivider(color = LocalUChatColors.current.divider)
                                        Box(modifier = Modifier.weight(0.42f).fillMaxHeight()) {
                                            TabMasterContent(
                                                selectedTab = selectedTab,
                                                viewModel = viewModel,
                                                onSignOut = { performSignOut(markOffline = true) },
                                                onSignOutAccount = { performSignOutSpecific(it) },
                                                onSignOutAllAccounts = { performSignOutAll() },
                                                onOpenAdminPanel = { adminOverlayStage = 1 },
                                                onOpenProfileQr = { showProfileQrOverlay = true },
                                                savedAccounts = savedAccounts,
                                                onSwitchAccount = onSwitchAccount,
                                                onAddAccount = onAddAccount
                                            )
                                        }
                                        VerticalDivider(color = LocalUChatColors.current.divider)
                                        Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                                            when {
                                                selectedTab == MainTab.CHATS && activeConversation != null -> {
                                                    ChatDetailScreen(
                                                        conversation = activeConversation,
                                                        viewModel = viewModel,
                                                        showBackButton = false,
                                                        onBack = { viewModel.openConversation(null) }
                                                    )
                                                }
                                                selectedTab == MainTab.CHANNELS && activeChannel != null -> {
                                                    ChannelDetailScreen(
                                                        channel = activeChannel,
                                                        following = activeChannel.id in followedChannelIds,
                                                        viewModel = viewModel,
                                                        showBackButton = false,
                                                        onBack = { viewModel.openChannel(null) }
                                                    )
                                                }
                                                else -> {
                                                    EmptyStateCard(
                                                        icon = Icons.AutoMirrored.Filled.Chat,
                                                        title = "UChat Workspace",
                                                        body = "Select a conversation or channel on the left to start messaging in real time."
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (selectedTab != MainTab.SETTINGS && !isChristmasHeaderVisible) {
                                        StatusBarBlurOverlay(modifier = Modifier.align(Alignment.TopCenter))
                                    }
                                }
                            }
                        } else {
                            // Standard Mobile Layout: Ultra-responsive Swipeable Tabs + Fixed Pure Black Bottom Nav
                            val pagerState = rememberPagerState(
                                initialPage = selectedTab.ordinal,
                                pageCount = { UChatTabs.size }
                            )

                            LaunchedEffect(pagerState.settledPage) {
                                val targetTab = UChatTabs.getOrNull(pagerState.settledPage)?.tab
                                if (targetTab != null && targetTab != selectedTab) {
                                    viewModel.selectTab(targetTab)
                                }
                            }

                            LaunchedEffect(selectedTab) {
                                val targetIndex = selectedTab.ordinal
                                if (!pagerState.isScrollInProgress && pagerState.currentPage != targetIndex) {
                                    if (abs(targetIndex - pagerState.currentPage) > 1) {
                                        pagerState.scrollToPage(targetIndex)
                                    } else {
                                        pagerState.animateScrollToPage(
                                            page = targetIndex,
                                            animationSpec = tween(durationMillis = 230, easing = telegramEase)
                                        )
                                    }
                                }
                            }

                            Scaffold(
                                containerColor = MaterialTheme.colorScheme.background,
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                bottomBar = {
                                    NavigationBar(
                                        containerColor = if (isDark) Color(0xFF0E121B).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.92f),
                                        tonalElevation = 0.dp,
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        UChatTabs.forEachIndexed { index, spec ->
                                            val selected = selectedTab == spec.tab
                                            val tabLabel = localizedTabLabel(spec.tab)
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = {
                                                    val current = pagerState.currentPage
                                                    viewModel.selectTab(spec.tab)
                                                    if (current != index) {
                                                        scope.launch {
                                                            if (abs(index - current) > 1) {
                                                                // Instant jump prevents flashing intermediate tabs (e.g. Calls) when going Home -> Settings
                                                                pagerState.scrollToPage(index)
                                                            } else {
                                                                pagerState.animateScrollToPage(
                                                                    page = index,
                                                                    animationSpec = tween(durationMillis = 230, easing = telegramEase)
                                                                )
                                                            }
                                                        }
                                                    }
                                                },
                                                icon = {
                                                    val showDot = spec.tab == MainTab.SETTINGS && hasAppUpdate
                                                    val showUnread = spec.tab == MainTab.CHATS && totalUnreadCount > 0L
                                                    BadgedBox(
                                                        badge = {
                                                            if (showUnread) {
                                                                Badge(
                                                                    containerColor = Color(0xFF25D366),
                                                                    contentColor = Color(0xFF03150A)
                                                                ) {
                                                                    Text(
                                                                        text = if (totalUnreadCount > 99L) "99+" else totalUnreadCount.toString(),
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        fontWeight = FontWeight.Bold
                                                                    )
                                                                }
                                                            } else if (showDot) {
                                                                Badge(
                                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.size(8.dp)
                                                                )
                                                            }
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                                            contentDescription = tabLabel
                                                        )
                                                    }
                                                },
                                                label = { Text(tabLabel, style = MaterialTheme.typography.labelSmall) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                modifier = Modifier.testTag("bottom_nav_${spec.tab.name.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                        .consumeWindowInsets(innerPadding)
                                ) {
                                    HorizontalPager(
                                        state = pagerState,
                                        beyondViewportPageCount = 1,
                                        flingBehavior = PagerDefaults.flingBehavior(
                                            state = pagerState,
                                            snapPositionalThreshold = 0.22f
                                        ),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("main_tabs_pager")
                                    ) { page ->
                                        TabPageContent(
                                            tab = UChatTabs[page].tab,
                                            viewModel = viewModel,
                                            onSignOut = { performSignOut(markOffline = true) },
                                            onSignOutAccount = { performSignOutSpecific(it) },
                                            onSignOutAllAccounts = { performSignOutAll() },
                                            onOpenAdminPanel = { adminOverlayStage = 1 },
                                            onOpenProfileQr = { showProfileQrOverlay = true },
                                            savedAccounts = savedAccounts,
                                            onSwitchAccount = onSwitchAccount,
                                            onAddAccount = onAddAccount
                                        )
                                    }
                                    if (!showMinimizedGreenBar &&
                                        pagerState.currentPage != MainTab.SETTINGS.ordinal &&
                                        selectedTab != MainTab.SETTINGS &&
                                        !(christmasHeaderEnabled && pagerState.currentPage == MainTab.CHATS.ordinal && selectedTab == MainTab.CHATS)
                                    ) {
                                        StatusBarBlurOverlay(modifier = Modifier.align(Alignment.TopCenter))
                                    }
                                }
                            }
                        }
                        } // end AnimatedContent
                            } // end Box(weight(1f))
                        } // end Column

                        // Piracy-Proof Admin Passcode Screen (FLAG_SECURE + Numeric Pad Only)
                        AnimatedVisibility(
                            visible = adminOverlayStage == 1,
                            enter = fadeIn(tween(180)) + scaleIn(tween(220, easing = telegramEase), initialScale = 0.96f),
                            exit = fadeOut(tween(150))
                        ) {
                            Box(modifier = Modifier.fillMaxSize().blockBackgroundTouches()) {
                                AdminPasscodeScreen(
                                    onVerifyPasscode = { pin, callback ->
                                        viewModel.verifyAdminPasscode(pin, callback)
                                    },
                                    onUnlocked = {
                                        adminOverlayStage = 2
                                    },
                                    onCancel = {
                                        adminOverlayStage = 0
                                    }
                                )
                            }
                        }

                        // 3-Tab UChat Admin Panel (Dashboard, Service Channels, All Members)
                        AnimatedVisibility(
                            visible = adminOverlayStage == 2,
                            enter = slideInHorizontally(tween(240, easing = telegramEase)) { (it * 0.25f).toInt() } + fadeIn(tween(180)),
                            exit = slideOutHorizontally(tween(200, easing = telegramEase)) { (it * 0.25f).toInt() } + fadeOut(tween(160))
                        ) {
                            Box(modifier = Modifier.fillMaxSize().blockBackgroundTouches()) {
                                AdminPanelScreen(
                                    viewModel = viewModel,
                                    snackbarHostState = snackbarHostState,
                                    onOpenChannelInApp = { channelId ->
                                        adminOverlayStage = 0
                                        viewModel.selectTab(MainTab.CHANNELS)
                                        viewModel.openChannel(channelId)
                                    },
                                    onExitAdmin = {
                                        adminOverlayStage = 0
                                    }
                                )
                            }
                        }

                        // Full-Screen Telegram-Style Profile QR Code Studio + In-App QR Scanner
                        AnimatedVisibility(
                            visible = showProfileQrOverlay,
                            enter = fadeIn(tween(180)) + scaleIn(tween(220, easing = telegramEase), initialScale = 0.95f),
                            exit = fadeOut(tween(160))
                        ) {
                            val qrProfile = pState.data
                            Box(modifier = Modifier.fillMaxSize().blockBackgroundTouches()) {
                                ProfileQrCodeScreen(
                                    username = qrProfile.username.ifBlank { suggestedUsername },
                                    displayName = qrProfile.displayName.ifBlank { suggestedDisplayName },
                                    onClose = { showProfileQrOverlay = false },
                                    onScannedUsername = { scannedHandle ->
                                        showProfileQrOverlay = false
                                        viewModel.openDirectChatByUsername(scannedHandle)
                                    },
                                    onShowMessage = { msg -> viewModel.showStatus(msg) }
                                )
                            }
                        }

                        // Direct Share Sheet Receiver Overlay (Send PDFs, images, text, MP3/FLAC/WAV, ZIP, PPT, DOC to anyone)
                        val activeShare = pendingSharePayload
                        if (activeShare != null && activeShare.hasSendableContent) {
                            val allProfiles = (discoverableProfilesState as? UiState.Success)?.data ?: emptyList()
                            Box(modifier = Modifier.fillMaxSize().blockBackgroundTouches()) {
                                ShareTargetPickerScreen(
                                    payload = activeShare,
                                    myUid = currentUserId,
                                    conversations = conversations,
                                    allProfiles = allProfiles,
                                    sending = sendingIncomingShare,
                                    onDismiss = {
                                        if (!sendingIncomingShare) onConsumePendingShare()
                                    },
                                    onSendToTargets = { targetConvs, targetUsers, caption ->
                                        sendingIncomingShare = true
                                        viewModel.sendIncomingShare(
                                            context = context,
                                            payload = activeShare,
                                            selectedConversations = targetConvs,
                                            selectedUsers = targetUsers,
                                            captionOrText = caption,
                                            onComplete = {
                                                sendingIncomingShare = false
                                                onConsumePendingShare()
                                            }
                                        )
                                    }
                                )
                            }
                        }

                        // Play-compliant Storage Access prompt (Android Storage Access Framework folder grant)
                        if (showStorageAccessDialog && activeShare == null) {
                            AlertDialog(
                                onDismissRequest = {
                                    StorageAccessManager.markPromptHandled(context)
                                    showStorageAccessDialog = false
                                },
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Filled.FolderOpen,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                title = { Text("Allow Storage Access") },
                                text = {
                                    Text(
                                        text = "Choose a device folder so UChat can save and manage your received PDFs, images, audio (MP3, FLAC, WAV), ZIP, PPT, and DOC files locally on your device.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            showStorageAccessDialog = false
                                            storageFolderLauncher.launch(null)
                                        },
                                        modifier = Modifier.testTag("storage_access_allow_button")
                                    ) {
                                        Text("Allow Storage")
                                    }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = {
                                            StorageAccessManager.markPromptHandled(context)
                                            showStorageAccessDialog = false
                                        },
                                        modifier = Modifier.testTag("storage_access_later_button")
                                    ) {
                                        Text("Not Now")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Real-time Incoming / Outgoing / Connected / Busy WebRTC Call Overlay (renders immediately even on cold start!)
        if (displayedCall != null) {
            val candidatesFlow = remember(displayedCall.id) {
                viewModel.observeCallCandidates(displayedCall.id)
            }
            ActiveCallOverlay(
                call = displayedCall,
                myUid = currentUserId,
                peerDisplayName = liveCallPeerName,
                peerAvatarBase64 = liveCallPeerAvatar,
                peerE2eePublicKey = liveCallPeerProfile?.e2eePublicKey,
                customRingtoneUri = settings.ringtoneUri,
                soundEnabled = settings.soundEnabled,
                candidatesFlow = candidatesFlow,
                loadRealtimeIceBundle = { viewModel.loadRealtimeIceBundle() },
                autoAcceptIncoming = !isDisplayedCallPeerBusy && pendingAutoAcceptCallId == displayedCall.id,
                isPeerBusy = isDisplayedCallPeerBusy,
                onDismissBusy = { busyOverlayCall = null },
                minimized = !isDisplayedCallPeerBusy && isCallMinimized,
                onMinimize = { isCallMinimized = true },
                externalMuteToggleSignal = ongoingMuteToggleSignal,
                externalSpeakerToggleSignal = ongoingSpeakerToggleSignal,
                onAudioStateSnapshot = { muted, spkOn ->
                    if (ongoingCallMuted != muted) ongoingCallMuted = muted
                    if (ongoingCallSpeakerOn != spkOn) ongoingCallSpeakerOn = spkOn
                },
                onCallStatusSnapshot = { sec, connected, incomingRinging ->
                    ongoingCallElapsedSecFlow.value = sec
                    if (ongoingCallConnected != connected) ongoingCallConnected = connected
                    if (ongoingCallIncomingRinging != incomingRinging) ongoingCallIncomingRinging = incomingRinging
                },
                onPublishOffer = { offerSdp ->
                    viewModel.publishSdpOffer(displayedCall, offerSdp)
                },
                onAcceptWithAnswer = { answerSdp ->
                    NotificationHelper.cancelCallNotification(context, displayedCall.id)
                    viewModel.acceptCall(displayedCall, answerSdp)
                },
                onMarkConnected = {
                    NotificationHelper.cancelCallNotification(context, displayedCall.id)
                    viewModel.markCallConnected(displayedCall.id)
                },
                onSendIceCandidate = { sdp, sdpMid, sdpMLineIndex ->
                    viewModel.sendIceCandidate(displayedCall, sdp, sdpMid, sdpMLineIndex)
                },
                onReject = {
                    NotificationHelper.cancelCallNotification(context, displayedCall.id)
                    NotificationHelper.cancelOngoingCallNotification(context)
                    viewModel.finishCall(displayedCall.id, "rejected", 0L)
                },
                onRingTimeout = {
                    NotificationHelper.cancelCallNotification(context, displayedCall.id)
                    NotificationHelper.cancelOngoingCallNotification(context)
                    viewModel.timeoutUnansweredCall(
                        callId = displayedCall.id,
                        isOutgoing = displayedCall.outgoing(currentUserId)
                    )
                },
                onEnd = { dur ->
                    NotificationHelper.cancelCallNotification(context, displayedCall.id)
                    NotificationHelper.cancelOngoingCallNotification(context)
                    val terminal = if (displayedCall.status == "ringing") "cancelled" else "ended"
                    viewModel.finishCall(displayedCall.id, terminal, dur)
                }
            )
        } else if (pendingAutoAcceptCallId != null) {
            // Opaque connecting veil when answering from a notification while call state hydrates (prevents Chat UI flash)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0D14))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false).consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                        }
                    }
                    .testTag("call_connecting_veil")
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Connecting call...",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.90f),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Thin glowing status-bar top progress line while app update or Google Drive backup/restore is active
        StatusBarUpdateLoadingBar(
            updateState = updateState,
            backupProgress = backupProgress,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Global UChat In-App Browser (opens all HTTP/HTTPS links inside UChat; emails go to mail apps)
        val activeBrowserUrl by com.example.ui.components.UChatBrowserController.activeUrl.collectAsStateWithLifecycle()
        activeBrowserUrl?.let { browserUrl ->
            com.example.ui.components.UChatInAppBrowserDialog(
                initialUrl = browserUrl,
                onDismiss = { com.example.ui.components.UChatBrowserController.close() }
            )
        }

        // Global Full-Screen Image / GIF / Profile Picture Viewer painted inside the Activity root window
        // so pure black spans 100% edge-to-edge behind the permanent 3-button wire navigation bar
        FullScreenViewerHost()

        // Global Full-Screen Multi-Image Preview & Editor painted inside the Activity root window
        // so pure black spans 100% edge-to-edge behind the permanent 3-button wire navigation bar
        MediaEditorOverlayHost()

        // Global Full-Screen Video Preview & Complete-Duration 3-Minute Trimmer
        com.example.ui.components.VideoPreviewTrimmerHost()

        // Global Full-Screen Video Player painted inside the Activity root window
        // so pure black spans 100% edge-to-edge behind the permanent 3-button wire navigation bar
        com.example.ui.components.FullScreenVideoPlayerHost()
        }
    }
}

@Composable
private fun MinimizedCallGreenTopBar(
    peerName: String,
    isVideo: Boolean,
    isConnected: Boolean,
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    elapsedSecFlow: StateFlow<Long>,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onReturnToCall: () -> Unit,
    onEndCall: () -> Unit
) {
    val elapsedSec by elapsedSecFlow.collectAsStateWithLifecycle()
    val mins = elapsedSec / 60L
    val secs = elapsedSec % 60L
    val timerText = if (isConnected) {
        String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
    } else {
        "Connecting..."
    }
    Surface(
        color = Color(0xFF16A34A),
        contentColor = Color.White,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("minimized_call_green_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Tapping caller identity / timer returns to the full-screen call
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onReturnToCall)
                    .padding(vertical = 4.dp)
                    .testTag("minimized_call_return_area")
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                    contentDescription = if (isVideo) "Ongoing video call" else "Ongoing voice call",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = peerName.ifBlank { "Active Call" },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$timerText • Tap to return",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("minimized_call_mute_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            color = if (isMuted) Color.White else Color.White.copy(alpha = 0.22f),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        contentDescription = if (isMuted) "Unmute microphone" else "Mute microphone",
                        tint = if (isMuted) Color(0xFF14532D) else Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            IconButton(
                onClick = onToggleSpeaker,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("minimized_call_speaker_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            color = if (isSpeakerOn) Color.White else Color.White.copy(alpha = 0.22f),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (isSpeakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.Hearing,
                        contentDescription = if (isSpeakerOn) "Switch to earpiece" else "Switch to speaker",
                        tint = if (isSpeakerOn) Color(0xFF14532D) else Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            IconButton(
                onClick = onEndCall,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("minimized_call_end_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .background(Color(0xFFEF4444), shape = CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = "End call",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TabPageContent(
    tab: MainTab,
    viewModel: UChatViewModel,
    onSignOut: () -> Unit,
    onSignOutAccount: (UChatSession) -> Unit,
    onSignOutAllAccounts: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onOpenProfileQr: () -> Unit,
    savedAccounts: List<UChatSession>,
    onSwitchAccount: (UChatSession) -> Unit,
    onAddAccount: () -> Unit
) {
    when (tab) {
        MainTab.CHATS -> ChatsTabScreen(
            viewModel = viewModel,
            onOpenConversation = { viewModel.openConversation(it) }
        )
        MainTab.CHANNELS -> ChannelsTabScreen(
            viewModel = viewModel,
            onOpenChannel = { viewModel.openChannel(it) }
        )
        MainTab.CALLS -> CallsTabScreen(viewModel = viewModel)
        MainTab.SETTINGS -> SettingsTabScreen(
            viewModel = viewModel,
            onSignOut = onSignOut,
            onSignOutAccount = onSignOutAccount,
            onSignOutAllAccounts = onSignOutAllAccounts,
            onOpenAdminPanel = onOpenAdminPanel,
            onOpenProfileQr = onOpenProfileQr,
            savedAccounts = savedAccounts,
            onSwitchAccount = onSwitchAccount,
            onAddAccount = onAddAccount
        )
    }
}

@Composable
private fun TabMasterContent(
    selectedTab: MainTab,
    viewModel: UChatViewModel,
    onSignOut: () -> Unit,
    onSignOutAccount: (UChatSession) -> Unit,
    onSignOutAllAccounts: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onOpenProfileQr: () -> Unit,
    savedAccounts: List<UChatSession>,
    onSwitchAccount: (UChatSession) -> Unit,
    onAddAccount: () -> Unit
) {
    Crossfade(targetState = selectedTab, label = "uchat_tabs") { tab ->
        TabPageContent(
            tab = tab,
            viewModel = viewModel,
            onSignOut = onSignOut,
            onSignOutAccount = onSignOutAccount,
            onSignOutAllAccounts = onSignOutAllAccounts,
            onOpenAdminPanel = onOpenAdminPanel,
            onOpenProfileQr = onOpenProfileQr,
            savedAccounts = savedAccounts,
            onSwitchAccount = onSwitchAccount,
            onAddAccount = onAddAccount
        )
    }
}
