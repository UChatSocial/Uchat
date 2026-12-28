package com.example.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class UChatAppIcon(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val aliasClassName: String,
    @DrawableRes val previewRes: Int,
    val accentHex: String,
    val highlightColor: Color
) {
    DEFAULT(
        id = "default",
        displayName = "Default",
        subtitle = "Classic Emerald",
        aliasClassName = "com.example.LauncherDefault",
        previewRes = R.drawable.logo_default,
        accentHex = "#25D366",
        highlightColor = Color(0xFF25D366)
    ),
    AQUA_SAPPHIRE(
        id = "aqua_sapphire",
        displayName = "Aqua Sapphire",
        subtitle = "Aqua & Deep Blue",
        aliasClassName = "com.example.LauncherAquaSapphire",
        previewRes = R.drawable.logo_aqua_sapphire,
        accentHex = "#38E5DC",
        highlightColor = Color(0xFF38E5DC)
    ),
    BLUSH_VIOLET(
        id = "blush_violet",
        displayName = "Blush Violet",
        subtitle = "Blush & Electric Violet",
        aliasClassName = "com.example.LauncherBlushViolet",
        previewRes = R.drawable.logo_blush_violet,
        accentHex = "#C75CFF",
        highlightColor = Color(0xFFC75CFF)
    ),
    ARCTIC_NOIR(
        id = "arctic_noir",
        displayName = "Arctic Noir",
        subtitle = "Glacier Blue & Noir",
        aliasClassName = "com.example.LauncherArcticNoir",
        previewRes = R.drawable.logo_arctic_noir,
        accentHex = "#7AA7FF",
        highlightColor = Color(0xFF7AA7FF)
    ),
    MINT_BURGUNDY(
        id = "mint_burgundy",
        displayName = "Mint Burgundy",
        subtitle = "Fresh Mint & Wine",
        aliasClassName = "com.example.LauncherMintBurgundy",
        previewRes = R.drawable.logo_mint_burgundy,
        accentHex = "#8CE07F",
        highlightColor = Color(0xFF8CE07F)
    ),
    PEACH_TEAL(
        id = "peach_teal",
        displayName = "Peach Teal",
        subtitle = "Warm Peach & Teal",
        aliasClassName = "com.example.LauncherPeachTeal",
        previewRes = R.drawable.logo_peach_teal,
        accentHex = "#FF9A5A",
        highlightColor = Color(0xFFFF9A5A)
    ),
    LEMON_FUCHSIA(
        id = "lemon_fuchsia",
        displayName = "Lemon Fuchsia",
        subtitle = "Sunlit Gold & Fuchsia",
        aliasClassName = "com.example.LauncherLemonFuchsia",
        previewRes = R.drawable.logo_lemon_fuchsia,
        accentHex = "#F5389B",
        highlightColor = Color(0xFFF5389B)
    ),
    CHRISTMAS(
        id = "christmas",
        displayName = "Christmas",
        subtitle = "Festive Santa Red",
        aliasClassName = "com.example.LauncherChristmas",
        previewRes = R.drawable.logo_christmas,
        accentHex = "#E53935",
        highlightColor = Color(0xFFFF4D4F)
    );

    companion object {
        val pickerEntries: List<UChatAppIcon>
            get() = entries.filter { it != CHRISTMAS }

        fun fromId(id: String?): UChatAppIcon {
            val found = entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT
            return if (found == CHRISTMAS) DEFAULT else found
        }
    }
}

object AppIconManager {
    private const val PREFS_NAME = "uchat_app_icon_prefs"
    private const val KEY_SELECTED_ICON = "selected_icon_id"
    private const val KEY_SYNC_ACCENT = "sync_accent_with_icon"

    private val _currentIcon = MutableStateFlow(UChatAppIcon.DEFAULT)
    val currentIcon: StateFlow<UChatAppIcon> = _currentIcon.asStateFlow()

    private val _syncAccentWithIcon = MutableStateFlow(true)
    val syncAccentWithIcon: StateFlow<Boolean> = _syncAccentWithIcon.asStateFlow()

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _syncAccentWithIcon.value = prefs.getBoolean(KEY_SYNC_ACCENT, true)
        val savedId = prefs.getString(KEY_SELECTED_ICON, null)
        val resolved = UChatAppIcon.fromId(savedId)
        _currentIcon.value = resolved
        if (savedId.equals(UChatAppIcon.CHRISTMAS.id, ignoreCase = true)) {
            selectIcon(appContext, UChatAppIcon.DEFAULT)
        }
    }

    /**
     * Reconciles the active launcher alias with PackageManager off the main thread
     * so cold launch stays fast on older devices.
     */
    fun syncFromPackageManager(context: Context) {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val pkg = appContext.packageName
        val enabledFromSystem = UChatAppIcon.entries.firstOrNull { icon ->
            val state = runCatching {
                pm.getComponentEnabledSetting(ComponentName(pkg, icon.aliasClassName))
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        if (enabledFromSystem == UChatAppIcon.CHRISTMAS) {
            selectIcon(appContext, UChatAppIcon.DEFAULT)
            return
        }
        if (enabledFromSystem != null && enabledFromSystem != _currentIcon.value) {
            _currentIcon.value = enabledFromSystem
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SELECTED_ICON, enabledFromSystem.id)
                .apply()
        }
    }

    fun setSyncAccentWithIcon(context: Context, enabled: Boolean) {
        _syncAccentWithIcon.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SYNC_ACCENT, enabled)
            .apply()
    }

    fun selectIcon(context: Context, target: UChatAppIcon): Boolean {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val pkg = appContext.packageName

        val switched = runCatching {
            // Enable the newly selected launcher alias FIRST so the app always has an active launcher entry
            pm.setComponentEnabledSetting(
                ComponentName(pkg, target.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            // Then disable all other aliases
            UChatAppIcon.entries.forEach { option ->
                if (option != target) {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkg, option.aliasClassName),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
            true
        }.getOrDefault(false)

        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_ICON, target.id)
            .apply()
        _currentIcon.value = target
        return switched
    }
}
