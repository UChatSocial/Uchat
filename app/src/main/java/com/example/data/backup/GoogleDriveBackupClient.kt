package com.example.data.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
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
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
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
    data class Authorized(val accessToken: String) : DriveAuthOutcome
    data class NeedsUserConsent(val pendingIntent: PendingIntent) : DriveAuthOutcome
    data class Failed(val message: String) : DriveAuthOutcome
}

/**
 * Handles Google Identity OAuth authorization (`drive.appdata` + `userinfo.email`) and
 * Google Drive REST API v3 operations in the hidden appDataFolder space (free per-user storage).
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

    private fun buildAuthRequest(): AuthorizationRequest {
        val scopes = listOf(
            Scope(SCOPE_DRIVE_APPDATA),
            Scope(SCOPE_USER_EMAIL)
        )
        return AuthorizationRequest.builder()
            .setRequestedScopes(scopes)
            .build()
    }

    fun backupFileNameForUser(userId: String): String {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "user" }
        return "uchat_backup_${safeUid}.uchatbak"
    }

    suspend fun authorizeDriveAccess(context: Context): DriveAuthOutcome = withContext(Dispatchers.IO) {
        runCatching {
            val result = Tasks.await(
                Identity.getAuthorizationClient(context).authorize(buildAuthRequest())
            )
            if (result.hasResolution()) {
                val pending = result.pendingIntent
                if (pending != null) {
                    DriveAuthOutcome.NeedsUserConsent(pending)
                } else {
                    DriveAuthOutcome.Failed("Google authorization requires user consent, but no prompt was returned.")
                }
            } else {
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    DriveAuthOutcome.Authorized(token)
                } else {
                    DriveAuthOutcome.Failed("Google did not return a Drive access token.")
                }
            }
        }.getOrElse { err ->
            DriveAuthOutcome.Failed(err.message ?: "Unable to connect to Google Drive.")
        }
    }

    suspend fun trySilentAccessToken(context: Context): String? = withContext(Dispatchers.IO) {
        runCatching {
            val result = Tasks.await(
                Identity.getAuthorizationClient(context.applicationContext).authorize(buildAuthRequest())
            )
            if (!result.hasResolution()) result.accessToken?.takeIf { it.isNotBlank() } else null
        }.getOrNull()
    }

    fun extractAuthResultFromIntent(context: Context, intent: Intent?): Result<String> {
        return runCatching {
            val result: AuthorizationResult = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(intent)
            result.accessToken?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Google Drive permission was not granted.")
        }
    }

    suspend fun clearDefaultGoogleAccount(context: Context) {
        runCatching {
            CredentialManager.create(context.applicationContext)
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
                    // If existing file was deleted remotely, caller can retry without fileId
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
