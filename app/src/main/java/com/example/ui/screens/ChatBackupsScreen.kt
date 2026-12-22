package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.backup.BackupEncryptionMode
import com.example.data.backup.BackupFrequency
import com.example.data.backup.BackupRestoreResult
import com.example.data.backup.ChatBackupConfig
import com.example.data.backup.ChatBackupCoordinator
import com.example.data.backup.ChatBackupPreferences
import com.example.data.backup.ChatBackupScheduler
import com.example.data.backup.DriveAuthOutcome
import com.example.data.backup.DriveBackupFileInfo
import com.example.data.backup.GoogleAccountProfile
import com.example.data.backup.GoogleDriveBackupClient
import com.example.data.backup.UChatBackupArchive
import com.example.media.MediaUtils
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassDivider
import com.example.ui.components.GlassSubpageTopBar
import com.example.viewmodel.UChatViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date

private enum class PendingDriveAction {
    CONNECT_ONLY,
    BACKUP_NOW,
    RESTORE_NOW
}

private enum class E2eeDialogStep {
    MANAGE,
    CREATE_PASSWORD,
    CREATE_KEY64
}

private data class PendingKeyPromptState(
    val cachedFile: File,
    val remoteInfo: DriveBackupFileInfo?,
    val wrongKeyAttempt: Boolean = false,
    val errorMessage: String? = null
)

