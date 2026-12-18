package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

object MediaUtils {
    private val imageCache = LruCache<Int, ImageBitmap>(48)

    fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        val trimmed = base64.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("uchat://", ignoreCase = true) ||
            trimmed.startsWith("__")
        ) {
            return null
        }
        val cleanPayload = if (trimmed.startsWith("data:", ignoreCase = true)) {
            val commaIdx = trimmed.indexOf(',')
            if (commaIdx in 0 until trimmed.lastIndex) trimmed.substring(commaIdx + 1) else trimmed
        } else {
            trimmed
        }
        val key = cleanPayload.hashCode()
        imageCache.get(key)?.let { return it }
        return try {
            val bytes = Base64.decode(cleanPayload, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val img = bmp.asImageBitmap()
            imageCache.put(key, img)
            img
        } catch (_: Exception) {
            null
        }
    }

    suspend fun compressUriToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        maxBase64Chars: Int = 220_000
    ): String? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            compressBitmapInternal(rawBitmap, maxDimension, maxBase64Chars)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * High-quality profile photo encoder that preserves original clarity & detail:
     * keeps resolution up to 1280px and encodes gently at 93%..80% JPEG quality (up to ~1.2 MB raw).
     */
    suspend fun compressProfilePhotoToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280,
        maxBase64Chars: Int = 1_600_000
    ): String? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val ratio = maxDimension.toFloat() / max(rawBitmap.width, rawBitmap.height).coerceAtLeast(1)
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    rawBitmap,
                    (rawBitmap.width * ratio).toInt().coerceAtLeast(1),
                    (rawBitmap.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                rawBitmap
            }
            try {
                var quality = 93
                val baos = ByteArrayOutputStream()
                var encoded: String
                do {
                    baos.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    quality -= 4
                } while (encoded.length > maxBase64Chars && quality >= 78)

                if (encoded.length <= maxBase64Chars) encoded else null
            } finally {
                if (scaled !== rawBitmap) scaled.recycle()
                rawBitmap.recycle()
            }
        } catch (_: Exception) {
            null
        }
    }

    data class EncodedBrandLogo(
        val base64: String,
        val extension: String,
        val contentType: String
    )

    /**
     * Encodes an Admin-uploaded default app logo up to 1024px, preserving PNG transparency
     * when the image has an alpha channel and falling back to high-quality JPEG if too large.
     */
    suspend fun encodeBrandLogoImage(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1024,
        maxRawBytes: Int = 1_500_000
    ): EncodedBrandLogo? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val ratio = maxDimension.toFloat() / max(rawBitmap.width, rawBitmap.height).coerceAtLeast(1)
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    rawBitmap,
                    (rawBitmap.width * ratio).toInt().coerceAtLeast(1),
                    (rawBitmap.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                rawBitmap
            }

            try {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 100, baos)
                val pngBytes = baos.toByteArray()
                if (pngBytes.size <= maxRawBytes) {
                    return@withContext EncodedBrandLogo(
                        base64 = Base64.encodeToString(pngBytes, Base64.NO_WRAP),
                        extension = "png",
                        contentType = "image/png"
                    )
                }

                // If alpha-less huge photo exceeded PNG cap, compress high quality JPEG
                if (!scaled.hasAlpha()) {
                    var quality = 94
                    var jpgBytes: ByteArray
                    do {
                        baos.reset()
                        scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                        jpgBytes = baos.toByteArray()
                        quality -= 5
                    } while (jpgBytes.size > maxRawBytes && quality >= 72)

                    if (jpgBytes.size <= maxRawBytes) {
                        return@withContext EncodedBrandLogo(
                            base64 = Base64.encodeToString(jpgBytes, Base64.NO_WRAP),
                            extension = "jpg",
                            contentType = "image/jpeg"
                        )
                    }
                }

                // Shrink PNG slightly so transparent artwork always fits cleanly
                val smaller = Bitmap.createScaledBitmap(
                    scaled,
                    (scaled.width * 0.6f).toInt().coerceAtLeast(256),
                    (scaled.height * 0.6f).toInt().coerceAtLeast(256),
                    true
                )
                try {
                    baos.reset()
                    smaller.compress(Bitmap.CompressFormat.PNG, 100, baos)
                    val compactPng = baos.toByteArray()
                    if (compactPng.size <= maxRawBytes) {
                        EncodedBrandLogo(
                            base64 = Base64.encodeToString(compactPng, Base64.NO_WRAP),
                            extension = "png",
                            contentType = "image/png"
                        )
                    } else {
                        null
                    }
                } finally {
                    if (smaller !== scaled) smaller.recycle()
                }
            } finally {
                if (scaled !== rawBitmap) scaled.recycle()
                rawBitmap.recycle()
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun compressBitmapToBase64(
        bitmap: Bitmap,
        maxDimension: Int = 720,
        maxBase64Chars: Int = 220_000
    ): String? = withContext(Dispatchers.IO) {
        try {
            compressBitmapInternal(bitmap, maxDimension, maxBase64Chars)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Reads the original image bytes from a content Uri with ZERO quality loss whenever the file
     * fits within the upload budget (7.5 MB). Only very large files (> 7.5 MB) are gently encoded
     * at high JPEG quality (95% -> 86%) while preserving high resolution up to 2560px.
     */
    suspend fun readFullQualityImageAsBase64(
        context: Context,
        uri: Uri,
        maxRawBytes: Int = 7_500_000
    ): String? = withContext(Dispatchers.IO) {
        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val baos = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                var overflow = false
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxRawBytes) {
                        overflow = true
                        break
                    }
                    baos.write(buf, 0, read)
                }
                if (overflow) null else baos.toByteArray()
            }
            if (rawBytes != null && rawBytes.isNotEmpty()) {
                // Verify it's a decodable image before sending raw original bytes untouched
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    return@withContext Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                }
            }
            // Fallback for oversized (>7.5 MB) or exotic formats: preserve high quality up to 2560px
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > 2560 * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null
            compressBitmapHighQualityInternal(rawBitmap, maxDimension = 2560, maxRawBytes = maxRawBytes)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun bitmapToFullQualityBase64(
        bitmap: Bitmap,
        maxRawBytes: Int = 7_500_000
    ): String? = withContext(Dispatchers.IO) {
        try {
            compressBitmapHighQualityInternal(bitmap, maxDimension = 2560, maxRawBytes = maxRawBytes)
        } catch (_: Exception) {
            null
        }
    }

    private fun compressBitmapHighQualityInternal(
        source: Bitmap,
        maxDimension: Int,
        maxRawBytes: Int
    ): String? {
        val ratio = maxDimension.toFloat() / max(source.width, source.height).coerceAtLeast(1)
        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * ratio).toInt().coerceAtLeast(1),
                (source.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            source
        }
        var quality = 96
        val baos = ByteArrayOutputStream()
        do {
            baos.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            quality -= 6
        } while (baos.size() > maxRawBytes && quality >= 70)
        val out = baos.toByteArray()
        return if (out.size <= maxRawBytes) Base64.encodeToString(out, Base64.NO_WRAP) else null
    }

    private fun compressBitmapInternal(
        source: Bitmap,
        maxDimension: Int,
        maxBase64Chars: Int
    ): String? {
        val ratio = maxDimension.toFloat() / max(source.width, source.height).coerceAtLeast(1)
        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * ratio).toInt().coerceAtLeast(1),
                (source.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            source
        }

        var quality = 82
        val baos = ByteArrayOutputStream()
        var encoded: String
        do {
            baos.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            quality -= 12
        } while (encoded.length > maxBase64Chars && quality >= 24)

        return if (encoded.length <= maxBase64Chars) encoded else null
    }

    suspend fun readSmallDocument(
        context: Context,
        uri: Uri,
        maxRawBytes: Int = 250_000
    ): Pair<String, String?> = withContext(Dispatchers.IO) {
        val name = queryDisplayName(context, uri) ?: "Attachment"
        val base64 = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bytes = input.readBytes()
                if (bytes.size <= maxRawBytes) Base64.encodeToString(bytes, Base64.NO_WRAP) else null
            }
        } catch (_: Exception) {
            null
        }
        name to base64
    }

    fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }

    fun calculateCacheBytes(context: Context): Long {
        fun dirSize(file: File?): Long {
            if (file == null || !file.exists()) return 0L
            if (file.isFile) return file.length()
            return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
        }
        return dirSize(context.cacheDir)
    }

    fun clearAppCache(context: Context): Long {
        imageCache.evictAll()
        context.cacheDir?.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
        return calculateCacheBytes(context)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format("%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format("%.2f GB", gb)
    }
}
