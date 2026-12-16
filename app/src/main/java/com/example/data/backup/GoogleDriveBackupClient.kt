package com.example.data.backup

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.MutableContextWrapper
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.R
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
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
import java.security.SecureRandom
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
    val mediaCount: Int = 0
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
    private const val USERINFO_URL = "https://www.googleapis.com/oauth2/v2/userinfo"

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val octetMediaType = "application/octet-stream".toMediaType()

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    private fun buildAuthRequest(includeEmailScope: Boolean): AuthorizationRequest {
        val scopes = buildList {
            add(Scope(SCOPE_DRIVE_APPDATA))
            if (includeEmailScope) {
                add(Scope(SCOPE_USER_EMAIL))
            }
        }
        return AuthorizationRequest.builder()
            .setRequestedScopes(scopes)
            .build()
    }

    private fun generateNonce(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING)
    }

    fun backupFileNameForUser(userId: String): String {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "user" }
        return "uchat_backup_${safeUid}.uchatbak"
    }

    /**
     * Prompts the user to select a Google account via Credential Manager first (recommended by
     * Google Identity docs so the app's default Google account is established cleanly), falling
     * back to Play Services AuthorizationClient directly if Credential Manager is unavailable.
     */
    suspend fun authorizeDriveAccess(
        context: Context,
        knownEmail: String? = null,
        forceAccountPicker: Boolean = false
    ): DriveAuthOutcome {
        val activity = context.findActivity()
            ?: return DriveAuthOutcome.Failed("Unable to open Google sign-in from this screen.")

        var signedInProfile: GoogleAccountProfile? = null
        if (forceAccountPicker || knownEmail.isNullOrBlank()) {
            val webClientId = runCatching {
                activity.getString(R.string.default_web_client_id).trim()
            }.getOrDefault("")
            if (webClientId.isNotBlank()) {
                val credResult = signInGoogleAccountWithCredentialManager(activity, webClientId)
                when (credResult) {
                    is CredentialStepResult.Success -> signedInProfile = credResult.profile
                    is CredentialStepResult.UserCancelled -> {
                        return DriveAuthOutcome.Failed("Google account selection was cancelled.")
                    }
                    is CredentialStepResult.UnavailableOrSkipped -> {
                        // Gracefully fall back to AuthorizationClient's built-in account chooser.
                    }
                }
            }
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val request = buildAuthRequest(includeEmailScope = signedInProfile == null)
                val result = Tasks.await(
                    Identity.getAuthorizationClient(activity).authorize(request)
                )
                if (result.hasResolution()) {
                    val pending = result.pendingIntent
                    if (pending != null) {
                        DriveAuthOutcome.NeedsUserConsent(pending, signedInProfile)
                    } else {
                        DriveAuthOutcome.Failed("Google authorization requires user consent, but no prompt was returned.")
                    }
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        DriveAuthOutcome.Authorized(token, signedInProfile)
                    } else {
                        DriveAuthOutcome.Failed("Google did not return a Drive access token.")
                    }
                }
            }.getOrElse { err ->
                DriveAuthOutcome.Failed(describeAuthThrowable(err))
            }
        }
    }

    private sealed interface CredentialStepResult {
        data class Success(val profile: GoogleAccountProfile) : CredentialStepResult
        data object UserCancelled : CredentialStepResult
        data object UnavailableOrSkipped : CredentialStepResult
    }

    private suspend fun signInGoogleAccountWithCredentialManager(
        activity: Activity,
        webClientId: String
    ): CredentialStepResult {
        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetSignInWithGoogleOption.Builder(serverClientId = webClientId)
                .setNonce(generateNonce())
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val mutableContext = MutableContextWrapper(activity)
            val response = credentialManager.getCredential(
                context = mutableContext,
                request = request
            )
            val cred = response.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val email = googleCred.id.trim()
                val name = googleCred.displayName?.trim()?.ifBlank { null }
                if (email.isNotBlank()) {
                    CredentialStepResult.Success(GoogleAccountProfile(email = email, displayName = name))
                } else {
                    CredentialStepResult.UnavailableOrSkipped
                }
            } else {
                CredentialStepResult.UnavailableOrSkipped
            }
        } catch (_: GetCredentialCancellationException) {
            CredentialStepResult.UserCancelled
        } catch (_: GoogleIdTokenParsingException) {
            CredentialStepResult.UnavailableOrSkipped
        } catch (_: GetCredentialException) {
            CredentialStepResult.UnavailableOrSkipped
        } catch (_: Throwable) {
            CredentialStepResult.UnavailableOrSkipped
        }
    }

    suspend fun trySilentAccessToken(context: Context): String? = withContext(Dispatchers.IO) {
        val targetContext: Context = context.findActivity() ?: context.applicationContext
        runCatching {
            val result = Tasks.await(
                Identity.getAuthorizationClient(targetContext)
                    .authorize(buildAuthRequest(includeEmailScope = true))
            )
            if (!result.hasResolution()) result.accessToken?.takeIf { it.isNotBlank() } else null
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
            Result.failure(IllegalStateException(describeApiException(e, resultCode)))
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(describeAuthThrowable(t)))
        }
    }

    private fun describeAuthThrowable(err: Throwable): String {
        val root = (err as? ExecutionException)?.cause ?: err
        return if (root is ApiException) {
            describeApiException(root, Activity.RESULT_CANCELED)
        } else {
            root.message?.takeIf { it.isNotBlank() } ?: "Unable to connect to Google Drive."
        }
    }

    private fun describeApiException(e: ApiException, resultCode: Int): String {
        return when (e.statusCode) {
            CommonStatusCodes.DEVELOPER_ERROR ->
                "Google Drive OAuth error (code 10: DEVELOPER_ERROR). Ensure this app build's SHA-1 is registered in Google Cloud Console."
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
    }

    suspend fun fetchAccountProfile(accessToken: String): Result<GoogleAccountProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(USERINFO_URL)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Google profile lookup failed (${resp.code})")
                }
                val obj = JSONObject(body)
                val email = obj.optString("email", "").trim()
                val name = obj.optString("name", "").trim().ifBlank { null }
                if (email.isBlank()) throw IllegalStateException("Google email unavailable")
                GoogleAccountProfile(email = email, displayName = name)
            }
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
                    mediaCount = appProps?.optString("media")?.toIntOrNull() ?: 0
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
                        put("v", "2")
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
                    mediaCount = mediaCount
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
