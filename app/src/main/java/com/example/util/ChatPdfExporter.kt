package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.model.ChatMessage
import com.example.media.VideoMediaHelper
import com.example.ui.components.SpecialEmojiCatalog
import com.example.ui.components.stripRichFormatting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ChatExportMetadata(
    val chatTitle: String,
    val myDisplayName: String,
    val myUsername: String,
    val peerDisplayName: String,
    val peerUsername: String,
    val filterDateLabel: String,
    val filterDayKey: String? = null // "yyyy-MM-dd" or null for all dates
)

/**
 * Generates clean, white-page A4 (`595 x 842 pt`) PDF chat transcripts with full header metadata,
 * timestamps, sender names, formatted text, special emoji glyphs, embedded images, video frame
 * thumbnails, GIFs, stickers, voice notes, documents, contacts, and locations.
 */
object ChatPdfExporter {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN_X = 34f
    private const val MARGIN_TOP = 38f
    private const val MARGIN_BOTTOM = 40f
    private const val CONTENT_W = PAGE_W - MARGIN_X * 2f

    suspend fun exportToA4Pdf(
        context: Context,
        messages: List<ChatMessage>,
        myUid: String,
        meta: ChatExportMetadata,
        senderNameResolver: (String) -> String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val displayDateFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())
            val timeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
            val exportTsFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

            val filtered = messages.filter { msg ->
                val ts = msg.createdAt?.epochMillis ?: 0L
                if (meta.filterDayKey == null) true
                else runCatching { dayFmt.format(Date(ts)) == meta.filterDayKey }.getOrDefault(false)
            }.sortedBy { it.createdAt?.epochMillis ?: 0L }

            val pdf = PdfDocument()
            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            var canvas = page.canvas
            var y = MARGIN_TOP

