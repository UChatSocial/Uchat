package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.media.MediaUtils
import com.example.ui.theme.AppLogoBrandingManager

/**
 * Renders the active global Default UChat Logo:
 * displays the Admin-uploaded custom logo (e.g., for special occasions) whenever set,
 * or falls back cleanly to the built-in original UChat drawable logo.
 */
@Composable
fun UChatBrandLogo(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    defaultScale: ContentScale = ContentScale.Fit,
    customScale: ContentScale = ContentScale.Crop,
    fallbackRes: Int = R.drawable.ic_launcher_foreground,
    forceOriginalDefault: Boolean = false
) {
    val branding by AppLogoBrandingManager.branding.collectAsStateWithLifecycle()
    val remoteUrl = if (forceOriginalDefault) null else branding.logoUrl?.trim()?.ifBlank { null }

    if (remoteUrl == null) {
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            contentScale = defaultScale,
            modifier = modifier
        )
    } else if (remoteUrl.startsWith("data:", ignoreCase = true)) {
        val decoded = remember(remoteUrl) { MediaUtils.decodeBase64ToImageBitmap(remoteUrl) }
        if (decoded != null) {
            Image(
                bitmap = decoded,
                contentDescription = contentDescription,
                contentScale = customScale,
                modifier = modifier
            )
        } else {
            Image(
                painter = painterResource(id = fallbackRes),
                contentDescription = contentDescription,
                contentScale = defaultScale,
                modifier = modifier
            )
        }
    } else {
        val context = LocalContext.current
        val request = remember(remoteUrl, fallbackRes) {
            ImageRequest.Builder(context)
                .data(remoteUrl)
                .crossfade(false)
                .placeholder(fallbackRes)
                .error(fallbackRes)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = customScale,
            modifier = modifier
        )
    }
}
