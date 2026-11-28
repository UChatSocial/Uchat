package com.example.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface InstallStatusEvent {
    data object PendingUserConfirmation : InstallStatusEvent
    data object Succeeded : InstallStatusEvent
    data object AbortedByUser : InstallStatusEvent
    data class Failed(
        val statusCode: Int,
        val message: String,
        val isSignatureConflict: Boolean = false,
        val shouldFallbackToSystemInstaller: Boolean = false
    ) : InstallStatusEvent
}

/**
 * Receives Android PackageInstaller session results for in-place background APK updates.
 */
class AppUpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null || intent.action != ACTION_INSTALL_STATUS) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val rawMsg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java
                )
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching {
                        context.startActivity(confirmIntent)
                        _events.tryEmit(InstallStatusEvent.PendingUserConfirmation)
                    }.onFailure { err ->
                        Log.e(TAG, "Failed to launch system install confirmation", err)
                        _events.tryEmit(
                            InstallStatusEvent.Failed(
                                statusCode = status,
                                message = "Switching to Android system installer...",
                                shouldFallbackToSystemInstaller = true
                            )
                        )
                    }
                } else {
                    _events.tryEmit(
                        InstallStatusEvent.Failed(
                            statusCode = status,
                            message = "Switching to Android system installer...",
                            shouldFallbackToSystemInstaller = true
                        )
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                _events.tryEmit(InstallStatusEvent.Succeeded)
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                _events.tryEmit(InstallStatusEvent.AbortedByUser)
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                _events.tryEmit(
                    InstallStatusEvent.Failed(
                        statusCode = status,
                        message = "This build has a different signing key than your currently installed copy. Uninstall the old copy once; every update after that will install automatically in place.",
                        isSignatureConflict = true
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                _events.tryEmit(
                    InstallStatusEvent.Failed(
                        statusCode = status,
                        message = "Not enough free storage space to install the update."
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                _events.tryEmit(
                    InstallStatusEvent.Failed(
                        statusCode = status,
                        message = "This update package is incompatible with your device."
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_INVALID -> {
                _events.tryEmit(
                    InstallStatusEvent.Failed(
                        statusCode = status,
                        message = "Downloaded update package appeared invalid or older than the installed version."
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_BLOCKED -> {
                Log.w(TAG, "PackageInstaller blocked ($rawMsg) — requesting FileProvider system installer fallback")
                _events.tryEmit(
                    InstallStatusEvent.Failed(
                        statusCode = status,
                        message = rawMsg.ifBlank { "Installer session blocked by device policy." },
                        shouldFallbackToSystemInstaller = true
                    )
                )
            }

            else -> {
                val lower = rawMsg.lowercase()
                val needsFallback = lower.contains("permission denied") ||
                    lower.contains("install_failed_internal_error") ||
                    lower.contains("not allowed") ||
                    lower.contains("user_restricted") ||
                    status == PackageInstaller.STATUS_FAILURE
                if (needsFallback) {
                    Log.w(TAG, "PackageInstaller failed ($status: $rawMsg) — requesting FileProvider system installer fallback")
                }
                val msg = rawMsg.ifBlank { "Update installation failed (code $status)." }
                _events.tryEmit(
                    InstallStatusEvent.Failed(
                        statusCode = status,
                        message = msg,
                        shouldFallbackToSystemInstaller = needsFallback
                    )
                )
            }
        }
    }

    companion object {
        private const val TAG = "UChatUpdateInstaller"
        const val ACTION_INSTALL_STATUS = "com.example.data.update.ACTION_INSTALL_STATUS"

        private val _events = MutableSharedFlow<InstallStatusEvent>(extraBufferCapacity = 8)
        val events: SharedFlow<InstallStatusEvent> = _events.asSharedFlow()
    }
}
