package com.example.util

import android.content.Context
import android.util.Log

/**
 * Lightweight uncaught-exception recorder so real-device crashes can be diagnosed immediately
 * on next launch. Never swallows exceptions or alters normal process termination.
 */
object CrashLogger {
    private const val PREFS_NAME = "uchat_crash_logger"
    private const val KEY_LAST_CRASH = "last_crash_trace"
    private const val TAG = "UChatCrash"
    private const val MAX_TRACE_CHARS = 3500

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appCtx = context.applicationContext
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val stack = Log.getStackTraceString(throwable)
                    val summary = buildString {
                        append("Thread: ").append(thread.name).append('\n')
                        append("Exception: ").append(throwable.javaClass.name)
                        val msg = throwable.message
                        if (!msg.isNullOrBlank()) {
                            append(": ").append(msg)
                        }
                        append("\n\n")
                        append(stack)
                    }.take(MAX_TRACE_CHARS)
                    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_LAST_CRASH, summary)
                        .commit()
                    Log.e(TAG, summary)
                }
                previousHandler?.uncaughtException(thread, throwable)
            }
            installed = true
        }
    }

    fun getPendingCrash(context: Context): String? {
        return runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAST_CRASH, null)
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun clearPendingCrash(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LAST_CRASH)
                .apply()
        }
    }
}
