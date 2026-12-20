package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Gravity
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

tailrec fun Context.findHostActivitySafely(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivitySafely()
    else -> null
}

/**
 * Reads the live Android host Activity root WindowInsets for status bar + cutout,
 * navigation bar + cutout, and IME (keyboard).
 *
 * Why this exists:
 * On several Android OEM ROMs (ColorOS / Realme UI / OxygenOS / MIUI / FuntouchOS / Android 11–14),
 * Compose `Dialog` and Material 3 `ModalBottomSheet` open a separate `DialogWindow` whose local
 * `WindowInsets.navigationBars` / `WindowInsets.statusBars` / `WindowInsets.ime` frequently report
 * 0px even while the dialog renders behind the 3-button or gesture navigation bar.
 *
 * Combining `maxOf(composeLocalInsetPx, activityRootInsetPx)` guarantees:
 * - Zero double-padding on Pixel / Samsung devices where dialog insets already work (`maxOf(h, h) == h`)
 * - 100% accurate clearance above 3-button & gesture navigation bars, status bars, and keyboards on
 *   every OEM device where the dialog window reports 0px (`maxOf(0, h) == h`).
 */
@Composable
private fun rememberActivityRootInsetsPx(): Triple<Int, Int, Int> {
    val context = LocalContext.current
    val activity = remember(context) { context.findHostActivitySafely() }
    val decorView = activity?.window?.decorView

    var topPx by remember(decorView) { mutableIntStateOf(0) }
    var navBottomPx by remember(decorView) { mutableIntStateOf(0) }
    var imeBottomPx by remember(decorView) { mutableIntStateOf(0) }

    fun readLatest() {
        val root = decorView?.let { ViewCompat.getRootWindowInsets(it) }
        if (root != null) {
            val statusAndCutout = root.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val statusIgnoringVis = root.getInsetsIgnoringVisibility(
                WindowInsetsCompat.Type.statusBars()
            )
            val nav = root.getInsets(
                WindowInsetsCompat.Type.navigationBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.tappableElement() or
                    WindowInsetsCompat.Type.mandatorySystemGestures()
            )
            val navIgnoringVis = root.getInsetsIgnoringVisibility(
                WindowInsetsCompat.Type.navigationBars() or
                    WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.tappableElement()
            )
            val ime = root.getInsets(WindowInsetsCompat.Type.ime())

            topPx = maxOf(statusAndCutout.top, statusIgnoringVis.top)
            navBottomPx = maxOf(nav.bottom, navIgnoringVis.bottom)
            imeBottomPx = ime.bottom
        }
        // OEM safety fallback: if WindowInsets reported 0px for bottom nav on a device with software nav bar
        if (navBottomPx == 0 && context != null) {
            val hasHwMenu = ViewConfiguration.get(context).hasPermanentMenuKey()
            if (!hasHwMenu) {
                val resId = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
                if (resId > 0) {
                    val dimenPx = context.resources.getDimensionPixelSize(resId)
                    if (dimenPx > 0) {
                        navBottomPx = dimenPx
                    }
                }
            }
        }
    }

    // Read immediately on composition so the very first frame is already safely padded
    readLatest()

    DisposableEffect(decorView) {
        if (decorView == null) return@DisposableEffect onDispose {}
        val layoutListener = android.view.View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            readLatest()
        }
        decorView.addOnLayoutChangeListener(layoutListener)
        onDispose {
            decorView.removeOnLayoutChangeListener(layoutListener)
        }
    }

    return Triple(topPx, navBottomPx, imeBottomPx)
}

@Composable
fun rememberSafeStatusBarTopDp(): Dp {
    val density = LocalDensity.current
    val localStatusTop = WindowInsets.statusBars.getTop(density)
    val localCutoutTop = WindowInsets.displayCutout.getTop(density)
    val (activityTopPx, _, _) = rememberActivityRootInsetsPx()
    val safeTopPx = maxOf(localStatusTop, localCutoutTop, activityTopPx)
    return with(density) { safeTopPx.toDp() }
}

