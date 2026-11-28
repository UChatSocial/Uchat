package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R

/**
 * Renders the dense, monoline WhatsApp/Telegram-style chat doodle wallpaper
 * softly tinted with the active theme's primary accent over the dark background.
 */
@Composable
fun ChatDoodleBackground(
    modifier: Modifier = Modifier,
    patternAlpha: Float = 0.22f
) {
    val lineTint = lerp(
        start = MaterialTheme.colorScheme.onBackground,
        stop = MaterialTheme.colorScheme.primary,
        fraction = 0.25f
    )
    Image(
        painter = painterResource(id = R.drawable.img_chat_wallpaper_doodle),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = ColorFilter.tint(lineTint, BlendMode.Modulate),
        modifier = modifier
            .fillMaxSize()
            .alpha(patternAlpha)
    )
}
