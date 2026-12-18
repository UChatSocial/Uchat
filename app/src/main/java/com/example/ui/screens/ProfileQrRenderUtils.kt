package com.example.ui.screens

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.UChatDeepLinks
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

data class QrBackgroundTheme(
    val id: String,
    val topColor: Color,
    val bottomColor: Color,
    val qrDotColor: Color
)

data class QrGlassPresetCombo(
    val name: String,
    val themeIndex: Int,
    val emojis: List<String>
)

data class QrEmojiTileSlot(
    val xFrac: Float,
    val yFrac: Float,
    val scale: Float,
    val rotationDeg: Float,
    val emojiSlotIndex: Int
)

/**
 * 30 Telegram-inspired solid & soft-gradient color swatches (6x5 grid matching the user's reference).
 */
val ProfileQrColorPalette: List<QrBackgroundTheme> = listOf(
    // Row 1: Monochrome & Cool Slates
    QrBackgroundTheme("obsidian", Color(0xFF141517), Color(0xFF0A0B0D), Color(0xFF0E0F11)),
    QrBackgroundTheme("charcoal", Color(0xFF3E4246), Color(0xFF313438), Color(0xFF1F2428)),
    QrBackgroundTheme("slate_teal", Color(0xFF3A4952), Color(0xFF2B373F), Color(0xFF1F2D35)),
    QrBackgroundTheme("dusk_navy", Color(0xFF424E6E), Color(0xFF313B56), Color(0xFF232C45)),
    QrBackgroundTheme("steel_mist", Color(0xFF7B8C99), Color(0xFF60707C), Color(0xFF31404B)),
    QrBackgroundTheme("cool_silver", Color(0xFF9399A6), Color(0xFF787E8C), Color(0xFF3B414D)),

    // Row 2: Roses, Reds & Corals
    QrBackgroundTheme("blush_rose", Color(0xFFCC6884), Color(0xFFB5516D), Color(0xFF7A2840)),
    QrBackgroundTheme("crimson", Color(0xFFC4413B), Color(0xFFA9302B), Color(0xFF7A1D19)),
    QrBackgroundTheme("coral_red", Color(0xFFDF4B4E), Color(0xFFC6363A), Color(0xFF8B1D22)),
    QrBackgroundTheme("terracotta", Color(0xFFC86234), Color(0xFFAE4E24), Color(0xFF7A3112)),
    QrBackgroundTheme("sunset_orange", Color(0xFFE86A38), Color(0xFFD05224), Color(0xFF8C3110)),
    QrBackgroundTheme("caramel", Color(0xFFC47A42), Color(0xFFA8622E), Color(0xFF733E16)),

    // Row 3: Peaches, Ambers & Golds
    QrBackgroundTheme("warm_peach", Color(0xFFDF8C5B), Color(0xFFC67242), Color(0xFF7F421E)),
    QrBackgroundTheme("marigold", Color(0xFFD98F3A), Color(0xFFC07624), Color(0xFF7A470E)),
    QrBackgroundTheme("ochre_gold", Color(0xFFD29332), Color(0xFFB87B1E), Color(0xFF744B0D)),
    QrBackgroundTheme("honey_amber", Color(0xFFDF9608), Color(0xFFC47F00), Color(0xFF7C4E00)),
    QrBackgroundTheme("bronze", Color(0xFFA87D2A), Color(0xFF8D651B), Color(0xFF5D400A)),
    QrBackgroundTheme("olive_gold", Color(0xFFB29B44), Color(0xFF96802E), Color(0xFF5D4F15)),

    // Row 4: Mustards, Limes & Greens
    QrBackgroundTheme("sunflower", Color(0xFFD3A62E), Color(0xFFB98D1B), Color(0xFF705309)),
    QrBackgroundTheme("antique_gold", Color(0xFFB99C3B), Color(0xFF9E8327), Color(0xFF604E10)),
    QrBackgroundTheme("meadow_lime", Color(0xFF8DB54B), Color(0xFF739B35), Color(0xFF3E5E14)),
    QrBackgroundTheme("leaf_green", Color(0xFF69B555), Color(0xFF4F9A3D), Color(0xFF245D1A)),
    QrBackgroundTheme("forest_mint", Color(0xFF68AD52), Color(0xFF4E923A), Color(0xFF235617)),
    QrBackgroundTheme("emerald", Color(0xFF58C26E), Color(0xFF3FA656), Color(0xFF17612B)),

    // Row 5: Mints, Teals, Sky & Periwinkle
    QrBackgroundTheme("spring_jade", Color(0xFF59BE7B), Color(0xFF40A263), Color(0xFF165D31)),
    QrBackgroundTheme("seafoam", Color(0xFF51B993), Color(0xFF389C78), Color(0xFF135940)),
    QrBackgroundTheme("aqua_mint", Color(0xFF43B69B), Color(0xFF2B9980), Color(0xFF0E5847)),
    QrBackgroundTheme("deep_teal", Color(0xFF26A5A0), Color(0xFF168984), Color(0xFF0A4F4D)),
    QrBackgroundTheme("sky_azure", Color(0xFF38A9F0), Color(0xFF1F8CD4), Color(0xFF0C4D7D)),
    QrBackgroundTheme("royal_indigo", Color(0xFF6382DC), Color(0xFF4966C2), Color(0xFF23377B)),

    // Row 6: Lavenders & Violets
    QrBackgroundTheme("cornflower", Color(0xFF4598F2), Color(0xFF297AD6), Color(0xFF144886)),
    QrBackgroundTheme("periwinkle", Color(0xFF838CE8), Color(0xFF6770CE), Color(0xFF313987)),
    QrBackgroundTheme("amethyst", Color(0xFF997CE8), Color(0xFF7E5FD0), Color(0xFF422987)),
    QrBackgroundTheme("soft_orchid", Color(0xFFB485DC), Color(0xFF9768C2), Color(0xFF562F7A)),
    QrBackgroundTheme("plum_mist", Color(0xFFA075B8), Color(0xFF845A9D), Color(0xFF4B2861)),
    QrBackgroundTheme("vivid_magenta", Color(0xFFCA5EE0), Color(0xFFAC41C4), Color(0xFF651878))
)