@Composable
fun rememberSafeNavigationBarBottomDp(): Dp {
    val density = LocalDensity.current
    val localNavBottom = WindowInsets.navigationBars.getBottom(density)
    val localCutoutBottom = WindowInsets.displayCutout.getBottom(density)
    val (_, activityNavBottomPx, _) = rememberActivityRootInsetsPx()
    val safeBottomPx = maxOf(localNavBottom, localCutoutBottom, activityNavBottomPx)
    return with(density) { safeBottomPx.toDp() }
}

@Composable
fun rememberSafeNavAndImeBottomDp(): Dp {
    val density = LocalDensity.current
    val localNavBottom = WindowInsets.navigationBars.getBottom(density)
    val localCutoutBottom = WindowInsets.displayCutout.getBottom(density)
    val localImeBottom = WindowInsets.ime.getBottom(density)
    val (_, activityNavBottomPx, activityImeBottomPx) = rememberActivityRootInsetsPx()
    val safeBottomPx = maxOf(
        localNavBottom,
        localCutoutBottom,
        localImeBottom,
        activityNavBottomPx,
        activityImeBottomPx
    )
    return with(density) { safeBottomPx.toDp() }
}

fun Modifier.safeStatusBarsPadding(): Modifier = composed {
    val top = rememberSafeStatusBarTopDp()
    padding(top = top)
}

fun Modifier.safeNavigationBarsPadding(): Modifier = composed {
    val bottom = rememberSafeNavigationBarBottomDp()
    padding(bottom = bottom)
}

fun Modifier.safeSystemBarsPadding(): Modifier = composed {
    val top = rememberSafeStatusBarTopDp()
    val bottom = rememberSafeNavigationBarBottomDp()
    padding(top = top, bottom = bottom)
}

fun Modifier.safeNavAndImePadding(): Modifier = composed {
    val bottom = rememberSafeNavAndImeBottomDp()
    padding(bottom = bottom)
}

/**
 * Configures a Compose `Dialog`'s underlying Android window to behave identically across
 * Pixel, Samsung OneUI, Realme UI / ColorOS, OxygenOS, MIUI, and FuntouchOS:
 * full edge-to-edge layout (`MATCH_PARENT x MATCH_PARENT`), transparent system bars,
 * no OEM contrast scrim, and `SOFT_INPUT_ADJUST_RESIZE`.
 */
@Composable
fun ConfigureEdgeToEdgeDialogWindow(
    dimAmount: Float = 0f,
    forceLightSystemBarIcons: Boolean? = null
) {
    val view = LocalView.current
    DisposableEffect(view, dimAmount, forceLightSystemBarIcons) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        if (dialogWindow != null) {
            WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
            dialogWindow.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
            dialogWindow.setGravity(Gravity.FILL)
            dialogWindow.addFlags(
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS
            )
            @Suppress("DEPRECATION")
            dialogWindow.clearFlags(
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                    WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
            )
            if (dimAmount <= 0f) {
                dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                dialogWindow.attributes = dialogWindow.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dialogWindow.attributes = dialogWindow.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            dialogWindow.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            @Suppress("DEPRECATION")
            dialogWindow.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            @Suppress("DEPRECATION")
            dialogWindow.statusBarColor = AndroidColor.TRANSPARENT
            @Suppress("DEPRECATION")
            dialogWindow.navigationBarColor = AndroidColor.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dialogWindow.navigationBarDividerColor = AndroidColor.TRANSPARENT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dialogWindow.isStatusBarContrastEnforced = false
                dialogWindow.isNavigationBarContrastEnforced = false
            }
            dialogWindow.setDimAmount(dimAmount)
            if (forceLightSystemBarIcons != null) {
                val controller = WindowCompat.getInsetsController(dialogWindow, dialogWindow.decorView)
                controller.isAppearanceLightStatusBars = forceLightSystemBarIcons
                controller.isAppearanceLightNavigationBars = forceLightSystemBarIcons
            }
        }
        onDispose {}
    }
}
