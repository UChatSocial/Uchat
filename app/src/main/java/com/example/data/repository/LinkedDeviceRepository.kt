package com.example.data.repository

import android.net.Uri
import com.example.data.model.AppTimestamp
import com.example.data.model.LinkedDevice
import com.example.data.model.ScannedQrLink
import com.example.data.supabase.SupabaseClient
import org.json.JSONArray
import org.json.JSONObject

class LinkedDeviceRepository(
    private val supabase: SupabaseClient
) {
    suspend fun listLinkedDevices(): Result<List<LinkedDevice>> = runCatching {
        val raw = supabase.restRpc("uchat_list_linked_devices", JSONObject())
        val arr = if (raw.isBlank() || raw == "null") JSONArray() else JSONArray(raw)
        List(arr.length()) { idx -> parseLinkedDevice(arr.getJSONObject(idx)) }
    }

    suspend fun approveQrLink(
        code: String,
        customDeviceName: String? = null
    ): Result<LinkedDevice> = runCatching {
        val cleanedCode = normalizeCode(code)
            ?: throw IllegalArgumentException("Invalid UChat Web QR or pairing code.")
        val body = JSONObject().apply {
            put("p_code", cleanedCode)
            if (!customDeviceName.isNullOrBlank()) {
                put("p_custom_device_name", sanitizeLabel(customDeviceName, 60))
            }
        }
        val raw = supabase.restRpc("uchat_approve_qr_link", body)
        parseLinkedDevice(JSONObject(raw))
    }

    suspend fun revokeLinkedDevice(sessionId: String): Result<Boolean> = runCatching {
        val cleanId = sessionId.trim()
        require(UUID_REGEX.matches(cleanId)) { "Invalid session identifier." }
        val body = JSONObject().put("p_session_id", cleanId)
        val raw = supabase.restRpc("uchat_revoke_linked_device", body).trim()
        raw.equals("true", ignoreCase = true)
    }

    suspend fun revokeAllWebDevices(): Result<Int> = runCatching {
        val raw = supabase.restRpc("uchat_revoke_all_web_devices", JSONObject()).trim()
        raw.toIntOrNull() ?: 0
    }

    private fun parseLinkedDevice(obj: JSONObject): LinkedDevice = LinkedDevice(
        id = obj.optString("id", ""),
        deviceName = obj.optString("device_name", "Web Browser").ifBlank { "Web Browser" },
        deviceType = obj.optString("device_type", "web").ifBlank { "web" },
        platform = obj.optString("platform", "Web").ifBlank { "Web" },
        lastActiveAt = AppTimestamp.parseIso(obj.optString("last_active_at", "")),
        createdAt = AppTimestamp.parseIso(obj.optString("created_at", "")),
        expiresAt = AppTimestamp.parseIso(obj.optString("expires_at", "")),
        isCurrent = obj.optBoolean("is_current", false)
    )

    companion object {
        private val HEX_QR_REGEX = Regex("^[a-fA-F0-9]{32,64}$")
        private val PAIRING_CODE_REGEX = Regex("^[A-HJ-NP-Z2-9]{8}$")
        private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

        fun sanitizeLabel(raw: String?, maxLen: Int): String =
            raw.orEmpty()
                .replace(Regex("[\\p{Cntrl}]"), "")
                .trim()
                .take(maxLen)

        fun normalizeCode(raw: String): String? {
            val trimmed = raw.trim()
            if (HEX_QR_REGEX.matches(trimmed)) return trimmed.lowercase()
            val pairClean = trimmed.uppercase().replace(Regex("[^A-Z0-9]"), "")
            if (PAIRING_CODE_REGEX.matches(pairClean)) return pairClean
            return null
        }

        /**
         * Strictly parses a scanned UChat Web QR code:
         *   uchat://link?code=<48-hex>&device=<name>&platform=<platform>
         * or a validated raw QR token / 8-character pairing code.
         * Rejects arbitrary URLs or untrusted payloads.
         */
        fun parseScannedQr(raw: String): ScannedQrLink? {
            val trimmed = raw.trim()
            if (trimmed.isBlank() || trimmed.length > 512) return null

            if (trimmed.startsWith("uchat://link", ignoreCase = true)) {
                val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
                val rawCode = uri.getQueryParameter("code").orEmpty()
                val validCode = normalizeCode(rawCode) ?: return null
                val device = sanitizeLabel(uri.getQueryParameter("device"), 60).ifBlank { "UChat Web Browser" }
                val platform = sanitizeLabel(uri.getQueryParameter("platform"), 40).ifBlank { "Web" }
                return ScannedQrLink(code = validCode, deviceName = device, platform = platform)
            }

            val directCode = normalizeCode(trimmed) ?: return null
            return ScannedQrLink(
                code = directCode,
                deviceName = "UChat Web Browser",
                platform = "Web"
            )
        }
    }
}
