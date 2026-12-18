package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// UChat Dark / OLED Design System Tokens
val UChatBlack = Color(0xFF000000)
val UChatDarkChatCanvas = Color(0xFF070B0E)
val UChatSurfaceSecondary = Color(0xFF101215)
val UChatCardSurface = Color(0xFF171A1F)
val UChatElevatedSurface = Color(0xFF20242A)
val UChatIncomingBubble = Color(0xFF1C2228)
val UChatIncomingBubbleBorderDark = Color(0xFF2A323B)
val UChatOutgoingBubble = Color(0xFF0E3B2B)
val UChatOutgoingBubbleBorder = Color(0xFF1A5E44)
val UChatDivider = Color(0xFF262B31)

// UChat Crisp Light Mode Design System Tokens (Default)
val UChatLightBackground = Color(0xFFF6F8FA)
val UChatLightChatCanvas = Color(0xFFEFECE6)
val UChatLightSurface = Color(0xFFFFFFFF)
val UChatLightCardSurface = Color(0xFFF0F3F7)
val UChatLightElevatedSurface = Color(0xFFE6ECF2)
val UChatLightIncomingBubble = Color(0xFFFFFFFF)
val UChatLightIncomingBubbleBorder = Color(0xFFE1E6EC)
val UChatLightDivider = Color(0xFFE2E7EE)
val UChatLightTextPrimary = Color(0xFF111B21)
val UChatLightTextSecondary = Color(0xFF54656F)

val UChatPrimaryGreen = Color(0xFF25D366)
val UChatSecondaryTeal = Color(0xFF128C7E)
val UChatTextPrimary = Color(0xFFFFFFFF)
val UChatTextSecondary = Color(0xFFA0A8B0)
val UChatTextTertiary = Color(0xFF6E7781)
val UChatReadBlue = Color(0xFF25A5E8)
val UChatMissedRed = Color(0xFFE53935)
val UChatAmber = Color(0xFFFFB300)

data class AccentPreset(
    val name: String,
    val hex: String,
    val primary: Color,
    val lightPrimary: Color,
    val secondary: Color,
    val outgoingBubble: Color,
    val lightOutgoingBubble: Color,
    val lightOutgoingBubbleBorder: Color
)

val UChatAccentPresets = listOf(
    AccentPreset(
        name = "Emerald",
        hex = "#25D366",
        primary = Color(0xFF25D366),
        lightPrimary = Color(0xFF16A34A),
        secondary = Color(0xFF128C7E),
        outgoingBubble = Color(0xFF0E3B2B),
        lightOutgoingBubble = Color(0xFFD9FDD3),
        lightOutgoingBubbleBorder = Color(0xFFB7EBB1)
    ),
    AccentPreset(
        name = "Ocean Teal",
        hex = "#00BFA5",
        primary = Color(0xFF00BFA5),
        lightPrimary = Color(0xFF00897B),
        secondary = Color(0xFF00796B),
        outgoingBubble = Color(0xFF0A3631),
        lightOutgoingBubble = Color(0xFFD2F7F0),
        lightOutgoingBubbleBorder = Color(0xFFACE6DB)
    ),
    AccentPreset(
        name = "Sky Cyan",
        hex = "#29B6F6",
        primary = Color(0xFF29B6F6),
        lightPrimary = Color(0xFF0288D1),
        secondary = Color(0xFF0277BD),
        outgoingBubble = Color(0xFF0D2E42),
        lightOutgoingBubble = Color(0xFFD6F0FF),
        lightOutgoingBubbleBorder = Color(0xFFB3DFFA)
    ),
    AccentPreset(
        name = "Violet Pulse",
        hex = "#9D6BFF",
        primary = Color(0xFF9D6BFF),
        lightPrimary = Color(0xFF7C3AED),
        secondary = Color(0xFF6200EA),
        outgoingBubble = Color(0xFF261847),
        lightOutgoingBubble = Color(0xFFECE2FF),
        lightOutgoingBubbleBorder = Color(0xFFD4C2FA)
    ),
    AccentPreset(
        name = "Solar Amber",
        hex = "#FFB300",
        primary = Color(0xFFFFB300),
        lightPrimary = Color(0xFFD97706),
        secondary = Color(0xFFEF6C00),
        outgoingBubble = Color(0xFF3A2A08),
        lightOutgoingBubble = Color(0xFFFFF1CC),
        lightOutgoingBubbleBorder = Color(0xFFF7DC99)
    )
)

