package com.example.data.supabase

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.LoginContextInfo
import com.example.data.ServiceNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

private val Context.uchatSessionStore by preferencesDataStore(name = "uchat_session_v2")
private const val AUTH_TAG = "UChatAuth"
private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
private val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")
private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,24}$")

private val DISPOSABLE_EMAIL_DOMAINS = setOf(
    "10minutemail.com", "10minutemail.net", "10minutemail.org", "10mail.org",
    "20minutemail.com", "33mail.com", "anonbox.net", "bccto.me",
    "burnermail.io", "byom.de", "cock.li", "cuvox.de", "dayrep.com",
    "discard.email", "discardmail.com", "discardmail.de", "dispostable.com",
    "dodgit.com", "dropmail.me", "einrot.com", "emailfake.com",
    "emailondeck.com", "emailtemp.info", "emailtemporario.com.br",
    "fakemail.net", "fakemailgenerator.com", "fakeinbox.com",
    "fleckens.hu", "getairmail.com", "getnada.com", "generator.email",
    "grr.la", "guerrillamail.biz", "guerrillamail.com", "guerrillamail.de",
    "guerrillamail.info", "guerrillamail.net", "guerrillamail.org",
    "guerrillamailblock.com", "harakirimail.com", "inboxalias.com",
    "inboxbear.com", "inboxkitten.com", "instantemailaddress.com",
    "jetable.org", "kasmail.com", "koszmail.pl", "kurzepost.de",
    "letthemeatspam.com", "mail-temp.com", "mailcatch.com", "maildrop.cc",
    "mailexpire.com", "mailforspam.com", "mailinator.com", "mailinator.net",
    "mailinator.org", "mailinator2.com", "mailismagic.com", "mailmate.com",
    "mailmetrash.com", "mailmoat.com", "mailnesia.com", "mailnull.com",
    "mailsac.com", "mailtemp.info", "mailtothis.com", "meltmail.com",
    "mintemail.com", "mohmal.com", "mt2014.com", "mt2015.com",
    "mytemp.email", "mytempemail.com", "mytrashmail.com", "nada.email",
    "nada.ltd", "nospam.ze.tc", "nospamfor.us", "nowmymail.com",
    "objectmail.com", "one-time.email", "onewaymail.com", "opayq.com",
    "ownmail.net", "pookmail.com", "proxymail.eu", "putthisinyourspamdatabase.com",
    "quickinbox.com", "rcpt.at", "rhyta.com", "sharklasers.com",
    "shiftmail.com", "spam4.me", "spamavert.com", "spambob.com",
    "spambog.com", "spambog.de", "spambox.us", "spamex.com",
    "spamfree24.org", "spamgourmet.com", "spamherelots.com", "spamhole.com",
    "spaml.com", "spaml.de", "spamobox.com", "spamspot.com", "spamthis.co.uk",
    "superrito.com", "teleworm.us", "temp-mail.io", "temp-mail.org",
    "temp-mail.ru", "temp.email", "tempail.com", "tempalias.com",
    "tempemail.biz", "tempemail.co.za", "tempemail.com", "tempemail.net",
    "tempinbox.co.uk", "tempinbox.com", "tempmail.de", "tempmail.email",
    "tempmail.io", "tempmail.it", "tempmail.net", "tempmail.org",
    "tempmail.plus", "tempmailaddress.com", "tempmailo.com", "tempr.email",
    "temporaryemail.net", "temporaryforwarding.com", "temporaryinbox.com",
    "temporarymailaddress.com", "throwaway.email", "throwawayemailaddress.com",
    "throwawaymail.com", "tmail.ws", "tmpmail.net", "tmpmail.org",
    "trash-mail.at", "trash-mail.com", "trash-mail.de", "trashmail.at",
    "trashmail.com", "trashmail.de", "trashmail.io", "trashmail.me",
    "trashmail.net", "trashmail.org", "trashmail.ws", "trashmailer.com",
    "trashymail.com", "wegwerfmail.de", "wegwerfmail.net", "wegwerfmail.org",
    "yopmail.com", "yopmail.fr", "yopmail.net", "yuurok.com", "zehnminuten.de",
    "zippymail.info"
)

private fun isDisposableEmailDomain(email: String): Boolean {
    val domain = email.substringAfterLast('@', "").trim().lowercase()
    if (domain.isBlank()) return false
    val parts = domain.split('.').filter { it.isNotBlank() }
    for (i in 0..(parts.size - 2)) {
        val candidate = parts.subList(i, parts.size).joinToString(".")
        if (candidate in DISPOSABLE_EMAIL_DOMAINS) return true
    }
    return false
}