@Composable
fun ChatBackupsSubpage(
    viewModel: UChatViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val userId = viewModel.currentUserId
    val signingInfo = remember(context) { GoogleDriveBackupClient.getAppSigningFingerprints(context) }

    val config by ChatBackupPreferences.state.collectAsStateWithLifecycle()
    val opProgress by ChatBackupCoordinator.opProgress.collectAsStateWithLifecycle()

    var showFrequencyDialog by remember { mutableStateOf(false) }
    var showAccountMenuDialog by remember { mutableStateOf(false) }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }
    var e2eeDialogStep by remember { mutableStateOf<E2eeDialogStep?>(null) }
    var restoreKeyPrompt by remember { mutableStateOf<PendingKeyPromptState?>(null) }
    var pendingAction by remember { mutableStateOf<PendingDriveAction?>(null) }
    var pendingProfile by remember { mutableStateOf<GoogleAccountProfile?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            restoreKeyPrompt?.let { ChatBackupCoordinator.discardCachedRestoreFile(it.cachedFile) }
        }
    }

    fun handleRestoreResult(outcome: BackupRestoreResult) {
        when (outcome) {
            is BackupRestoreResult.Success -> {
                restoreKeyPrompt = null
                viewModel.refreshStorageSummary()
                val summary = outcome.summary
                val mediaNote = if (summary.mediaCount > 0) " • ${summary.mediaCount} media" else ""
                viewModel.showStatus(
                    "Restored ${summary.messageCount} messages across ${summary.conversationCount} chats$mediaNote"
                )
            }
            is BackupRestoreResult.NeedsEncryptionKey -> {
                restoreKeyPrompt = PendingKeyPromptState(
                    cachedFile = outcome.downloadedFile,
                    remoteInfo = outcome.remoteInfo,
                    wrongKeyAttempt = outcome.wrongKeyAttempt,
                    errorMessage = outcome.errorMessage
                )
            }
            is BackupRestoreResult.NoBackupFound -> {
                restoreKeyPrompt = null
                viewModel.showStatus("No UChat backup found in this Google Drive account.")
            }
            is BackupRestoreResult.Failed -> {
                restoreKeyPrompt = null
                viewModel.showStatus(outcome.message)
            }
        }
    }

    fun executeWithToken(
        action: PendingDriveAction,
        token: String,
        accountProfile: GoogleAccountProfile?
    ) {
        scope.launch {
            if (accountProfile != null) {
                ChatBackupPreferences.setGoogleAccount(
                    context = context,
                    userId = userId,
                    email = accountProfile.email,
                    displayName = accountProfile.displayName
                )
            }
            ChatBackupPreferences.recordBackupError(context, userId, null)
            when (action) {
                PendingDriveAction.CONNECT_ONLY -> {
                    ChatBackupCoordinator.refreshAccountAndRemoteInfo(context, userId, token)
                        .onSuccess { remote ->
                            val msg = if (remote != null) {
                                "Google Drive connected • Existing backup found"
                            } else {
                                "Google Drive connected"
                            }
                            viewModel.showStatus(msg)
                        }
                        .onFailure { err ->
                            val errMsg = err.message ?: "Unable to verify Google Drive folder"
                            ChatBackupPreferences.recordBackupError(context, userId, errMsg)
                            viewModel.showStatus(errMsg)
                        }
                }
                PendingDriveAction.BACKUP_NOW -> {
                    ChatBackupCoordinator.performBackup(context, userId, token)
                        .onSuccess { info ->
                            val lockLabel = if (info.isE2eeEncrypted) " (End-to-end encrypted)" else ""
                            viewModel.showStatus(
                                "Chat backup saved (${MediaUtils.formatBytes(info.sizeBytes)})$lockLabel"
                            )
                        }
                        .onFailure { err ->
                            viewModel.showStatus(err.message ?: "Backup failed")
                        }
                }
                PendingDriveAction.RESTORE_NOW -> {
                    val outcome = ChatBackupCoordinator.performRestoreSmart(
                        context = context,
                        userId = userId,
                        accessToken = token
                    )
                    handleRestoreResult(outcome)
                }
            }
        }
    }

    val authConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val action = pendingAction ?: PendingDriveAction.CONNECT_ONLY
        val profile = pendingProfile
        pendingAction = null
        pendingProfile = null

        // Always inspect activityResult.data via AuthorizationClient even when resultCode != RESULT_OK,
        // because Play Services attaches ApiException status codes (e.g. 10 DEVELOPER_ERROR, 12500) to the intent.
        GoogleDriveBackupClient.extractAuthResultFromIntent(
            context = context,
            intent = activityResult.data,
            resultCode = activityResult.resultCode
        ).onSuccess { token ->
            executeWithToken(action, token, profile)
        }.onFailure { err ->
            val msg = err.message ?: "Google Drive access was not granted"
            ChatBackupPreferences.recordBackupError(context, userId, msg)
            viewModel.showStatus(msg)
        }
    }

    fun startDriveAction(
        action: PendingDriveAction,
        forceAccountPicker: Boolean = false
    ) {
        if (opProgress.active) return
        scope.launch {
            val outcome = GoogleDriveBackupClient.authorizeDriveAccess(
                context = context,
                knownEmail = config.googleEmail,
                forceAccountPicker = forceAccountPicker
            )
            when (outcome) {
                is DriveAuthOutcome.Authorized -> {
                    executeWithToken(action, outcome.accessToken, outcome.accountProfile)
                }
                is DriveAuthOutcome.NeedsUserConsent -> {
                    pendingAction = action
                    pendingProfile = outcome.accountProfile
                    runCatching {
                        authConsentLauncher.launch(
                            IntentSenderRequest.Builder(outcome.pendingIntent.intentSender).build()
                        )
                    }.onFailure { err ->
                        pendingAction = null
                        pendingProfile = null
                        val msg = err.message ?: "Unable to open Google sign-in prompt"
                        ChatBackupPreferences.recordBackupError(context, userId, msg)
                        viewModel.showStatus(msg)
                    }
                }
                is DriveAuthOutcome.Failed -> {
                    ChatBackupPreferences.recordBackupError(context, userId, outcome.message)
                    viewModel.showStatus(outcome.message)
                }
            }
        }
    }

    LaunchedEffect(userId) {
        val loaded = ChatBackupPreferences.loadForUser(context, userId)
        ChatBackupScheduler.syncSchedule(context, userId)
        if (!loaded.hasPromptedSchedule) {
            showFrequencyDialog = true
        }
        val silentToken = GoogleDriveBackupClient.trySilentAccessToken(context)
        if (!silentToken.isNullOrBlank()) {
            ChatBackupCoordinator.refreshAccountAndRemoteInfo(context, userId, silentToken)
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    GlassAmbientBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("chat_backups_page"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTop + 78.dp,
                bottom = navBarBottom + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Last Backup & Manual Actions Card
            item {
                GlassCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (config.lastBackupAtMs > 0L || config.remoteBackupAtMs > 0L) {
                                        Icons.Filled.CloudDone
                                    } else {
                                        Icons.Filled.CloudUpload
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Last Backup",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = formatLastBackupSummary(config),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (config.lastBackupSizeBytes > 0L || config.remoteBackupSizeBytes > 0L) {
                            Spacer(Modifier.height(10.dp))
                            val sizeBytes = config.lastBackupSizeBytes.takeIf { it > 0L } ?: config.remoteBackupSizeBytes
                            val detailParts = buildList {
                                add("Size: ${MediaUtils.formatBytes(sizeBytes)}")
                                if (config.lastBackupConversationCount > 0) {
                                    add("${config.lastBackupConversationCount} chats")
                                }
                                if (config.lastBackupMessageCount > 0) {
                                    add("${config.lastBackupMessageCount} messages")
                                }
                                if (config.remoteIsE2ee || config.e2eeEnabled) {
                                    add("E2EE")
                                }
                            }
                            Text(
                                text = detailParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (!config.lastError.isNullOrBlank() && !opProgress.active) {
                            Spacer(Modifier.height(8.dp))
                            val errText = config.lastError.orEmpty()
                            Text(
                                text = errText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            val showSigningHelper = signingInfo != null && (
                                errText.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true) ||
                                    errText.contains("SHA-1", ignoreCase = true) ||
                                    errText.contains("DEVELOPER_ERROR", ignoreCase = true)
                                )
                            if (showSigningHelper && signingInfo != null) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "Package: ${signingInfo.packageName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "This APK SHA-1: ${signingInfo.sha1}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(signingInfo.sha1))
                                                viewModel.showStatus("Copied APK SHA-1: ${signingInfo.sha1}")
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("chat_backup_copy_sha1_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Copy This APK's SHA-1", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        if (opProgress.active) {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = opProgress.statusLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { opProgress.progress.coerceIn(0.05f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { startDriveAction(PendingDriveAction.BACKUP_NOW) },
                            enabled = !opProgress.active,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("chat_backup_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.chat_backup_now),
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showRestoreConfirmDialog = true },
                            enabled = !opProgress.active,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("chat_backup_restore_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.chat_backup_restore),
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (config.e2eeEnabled) {
                                    "End-to-end encrypted with your ${config.e2eeMode.label.lowercase()} — stored privately in your Google Drive App Data folder."
                                } else {
                                    "Encrypted and stored privately in your own Google Drive App Data folder (free 15 GB user quota)."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // WhatsApp-style End-to-End Encrypted Backup Card
            item {
                GlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { e2eeDialogStep = E2eeDialogStep.MANAGE }
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                            .testTag("chat_backup_e2ee_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (config.e2eeEnabled) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EnhancedEncryption,
                                contentDescription = null,
                                tint = if (config.e2eeEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.chat_backup_e2ee_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (config.e2eeEnabled) {
                                    "On • Protected by ${config.e2eeMode.label}"
                                } else {
                                    "Off • Add a password or 64-digit key"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (config.e2eeEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = if (config.e2eeEnabled) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Google Drive Settings Card
            item {
                GlassCard {
                    Text(
                        text = "Google Drive Settings",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showFrequencyDialog = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("chat_backup_frequency_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.chat_backup_frequency_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = config.frequency.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    GlassDivider(startIndent = 52.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (config.googleEmail.isNullOrBlank()) {
                                    startDriveAction(PendingDriveAction.CONNECT_ONLY, forceAccountPicker = true)
                                } else {
                                    showAccountMenuDialog = true
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("chat_backup_account_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Google Account",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = config.googleEmail ?: "Tap to connect your Google Drive",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (config.googleEmail != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    GlassDivider(startIndent = 16.dp)

                    GlassSwitchRow(
                        title = "Back up over Wi-Fi only",
                        subtitle = "Avoid using mobile data for automatic backups",
                        checked = config.wifiOnly,
                        onCheckedChange = { enabled ->
                            ChatBackupPreferences.setWifiOnly(context, userId, enabled)
                            ChatBackupScheduler.syncSchedule(context, userId)
                        },
                        testTag = "chat_backup_wifi_switch"
                    )

                    GlassDivider(startIndent = 16.dp)

                    GlassSwitchRow(
                        title = "Include media",
                        subtitle = "Include received photos, voice notes, and files",
                        checked = config.includeMedia,
                        onCheckedChange = { enabled ->
                            ChatBackupPreferences.setIncludeMedia(context, userId, enabled)
                        },
                        testTag = "chat_backup_media_switch"
                    )
                }
            }
        }

        GlassSubpageTopBar(
            title = stringResource(R.string.chat_backups_title),
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    // End-to-End Encrypted Backup Setup / Manage Dialogs (WhatsApp-style)
    when (e2eeDialogStep) {
        E2eeDialogStep.MANAGE -> {
            AlertDialog(
                onDismissRequest = { e2eeDialogStep = null },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.EnhancedEncryption,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = { Text(stringResource(R.string.chat_backup_e2ee_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (config.e2eeEnabled) {
                                "Your Google Drive backup is encrypted with your ${config.e2eeMode.label.lowercase()}. Neither UChat nor Google can read it."
                            } else {
                                "Add an extra layer of security to your Google Drive backup using a password or a 64-digit encryption key. Only you can decrypt and restore it."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { e2eeDialogStep = E2eeDialogStep.CREATE_PASSWORD },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("chat_backup_e2ee_password_option")
                        ) {
                            Text(
                                text = if (config.e2eeEnabled) "Change password" else "Create password",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        OutlinedButton(
                            onClick = { e2eeDialogStep = E2eeDialogStep.CREATE_KEY64 },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("chat_backup_e2ee_key64_option")
                        ) {
                            Text(
                                text = if (config.e2eeEnabled) "Generate new 64-digit key" else "Use 64-digit encryption key",
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (config.e2eeEnabled) {
                            TextButton(
                                onClick = {
                                    ChatBackupPreferences.clearE2eeSettings(context, userId)
                                    e2eeDialogStep = null
                                    viewModel.showStatus("End-to-end encrypted backup turned off")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("chat_backup_e2ee_turn_off")
                            ) {
                                Text("Turn off", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { e2eeDialogStep = null }) {
                        Text("Close")
                    }
                }
            )
        }

        E2eeDialogStep.CREATE_PASSWORD -> {
            var pass by remember { mutableStateOf("") }
            var confirmPass by remember { mutableStateOf("") }
            var showPass by remember { mutableStateOf(false) }
            val errMsg = when {
                pass.isNotEmpty() && pass.length < 6 -> "Use at least 6 characters."
                confirmPass.isNotEmpty() && pass != confirmPass -> "Passwords do not match."
                else -> null
            }
            val canSave = pass.length >= 6 && pass == confirmPass

            AlertDialog(
                onDismissRequest = { e2eeDialogStep = null },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                title = { Text("Create backup password") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "If you forget this password and lose your phone, UChat cannot recover your encrypted backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = pass,
                            onValueChange = { pass = it },
                            label = { Text("Password (min 6 characters)") },
                            singleLine = true,
                            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPass = !showPass }) {
                                    Icon(
                                        imageVector = if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showPass) "Hide password" else "Show password"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_backup_e2ee_pass_input")
                        )
                        OutlinedTextField(
                            value = confirmPass,
                            onValueChange = { confirmPass = it },
                            label = { Text("Confirm password") },
                            singleLine = true,
                            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                            isError = errMsg != null,
                            supportingText = errMsg?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_backup_e2ee_pass_confirm")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = canSave,
                        onClick = {
                            val ok = ChatBackupPreferences.saveE2eeSettings(
                                context = context,
                                userId = userId,
                                mode = BackupEncryptionMode.PASSWORD,
                                secret = pass
                            )
                            e2eeDialogStep = null
                            if (ok) {
                                viewModel.showStatus("End-to-end encrypted backup enabled. Tap Back Up Now to update Drive.")
                                if (!config.googleEmail.isNullOrBlank()) {
                                    startDriveAction(PendingDriveAction.BACKUP_NOW)
                                }
                            } else {
                                viewModel.showStatus("Unable to store encrypted backup key securely on this device.")
                            }
                        },
                        modifier = Modifier.testTag("chat_backup_e2ee_pass_save")
                    ) {
                        Text("Turn On")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { e2eeDialogStep = E2eeDialogStep.MANAGE }) {
                        Text("Back")
                    }
                }
            )
        }

        E2eeDialogStep.CREATE_KEY64 -> {
            var recoveryKey by remember { mutableStateOf(UChatBackupArchive.generate64DigitRecoveryKey()) }
            var savedAck by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { e2eeDialogStep = null },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                title = { Text("Your 64-digit encryption key") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Save this key somewhere safe. You'll need it to decrypt your backup on a new phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        ) {
                            Text(
                                text = recoveryKey,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(recoveryKey))
                                    viewModel.showStatus("64-digit encryption key copied")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Copy")
                            }
                            OutlinedButton(
                                onClick = {
                                    recoveryKey = UChatBackupArchive.generate64DigitRecoveryKey()
                                    savedAck = false
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("New")
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { savedAck = !savedAck },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = savedAck,
                                onCheckedChange = { savedAck = it }
                            )
                            Text(
                                text = "I have saved my 64-digit key safely",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = savedAck,
                        onClick = {
                            val ok = ChatBackupPreferences.saveE2eeSettings(
                                context = context,
                                userId = userId,
                                mode = BackupEncryptionMode.KEY_64,
                                secret = recoveryKey
                            )
                            e2eeDialogStep = null
                            if (ok) {
                                viewModel.showStatus("End-to-end encrypted backup enabled with 64-digit key.")
                                if (!config.googleEmail.isNullOrBlank()) {
                                    startDriveAction(PendingDriveAction.BACKUP_NOW)
                                }
                            } else {
                                viewModel.showStatus("Unable to store encrypted backup key securely on this device.")
                            }
                        },
                        modifier = Modifier.testTag("chat_backup_e2ee_key64_save")
                    ) {
                        Text("Turn On")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { e2eeDialogStep = E2eeDialogStep.MANAGE }) {
                        Text("Back")
                    }
                }
            )
        }

        null -> Unit
    }

    // Restore Decryption Key Prompt Dialog (zero re-download on wrong key retry)
    restoreKeyPrompt?.let { promptState ->
        var enteredKey by remember(promptState.cachedFile) { mutableStateOf("") }
        var keyVisible by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                ChatBackupCoordinator.discardCachedRestoreFile(promptState.cachedFile)
                restoreKeyPrompt = null
            },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Enter backup password or key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This Google Drive backup is end-to-end encrypted. Enter your backup password or 64-digit encryption key to decrypt and restore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = enteredKey,
                        onValueChange = { enteredKey = it },
                        label = { Text("Password or 64-digit key") },
                        singleLine = false,
                        maxLines = 3,
                        visualTransformation = if (keyVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { keyVisible = !keyVisible }) {
                                Icon(
                                    imageVector = if (keyVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (keyVisible) "Hide key" else "Show key"
                                )
                            }
                        },
                        isError = promptState.wrongKeyAttempt,
                        supportingText = promptState.errorMessage?.let { msg ->
                            { Text(msg, color = MaterialTheme.colorScheme.error) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_backup_restore_key_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = enteredKey.isNotBlank() && !opProgress.active,
                    onClick = {
                        val file = promptState.cachedFile
                        val remote = promptState.remoteInfo
                        scope.launch {
                            val outcome = ChatBackupCoordinator.performRestoreSmart(
                                context = context,
                                userId = userId,
                                encryptionSecret = enteredKey,
                                cachedDownloadFile = file,
                                cachedRemoteInfo = remote
                            )
                            handleRestoreResult(outcome)
                        }
                    },
                    modifier = Modifier.testTag("chat_backup_restore_decrypt_button")
                ) {
                    Text("Decrypt & Restore")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        ChatBackupCoordinator.discardCachedRestoreFile(promptState.cachedFile)
                        restoreKeyPrompt = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Frequency Picker Dialog (Daily / Weekly [default] / Monthly / Manual)
    if (showFrequencyDialog) {
        var draftFreq by remember(config.frequency) { mutableStateOf(config.frequency) }
        AlertDialog(
            onDismissRequest = {
                ChatBackupPreferences.markSchedulePrompted(context, userId)
                showFrequencyDialog = false
            },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text(stringResource(R.string.chat_backup_frequency_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Choose how often UChat backs up your chats to Google Drive:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    BackupFrequency.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { draftFreq = option }
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                                .testTag("chat_backup_freq_${option.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = draftFreq == option,
                                onClick = { draftFreq = option }
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (option == BackupFrequency.DEFAULT) "${option.label} (Default)" else option.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (draftFreq == option) FontWeight.SemiBold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = option.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ChatBackupPreferences.setFrequency(context, userId, draftFreq)
                        ChatBackupScheduler.syncSchedule(context, userId)
                        showFrequencyDialog = false
                        if (config.googleEmail.isNullOrBlank() && draftFreq != BackupFrequency.MANUAL) {
                            startDriveAction(PendingDriveAction.CONNECT_ONLY, forceAccountPicker = true)
                        } else {
                            viewModel.showStatus("Auto-backup schedule set to ${draftFreq.label}")
                        }
                    },
                    modifier = Modifier.testTag("chat_backup_freq_save_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        ChatBackupPreferences.markSchedulePrompted(context, userId)
                        showFrequencyDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAccountMenuDialog) {
        AlertDialog(
            onDismissRequest = { showAccountMenuDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Google Account") },
            text = {
                Text(
                    text = "Connected as ${config.googleEmail}. Would you like to switch accounts or disconnect Google Drive backups?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccountMenuDialog = false
                        scope.launch {
                            GoogleDriveBackupClient.clearDefaultGoogleAccount(context)
                            startDriveAction(PendingDriveAction.CONNECT_ONLY, forceAccountPicker = true)
                        }
                    }
                ) {
                    Text("Switch Account")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAccountMenuDialog = false
                        scope.launch {
                            GoogleDriveBackupClient.clearDefaultGoogleAccount(context)
                            ChatBackupPreferences.disconnectGoogleAccount(context, userId)
                            viewModel.showStatus("Google Drive account disconnected")
                        }
                    }
                ) {
                    Text("Disconnect", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    if (showRestoreConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text(stringResource(R.string.chat_backup_restore)) },
            text = {
                Text(
                    text = "UChat will check your Google Drive App Data folder for your encrypted backup and restore your chats, preferences, and media onto this device.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreConfirmDialog = false
                        startDriveAction(PendingDriveAction.RESTORE_NOW)
                    }
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun formatLastBackupSummary(config: ChatBackupConfig): String {
    val ts = config.lastBackupAtMs.takeIf { it > 0L } ?: config.remoteBackupAtMs
    if (ts <= 0L) {
        return if (config.googleEmail.isNullOrBlank()) {
            "Not backed up yet • Schedule: ${config.frequency.label}"
        } else {
            "Connected (${config.googleEmail}) • Not backed up yet"
        }
    }
    val formatted = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ts))
    return "Google Drive: $formatted"
}
