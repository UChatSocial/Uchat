package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.backup.BackupRestoreResult
import com.example.data.backup.ChatBackupCoordinator
import com.example.data.backup.ChatBackupPreferences
import com.example.data.backup.DriveAuthOutcome
import com.example.data.backup.DriveBackupFileInfo
import com.example.data.backup.GoogleDriveBackupClient
import com.example.data.backup.RestorePackageSummary
import com.example.media.MediaUtils
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date

private sealed interface PostLoginRestoreStage {
    data object Ready : PostLoginRestoreStage
    data object Checking : PostLoginRestoreStage
    data object Restoring : PostLoginRestoreStage
    data class NeedsKey(
        val cachedFile: File,
        val remoteInfo: DriveBackupFileInfo?,
        val wrongKeyAttempt: Boolean,
        val errorMessage: String?
    ) : PostLoginRestoreStage
    data class NoBackup(val googleEmail: String?) : PostLoginRestoreStage
    data class Success(val summary: RestorePackageSummary) : PostLoginRestoreStage
    data class Error(val message: String) : PostLoginRestoreStage
}

/**
 * WhatsApp-style post-login Google Drive backup restore screen.
 * Shown right after signing into an existing account via username & password.
 */
@Composable
fun RestoreFromDriveScreen(
    userId: String,
    displayName: String,
    onDone: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val opProgress by ChatBackupCoordinator.opProgress.collectAsStateWithLifecycle()
    val signingInfo = remember(context) { GoogleDriveBackupClient.getAppSigningFingerprints(context) }

    var stage by remember { mutableStateOf<PostLoginRestoreStage>(PostLoginRestoreStage.Ready) }
    var detectedRemote by remember { mutableStateOf<DriveBackupFileInfo?>(null) }
    var detectedEmail by remember { mutableStateOf<String?>(null) }
    var secretInput by remember { mutableStateOf("") }
    var secretVisible by remember { mutableStateOf(false) }

    // Ensure any cached encrypted download file is cleaned up if the user leaves this screen.
    DisposableEffect(Unit) {
        onDispose {
            val current = stage
            if (current is PostLoginRestoreStage.NeedsKey) {
                ChatBackupCoordinator.discardCachedRestoreFile(current.cachedFile)
            }
        }
    }

    fun cleanupCachedFileAndExit(exitAction: () -> Unit) {
        val current = stage
        if (current is PostLoginRestoreStage.NeedsKey) {
            ChatBackupCoordinator.discardCachedRestoreFile(current.cachedFile)
        }
        exitAction()
    }

    BackHandler(enabled = stage !is PostLoginRestoreStage.Restoring) {
        cleanupCachedFileAndExit(onCancel)
    }

    fun handleRestoreOutcome(outcome: BackupRestoreResult) {
        when (outcome) {
            is BackupRestoreResult.Success -> {
                secretInput = ""
                stage = PostLoginRestoreStage.Success(outcome.summary)
            }
            is BackupRestoreResult.NeedsEncryptionKey -> {
                stage = PostLoginRestoreStage.NeedsKey(
                    cachedFile = outcome.downloadedFile,
                    remoteInfo = outcome.remoteInfo,
                    wrongKeyAttempt = outcome.wrongKeyAttempt,
                    errorMessage = outcome.errorMessage
                )
            }
            is BackupRestoreResult.NoBackupFound -> {
                detectedEmail = outcome.googleEmail ?: detectedEmail
                stage = PostLoginRestoreStage.NoBackup(detectedEmail)
            }
            is BackupRestoreResult.Failed -> {
                stage = PostLoginRestoreStage.Error(outcome.message)
            }
        }
    }

    fun runRestoreWithToken(token: String) {
        stage = PostLoginRestoreStage.Restoring
        scope.launch {
            val outcome = ChatBackupCoordinator.performRestoreSmart(
                context = context,
                userId = userId,
                accessToken = token
            )
            handleRestoreOutcome(outcome)
        }
    }

    fun decryptCachedWithSecret(cachedFile: File, remoteInfo: DriveBackupFileInfo?) {
        val entered = secretInput
        if (entered.isBlank()) return
        stage = PostLoginRestoreStage.Restoring
        scope.launch {
            val outcome = ChatBackupCoordinator.performRestoreSmart(
                context = context,
                userId = userId,
                encryptionSecret = entered,
                cachedDownloadFile = cachedFile,
                cachedRemoteInfo = remoteInfo
            )
            handleRestoreOutcome(outcome)
        }
    }

    val authConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        GoogleDriveBackupClient.extractAuthResultFromIntent(
            context = context,
            intent = activityResult.data,
            resultCode = activityResult.resultCode
        ).onSuccess { token ->
            runRestoreWithToken(token)
        }.onFailure { err ->
            val msg = err.message ?: "Google Drive permission was not granted."
            ChatBackupPreferences.recordBackupError(context, userId, msg)
            stage = PostLoginRestoreStage.Error(msg)
        }
    }

    fun startRestoreFlow(forceAccountPicker: Boolean = false) {
        if (stage is PostLoginRestoreStage.Restoring) return
        scope.launch {
            if (forceAccountPicker) {
                GoogleDriveBackupClient.clearDefaultGoogleAccount(context)
            }
            when (
                val outcome = GoogleDriveBackupClient.authorizeDriveAccess(
                    context = context,
                    knownEmail = detectedEmail,
                    forceAccountPicker = forceAccountPicker
                )
            ) {
                is DriveAuthOutcome.Authorized -> {
                    outcome.accountProfile?.email?.let { detectedEmail = it }
                    runRestoreWithToken(outcome.accessToken)
                }
                is DriveAuthOutcome.NeedsUserConsent -> {
                    runCatching {
                        authConsentLauncher.launch(
                            IntentSenderRequest.Builder(outcome.pendingIntent.intentSender).build()
                        )
                    }.onFailure { err ->
                        stage = PostLoginRestoreStage.Error(
                            err.message ?: "Unable to open Google sign-in prompt."
                        )
                    }
                }
                is DriveAuthOutcome.Failed -> {
                    stage = PostLoginRestoreStage.Error(outcome.message)
                }
            }
        }
    }

    // Automatically check Google Drive silently if already authorized on this device.
    LaunchedEffect(userId) {
        ChatBackupPreferences.loadForUser(context, userId)
        val silentToken = GoogleDriveBackupClient.trySilentAccessToken(context)
        if (!silentToken.isNullOrBlank()) {
            stage = PostLoginRestoreStage.Checking
            ChatBackupCoordinator.refreshAccountAndRemoteInfo(context, userId, silentToken)
                .onSuccess { remote ->
                    detectedRemote = remote
                    detectedEmail = ChatBackupPreferences.state.value.googleEmail
                }
            stage = PostLoginRestoreStage.Ready
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("post_login_restore_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AnimatedContent(
                    targetState = stage,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "restore_stage"
                ) { currentStage ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val iconVec = when (currentStage) {
                            is PostLoginRestoreStage.NeedsKey -> Icons.Filled.EnhancedEncryption
                            is PostLoginRestoreStage.Success -> Icons.Filled.CheckCircle
                            is PostLoginRestoreStage.NoBackup -> Icons.Filled.CloudOff
                            is PostLoginRestoreStage.Error -> Icons.Filled.CloudOff
                            else -> if (detectedRemote != null) Icons.Filled.CloudDone else Icons.Filled.CloudDownload
                        }
                        val iconTint = when (currentStage) {
                            is PostLoginRestoreStage.Error -> MaterialTheme.colorScheme.error
                            is PostLoginRestoreStage.NoBackup -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.primary
                        }

                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(iconTint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconVec,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(46.dp)
                            )
                        }

                        Spacer(Modifier.height(24.dp))

                        when (currentStage) {
                            is PostLoginRestoreStage.Checking -> {
                                Text(
                                    text = "Looking for backups...",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Checking your Google Drive App Data folder for existing UChat backups.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(24.dp))
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp),
                                    strokeWidth = 3.dp
                                )
                            }

                            is PostLoginRestoreStage.Ready -> {
                                Text(
                                    text = if (detectedRemote != null) {
                                        "Backup found"
                                    } else {
                                        stringResource(R.string.restore_login_title)
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                val greeting = displayName.takeIf { it.isNotBlank() }?.let { "Welcome back, $it. " }.orEmpty()
                                Text(
                                    text = if (detectedRemote != null) {
                                        "${greeting}Restore your messages and media from Google Drive so nothing is lost."
                                    } else {
                                        "${greeting}Restore your messages and media from your Google Drive backup. If you cancel now, you can restore later in Settings → Chat Backups."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )

                                detectedRemote?.let { remote ->
                                    Spacer(Modifier.height(20.dp))
                                    val dateText = if (remote.modifiedAtMs > 0L) {
                                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                            .format(Date(remote.modifiedAtMs))
                                    } else {
                                        "Recent backup"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                                RoundedCornerShape(16.dp)
                                            )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = dateText,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            val meta = buildList {
                                                if (remote.sizeBytes > 0L) add(MediaUtils.formatBytes(remote.sizeBytes))
                                                if (remote.conversationCount > 0) add("${remote.conversationCount} chats")
                                                if (remote.messageCount > 0) add("${remote.messageCount} messages")
                                            }.joinToString(" • ")
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (!detectedEmail.isNullOrBlank()) {
                                                Text(
                                                    text = detectedEmail.orEmpty(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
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
                                                    text = if (remote.isE2eeEncrypted) {
                                                        "End-to-end encrypted backup"
                                                    } else {
                                                        "Encrypted Google Drive backup"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(28.dp))
                                Button(
                                    onClick = { startRestoreFlow(forceAccountPicker = false) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("restore_login_primary_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.restore_login_cta),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { cleanupCachedFileAndExit(onCancel) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("restore_login_cancel_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.restore_login_cancel),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            is PostLoginRestoreStage.Restoring -> {
                                Text(
                                    text = "Restoring messages",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = opProgress.statusLabel.ifBlank { "Preparing your backup..." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(24.dp))
                                LinearProgressIndicator(
                                    progress = { opProgress.progress.coerceIn(0.06f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "${(opProgress.progress.coerceIn(0f, 1f) * 100).toInt()}% • Keep UChat open while restoring",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            is PostLoginRestoreStage.NeedsKey -> {
                                Text(
                                    text = "Enter backup password or key",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "This backup is end-to-end encrypted. Enter the password or 64-digit encryption key you created when turning on encrypted backups.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(20.dp))
                                OutlinedTextField(
                                    value = secretInput,
                                    onValueChange = { secretInput = it },
                                    label = { Text("Backup password or 64-digit key") },
                                    singleLine = false,
                                    maxLines = 3,
                                    visualTransformation = if (secretVisible) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { secretVisible = !secretVisible }) {
                                            Icon(
                                                imageVector = if (secretVisible) {
                                                    Icons.Filled.VisibilityOff
                                                } else {
                                                    Icons.Filled.Visibility
                                                },
                                                contentDescription = if (secretVisible) "Hide key" else "Show key"
                                            )
                                        }
                                    },
                                    isError = currentStage.wrongKeyAttempt,
                                    supportingText = currentStage.errorMessage?.let { msg ->
                                        { Text(msg, color = MaterialTheme.colorScheme.error) }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("restore_login_key_input")
                                )
                                Spacer(Modifier.height(20.dp))
                                Button(
                                    onClick = {
                                        decryptCachedWithSecret(
                                            currentStage.cachedFile,
                                            currentStage.remoteInfo
                                        )
                                    },
                                    enabled = secretInput.isNotBlank(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("restore_login_decrypt_button")
                                ) {
                                    Text("Decrypt & Restore", fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { cleanupCachedFileAndExit(onCancel) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(stringResource(R.string.restore_login_cancel))
                                }
                            }

                            is PostLoginRestoreStage.NoBackup -> {
                                Text(
                                    text = "No backup found",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = if (!currentStage.googleEmail.isNullOrBlank()) {
                                        "No UChat backup was found in ${currentStage.googleEmail}. You can try another Google account or continue to your chats."
                                    } else {
                                        "No UChat backup was found in this Google Drive account."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(24.dp))
                                Button(
                                    onClick = { cleanupCachedFileAndExit(onDone) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                ) {
                                    Text("Continue to Chats", fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { startRestoreFlow(forceAccountPicker = true) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text("Try another Google account")
                                }
                            }

                            is PostLoginRestoreStage.Success -> {
                                Text(
                                    text = "Restore complete!",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(10.dp))
                                val summaryParts = buildList {
                                    add("${currentStage.summary.conversationCount} chats")
                                    add("${currentStage.summary.messageCount} messages")
                                    if (currentStage.summary.mediaCount > 0) {
                                        add("${currentStage.summary.mediaCount} media files")
                                    }
                                }.joinToString(" • ")
                                Text(
                                    text = "Restored $summaryParts from your encrypted Google Drive backup.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(28.dp))
                                Button(
                                    onClick = { cleanupCachedFileAndExit(onDone) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("restore_login_continue_button")
                                ) {
                                    Text("Continue to Chats", fontWeight = FontWeight.SemiBold)
                                }
                            }

                            is PostLoginRestoreStage.Error -> {
                                Text(
                                    text = "Couldn't restore backup",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = currentStage.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                val showSigningHelper = signingInfo != null && (
                                    currentStage.message.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true) ||
                                        currentStage.message.contains("SHA-1", ignoreCase = true) ||
                                        currentStage.message.contains("DEVELOPER_ERROR", ignoreCase = true)
                                    )
                                if (showSigningHelper && signingInfo != null) {
                                    Spacer(Modifier.height(12.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = "SHA-1: ${signingInfo.sha1}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            TextButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(signingInfo.sha1))
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ContentCopy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Copy SHA-1")
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(24.dp))
                                Button(
                                    onClick = { startRestoreFlow(forceAccountPicker = false) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                ) {
                                    Text("Try again", fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { cleanupCachedFileAndExit(onCancel) },
                                    colors = ButtonDefaults.outlinedButtonColors(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(stringResource(R.string.restore_login_cancel))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
