package com.example.data.backup

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

data class GoogleAccountProfile(
    val email: String,
    val displayName: String?
)

data class DriveBackupFileInfo(
    val fileId: String,
    val name: String,
    val sizeBytes: Long,
    val modifiedAtMs: Long,
    val conversationCount: Int = 0,
    val messageCount: Int = 0,
    val mediaCount: Int = 0,
    val isE2eeEncrypted: Boolean = false
)

data class AppSigningFingerprints(
    val packageName: String,
    val sha1: String,
    val sha256: String
)

sealed interface DriveAuthOutcome {
    data class Authorized(
        val accessToken: String,
        val accountProfile: GoogleAccountProfile? = null
    ) : DriveAuthOutcome

    data class NeedsUserConsent(
        val pendingIntent: PendingIntent,
        val accountProfile: GoogleAccountProfile? = null
    ) : DriveAuthOutcome

    data class Failed(val message: String) : DriveAuthOutcome
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Handles Google Identity Sign-In via Jetpack Credential Manager + OAuth authorization
 * (`drive.appdata` + `userinfo.email`) and Google Drive REST API v3 operations in the
 * hidden appDataFolder space (free per-user 15 GB quota).
 */
object GoogleDriveBackupClient {
    private const val SCOPE_DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
    private const val SCOPE_USER_EMAIL = "https://www.googleapis.com/auth/userinfo.email"
    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
    private const val USERINFO_V3_URL = "https://www.googleapis.com/oauth2/v3/userinfo"
    private const val USERINFO_V2_URL = "https://www.googleapis.com/oauth2/v2/userinfo"
    private const val OAUTH_REVOKE_URL = "https://oauth2.googleapis.com/revoke"

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val octetMediaType = "application/octet-stream".toMediaType()
    private val formMediaType = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()

    @Volatile
    private var lastAccessToken: String? = null

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    private fun buildAuthRequest(): AuthorizationRequest {
        return AuthorizationRequest.builder()
            .setRequestedScopes(
                listOf(
                    Scope(SCOPE_DRIVE_APPDATA),
                    Scope(SCOPE_USER_EMAIL)
                )
            )
            .build()
    }

    fun backupFileNameForUser(userId: String): String {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "user" }
        return "uchat_backup_${safeUid}.uchatbak"
    }

