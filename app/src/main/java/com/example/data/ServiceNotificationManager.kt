package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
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
        .connectTimeout(3000, TimeUnit.MILLISECONDS)
        .readTimeout(3000, TimeUnit.MILLISECONDS)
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

    private fun countryNameFromCode(rawCountry: String): String {
        val clean = rawCountry.trim()
        if (clean.length == 2 && clean.all { it.isLetter() }) {
            val full = Locale("", clean.uppercase(Locale.US)).getDisplayCountry(Locale.ENGLISH).trim()
            if (full.isNotBlank()) return full
        }
        return clean
    }

    private fun joinLocationParts(city: String?, region: String?, country: String?): String? {
        val parts = linkedSetOf<String>()
        city?.trim()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        region?.trim()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        country?.trim()?.takeIf { it.isNotBlank() }?.let { parts.add(countryNameFromCode(it)) }
        return if (parts.isEmpty()) null else parts.joinToString(", ").take(120)
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun resolveDeviceGpsLocation(context: Context): String? {
        val appCtx = context.applicationContext
        val hasFine = ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null

        return runCatching {
            val lm = appCtx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@runCatching null
            val providers = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    add(LocationManager.FUSED_PROVIDER)
                }
                if (hasFine) add(LocationManager.GPS_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
                add(LocationManager.PASSIVE_PROVIDER)
            }.distinct()

            var best: Location? = null
            val nowMs = System.currentTimeMillis()
            val maxAgeMs = 24L * 60L * 60L * 1000L
            for (provider in providers) {
                val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
                if (nowMs - loc.time > maxAgeMs) continue
                if (best == null || loc.time > best.time) {
                    best = loc
                }
            }
            val fix = best ?: return@runCatching null
            if (!Geocoder.isPresent()) return@runCatching null
            val geocoder = Geocoder(appCtx, Locale.ENGLISH)
            val addresses = runCatching {
                geocoder.getFromLocation(fix.latitude, fix.longitude, 1)
            }.getOrNull()
            val addr = addresses?.firstOrNull() ?: return@runCatching null
            val city = addr.locality?.takeIf { it.isNotBlank() }
                ?: addr.subAdminArea?.takeIf { it.isNotBlank() }
                ?: addr.subLocality?.takeIf { it.isNotBlank() }
            joinLocationParts(city, addr.adminArea, addr.countryName ?: addr.countryCode)
        }.getOrNull()
    }

    private fun fetchGeoJson(url: String): JSONObject? = runCatching {
        val req = Request.Builder()
            .url(url)
            .addHeader("Accept", "application/json")
            .get()
            .build()
        geoHttp.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) null else JSONObject(body)
        }
    }.getOrNull()

    suspend fun collectLoginContextInfo(context: Context): LoginContextInfo = withContext(Dispatchers.IO) {
        val now = Date()
        val loginDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(now)
        val loginTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val deviceId = getOrCreateDeviceId(context)
        val deviceName = buildDeviceName()

        var ip = "Unavailable"
        // Prefer real on-device GPS/Network location when permission is granted (avoids telecom CGNAT wrong city)
        var location = resolveDeviceGpsLocation(context) ?: "Unavailable"

        // Fixed trusted geolocation endpoints (never user-supplied URLs) ordered by mobile ISP accuracy
        fetchGeoJson("https://ipinfo.io/json")?.let { obj ->
            val parsedIp = obj.optString("ip", "").trim()
            if (parsedIp.isNotBlank()) ip = parsedIp.take(64)
            if (location == "Unavailable") {
                joinLocationParts(
                    obj.optString("city", ""),
                    obj.optString("region", ""),
                    obj.optString("country", "")
                )?.let { location = it }
            }
        }

        if (ip == "Unavailable" || location == "Unavailable") {
            fetchGeoJson("https://ipapi.co/json/")?.let { obj ->
                if (!obj.optBoolean("error", false)) {
                    val parsedIp = obj.optString("ip", "").trim()
                    if (ip == "Unavailable" && parsedIp.isNotBlank()) ip = parsedIp.take(64)
                    if (location == "Unavailable") {
                        joinLocationParts(
                            obj.optString("city", ""),
                            obj.optString("region", ""),
                            obj.optString("country_name", "").ifBlank { obj.optString("country", "") }
                        )?.let { location = it }
                    }
                }
            }
        }

        if (ip == "Unavailable" || location == "Unavailable") {
            fetchGeoJson("https://get.geojs.io/v1/ip/geo.json")?.let { obj ->
                val parsedIp = obj.optString("ip", "").trim()
                if (ip == "Unavailable" && parsedIp.isNotBlank()) ip = parsedIp.take(64)
                if (location == "Unavailable") {
                    joinLocationParts(
                        obj.optString("city", ""),
                        obj.optString("region", ""),
                        obj.optString("country", "")
                    )?.let { location = it }
                }
            }
        }

        if (ip == "Unavailable" || location == "Unavailable") {
            fetchGeoJson("https://ipwho.is/")?.let { obj ->
                if (obj.optBoolean("success", true)) {
                    val parsedIp = obj.optString("ip", "").trim()
                    if (ip == "Unavailable" && parsedIp.isNotBlank()) ip = parsedIp.take(64)
                    if (location == "Unavailable") {
                        joinLocationParts(
                            obj.optString("city", ""),
                            obj.optString("region", ""),
                            obj.optString("country", "")
                        )?.let { location = it }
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
