package com.example.media

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import java.util.Locale

/**
 * Central attachment validation & MIME classification policy for UChat.
 *
 * Supported file formats:
 * - Text & Images (JPG, PNG, WEBP, GIF, BMP, HEIC/HEIF)
 * - Documents & Archives (PDF, DOC, DOCX, PPT, PPTX, ZIP, TXT, CSV, RTF)
 * - Audio (MP3, FLAC, WAV, OGG, AAC, OPUS, WMA)
 *
 * Strictly blocked:
 * - MP4 and ALL video formats (by message type, MIME type, file extension, and magic header bytes).
 */
object AttachmentPolicy {

    const val MAX_ATTACHMENT_BYTES: Int = 8 * 1024 * 1024 // 8 MB
    const val BLOCKED_VIDEO_MESSAGE = "Video and MP4 files are not supported in UChat."

    val SUPPORTED_DOCUMENT_MIME_TYPES: Array<String> = arrayOf(
        "application/pdf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "application/zip",
        "application/x-zip-compressed",
        "application/x-zip",
        "multipart/x-zip",
        "text/plain",
        "text/csv",
        "application/rtf",
        "application/octet-stream"
    )

    val SUPPORTED_AUDIO_MIME_TYPES: Array<String> = arrayOf(
        "audio/mpeg",
        "audio/mp3",
        "audio/flac",
        "audio/x-flac",
        "audio/wav",
        "audio/x-wav",
        "audio/vnd.wave",
        "audio/wave",
        "audio/ogg",
        "audio/aac",
        "audio/opus",
        "audio/*"
    )

    private val BLOCKED_VIDEO_EXTENSIONS = setOf(
        "mp4", "m4v", "mov", "mkv", "avi", "webm", "3gp", "3g2",
        "wmv", "flv", "mpeg", "mpg", "mpe", "ts", "mts", "m2ts",
        "ogv", "vob", "f4v", "rm", "rmvb", "asf", "divx"
    )

