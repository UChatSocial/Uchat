package com.example.data.backup

import android.content.Context
import com.example.media.MediaUtils
import com.example.media.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

data class BackupOperationProgress(
    val active: Boolean = false,
    val isRestore: Boolean = false,
    val statusLabel: String = "",
    val progress: Float = 0f
)

sealed interface BackupRestoreResult {
    data class Success(val summary: RestorePackageSummary) : BackupRestoreResult

    data class NeedsEncryptionKey(
        val downloadedFile: File,
        val remoteInfo: DriveBackupFileInfo?,
        val wrongKeyAttempt: Boolean = false,
        val errorMessage: String? = null
    ) : BackupRestoreResult

    data class NoBackupFound(val googleEmail: String?) : BackupRestoreResult

    data class Failed(val message: String) : BackupRestoreResult
}

/**
 * Coordinates WhatsApp-style Google Drive backups and restores for UChat.
 * Supports both standard account-keyed UCB3 backups and zero-knowledge E2EE UCB3 backups
 * protected by a user password or 64-digit hex recovery key, plus legacy UCB2 restore.
 */
object ChatBackupCoordinator {
    private val _opProgress = MutableStateFlow(BackupOperationProgress())
    val opProgress: StateFlow<BackupOperationProgress> = _opProgress.asStateFlow()

    @Volatile
    private var lastNotifUpdateMs: Long = 0L

    private fun emitProgress(
        context: Context,
        isRestore: Boolean,
        statusLabel: String,
        progress: Float,
        forceNotify: Boolean = false
    ) {
        _opProgress.value = BackupOperationProgress(
            active = true,
            isRestore = isRestore,
            statusLabel = statusLabel,
            progress = progress
        )
        val now = System.currentTimeMillis()
        if (forceNotify || progress >= 0.99f || now - lastNotifUpdateMs >= 220L) {
            lastNotifUpdateMs = now
            NotificationHelper.showBackupProgress(
                context = context,
                isRestore = isRestore,
                statusLabel = statusLabel,
                progress = progress
            )
        }
    }

    fun discardCachedRestoreFile(file: File?) {
        if (file != null) {
            runCatching { file.delete() }
        }
    }