val ProfileQrEmojiPresets: List<String> = listOf(
    "\uD83C\uDF88", "\uD83D\uDD25", "\uD83D\uDE0E", "\uD83E\uDD29", "\u2744\uFE0F", "\uD83C\uDF38", "\uD83C\uDF89",
    "\uD83D\uDE80", "\uD83D\uDDFF", "\uD83C\uDFC6", "\uD83D\uDC7B", "\uD83D\uDCB8", "\uD83C\uDFAE", "\uD83D\uDC8E",
    "\uD83E\uDD84", "\uD83E\uDDF8", "\uD83D\uDC36", "\uD83E\uDD8A", "\uD83D\uDC31", "\uD83D\uDC35", "\uD83D\uDC25",
    "\u2764\uFE0F", "\u26A1", "\uD83C\uDF19", "\u2728", "\uD83E\uDD8B", "\uD83C\uDF40", "\uD83C\uDFB5"
)

val ProfileQrGlassCombos: List<QrGlassPresetCombo> = listOf(
    QrGlassPresetCombo("Telegram Dark", 1, listOf("\uD83E\uDD84", "\uD83D\uDD25", "\u2764\uFE0F")),
    QrGlassPresetCombo("Pure Obsidian", 0, emptyList()),
    QrGlassPresetCombo("Emerald Pulse", 23, listOf("\uD83C\uDF40", "\u2728", "\uD83D\uDC8E")),
    QrGlassPresetCombo("Sunset Glow", 10, listOf("\uD83D\uDD25", "\uD83D\uDE0E", "\u26A1")),
    QrGlassPresetCombo("Ocean Glass", 28, listOf("\u2744\uFE0F", "\uD83D\uDC8E", "\uD83D\uDE80")),
    QrGlassPresetCombo("Amethyst Dream", 32, listOf("\uD83E\uDD84", "\uD83E\uDD8B", "\u2728")),
    QrGlassPresetCombo("Rose Bloom", 6, listOf("\uD83C\uDF38", "\u2764\uFE0F", "\uD83C\uDF89")),
    QrGlassPresetCombo("Golden Trophy", 15, listOf("\uD83C\uDFC6", "\uD83E\uDD29", "\uD83D\uDCB8"))
)

/**
 * Seamless 2D tile coordinates with organic spacing, varied scales, and gentle tilts so
 * the emoji pattern wraps infinitely in all directions (horizontal, vertical, diagonal).
 */
val QrEmojiTileLayout: List<QrEmojiTileSlot> = listOf(
    QrEmojiTileSlot(0.10f, 0.08f, 0.72f, -12f, 0),
    QrEmojiTileSlot(0.42f, 0.14f, 0.56f, 9f, 2),
    QrEmojiTileSlot(0.76f, 0.10f, 1.08f, -6f, 1),
    QrEmojiTileSlot(0.24f, 0.34f, 1.00f, 11f, 0),
    QrEmojiTileSlot(0.62f, 0.38f, 0.86f, -14f, 2),
    QrEmojiTileSlot(0.90f, 0.42f, 0.52f, 8f, 1),
    QrEmojiTileSlot(0.12f, 0.62f, 0.64f, 14f, 1),
    QrEmojiTileSlot(0.46f, 0.66f, 1.12f, -9f, 0),
    QrEmojiTileSlot(0.80f, 0.72f, 0.78f, 10f, 2),
    QrEmojiTileSlot(0.28f, 0.88f, 0.92f, -11f, 1),
    QrEmojiTileSlot(0.66f, 0.92f, 0.58f, 7f, 0)
)

