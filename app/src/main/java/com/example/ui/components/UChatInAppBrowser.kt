package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private const val JS_UNLOCK_MOBILE_VIEWPORT = """
(function() {
  try {
    var meta = document.querySelector('meta[name="viewport"]');
    if (meta && meta.content) {
      var c = meta.content
        .replace(/user-scalable\s*=\s*(no|0)/gi, 'user-scalable=yes')
        .replace(/maximum-scale\s*=\s*[\d.]+/gi, 'maximum-scale=5.0');
      if (!/user-scalable/i.test(c)) c += ', user-scalable=yes';
      if (!/maximum-scale/i.test(c)) c += ', maximum-scale=5.0';
      if (meta.content !== c) meta.setAttribute('content', c);
    }
  } catch (e) {}
})();
"""

private const val JS_APPLY_DESKTOP_VIEWPORT = """
(function() {
  try {
    var head = document.head || document.getElementsByTagName('head')[0];
    var meta = document.querySelector('meta[name="viewport"]');
    var desired = 'width=1280, initial-scale=0.35, minimum-scale=0.2, maximum-scale=5.0, user-scalable=yes';
    if (!meta && head) {
      meta = document.createElement('meta');
      meta.setAttribute('name', 'viewport');
      head.appendChild(meta);
    }
    if (meta) meta.setAttribute('content', desired);
    if (document.documentElement) {
      document.documentElement.style.touchAction = 'auto';
    }
    if (document.body) {
      document.body.style.touchAction = 'auto';
    }
  } catch (e) {}
})();
"""

object UChatBrowserController {
    private val _activeUrl = MutableStateFlow<String?>(null)
    val activeUrl: StateFlow<String?> = _activeUrl.asStateFlow()

    fun openUrl(rawUrl: String) {
        val normalized = normalizeWebUrl(rawUrl) ?: return
        _activeUrl.value = normalized
    }

    fun close() {
        _activeUrl.value = null
    }

