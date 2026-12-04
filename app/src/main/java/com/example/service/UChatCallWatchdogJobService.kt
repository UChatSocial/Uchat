package com.example.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.data.supabase.SupabaseConfig

private const val WATCHDOG_TAG = "UChatCallWatchdog"
private const val JOB_ID_CALL_WATCHDOG = 79001

/**
 * System-persisted JobService that wakes UChat whenever internet is available or after
 * the app is swiped away from Recents so incoming WhatsApp-style voice/video calls and
 * real-time messages continue arriving reliably on all devices.
 */
class UChatCallWatchdogJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        runCatching {
            if (SupabaseConfig.isConfigured) {
                UChatRealtimeService.start(applicationContext)
            }
            scheduleWatchdog(applicationContext, delayMs = 8_000L)
        }.onFailure { e ->
            Log.w(WATCHDOG_TAG, "Watchdog job error: ${e.message}")
        }
        jobFinished(params, false)
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        scheduleWatchdog(applicationContext, delayMs = 3_000L)
        return true
    }

    companion object {
        fun scheduleWatchdog(context: Context, delayMs: Long = 5_000L) {
            if (!SupabaseConfig.isConfigured) return
            runCatching {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                val component = ComponentName(context, UChatCallWatchdogJobService::class.java)
                val minLatency = delayMs.coerceAtLeast(1_000L)
                val maxDeadline = (minLatency + 6_000L).coerceAtLeast(3_000L)
                val jobInfo = JobInfo.Builder(JOB_ID_CALL_WATCHDOG, component)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setMinimumLatency(minLatency)
                    .setOverrideDeadline(maxDeadline)
                    .setPersisted(true)
                    .build()
                scheduler.schedule(jobInfo)
            }.onFailure { e ->
                Log.w(WATCHDOG_TAG, "Unable to schedule call watchdog job: ${e.message}")
            }
        }

        fun scheduleImmediateRevival(context: Context) {
            scheduleWatchdog(context, delayMs = 1_000L)
        }

        fun cancelWatchdog(context: Context) {
            runCatching {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                scheduler.cancel(JOB_ID_CALL_WATCHDOG)
            }
        }
    }
}
