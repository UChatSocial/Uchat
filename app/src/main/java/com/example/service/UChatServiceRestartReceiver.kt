package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

private const val RESTART_TAG = "UChatRestartRcvr"

/**
 * Restarts [UChatRealtimeService] after device boot, app updates, or when the user swipes
 * UChat away from Recents so incoming voice/video calls and messages keep arriving reliably.
 */
class UChatServiceRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            ACTION_RESTART_REALTIME_SERVICE -> {
                Log.d(RESTART_TAG, "Restarting UChatRealtimeService on action=$action")
                UChatRealtimeService.start(context.applicationContext)
            }
        }
    }

    companion object {
        const val ACTION_RESTART_REALTIME_SERVICE = "com.example.action.RESTART_REALTIME_SERVICE"
    }
}