val UChatIconAccentPresets = listOf(
    AccentPreset(
        name = "Aqua Sapphire",
        hex = "#38E5DC",
        primary = Color(0xFF38E5DC),
        lightPrimary = Color(0xFF0891B2),
        secondary = Color(0xFF1E5799),
        outgoingBubble = Color(0xFF0D2F40),
        lightOutgoingBubble = Color(0xFFD4F8F6),
        lightOutgoingBubbleBorder = Color(0xFFAEEBE6)
    ),
    AccentPreset(
        name = "Blush Violet",
        hex = "#C75CFF",
        primary = Color(0xFFC75CFF),
        lightPrimary = Color(0xFF9333EA),
        secondary = Color(0xFF8C1EFF),
        outgoingBubble = Color(0xFF2D1247),
        lightOutgoingBubble = Color(0xFFF4E0FF),
        lightOutgoingBubbleBorder = Color(0xFFE2BEFA)
    ),
    AccentPreset(
        name = "Arctic Noir",
        hex = "#7AA7FF",
        primary = Color(0xFF7AA7FF),
        lightPrimary = Color(0xFF2563EB),
        secondary = Color(0xFF4267B2),
        outgoingBubble = Color(0xFF16243D),
        lightOutgoingBubble = Color(0xFFDCE9FF),
        lightOutgoingBubbleBorder = Color(0xFFBDD4FA)
    ),
    AccentPreset(
        name = "Mint Burgundy",
        hex = "#8CE07F",
        primary = Color(0xFF8CE07F),
        lightPrimary = Color(0xFF2E8B57),
        secondary = Color(0xFF8E304B),
        outgoingBubble = Color(0xFF381624),
        lightOutgoingBubble = Color(0xFFE0F7DC),
        lightOutgoingBubbleBorder = Color(0xFFBEE8B7)
    ),
    AccentPreset(
        name = "Peach Teal",
        hex = "#FF9A5A",
        primary = Color(0xFFFF9A5A),
        lightPrimary = Color(0xFFEA580C),
        secondary = Color(0xFF0D6B6D),
        outgoingBubble = Color(0xFF0D3335),
        lightOutgoingBubble = Color(0xFFFFE9D6),
        lightOutgoingBubbleBorder = Color(0xFFFCD0AD)
    ),
    AccentPreset(
        name = "Lemon Fuchsia",
        hex = "#F5389B",
        primary = Color(0xFFF5389B),
        lightPrimary = Color(0xFFDB2777),
        secondary = Color(0xFFF5D547),
        outgoingBubble = Color(0xFF3E122C),
        lightOutgoingBubble = Color(0xFFFFDCF0),
        lightOutgoingBubbleBorder = Color(0xFFFAB9DC)
    ),
    AccentPreset(
        name = "Christmas Crimson",
        hex = "#E53935",
        primary = Color(0xFFFF4D4F),
        lightPrimary = Color(0xFFD10102),
        secondary = Color(0xFF0E7C5B),
        outgoingBubble = Color(0xFF3C1214),
        lightOutgoingBubble = Color(0xFFFFE5E5),
        lightOutgoingBubbleBorder = Color(0xFFFFBABA)
    )
)

fun accentPresetForHex(hex: String): AccentPreset =
    (UChatAccentPresets + UChatIconAccentPresets)
        .firstOrNull { it.hex.equals(hex, ignoreCase = true) }
        ?: UChatAccentPresets.first()
