package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.ui.theme.LocalUChatColors

/**
 * Renders the clean, logo-free monoline doodle wallpaper seamlessly across BOTH
 * Light Mode and Dark Mode using a luminance-to-alpha ColorMatrix so the pitch-black
 * image background becomes 100% transparent and only the crisp doodle strokes appear
 * softly tinted over the active chat canvas.
 */
@Composable
fun ChatDoodleBackground(
    modifier: Modifier = Modifier,
    patternAlpha: Float? = null,
    canvasColor: Color = LocalUChatColors.current.chatCanvasBackground
) {
    val extended = LocalUChatColors.current
    val isDark = extended.isDarkTheme
    val resolvedAlpha = patternAlpha ?: if (isDark) 0.16f else 0.12f

    val strokeColor = if (isDark) {
        lerp(
            start = MaterialTheme.colorScheme.onBackground,
            stop = MaterialTheme.colorScheme.primary,
            fraction = 0.25f
        )
    } else {
        lerp(
            start = MaterialTheme.colorScheme.onSurfaceVariant,
            stop = MaterialTheme.colorScheme.primary,
            fraction = 0.22f
        )
    }

    val colorFilter = remember(strokeColor, resolvedAlpha) {
        val r = strokeColor.red * 255f
        val g = strokeColor.green * 255f
        val b = strokeColor.blue * 255f
        val lumScale = resolvedAlpha / 3f
        val matrix = ColorMatrix(
            floatArrayOf(
                0f, 0f, 0f, 0f, r,
                0f, 0f, 0f, 0f, g,
                0f, 0f, 0f, 0f, b,
                lumScale, lumScale, lumScale, 0f, 0f
            )
        )
        ColorFilter.colorMatrix(matrix)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvasColor)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_chat_wallpaper_doodle_v2),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            modifier = Modifier.fillMaxSize()
        )
    }
}
