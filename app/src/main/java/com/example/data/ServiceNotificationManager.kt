package com.example.data

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.data.model.UserProfile
import com.example.data.supabase.SupabaseClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val SVC_NOTIF_TAG = "ServiceNotification"
private const val DEVICE_PREFS = "uchat_device_identity_v1"
private const val KEY_DEVICE_ID = "device_installation_id"

data class LoginContextInfo(
    val deviceId: String,
    val deviceName: String,
    val ipAddress: String,
    val location: String,
    val loginDate: String,
    val loginTime: String
)

/**
 * Manages the automated official "Service Notification" account:
 * - Only account in UChat with NO username, verified blue badge, UChat logo avatar, and replies locked.
 * - Sends automated Welcome message on new account creation.
 * - Detects login on another device and sends automated New Login Detected alert with date, time, IP, device, and location.
 */
object ServiceNotificationManager {

    private val geoHttp = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(2500, TimeUnit.MILLISECONDS)
        .build()

    fun getOrCreateDeviceId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_ID, "").orEmpty()
        if (existing.isNotBlank()) return existing
        val created = "and_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    fun buildDeviceName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val combined = when {
            manufacturer.isBlank() && model.isBlank() -> "Android Device"
            model.lowercase(Locale.US).startsWith(manufacturer.lowercase(Locale.US)) -> model
            else -> "$manufacturer $model".trim()
        }
        return combined.replaceFirstChar { it.uppercase() }.take(80)
    }

    fun buildLocalFallbackLoginContext(context: Context): LoginContextInfo {
        val now = Date()
        return LoginContextInfo(
            deviceId = getOrCreateDeviceId(context),
            deviceName = buildDeviceName(),
            ipAddress = "Unavailable",
            location = "Unavailable",
            loginDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(now),
            loginTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        )
    }

    fun buildWelcomeMessage(username: String): String {
        val clean = username.trim().removePrefix("@")
        return buildString {
            appendLine("🎉 Welcome to UChat!")
            appendLine("Your UChat account has been successfully created with this username @$clean . You're all set to connect and chat.")
            append("Made with ❤️ in India 🇮🇳")
        }
    }

    fun buildNewLoginDetectedMessage(info: LoginContextInfo): String = buildString {
        appendLine("New Login Detected – UChat")
        appendLine()
        appendLine("A new login to your UChat account was detected.")
        appendLine()
        appendLine("📅 Date: ${info.loginDate}")
        appendLine("🕒 Time: ${info.loginTime}")
        appendLine("🌐 IP Address: ${info.ipAddress}")
        appendLine("📱 Device: ${info.deviceName}")
        append("📍 Location: ${info.location}")
    }

    suspend fun collectLoginContextInfo(context: Context): LoginContextInfo = withContext(Dispatchers.IO) {
        val now = Date()
        val loginDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(now)
        val loginTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val deviceId = getOrCreateDeviceId(context)
        val deviceName = buildDeviceName()

        var ip = "Unavailable"
        var location = "Unavailable"

        // Fixed trusted geolocation endpoints (never user-supplied URLs) with short timeout + fallback
        runCatching {
            val req = Request.Builder()
                .url("https://ipwho.is/")
                .addHeader("Accept", "application/json")
                .get()
                .build()
            geoHttp.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val obj = JSONObject(body)
                    if (obj.optBoolean("success", true)) {
                        val parsedIp = obj.optString("ip", "").trim()
                        if (parsedIp.isNotBlank()) ip = parsedIp.take(64)
                        val city = obj.optString("city", "").trim()
                        val region = obj.optString("region", "").trim()
                        val country = obj.optString("country", "").trim()
                        val locParts = listOf(city, region, country).filter { it.isNotBlank() }
                        if (locParts.isNotEmpty()) {
                            location = locParts.joinToString(", ").take(120)
                        }
                    }
                }
            }
        }

        if (ip == "Unavailable" || location == "Unavailable") {
            runCatching {
                val fallbackReq = Request.Builder()
                    .url("https://ipapi.co/json/")
                    .addHeader("Accept", "application/json")
                    .get()
                    .build()
                geoHttp.newCall(fallbackReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val obj = JSONObject(body)
                        val parsedIp = obj.optString("ip", "").trim()
                        if (ip == "Unavailable" && parsedIp.isNotBlank()) {
                            ip = parsedIp.take(64)
                        }
                        if (location == "Unavailable") {
                            val city = obj.optString("city", "").trim()
                            val region = obj.optString("region", "").trim()
                            val country = obj.optString("country_name", "").trim()
                            val locParts = listOf(city, region, country).filter { it.isNotBlank() }
                            if (locParts.isNotEmpty()) {
                                location = locParts.joinToString(", ").take(120)
                            }
                        }
                    }
                }
            }
        }

        LoginContextInfo(
            deviceId = deviceId,
            deviceName = deviceName,
            ipAddress = ip,
            location = location,
            loginDate = loginDate,
            loginTime = loginTime
        )
    }

    /**
     * Triggers the automated Welcome message from Service Notification on new account creation.
     * Safe & idempotent: the Postgres RPC ensures it is only delivered once per account,
     * and also registers the signup device so future logins on other devices are detected immediately.
     */
    suspend fun notifyNewAccountCreated(
        context: Context,
        supabase: SupabaseClient,
        username: String
    ) = withContext(Dispatchers.IO) {
        val deviceId = getOrCreateDeviceId(context)
        val deviceName = buildDeviceName()
        val cleanUsername = username.trim().removePrefix("@")
        runCatching {
            val payload = JSONObject()
                .put("p_username", cleanUsername)
                .put("p_device_id", deviceId)
                .put("p_device_name", deviceName)
            supabase.restRpc("uchat_service_send_welcome", payload)
            supabase.notifyLocalChange("conversations", "messages", "chat_prefs")
        }.onFailure { err ->
            Log.w(SVC_NOTIF_TAG, "Welcome service notification skipped: ${err.message}")
        }
    }

    /**
     * Records this device login for an existing account and triggers the automated
     * "New Login Detected – UChat" message from Service Notification immediately on every
     * explicit sign-in or whenever a new unrecognized device opens the account.
     */
    suspend fun recordLoginAndNotify(
        context: Context,
        supabase: SupabaseClient,
        isExplicitLogin: Boolean = false,
        customDeviceName: String? = null,
        preCollectedInfo: LoginContextInfo? = null
    ) = withContext(Dispatchers.IO) {
        val info = preCollectedInfo ?: collectLoginContextInfo(context)
        val targetDeviceName = customDeviceName?.takeIf { it.isNotBlank() } ?: info.deviceName
        val basePayload = JSONObject()
            .put("p_device_id", if (customDeviceName != null) "web_${UUID.randomUUID().toString().replace("-", "").take(16)}" else info.deviceId)
            .put("p_device_name", targetDeviceName)
            .put("p_ip_address", info.ipAddress)
            .put("p_location", info.location)
            .put("p_login_date", info.loginDate)
            .put("p_login_time", info.loginTime)
        val payloadWithFlag = JSONObject(basePayload.toString())
            .put("p_is_explicit_login", isExplicitLogin)

        val result = runCatching {
            supabase.restRpc("uchat_service_record_device_login", payloadWithFlag)
        }.recoverCatching { err ->
            val msg = err.message.orEmpty().lowercase(Locale.US)
            if (msg.contains("could not find the function") || msg.contains("p_is_explicit_login")) {
                supabase.restRpc("uchat_service_record_device_login", basePayload)
            } else {
                throw err
            }
        }

        result.onSuccess { res ->
            if (res.trim().equals("true", ignoreCase = true) || isExplicitLogin) {
                supabase.notifyLocalChange("conversations", "messages", "chat_prefs")
            }
        }.onFailure { err ->
            Log.w(SVC_NOTIF_TAG, "Login alert notification warning: ${err.message}")
        }
    }

    suspend fun recordLoginAndNotifyIfOtherDevice(
        context: Context,
        supabase: SupabaseClient
    ) = recordLoginAndNotify(context, supabase, isExplicitLogin = false)

    fun syntheticServiceProfile(): UserProfile = UserProfile(
        id = UserProfile.SERVICE_NOTIFICATION_UID,
        userId = UserProfile.SERVICE_NOTIFICATION_UID,
        username = "",
        usernameLower = "",
        displayName = UserProfile.SERVICE_NOTIFICATION_NAME,
        displayNameLower = UserProfile.SERVICE_NOTIFICATION_NAME.lowercase(Locale.US),
        about = "Official automated notifications and security alerts from UChat.",
        avatarBase64 = UserProfile.SERVICE_NOTIFICATION_AVATAR_MARKER,
        online = false,
        showLastSeen = false,
        showOnline = false,
        showAbout = true,
        showProfilePhoto = true,
        showBirthday = false,
        readReceipts = false,
        discoverable = false,
        isAdmin = false,
        isAffiliate = false,
        isServiceAccount = true,
        noOneCanReply = true
    )
}
