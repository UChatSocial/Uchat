package com.example.data.backup

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

private const val BACKUP_WORK_TAG = "ChatBackupWorker"
private const val UNIQUE_BACKUP_WORK_NAME = "uchat_google_drive_periodic_backup"

/**
 * Background WorkManager worker that automatically runs Daily, Weekly (default), or Monthly
 * encrypted Google Drive chat backups when Google Drive access has been authorized.
 */
class ChatBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val userId = ChatBackupPreferences.getActiveUserId(applicationContext)
        if (userId.isBlank()) return Result.success()

        val config = ChatBackupPreferences.loadForUser(applicationContext, userId)
        if (config.frequency == BackupFrequency.MANUAL) return Result.success()

        val minElapsedMs = (config.frequency.intervalHours * 3600_000L * 0.80).toLong()
        if (config.lastBackupAtMs > 0L && (System.currentTimeMillis() - config.lastBackupAtMs) < minElapsedMs) {
            return Result.success()
        }

        val token = GoogleDriveBackupClient.trySilentAccessToken(applicationContext)
        if (token.isNullOrBlank()) {
            Log.d(BACKUP_WORK_TAG, "Skipping auto-backup: Google Drive not authorized yet")
            return Result.success()
        }

        val res = ChatBackupCoordinator.performBackup(applicationContext, userId, token)
        return if (res.isSuccess) {
            Result.success()
        } else {
            val msg = res.exceptionOrNull()?.message.orEmpty()
            if (msg.contains("expired", ignoreCase = true) || msg.contains("full", ignoreCase = true)) {
                Result.success()
            } else {
                Result.retry()
            }
        }
    }
}

object ChatBackupScheduler {
    fun syncSchedule(context: Context, userId: String) {
        val appCtx = context.applicationContext
        val config = ChatBackupPreferences.loadForUser(appCtx, userId)
        val workManager = runCatching { WorkManager.getInstance(appCtx) }.getOrNull() ?: return

        if (config.frequency == BackupFrequency.MANUAL || userId.isBlank()) {
            workManager.cancelUniqueWork(UNIQUE_BACKUP_WORK_NAME)
            return
        }

        val networkType = if (config.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(networkType)
            .setRequiresBatteryNotLow(true)
            .build()

        val intervalHours = config.frequency.intervalHours.coerceAtLeast(24L)
        val request = PeriodicWorkRequestBuilder<ChatBackupWorker>(
            intervalHours,
            TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .addTag(BACKUP_WORK_TAG)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_BACKUP_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