data class SignupOtpSendResult(
    val email: String,
    val cooldownSeconds: Int = 60,
    val expiresInSeconds: Int = 600
)

data class UChatSession(
    val userId: String,
    val username: String,
    val displayName: String,
    val sessionToken: String
)

enum class AuthEventKind { SIGN_UP, SIGN_IN }

data class PendingAuthEvent(
    val userId: String,
    val kind: AuthEventKind,
    val serverAlertSent: Boolean,
    val loginInfo: LoginContextInfo? = null
)

/**
 * Keystore-independent authentication manager backed by Supabase Postgres RPC functions
 * (pgcrypto bcrypt password hashing + 256-bit SHA-256 hashed server sessions).
 * Works identically in the emulator and on any GitHub-built APK with zero SHA-1 or email-rate-limit issues.
 */
class UChatAuthManager(private val appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val keyUserId = stringPreferencesKey("user_id")
    private val keyUsername = stringPreferencesKey("username")
    private val keyDisplayName = stringPreferencesKey("display_name")
    private val keySessionToken = stringPreferencesKey("session_token")

    private val fastPrefs by lazy {
        appContext.getSharedPreferences("uchat_session_fast", Context.MODE_PRIVATE)
    }

    private val accountsPrefs by lazy {
        appContext.getSharedPreferences("uchat_saved_accounts_v1", Context.MODE_PRIVATE)
    }

    private val _session = MutableStateFlow<UChatSession?>(readFastSession())
    val session: StateFlow<UChatSession?> = _session.asStateFlow()

    private val _savedAccounts = MutableStateFlow<List<UChatSession>>(readSavedAccounts())
    val savedAccounts: StateFlow<List<UChatSession>> = _savedAccounts.asStateFlow()

    private val _initializing = MutableStateFlow(_session.value == null)
    val initializing: StateFlow<Boolean> = _initializing.asStateFlow()

    @Volatile
    private var pendingAuthEvent: PendingAuthEvent? = null

    fun consumePendingAuthEvent(userId: String): PendingAuthEvent? {
        val current = pendingAuthEvent ?: return null
        if (current.userId != userId) return null
        pendingAuthEvent = null
        return current
    }

    init {
        val fastRestored = _session.value
        if (fastRestored != null) {
            upsertSavedAccount(fastRestored)
            scope.launch { verifyRestoredSession(fastRestored.sessionToken) }
        } else {
            scope.launch {
                try {
                    val prefs = appContext.uchatSessionStore.data.first()
                    val uid = prefs[keyUserId].orEmpty()
                    val username = prefs[keyUsername].orEmpty()
                    val displayName = prefs[keyDisplayName].orEmpty()
                    val token = prefs[keySessionToken].orEmpty()
                    if (uid.isNotBlank() && token.isNotBlank()) {
                        val migrated = UChatSession(uid, username, displayName, token)
                        _session.value = migrated
                        writeFastSession(migrated)
                        scope.launch { verifyRestoredSession(token) }
                    }
                } catch (e: Exception) {
                    Log.w(AUTH_TAG, "Failed restoring local session: ${e.message}")
                } finally {
                    _initializing.value = false
                }
            }
        }
    }

    private fun readFastSession(): UChatSession? {
        return runCatching {
            val uid = fastPrefs.getString("user_id", "").orEmpty()
            val token = fastPrefs.getString("session_token", "").orEmpty()
            if (uid.isBlank() || token.isBlank()) return null
            val username = fastPrefs.getString("username", "").orEmpty()
            val displayName = fastPrefs.getString("display_name", username).orEmpty()
            UChatSession(uid, username, displayName, token)
        }.getOrNull()
    }

    private fun writeFastSession(session: UChatSession) {
        fastPrefs.edit()
            .putString("user_id", session.userId)
            .putString("username", session.username)
            .putString("display_name", session.displayName)
            .putString("session_token", session.sessionToken)
            .commit()
    }

    private suspend fun verifyRestoredSession(token: String) {
        val current = _session.value
        if (current != null && current.sessionToken == token) {
            val isTesterUid = current.userId.startsWith("tst_")
            if ((BuildConfig.TESTER_ONLY_BUILD && !isTesterUid) || (!BuildConfig.TESTER_ONLY_BUILD && isTesterUid)) {
                clearLocalSession()
                return
            }
        }
        if (!SupabaseConfig.isConfigured) return
        runCatching {
            val deviceId = ServiceNotificationManager.getOrCreateDeviceId(appContext)
            val deviceName = ServiceNotificationManager.buildDeviceName()
            val payload = JSONObject()
                .put("p_device_id", deviceId)
                .put("p_device_name", deviceName)
                .toString()

            fun executeValidate(bodyJson: String): Pair<Int, String> {
                val req = Request.Builder()
                    .url("${SupabaseConfig.baseUrl}/rest/v1/rpc/uchat_validate_session")
                    .addHeader("apikey", SupabaseConfig.anonKey)
                    .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                    .addHeader("x-uchat-token", token)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "application/json")
                    .post(bodyJson.toRequestBody(JSON_MEDIA))
                    .build()
                return http.newCall(req).execute().use { resp ->
                    resp.code to resp.body?.string().orEmpty().trim()
                }
            }

            var (code, body) = executeValidate(payload)
            if (code == 404 || (code !in 200..299 && body.lowercase().contains("p_device_id"))) {
                val fallback = executeValidate("{}")
                code = fallback.first
                body = fallback.second
            }
            if (code in 200..299 && (body == "null" || body == "\"\"")) {
                if (_session.value?.sessionToken == token) {
                    clearLocalSession()
                }
            }
        }
    }

    fun currentUserId(): String? = _session.value?.userId?.takeIf { it.isNotBlank() }

    fun currentSessionToken(): String? = _session.value?.sessionToken?.takeIf { it.isNotBlank() }

    fun validateUsernameFormat(raw: String): String? {
        val cleaned = raw.trim().lowercase().removePrefix("@")
        if (cleaned.length < 3) return "Username must be at least 3 characters."
        if (cleaned.length > 24) return "Username must be 24 characters or fewer."
        if (!USERNAME_REGEX.matches(cleaned)) return "Use only lowercase letters, numbers, and underscores."
        return null
    }

    suspend fun checkUsernameAvailable(rawUsername: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val cleaned = rawUsername.trim().lowercase().removePrefix("@")
        val formatErr = validateUsernameFormat(cleaned)
        if (formatErr != null) return@withContext Result.failure(IllegalArgumentException(formatErr))
        try {
            SupabaseConfig.requireConfigured()
            val payload = JSONObject().put("p_username", cleaned).toString()
            val req = Request.Builder()
                .url("${SupabaseConfig.baseUrl}/rest/v1/rpc/uchat_username_available")
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty().trim()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(extractRpcError(text, resp.code)))
                }
                Result.success(text.equals("true", ignoreCase = true))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapNetworkError(e)))
        }
    }

    fun validateEmailFormat(raw: String): String? {
        val cleaned = raw.trim().lowercase()
        if (cleaned.isBlank()) return "Please enter your email address."
        if (cleaned.length > 160 || !EMAIL_REGEX.matches(cleaned)) {
            return "Please enter a valid email address."
        }
        if (isDisposableEmailDomain(cleaned)) {
            return "Temporary or disposable email addresses are not allowed. Please use a permanent email."
        }
        return null
    }

    suspend fun sendSignupOtp(rawEmail: String): Result<SignupOtpSendResult> = withContext(Dispatchers.IO) {
        try {
            if (BuildConfig.TESTER_ONLY_BUILD) {
                return@withContext Result.failure(
                    IllegalStateException("Sign up is disabled in the Exclusive Tester app. Please sign in with your admin-issued Test ID.")
                )
            }
            SupabaseConfig.requireConfigured()
            val email = rawEmail.trim().lowercase()
            val emailErr = validateEmailFormat(email)
            if (emailErr != null) {
                return@withContext Result.failure(IllegalArgumentException(emailErr))
            }

            val payload = JSONObject().put("email", email).toString()
            val req = Request.Builder()
                .url("${SupabaseConfig.baseUrl}/functions/v1/send-signup-otp")
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty().trim()
                val obj = runCatching { JSONObject(text) }.getOrNull()
                if (!resp.isSuccessful) {
                    val serverErr = obj?.optString("error").orEmpty()
                        .ifBlank { obj?.optString("message").orEmpty() }
                    val friendly = when {
                        resp.code == 404 ->
                            "Email OTP function is not deployed yet. Deploy `send-signup-otp` in Supabase Edge Functions."
                        serverErr.isNotBlank() -> serverErr
                        else -> extractRpcError(text, resp.code)
                    }
                    return@withContext Result.failure(IllegalStateException(friendly))
                }
                Result.success(
                    SignupOtpSendResult(
                        email = obj?.optString("email", email)?.ifBlank { email } ?: email,
                        cooldownSeconds = obj?.optInt("cooldown_seconds", 60)?.coerceAtLeast(15) ?: 60,
                        expiresInSeconds = obj?.optInt("expires_in_seconds", 600)?.coerceAtLeast(60) ?: 600
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapNetworkError(e)))
        }
    }

    suspend fun verifySignupOtp(
        rawEmail: String,
        rawCode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            SupabaseConfig.requireConfigured()
            val email = rawEmail.trim().lowercase()
            val emailErr = validateEmailFormat(email)
            if (emailErr != null) {
                return@withContext Result.failure(IllegalArgumentException(emailErr))
            }
            val code = rawCode.filter { it.isDigit() }
            if (code.length != 6) {
                return@withContext Result.failure(IllegalArgumentException("Please enter the 6-digit verification code."))
            }

            val payload = JSONObject()
                .put("p_email", email)
                .put("p_code", code)
                .toString()

            val req = Request.Builder()
                .url("${SupabaseConfig.baseUrl}/rest/v1/rpc/uchat_verify_signup_otp")
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty().trim()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(extractRpcError(text, resp.code)))
                }
                val obj = runCatching { JSONObject(text) }.getOrNull()
                val token = obj?.optString("verification_token", "").orEmpty().trim()
                if (token.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Verification succeeded but no token was returned. Please try again.")
                    )
                }
                Result.success(token)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapNetworkError(e)))
        }
    }

    suspend fun signUp(
        rawUsername: String,
        rawDisplayName: String,
        password: String,
        rawEmail: String,
        verificationToken: String
    ): Result<UChatSession> = withContext(Dispatchers.IO) {
        try {
            if (BuildConfig.TESTER_ONLY_BUILD) {
                return@withContext Result.failure(
                    IllegalStateException("Sign up is disabled in the Exclusive Tester app. Please sign in with your admin-issued Test ID.")
                )
            }
            SupabaseConfig.requireConfigured()
            val email = rawEmail.trim().lowercase()
            val emailErr = validateEmailFormat(email)
            if (emailErr != null) {
                return@withContext Result.failure(IllegalArgumentException(emailErr))
            }
            val cleanToken = verificationToken.trim()
            if (cleanToken.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Please verify your email address first."))
            }
            val username = rawUsername.trim().lowercase().removePrefix("@")
            val formatErr = validateUsernameFormat(username)
            if (formatErr != null) {
                return@withContext Result.failure(IllegalArgumentException(formatErr))
            }
            val displayName = rawDisplayName.trim().take(60)
            if (displayName.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Please enter your name."))
            }
            if (password.length < 6) {
                return@withContext Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
            }

            val payload = JSONObject()
                .put("p_username", username)
                .put("p_display_name", displayName)
                .put("p_password", password)
                .put("p_email", email)
                .put("p_verification_token", cleanToken)
                .toString()

            val req = Request.Builder()
                .url("${SupabaseConfig.baseUrl}/rest/v1/rpc/uchat_signup")
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(extractRpcError(text, resp.code)))
                }
                val parsedObj = JSONObject(text)
                val session = parseSession(parsedObj)
                    ?: return@withContext Result.failure(IllegalStateException("Invalid sign-up response from Supabase."))
                // Record auth event BEFORE saveSession emits _session so MainActivity never misses it
                pendingAuthEvent = PendingAuthEvent(
                    userId = session.userId,
                    kind = AuthEventKind.SIGN_UP,
                    serverAlertSent = parsedObj.optBoolean("welcome_sent", false)
                )
                saveSession(session)
                Result.success(session)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapNetworkError(e)))
        }
    }

    suspend fun sendPasswordResetOtp(
        rawUsername: String,
        rawEmail: String
    ): Result<SignupOtpSendResult> = withContext(Dispatchers.IO) {
        try {
            SupabaseConfig.requireConfigured()
            val username = rawUsername.trim().lowercase().removePrefix("@")
            val usernameErr = validateUsernameFormat(username)
            if (usernameErr != null) {
                return@withContext Result.failure(IllegalArgumentException(usernameErr))
            }
            val email = rawEmail.trim().lowercase()
            if (email.isBlank() || email.length > 160 || !EMAIL_REGEX.matches(email)) {
                return@withContext Result.failure(IllegalArgumentException("Please enter a valid email address."))
            }

            val payload = JSONObject()
                .put("purpose", "reset")
                .put("username", username)
                .put("email", email)
                .toString()

            val req = Request.Builder()
                .url("${SupabaseConfig.baseUrl}/functions/v1/send-signup-otp")
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty().trim()
                val obj = runCatching { JSONObject(text) }.getOrNull()
                if (!resp.isSuccessful) {
                    val serverErr = obj?.optString("error").orEmpty()
                        .ifBlank { obj?.optString("message").orEmpty() }
                    val friendly = when {
                        resp.code == 404 ->
                            "Reset function is not deployed yet. Re-deploy `send-signup-otp` in Supabase Edge Functions."
                        serverErr.isNotBlank() -> serverErr
                        else -> extractRpcError(text, resp.code)
                    }
                    return@withContext Result.failure(IllegalStateException(friendly))
                }
                Result.success(
                    SignupOtpSendResult(
                        email = obj?.optString("email", email)?.ifBlank { email } ?: email,
                        cooldownSeconds = obj?.optInt("cooldown_seconds", 60)?.coerceAtLeast(15) ?: 60,
                        expiresInSeconds = obj?.optInt("expires_in_seconds", 600)?.coerceAtLeast(60) ?: 600
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapNetworkError(e)))
        }
    }

    suspend fun verifyPasswordResetOtp(
        rawUsername: String,
        rawEmail: String,
        rawCode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            SupabaseConfig.requireConfigured()
            val username = rawUsername.trim().lowercase().removePrefix("@")
            val usernameErr = validateUsernameFormat(username)
            if (usernameErr != null) {
                return@withContext Result.failure(IllegalArgumentException(usernameErr))
            }
            val email = rawEmail.trim().lowercase()
            if (email.isBlank() || email.length > 160 || !EMAIL_REGEX.matches(email)) {
                return@withContext Result.failure(IllegalArgumentException("Please enter a valid email address."))
            }
            val code = rawCode.filter { it.isDigit() }
            if (code.length != 6) {
                return@withContext Result.failure(IllegalArgumentException("Please enter the 6-digit verification code."))
            }

            val payload = JSONObject()
                .put("p_username", username)
                .put("p_email", email)
                .put("p_code", code)
                .toString()

            val req = Request.Builder()
                .url("${SupabaseConfig.baseUrl}/rest/v1/rpc/uchat_verify_password_reset_otp")
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty().trim()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(extractRpcError(text, resp.code)))
                }
                val obj = runCatching { JSONObject(text) }.getOrNull()
                val token = obj?.optString("reset_token", "").orEmpty().trim()
                if (token.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Verification succeeded but no reset token was returned. Please try again.")
                    )
                }
                Result.success(token)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapNetworkError(e)))
        }
    }

    suspend fun resetPasswordWithToken(
        rawUsername: String,
        rawEmail: String,
        resetToken: String,
        newPassword: String,
        confirmPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            SupabaseConfig.requireConfigured()
            val username = rawUsername.trim().lowercase().removePrefix("@")
            val usernameErr = validateUsernameFormat(username)
            if (usernameErr != null) {
                return@withContext Result.failure(IllegalArgumentException(usernameErr))
            }
            val email = rawEmail.trim().lowercase()
            if (email.isBlank() || email.length > 160 || !EMAIL_REGEX.matches(email)) {
                return@withContext Result.failure(IllegalArgumentException("Please enter a valid email address."))
            }
            val cleanToken = resetToken.trim()
            if (cleanToken.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Please verify your reset code first."))
            }
            if (newPassword.length < 6) {
                return@withContext Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
            }
            if (newPassword != confirmPassword) {
                return@withContext Result.failure(IllegalArgumentException("Passwords do not match."))
            }

            val payload = JSONObject()
                .put("p_username", username)
                .put("p_email", email)
                .put("p_reset_token", cleanToken)
                .put("p_new_password", newPassword)
                .toString()

            val req = Request.Builder()
                .url("${SupabaseConfig.baseUrl}/rest/v1/rpc/uchat_reset_password_with_token")
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(extractRpcError(text, resp.code)))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapNetworkError(e)))
        }
    }

    suspend fun signIn(
        rawUsername: String,
        password: String
    ): Result<UChatSession> = withContext(Dispatchers.IO) {
        try {
            SupabaseConfig.requireConfigured()
            val username = rawUsername.trim().lowercase().removePrefix("@")
            if (username.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Please enter your @username."))
            }
            if (password.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Please enter your password."))
            }

            // Collect device/IP/location/date/time quickly (max 2.5s) to pass straight into uchat_signin
            val loginInfo = withTimeoutOrNull(3_500L) {
                ServiceNotificationManager.collectLoginContextInfo(appContext)
            } ?: ServiceNotificationManager.buildLocalFallbackLoginContext(appContext)

            val fullPayload = JSONObject()
                .put("p_username", username)
                .put("p_password", password)
                .put("p_device_id", loginInfo.deviceId)
                .put("p_device_name", loginInfo.deviceName)
                .put("p_ip_address", loginInfo.ipAddress)
                .put("p_location", loginInfo.location)
                .put("p_login_date", loginInfo.loginDate)
                .put("p_login_time", loginInfo.loginTime)
                .put("p_tester_only", BuildConfig.TESTER_ONLY_BUILD)
                .toString()

            val fullReq = Request.Builder()
                .url("${SupabaseConfig.baseUrl}/rest/v1/rpc/uchat_signin")
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .post(fullPayload.toRequestBody(JSON_MEDIA))
                .build()

            var serverAlertSent = true
            var responseCode: Int
            var responseText: String
            http.newCall(fullReq).execute().use { resp ->
                responseCode = resp.code
                responseText = resp.body?.string().orEmpty()
            }

            // Graceful fallback ONLY for the regular main app on older Supabase databases.
            // Exclusive Tester builds strictly require the v10 9-arg uchat_signin device-lock RPC.
            val lowerBody = responseText.lowercase()
            val missingOverload = responseCode == 404 || (
                responseCode !in 200..299 && (
                    lowerBody.contains("could not find the function") ||
                        lowerBody.contains("p_tester_only") ||
                        lowerBody.contains("p_device_id")
                    )
                )
            if (missingOverload) {
                if (BuildConfig.TESTER_ONLY_BUILD) {
                    return@withContext Result.failure(
                        IllegalStateException("Exclusive Tester device lock requires the latest supabase_schema.sql update in Supabase SQL Editor.")
                    )
                }

                // First try 8-arg signature (v9) without p_tester_only
                val v9Payload = JSONObject()
                    .put("p_username", username)
                    .put("p_password", password)
                    .put("p_device_id", loginInfo.deviceId)
                    .put("p_device_name", loginInfo.deviceName)
                    .put("p_ip_address", loginInfo.ipAddress)
                    .put("p_location", loginInfo.location)
                    .put("p_login_date", loginInfo.loginDate)
                    .put("p_login_time", loginInfo.loginTime)
                    .toString()
                val v9Req = Request.Builder()
                    .url("${SupabaseConfig.baseUrl}/rest/v1/rpc/uchat_signin")
                    .addHeader("apikey", SupabaseConfig.anonKey)
                    .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "application/json")
                    .post(v9Payload.toRequestBody(JSON_MEDIA))
                    .build()
                http.newCall(v9Req).execute().use { resp ->
                    responseCode = resp.code
                    responseText = resp.body?.string().orEmpty()
                }

                val lowerV9 = responseText.lowercase()
                if (responseCode == 404 || (responseCode !in 200..299 && (lowerV9.contains("could not find the function") || lowerV9.contains("p_device_id")))) {
                    serverAlertSent = false
                    val legacyPayload = JSONObject()
                        .put("p_username", username)
                        .put("p_password", password)
                        .toString()
                    val legacyReq = Request.Builder()
                        .url("${SupabaseConfig.baseUrl}/rest/v1/rpc/uchat_signin")
                        .addHeader("apikey", SupabaseConfig.anonKey)
                        .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                        .addHeader("Content-Type", "application/json")
                        .addHeader("Accept", "application/json")
                        .post(legacyPayload.toRequestBody(JSON_MEDIA))
                        .build()
                    http.newCall(legacyReq).execute().use { resp ->
                        responseCode = resp.code
                        responseText = resp.body?.string().orEmpty()
                    }
                }
            }

            if (responseCode !in 200..299) {
                return@withContext Result.failure(IllegalStateException(extractRpcError(responseText, responseCode)))
            }
            val parsedObj = JSONObject(responseText)
            val serverError = parsedObj.optString("error", "").trim()
            if (serverError.isNotBlank()) {
                return@withContext Result.failure(IllegalStateException(serverError))
            }
            val session = parseSession(parsedObj)
                ?: return@withContext Result.failure(IllegalStateException("Invalid sign-in response from Supabase."))
            val alertDeliveredByServer = serverAlertSent && parsedObj.optBoolean("login_alert_sent", false)

            // Record auth event BEFORE saveSession emits _session so MainActivity never races with AuthScreen unmount
            pendingAuthEvent = PendingAuthEvent(
                userId = session.userId,
                kind = AuthEventKind.SIGN_IN,
                serverAlertSent = alertDeliveredByServer,
                loginInfo = loginInfo
            )
            saveSession(session)
            Result.success(session)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapNetworkError(e)))
        }
    }

    private fun revokeTokenAsync(token: String?) {
        if (token.isNullOrBlank() || !SupabaseConfig.isConfigured) return
        scope.launch {
            runCatching {
                val req = Request.Builder()
                    .url("${SupabaseConfig.baseUrl}/rest/v1/rpc/uchat_signout")
                    .addHeader("apikey", SupabaseConfig.anonKey)
                    .addHeader("Authorization", "Bearer ${SupabaseConfig.anonKey}")
                    .addHeader("x-uchat-token", token)
                    .addHeader("Content-Type", "application/json")
                    .post("{}".toRequestBody(JSON_MEDIA))
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    suspend fun signOut(beforeSignOut: suspend () -> Unit = {}) {
        signOutCurrentAccount(switchToNextIfAvailable = false, beforeSignOut = beforeSignOut)
    }

    /**
     * Immediately signs out the currently active account locally (never blocked by network calls),
     * optionally switches straight to another saved account, and revokes the old session in the background.
     */
    suspend fun signOutCurrentAccount(
        switchToNextIfAvailable: Boolean = true,
        beforeSignOut: suspend () -> Unit = {}
    ) {
        withContext(NonCancellable) {
            val current = _session.value
            val remaining = if (current != null) {
                _savedAccounts.value.filterNot { it.userId == current.userId }
            } else {
                _savedAccounts.value
            }

            val allowSwitch = switchToNextIfAvailable && !BuildConfig.TESTER_ONLY_BUILD && current?.userId?.startsWith("tst_") != true
            if (allowSwitch && remaining.isNotEmpty()) {
                val nextAccount = remaining.first()
                _savedAccounts.value = remaining
                persistSavedAccounts(remaining)
                _session.value = nextAccount
                writeFastSession(nextAccount)
                runCatching {
                    appContext.uchatSessionStore.edit { prefs ->
                        prefs[keyUserId] = nextAccount.userId
                        prefs[keyUsername] = nextAccount.username
                        prefs[keyDisplayName] = nextAccount.displayName
                        prefs[keySessionToken] = nextAccount.sessionToken
                    }
                }
            } else {
                _session.value = null
                _savedAccounts.value = remaining
                persistSavedAccounts(remaining)
                fastPrefs.edit().clear().commit()
                runCatching { appContext.uchatSessionStore.edit { it.clear() } }
            }

            // Never block UI sign-out on flaky device networks; perform server cleanup in long-lived IO scope
            scope.launch {
                runCatching { beforeSignOut() }
                revokeTokenAsync(current?.sessionToken)
            }
        }
    }

    /**
     * Immediately logs out a specific saved account (either another saved account or the active one).
     */
    suspend fun signOutSpecificAccount(
        target: UChatSession,
        beforeSignOutIfCurrent: suspend () -> Unit = {}
    ) {
        withContext(NonCancellable) {
            if (_session.value?.userId == target.userId) {
                signOutCurrentAccount(
                    switchToNextIfAvailable = true,
                    beforeSignOut = beforeSignOutIfCurrent
                )
            } else {
                removeSavedAccount(target.userId)
                revokeTokenAsync(target.sessionToken)
            }
        }
    }

    /**
     * Immediately logs out EVERY saved account on this device and returns straight to the login screen.
     */
    suspend fun signOutAllAccounts(beforeSignOut: suspend () -> Unit = {}) {
        withContext(NonCancellable) {
            val tokens = buildSet {
                _session.value?.sessionToken?.takeIf { it.isNotBlank() }?.let { add(it) }
                _savedAccounts.value.forEach { acc ->
                    if (acc.sessionToken.isNotBlank()) add(acc.sessionToken)
                }
            }
            _session.value = null
            _savedAccounts.value = emptyList()
            fastPrefs.edit().clear().commit()
            accountsPrefs.edit().clear().commit()
            runCatching { appContext.uchatSessionStore.edit { it.clear() } }

            scope.launch {
                runCatching { beforeSignOut() }
                tokens.forEach { token -> revokeTokenAsync(token) }
            }
        }
    }

    suspend fun clearLocalSession() {
        val currentUid = _session.value?.userId
        _session.value = null
        fastPrefs.edit().clear().commit()
        runCatching { appContext.uchatSessionStore.edit { it.clear() } }
        if (!currentUid.isNullOrBlank()) {
            removeSavedAccount(currentUid)
        }
    }

    suspend fun switchAccount(target: UChatSession) {
        saveSession(target)
    }

    suspend fun updateLocalSessionProfile(userId: String, username: String, displayName: String) {
        val cleanName = displayName.trim().take(60)
        val cleanUsername = username.trim().lowercase().take(24)
        if (cleanName.isBlank() && cleanUsername.isBlank()) return
        val current = _session.value
        if (current != null && current.userId == userId) {
            val nextSession = current.copy(
                username = cleanUsername.ifBlank { current.username },
                displayName = cleanName.ifBlank { current.displayName }
            )
            if (nextSession != current) {
                saveSession(nextSession)
                return
            }
        }
        val updatedList = _savedAccounts.value.map { acc ->
            if (acc.userId == userId) {
                acc.copy(
                    username = cleanUsername.ifBlank { acc.username },
                    displayName = cleanName.ifBlank { acc.displayName }
                )
            } else {
                acc
            }
        }
        if (updatedList != _savedAccounts.value) {
            _savedAccounts.value = updatedList
            persistSavedAccounts(updatedList)
        }
    }

    fun removeSavedAccount(userId: String) {
        val updated = _savedAccounts.value.filterNot { it.userId == userId }
        _savedAccounts.value = updated
        persistSavedAccounts(updated)
    }

    private suspend fun saveSession(session: UChatSession) {
        _session.value = session
        writeFastSession(session)
        upsertSavedAccount(session)
        appContext.uchatSessionStore.edit { prefs ->
            prefs[keyUserId] = session.userId
            prefs[keyUsername] = session.username
            prefs[keyDisplayName] = session.displayName
            prefs[keySessionToken] = session.sessionToken
        }
    }

    private fun upsertSavedAccount(session: UChatSession) {
        val next = if (BuildConfig.TESTER_ONLY_BUILD || session.userId.startsWith("tst_")) {
            listOf(session)
        } else {
            listOf(session) + _savedAccounts.value.filterNot { it.userId == session.userId }
        }
        _savedAccounts.value = next.take(5)
        persistSavedAccounts(_savedAccounts.value)
    }

    private fun readSavedAccounts(): List<UChatSession> {
        return runCatching {
            val raw = accountsPrefs.getString("accounts_json", "[]").orEmpty()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uid = obj.optString("user_id", "")
                    val token = obj.optString("session_token", "")
                    if (uid.isNotBlank() && token.isNotBlank()) {
                        add(
                            UChatSession(
                                userId = uid,
                                username = obj.optString("username", ""),
                                displayName = obj.optString("display_name", ""),
                                sessionToken = token
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistSavedAccounts(list: List<UChatSession>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { acc ->
                arr.put(
                    JSONObject()
                        .put("user_id", acc.userId)
                        .put("username", acc.username)
                        .put("display_name", acc.displayName)
                        .put("session_token", acc.sessionToken)
                )
            }
            accountsPrefs.edit().putString("accounts_json", arr.toString()).commit()
        }
    }

    private fun parseSession(obj: JSONObject): UChatSession? {
        val uid = obj.optString("user_id", "")
        val token = obj.optString("session_token", "")
        if (uid.isBlank() || token.isBlank()) return null
        val username = obj.optString("username", "")
        val displayName = obj.optString("display_name", username)
        return UChatSession(uid, username, displayName, token)
    }

    private fun extractRpcError(body: String, code: Int): String {
        val parsed = runCatching { JSONObject(body) }.getOrNull()
        val msg = parsed?.optString("message")
            ?.ifBlank { parsed.optString("details") }
            ?.ifBlank { parsed.optString("hint") }
            .orEmpty()
        val lower = msg.lowercase()
        return when {
            lower.contains("could not find the function") ||
                (lower.contains("function") && lower.contains("does not exist")) ||
                (lower.contains("relation") && lower.contains("does not exist")) ||
                lower.contains("could not find the table") ->
                if (msg.isNotBlank()) {
                    "Database function/table missing: $msg"
                } else {
                    "Supabase database needs setup. Run the SQL update in your Supabase Dashboard → SQL Editor, then try again."
                }
            code == 401 ->
                "Invalid Supabase API key (HTTP 401). Check SUPABASE_ANON_KEY in Secrets."
            msg.isNotBlank() -> msg
            else -> "Request failed (HTTP $code)"
        }
    }

    private fun mapNetworkError(e: Exception): String = when (e) {
        is UnknownHostException ->
            "Cannot reach Supabase (${SupabaseConfig.hostDisplay.ifBlank { "check SUPABASE_URL" }}). Check your internet connection."
        is SocketTimeoutException ->
            "Connection to Supabase timed out. Please try again."
        is ConnectException, is IOException ->
            "Network error connecting to Supabase: ${e.message ?: "please check internet connection"}."
        else -> e.message ?: "Authentication failed. Please try again."
    }
}