            // Paint toolkit
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 9.5f
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                strokeWidth = 1f
            }
            val dateChipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
            val dateChipText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334155")
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val senderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0284C7")
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val tsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 7.8f
                textAlign = Paint.Align.RIGHT
            }
            val outBubbleBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DCFCE7") }
            val inBubbleBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
            val bubbleStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
            }
            val mediaBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }

            fun finishFooter(c: Canvas, num: Int) {
                val foot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#94A3B8")
                    textSize = 8f
                    textAlign = Paint.Align.CENTER
                }
                c.drawText("UChat Export • Page $num • ${meta.chatTitle}", PAGE_W / 2f, PAGE_H - 18f, foot)
            }

            fun startNewPage() {
                finishFooter(canvas, pageNum)
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                canvas = page.canvas
                canvas.drawRect(0f, 0f, PAGE_W.toFloat(), PAGE_H.toFloat(), bgPaint)
                y = MARGIN_TOP
            }

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > PAGE_H - MARGIN_BOTTOM) {
                    startNewPage()
                }
            }

            // First page crisp white background & full metadata header
            canvas.drawRect(0f, 0f, PAGE_W.toFloat(), PAGE_H.toFloat(), bgPaint)
            canvas.drawText("UChat Conversation Transcript", MARGIN_X, y + 16f, titlePaint)
            y += 28f
            canvas.drawText("Chat: ${meta.chatTitle}   |   Filter: ${meta.filterDateLabel}", MARGIN_X, y + 10f, metaPaint)
            y += 14f
            canvas.drawText(
                "You: ${meta.myDisplayName} (@${meta.myUsername.removePrefix("@")})    •    Participant: ${meta.peerDisplayName} (@${meta.peerUsername.removePrefix("@")})",
                MARGIN_X,
                y + 10f,
                metaPaint
            )
            y += 14f
            canvas.drawText(
                "Exported: ${exportTsFmt.format(Date())}    •    Messages: ${filtered.size}",
                MARGIN_X,
                y + 10f,
                metaPaint
            )
            y += 18f
            canvas.drawLine(MARGIN_X, y, PAGE_W - MARGIN_X, y, dividerPaint)
            y += 14f

            if (filtered.isEmpty()) {
                canvas.drawText("No messages found for the selected date.", MARGIN_X, y + 18f, bodyPaint)
            }

            var lastDayKey: String? = null

            for (msg in filtered) {
                val msgDate = Date(msg.createdAt?.epochMillis ?: 0L)
                val dayKey = runCatching { dayFmt.format(msgDate) }.getOrDefault("")
                if (dayKey != lastDayKey) {
                    lastDayKey = dayKey
                    ensureSpace(28f)
                    val label = runCatching { displayDateFmt.format(msgDate) }.getOrDefault(dayKey)
                    val chipW = dateChipText.measureText(label) + 22f
                    val chipLeft = (PAGE_W - chipW) / 2f
                    canvas.drawRoundRect(RectF(chipLeft, y, chipLeft + chipW, y + 16f), 8f, 8f, dateChipBg)
                    canvas.drawText(label, PAGE_W / 2f, y + 11.5f, dateChipText)
                    y += 24f
                }

                val isMine = msg.senderId == myUid
                val senderLabel = if (isMine) meta.myDisplayName else senderNameResolver(msg.senderId)
                val tsLabel = runCatching { timeFmt.format(msgDate) }.getOrDefault("")
                val maxBubbleW = CONTENT_W * 0.72f
                val padX = 10f
                val padY = 7f
                val textAvailW = (maxBubbleW - padX * 2f).toInt().coerceAtLeast(100)

                val displayText = buildPrintableMessageText(msg)
                val mediaBmp = resolveMessageBitmap(context, msg)

                val imgW: Float
                val imgH: Float
                if (mediaBmp != null) {
                    val maxMediaW = maxBubbleW - padX * 2f
                    val maxMediaH = if (msg.messageType == "klipy_sticker" || msg.messageType == "sticker") 120f else 175f
                    val scale = minOf(maxMediaW / mediaBmp.width.toFloat(), maxMediaH / mediaBmp.height.toFloat(), 1f)
                    imgW = (mediaBmp.width * scale).coerceAtLeast(48f)
                    imgH = (mediaBmp.height * scale).coerceAtLeast(40f)
                } else {
                    imgW = 0f
                    imgH = 0f
                }

                val staticLayout = if (displayText.isNotBlank()) {
                    StaticLayout.Builder.obtain(displayText, 0, displayText.length, bodyPaint, textAvailW)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(2f, 1f)
                        .build()
                } else null

                val textW = if (staticLayout != null) {
                    var maxLine = 0f
                    for (i in 0 until staticLayout.lineCount) {
                        maxLine = maxOf(maxLine, staticLayout.getLineWidth(i))
                    }
                    maxLine
                } else 0f

                val senderW = senderPaint.measureText(senderLabel)
                val tsW = tsPaint.measureText(tsLabel) + 6f
                val innerW = maxOf(textW, imgW, senderW, tsW + 24f).coerceIn(72f, maxBubbleW - padX * 2f)
                val bubbleW = innerW + padX * 2f

                var innerH = 12f // sender label
                if (mediaBmp != null) innerH += imgH + 6f
                if (staticLayout != null) innerH += staticLayout.height + 4f
                innerH += 11f // timestamp
                val bubbleH = innerH + padY * 2f

                ensureSpace(bubbleH + 8f)

                val bubbleLeft = if (isMine) PAGE_W - MARGIN_X - bubbleW else MARGIN_X
                val rect = RectF(bubbleLeft, y, bubbleLeft + bubbleW, y + bubbleH)
                canvas.drawRoundRect(rect, 11f, 11f, if (isMine) outBubbleBg else inBubbleBg)
                canvas.drawRoundRect(rect, 11f, 11f, bubbleStroke)

                var cursorY = y + padY
                senderPaint.color = if (isMine) Color.parseColor("#047857") else Color.parseColor("#0369A1")
                canvas.drawText(senderLabel, bubbleLeft + padX, cursorY + 8.5f, senderPaint)
                cursorY += 12f

                if (mediaBmp != null) {
                    val imgRect = RectF(bubbleLeft + padX, cursorY, bubbleLeft + padX + imgW, cursorY + imgH)
                    canvas.drawRoundRect(imgRect, 7f, 7f, mediaBg)
                    canvas.drawBitmap(mediaBmp, null, imgRect, null)
                    if (msg.messageType == "video") {
                        // Crisp play overlay badge for video frame thumbnail
                        val cx = imgRect.centerX()
                        val cy = imgRect.centerY()
                        val badge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 0, 0, 0) }
                        canvas.drawCircle(cx, cy, 16f, badge)
                        val tri = android.graphics.Path().apply {
                            moveTo(cx - 5f, cy - 8f)
                            lineTo(cx + 9f, cy)
                            lineTo(cx - 5f, cy + 8f)
                            close()
                        }
                        canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                    }
                    cursorY += imgH + 6f
                }

                if (staticLayout != null) {
                    canvas.save()
                    canvas.translate(bubbleLeft + padX, cursorY)
                    staticLayout.draw(canvas)
                    canvas.restore()
                    cursorY += staticLayout.height + 4f
                }

                canvas.drawText(tsLabel, bubbleLeft + bubbleW - padX, y + bubbleH - padY + 1f, tsPaint)
                y += bubbleH + 8f
            }

            finishFooter(canvas, pageNum)
            pdf.finishPage(page)

            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) exportDir.mkdirs()
            val safeName = meta.chatTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "chat" }
            val outFile = File(exportDir, "UChat_${safeName}_${System.currentTimeMillis()}.pdf")
            outFile.outputStream().use { pdf.writeTo(it) }
            pdf.close()
            outFile
        }
    }

    private fun buildPrintableMessageText(msg: ChatMessage): String {
        if (msg.deleted) return "This message was deleted"
        val rawBody = when (msg.messageType) {
            "image" -> if (msg.text.isNotBlank()) msg.text else "Photo"
            "video" -> {
                val dur = msg.mediaDurationSec?.let { " (${it}s)" } ?: ""
                val cap = msg.text.takeIf { it.isNotBlank() }?.let { "\n$it" } ?: ""
                "Video$dur$cap"
            }
            "gif" -> "GIF${msg.mediaName?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""}"
            "klipy_sticker", "sticker" -> "Sticker${msg.mediaName?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""}"
            "voice" -> "Voice message (${msg.mediaDurationSec ?: 0}s)"
            "audio" -> "Audio: ${msg.mediaName ?: msg.text.ifBlank { "audio file" }}"
            "document" -> "Document: ${msg.mediaName ?: msg.text.ifBlank { "file" }}"
            "location" -> "Location: ${msg.latitude ?: ""}, ${msg.longitude ?: ""}".trim()
            "contact" -> "Contact: ${msg.contactName ?: "UChat User"} (@${msg.contactUsername ?: ""})"
            else -> msg.text
        }
        // Replace [ue:id] tokens cleanly with readable glyph text for PDF layout
        val replacedTokens = SpecialEmojiCatalog.replaceTokensWithFallback(rawBody)
        val clean = stripRichFormatting(replacedTokens)
        return if (msg.edited) "$clean (edited)" else clean
    }

    private fun resolveMessageBitmap(context: Context, msg: ChatMessage): Bitmap? {
        if (msg.deleted) return null
        return runCatching {
            when (msg.messageType) {
                "image", "gif", "klipy_sticker" -> {
                    val data = msg.mediaBase64 ?: return null
                    when {
                        data.startsWith("http://") || data.startsWith("https://") -> downloadBitmap(data, 480)
                        data.startsWith("data:image") -> {
                            val b64 = data.substringAfter("base64,", "")
                            decodeBase64Bitmap(b64, 480)
                        }
                        File(data).exists() -> decodeFileBitmap(data, 480)
                        else -> decodeBase64Bitmap(data, 480)
                    }
                }
                "video" -> {
                    val localFile = findCachedLocalVideo(context, msg.id, msg.mediaBase64)
                    if (localFile != null && localFile.exists()) {
                        val thumb = VideoMediaHelper.thumbnailFileForVideo(localFile)
                        if (thumb.exists()) decodeFileBitmap(thumb.absolutePath, 480)
                        else extractVideoFrame(localFile)
                    } else null
                }
                else -> null
            }
        }.getOrNull()
    }

    private fun findCachedLocalVideo(context: Context, messageId: String, mediaPathOrUrl: String?): File? {
        if (!mediaPathOrUrl.isNullOrBlank()) {
            val direct = File(mediaPathOrUrl)
            if (direct.exists() && direct.length() > 0L) return direct
        }
        val prefix = "vid_${messageId.take(16)}"
        val mediaRoot = File(context.filesDir, "uchat_media")
        if (!mediaRoot.exists()) return null
        mediaRoot.listFiles()?.forEach { userDir ->
            if (userDir.isDirectory) {
                val vidDir = File(userDir, "videos")
                if (vidDir.isDirectory) {
                    vidDir.listFiles()?.firstOrNull {
                        it.name.startsWith(prefix) && !it.name.endsWith(".thumb.jpg") && it.length() > 0L
                    }?.let { return it }
                }
            }
        }
        return null
    }

    private fun extractVideoFrame(file: File): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeBase64Bitmap(b64: String, maxDim: Int): Bitmap? {
        if (b64.isBlank()) return null
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
        return BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }

    private fun decodeFileBitmap(path: String, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun downloadBitmap(urlStr: String, maxDim: Int): Bitmap? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4500
            readTimeout = 4500
            instanceFollowRedirects = true
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        } finally {
            conn.disconnect()
        }
    }

    fun sharePdfFile(context: Context, pdfFile: File, title: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "UChat Export - $title")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Chat PDF"))
    }
}
