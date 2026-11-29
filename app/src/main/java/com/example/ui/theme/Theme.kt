package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle

data class UChatExtendedColors(
    val isDarkTheme: Boolean = false,
    val chatCanvasBackground: Color = UChatLightChatCanvas,
    val outgoingBubble: Color = Color(0xFFD9FDD3),
    val outgoingBubbleBorder: Color = Color(0xFFB7EBB1),
    val onOutgoingBubble: Color = UChatLightTextPrimary,
    val incomingBubble: Color = UChatLightIncomingBubble,
    val incomingBubbleBorder: Color = UChatLightIncomingBubbleBorder,
    val onIncomingBubble: Color = UChatLightTextPrimary,
    val readTickBlue: Color = UChatReadBlue,
    val missedRed: Color = UChatMissedRed,
    val divider: Color = UChatLightDivider,
    val cardSurface: Color = UChatLightCardSurface,
    val secondaryBackground: Color = UChatLightSurface
)

val LocalUChatColors = staticCompositionLocalOf { UChatExtendedColors() }

private val UChatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun UChatTheme(
    accentHex: String = "#25D366",
    fontScale: Float = 1.0f,
    themeModeOverride: ThemeMode? = null,
    forceLightStatusBars: Boolean? = null,
    content: @Composable () -> Unit
) {
    val savedMode by ThemeModeManager.themeMode.collectAsStateWithLifecycle()
    val currentLanguage by AppLanguageManager.language.collectAsStateWithLifecycle()
    val effectiveMode = themeModeOverride ?: savedMode
    val isDark = when (effectiveMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val preset = accentPresetForHex(accentHex)

    val view = LocalView.current
    if (!view.isInEditMode) {
        val useDarkStatusIcons = forceLightStatusBars ?: !isDark
        val useDarkNavIcons = forceLightStatusBars ?: !isDark
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = useDarkStatusIcons
                controller.isAppearanceLightNavigationBars = useDarkNavIcons
            }
        }
    }

    val colorScheme = if (isDark) {
        val onPrimaryColor = if (preset.primary.luminance() > 0.45f) UChatBlack else UChatTextPrimary
        darkColorScheme(
            primary = preset.primary,
            onPrimary = onPrimaryColor,
            primaryContainer = preset.outgoingBubble,
            onPrimaryContainer = UChatTextPrimary,
            secondary = preset.secondary,
            onSecondary = UChatTextPrimary,
            secondaryContainer = UChatElevatedSurface,
            onSecondaryContainer = UChatTextPrimary,
            tertiary = UChatReadBlue,
            onTertiary = UChatBlack,
            background = UChatBlack,
            onBackground = UChatTextPrimary,
            surface = UChatSurfaceSecondary,
            onSurface = UChatTextPrimary,
            surfaceVariant = UChatCardSurface,
            onSurfaceVariant = UChatTextSecondary,
            surfaceContainerLowest = UChatBlack,
            surfaceContainerLow = UChatSurfaceSecondary,
            surfaceContainer = UChatCardSurface,
            surfaceContainerHigh = UChatElevatedSurface,
            surfaceContainerHighest = Color(0xFF282C33),
            outline = UChatDivider,
            outlineVariant = Color(0xFF1E2228),
            error = Color(0xFFFF453A),
            onError = UChatTextPrimary
        )
    } else {
        val lightPrimary = preset.lightPrimary
        val onPrimaryColor = if (lightPrimary.luminance() > 0.55f) UChatLightTextPrimary else Color.White
        lightColorScheme(
            primary = lightPrimary,
            onPrimary = onPrimaryColor,
            primaryContainer = preset.lightOutgoingBubble,
            onPrimaryContainer = UChatLightTextPrimary,
            secondary = preset.secondary,
            onSecondary = Color.White,
            secondaryContainer = UChatLightElevatedSurface,
            onSecondaryContainer = UChatLightTextPrimary,
            tertiary = UChatReadBlue,
            onTertiary = Color.White,
            background = UChatLightBackground,
            onBackground = UChatLightTextPrimary,
            surface = UChatLightSurface,
            onSurface = UChatLightTextPrimary,
            surfaceVariant = UChatLightCardSurface,
            onSurfaceVariant = UChatLightTextSecondary,
            surfaceContainerLowest = UChatLightSurface,
            surfaceContainerLow = UChatLightBackground,
            surfaceContainer = UChatLightCardSurface,
            surfaceContainerHigh = UChatLightElevatedSurface,
            surfaceContainerHighest = Color(0xFFDCE3EC),
            outline = UChatLightDivider,
            outlineVariant = Color(0xFFEBF0F5),
            error = UChatMissedRed,
            onError = Color.White
        )
    }

    val extended = if (isDark) {
        UChatExtendedColors(
            isDarkTheme = true,
            chatCanvasBackground = UChatDarkChatCanvas,
            outgoingBubble = preset.outgoingBubble,
            outgoingBubbleBorder = preset.primary.copy(alpha = 0.28f),
            onOutgoingBubble = UChatTextPrimary,
            incomingBubble = UChatIncomingBubble,
            incomingBubbleBorder = UChatIncomingBubbleBorderDark,
            onIncomingBubble = UChatTextPrimary,
            readTickBlue = UChatReadBlue,
            missedRed = Color(0xFFFF453A),
            divider = UChatDivider,
            cardSurface = UChatCardSurface,
            secondaryBackground = UChatSurfaceSecondary
        )
    } else {
        UChatExtendedColors(
            isDarkTheme = false,
            chatCanvasBackground = UChatLightChatCanvas,
            outgoingBubble = preset.lightOutgoingBubble,
            outgoingBubbleBorder = preset.lightOutgoingBubbleBorder,
            onOutgoingBubble = UChatLightTextPrimary,
            incomingBubble = UChatLightIncomingBubble,
            incomingBubbleBorder = UChatLightIncomingBubbleBorder,
            onIncomingBubble = UChatLightTextPrimary,
            readTickBlue = UChatReadBlue,
            missedRed = UChatMissedRed,
            divider = UChatLightDivider,
            cardSurface = UChatLightCardSurface,
            secondaryBackground = UChatLightSurface
        )
    }

    val localizedStrings = stringsForLanguage(currentLanguage)

    CompositionLocalProvider(
        LocalUChatColors provides extended,
        LocalAppStrings provides localizedStrings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildUChatTypography(fontScale),
            shapes = UChatShapes,
            content = content
        )
    }
}
