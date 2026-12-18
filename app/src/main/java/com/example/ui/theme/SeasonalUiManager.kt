package com.example.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds globally controlled seasonal UI flags (synced from Supabase & cached locally).
 */
object SeasonalUiManager {
    private const val PREFS_NAME = "uchat_seasonal_ui_prefs"
    private const val KEY_CHRISTMAS_HEADER = "christmas_header_enabled"

    @Volatile
    private var appContext: Context? = null

    private val _christmasHeaderEnabled = MutableStateFlow(true)
    val christmasHeaderEnabled: StateFlow<Boolean> = _christmasHeaderEnabled.asStateFlow()

    fun initialize(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _christmasHeaderEnabled.value = prefs.getBoolean(KEY_CHRISTMAS_HEADER, true)
    }

    fun setChristmasHeaderEnabled(enabled: Boolean, context: Context? = null) {
        _christmasHeaderEnabled.value = enabled
        val ctx = context?.applicationContext ?: appContext ?: return
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CHRISTMAS_HEADER, enabled)
            .apply()
    }
}