    suspend fun refreshAccountAndRemoteInfo(
        context: Context,
        userId: String,
        accessToken: String
    ): Result<DriveBackupFileInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val profile = GoogleDriveBackupClient.fetchAccountProfile(accessToken).getOrNull()
            if (profile != null) {
                ChatBackupPreferences.setGoogleAccount(context, userId, profile.email, profile.displayName)
            }
            val remote = GoogleDriveBackupClient.findLatestBackup(accessToken, userId).getOrThrow()
            if (remote != null) {
                ChatBackupPreferences.updateRemoteBackupMeta(
                    context = context,
                    userId = userId,
                    fileId = remote.fileId,
                    remoteModifiedAtMs = remote.modifiedAtMs,
                    remoteSizeBytes = remote.sizeBytes,
                    remoteIsE2ee = remote.isE2eeEncrypted
                )
            }
            remote
        }
    }

    suspend fun performBackup(
        context: Context,
        userId: String,
        accessToken: String,
        overrideSecret: String? = null
    ): Result<DriveBackupFileInfo> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val tempArchive = File(appCtx.cacheDir, "uchat_upload_${System.currentTimeMillis()}.uchatbak")
        var finishedWithAlert = false
        try {
            emitProgress(
                context = appCtx,
                isRestore = false,
                statusLabel = "Connecting to Google Drive...",
                progress = 0.06f,
                forceNotify = true
            )

            val config = ChatBackupPreferences.loadForUser(appCtx, userId)
            if (config.googleEmail.isNullOrBlank()) {
                GoogleDriveBackupClient.fetchAccountProfile(accessToken).getOrNull()?.let { profile ->
                    ChatBackupPreferences.setGoogleAccount(appCtx, userId, profile.email, profile.displayName)
                }
            }

            val encryptionSecret = overrideSecret?.takeIf { it.isNotBlank() }
                ?: if (config.e2eeEnabled) ChatBackupPreferences.getStoredE2eeSecret(appCtx, userId) else null

            if (config.e2eeEnabled && encryptionSecret.isNullOrBlank()) {
                throw IllegalStateException(
                    "Your end-to-end encrypted backup key isn't available on this device. Please re-enter it under End-to-end encrypted backup."
                )
            }

            val isE2ee = !encryptionSecret.isNullOrBlank()
            emitProgress(
                context = appCtx,
                isRestore = false,
                statusLabel = when {
                    isE2ee && config.includeMedia -> "End-to-end encrypting chats and media..."
                    isE2ee -> "End-to-end encrypting chat messages..."
                    config.includeMedia -> "Encrypting chats and media..."
                    else -> "Encrypting chat messages..."
                },
                progress = 0.20f,
                forceNotify = true
            )

            val packed = UChatBackupArchive.buildEncryptedBackup(
                context = appCtx,
                userId = userId,
                includeMedia = config.includeMedia,
                outputEncryptedFile = tempArchive,
                encryptionSecret = encryptionSecret
            ).getOrThrow()

            emitProgress(
                context = appCtx,
                isRestore = false,
                statusLabel = "Checking existing Drive backup...",
                progress = 0.40f,
                forceNotify = true
            )

            val existingId = config.lastBackupFileId ?: GoogleDriveBackupClient
                .findLatestBackup(accessToken, userId)
                .getOrNull()
                ?.fileId

            val uploaded = GoogleDriveBackupClient.uploadBackupResumable(
                accessToken = accessToken,
                existingFileId = existingId,
                fileName = GoogleDriveBackupClient.backupFileNameForUser(userId),
                backupFile = packed.archiveFile,
                conversationCount = packed.conversationCount,
                messageCount = packed.messageCount,
                mediaCount = packed.mediaCount,
                isE2eeEncrypted = packed.isE2eeEncrypted,
                onProgress = { pct ->
                    emitProgress(
                        context = appCtx,
                        isRestore = false,
                        statusLabel = "Uploading to Google Drive (${(pct * 100).toInt()}%)...",
                        progress = 0.42f + (pct * 0.56f)
                    )
                }
            ).getOrThrow()

            ChatBackupPreferences.recordBackupSuccess(
                context = appCtx,
                userId = userId,
                timestampMs = uploaded.modifiedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                sizeBytes = packed.sizeBytes,
                conversationCount = packed.conversationCount,
                messageCount = packed.messageCount,
                mediaCount = packed.mediaCount,
                driveFileId = uploaded.fileId,
                isE2eeEncrypted = packed.isE2eeEncrypted
            )
            val lockTag = if (packed.isE2eeEncrypted) " (End-to-end encrypted)" else ""
            NotificationHelper.showBackupCompleted(
                context = appCtx,
                isRestore = false,
                summaryText = "Saved ${MediaUtils.formatBytes(packed.sizeBytes)} • ${packed.messageCount} messages across ${packed.conversationCount} chats$lockTag"
            )
            finishedWithAlert = true
            Result.success(uploaded)
        } catch (e: Exception) {
            val msg = e.message ?: "Backup failed"
            ChatBackupPreferences.recordBackupError(appCtx, userId, msg)
            NotificationHelper.showBackupFailed(appCtx, isRestore = false, errorMessage = msg)
            finishedWithAlert = true
            Result.failure(e)
        } finally {
            _opProgress.value = BackupOperationProgress()
            if (!finishedWithAlert) {
                NotificationHelper.cancelBackupProgress(appCtx)
            }
            runCatching { tempArchive.delete() }
        }
    }

    /**
     * Downloads (if not already cached) and decrypts/restores the latest backup.
     * If the archive is E2EE-protected and no valid password/key was provided, returns
     * [BackupRestoreResult.NeedsEncryptionKey] while keeping the downloaded temp file so
     * retrying with the user's password or 64-digit key does NOT re-download from Drive.
     */
    suspend fun performRestoreSmart(
        context: Context,
        userId: String,
        accessToken: String? = null,
        encryptionSecret: String? = null,
        cachedDownloadFile: File? = null,
        cachedRemoteInfo: DriveBackupFileInfo? = null
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val ownsTempFile = cachedDownloadFile == null
        val targetFile = cachedDownloadFile ?: File(
            appCtx.cacheDir,
            "uchat_restore_${System.currentTimeMillis()}.uchatbak"
        )
        var keepTargetFile = false
        var finishedWithAlert = false
        var remoteInfo = cachedRemoteInfo

        try {
            if (ownsTempFile) {
                if (accessToken.isNullOrBlank()) {
                    return@withContext BackupRestoreResult.Failed("Google Drive session unavailable.")
                }

                emitProgress(
                    context = appCtx,
                    isRestore = true,
                    statusLabel = "Finding backup in Google Drive...",
                    progress = 0.10f,
                    forceNotify = true
                )

                val profile = GoogleDriveBackupClient.fetchAccountProfile(accessToken).getOrNull()
                if (profile != null) {
                    ChatBackupPreferences.setGoogleAccount(appCtx, userId, profile.email, profile.displayName)
                }

                val found = GoogleDriveBackupClient.findLatestBackup(accessToken, userId).getOrThrow()
                if (found == null) {
                    ChatBackupPreferences.recordBackupError(appCtx, userId, null)
                    return@withContext BackupRestoreResult.NoBackupFound(profile?.email)
                }
                remoteInfo = found

                ChatBackupPreferences.updateRemoteBackupMeta(
                    context = appCtx,
                    userId = userId,
                    fileId = found.fileId,
                    remoteModifiedAtMs = found.modifiedAtMs,
                    remoteSizeBytes = found.sizeBytes,
                    remoteIsE2ee = found.isE2eeEncrypted
                )

                GoogleDriveBackupClient.downloadBackupToFile(
                    accessToken = accessToken,
                    fileId = found.fileId,
                    destFile = targetFile,
                    expectedBytes = found.sizeBytes,
                    onProgress = { pct ->
                        emitProgress(
                            context = appCtx,
                            isRestore = true,
                            statusLabel = "Downloading from Google Drive (${(pct * 100).toInt()}%)...",
                            progress = 0.14f + (pct * 0.56f)
                        )
                    }
                ).getOrThrow()
            }

            // Peek header before attempting decryption so E2EE archives prompt smoothly without error noise.
            val header = UChatBackupArchive.peekBackupHeader(targetFile)
                ?: throw IllegalStateException("Unsupported or corrupted UChat backup file.")

            val candidateSecret = encryptionSecret?.takeIf { it.isNotBlank() }
                ?: if (header.isE2eeEncrypted) ChatBackupPreferences.getStoredE2eeSecret(appCtx, userId) else null

            if (header.isE2eeEncrypted && candidateSecret.isNullOrBlank()) {
                keepTargetFile = true
                return@withContext BackupRestoreResult.NeedsEncryptionKey(
                    downloadedFile = targetFile,
                    remoteInfo = remoteInfo,
                    wrongKeyAttempt = false
                )
            }

            emitProgress(
                context = appCtx,
                isRestore = true,
                statusLabel = if (header.isE2eeEncrypted) {
                    "Decrypting end-to-end encrypted backup..."
                } else {
                    "Decrypting and restoring chats..."
                },
                progress = 0.80f,
                forceNotify = true
            )

            val restoredResult = UChatBackupArchive.restoreEncryptedBackup(
                context = appCtx,
                userId = userId,
                encryptedFile = targetFile,
                encryptionSecret = candidateSecret
            )

            if (restoredResult.isFailure) {
                when (val err = restoredResult.exceptionOrNull()) {
                    is BackupKeyRequiredException -> {
                        keepTargetFile = true
                        return@withContext BackupRestoreResult.NeedsEncryptionKey(
                            downloadedFile = targetFile,
                            remoteInfo = remoteInfo,
                            wrongKeyAttempt = false,
                            errorMessage = null
                        )
                    }
                    is InvalidBackupKeyException -> {
                        keepTargetFile = true
                        return@withContext BackupRestoreResult.NeedsEncryptionKey(
                            downloadedFile = targetFile,
                            remoteInfo = remoteInfo,
                            wrongKeyAttempt = true,
                            errorMessage = err.message
                        )
                    }
                    else -> throw err ?: IllegalStateException("Restore failed")
                }
            }

            val restored = restoredResult.getOrThrow()

            // Remember the verified E2EE secret locally in Android Keystore so future scheduled
            // backups stay end-to-end encrypted with the same password or 64-digit key.
            if (header.isE2eeEncrypted && !candidateSecret.isNullOrBlank()) {
                val detectedMode = if (UChatBackupArchive.is64DigitHexKey(candidateSecret)) {
                    BackupEncryptionMode.KEY_64
                } else {
                    BackupEncryptionMode.PASSWORD
                }
                ChatBackupPreferences.saveE2eeSettings(appCtx, userId, detectedMode, candidateSecret)
            }

            ChatBackupPreferences.recordBackupError(appCtx, userId, null)
            val mediaPart = if (restored.mediaCount > 0) " • ${restored.mediaCount} media files" else ""
            NotificationHelper.showBackupCompleted(
                context = appCtx,
                isRestore = true,
                summaryText = "Restored ${restored.messageCount} messages across ${restored.conversationCount} chats$mediaPart"
            )
            finishedWithAlert = true
            BackupRestoreResult.Success(restored)
        } catch (e: Exception) {
            val msg = e.message ?: "Restore failed"
            ChatBackupPreferences.recordBackupError(appCtx, userId, msg)
            NotificationHelper.showBackupFailed(appCtx, isRestore = true, errorMessage = msg)
            finishedWithAlert = true
            BackupRestoreResult.Failed(msg)
        } finally {
            _opProgress.value = BackupOperationProgress()
            if (!finishedWithAlert) {
                NotificationHelper.cancelBackupProgress(appCtx)
            }
            if (!keepTargetFile) {
                runCatching { targetFile.delete() }
            }
        }
    }

    suspend fun performRestore(
        context: Context,
        userId: String,
        accessToken: String
    ): Result<RestorePackageSummary> {
        return when (val outcome = performRestoreSmart(context, userId, accessToken)) {
            is BackupRestoreResult.Success -> Result.success(outcome.summary)
            is BackupRestoreResult.NoBackupFound ->
                Result.failure(IllegalStateException("No UChat backup found in this Google Drive account."))
            is BackupRestoreResult.NeedsEncryptionKey -> {
                discardCachedRestoreFile(outcome.downloadedFile)
                Result.failure(BackupKeyRequiredException())
            }
            is BackupRestoreResult.Failed -> Result.failure(IllegalStateException(outcome.message))
        }
    }
}