    fun normalizeWebUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.startsWith("mailto:", ignoreCase = true) -> return null
            trimmed.startsWith("www.", ignoreCase = true) ||
                (trimmed.contains('.') && !trimmed.contains(' ') && !trimmed.contains('@')) ->
                "https://$trimmed"
            else -> return null
        }
        val uri = runCatching { Uri.parse(withScheme) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank()) return null
        return uri.toString()
    }

    fun openEmailApp(context: Context, emailOrMailto: String) {
        val clean = emailOrMailto.trim()
        val mailUri = if (clean.startsWith("mailto:", ignoreCase = true)) {
            Uri.parse(clean)
        } else {
            Uri.parse("mailto:$clean")
        }
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_SENDTO, mailUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.onFailure {
            Toast.makeText(context, "No email app found on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Routes email links to the external email app (Gmail/Mail), and all HTTP(S) web links
     * to the built-in UChat browser.
     */
    fun openSmartLink(context: Context, rawTarget: String) {
        val trimmed = rawTarget.trim()
        if (trimmed.isBlank()) return
        if (trimmed.startsWith("mailto:", ignoreCase = true) || isBareEmail(trimmed)) {
            openEmailApp(context, trimmed)
            return
        }
        val webUrl = normalizeWebUrl(trimmed)
        if (webUrl != null) {
            openUrl(webUrl)
        } else {
            Toast.makeText(context, "Invalid link address.", Toast.LENGTH_SHORT).show()
        }
    }

    fun isBareEmail(value: String): Boolean =
        android.util.Patterns.EMAIL_ADDRESS.matcher(value.trim()).matches()
}

private fun applyViewportMode(webView: WebView, desktopMode: Boolean, defaultMobileUa: String) {
    webView.settings.apply {
        userAgentString = if (desktopMode) DESKTOP_USER_AGENT else defaultMobileUa
        useWideViewPort = true
        loadWithOverviewMode = true
        setSupportZoom(true)
        builtInZoomControls = true
        displayZoomControls = false
        textZoom = 100
    }
    webView.setInitialScale(0)
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun UChatInAppBrowserDialog(
    initialUrl: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var currentUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var pageTitle by remember(initialUrl) {
        mutableStateOf(runCatching { Uri.parse(initialUrl).host }.getOrNull().orEmpty())
    }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var pageVisualReady by remember(initialUrl) { mutableStateOf(false) }
    var errorMessage by remember(initialUrl) { mutableStateOf<String?>(null) }
    var desktopMode by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showPageInfo by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val defaultMobileUa = remember(context) {
        runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
    }

    val hostLabel = remember(currentUrl) {
        runCatching { Uri.parse(currentUrl).host }.getOrNull()?.ifBlank { currentUrl } ?: currentUrl
    }
    val isHttps = remember(currentUrl) { currentUrl.startsWith("https://", ignoreCase = true) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onDismiss()
        }
    }

    // Apply safeNavigationBarsPadding ONCE on the outer container so WebView sits flush
    // above the system navigation bar with zero extra black bar gap.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .safeNavigationBarsPadding()
            .testTag("uchat_in_app_browser")
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("browser_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close browser",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = pageTitle.ifBlank { hostLabel },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isHttps) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = if (isHttps) "Secure HTTPS" else "Not HTTPS",
                                tint = if (isHttps) Color(0xFF22C55E) else Color(0xFFF59E0B),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (desktopMode) "$hostLabel • Desktop" else hostLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.testTag("browser_more_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Browser options",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Refresh") },
                                leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    errorMessage = null
                                    webViewRef?.reload()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Page info") },
                                leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showPageInfo = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear cache & data") },
                                leadingIcon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showClearDataDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Desktop mode") },
                                leadingIcon = { Icon(Icons.Filled.DesktopWindows, contentDescription = null) },
                                trailingIcon = if (desktopMode) {
                                    {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = "Enabled",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else null,
                                onClick = {
                                    showMenu = false
                                    val nextDesktop = !desktopMode
                                    desktopMode = nextDesktop
                                    errorMessage = null
                                    pageVisualReady = false
                                    webViewRef?.let { wv ->
                                        applyViewportMode(wv, nextDesktop, defaultMobileUa)
                                        val targetUrl = wv.url?.takeIf { it.startsWith("http") } ?: currentUrl
                                        wv.loadUrl(targetUrl, mapOf("Cache-Control" to "no-cache"))
                                    }
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Open in external browser") },
                                leadingIcon = { Icon(Icons.Filled.OpenInBrowser, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    }.onFailure {
                                        Toast.makeText(context, "No external browser available.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copy link") },
                                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("UChat Link", currentUrl))
                                    Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share link") },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    runCatching {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, currentUrl)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share link"))
                                    }
                                }
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isLoading && progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            }
        }

        // No duplicate navigation bar padding here — WebView fills all remaining height cleanly.
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.White)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        setBackgroundColor(AndroidColor.WHITE)
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        isVerticalScrollBarEnabled = true
                        isHorizontalScrollBarEnabled = true
                        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                        isNestedScrollingEnabled = false

                        // Ensure Compose ancestors never steal scroll or pinch-to-zoom gestures.
                        setOnTouchListener { view, event ->
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN,
                                MotionEvent.ACTION_POINTER_DOWN,
                                MotionEvent.ACTION_MOVE -> {
                                    view.parent?.requestDisallowInterceptTouchEvent(true)
                                }
                                MotionEvent.ACTION_UP,
                                MotionEvent.ACTION_CANCEL -> {
                                    view.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                            }
                            false
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
                        }

                        val currentWebView = this
                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                            setAcceptThirdPartyCookies(currentWebView, true)
                        }

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            @Suppress("DEPRECATION")
                            databaseEnabled = true
                            cacheMode = WebSettings.LOAD_DEFAULT
                            loadsImagesAutomatically = true
                            javaScriptCanOpenWindowsAutomatically = false
                            allowFileAccess = false
                            allowContentAccess = false
                            @Suppress("DEPRECATION")
                            allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            allowUniversalAccessFromFileURLs = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            setSupportMultipleWindows(false)
                        }
                        applyViewportMode(this, desktopMode, defaultMobileUa)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                                isLoading = newProgress < 100
                                if (newProgress >= 45 && errorMessage == null) {
                                    pageVisualReady = true
                                }
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (!title.isNullOrBlank()) pageTitle = title
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                errorMessage = null
                                if (!url.isNullOrBlank()) currentUrl = url
                            }

                            override fun onPageCommitVisible(view: WebView?, url: String?) {
                                super.onPageCommitVisible(view, url)
                                pageVisualReady = true
                                view?.evaluateJavascript(
                                    if (desktopMode) JS_APPLY_DESKTOP_VIEWPORT else JS_UNLOCK_MOBILE_VIEWPORT,
                                    null
                                )
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                pageVisualReady = true
                                if (!url.isNullOrBlank()) currentUrl = url
                                val t = view?.title
                                if (!t.isNullOrBlank()) pageTitle = t
                                view?.evaluateJavascript(
                                    if (desktopMode) JS_APPLY_DESKTOP_VIEWPORT else JS_UNLOCK_MOBILE_VIEWPORT,
                                    null
                                )
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    pageVisualReady = true
                                    errorMessage = error?.description?.toString()?.ifBlank { null }
                                        ?: "Unable to load this page. Check your internet connection."
                                }
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase().orEmpty()
                                if (scheme == "mailto") {
                                    UChatBrowserController.openEmailApp(ctx, uri.toString())
                                    return true
                                }
                                if (scheme == "http" || scheme == "https") {
                                    return false
                                }
                                return true
                            }
                        }
                        loadUrl(initialUrl)
                    }
                },
                update = { /* keep live navigation state intact */ }
            )

            // Crisp loading surface prevents any black screen while DNS/HTML/CSS initialize.
            androidx.compose.animation.AnimatedVisibility(
                visible = !pageVisualReady && errorMessage == null,
                exit = fadeOut(animationSpec = tween(180)),
                modifier = Modifier.fillMaxSize()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 3.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Opening $hostLabel",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (desktopMode) "Loading desktop version..." else "Connecting securely...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Couldn't open $hostLabel",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    errorMessage = null
                                    pageVisualReady = false
                                    webViewRef?.loadUrl(currentUrl)
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Retry")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Open externally")
                            }
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            }
            webViewRef = null
        }
    }

    if (showClearDataDialog) {
        ClearBrowserDataDialog(
            currentUrl = currentUrl,
            webView = webViewRef,
            onDismiss = { showClearDataDialog = false },
            onCleared = { summary ->
                showClearDataDialog = false
                Toast.makeText(context, summary, Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showPageInfo) {
        AlertDialog(
            onDismissRequest = { showPageInfo = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Page info", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isHttps) "Connection is secure (HTTPS)" else "Connection is not encrypted (HTTP)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isHttps) Color(0xFF22C55E) else Color(0xFFF59E0B)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text("Title", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(pageTitle.ifBlank { "Untitled page" }, style = MaterialTheme.typography.bodySmall)
                    Text("Domain", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(hostLabel, style = MaterialTheme.typography.bodySmall)
                    Text("URL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(currentUrl, style = MaterialTheme.typography.bodySmall)
                    Text("Mode", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (desktopMode) "Desktop site" else "Mobile site", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { showPageInfo = false }) {
                    Text("Close")
                }
            }
        )
    }
}
