package com.example.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

private const val UPDATE_PREFS = "uchat_update_prefs"
private const val KEY_CUSTOM_REPO = "custom_github_repo"
private const val KEY_ADMIN_GH_TOKEN = "admin_github_workflow_token"
private val REPO_REGEX = Regex("^[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}$")
private val BUILD_NUM_REGEX = Regex("(?:debug-apk-build-|build[-_#]?|v\\d+\\.)([0-9]+)", RegexOption.IGNORE_CASE)

data class AppReleaseInfo(
    val latestBuildNumber: Int,
    val tagName: String,
    val title: String,
    val notes: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long?,
    val releasePageUrl: String,
    val publishedAt: String
) {
    val preferredUpdateUrl: String
        get() = apkDownloadUrl ?: releasePageUrl
}

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class NeedsRepoConfig(val reason: String) : AppUpdateState
    data class UpToDate(
        val currentBuild: Int,
        val latestBuild: Int,
        val checkedAtMillis: Long = System.currentTimeMillis()
    ) : AppUpdateState
    data class UpdateAvailable(val release: AppReleaseInfo) : AppUpdateState
    data class Downloading(
        val release: AppReleaseInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateState
    data class ReadyToInstall(
        val release: AppReleaseInfo,
        val apkPath: String
    ) : AppUpdateState
    data class NeedsInstallPermission(
        val release: AppReleaseInfo,
        val apkPath: String
    ) : AppUpdateState
    data class Installing(
        val release: AppReleaseInfo,
        val statusText: String = "Installing update..."
    ) : AppUpdateState
    data class Error(
        val message: String,
        val release: AppReleaseInfo? = null,
        val isSignatureMismatch: Boolean = false
    ) : AppUpdateState
}

sealed interface ApkVerificationResult {
    data object Compatible : ApkVerificationResult
    data class SignatureMismatch(val message: String) : ApkVerificationResult
    data class Invalid(val message: String) : ApkVerificationResult
}

enum class InstallLaunchMode {
    PACKAGE_INSTALLER_SESSION,
    SYSTEM_INSTALLER
}

/**
 * Checks GitHub Releases over HTTPS for newer UChat builds, silently downloads
 * verified APKs in the background (never opening a browser), verifies package
 * name / version / signing certificate compatibility, and installs in-place
 * via Android's official PackageInstaller Session API.
 */
