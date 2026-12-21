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
 * - Videos (MP4, M4V, MOV, MKV, AVI, WEBM, 3GP — max 100 MB, max 3 minutes)
 * - Documents & Archives (PDF, DOC, DOCX, PPT, PPTX, ZIP, TXT, CSV, RTF)
 * - Audio (MP3, FLAC, WAV, OGG, AAC, OPUS, WMA)
 */
object AttachmentPolicy {

    const val MAX_ATTACHMENT_BYTES: Int = 8 * 1024 * 1024 // 8 MB (docs, audio)
    const val MAX_VIDEO_BYTES: Long = 100L * 1024L * 1024L // 100 MB
    const val MAX_VIDEO_DURATION_SEC: Int = 180 // 3 minutes
    const val MAX_VIDEO_DURATION_MS: Long = 180_000L // 3 minutes
    const val BLOCKED_VIDEO_MESSAGE = "Video exceeds the 100 MB or 3 minute limit."

    val SUPPORTED_VIDEO_MIME_TYPES: Array<String> = arrayOf(
        "video/mp4",
        "video/quicktime",
        "video/webm",
        "video/3gpp",
        "video/3gpp2",
        "video/x-matroska",
        "video/x-msvideo",
        "video/*"
    )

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

    private val ALLOWED_VIDEO_EXTENSIONS = setOf(
        "mp4", "m4v", "mov", "mkv", "avi", "webm", "3gp", "3g2"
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

    fun extractExtension(fileName: String?): String {
        if (fileName.isNullOrBlank()) return ""
        val clean = fileName.substringBefore('?').substringBefore('#').trim()
        val dot = clean.lastIndexOf('.')
        if (dot < 0 || dot == clean.lastIndex) return ""
        return clean.substring(dot + 1).lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
    }

    /**
     * Videos are now supported (max 100 MB, max 3 minutes) via streaming Cloudflare R2 transfer.
     * Kept for source compatibility with legacy call sites.
     */
    fun isBlockedVideoType(
        messageType: String? = null,
        mimeType: String? = null,
        fileName: String? = null,
        headerBytes: ByteArray? = null
    ): Boolean = false

    fun isVideoFormat(
        messageType: String? = null,
        mimeType: String? = null,
        fileName: String? = null
    ): Boolean {
        if (messageType.equals("video", ignoreCase = true)) return true
        val normMime = mimeType?.trim()?.lowercase(Locale.US).orEmpty()
        if (normMime.startsWith("video/") || normMime == "application/mp4") return true
        val ext = extractExtension(fileName)
        return ext in ALLOWED_VIDEO_EXTENSIONS
    }

    /**
     * Classifies an incoming or picked file into `"image"`, `"video"`, `"audio"`, or `"document"`,
     * or returns `null` if the file format is unsupported.
     */
    fun classifyAllowedMessageType(
        mimeType: String?,
        fileName: String?,
        headerBytes: ByteArray? = null
    ): String? {
        val normMime = mimeType?.trim()?.lowercase(Locale.US).orEmpty()
        val ext = extractExtension(fileName)

        if (isVideoFormat(mimeType = normMime, fileName = fileName)) {
            return "video"
        }
        if (normMime.startsWith("image/") || ext in ALLOWED_IMAGE_EXTENSIONS) {
            return "image"
        }
        if (normMime.startsWith("audio/") || ext in ALLOWED_AUDIO_EXTENSIONS) {
            if (ext == "mp4" || normMime == "audio/mp4") return "video"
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
            "mp4", "m4v" -> return "video/mp4"
            "mov" -> return "video/quicktime"
            "webm" -> return "video/webm"
            "mkv" -> return "video/x-matroska"
            "avi" -> return "video/x-msvideo"
            "3gp" -> return "video/3gpp"
            "3g2" -> return "video/3gpp2"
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
        if (!declaredMime.isNullOrBlank() && declaredMime != "application/octet-stream") {
            return declaredMime
        }
        if (ext.isNotBlank()) {
            val mapped = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            if (!mapped.isNullOrBlank()) return mapped
        }
        return when (category) {
            "images" -> "image/jpeg"
            "videos", "video" -> "video/mp4"
            "audio" -> "audio/mpeg"
            "voice" -> "audio/mp4"
            else -> "application/octet-stream"
        }
    }

    fun ensureFileExtension(displayName: String, mimeType: String?): String {
        if (extractExtension(displayName).isNotBlank()) return displayName
        val ext = when (mimeType?.lowercase(Locale.US)) {
            "video/mp4" -> "mp4"
            "video/quicktime" -> "mov"
            "video/webm" -> "webm"
            "video/x-matroska" -> "mkv"
            "video/x-msvideo" -> "avi"
            "video/3gpp" -> "3gp"
            "video/3gpp2" -> "3g2"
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
            "video" -> "MP4"
            "audio" -> "AUDIO"
            "image" -> "IMG"
            else -> "FILE"
        }
    }

    fun previewPrefixForFile(fileName: String?, messageType: String): String {
        val ext = extractExtension(fileName)
        return when {
            messageType == "video" || ext in ALLOWED_VIDEO_EXTENSIONS -> "🎬"
            messageType == "audio" || ext in ALLOWED_AUDIO_EXTENSIONS -> "🎵"
            ext == "pdf" -> "📕"
            ext == "ppt" || ext == "pptx" -> "📊"
            ext == "doc" || ext == "docx" -> "📝"
            ext == "zip" -> "🗜️"
            else -> "📄"
        }
    }
}
