package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class VideoMetadata(
    val durationMs: Long,
    val durationSec: Int,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val displayName: String,
    val mimeType: String
)

/**
 * Streaming video inspection, thumbnail extraction, transfer speed formatting,
 * and zero-permission Gallery (MediaStore Movies/UChat) exporter.
 * Never buffers full video files into RAM so 100 MB videos work smoothly on all devices.
 */
object VideoMediaHelper {
    private const val STREAM_BUFFER_SIZE = 64 * 1024

    fun thumbnailFileForVideo(videoFileOrPath: String): File = File("${videoFileOrPath}.thumb.jpg")

    fun thumbnailFileForVideo(videoFile: File): File = File("${videoFile.absolutePath}.thumb.jpg")

    suspend fun inspectVideo(context: Context, uri: Uri): VideoMetadata? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = "video_${System.currentTimeMillis()}.mp4"
        var sizeBytes = 0L

        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !c.isNull(nameIdx)) {
                        displayName = c.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                    }
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) {
                        sizeBytes = c.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }
        }
        if (sizeBytes <= 0L) {
            runCatching {
                resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) sizeBytes = afd.length
                }
            }
        }

        val mimeType = AttachmentPolicy.resolveUriMimeType(context, uri, displayName)
            ?.takeIf { it.startsWith("video/") }
            ?: AttachmentPolicy.resolveMimeType(displayName, null, "videos")
        val finalName = AttachmentPolicy.ensureFileExtension(displayName, mimeType)

        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 0
        var height = 0
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                width = rawH
                height = rawW
            } else {
                width = rawW
                height = rawH
            }
        } catch (_: Exception) {
            return@withContext null
        } finally {
            runCatching { retriever.release() }
        }

        VideoMetadata(
            durationMs = durationMs,
            durationSec = ((durationMs + 500L) / 1000L).toInt().coerceAtLeast(if (durationMs > 0L) 1 else 0),
            width = width,
            height = height,
            sizeBytes = sizeBytes,
            displayName = finalName,
            mimeType = mimeType
        )
    }

    /**
     * Streams a video URI directly to [destFile] in 64 KB chunks while enforcing [maxBytes].
     * Returns actual byte count copied, or -1L if the file exceeds [maxBytes] or fails.
     */
    suspend fun stageVideoToLocalFile(
        context: Context,
        uri: Uri,
        destFile: File,
        maxBytes: Long = AttachmentPolicy.MAX_VIDEO_BYTES
    ): Long = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()
        val tmp = File(destFile.parentFile, "${destFile.name}.tmp")
        try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(STREAM_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > maxBytes) {
                            return@use -1L
                        }
                        output.write(buf, 0, n)
                    }
                    output.flush()
                    total
                }
            } ?: -1L
            if (copied <= 0L) {
                runCatching { tmp.delete() }
                return@withContext -1L
            }
            if (!tmp.renameTo(destFile)) {
                tmp.copyTo(destFile, overwrite = true)
                tmp.delete()
            }
            copied
        } catch (_: Exception) {
            runCatching { tmp.delete() }
            runCatching { destFile.delete() }
            -1L
        }
    }

    /**
     * Extracts a crisp JPEG poster frame from [videoFile] into [thumbFile] (max 640px).
     */
    suspend fun extractAndSaveVideoThumbnail(
        videoFile: File,
        thumbFile: File = thumbnailFileForVideo(videoFile)
    ): Boolean = withContext(Dispatchers.IO) {
        if (!videoFile.exists() || videoFile.length() <= 0L) return@withContext false
        val retriever = MediaMetadataRetriever()
        var frame: Bitmap? = null
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val targetTimeUs = when {
                durationMs >= 2_000L -> 500_000L
                else -> 0L
            }
            frame = retriever.getFrameAtTime(targetTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST)
            val bmp = frame ?: return@withContext false

            val maxDim = 640f
            val longest = max(bmp.width, bmp.height).toFloat().coerceAtLeast(1f)
            val scaled = if (longest > maxDim) {
                val ratio = maxDim / longest
                Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * ratio).roundToInt().coerceAtLeast(1),
                    (bmp.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                bmp
            }
            thumbFile.parentFile?.mkdirs()
            val tmp = File(thumbFile.parentFile, "${thumbFile.name}.tmp")
            FileOutputStream(tmp).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                out.flush()
            }
            if (scaled !== bmp) scaled.recycle()
            if (!tmp.renameTo(thumbFile)) {
                tmp.copyTo(thumbFile, overwrite = true)
                tmp.delete()
            }
            thumbFile.exists() && thumbFile.length() > 0L
        } catch (_: Exception) {
            false
        } finally {
            runCatching { frame?.recycle() }
            runCatching { retriever.release() }
        }
    }

    /**
     * Streams a local video file directly into the device Gallery (`Movies/UChat`).
     * Uses zero-permission MediaStore on Android 10+ (API 29+).
     */
    suspend fun saveVideoToGallery(
        context: Context,
        sourceFile: File,
        displayName: String?,
        mimeType: String? = null
    ): Result<Uri?> = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() <= 0L) {
            return@withContext Result.failure(IllegalStateException("Video file not found on device."))
        }
        val cleanMime = mimeType?.takeIf { it.startsWith("video/") }
            ?: AttachmentPolicy.resolveMimeType(displayName ?: sourceFile.name, null, "videos")
        val safeBase = AttachmentPolicy.ensureFileExtension(
            (displayName?.takeIf { it.isNotBlank() } ?: "UChat_${System.currentTimeMillis()}")
                .replace(Regex("[^A-Za-z0-9._-]"), "_"),
            cleanMime
        )
        val finalName = if (safeBase.startsWith("UChat_", ignoreCase = true)) {
            safeBase
        } else {
            "UChat_${System.currentTimeMillis()}_$safeBase"
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, finalName)
                    put(MediaStore.Video.Media.MIME_TYPE, cleanMime)
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/UChat")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Could not create Gallery entry."))
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            val buf = ByteArray(STREAM_BUFFER_SIZE)
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                out.write(buf, 0, n)
                            }
                            out.flush()
                        }
                    } ?: throw IllegalStateException("Could not open Gallery output stream.")

                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    Result.success(uri)
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    Result.failure(e)
                }
            } else {
                @Suppress("DEPRECATION")
                val moviesDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    "UChat"
                ).apply { mkdirs() }
                val target = File(moviesDir, finalName)
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(target).use { output ->
                        val buf = ByteArray(STREAM_BUFFER_SIZE)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                        }
                        output.flush()
                    }
                }
                MediaScannerConnection.scanFile(
                    context.applicationContext,
                    arrayOf(target.absolutePath),
                    arrayOf(cleanMime),
                    null
                )
                Result.success(Uri.fromFile(target))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatTransferSpeed(bytesPerSec: Double): String {
        if (bytesPerSec <= 0.0 || bytesPerSec.isNaN() || bytesPerSec.isInfinite()) return ""
        val kbPerSec = bytesPerSec / 1024.0
        return when {
            kbPerSec >= 1024.0 -> String.format(Locale.US, "%.1f MB/s", kbPerSec / 1024.0)
            kbPerSec >= 10.0 -> String.format(Locale.US, "%.0f KB/s", kbPerSec)
            kbPerSec >= 1.0 -> String.format(Locale.US, "%.1f KB/s", kbPerSec)
            else -> String.format(Locale.US, "%.0f B/s", bytesPerSec)
        }
    }

    fun formatVideoDuration(durationSec: Long): String {
        val safe = durationSec.coerceAtLeast(0L)
        val mins = safe / 60L
        val secs = safe % 60L
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    fun formatCompactSizeMb(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return when {
            mb >= 10.0 -> String.format(Locale.US, "%.0f MB", mb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> {
                val kb = (bytes.toDouble() / 1024.0).coerceAtLeast(1.0)
                String.format(Locale.US, "%.0f KB", kb)
            }
        }
    }
}
