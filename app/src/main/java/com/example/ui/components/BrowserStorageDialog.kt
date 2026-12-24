package com.example.ui.components

import android.content.Context
import android.text.format.Formatter
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume

data class BrowserStorageStats(
    val cacheBytes: Long = 0L,
    val cookiesBytes: Long = 0L,
    val currentSiteCookieCount: Int = 0,
    val hasAnyCookies: Boolean = false,
    val siteStorageBytes: Long = 0L,
    val siteOriginsCount: Int = 0,
    val historyPagesCount: Int = 0,
    val hasFormData: Boolean = false
) {
    val totalBytes: Long
        get() = cacheBytes + cookiesBytes + siteStorageBytes
}

private fun directorySizeBytes(target: File?): Long {
    if (target == null || !target.exists()) return 0L
    if (target.isFile) return target.length()
    var sum = 0L
    val stack = ArrayDeque<File>()
    stack.add(target)
    while (stack.isNotEmpty()) {
        val node = stack.removeLast()
        val children = node.listFiles() ?: continue
        for (child in children) {
            if (child.isDirectory) {
                stack.add(child)
            } else {
                sum += child.length()
            }
        }
    }
    return sum
}

private fun deleteDirectoryContents(target: File?): Boolean {
    if (target == null || !target.exists()) return false
    var removedAny = false
    val children = target.listFiles() ?: return false
    for (child in children) {
        if (runCatching { child.deleteRecursively() }.getOrDefault(false)) {
            removedAny = true
        }
    }
    return removedAny
}

private fun webViewRootDir(context: Context): File = File(context.applicationInfo.dataDir, "app_webview")

private suspend fun queryWebStorageOrigins(): Pair<Int, Long> = withTimeoutOrNull(1500L) {
    suspendCancellableCoroutine { cont ->
        runCatching {
            WebStorage.getInstance().getOrigins { origins ->
                if (!cont.isActive) return@getOrigins
                var count = 0
                var usageSum = 0L
                origins?.values?.forEach { raw ->
                    count++
                    val origin = raw as? WebStorage.Origin
                    if (origin != null) {
                        usageSum += origin.usage.coerceAtLeast(0L)
                    }
                }
                cont.resume(count to usageSum)
            }
        }.onFailure {
            if (cont.isActive) cont.resume(0 to 0L)
        }
    }
} ?: (0 to 0L)

private suspend fun inspectBrowserStorage(
    context: Context,
    currentUrl: String,
    webView: WebView?
): BrowserStorageStats {
    val historyCount = runCatching { webView?.copyBackForwardList()?.size ?: 0 }.getOrDefault(0)
    val hasFormData = runCatching {
        @Suppress("DEPRECATION")
        WebViewDatabase.getInstance(context).hasFormData()
    }.getOrDefault(false)
    val (originCount, originUsageBytes) = queryWebStorageOrigins()
    val hasAnyCookies = runCatching { CookieManager.getInstance().hasCookies() }.getOrDefault(false)
    val currentCookieHeader = runCatching { CookieManager.getInstance().getCookie(currentUrl) }.getOrNull().orEmpty()
    val currentSiteCookies = if (currentCookieHeader.isBlank()) {
        0
    } else {
        currentCookieHeader.split(';').count { it.isNotBlank() }
    }

    val (cacheBytes, cookieBytes, siteStorageDiskBytes) = withContext(Dispatchers.IO) {
        val wvRoot = webViewRootDir(context)
        val defaultProfile = File(wvRoot, "Default")

        val cacheDirs = listOf(
            File(context.cacheDir, "WebView"),
            File(context.cacheDir, "org.chromium.android_webview"),
            File(wvRoot, "Cache"),
            File(wvRoot, "GPUCache"),
            File(defaultProfile, "Cache"),
            File(defaultProfile, "Code Cache"),
            File(defaultProfile, "GPUCache")
        )
        val cacheTotal = cacheDirs.sumOf { directorySizeBytes(it) }

        val cookieFiles = listOf(
            File(wvRoot, "Cookies"),
            File(wvRoot, "Cookies-journal"),
            File(defaultProfile, "Cookies"),
            File(defaultProfile, "Cookies-journal"),
            File(defaultProfile, "Network/Cookies"),
            File(defaultProfile, "Network/Cookies-journal")
        )
        val cookieTotal = cookieFiles.sumOf { directorySizeBytes(it) }

        val storageDirs = listOf(
            File(wvRoot, "Local Storage"),
            File(wvRoot, "Session Storage"),
            File(wvRoot, "IndexedDB"),
            File(wvRoot, "databases"),
            File(wvRoot, "Service Worker"),
            File(defaultProfile, "Local Storage"),
            File(defaultProfile, "Session Storage"),
            File(defaultProfile, "IndexedDB"),
            File(defaultProfile, "databases"),
            File(defaultProfile, "Service Worker"),
            File(defaultProfile, "WebStorage"),
            File(defaultProfile, "Shared Dictionary")
        )
        val storageTotal = storageDirs.sumOf { directorySizeBytes(it) }

        Triple(cacheTotal, cookieTotal, storageTotal)
    }

    return BrowserStorageStats(
        cacheBytes = cacheBytes,
        cookiesBytes = cookieBytes,
        currentSiteCookieCount = currentSiteCookies,
        hasAnyCookies = hasAnyCookies || cookieBytes > 0L,
        siteStorageBytes = maxOf(siteStorageDiskBytes, originUsageBytes),
        siteOriginsCount = originCount,
        historyPagesCount = historyCount,
        hasFormData = hasFormData
    )
}