    private val ALLOWED_IMAGE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif"
    )

    private val ALLOWED_AUDIO_EXTENSIONS = setOf(
        "mp3", "flac", "wav", "ogg", "aac", "opus", "wma"
    )

    private val ALLOWED_DOCUMENT_EXTENSIONS = setOf(
        "pdf", "doc", "docx", "ppt", "pptx", "zip", "txt", "csv", "md", "rtf"
    )

    private val VIDEO_FTYP_BRANDS = setOf(
        "isom", "iso2", "iso3", "iso4", "iso5", "iso6",
        "mp41", "mp42", "avc1", "hev1", "hvc1", "mp71",
        "M4V ", "M4VP", "qt  ", "3gp4", "3gp5", "3gp6",
        "3gp7", "3g2a", "3g2b", "MSNV", "NDAS", "NDSC",
        "NDSH", "NDSM", "NDSP", "NDSS", "NDXC", "f4v "
    )

    fun extractExtension(fileName: String?): String {
        if (fileName.isNullOrBlank()) return ""
        val clean = fileName.substringBefore('?').substringBefore('#').trim()
        val dot = clean.lastIndexOf('.')
        if (dot < 0 || dot == clean.lastIndex) return ""
        return clean.substring(dot + 1).lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
    }

    fun isBlockedVideoType(
        messageType: String? = null,
        mimeType: String? = null,
        fileName: String? = null,
        headerBytes: ByteArray? = null
    ): Boolean {
        if (messageType.equals("video", ignoreCase = true)) return true
        val normMime = mimeType?.trim()?.lowercase(Locale.US).orEmpty()
        if (normMime.startsWith("video/")) return true
        if (normMime == "application/mp4") return true

        val ext = extractExtension(fileName)
        if (ext in BLOCKED_VIDEO_EXTENSIONS) return true

        // Skip magic-byte MP4 check only for internal recorded voice notes (.m4a)
        if (!messageType.equals("voice", ignoreCase = true) && headerBytes != null) {
            if (hasVideoMagicHeader(headerBytes)) return true
        }
        return false
    }

    fun hasVideoMagicHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        // ISO Base Media / MP4 / MOV / 3GP: bytes 4..7 == "ftyp"
        if (bytes[4] == 'f'.code.toByte() &&
            bytes[5] == 't'.code.toByte() &&
            bytes[6] == 'y'.code.toByte() &&
            bytes[7] == 'p'.code.toByte()
        ) {
            val brand = String(bytes, 8, 4, Charsets.US_ASCII)
            if (brand in VIDEO_FTYP_BRANDS) return true
        }
        // Matroska / WebM EBML header: 0x1A 0x45 0xDF 0xA3
        if (bytes[0] == 0x1A.toByte() &&
            bytes[1] == 0x45.toByte() &&
            bytes[2] == 0xDF.toByte() &&
            bytes[3] == 0xA3.toByte()
        ) {
            return true
        }
        // AVI: "RIFF" .... "AVI "
        if (bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'A'.code.toByte() &&
            bytes[9] == 'V'.code.toByte() &&
            bytes[10] == 'I'.code.toByte()
        ) {
            return true
        }
        // FLV: "FLV\x01"
        if (bytes[0] == 'F'.code.toByte() &&
            bytes[1] == 'L'.code.toByte() &&
            bytes[2] == 'V'.code.toByte() &&
            bytes[3] == 0x01.toByte()
        ) {
            return true
        }
        return false
    }

    /**
     * Classifies an incoming or picked file into `"image"`, `"audio"`, or `"document"`,
     * or returns `null` if the file is unsupported or blocked (e.g., MP4/video).
     */
    fun classifyAllowedMessageType(
        mimeType: String?,
        fileName: String?,
        headerBytes: ByteArray? = null
    ): String? {
        if (isBlockedVideoType(mimeType = mimeType, fileName = fileName, headerBytes = headerBytes)) {
            return null
        }

        val normMime = mimeType?.trim()?.lowercase(Locale.US).orEmpty()
        val ext = extractExtension(fileName)

        if (normMime.startsWith("image/") || ext in ALLOWED_IMAGE_EXTENSIONS) {
            return "image"
        }
        if (normMime.startsWith("audio/") || ext in ALLOWED_AUDIO_EXTENSIONS) {
            // Double-check against MP4 container audio/video confusion
            if (ext == "mp4" || normMime == "audio/mp4") return null
            return "audio"
        }
        if (ext in ALLOWED_DOCUMENT_EXTENSIONS) {
            return "document"
        }
        if (normMime == "application/pdf" ||
            normMime == "application/msword" ||
            normMime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
            normMime == "application/vnd.ms-powerpoint" ||
            normMime == "application/vnd.openxmlformats-officedocument.presentationml.presentation" ||
            normMime == "application/zip" ||
            normMime == "application/x-zip-compressed" ||
            normMime == "application/x-zip" ||
            normMime == "multipart/x-zip" ||
            normMime == "text/plain" ||
            normMime == "text/csv" ||
            normMime == "application/rtf"
        ) {
            return "document"
        }
        return null
    }

    fun resolveMimeType(
        fileName: String?,
        declaredMime: String? = null,
        category: String = "documents"
    ): String {
        val ext = extractExtension(fileName)
        when (ext) {
            "pdf" -> return "application/pdf"
            "doc" -> return "application/msword"
            "docx" -> return "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "ppt" -> return "application/vnd.ms-powerpoint"
            "pptx" -> return "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "zip" -> return "application/zip"
            "txt" -> return "text/plain"
            "csv" -> return "text/csv"
            "rtf" -> return "application/rtf"
            "mp3" -> return "audio/mpeg"
            "flac" -> return "audio/flac"
            "wav" -> return "audio/wav"
            "ogg" -> return "audio/ogg"
            "aac" -> return "audio/aac"
            "opus" -> return "audio/opus"
            "m4a" -> return "audio/mp4"
            "jpg", "jpeg" -> return "image/jpeg"
            "png" -> return "image/png"
            "webp" -> return "image/webp"
            "gif" -> return "image/gif"
        }
        if (!declaredMime.isNullOrBlank() && declaredMime != "application/octet-stream" && !declaredMime.startsWith("video/")) {
            return declaredMime
        }
        if (ext.isNotBlank()) {
            val mapped = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            if (!mapped.isNullOrBlank() && !mapped.startsWith("video/")) return mapped
        }
        return when (category) {
            "images" -> "image/jpeg"
            "audio" -> "audio/mpeg"
            "voice" -> "audio/mp4"
            else -> "application/octet-stream"
        }
    }

    fun ensureFileExtension(displayName: String, mimeType: String?): String {
        if (extractExtension(displayName).isNotBlank()) return displayName
        val ext = when (mimeType?.lowercase(Locale.US)) {
            "application/pdf" -> "pdf"
            "application/msword" -> "doc"
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
            "application/vnd.ms-powerpoint" -> "ppt"
            "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
            "application/zip", "application/x-zip-compressed", "application/x-zip" -> "zip"
            "audio/mpeg", "audio/mp3" -> "mp3"
            "audio/flac", "audio/x-flac" -> "flac"
            "audio/wav", "audio/x-wav", "audio/vnd.wave", "audio/wave" -> "wav"
            "audio/ogg" -> "ogg"
            "text/plain" -> "txt"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/jpeg" -> "jpg"
            else -> ""
        }
        return if (ext.isNotBlank()) "$displayName.$ext" else displayName
    }

    fun resolveUriMimeType(context: Context, uri: Uri, fileName: String?): String? {
        val resolverType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        if (!resolverType.isNullOrBlank() && resolverType != "application/octet-stream") {
            return resolverType
        }
        val ext = extractExtension(fileName ?: uri.lastPathSegment)
        if (ext.isNotBlank()) {
            return resolveMimeType(fileName ?: uri.lastPathSegment, resolverType)
        }
        return resolverType
    }

    fun fileBadgeLabel(fileName: String?, messageType: String): String {
        val ext = extractExtension(fileName)
        if (ext.isNotBlank()) return ext.uppercase(Locale.US).take(4)
        return when (messageType) {
            "audio" -> "AUDIO"
            "image" -> "IMG"
            else -> "FILE"
        }
    }

    fun previewPrefixForFile(fileName: String?, messageType: String): String {
        val ext = extractExtension(fileName)
        return when {
            messageType == "audio" || ext in ALLOWED_AUDIO_EXTENSIONS -> "🎵"
            ext == "pdf" -> "📕"
            ext == "ppt" || ext == "pptx" -> "📊"
            ext == "doc" || ext == "docx" -> "📝"
            ext == "zip" -> "🗜️"
            else -> "📄"
        }
    }
}