fun positiveModulo(value: Float, modulus: Float): Float {
    if (modulus <= 0f) return 0f
    val rem = value % modulus
    return if (rem < 0f) rem + modulus else rem
}

fun generateProfileQrMatrix(payload: String): BitMatrix? = runCatching {
    val hints = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
        EncodeHintType.MARGIN to 0,
        EncodeHintType.CHARACTER_SET to "UTF-8"
    )
    QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
}.getOrNull()

fun isFinderZone(x: Int, y: Int, size: Int): Boolean {
    val inTopLeft = x < 7 && y < 7
    val inTopRight = x >= size - 7 && y < 7
    val inBottomLeft = x < 7 && y >= size - 7
    return inTopLeft || inTopRight || inBottomLeft
}

fun isCenterLogoCutout(x: Int, y: Int, size: Int): Boolean {
    val center = (size - 1) / 2f
    val dx = x - center
    val dy = y - center
    val radiusModules = size * 0.145f
    return (dx * dx + dy * dy) <= (radiusModules * radiusModules)
}

/**
 * Renders the full styled Telegram-like QR card artwork (background gradient + scattered emojis +
 * crisp white rounded card + styled QR code + real UChat center logo + @USERNAME) onto a 1080x1920 Bitmap.
 */
fun renderProfileQrCardBitmap(
    context: Context,
    username: String,
    theme: QrBackgroundTheme,
    emojis: List<String>,
    panXFrac: Float,
    panYFrac: Float
): Bitmap {
    val width = 1080
    val height = 1920
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)

    // 1. Background vertical gradient
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            theme.topColor.toArgb(),
            theme.bottomColor.toArgb(),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    // 2. Infinitely tiled scattered emojis matching current pan offset
    if (emojis.isNotEmpty()) {
        val tilePx = 760f
        val shiftX = positiveModulo(panXFrac * tilePx, tilePx)
        val shiftY = positiveModulo(panYFrac * tilePx, tilePx)
        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
        }
        val baseSize = 72f
        val startTileX = -1
        val endTileX = (width / tilePx).toInt() + 1
        val startTileY = -1
        val endTileY = (height / tilePx).toInt() + 1
        for (ty in startTileY..endTileY) {
            for (tx in startTileX..endTileX) {
                QrEmojiTileLayout.forEachIndexed { idx, slot ->
                    val glyph = emojis[(slot.emojiSlotIndex + idx) % emojis.size]
                    val drawX = tx * tilePx + slot.xFrac * tilePx + shiftX
                    val drawY = ty * tilePx + slot.yFrac * tilePx + shiftY
                    if (drawX >= -140f && drawX <= width + 140f && drawY >= -140f && drawY <= height + 140f) {
                        emojiPaint.textSize = baseSize * slot.scale
                        canvas.save()
                        canvas.rotate(slot.rotationDeg, drawX, drawY)
                        canvas.drawText(glyph, drawX, drawY + emojiPaint.textSize * 0.35f, emojiPaint)
                        canvas.restore()
                    }
                }
            }
        }
    }

    // 3. Centered crisp white rounded QR card with soft elevation shadow
    val cardW = 790f
    val cardH = 920f
    val cardLeft = (width - cardW) / 2f
    val cardTop = (height - cardH) / 2f
    val cardRect = RectF(cardLeft, cardTop, cardLeft + cardW, cardTop + cardH)
    val cardCorner = 78f

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        setShadowLayer(42f, 0f, 18f, android.graphics.Color.argb(65, 0, 0, 0))
    }
    canvas.drawRoundRect(cardRect, cardCorner, cardCorner, shadowPaint)

    // 4. Styled QR code inside the white card
    val cleanHandle = UChatDeepLinks.sanitizeUsername(username)
    val payload = UChatDeepLinks.profileWebLink(cleanHandle)
    val matrix = generateProfileQrMatrix(payload)
    val qrSize = 590f
    val qrLeft = cardLeft + (cardW - qrSize) / 2f
    val qrTop = cardTop + 86f
    val dotColorInt = theme.qrDotColor.toArgb()

    if (matrix != null) {
        val count = matrix.width
        val cell = qrSize / count.toFloat()
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dotColorInt
            style = Paint.Style.FILL
        }
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.FILL
        }

        // Data modules (rounded pills/dots)
        val dotRadius = cell * 0.42f
        val inset = cell * 0.06f
        for (y in 0 until count) {
            for (x in 0 until count) {
                if (!matrix.get(x, y)) continue
                if (isFinderZone(x, y, count)) continue
                if (isCenterLogoCutout(x, y, count)) continue
                val l = qrLeft + x * cell + inset
                val t = qrTop + y * cell + inset
                val r = qrLeft + (x + 1) * cell - inset
                val b = qrTop + (y + 1) * cell - inset
                canvas.drawRoundRect(RectF(l, t, r, b), dotRadius, dotRadius, dotPaint)
            }
        }

        // Three rounded Telegram-style finder eyes
        fun drawFinderEye(col: Int, row: Int) {
            val fl = qrLeft + col * cell
            val ft = qrTop + row * cell
            val outerSize = 7f * cell
            canvas.drawRoundRect(
                RectF(fl, ft, fl + outerSize, ft + outerSize),
                cell * 2.1f,
                cell * 2.1f,
                dotPaint
            )
            val innerInset = 1f * cell
            canvas.drawRoundRect(
                RectF(fl + innerInset, ft + innerInset, fl + outerSize - innerInset, ft + outerSize - innerInset),
                cell * 1.35f,
                cell * 1.35f,
                whitePaint
            )
            val coreInset = 2f * cell
            canvas.drawRoundRect(
                RectF(fl + coreInset, ft + coreInset, fl + outerSize - coreInset, ft + outerSize - coreInset),
                cell * 0.95f,
                cell * 0.95f,
                dotPaint
            )
        }
        drawFinderEye(0, 0)
        drawFinderEye(count - 7, 0)
        drawFinderEye(0, count - 7)

        // Center UChat Logo badge
        val cx = qrLeft + qrSize / 2f
        val cy = qrTop + qrSize / 2f
        val badgeOuterR = qrSize * 0.135f
        val badgeInnerR = qrSize * 0.112f
        canvas.drawCircle(cx, cy, badgeOuterR, whitePaint)
        canvas.drawCircle(cx, cy, badgeInnerR, dotPaint)

        val customLogoBmp = com.example.ui.theme.AppLogoBrandingManager.loadCachedOrDownloadLogoBitmap(context)
        if (customLogoBmp != null) {
            val saveCount = canvas.save()
            val clipPath = android.graphics.Path().apply {
                addCircle(cx, cy, badgeInnerR, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            val destRect = RectF(
                cx - badgeInnerR,
                cy - badgeInnerR,
                cx + badgeInnerR,
                cy + badgeInnerR
            )
            canvas.drawBitmap(customLogoBmp, null, destRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            canvas.restoreToCount(saveCount)
        } else {
            val logoDrawable = ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)
            if (logoDrawable != null) {
                val iconHalf = (badgeInnerR * 1.18f).toInt()
                logoDrawable.setBounds(
                    (cx - iconHalf).toInt(),
                    (cy - iconHalf).toInt(),
                    (cx + iconHalf).toInt(),
                    (cy + iconHalf).toInt()
                )
                logoDrawable.draw(canvas)
            }
        }
    }

    // 5. Bold uppercase @USERNAME centered beneath the QR code
    val handleText = "@${cleanHandle.uppercase()}"
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dotColorInt
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.03f
        textSize = min(62f, 520f / (handleText.length.coerceAtLeast(8) * 0.56f))
    }
    canvas.drawText(handleText, cardLeft + cardW / 2f, qrTop + qrSize + 120f, textPaint)

    // Subtle UChat branding footer
    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(170, 255, 255, 255)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        textSize = 34f
        letterSpacing = 0.08f
    }
    canvas.drawText("UCHAT", width / 2f, cardTop + cardH + 92f, brandPaint)

    return bitmap
}

