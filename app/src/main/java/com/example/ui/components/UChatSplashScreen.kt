package com.example.ui.components

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppIconManager
import com.example.ui.theme.AppLogoBrandingManager
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemeModeManager
import com.example.ui.theme.UChatAppIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SplashLogoBgDefault = Color(0xFF0B2418)

/**
 * Single universal branded splash screen rendered consistently across every Android device:
 * pure Black background in Dark app theme or pure White background in Light app theme,
 * with centered UChat logo and bold "UChat" wordmark text.
 */
@Composable
fun UChatSplashOverlay(
    isAppReady: Boolean,
    onFinished: () -> Unit
) {
    val activeAppIcon by AppIconManager.currentIcon.collectAsStateWithLifecycle()
    val branding by AppLogoBrandingManager.branding.collectAsStateWithLifecycle()
    val themeMode by ThemeModeManager.themeMode.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val backgroundColor = if (isDarkTheme) Color.Black else Color.White
    val titleColor = if (isDarkTheme) Color.White else Color.Black
    val logoBorderColor = if (isDarkTheme) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }

    val view = LocalView.current

    // Keep status and navigation bar icons cleanly contrasted against pure Black/White splash
    DisposableEffect(view, isDarkTheme) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = !isDarkTheme
        controller?.isAppearanceLightNavigationBars = !isDarkTheme
        onDispose {
            if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
            if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
        }
    }

    val containerAlpha = remember { Animatable(1f) }
    val contentAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.92f) }

    LaunchedEffect(Unit) {
        launch {
            contentAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
            )
        }
    }

    LaunchedEffect(isAppReady) {
        if (!isAppReady) return@LaunchedEffect
        delay(420L)
        containerAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = containerAlpha.value }
            .background(backgroundColor)
            .testTag("uchat_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer { alpha = contentAlpha.value }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(104.dp)
                    .graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                    }
                    .shadow(
                        elevation = if (isDarkTheme) 0.dp else 12.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = Color.Black.copy(alpha = 0.14f),
                        spotColor = Color.Black.copy(alpha = 0.14f)
                    )
                    .clip(RoundedCornerShape(28.dp))
                    .background(SplashLogoBgDefault)
                    .border(
                        width = 1.dp,
                        color = logoBorderColor,
                        shape = RoundedCornerShape(28.dp)
                    )
            ) {
                if (activeAppIcon == UChatAppIcon.DEFAULT) {
                    val hasCustomDefault = !branding.logoUrl.isNullOrBlank()
                    UChatBrandLogo(
                        contentDescription = stringResource(R.string.app_name),
                        defaultScale = ContentScale.Fit,
                        customScale = ContentScale.Crop,
                        modifier = if (hasCustomDefault) Modifier.fillMaxSize() else Modifier.size(96.dp)
                    )
                } else {
                    Image(
                        painter = painterResource(id = activeAppIcon.previewRes),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.app_name),
                color = titleColor,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp
            )
        }
    }
}
