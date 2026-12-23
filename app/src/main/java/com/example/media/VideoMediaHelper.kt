package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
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
import java.nio.ByteBuffer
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

    /**
     * Reads true upright display width/height & rotation metadata from a local file.
     * Swaps width and height when rotation is 90° or 270° so players never stretch or rotate sideways.
     */
    fun readUprightDimensions(file: File): Triple<Int, Int, Int>? {
        if (!file.exists() || file.length() <= 0L) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = ((retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0) % 360 + 360) % 360
            if (rawW <= 0 || rawH <= 0) return null
            if (rotation == 90 || rotation == 270) Triple(rawH, rawW, rotation) else Triple(rawW, rawH, rotation)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Reads true upright display width/height & rotation metadata from a content URI.
     */
    fun readUprightDimensions(context: Context, uri: Uri): Triple<Int, Int, Int>? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = ((retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0) % 360 + 360) % 360
            if (rawW <= 0 || rawH <= 0) return null
            if (rotation == 90 || rotation == 270) Triple(rawH, rawW, rotation) else Triple(rawW, rawH, rotation)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Extracts evenly spaced thumbnail shots across the FULL duration of [uri] for the trimmer timeline.
     * Supports progressive emission via [onFrameExtracted] and falls back across file descriptors and
     * OPTION_CLOSEST so video shots reliably appear on Android Photo Picker / Scoped Storage URIs.
     */
    suspend fun extractFilmstripFrames(
        context: Context,
        uri: Uri,
        durationMs: Long,
        frameCount: Int = 10,
        targetHeightPx: Int = 120,
        onFrameExtracted: ((index: Int, bitmap: Bitmap) -> Unit)? = null
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        if (durationMs <= 0L || frameCount <= 0) return@withContext emptyList()
        val retriever = MediaMetadataRetriever()
        val result = mutableListOf<Bitmap>()
        var pfd: android.os.ParcelFileDescriptor? = null
        try {
            val sourceReady = when {
                uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank() -> {
                    runCatching { retriever.setDataSource(uri.path) }.isSuccess
                }
                else -> {
                    val directOk = runCatching { retriever.setDataSource(context, uri) }.isSuccess
                    if (directOk) {
                        true
                    } else {
                        pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
                        val fd = pfd?.fileDescriptor
                        if (fd != null) {
                            runCatching { retriever.setDataSource(fd) }.isSuccess
                        } else {
                            false
                        }
                    }
                }
            }
            if (!sourceReady) return@withContext emptyList()

            val safeCount = frameCount.coerceIn(4, 16)
            val safeDurationMs = durationMs.coerceAtLeast(100L)
            val maxTimeUs = ((safeDurationMs - 80L).coerceAtLeast(0L)) * 1000L
            val targetWidthHint = (targetHeightPx * 1.35f).roundToInt().coerceIn(72, 240)

            for (i in 0 until safeCount) {
                val frac = if (safeCount == 1) 0.0 else i.toDouble() / (safeCount - 1).toDouble()
                val timeUs = (safeDurationMs * frac * 1000.0).toLong().coerceIn(0L, maxTimeUs)

                val rawFrame: Bitmap? = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            targetWidthHint,
                            targetHeightPx
                        )
                    } else {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }
                }.getOrNull() ?: runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST,
                            targetWidthHint,
                            targetHeightPx
                        )
                    } else {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    }
                }.getOrNull() ?: runCatching {
                    // Fallback to unscaled decode in case OEM codec rejects scaled extraction
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }.getOrNull()

                val frame = rawFrame ?: continue
                val ratio = targetHeightPx.toFloat() / frame.height.coerceAtLeast(1).toFloat()
                val scaledW = (frame.width * ratio).roundToInt().coerceIn(48, 220)
                val scaled = if (frame.height > targetHeightPx + 12) {
                    Bitmap.createScaledBitmap(frame, scaledW, targetHeightPx, true).also {
                        if (it !== frame) frame.recycle()
                    }
                } else frame

                result.add(scaled)
                if (onFrameExtracted != null) {
                    withContext(Dispatchers.Main.immediate) {
                        onFrameExtracted(i, scaled)
                    }
                }
            }

            // Guarantee timeline is never sparse when a short clip yields only 1 decodable frame
            if (result.size == 1 && safeCount > 1) {
                val base = result[0]
                for (i in 1 until safeCount.coerceAtMost(6)) {
                    val copy = base.copy(base.config ?: Bitmap.Config.ARGB_8888, false) ?: break
                    result.add(copy)
                    if (onFrameExtracted != null) {
                        withContext(Dispatchers.Main.immediate) {
                            onFrameExtracted(i, copy)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Return whatever shots succeeded
        } finally {
            runCatching { retriever.release() }
            runCatching { pfd?.close() }
        }
        result
    }

    /**
     * Fast lossless MP4/MOV trimmer using MediaExtractor + MediaMuxer (no re-encoding).
     * Preserves exact original video ratio, quality, and orientation hint.
     */
    suspend fun trimVideoLossless(
        sourceFile: File,
        destFile: File,
        startMs: Long,
        endMs: Long
    ): Boolean = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() <= 0L || endMs <= startMs) return@withContext false
        destFile.parentFile?.mkdirs()
        val tempOut = File(destFile.parentFile, "${destFile.name}.trim.mp4")
        runCatching { tempOut.delete() }

        val retriever = MediaMetadataRetriever()
        val rotationDeg = try {
            retriever.setDataSource(sourceFile.absolutePath)
            ((retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0) % 360 + 360) % 360
        } catch (_: Exception) {
            0
        } finally {
            runCatching { retriever.release() }
        }

        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        try {
            extractor.setDataSource(sourceFile.absolutePath)
            val trackCount = extractor.trackCount
            if (trackCount <= 0) return@withContext false

            muxer = MediaMuxer(tempOut.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            if (rotationDeg == 90 || rotationDeg == 180 || rotationDeg == 270) {
                runCatching { muxer.setOrientationHint(rotationDeg) }
            }

            val indexMap = HashMap<Int, Int>()
            val trackIsVideo = HashMap<Int, Boolean>()
            var maxBufferSize = 1024 * 1024 // 1 MB floor so 1080p/4K keyframes never truncate
            var hasVideoTrack = false
            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                val isVideo = mime.startsWith("video/")
                val isAudio = mime.startsWith("audio/")
                if (isVideo || isAudio) {
                    extractor.selectTrack(i)
                    val dstTrack = runCatching { muxer.addTrack(format) }.getOrNull() ?: continue
                    indexMap[i] = dstTrack
                    trackIsVideo[i] = isVideo
                    if (isVideo) hasVideoTrack = true
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        val sz = runCatching { format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }.getOrDefault(0)
                        if (sz > maxBufferSize) maxBufferSize = sz
                    }
                }
            }
            if (indexMap.isEmpty()) return@withContext false

            muxer.start()
            muxerStarted = true

            val startUs = (startMs * 1000L).coerceAtLeast(0L)
            val endUs = endMs * 1000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            val buffer = ByteBuffer.allocate(maxBufferSize.coerceAtLeast(512 * 1024))
            val info = MediaCodec.BufferInfo()
            val lastPtsByDstTrack = HashMap<Int, Long>()
            var wroteAnySample = false
            var baseTimeUs = -1L
            var sawVideoKeyframe = !hasVideoTrack
            var pastEndVideo = false
            var pastEndAudio = !indexMap.keys.any { trackIsVideo[it] == false }

            while (true) {
                info.offset = 0
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break
                val sampleTimeUs = extractor.sampleTime
                val srcTrack = extractor.sampleTrackIndex
                val dstTrack = indexMap[srcTrack]
                val isVideo = trackIsVideo[srcTrack] == true

                if (dstTrack != null) {
                    if (sampleTimeUs > endUs) {
                        if (isVideo) pastEndVideo = true else pastEndAudio = true
                        if (pastEndVideo && pastEndAudio) break
                        extractor.advance()
                        continue
                    }

                    val isKeyFrame = (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                    if (!sawVideoKeyframe) {
                        if (isVideo && isKeyFrame) {
                            sawVideoKeyframe = true
                            baseTimeUs = sampleTimeUs
                        } else {
                            // Skip leading delta frames / pre-roll audio until first clean video keyframe
                            extractor.advance()
                            continue
                        }
                    } else if (baseTimeUs < 0L) {
                        baseTimeUs = sampleTimeUs
                    }

                    if (sampleTimeUs >= baseTimeUs) {
                        var ptsUs = sampleTimeUs - baseTimeUs
                        val prevPts = lastPtsByDstTrack[dstTrack]
                        if (prevPts != null && ptsUs <= prevPts) {
                            ptsUs = prevPts + 1L
                        }
                        lastPtsByDstTrack[dstTrack] = ptsUs
                        info.presentationTimeUs = ptsUs
                        info.flags = if (isKeyFrame) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                        runCatching {
                            muxer.writeSampleData(dstTrack, buffer, info)
                            wroteAnySample = true
                        }
                    }
                }
                extractor.advance()
            }

            if (!wroteAnySample) return@withContext false
            muxer.stop()
            muxerStarted = false
            muxer.release()
            muxer = null

            if (tempOut.exists() && tempOut.length() > 0L) {
                if (!tempOut.renameTo(destFile)) {
                    tempOut.copyTo(destFile, overwrite = true)
                    tempOut.delete()
                }
                true
            } else {
                false
            }
        } catch (_: Exception) {
            runCatching { tempOut.delete() }
            false
        } finally {
            runCatching { extractor.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    /**
     * Checks whether a saved Gallery content URI still exists and hasn't been deleted by the user.
     */
    fun isGalleryUriAccessible(context: Context, uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length >= 0L } == true
        }.getOrDefault(false)
    }

    /**
     * Copies an accessible Gallery video back into local app cache so playback & thumbnails work seamlessly.
     */
    suspend fun restoreVideoFromGallery(
        context: Context,
        galleryUriString: String,
        destFile: File
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(galleryUriString)
            destFile.parentFile?.mkdirs()
            val copied = stageVideoToLocalFile(context, uri, destFile, maxBytes = 256L * 1024L * 1024L)
            if (copied > 0L) {
                extractAndSaveVideoThumbnail(destFile)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }
}