fun saveQrBitmapToGallery(
    context: Context,
    bitmap: Bitmap,
    username: String
): Result<String> = runCatching {
    val cleanHandle = UChatDeepLinks.sanitizeUsername(username).ifBlank { "profile" }
    val fileName = "UChat_QR_${cleanHandle}_${System.currentTimeMillis()}.png"

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/UChat")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Unable to create gallery entry")
        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: error("Unable to write QR image")
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        "Saved to Pictures/UChat"
    } else {
        @Suppress("DEPRECATION")
        val picturesDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "UChat"
        ).apply { mkdirs() }
        val outFile = File(picturesDir, fileName)
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        "Saved to Pictures/UChat"
    }
}

fun shareQrBitmapAndLink(
    context: Context,
    bitmap: Bitmap,
    username: String
): Result<Unit> = runCatching {
    val cleanHandle = UChatDeepLinks.sanitizeUsername(username).ifBlank { "profile" }
    val dir = File(context.cacheDir, "shared_imports").apply { mkdirs() }
    val file = File(dir, "uchat_qr_$cleanHandle.png")
    FileOutputStream(file).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Scan to message @$cleanHandle on UChat")
        putExtra(Intent.EXTRA_TEXT, UChatDeepLinks.profileShareMessage(cleanHandle))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share UChat QR Code"))
}
