package com.example.data

import android.net.Uri

/**
 * Shared deep-link builder & parser for UChat user profiles and QR codes.
 *
 * - HTTPS App Links (`https://uchatsocial.pages.dev/u/<username>`) are registered with
 *   `android:autoVerify="true"` in AndroidManifest.xml so Android opens them directly in UChat.
 * - Custom scheme (`uchat://u/<username>`) always launches UChat directly on Android.
 * - When the app is not installed on the recipient's device, shared invites and fallback URLs
 *   explicitly guide them to kindly download the UChat app.
 */
object UChatDeepLinks {
    const val DOWNLOAD_APP_URL = "https://uchatsocial.pages.dev"
    const val APP_NOT_INSTALLED_MESSAGE =
        "Kindly download the UChat app to open this profile link and start chatting: $DOWNLOAD_APP_URL"

    fun sanitizeUsername(raw: String): String =
        raw.trim().removePrefix("@").lowercase()

    fun profileWebLink(username: String): String {
        val clean = sanitizeUsername(username)
        return "https://uchatsocial.pages.dev/u/$clean?app=uchat"
    }

    fun profileAppSchemeLink(username: String): String {
        val clean = sanitizeUsername(username)
        return "uchat://u/$clean"
    }

    fun profileShareMessage(username: String): String {
        val clean = sanitizeUsername(username)
        return buildString {
            appendLine("Message @$clean on UChat:")
            appendLine(profileWebLink(clean))
            appendLine()
            appendLine("Open directly in UChat app: ${profileAppSchemeLink(clean)}")
            append("Don't have UChat installed? Kindly download the UChat app from $DOWNLOAD_APP_URL")
        }
    }

    fun extractProfileUsername(raw: String?, allowBareHandle: Boolean = false): String? {
        val text = raw?.trim().orEmpty()
        if (text.isBlank()) return null

        if (allowBareHandle && text.startsWith("@") && !text.contains(" ")) {
            val handle = sanitizeUsername(text)
            if (handle.matches(Regex("^[a-z0-9._-]{3,24}$"))) return handle
        }

        val uri = runCatching { Uri.parse(text) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        val candidate = when {
            scheme == "uchat" && (host == "u" || host == "profile") -> {
                uri.pathSegments.firstOrNull() ?: uri.getQueryParameter("username") ?: uri.getQueryParameter("u")
            }
            (scheme == "https" || scheme == "http") &&
                (host == "uchatsocial.pages.dev" || host.endsWith(".uchatsocial.pages.dev")) -> {
                val segs = uri.pathSegments
                if (segs.size >= 2 && (segs[0].equals("u", ignoreCase = true) || segs[0].equals("profile", ignoreCase = true))) {
                    segs[1]
                } else {
                    uri.getQueryParameter("u") ?: uri.getQueryParameter("username")
                }
            }
            else -> null
        }
        return candidate?.trim()?.removePrefix("@")?.lowercase()?.takeIf {
            it.length in 3..24 && it.matches(Regex("^[a-z0-9._-]+$"))
        }
    }
}
