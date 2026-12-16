package com.example.data.backup

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class BackupOperationProgress(
    val active: Boolean = false,
    val isRestore: Boolean = false,
    val statusLabel: String = "",
    val progress: Float = 0f
)

/**
 * Coordinates end-to-end encrypted Google Drive and file backups/restores for UChat.
 */
object ChatBackupCoordinator {
    private val _opProgress = MutableStateFlow(BackupOperationProgress())
    val opProgress: StateFlow<BackupOperationProgress> = _opProgress.asStateFlow()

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
                    remoteSizeBytes = remote.sizeBytes
                )
            }
            remote
        }
    }

    suspend fun performBackup(
        context: Context,
        userId: String,
        accessToken: String
    ): Result<DriveBackupFileInfo> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val tempArchive = File(appCtx.cacheDir, "uchat_upload_${System.currentTimeMillis()}.uchatbak")
        try {
            _opProgress.value = BackupOperationProgress(
                active = true,
                isRestore = false,
                statusLabel = "Connecting to Google Drive...",
                progress = 0.06f
            )

            val config = ChatBackupPreferences.loadForUser(appCtx, userId)
            if (config.googleEmail.isNullOrBlank()) {
                GoogleDriveBackupClient.fetchAccountProfile(accessToken).getOrNull()?.let { profile ->
                    ChatBackupPreferences.setGoogleAccount(appCtx, userId, profile.email, profile.displayName)
                }
            }

            _opProgress.value = BackupOperationProgress(
                active = true,
                isRestore = false,
                statusLabel = if (config.includeMedia) {
                    "Encrypting chats and media..."
                } else {
                    "Encrypting chat messages..."
                },
                progress = 0.20f
            )

            val packed = UChatBackupArchive.buildEncryptedBackup(
                context = appCtx,
                userId = userId,
                includeMedia = config.includeMedia,
                outputEncryptedFile = tempArchive
            ).getOrThrow()

            _opProgress.value = BackupOperationProgress(
                active = true,
                isRestore = false,
                statusLabel = "Checking existing Drive backup...",
                progress = 0.40f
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
                onProgress = { pct ->
                    _opProgress.value = BackupOperationProgress(
                        active = true,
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
                driveFileId = uploaded.fileId
            )
            Result.success(uploaded)
        } catch (e: Exception) {
            ChatBackupPreferences.recordBackupError(appCtx, userId, e.message ?: "Backup failed")
            Result.failure(e)
        } finally {
            _opProgress.value = BackupOperationProgress()
            runCatching { tempArchive.delete() }
        }
    }

    suspend fun performRestore(
        context: Context,
        userId: String,
        accessToken: String
    ): Result<RestorePackageSummary> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val tempDownload = File(appCtx.cacheDir, "uchat_restore_${System.currentTimeMillis()}.uchatbak")
        try {
            _opProgress.value = BackupOperationProgress(
                active = true,
                isRestore = true,
                statusLabel = "Finding backup in Google Drive...",
                progress = 0.12f
            )

            GoogleDriveBackupClient.fetchAccountProfile(accessToken).getOrNull()?.let { profile ->
                ChatBackupPreferences.setGoogleAccount(appCtx, userId, profile.email, profile.displayName)
            }

            val remote = GoogleDriveBackupClient.findLatestBackup(accessToken, userId).getOrThrow()
                ?: throw IllegalStateException("No UChat backup found in this Google Drive account.")

            ChatBackupPreferences.updateRemoteBackupMeta(
                context = appCtx,
                userId = userId,
                fileId = remote.fileId,
                remoteModifiedAtMs = remote.modifiedAtMs,
                remoteSizeBytes = remote.sizeBytes
            )

            GoogleDriveBackupClient.downloadBackupToFile(
                accessToken = accessToken,
                fileId = remote.fileId,
                destFile = tempDownload,
                expectedBytes = remote.sizeBytes,
                onProgress = { pct ->
                    _opProgress.value = BackupOperationProgress(
                        active = true,
                        isRestore = true,
                        statusLabel = "Downloading from Google Drive (${(pct * 100).toInt()}%)...",
                        progress = 0.15f + (pct * 0.55f)
                    )
                }
            ).getOrThrow()

            _opProgress.value = BackupOperationProgress(
                active = true,
                isRestore = true,
                statusLabel = "Decrypting and restoring chats...",
                progress = 0.78f
            )

            val restored = UChatBackupArchive.restoreEncryptedBackup(
                context = appCtx,
                userId = userId,
                encryptedFile = tempDownload
            ).getOrThrow()

            ChatBackupPreferences.recordBackupError(appCtx, userId, null)
            Result.success(restored)
        } catch (e: Exception) {
            ChatBackupPreferences.recordBackupError(appCtx, userId, e.message ?: "Restore failed")
            Result.failure(e)
        } finally {
            _opProgress.value = BackupOperationProgress()
            runCatching { tempDownload.delete() }
        }
    }

    suspend fun exportBackupToUri(
        context: Context,
        userId: String,
        destUri: Uri
    ): Result<BackupPackageSummary> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val tempArchive = File(appCtx.cacheDir, "uchat_export_${System.currentTimeMillis()}.uchatbak")
        try {
            val config = ChatBackupPreferences.loadForUser(appCtx, userId)
            _opProgress.value = BackupOperationProgress(
                active = true,
                isRestore = false,
                statusLabel = "Encrypting chat backup file...",
                progress = 0.35f
            )
            val packed = UChatBackupArchive.buildEncryptedBackup(
                context = appCtx,
                userId = userId,
                includeMedia = config.includeMedia,
                outputEncryptedFile = tempArchive
            ).getOrThrow()

            _opProgress.value = BackupOperationProgress(
                active = true,
                isRestore = false,
                statusLabel = "Saving encrypted backup file...",
                progress = 0.78f
            )
            appCtx.contentResolver.openOutputStream(destUri)?.use { out ->
                FileInputStream(packed.archiveFile).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("Unable to write to the selected file location.")

            ChatBackupPreferences.recordBackupError(appCtx, userId, null)
            Result.success(packed)
        } catch (e: Exception) {
            ChatBackupPreferences.recordBackupError(appCtx, userId, e.message ?: "Export failed")
            Result.failure(e)
        } finally {
            _opProgress.value = BackupOperationProgress()
            runCatching { tempArchive.delete() }
        }
    }

    suspend fun restoreBackupFromUri(
        context: Context,
        userId: String,
        sourceUri: Uri
    ): Result<RestorePackageSummary> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val tempFile = File(appCtx.cacheDir, "uchat_import_${System.currentTimeMillis()}.uchatbak")
        try {
            _opProgress.value = BackupOperationProgress(
                active = true,
                isRestore = true,
                statusLabel = "Reading encrypted backup file...",
                progress = 0.30f
            )
            appCtx.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempFile).use { out ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("Unable to open the selected backup file.")

            _opProgress.value = BackupOperationProgress(
                active = true,
                isRestore = true,
                statusLabel = "Decrypting and restoring chats...",
                progress = 0.72f
            )
            val restored = UChatBackupArchive.restoreEncryptedBackup(
                context = appCtx,
                userId = userId,
                encryptedFile = tempFile
            ).getOrThrow()

            ChatBackupPreferences.recordBackupError(appCtx, userId, null)
            Result.success(restored)
        } catch (e: Exception) {
            ChatBackupPreferences.recordBackupError(appCtx, userId, e.message ?: "Restore failed")
            Result.failure(e)
        } finally {
            _opProgress.value = BackupOperationProgress()
            runCatching { tempFile.delete() }
        }
    }
}