class AppUpdateChecker(
    private val appContext: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val prefs by lazy {
        appContext.getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE)
    }

    private val downloadClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    private val updatesDir: File
        get() = File(appContext.cacheDir, "updates").apply { mkdirs() }

    val currentBuildNumber: Int
        get() = BuildConfig.APP_BUILD_NUMBER.coerceAtLeast(1)

    val currentVersionName: String
        get() = BuildConfig.VERSION_NAME

    fun getConfiguredRepo(): String {
        val custom = prefs.getString(KEY_CUSTOM_REPO, "").orEmpty().trim()
        if (isValidRepoSlug(custom)) return custom
        val baked = BuildConfig.GITHUB_REPO.trim()
        if (isValidRepoSlug(baked)) return baked
        return ""
    }

    fun isUsingBakedRepo(): Boolean =
        prefs.getString(KEY_CUSTOM_REPO, "").orEmpty().isBlank() && isValidRepoSlug(BuildConfig.GITHUB_REPO.trim())

    fun saveCustomRepo(rawInput: String): Result<String> {
        val normalized = normalizeRepoInput(rawInput)
        if (normalized.isBlank()) {
            prefs.edit().remove(KEY_CUSTOM_REPO).apply()
            return Result.success(getConfiguredRepo())
        }
        if (!isValidRepoSlug(normalized)) {
            return Result.failure(
                IllegalArgumentException("Enter a valid GitHub repository as owner/repo (for example: myname/uchat).")
            )
        }
        prefs.edit().putString(KEY_CUSTOM_REPO, normalized).apply()
        return Result.success(normalized)
    }

    fun getAdminWorkflowToken(): String =
        prefs.getString(KEY_ADMIN_GH_TOKEN, "").orEmpty().trim()

    fun hasAdminAutoBuildConfigured(): Boolean =
        isValidRepoSlug(getConfiguredRepo()) && getAdminWorkflowToken().isNotBlank()

    fun saveAdminAutoBuildConfig(rawRepo: String, rawToken: String): Result<String> {
        val repoResult = saveCustomRepo(rawRepo)
        if (repoResult.isFailure) return repoResult
        val effectiveRepo = repoResult.getOrNull().orEmpty()
        if (!isValidRepoSlug(effectiveRepo)) {
            return Result.failure(IllegalArgumentException("Enter a valid GitHub repository (owner/repo)."))
        }
        val cleanToken = rawToken.trim()
        if (cleanToken.isNotBlank()) {
            prefs.edit().putString(KEY_ADMIN_GH_TOKEN, cleanToken).apply()
        }
        return Result.success(effectiveRepo)
    }

    /**
     * Triggers GitHub Actions workflow `.github/workflows/build-apk.yml` so a newly uploaded
     * or restored Admin Default App Logo is baked into the Home Screen launcher icon and
     * shipped automatically to all users with release note "Minor improvements".
     */
    suspend fun triggerBrandingUpdateBuild(
        updateNote: String = "Minor improvements"
    ): Result<String> = withContext(Dispatchers.IO) {
        val repo = getConfiguredRepo()
        val token = getAdminWorkflowToken()
        if (!isValidRepoSlug(repo) || token.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Auto APK build is not configured on this admin device.")
            )
        }
        runCatching {
            val payload = JSONObject()
                .put("ref", "main")
                .put("inputs", JSONObject().put("update_note", updateNote.ifBlank { "Minor improvements" }))
                .toString()
            val url = "https://api.github.com/repos/$repo/actions/workflows/build-apk.yml/dispatches"
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $token")
                .addHeader("Accept", "application/vnd.github+json")
                .addHeader("X-GitHub-Api-Version", "2022-11-28")
                .addHeader("User-Agent", "UChat-Android/$currentVersionName")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val msg = runCatching { JSONObject(body).optString("message") }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: "GitHub Actions trigger failed (HTTP ${resp.code})"
                    throw IllegalStateException(msg)
                }
            }
            repo
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context): Result<Unit> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun cleanupOldApks() {
        runCatching {
            val dir = updatesDir
            dir.listFiles()?.forEach { file ->
                if (file.name.endsWith(".part")) {
                    file.delete()
                } else if (file.name.endsWith(".apk")) {
                    val build = extractBuildNumber(file.name)
                    if (build != null && build <= currentBuildNumber) {
                        file.delete()
                    }
                }
            }
        }
    }

    suspend fun checkForUpdate(): AppUpdateState = withContext(Dispatchers.IO) {
        cleanupOldApks()
        val repo = getConfiguredRepo()
        if (!isValidRepoSlug(repo)) {
            return@withContext AppUpdateState.NeedsRepoConfig(
                "Connect your GitHub repository (owner/repo) once, or install a GitHub-built APK to check updates automatically."
            )
        }

        try {
            val latestObj = fetchLatestReleaseJson(repo)
                ?: return@withContext AppUpdateState.UpToDate(
                    currentBuild = currentBuildNumber,
                    latestBuild = currentBuildNumber
                )

            val parsed = parseRelease(latestObj, repo)
                ?: return@withContext AppUpdateState.Error("Latest release did not contain a valid GitHub link.")

            val isNewer = when {
                parsed.latestBuildNumber > currentBuildNumber -> true
                currentBuildNumber == 1 && !isUsingBakedRepo() && parsed.latestBuildNumber >= 1 && parsed.apkDownloadUrl != null -> true
                else -> false
            }

            if (isNewer) {
                AppUpdateState.UpdateAvailable(parsed)
            } else {
                AppUpdateState.UpToDate(
                    currentBuild = currentBuildNumber,
                    latestBuild = parsed.latestBuildNumber.coerceAtLeast(currentBuildNumber)
                )
            }
        } catch (e: Exception) {
            AppUpdateState.Error(e.message ?: "Unable to check for updates right now.")
        }
    }

    /**
     * Downloads the release APK silently in the background into app-private cache
     * (never launches the browser), validating HTTPS redirects across trusted GitHub hosts.
     */
    suspend fun downloadReleaseApk(
        release: AppReleaseInfo,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val downloadUrl = release.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("This release does not have an APK asset."))

        if (!isTrustedGitHubHttpsUrl(downloadUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Blocked untrusted update download URL."))
        }

        val targetFile = File(updatesDir, "uchat-build-${release.latestBuildNumber}.apk")
        val expectedSize = release.apkSizeBytes ?: -1L
        if (targetFile.exists() && targetFile.length() > 100_000L && (expectedSize <= 0L || targetFile.length() == expectedSize)) {
            // Reuse already cached complete APK
            onProgress(1f, targetFile.length(), targetFile.length())
            return@withContext Result.success(targetFile)
        }

        val tempFile = File(updatesDir, "uchat-build-${release.latestBuildNumber}.apk.part")
        runCatching {
            tempFile.delete()
            var currentUrl = downloadUrl
            var redirectCount = 0
            val maxRedirects = 6

            while (true) {
                if (!isTrustedGitHubHttpsUrl(currentUrl)) {
                    throw SecurityException("Blocked redirect to untrusted host.")
                }
                val req = Request.Builder()
                    .url(currentUrl)
                    .addHeader("Accept", "application/octet-stream")
                    .addHeader("User-Agent", "UChat-Android/$currentVersionName")
                    .get()
                    .build()

                downloadClient.newCall(req).execute().use { resp ->
                    if (resp.code in 300..399) {
                        val location = resp.header("Location")?.trim()
                            ?: throw IllegalStateException("Redirect missing Location header.")
                        val resolved = URI(currentUrl).resolve(location).toString()
                        redirectCount++
                        if (redirectCount > maxRedirects) {
                            throw IllegalStateException("Too many redirects while downloading update.")
                        }
                        currentUrl = resolved
                        return@use
                    }

                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Failed to download update (HTTP ${resp.code}).")
                    }

                    val body = resp.body ?: throw IllegalStateException("Empty update response.")
                    val contentLength = body.contentLength().takeIf { it > 0L } ?: expectedSize.coerceAtLeast(-1L)
                    var downloaded = 0L
                    var lastReportMs = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs >= 120L || (contentLength > 0L && downloaded >= contentLength)) {
                                    lastReportMs = now
                                    val fraction = if (contentLength > 0L) {
                                        (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    onProgress(fraction, downloaded, contentLength.coerceAtLeast(downloaded))
                                }
                            }
                            output.fd.sync()
                        }
                    }

                    if (downloaded < 100_000L) {
                        tempFile.delete()
                        throw IllegalStateException("Downloaded update file was incomplete.")
                    }

                    if (targetFile.exists()) targetFile.delete()
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }
                    onProgress(1f, downloaded, contentLength.coerceAtLeast(downloaded))
                    return@withContext Result.success(targetFile)
                }
            }
            @Suppress("UNREACHABLE_CODE")
            targetFile
        }.onFailure {
            tempFile.delete()
        }
    }

    /**
     * Verifies the downloaded APK matches UChat's package name, is not a version
     * downgrade, and checks whether its signing certificate matches the installed app
     * so we can report a clear message instead of a silent system install failure.
     */
    fun verifyApkCompatibility(apkFile: File): ApkVerificationResult {
        if (!apkFile.exists() || apkFile.length() < 100_000L) {
            return ApkVerificationResult.Invalid("Downloaded APK is missing or incomplete.")
        }

        val pm = appContext.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        }.getOrNull() ?: return ApkVerificationResult.Invalid("Downloaded file is not a valid Android APK.")

        if (archiveInfo.packageName != appContext.packageName) {
            return ApkVerificationResult.Invalid("APK package (${archiveInfo.packageName}) does not match UChat.")
        }

        val installedInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(appContext.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(appContext.packageName, flags)
            }
        }.getOrNull()

        if (installedInfo != null) {
            val installedCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                installedInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                installedInfo.versionCode.toLong()
            }
            val archiveCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                archiveInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                archiveInfo.versionCode.toLong()
            }
            if (archiveCode < installedCode) {
                return ApkVerificationResult.Invalid(
                    "Downloaded APK (Build #$archiveCode) is older than the installed version (Build #$installedCode)."
                )
            }

            val installedDigests = extractCertDigests(installedInfo)
            val archiveDigests = extractCertDigests(archiveInfo)
            if (installedDigests.isNotEmpty() && archiveDigests.isNotEmpty() && installedDigests.intersect(archiveDigests).isEmpty()) {
                return ApkVerificationResult.SignatureMismatch(
                    "Your current UChat copy was signed with an older temporary key. Reinstall once to switch to the permanent signing key — after that, every future update installs automatically in place."
                )
            }
        }

        return ApkVerificationResult.Compatible
    }

    /**
     * Returns true when UChat itself installed the currently running copy (meaning
     * Android 12+ permits silent self-updates via UPDATE_PACKAGES_WITHOUT_USER_ACTION).
     */
    fun isSelfInstalled(): Boolean = runCatching {
        val pm = appContext.packageManager
        val installerPkg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(appContext.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(appContext.packageName)
        }
        installerPkg == appContext.packageName
    }.getOrDefault(false)

    /**
     * Detects OEM ROMs (MIUI/HyperOS, ColorOS, FuntouchOS, OriginOS, EMUI/MagicOS, HiOS/XOS)
     * that frequently reject third-party PackageInstaller.Session commits with
     * INSTALL_FAILED_INTERNAL_ERROR: Permission Denied even when unknown sources are allowed.
     */
    private fun isRestrictedOemRom(): Boolean {
        val brand = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        return listOf(
            "xiaomi", "redmi", "poco",
            "oppo", "realme", "oneplus",
            "vivo", "iqoo",
            "huawei", "honor",
            "tecno", "infinix", "itel", "transsion"
        ).any { brand.contains(it) }
    }

    /**
     * Launches Android's native system Package Installer activity via FileProvider
     * using the already downloaded local APK (no browser, in-place update preserving data).
     * Works reliably across Xiaomi/MIUI/HyperOS, Oppo/Realme, Vivo, Samsung, and Pixel.
     */
    fun launchSystemPackageInstaller(apkFile: File): Result<Unit> {
        if (!apkFile.exists() || apkFile.length() < 100_000L) {
            return Result.failure(IllegalStateException("Update file not found."))
        }
        return runCatching {
            val authority = "${appContext.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(appContext, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.packageManager.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                runCatching {
                    appContext.grantUriPermission(pkg, apkUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            appContext.startActivity(intent)
        }
    }

    /**
     * Installs the verified local APK in-place without opening a browser or uninstalling.
     * Uses Android's PackageInstaller session API only on eligible devices where UChat is
     * already the installer of record, and automatically uses/falls back to Android's native
     * FileProvider system installer on OEM ROMs or first-time updates to prevent
     * INSTALL_FAILED_INTERNAL_ERROR: Permission Denied.
     */
    suspend fun installApkInPlace(apkFile: File): Result<InstallLaunchMode> = withContext(Dispatchers.IO) {
        if (!apkFile.exists()) {
            return@withContext Result.failure(IllegalStateException("Update file not found."))
        }
        val selfInstalled = isSelfInstalled()
        val useDirectSystemInstaller = isRestrictedOemRom() || !selfInstalled
        if (useDirectSystemInstaller) {
            return@withContext launchSystemPackageInstaller(apkFile)
                .map { InstallLaunchMode.SYSTEM_INSTALLER }
        }

        val sessionResult = runCatching {
            val installer = appContext.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(appContext.packageName)
                setSize(apkFile.length())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    setInstallReason(PackageManager.INSTALL_REASON_USER)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(
                        if (selfInstalled) {
                            PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                        } else {
                            PackageInstaller.SessionParams.USER_ACTION_REQUIRED
                        }
                    )
                }
            }

            val sessionId = installer.createSession(params)
            val session = installer.openSession(sessionId)
            try {
                session.openWrite("uchat_update.apk", 0L, apkFile.length()).use { out ->
                    FileInputStream(apkFile).use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                    session.fsync(out)
                }

                val callbackIntent = Intent(appContext, AppUpdateInstallReceiver::class.java).apply {
                    action = AppUpdateInstallReceiver.ACTION_INSTALL_STATUS
                    setPackage(appContext.packageName)
                }
                val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val statusReceiver = PendingIntent.getBroadcast(
                    appContext,
                    sessionId,
                    callbackIntent,
                    piFlags
                ).intentSender

                session.commit(statusReceiver)
                InstallLaunchMode.PACKAGE_INSTALLER_SESSION
            } catch (t: Throwable) {
                runCatching { session.abandon() }
                throw t
            } finally {
                runCatching { session.close() }
            }
        }

        if (sessionResult.isSuccess) {
            sessionResult
        } else {
            launchSystemPackageInstaller(apkFile).map { InstallLaunchMode.SYSTEM_INSTALLER }
        }
    }

    fun openUpdateUrl(context: Context, url: String): Result<Unit> {
        if (!isTrustedGitHubHttpsUrl(url)) {
            return Result.failure(IllegalArgumentException("Blocked untrusted update URL."))
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun extractCertDigests(info: android.content.pm.PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return sigs.mapNotNull { sig ->
            runCatching {
                md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }.toSet()
    }

    private fun fetchLatestReleaseJson(repo: String): JSONObject? {
        val latestReq = Request.Builder()
            .url("https://api.github.com/repos/$repo/releases/latest")
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("User-Agent", "UChat-Android/$currentVersionName")
            .get()
            .build()

        httpClient.newCall(latestReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            when (resp.code) {
                in 200..299 -> if (body.isNotBlank()) return JSONObject(body)
                404 -> return fetchFirstReleaseFromList(repo)
                403 -> throw IllegalStateException("GitHub API rate limit reached or repository is private.")
                else -> throw IllegalStateException("GitHub returned HTTP ${resp.code} while checking updates.")
            }
        }
        return null
    }

    private fun fetchFirstReleaseFromList(repo: String): JSONObject? {
        val listReq = Request.Builder()
            .url("https://api.github.com/repos/$repo/releases?per_page=5")
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("User-Agent", "UChat-Android/$currentVersionName")
            .get()
            .build()

        httpClient.newCall(listReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 404) {
                throw IllegalStateException("Repository $repo not found or is private.")
            }
            if (resp.code == 403) {
                throw IllegalStateException("GitHub API rate limit reached or repository is private.")
            }
            if (!resp.isSuccessful || body.isBlank()) return null
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (!obj.optBoolean("draft", false)) return obj
            }
        }
        return null
    }

    private fun parseRelease(obj: JSONObject, repo: String): AppReleaseInfo? {
        val tagName = obj.optString("tag_name", "").trim()
        val title = obj.optString("name", "").trim().ifBlank { "UChat v$currentVersionName" }
        val notes = obj.optString("body", "").trim().ifBlank { "Minor improvements" }
        val publishedAt = obj.optString("published_at", "").trim()
        val rawHtmlUrl = obj.optString("html_url", "").trim()
            .ifBlank { "https://github.com/$repo/releases" }

        if (!isTrustedGitHubHttpsUrl(rawHtmlUrl)) return null

        var apkUrl: String? = null
        var apkName: String? = null
        var apkSize: Long? = null
        val assets = obj.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "").trim()
                val dlUrl = asset.optString("browser_download_url", "").trim()
                if (name.endsWith(".apk", ignoreCase = true) && isTrustedGitHubHttpsUrl(dlUrl)) {
                    apkUrl = dlUrl
                    apkName = name
                    apkSize = asset.optLong("size", 0L).takeIf { it > 0L }
                    break
                }
            }
        }

        val buildNum = extractBuildNumber(tagName)
            ?: extractBuildNumber(title)
            ?: extractBuildNumber(apkName.orEmpty())
            ?: (currentBuildNumber + 1)

        return AppReleaseInfo(
            latestBuildNumber = buildNum,
            tagName = tagName,
            title = title,
            notes = notes,
            apkDownloadUrl = apkUrl,
            apkFileName = apkName,
            apkSizeBytes = apkSize,
            releasePageUrl = rawHtmlUrl,
            publishedAt = publishedAt
        )
    }

    companion object {
        fun normalizeRepoInput(raw: String): String {
            val trimmed = raw.trim()
                .removePrefix("https://github.com/")
                .removePrefix("http://github.com/")
                .removePrefix("github.com/")
                .removeSuffix(".git")
                .trim('/')
            val parts = trimmed.split("/").filter { it.isNotBlank() }
            return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else trimmed
        }

        fun isValidRepoSlug(slug: String): Boolean = REPO_REGEX.matches(slug)

        fun extractBuildNumber(text: String): Int? {
            if (text.isBlank()) return null
            val match = BUILD_NUM_REGEX.find(text) ?: return null
            return match.groupValues.getOrNull(1)?.toIntOrNull()
        }

        fun isTrustedGitHubHttpsUrl(url: String): Boolean {
            val uri = runCatching { URI(url) }.getOrNull() ?: return false
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            val host = uri.host?.lowercase() ?: return false
            return host == "github.com" ||
                host == "api.github.com" ||
                host == "objects.githubusercontent.com" ||
                host == "release-assets.githubusercontent.com" ||
                host.endsWith(".githubusercontent.com") ||
                host.endsWith(".githubassets.com")
        }
    }
}