    /**
     * Authorizes Google Drive AppData + email scopes directly through Google Play Services
     * AuthorizationClient using the app's Android OAuth client ID (no Web Client ID required).
     */
    suspend fun authorizeDriveAccess(
        context: Context,
        @Suppress("UNUSED_PARAMETER") knownEmail: String? = null,
        @Suppress("UNUSED_PARAMETER") forceAccountPicker: Boolean = false
    ): DriveAuthOutcome {
        val activity = context.findActivity()
            ?: return DriveAuthOutcome.Failed("Unable to open Google sign-in from this screen.")

        return withContext(Dispatchers.IO) {
            runCatching {
                val request = buildAuthRequest()
                val result = Tasks.await(
                    Identity.getAuthorizationClient(activity).authorize(request)
                )
                if (result.hasResolution()) {
                    val pending = result.pendingIntent
                    if (pending != null) {
                        DriveAuthOutcome.NeedsUserConsent(pending, null)
                    } else {
                        DriveAuthOutcome.Failed("Google authorization requires user consent, but no prompt was returned.")
                    }
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        lastAccessToken = token
                        val profile = fetchAccountProfile(token).getOrNull()
                        DriveAuthOutcome.Authorized(token, profile)
                    } else {
                        DriveAuthOutcome.Failed("Google did not return a Drive access token.")
                    }
                }
            }.getOrElse { err ->
                DriveAuthOutcome.Failed(describeAuthThrowable(context, err))
            }
        }
    }

    suspend fun trySilentAccessToken(context: Context): String? = withContext(Dispatchers.IO) {
        val targetContext: Context = context.findActivity() ?: context.applicationContext
        runCatching {
            val result = Tasks.await(
                Identity.getAuthorizationClient(targetContext)
                    .authorize(buildAuthRequest())
            )
            if (!result.hasResolution()) {
                result.accessToken?.takeIf { it.isNotBlank() }?.also { lastAccessToken = it }
            } else {
                null
            }
        }.getOrNull()
    }

    fun extractAuthResultFromIntent(
        context: Context,
        intent: Intent?,
        resultCode: Int = Activity.RESULT_CANCELED
    ): Result<String> {
        val targetContext: Context = context.findActivity() ?: context
        return try {
            val result: AuthorizationResult = Identity.getAuthorizationClient(targetContext)
                .getAuthorizationResultFromIntent(intent)
            val token = result.accessToken?.takeIf { it.isNotBlank() }
            if (token != null) {
                lastAccessToken = token
                Result.success(token)
            } else {
                val msg = if (resultCode == Activity.RESULT_OK) {
                    "Google did not return a Drive access token."
                } else {
                    "Google Drive permission was not granted. Please tap Allow on the Google permission screen."
                }
                Result.failure(IllegalStateException(msg))
            }
        } catch (e: ApiException) {
            Result.failure(IllegalStateException(describeApiException(context, e, resultCode)))
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(describeAuthThrowable(context, t)))
        }
    }

    fun getAppSigningFingerprints(context: Context): AppSigningFingerprints? = runCatching {
        val pm = context.packageManager
        val pkg = context.packageName
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, flags)
        }
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val sInfo = pkgInfo.signingInfo
            if (sInfo == null) null else if (sInfo.hasMultipleSigners()) sInfo.apkContentsSigners else sInfo.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures
        }
        val certBytes = sigs?.firstOrNull()?.toByteArray() ?: return@runCatching null
        val sha1 = MessageDigest.getInstance("SHA-1").digest(certBytes)
            .joinToString(":") { "%02X".format(it) }
        val sha256 = MessageDigest.getInstance("SHA-256").digest(certBytes)
            .joinToString(":") { "%02X".format(it) }
        AppSigningFingerprints(packageName = pkg, sha1 = sha1, sha256 = sha256)
    }.getOrNull()

    private fun describeAuthThrowable(context: Context, err: Throwable): String {
        val root = (err as? ExecutionException)?.cause ?: err
        return if (root is ApiException) {
            describeApiException(context, root, Activity.RESULT_CANCELED)
        } else {
            root.message?.takeIf { it.isNotBlank() } ?: "Unable to connect to Google Drive."
        }
    }

    private fun describeApiException(context: Context, e: ApiException, resultCode: Int): String {
        val detail = "${e.status.statusMessage.orEmpty()} ${e.localizedMessage.orEmpty()}"
        val isUnregistered = detail.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true) ||
            e.statusCode == CommonStatusCodes.INTERNAL_ERROR ||
            e.statusCode == CommonStatusCodes.DEVELOPER_ERROR
        if (isUnregistered) {
            val fp = getAppSigningFingerprints(context)
            val fpNote = if (fp != null) {
                " Register THIS APK's exact SHA-1 (${fp.sha1}) for package ${fp.packageName} in Google Cloud Console > Credentials (Android OAuth client), and verify Google Drive API is enabled."
            } else {
                " Register this build's exact SHA-1 for package ${context.packageName} in Google Cloud Console > Credentials (Android OAuth client)."
            }
            val codeTag = if (e.statusCode == CommonStatusCodes.DEVELOPER_ERROR) {
                "DEVELOPER_ERROR (code 10)"
            } else {
                "UNREGISTERED_ON_API_CONSOLE (code ${e.statusCode})"
            }
            return "Google Drive OAuth client mismatch ($codeTag).$fpNote"
        }
        return when (e.statusCode) {
            CommonStatusCodes.NETWORK_ERROR ->
                "Network error connecting to Google Drive. Check your internet connection and try again."
            CommonStatusCodes.SIGN_IN_REQUIRED ->
                "Google sign-in is required. Please choose a Google account and try again."
            CommonStatusCodes.API_NOT_CONNECTED, CommonStatusCodes.SERVICE_VERSION_UPDATE_REQUIRED ->
                "Google Play Services needs to be active/updated on this device (code ${e.statusCode})."
            12500 ->
                "Google Drive sign-in blocked (code 12500). In Google Cloud Console, verify OAuth Consent Screen is Published (or add this email to Test Users) and Google Drive API is enabled."
            CommonStatusCodes.CANCELED, 12501 ->
                if (resultCode == Activity.RESULT_CANCELED) {
                    "Google Drive permission was cancelled or blocked. If you didn't cancel, ensure the OAuth Consent Screen is Published in Google Cloud Console."
                } else {
                    "Google Drive sign-in was cancelled."
                }
            12502 ->
                "Google sign-in is already in progress. Please wait a moment and try again."
            else ->
                "Google Drive authorization failed (code ${e.statusCode}: ${e.status.statusMessage ?: e.localizedMessage ?: "unknown"})."
        }
    }

    suspend fun clearDefaultGoogleAccount(context: Context) {
        val targetContext: Context = context.findActivity() ?: context.applicationContext
        runCatching {
            CredentialManager.create(targetContext)
                .clearCredentialState(ClearCredentialStateRequest())
        }
        val tokenToRevoke = lastAccessToken ?: trySilentAccessToken(targetContext)
        lastAccessToken = null
        if (!tokenToRevoke.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val encoded = URLEncoder.encode(tokenToRevoke, "UTF-8")
                    val req = Request.Builder()
                        .url(OAUTH_REVOKE_URL)
                        .post("token=$encoded".toRequestBody(formMediaType))
                        .build()
                    http.newCall(req).execute().close()
                }
            }
        }
    }

    suspend fun fetchAccountProfile(accessToken: String): Result<GoogleAccountProfile> = withContext(Dispatchers.IO) {
        runCatching {
            for (url in listOf(USERINFO_V3_URL, USERINFO_V2_URL)) {
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && body.isNotBlank()) {
                        val obj = JSONObject(body)
                        val email = obj.optString("email", "").trim()
                        val name = obj.optString("name", "").trim().ifBlank { null }
                        if (email.isNotBlank()) {
                            return@runCatching GoogleAccountProfile(email = email, displayName = name)
                        }
                    }
                }
            }
            throw IllegalStateException("Google email unavailable")
        }
    }

    suspend fun findLatestBackup(
        accessToken: String,
        userId: String
    ): Result<DriveBackupFileInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val targetName = backupFileNameForUser(userId)
            val escapedName = targetName.replace("'", "\\'")
            val query = URLEncoder.encode("name = '$escapedName' and trashed = false", "UTF-8")
            val fields = URLEncoder.encode("files(id,name,size,modifiedTime,appProperties)", "UTF-8")
            val url = "$DRIVE_FILES_URL?spaces=appDataFolder&q=$query&orderBy=modifiedTime%20desc&pageSize=5&fields=$fields"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException(parseDriveError(body, resp.code))
                }
                val files = JSONObject(body).optJSONArray("files") ?: return@runCatching null
                if (files.length() == 0) return@runCatching null
                val f = files.getJSONObject(0)
                val appProps = f.optJSONObject("appProperties")
                DriveBackupFileInfo(
                    fileId = f.optString("id"),
                    name = f.optString("name", targetName),
                    sizeBytes = f.optString("size", "0").toLongOrNull() ?: 0L,
                    modifiedAtMs = parseIsoTimeMs(f.optString("modifiedTime")),
                    conversationCount = appProps?.optString("convs")?.toIntOrNull() ?: 0,
                    messageCount = appProps?.optString("msgs")?.toIntOrNull() ?: 0,
                    mediaCount = appProps?.optString("media")?.toIntOrNull() ?: 0,
                    isE2eeEncrypted = appProps?.optString("e2ee") == "1"
                )
            }
        }
    }

    suspend fun uploadBackupResumable(
        accessToken: String,
        existingFileId: String?,
        fileName: String,
        backupFile: File,
        conversationCount: Int,
        messageCount: Int,
        mediaCount: Int,
        isE2eeEncrypted: Boolean = false,
        onProgress: (Float) -> Unit
    ): Result<DriveBackupFileInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val totalSize = backupFile.length().coerceAtLeast(1L)
            val metadata = JSONObject().apply {
                put("name", fileName)
                if (existingFileId.isNullOrBlank()) {
                    put("parents", org.json.JSONArray(listOf("appDataFolder")))
                }
                put("mimeType", "application/octet-stream")
                put(
                    "appProperties",
                    JSONObject().apply {
                        put("convs", conversationCount.toString())
                        put("msgs", messageCount.toString())
                        put("media", mediaCount.toString())
                        put("e2ee", if (isE2eeEncrypted) "1" else "0")
                        put("v", "3")
                    }
                )
            }

            val fields = URLEncoder.encode("id,name,size,modifiedTime,appProperties", "UTF-8")
            val initUrl = if (existingFileId.isNullOrBlank()) {
                "$DRIVE_UPLOAD_URL?uploadType=resumable&fields=$fields"
            } else {
                "$DRIVE_UPLOAD_URL/$existingFileId?uploadType=resumable&fields=$fields"
            }
            val initBuilder = Request.Builder()
                .url(initUrl)
                .header("Authorization", "Bearer $accessToken")
                .header("X-Upload-Content-Type", "application/octet-stream")
                .header("X-Upload-Content-Length", totalSize.toString())

            val initBody = metadata.toString().toRequestBody(jsonMediaType)
            val initRequest = if (existingFileId.isNullOrBlank()) {
                initBuilder.post(initBody).build()
            } else {
                initBuilder.patch(initBody).build()
            }

            val sessionUri = http.newCall(initRequest).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string().orEmpty()
                    if (resp.code == 404 && !existingFileId.isNullOrBlank()) {
                        return@runCatching uploadBackupResumable(
                            accessToken = accessToken,
                            existingFileId = null,
                            fileName = fileName,
                            backupFile = backupFile,
                            conversationCount = conversationCount,
                            messageCount = messageCount,
                            mediaCount = mediaCount,
                            isE2eeEncrypted = isE2eeEncrypted,
                            onProgress = onProgress
                        ).getOrThrow()
                    }
                    throw IllegalStateException(parseDriveError(errBody, resp.code))
                }
                resp.header("Location")?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Google Drive did not return an upload session URL.")
            }

            val streamingBody = object : RequestBody() {
                override fun contentType() = octetMediaType
                override fun contentLength() = totalSize
                override fun writeTo(sink: BufferedSink) {
                    val buffer = ByteArray(64 * 1024)
                    var uploaded = 0L
                    FileInputStream(backupFile).use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            sink.write(buffer, 0, read)
                            uploaded += read
                            onProgress((uploaded.toFloat() / totalSize.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }

            val uploadReq = Request.Builder()
                .url(sessionUri)
                .header("Authorization", "Bearer $accessToken")
                .put(streamingBody)
                .build()

            http.newCall(uploadReq).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException(parseDriveError(respBody, resp.code))
                }
                val f = JSONObject(respBody)
                DriveBackupFileInfo(
                    fileId = f.optString("id"),
                    name = f.optString("name", fileName),
                    sizeBytes = f.optString("size", totalSize.toString()).toLongOrNull() ?: totalSize,
                    modifiedAtMs = parseIsoTimeMs(f.optString("modifiedTime")).takeIf { it > 0L }
                        ?: System.currentTimeMillis(),
                    conversationCount = conversationCount,
                    messageCount = messageCount,
                    mediaCount = mediaCount,
                    isE2eeEncrypted = isE2eeEncrypted
                )
            }
        }
    }

    suspend fun downloadBackupToFile(
        accessToken: String,
        fileId: String,
        destFile: File,
        expectedBytes: Long,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            destFile.parentFile?.mkdirs()
            val req = Request.Builder()
                .url("$DRIVE_FILES_URL/$fileId?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty()
                    throw IllegalStateException(parseDriveError(err, resp.code))
                }
                val body = resp.body ?: throw IllegalStateException("Empty backup download from Google Drive.")
                val total = (body.contentLength().takeIf { it > 0L } ?: expectedBytes).coerceAtLeast(1L)
                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            destFile
        }
    }

    private fun parseDriveError(raw: String, code: Int): String {
        val msg = runCatching {
            val root = JSONObject(raw)
            root.optJSONObject("error")?.optString("message")?.ifBlank { null }
                ?: root.optString("error_description").ifBlank { null }
        }.getOrNull()
        return when {
            code == 401 -> "Google Drive session expired. Please reconnect your Google account."
            code == 403 && msg?.contains("quota", ignoreCase = true) == true ->
                "Your Google Drive storage is full. Free up space or turn off Include Media."
            !msg.isNullOrBlank() -> msg
            else -> "Google Drive request failed ($code)"
        }
    }

    private fun parseIsoTimeMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
            "yyyy-MM-dd'T'HH:mm:ssX"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(raw)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }
}
