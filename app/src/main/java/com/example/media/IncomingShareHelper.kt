package com.example.media

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class StagedShareItem(
    val id: String = UUID.randomUUID().toString(),
    val localFilePath: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val messageType: String // "image", "audio", "document"
)

data class IncomingSharePayload(
    val id: String = UUID.randomUUID().toString(),
    val sharedText: String = "",
    val items: List<StagedShareItem> = emptyList(),
    val blockedVideoCount: Int = 0,
    val rejectedReasons: List<String> = emptyList()
) {
    val hasSendableContent: Boolean
        get() = sharedText.isNotBlank() || items.isNotEmpty()
}

/**
 * Extracts and stages content shared from other Android apps via ACTION_SEND / ACTION_SEND_MULTIPLE
 * (text, images, PDF, MP3, FLAC, WAV, ZIP, PPT/PPTX, DOC/DOCX) while strictly blocking MP4/video files.
 */
object IncomingShareHelper {

    fun isShareIntent(intent: Intent?): Boolean {
        val action = intent?.action ?: return false
        return action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE
    }

    suspend fun extractFromIntent(context: Context, intent: Intent): IncomingSharePayload? =
        withContext(Dispatchers.IO) {
            if (!isShareIntent(intent)) return@withContext null

            val appCtx = context.applicationContext
            val rawText = buildString {
                val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
                val body = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                if (subject.isNotBlank() && body.isNotBlank() && !body.contains(subject)) {
                    append(subject).append('\n').append(body)
                } else if (body.isNotBlank()) {
                    append(body)
                } else if (subject.isNotBlank()) {
                    append(subject)
                }
            }.take(4000)

            val uris = collectSharedUris(intent)
            val intentMime = intent.type

            // If someone shared a video MIME type without stream URIs, still notify that videos are blocked
            if (uris.isEmpty()) {
                if (AttachmentPolicy.isBlockedVideoType(mimeType = intentMime)) {
                    return@withContext IncomingSharePayload(
                        blockedVideoCount = 1,
                        rejectedReasons = listOf(AttachmentPolicy.BLOCKED_VIDEO_MESSAGE)
                    )
                }
                return@withContext if (rawText.isNotBlank()) {
                    IncomingSharePayload(sharedText = rawText)
                } else {
                    null
                }
            }

            val stageDir = File(appCtx.cacheDir, "shared_imports").apply { mkdirs() }
            val staged = mutableListOf<StagedShareItem>()
            var blockedVideos = 0
            val rejected = mutableListOf<String>()

            for (uri in uris.take(10)) {
                val rawName = MediaUtils.queryDisplayName(appCtx, uri)
                    ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                    ?: "shared_file"
                val resolvedMime = AttachmentPolicy.resolveUriMimeType(appCtx, uri, rawName)
                    ?: intentMime

                if (AttachmentPolicy.isBlockedVideoType(mimeType = resolvedMime, fileName = rawName)) {
                    blockedVideos++
                    continue
                }

                // Read stream safely with ceiling (16 MB for images before compression, 8 MB for docs/audio)
                val maxReadBytes = if (resolvedMime?.startsWith("image/") == true ||
                    AttachmentPolicy.classifyAllowedMessageType(resolvedMime, rawName) == "image"
                ) {
                    20 * 1024 * 1024
                } else {
                    AttachmentPolicy.MAX_ATTACHMENT_BYTES
                }

                val readBytes = runCatching {
                    appCtx.contentResolver.openInputStream(uri)?.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > maxReadBytes) {
                                return@use null
                            }
                            out.write(buf, 0, n)
                        }
                        out.toByteArray()
                    }
                }.getOrNull()

                if (readBytes == null) {
                    rejected.add("$rawName exceeds the 8 MB limit or could not be read.")
                    continue
                }
                if (readBytes.isEmpty()) {
                    rejected.add("$rawName is empty.")
                    continue
                }

                // Magic-byte verification against disguised MP4/video files
                if (AttachmentPolicy.isBlockedVideoType(
                        mimeType = resolvedMime,
                        fileName = rawName,
                        headerBytes = readBytes
                    )
                ) {
                    blockedVideos++
                    continue
                }

                val messageType = AttachmentPolicy.classifyAllowedMessageType(
                    mimeType = resolvedMime,
                    fileName = rawName,
                    headerBytes = readBytes
                )
                if (messageType == null) {
                    rejected.add("$rawName is not a supported file type.")
                    continue
                }

                val finalName = AttachmentPolicy.ensureFileExtension(rawName, resolvedMime)
                val finalMime = AttachmentPolicy.resolveMimeType(
                    fileName = finalName,
                    declaredMime = resolvedMime,
                    category = when (messageType) {
                        "image" -> "images"
                        "audio" -> "audio"
                        else -> "documents"
                    }
                )
                val ext = AttachmentPolicy.extractExtension(finalName).ifBlank { "bin" }
                val stageFile = File(stageDir, "share_${UUID.randomUUID().toString().take(12)}.$ext")
                runCatching { stageFile.writeBytes(readBytes) }.onFailure {
                    rejected.add("Could not stage $finalName.")
                    continue
                }

                staged.add(
                    StagedShareItem(
                        localFilePath = stageFile.absolutePath,
                        displayName = finalName,
                        mimeType = finalMime,
                        sizeBytes = readBytes.size.toLong(),
                        messageType = messageType
                    )
                )
            }

            if (blockedVideos > 0) {
                rejected.add(0, AttachmentPolicy.BLOCKED_VIDEO_MESSAGE)
            }

            IncomingSharePayload(
                sharedText = rawText,
                items = staged,
                blockedVideoCount = blockedVideos,
                rejectedReasons = rejected
            )
        }

    fun cleanupPayload(payload: IncomingSharePayload?) {
        payload?.items?.forEach { item ->
            runCatching { File(item.localFilePath).delete() }
        }
    }

    private fun collectSharedUris(intent: Intent): List<Uri> {
        val result = linkedSetOf<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val single: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (single != null) result.add(single)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list: ArrayList<Uri>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list?.forEach { result.add(it) }
            }
        }
        val clip = intent.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i)?.uri?.let { result.add(it) }
            }
        }
        return result.toList()
    }
}