private suspend fun removeAllCookiesAsync() = withTimeoutOrNull(2000L) {
    suspendCancellableCoroutine { cont ->
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies {
                runCatching { cm.flush() }
                if (cont.isActive) cont.resume(Unit)
            }
        }.onFailure {
            if (cont.isActive) cont.resume(Unit)
        }
    }
}

private suspend fun clearSelectedBrowserData(
    context: Context,
    webView: WebView?,
    clearCache: Boolean,
    clearCookies: Boolean,
    clearSiteStorage: Boolean,
    clearHistoryAndForms: Boolean,
    statsBefore: BrowserStorageStats
): Long {
    var freedBytes = 0L

    if (clearCache) {
        freedBytes += statsBefore.cacheBytes
        runCatching { webView?.clearCache(true) }
        withContext(Dispatchers.IO) {
            val wvRoot = webViewRootDir(context)
            val defaultProfile = File(wvRoot, "Default")
            listOf(
                File(context.cacheDir, "WebView"),
                File(context.cacheDir, "org.chromium.android_webview"),
                File(wvRoot, "Cache"),
                File(wvRoot, "GPUCache"),
                File(defaultProfile, "Cache"),
                File(defaultProfile, "Code Cache"),
                File(defaultProfile, "GPUCache")
            ).forEach { deleteDirectoryContents(it) }
        }
    }

    if (clearCookies) {
        freedBytes += statsBefore.cookiesBytes
        removeAllCookiesAsync()
    }

    if (clearSiteStorage) {
        freedBytes += statsBefore.siteStorageBytes
        runCatching { WebStorage.getInstance().deleteAllData() }
    }

    if (clearHistoryAndForms) {
        runCatching { webView?.clearHistory() }
        runCatching {
            @Suppress("DEPRECATION")
            WebViewDatabase.getInstance(context).clearFormData()
        }
    }

    return freedBytes
}

@Composable
fun ClearBrowserDataDialog(
    currentUrl: String,
    webView: WebView?,
    onDismiss: () -> Unit,
    onCleared: (summaryMessage: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var stats by remember { mutableStateOf<BrowserStorageStats?>(null) }
    var isScanning by remember { mutableStateOf(true) }
    var isClearing by remember { mutableStateOf(false) }

    var clearCache by remember { mutableStateOf(true) }
    var clearCookies by remember { mutableStateOf(false) }
    var clearSiteStorage by remember { mutableStateOf(true) }
    var clearHistoryAndForms by remember { mutableStateOf(false) }

    LaunchedEffect(currentUrl, webView) {
        isScanning = true
        stats = inspectBrowserStorage(context, currentUrl, webView)
        isScanning = false
    }

    val currentStats = stats
    val nothingSelected = !clearCache && !clearCookies && !clearSiteStorage && !clearHistoryAndForms

    val selectedEstimatedBytes = remember(currentStats, clearCache, clearCookies, clearSiteStorage) {
        if (currentStats == null) 0L
        else {
            (if (clearCache) currentStats.cacheBytes else 0L) +
                (if (clearCookies) currentStats.cookiesBytes else 0L) +
                (if (clearSiteStorage) currentStats.siteStorageBytes else 0L)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isClearing) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        icon = {
            Icon(
                imageVector = Icons.Filled.DeleteSweep,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Clear browsing data",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Total browser data stored",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (isScanning || currentStats == null) {
                                    "Calculating..."
                                } else {
                                    Formatter.formatShortFileSize(context, currentStats.totalBytes)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("browser_total_storage_text")
                            )
                        }
                        if (isScanning) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            TextButton(
                                onClick = {
                                    val allSelected = clearCache && clearCookies && clearSiteStorage && clearHistoryAndForms
                                    val next = !allSelected
                                    clearCache = next
                                    clearCookies = next
                                    clearSiteStorage = next
                                    clearHistoryAndForms = next
                                }
                            ) {
                                val allSelected = clearCache && clearCookies && clearSiteStorage && clearHistoryAndForms
                                Text(if (allSelected) "Select none" else "Select all")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                BrowserDataOptionRow(
                    icon = Icons.Filled.Cached,
                    title = "Cached images & files",
                    subtitle = if (currentStats == null) {
                        "Measuring cache..."
                    } else {
                        "${Formatter.formatShortFileSize(context, currentStats.cacheBytes)} • Helps pages open faster"
                    },
                    checked = clearCache,
                    enabled = !isClearing,
                    testTag = "clear_opt_cache",
                    onToggle = { clearCache = !clearCache }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                BrowserDataOptionRow(
                    icon = Icons.Filled.Cookie,
                    title = "Cookies & site logins",
                    subtitle = if (currentStats == null) {
                        "Checking cookies..."
                    } else {
                        val sizeStr = Formatter.formatShortFileSize(context, currentStats.cookiesBytes)
                        val detail = when {
                            currentStats.currentSiteCookieCount > 0 ->
                                "${currentStats.currentSiteCookieCount} on this site • Signs you out"
                            currentStats.hasAnyCookies ->
                                "Cookies stored • Signs you out"
                            else -> "No cookies stored"
                        }
                        "$sizeStr • $detail"
                    },
                    checked = clearCookies,
                    enabled = !isClearing,
                    testTag = "clear_opt_cookies",
                    onToggle = { clearCookies = !clearCookies }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                BrowserDataOptionRow(
                    icon = Icons.Filled.Storage,
                    title = "Site storage & databases",
                    subtitle = if (currentStats == null) {
                        "Measuring site data..."
                    } else {
                        val sizeStr = Formatter.formatShortFileSize(context, currentStats.siteStorageBytes)
                        val siteLabel = when (currentStats.siteOriginsCount) {
                            0 -> "Local & offline data"
                            1 -> "1 website stored"
                            else -> "${currentStats.siteOriginsCount} websites stored"
                        }
                        "$sizeStr • $siteLabel"
                    },
                    checked = clearSiteStorage,
                    enabled = !isClearing,
                    testTag = "clear_opt_storage",
                    onToggle = { clearSiteStorage = !clearSiteStorage }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                BrowserDataOptionRow(
                    icon = Icons.Filled.History,
                    title = "Browsing history & form data",
                    subtitle = if (currentStats == null) {
                        "Checking history..."
                    } else {
                        val pages = when (currentStats.historyPagesCount) {
                            0 -> "No pages in this tab"
                            1 -> "1 page in this tab"
                            else -> "${currentStats.historyPagesCount} pages in this tab"
                        }
                        val formText = if (currentStats.hasFormData) " • Saved form data" else ""
                        "$pages$formText"
                    },
                    checked = clearHistoryAndForms,
                    enabled = !isClearing,
                    testTag = "clear_opt_history",
                    onToggle = { clearHistoryAndForms = !clearHistoryAndForms }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val snapshot = currentStats ?: BrowserStorageStats()
                    isClearing = true
                    scope.launch {
                        val freed = clearSelectedBrowserData(
                            context = context,
                            webView = webView,
                            clearCache = clearCache,
                            clearCookies = clearCookies,
                            clearSiteStorage = clearSiteStorage,
                            clearHistoryAndForms = clearHistoryAndForms,
                            statsBefore = snapshot
                        )
                        val parts = buildList {
                            if (clearCache) add("cache")
                            if (clearCookies) add("cookies")
                            if (clearSiteStorage) add("site data")
                            if (clearHistoryAndForms) add("history")
                        }
                        val sizeText = if (freed > 0L) " (${Formatter.formatShortFileSize(context, freed)})" else ""
                        val summary = "Cleared ${parts.joinToString(", ")}$sizeText."
                        isClearing = false
                        onCleared(summary)
                    }
                },
                enabled = !isScanning && !isClearing && !nothingSelected,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_clear_browser_data_btn")
            ) {
                if (isClearing) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Clearing...")
                } else {
                    val label = if (selectedEstimatedBytes > 0L) {
                        "Clear (${Formatter.formatShortFileSize(context, selectedEstimatedBytes)})"
                    } else {
                        "Clear selected"
                    }
                    Text(label)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isClearing,
                modifier = Modifier.testTag("cancel_clear_browser_data_btn")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun BrowserDataOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onToggle)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(
                    if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surface
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Checkbox(
            checked = checked,
            onCheckedChange = if (enabled) { { onToggle() } } else null,
            enabled = enabled
        )
    }
}
