package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropRotate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EditorTool { NONE, CROP_ROTATE, TEXT, DRAW }

private val EDITOR_PALETTE = listOf(
    Color.White,
    Color(0xFF25D366),
    Color(0xFFFFD60A),
    Color(0xFFFF453A),
    Color(0xFF0A84FF),
    Color(0xFFBF5AF2),
    Color(0xFFFF9F0A),
    Color.Black
)

data class EditorStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: List<Offset>, // normalized 0..1 relative to displayed image rect
    val colorArgb: Int,
    val widthFraction: Float // relative to min(width, height)
)

data class EditorTextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val xFraction: Float = 0.5f, // normalized 0..1
    val yFraction: Float = 0.5f, // normalized 0..1
    val colorArgb: Int = android.graphics.Color.WHITE,
    val hasBackground: Boolean = true,
    val scale: Float = 1f
)

data class EditableMediaDraft(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val caption: String = "",
    val rotationDegrees: Int = 0, // 0, 90, 180, 270
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val strokes: List<EditorStroke> = emptyList(),
    val textOverlays: List<EditorTextOverlay> = emptyList()
)

data class EditedMediaOutput(
    val base64Jpeg: String,
    val caption: String,
    val isPrivateView: Boolean = false
)

private fun decodeUriToEditorBitmap(context: Context, uri: Uri, maxDim: Int = 1600): Bitmap? {
    return runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null
        var sample = 1
        while ((origW / sample) > maxDim * 2 || (origH / sample) > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        // Respect EXIF orientation if present
        val exifRot = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = android.media.ExifInterface(stream)
                when (exif.getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL
                )) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)

        val base = if (exifRot != 0f) {
            val m = Matrix().apply { postRotate(exifRot) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val maxSide = maxOf(base.width, base.height)
        if (maxSide > maxDim) {
            val scale = maxDim.toFloat() / maxSide.toFloat()
            val nw = (base.width * scale).roundToInt().coerceAtLeast(1)
            val nh = (base.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(base, nw, nh, true).also {
                if (it != base) base.recycle()
            }
        } else {
            base
        }
    }.getOrNull()
}

private fun rotateBitmapDegrees(src: Bitmap, degrees: Int): Bitmap {
    val norm = ((degrees % 360) + 360) % 360
    if (norm == 0) return src
    val m = Matrix().apply { postRotate(norm.toFloat()) }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
}

private fun renderFinalEditedBitmap(
    source: Bitmap,
    draft: EditableMediaDraft,
    applyCrop: Boolean = true
): Bitmap {
    val rotated = rotateBitmapDegrees(source, draft.rotationDegrees)
    val base = if (applyCrop) {
        val leftPx = (draft.cropLeft.coerceIn(0f, 0.9f) * rotated.width).roundToInt()
        val topPx = (draft.cropTop.coerceIn(0f, 0.9f) * rotated.height).roundToInt()
        val rightPx = (draft.cropRight.coerceIn(draft.cropLeft + 0.08f, 1f) * rotated.width).roundToInt()
        val bottomPx = (draft.cropBottom.coerceIn(draft.cropTop + 0.08f, 1f) * rotated.height).roundToInt()
        val cw = (rightPx - leftPx).coerceAtLeast(16).coerceAtMost(rotated.width - leftPx)
        val ch = (bottomPx - topPx).coerceAtLeast(16).coerceAtMost(rotated.height - topPx)
        Bitmap.createBitmap(rotated, leftPx, topPx, cw, ch)
    } else {
        rotated
    }

    val mutable = base.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = AndroidCanvas(mutable)
    val w = mutable.width.toFloat()
    val h = mutable.height.toFloat()
    val minSide = min(w, h)

    // Draw strokes (normalized relative to cropped/rotated image when drawn after crop)
    draft.strokes.forEach { stroke ->
        if (stroke.points.size >= 2) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = stroke.colorArgb
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = (stroke.widthFraction * minSide).coerceAtLeast(3f)
            }
            val p = AndroidPath()
            p.moveTo(stroke.points.first().x * w, stroke.points.first().y * h)
            for (i in 1 until stroke.points.size) {
                val prev = stroke.points[i - 1]
                val curr = stroke.points[i]
                val midX = ((prev.x + curr.x) * 0.5f) * w
                val midY = ((prev.y + curr.y) * 0.5f) * h
                p.quadTo(prev.x * w, prev.y * h, midX, midY)
            }
            val last = stroke.points.last()
            p.lineTo(last.x * w, last.y * h)
            canvas.drawPath(p, paint)
        }
    }

    // Draw text overlays
    draft.textOverlays.forEach { ov ->
        if (ov.text.isNotBlank()) {
            val textSizePx = (minSide * 0.068f * ov.scale).coerceIn(18f, minSide * 0.28f)
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ov.colorArgb
                textSize = textSizePx
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val maxTextW = (w * 0.86f).roundToInt().coerceAtLeast(60)
            @Suppress("DEPRECATION")
            val layout = StaticLayout(
                ov.text,
                textPaint,
                maxTextW,
                Layout.Alignment.ALIGN_CENTER,
                1.08f,
                0f,
                false
            )
            var widestLine = 0f
            for (i in 0 until layout.lineCount) {
                widestLine = maxOf(widestLine, layout.getLineWidth(i))
            }
            val padH = textSizePx * 0.42f
            val padV = textSizePx * 0.24f
            val cx = ov.xFraction * w
            val cy = ov.yFraction * h
            val boxW = widestLine + padH * 2f
            val boxH = layout.height + padV * 2f
            val left = (cx - boxW / 2f).coerceIn(4f, (w - boxW - 4f).coerceAtLeast(4f))
            val top = (cy - boxH / 2f).coerceIn(4f, (h - boxH - 4f).coerceAtLeast(4f))

            if (ov.hasBackground) {
                val isDarkText = ov.colorArgb == android.graphics.Color.BLACK
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkText) android.graphics.Color.argb(230, 255, 255, 255)
                    else android.graphics.Color.argb(200, 18, 22, 26)
                    style = Paint.Style.FILL
                }
                val r = textSizePx * 0.34f
                canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), r, r, bgPaint)
            } else {
                textPaint.setShadowLayer(textSizePx * 0.14f, 0f, textSizePx * 0.05f, android.graphics.Color.BLACK)
            }

            canvas.save()
            canvas.translate(left + (boxW - maxTextW) / 2f, top + padV)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    if (rotated !== source) rotated.recycle()
    if (base !== rotated && base !== source) base.recycle()
    return mutable
}

private fun bitmapToOptimizedJpegBase64(bitmap: Bitmap, quality: Int = 86, maxBytes: Int = 1_800_000): String {
    var q = quality
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
    while (out.size() > maxBytes && q > 52) {
        q -= 10
        out.reset()
        bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
    }
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

/**
 * Renders the WhatsApp-style media editor directly inside the Activity root window
 * (avoiding a separate DialogWindow that older/short MIUI & ColorOS devices clip above
 * the permanent 3-button navigation bar).
 */
object MediaEditorOverlayController {
    class Entry(
        val key: Any,
        initialUris: List<Uri>,
        recipientLabel: String,
        allowPrivateView: Boolean,
        onAddMoreClick: (() -> Unit)?,
        onRemoveUri: ((Uri) -> Unit)?,
        onSaveMessage: ((String) -> Unit)?,
        onDismiss: () -> Unit,
        onSend: (List<EditedMediaOutput>) -> Unit
    ) {
        var initialUris by mutableStateOf(initialUris)
        var recipientLabel by mutableStateOf(recipientLabel)
        var allowPrivateView by mutableStateOf(allowPrivateView)
        var onAddMoreClick by mutableStateOf(onAddMoreClick)
        var onRemoveUri by mutableStateOf(onRemoveUri)
        var onSaveMessage by mutableStateOf(onSaveMessage)
        var onDismiss by mutableStateOf(onDismiss)
        var onSend by mutableStateOf(onSend)
    }

    var current by mutableStateOf<Entry?>(null)
        private set

    fun show(entry: Entry) {
        current = entry
    }

    fun dismiss(key: Any) {
        if (current?.key === key) {
            current = null
        }
    }
}

@Composable
fun MediaEditorOverlayHost() {
    val entry = MediaEditorOverlayController.current ?: return
    MediaEditorOverlayContent(
        initialUris = entry.initialUris,
        recipientLabel = entry.recipientLabel,
        allowPrivateView = entry.allowPrivateView,
        onAddMoreClick = entry.onAddMoreClick,
        onRemoveUri = entry.onRemoveUri,
        onSaveMessage = entry.onSaveMessage,
        onDismiss = entry.onDismiss,
        onSend = entry.onSend
    )
}

/**
 * WhatsApp-style full-screen multi-image preview & editor (1 to 5 images).
 * Includes: Close (X), Save, Crop & Rotate, Text (Aa), Freehand Drawing (Annotation),
 * thumbnail switcher, Add/Remove images, Caption pill, Private View (P) toggle, recipient badge, and Send button.
 * Intentionally excludes HD, Sticker, and AI buttons.
 */
@Composable
fun MediaEditorOverlay(
    initialUris: List<Uri>,
    recipientLabel: String,
    allowPrivateView: Boolean = false,
    onAddMoreClick: (() -> Unit)? = null,
    onRemoveUri: ((Uri) -> Unit)? = null,
    onSaveMessage: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSend: (List<EditedMediaOutput>) -> Unit
) {
    val hostKey = remember { Any() }
    val entry = remember(hostKey) {
        MediaEditorOverlayController.Entry(
            key = hostKey,
            initialUris = initialUris,
            recipientLabel = recipientLabel,
            allowPrivateView = allowPrivateView,
            onAddMoreClick = onAddMoreClick,
            onRemoveUri = onRemoveUri,
            onSaveMessage = onSaveMessage,
            onDismiss = onDismiss,
            onSend = onSend
        )
    }
    LaunchedEffect(initialUris, recipientLabel, allowPrivateView, onAddMoreClick, onRemoveUri, onSaveMessage, onDismiss, onSend) {
        entry.initialUris = initialUris
        entry.recipientLabel = recipientLabel
        entry.allowPrivateView = allowPrivateView
        entry.onAddMoreClick = onAddMoreClick
        entry.onRemoveUri = onRemoveUri
        entry.onSaveMessage = onSaveMessage
        entry.onDismiss = onDismiss
        entry.onSend = onSend
        if (MediaEditorOverlayController.current?.key !== hostKey) {
            MediaEditorOverlayController.show(entry)
        }
    }
    DisposableEffect(hostKey) {
        MediaEditorOverlayController.show(entry)
        onDispose {
            MediaEditorOverlayController.dismiss(hostKey)
        }
    }
}

@Composable
private fun MediaEditorOverlayContent(
    initialUris: List<Uri>,
    recipientLabel: String,
    allowPrivateView: Boolean = false,
    onAddMoreClick: (() -> Unit)? = null,
    onRemoveUri: ((Uri) -> Unit)? = null,
    onSaveMessage: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSend: (List<EditedMediaOutput>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val drafts = remember { mutableStateListOf<EditableMediaDraft>() }
    val bitmapCache = remember { mutableStateMapOf<String, Bitmap>() }
    var activeIndex by remember { mutableIntStateOf(0) }
    var activeTool by remember { mutableStateOf(EditorTool.NONE) }
    var activeColor by remember { mutableStateOf(EDITOR_PALETTE[1]) } // UChat green default
    var brushWidthFrac by remember { mutableFloatStateOf(0.014f) }
    var isExporting by remember { mutableStateOf(false) }
    var isPrivateView by remember { mutableStateOf(false) }
    var showPrivateViewSheet by remember { mutableStateOf(false) }

    // Snapshot of the active draft when entering crop/rotate mode so Cancel restores cleanly
    var cropEntrySnapshot by remember { mutableStateOf<EditableMediaDraft?>(null) }

    // Text editor modal state
    var showTextDialog by remember { mutableStateOf(false) }
    var editingTextId by remember { mutableStateOf<String?>(null) }
    var textDraft by remember { mutableStateOf("") }
    var textBgEnabled by remember { mutableStateOf(true) }
    var textScale by remember { mutableFloatStateOf(1f) }
    var selectedTextOverlayId by remember { mutableStateOf<String?>(null) }

    // Active freehand stroke while dragging
    var liveStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    // Pinch-to-zoom & pan state for preview and annotation
    var previewScale by remember { mutableFloatStateOf(1f) }
    var previewOffset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(activeIndex, activeTool == EditorTool.CROP_ROTATE) {
        previewScale = 1f
        previewOffset = Offset.Zero
    }

    // Sync additions and removals with caller's URI list (capped at 5)
    LaunchedEffect(initialUris) {
        val incomingSet = initialUris.toSet()
        // Remove any drafts that were removed from caller's list (keeps delete + add-more consistent)
        val removed = drafts.filter { it.uri !in incomingSet }
        if (removed.isNotEmpty()) {
            removed.forEach { bitmapCache.remove(it.id) }
            drafts.removeAll(removed)
        }
        val existingUris = drafts.map { it.uri }.toSet()
        initialUris.forEach { uri ->
            if (uri !in existingUris && drafts.size < 5) {
                drafts.add(EditableMediaDraft(uri = uri))
            }
        }
        if (activeIndex >= drafts.size) activeIndex = (drafts.size - 1).coerceAtLeast(0)
    }

    // Pre-decode all selected draft thumbnails into reactive bitmapCache so no thumbnail stays blank
    val draftIdsSnapshot = drafts.map { it.id }
    LaunchedEffect(draftIdsSnapshot) {
        drafts.toList().forEach { item ->
            val cached = bitmapCache[item.id]
            if (cached == null || cached.isRecycled) {
                val decoded = withContext(Dispatchers.IO) { decodeUriToEditorBitmap(context, item.uri) }
                if (decoded != null) {
                    bitmapCache[item.id] = decoded
                }
            }
        }
    }

    val activeDraft = drafts.getOrNull(activeIndex)
    var activeBitmap by remember(activeDraft?.id) { mutableStateOf<Bitmap?>(null) }
    var loadingBitmap by remember(activeDraft?.id) { mutableStateOf(true) }

    LaunchedEffect(activeDraft?.id) {
        val current = activeDraft ?: return@LaunchedEffect
        val cached = bitmapCache[current.id]
        if (cached != null && !cached.isRecycled) {
            activeBitmap = cached
            loadingBitmap = false
            return@LaunchedEffect
        }
        loadingBitmap = true
        val decoded = withContext(Dispatchers.IO) { decodeUriToEditorBitmap(context, current.uri) }
        if (decoded != null) {
            bitmapCache[current.id] = decoded
        }
        activeBitmap = decoded
        loadingBitmap = false
    }

    // Build rotated/cropped preview bitmap for non-crop modes (and rotated-only for crop mode)
    val previewBitmap = remember(
        activeBitmap,
        activeDraft?.rotationDegrees,
        activeDraft?.cropLeft,
        activeDraft?.cropTop,
        activeDraft?.cropRight,
        activeDraft?.cropBottom,
        activeTool
    ) {
        val src = activeBitmap ?: return@remember null
        val d = activeDraft ?: return@remember src
        val rotated = rotateBitmapDegrees(src, d.rotationDegrees)
        if (activeTool == EditorTool.CROP_ROTATE) {
            rotated
        } else {
            val l = (d.cropLeft.coerceIn(0f, 0.9f) * rotated.width).roundToInt()
            val t = (d.cropTop.coerceIn(0f, 0.9f) * rotated.height).roundToInt()
            val r = (d.cropRight.coerceIn(d.cropLeft + 0.08f, 1f) * rotated.width).roundToInt()
            val b = (d.cropBottom.coerceIn(d.cropTop + 0.08f, 1f) * rotated.height).roundToInt()
            val cw = (r - l).coerceAtLeast(16).coerceAtMost(rotated.width - l)
            val ch = (b - t).coerceAtLeast(16).coerceAtMost(rotated.height - t)
            if (l == 0 && t == 0 && cw == rotated.width && ch == rotated.height) rotated
            else Bitmap.createBitmap(rotated, l, t, cw, ch)
        }
    }

    fun updateActiveDraft(transform: (EditableMediaDraft) -> EditableMediaDraft) {
        if (activeIndex in drafts.indices) {
            drafts[activeIndex] = transform(drafts[activeIndex])
        }
    }

    BackHandler(enabled = !isExporting) {
        if (activeTool != EditorTool.NONE) {
            activeTool = EditorTool.NONE
        } else {
            onDismiss()
        }
    }
    val view = LocalView.current
    DisposableEffect(view) {
        val activityWindow = run {
            var c: Context? = view.context
            var found: android.view.Window? = null
            while (c is android.content.ContextWrapper) {
                if (c is android.app.Activity) {
                    found = c.window
                    break
                }
                c = c.baseContext
            }
            found
        }
        val actController = activityWindow?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val prevLightStatus = actController?.isAppearanceLightStatusBars
        val prevLightNav = actController?.isAppearanceLightNavigationBars
        @Suppress("DEPRECATION")
        val prevNavColor = activityWindow?.navigationBarColor
        @Suppress("DEPRECATION")
        val prevStatusColor = activityWindow?.statusBarColor

        activityWindow?.let { w ->
            WindowCompat.setDecorFitsSystemWindows(w, false)
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            @Suppress("DEPRECATION")
            w.clearFlags(
                android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                    android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
            )
            // Pure black bar color guarantees 100% black even on legacy Android 7–10 / MIUI ROMs
            @Suppress("DEPRECATION")
            w.statusBarColor = android.graphics.Color.BLACK
            @Suppress("DEPRECATION")
            w.navigationBarColor = android.graphics.Color.BLACK
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                w.navigationBarDividerColor = android.graphics.Color.BLACK
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                w.isStatusBarContrastEnforced = false
                w.isNavigationBarContrastEnforced = false
            }
            val ctrl = WindowCompat.getInsetsController(w, w.decorView)
            ctrl.isAppearanceLightStatusBars = false
            ctrl.isAppearanceLightNavigationBars = false
        }
        onDispose {
            activityWindow?.let { w ->
                @Suppress("DEPRECATION")
                if (prevStatusColor != null) w.statusBarColor = prevStatusColor
                @Suppress("DEPRECATION")
                if (prevNavColor != null) w.navigationBarColor = prevNavColor
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    w.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
                }
            }
            if (prevLightStatus != null) actController.isAppearanceLightStatusBars = prevLightStatus
            if (prevLightNav != null) actController.isAppearanceLightNavigationBars = prevLightNav
        }
    }

    val safeTop = rememberSafeStatusBarTopDp()
    val safeBottom = rememberSafeNavAndImeBottomDp()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            }
            .testTag("media_editor_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = safeTop, bottom = safeBottom)
        ) {
                // Top Action Bar (hidden during Crop mode for full WhatsApp-style unobstructed canvas)
                // HD, Sticker, and AI buttons intentionally omitted
                AnimatedVisibility(visible = activeTool != EditorTool.CROP_ROTATE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    EditorCircleButton(
                        icon = Icons.Filled.Close,
                        contentDescription = "Close editor",
                        onClick = {
                            if (activeTool != EditorTool.NONE) activeTool = EditorTool.NONE
                            else onDismiss()
                        },
                        testTag = "media_editor_close_btn"
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Save/Download current edited image
                        EditorCircleButton(
                            icon = Icons.Filled.Download,
                            contentDescription = "Save edited image",
                            onClick = {
                                val src = activeBitmap ?: return@EditorCircleButton
                                val d = activeDraft ?: return@EditorCircleButton
                                scope.launch {
                                    val saved = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val outBmp = renderFinalEditedBitmap(src, d)
                                            val name = "UChat_${System.currentTimeMillis()}.jpg"
                                            val values = android.content.ContentValues().apply {
                                                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name)
                                                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                                            }
                                            val uri = context.contentResolver.insert(
                                                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                                values
                                            ) ?: return@runCatching null
                                            context.contentResolver.openOutputStream(uri)?.use { stream ->
                                                outBmp.compress(Bitmap.CompressFormat.JPEG, 92, stream)
                                            }
                                            name
                                        }.getOrNull()
                                    }
                                    onSaveMessage?.invoke(
                                        if (saved != null) "Saved $saved to Gallery" else "Could not save image"
                                    )
                                }
                            },
                            testTag = "media_editor_save_btn"
                        )
                        // Crop & Rotate
                        EditorCircleButton(
                            icon = Icons.Filled.CropRotate,
                            contentDescription = "Crop and rotate",
                            active = activeTool == EditorTool.CROP_ROTATE,
                            onClick = {
                                cropEntrySnapshot = activeDraft
                                activeTool = EditorTool.CROP_ROTATE
                                selectedTextOverlayId = null
                            },
                            testTag = "media_editor_crop_btn"
                        )
                        // Text Overlay (Aa)
                        EditorCircleButton(
                            icon = Icons.Filled.TextFields,
                            contentDescription = "Add text",
                            active = activeTool == EditorTool.TEXT,
                            onClick = {
                                activeTool = EditorTool.TEXT
                                editingTextId = null
                                textDraft = ""
                                textBgEnabled = true
                                textScale = 1f
                                showTextDialog = true
                            },
                            testTag = "media_editor_text_btn"
                        )
                        // Freehand Annotation / Pencil
                        EditorCircleButton(
                            icon = Icons.Filled.Edit,
                            contentDescription = "Draw on image",
                            active = activeTool == EditorTool.DRAW,
                            onClick = {
                                activeTool = if (activeTool == EditorTool.DRAW) EditorTool.NONE else EditorTool.DRAW
                                selectedTextOverlayId = null
                            },
                            testTag = "media_editor_draw_btn"
                        )
                    }
                }
                }

                // Tool Sub-bar (Palette / Stroke / Crop Actions)
                AnimatedVisibility(visible = activeTool == EditorTool.DRAW) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EDITOR_PALETTE.forEach { swatch ->
                                    ColorSwatchDot(
                                        color = swatch,
                                        selected = activeColor == swatch,
                                        onClick = { activeColor = swatch }
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        updateActiveDraft { d ->
                                            if (d.strokes.isNotEmpty()) d.copy(strokes = d.strokes.dropLast(1)) else d
                                        }
                                    },
                                    modifier = Modifier.testTag("media_editor_undo_draw")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo stroke", tint = Color.White)
                                }
                                IconButton(
                                    onClick = { updateActiveDraft { d -> d.copy(strokes = emptyList()) } },
                                    modifier = Modifier.testTag("media_editor_clear_draw")
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear drawing", tint = Color.White)
                                }
                                IconButton(
                                    onClick = { activeTool = EditorTool.NONE }
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = "Done drawing", tint = Color(0xFF25D366))
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Size", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.width(8.dp))
                            Slider(
                                value = brushWidthFrac,
                                onValueChange = { brushWidthFrac = it },
                                valueRange = 0.006f..0.036f,
                                colors = SliderDefaults.colors(
                                    thumbColor = activeColor,
                                    activeTrackColor = activeColor
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = activeTool == EditorTool.CROP_ROTATE && activeDraft != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditorChipButton("Free") {
                            updateActiveDraft { it.copy(cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f) }
                        }
                        EditorChipButton("1:1") {
                            val bmp = previewBitmap ?: return@EditorChipButton
                            val aspect = bmp.width.toFloat() / bmp.height.toFloat()
                            if (aspect > 1f) {
                                val wFrac = 1f / aspect
                                val m = (1f - wFrac) / 2f
                                updateActiveDraft { it.copy(cropLeft = m, cropRight = 1f - m, cropTop = 0f, cropBottom = 1f) }
                            } else {
                                val hFrac = aspect
                                val m = (1f - hFrac) / 2f
                                updateActiveDraft { it.copy(cropTop = m, cropBottom = 1f - m, cropLeft = 0f, cropRight = 1f) }
                            }
                        }
                        EditorChipButton("4:5") {
                            val bmp = previewBitmap ?: return@EditorChipButton
                            val target = 0.8f
                            val aspect = bmp.width.toFloat() / bmp.height.toFloat()
                            if (aspect > target) {
                                val wFrac = (target / aspect).coerceIn(0.2f, 1f)
                                val m = (1f - wFrac) / 2f
                                updateActiveDraft { it.copy(cropLeft = m, cropRight = 1f - m, cropTop = 0f, cropBottom = 1f) }
                            } else {
                                val hFrac = (aspect / target).coerceIn(0.2f, 1f)
                                val m = (1f - hFrac) / 2f
                                updateActiveDraft { it.copy(cropTop = m, cropBottom = 1f - m, cropLeft = 0f, cropRight = 1f) }
                            }
                        }
                        EditorChipButton("16:9") {
                            val bmp = previewBitmap ?: return@EditorChipButton
                            val target = 16f / 9f
                            val aspect = bmp.width.toFloat() / bmp.height.toFloat()
                            if (aspect > target) {
                                val wFrac = (target / aspect).coerceIn(0.2f, 1f)
                                val m = (1f - wFrac) / 2f
                                updateActiveDraft { it.copy(cropLeft = m, cropRight = 1f - m, cropTop = 0f, cropBottom = 1f) }
                            } else {
                                val hFrac = (aspect / target).coerceIn(0.2f, 1f)
                                val m = (1f - hFrac) / 2f
                                updateActiveDraft { it.copy(cropTop = m, cropBottom = 1f - m, cropLeft = 0f, cropRight = 1f) }
                            }
                        }
                    }
                }

                // Selected text overlay resize & edit bar
                val selectedText = activeDraft?.textOverlays?.firstOrNull { it.id == selectedTextOverlayId }
                AnimatedVisibility(visible = selectedText != null && activeTool != EditorTool.CROP_ROTATE && activeTool != EditorTool.DRAW) {
                    val ov = selectedText ?: return@AnimatedVisibility
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Size", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = ov.scale,
                            onValueChange = { s ->
                                updateActiveDraft { d ->
                                    d.copy(textOverlays = d.textOverlays.map { if (it.id == ov.id) it.copy(scale = s) else it })
                                }
                            },
                            valueRange = 0.55f..2.2f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF25D366),
                                activeTrackColor = Color(0xFF25D366)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            editingTextId = ov.id
                            textDraft = ov.text
                            activeColor = Color(ov.colorArgb)
                            textBgEnabled = ov.hasBackground
                            textScale = ov.scale
                            showTextDialog = true
                        }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit text", tint = Color.White)
                        }
                        IconButton(onClick = {
                            updateActiveDraft { d ->
                                d.copy(textOverlays = d.textOverlays.filterNot { it.id == ov.id })
                            }
                            selectedTextOverlayId = null
                        }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove text", tint = Color(0xFFFF453A))
                        }
                    }
                }

                // Main Editor Canvas (clean WhatsApp fit-to-screen with generous visible preview area)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (activeTool == EditorTool.CROP_ROTATE) 16.dp else 8.dp,
                            vertical = if (activeTool == EditorTool.CROP_ROTATE) 14.dp else 4.dp
                        )
                        .clipToBounds(),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (loadingBitmap || bmp == null) {
                        CircularProgressIndicator(color = Color.White)
                    } else {
                        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                        val bmpRatio = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                        val dispW: Float
                        val dispH: Float
                        if (maxW / maxH > bmpRatio) {
                            dispH = maxH
                            dispW = dispH * bmpRatio
                        } else {
                            dispW = maxW
                            dispH = dispW / bmpRatio
                        }
                        val dispWDp = with(density) { dispW.toDp() }
                        val dispHDp = with(density) { dispH.toDp() }
                        val d = activeDraft

                        val latestScale by rememberUpdatedState(previewScale)
                        val latestOffset by rememberUpdatedState(previewOffset)
                        val latestColor by rememberUpdatedState(activeColor)
                        val latestBrushFrac by rememberUpdatedState(brushWidthFrac)
                        val latestTool by rememberUpdatedState(activeTool)
                        val latestActiveIndex by rememberUpdatedState(activeIndex)

                        fun clampPan(rawPan: Offset, scale: Float): Offset {
                            if (scale <= 1f) return Offset.Zero
                            val maxPanX = ((dispW * scale) - maxW).coerceAtLeast(0f) / 2f + (dispW * (scale - 1f) * 0.15f)
                            val maxPanY = ((dispH * scale) - maxH).coerceAtLeast(0f) / 2f + (dispH * (scale - 1f) * 0.15f)
                            return Offset(
                                rawPan.x.coerceIn(-maxPanX, maxPanX),
                                rawPan.y.coerceIn(-maxPanY, maxPanY)
                            )
                        }

                        // Gesture surface covering the whole preview container so pinch-zoom works seamlessly even near edges
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (activeTool == EditorTool.DRAW) {
                                        Modifier.pointerInput(activeIndex, dispW, dispH, maxW, maxH) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                val cx = maxW / 2f
                                                val cy = maxH / 2f
                                                fun toImageNorm(p: Offset): Offset {
                                                    val s = latestScale.coerceAtLeast(1f)
                                                    val off = latestOffset
                                                    val localX = ((p.x - cx - off.x) / s) + (dispW / 2f)
                                                    val localY = ((p.y - cy - off.y) / s) + (dispH / 2f)
                                                    return Offset(
                                                        (localX / dispW).coerceIn(0f, 1f),
                                                        (localY / dispH).coerceIn(0f, 1f)
                                                    )
                                                }
                                                var isPinching = false
                                                val strokeBuf = mutableListOf<Offset>()
                                                strokeBuf.add(toImageNorm(down.position))
                                                liveStrokePoints = strokeBuf.toList()

                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val pressed = event.changes.filter { it.pressed }
                                                    if (pressed.isEmpty()) break

                                                    if (pressed.size >= 2) {
                                                        if (!isPinching) {
                                                            isPinching = true
                                                            strokeBuf.clear()
                                                            liveStrokePoints = emptyList()
                                                        }
                                                        val zoomDelta = event.calculateZoom()
                                                        val panDelta = event.calculatePan()
                                                        val nextScale = (latestScale * zoomDelta).coerceIn(1f, 5f)
                                                        val nextOffset = if (nextScale <= 1.01f) {
                                                            Offset.Zero
                                                        } else {
                                                            clampPan(latestOffset + panDelta, nextScale)
                                                        }
                                                        previewScale = nextScale
                                                        previewOffset = nextOffset
                                                        event.changes.forEach { it.consume() }
                                                    } else if (!isPinching && latestTool == EditorTool.DRAW) {
                                                        val ch = pressed.first()
                                                        val norm = toImageNorm(ch.position)
                                                        if (strokeBuf.isEmpty() || (norm - strokeBuf.last()).getDistance() > 0.002f) {
                                                            strokeBuf.add(norm)
                                                            liveStrokePoints = strokeBuf.toList()
                                                        }
                                                        ch.consume()
                                                    }
                                                }

                                                if (!isPinching && strokeBuf.size >= 2 && latestActiveIndex == activeIndex) {
                                                    val newStroke = EditorStroke(
                                                        points = strokeBuf.toList(),
                                                        colorArgb = latestColor.toArgb(),
                                                        widthFraction = latestBrushFrac
                                                    )
                                                    updateActiveDraft { cur ->
                                                        cur.copy(strokes = cur.strokes + newStroke)
                                                    }
                                                }
                                                liveStrokePoints = emptyList()
                                            }
                                        }
                                    } else if (activeTool == EditorTool.NONE) {
                                        Modifier
                                            .pointerInput(activeIndex, dispW, dispH, maxW, maxH) {
                                                detectTapGestures(
                                                    onDoubleTap = {
                                                        if (latestScale > 1.05f) {
                                                            previewScale = 1f
                                                            previewOffset = Offset.Zero
                                                        } else {
                                                            previewScale = 2.5f
                                                            previewOffset = Offset.Zero
                                                        }
                                                    }
                                                )
                                            }
                                            .pointerInput(activeIndex, dispW, dispH, maxW, maxH) {
                                                detectTransformGestures { _, pan, zoom, _ ->
                                                    val nextScale = (latestScale * zoom).coerceIn(1f, 5f)
                                                    val nextOffset = if (nextScale <= 1.01f) {
                                                        Offset.Zero
                                                    } else {
                                                        clampPan(latestOffset + pan, nextScale)
                                                    }
                                                    previewScale = nextScale
                                                    previewOffset = nextOffset
                                                }
                                            }
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                        Box(
                            modifier = Modifier
                                .size(dispWDp, dispHDp)
                                .graphicsLayer {
                                    scaleX = previewScale
                                    scaleY = previewScale
                                    translationX = previewOffset.x
                                    translationY = previewOffset.y
                                }
                                .clip(RoundedCornerShape(if (activeTool == EditorTool.CROP_ROTATE) 0.dp else 10.dp))
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Edited photo preview",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )

                            // Strokes Canvas (always visible when not cropping; zoomed & panned identically with image)
                            if (activeTool != EditorTool.CROP_ROTATE && d != null) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val minS = min(size.width, size.height)
                                    fun drawStroke(pts: List<Offset>, color: Color, widthF: Float) {
                                        if (pts.size < 2) return
                                        val path = Path().apply {
                                            moveTo(pts.first().x * size.width, pts.first().y * size.height)
                                            for (i in 1 until pts.size) {
                                                val prev = pts[i - 1]
                                                val curr = pts[i]
                                                val mx = (prev.x + curr.x) * 0.5f * size.width
                                                val my = (prev.y + curr.y) * 0.5f * size.height
                                                quadraticTo(prev.x * size.width, prev.y * size.height, mx, my)
                                            }
                                            lineTo(pts.last().x * size.width, pts.last().y * size.height)
                                        }
                                        drawPath(
                                            path = path,
                                            color = color,
                                            style = Stroke(
                                                width = (widthF * minS).coerceAtLeast(3f),
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round
                                            )
                                        )
                                    }
                                    d.strokes.forEach { s ->
                                        drawStroke(s.points, Color(s.colorArgb), s.widthFraction)
                                    }
                                    if (liveStrokePoints.size >= 2) {
                                        drawStroke(liveStrokePoints, activeColor, brushWidthFrac)
                                    }
                                }
                            }

                            // Draggable Text Overlays
                            if (activeTool != EditorTool.CROP_ROTATE && d != null) {
                                d.textOverlays.forEach { ov ->
                                    val isSel = ov.id == selectedTextOverlayId
                                    val isDarkText = ov.colorArgb == android.graphics.Color.BLACK
                                    val baseSp = (min(dispWDp.value, dispHDp.value) * 0.068f * ov.scale).coerceIn(14f, 44f)
                                    Box(
                                        modifier = Modifier
                                            .offset {
                                                IntOffset(
                                                    (ov.xFraction * dispW).roundToInt() - (dispW * 0.35f).roundToInt(),
                                                    (ov.yFraction * dispH).roundToInt() - 36
                                                )
                                            }
                                            .width(with(density) { (dispW * 0.7f).toDp() })
                                            .pointerInput(ov.id, activeTool) {
                                                if (activeTool != EditorTool.DRAW) {
                                                    detectDragGestures(
                                                        onDragStart = { selectedTextOverlayId = ov.id },
                                                        onDrag = { change, drag ->
                                                            change.consume()
                                                            updateActiveDraft { cur ->
                                                                cur.copy(
                                                                    textOverlays = cur.textOverlays.map {
                                                                        if (it.id == ov.id) {
                                                                            it.copy(
                                                                                xFraction = (it.xFraction + drag.x / dispW).coerceIn(0.08f, 0.92f),
                                                                                yFraction = (it.yFraction + drag.y / dispH).coerceIn(0.08f, 0.92f)
                                                                            )
                                                                        } else it
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                            .clickable {
                                                selectedTextOverlayId = ov.id
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .then(
                                                    if (ov.hasBackground) {
                                                        Modifier
                                                            .background(
                                                                if (isDarkText) Color.White.copy(alpha = 0.9f)
                                                                else Color(0xCC12161A),
                                                                RoundedCornerShape(8.dp)
                                                            )
                                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                                    } else Modifier
                                                )
                                                .then(
                                                    if (isSel) Modifier.border(1.dp, Color(0xFF25D366), RoundedCornerShape(8.dp))
                                                    else Modifier
                                                )
                                        ) {
                                            Text(
                                                text = ov.text,
                                                color = Color(ov.colorArgb),
                                                fontSize = baseSp.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }

                            // Interactive Crop Rectangle Overlay
                            if (activeTool == EditorTool.CROP_ROTATE && d != null) {
                                CropOverlayHandles(
                                    cropLeft = d.cropLeft,
                                    cropTop = d.cropTop,
                                    cropRight = d.cropRight,
                                    cropBottom = d.cropBottom,
                                    widthPx = dispW,
                                    heightPx = dispH,
                                    onUpdate = { l, t, r, b ->
                                        updateActiveDraft { it.copy(cropLeft = l, cropTop = t, cropRight = r, cropBottom = b) }
                                    }
                                )
                            }
                        }

                        // Floating zoom pill (tap to reset zoom back to 1x)
                        if (previewScale > 1.05f && activeTool != EditorTool.CROP_ROTATE) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 10.dp)
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                                    .clickable {
                                        previewScale = 1f
                                        previewOffset = Offset.Zero
                                    }
                                    .testTag("media_editor_zoom_reset_pill")
                            ) {
                                Text(
                                    text = "${String.format("%.1f", previewScale)}× • Reset",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        }
                    }
                }

                // WhatsApp-style Crop Bottom Bar: Cancel (left, green) | Rotate 90° (center, white) | Done (right, green)
                if (activeTool == EditorTool.CROP_ROTATE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .testTag("media_editor_crop_bottom_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                cropEntrySnapshot?.let { snap ->
                                    if (activeIndex in drafts.indices && drafts[activeIndex].id == snap.id) {
                                        drafts[activeIndex] = snap
                                    }
                                }
                                cropEntrySnapshot = null
                                activeTool = EditorTool.NONE
                            },
                            modifier = Modifier.testTag("media_editor_crop_cancel_btn")
                        ) {
                            Text(
                                text = "Cancel",
                                color = Color(0xFF25D366),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        IconButton(
                            onClick = {
                                updateActiveDraft { cur ->
                                    // Rotate crop rectangle 90° clockwise along with the image
                                    val newL = (1f - cur.cropBottom).coerceIn(0f, 0.9f)
                                    val newT = cur.cropLeft.coerceIn(0f, 0.9f)
                                    val newR = (1f - cur.cropTop).coerceIn(newL + 0.08f, 1f)
                                    val newB = cur.cropRight.coerceIn(newT + 0.08f, 1f)
                                    cur.copy(
                                        rotationDegrees = (cur.rotationDegrees + 90) % 360,
                                        cropLeft = newL,
                                        cropTop = newT,
                                        cropRight = newR,
                                        cropBottom = newB
                                    )
                                }
                            },
                            modifier = Modifier.testTag("media_editor_crop_rotate_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RotateRight,
                                contentDescription = "Rotate 90 degrees",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        TextButton(
                            onClick = {
                                cropEntrySnapshot = null
                                activeTool = EditorTool.NONE
                            },
                            modifier = Modifier.testTag("media_editor_crop_done_btn")
                        ) {
                            Text(
                                text = "Done",
                                color = Color(0xFF25D366),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                // Multi-Image Thumbnail Strip (for 1..5 photos with reliable Delete & Add More)
                if (drafts.size > 1 || (onAddMoreClick != null && drafts.size < 5)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        drafts.forEachIndexed { idx, item ->
                            val isSelected = idx == activeIndex
                            val thumbBmp = bitmapCache[item.id]
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) Color(0xFF25D366) else Color.White.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        activeIndex = idx
                                        selectedTextOverlayId = null
                                    }
                            ) {
                                if (thumbBmp != null && !thumbBmp.isRecycled) {
                                    Image(
                                        bitmap = thumbBmp.asImageBitmap(),
                                        contentDescription = "Selected photo ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(Modifier.fillMaxSize().background(Color(0xFF1F272B)))
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.78f))
                                        .clickable {
                                            val removedDraft = drafts.removeAt(idx)
                                            bitmapCache.remove(removedDraft.id)
                                            onRemoveUri?.invoke(removedDraft.uri)
                                            if (drafts.isEmpty()) {
                                                onDismiss()
                                            } else if (activeIndex >= drafts.size) {
                                                activeIndex = (drafts.size - 1).coerceAtLeast(0)
                                            }
                                        }
                                        .testTag("media_editor_remove_photo_$idx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                        if (onAddMoreClick != null && drafts.size < 5) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF1A2226))
                                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                                    .clickable(onClick = onAddMoreClick)
                                    .testTag("media_editor_add_more_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Add more photos", tint = Color.White)
                            }
                        }
                    }
                }

                // Bottom WhatsApp-style Caption Pill
                Surface(
                    color = Color(0xFF1A2226),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(20.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            val captionText = activeDraft?.caption.orEmpty()
                            if (captionText.isEmpty()) {
                                Text(
                                    text = if (allowPrivateView && isPrivateView) "Private view enabled..." else "Add a caption...",
                                    color = if (allowPrivateView && isPrivateView) Color(0xFF25D366).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            BasicTextField(
                                value = captionText,
                                onValueChange = { next ->
                                    updateActiveDraft { it.copy(caption = next.take(1500)) }
                                },
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 16.sp
                                ),
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("media_editor_caption_input")
                            )
                        }
                        if (allowPrivateView) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (!isPrivateView) {
                                            isPrivateView = true
                                            showPrivateViewSheet = true
                                        } else {
                                            isPrivateView = false
                                        }
                                    }
                                    .testTag("media_editor_private_view_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                PrivateViewCircleBadge(
                                    active = isPrivateView,
                                    size = 28.dp,
                                    activeColor = Color(0xFF25D366),
                                    inactiveColor = Color.White.copy(alpha = 0.82f)
                                )
                            }
                        }
                    }
                }

                // Bottom Recipient Chip + Circular Send Button (matches WhatsApp preview layout)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = Color(0xFF1A2226),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (drafts.size > 1) "$recipientLabel • ${activeIndex + 1}/${drafts.size}" else recipientLabel,
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }

                    Surface(
                        color = Color(0xFF25D366),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isExporting && drafts.isNotEmpty()) {
                                isExporting = true
                                scope.launch {
                                    val outputs = withContext(Dispatchers.IO) {
                                        drafts.mapNotNull { d ->
                                            val src = bitmapCache[d.id] ?: decodeUriToEditorBitmap(context, d.uri)
                                            src?.let {
                                                val rendered = renderFinalEditedBitmap(it, d)
                                                val b64 = bitmapToOptimizedJpegBase64(rendered)
                                                EditedMediaOutput(
                                                    base64Jpeg = b64,
                                                    caption = d.caption.trim(),
                                                    isPrivateView = allowPrivateView && isPrivateView
                                                )
                                            }
                                        }
                                    }
                                    isExporting = false
                                    if (outputs.isNotEmpty()) {
                                        onSend(outputs)
                                    }
                                }
                            }
                            .testTag("media_editor_send_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isExporting) {
                                CircularProgressIndicator(
                                    color = Color.Black,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send photos",
                                    tint = Color.Black
                                )
                            }
                        }
                    }
                }
            }
        }

        // Private View ("P") explanation bottom sheet
        if (showPrivateViewSheet) {
            PrivateViewInfoSheetOverlay(
                safeBottomDp = rememberSafeNavigationBarBottomDp(),
                onDismiss = { showPrivateViewSheet = false },
                onConfirm = { showPrivateViewSheet = false }
            )
        }
    }

    // Add / Edit Text Overlay Dialog
    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = {
                showTextDialog = false
                if (activeTool == EditorTool.TEXT) activeTool = EditorTool.NONE
            },
            containerColor = Color(0xFF1F272B),
            title = { Text(if (editingTextId == null) "Add text" else "Edit text", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = textDraft,
                        onValueChange = { textDraft = it.take(120) },
                        placeholder = { Text("Type text...", color = Color.White.copy(alpha = 0.5f)) },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EDITOR_PALETTE.forEach { swatch ->
                            ColorSwatchDot(
                                color = swatch,
                                selected = activeColor == swatch,
                                onClick = { activeColor = swatch }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TextButton(onClick = { textBgEnabled = !textBgEnabled }) {
                            Text(if (textBgEnabled) "Background: ON" else "Background: OFF", color = Color(0xFF25D366))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = textDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            val existingId = editingTextId
                            if (existingId != null) {
                                updateActiveDraft { d ->
                                    d.copy(
                                        textOverlays = d.textOverlays.map {
                                            if (it.id == existingId) it.copy(
                                                text = trimmed,
                                                colorArgb = activeColor.toArgb(),
                                                hasBackground = textBgEnabled,
                                                scale = textScale
                                            ) else it
                                        }
                                    )
                                }
                                selectedTextOverlayId = existingId
                            } else {
                                val newOv = EditorTextOverlay(
                                    text = trimmed,
                                    colorArgb = activeColor.toArgb(),
                                    hasBackground = textBgEnabled,
                                    scale = textScale
                                )
                                updateActiveDraft { d -> d.copy(textOverlays = d.textOverlays + newOv) }
                                selectedTextOverlayId = newOv.id
                            }
                        }
                        showTextDialog = false
                        activeTool = EditorTool.NONE
                    }
                ) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showTextDialog = false
                    activeTool = EditorTool.NONE
                }) { Text("Cancel", color = Color.White.copy(alpha = 0.8f)) }
            }
        )
    }
}

@Composable
private fun CropOverlayHandles(
    cropLeft: Float,
    cropTop: Float,
    cropRight: Float,
    cropBottom: Float,
    widthPx: Float,
    heightPx: Float,
    onUpdate: (Float, Float, Float, Float) -> Unit
) {
    val latestLeft by rememberUpdatedState(cropLeft)
    val latestTop by rememberUpdatedState(cropTop)
    val latestRight by rememberUpdatedState(cropRight)
    val latestBottom by rememberUpdatedState(cropBottom)
    val latestOnUpdate by rememberUpdatedState(onUpdate)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val l = cropLeft * size.width
        val t = cropTop * size.height
        val r = cropRight * size.width
        val b = cropBottom * size.height
        val dim = Color.Black.copy(alpha = 0.62f)
        // Dim outer regions
        drawRect(dim, Offset.Zero, Size(size.width, t))
        drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
        drawRect(dim, Offset(0f, t), Size(l, b - t))
        drawRect(dim, Offset(r, t), Size(size.width - r, b - t))

        // Thin white crop frame border & rule-of-thirds grid (matching WhatsApp)
        drawRect(Color.White.copy(alpha = 0.90f), Offset(l, t), Size(r - l, b - t), style = Stroke(width = 2.5f))
        val cw = (r - l) / 3f
        val ch = (b - t) / 3f
        for (i in 1..2) {
            drawLine(Color.White.copy(alpha = 0.55f), Offset(l + cw * i, t), Offset(l + cw * i, b), strokeWidth = 1.8f)
            drawLine(Color.White.copy(alpha = 0.55f), Offset(l, t + ch * i), Offset(r, t + ch * i), strokeWidth = 1.8f)
        }

        // White corner L-brackets + white edge midpoint bar handles (exact WhatsApp style)
        val br = min(26.dp.toPx(), min(r - l, b - t) * 0.35f)
        val midLen = min(28.dp.toPx(), min(r - l, b - t) * 0.32f)
        val strokeW = 3.5.dp.toPx()
        val handleColor = Color.White

        // Top-left L
        drawLine(handleColor, Offset(l, t), Offset(l + br, t), strokeW, cap = StrokeCap.Square)
        drawLine(handleColor, Offset(l, t), Offset(l, t + br), strokeW, cap = StrokeCap.Square)
        // Top-right L
        drawLine(handleColor, Offset(r, t), Offset(r - br, t), strokeW, cap = StrokeCap.Square)
        drawLine(handleColor, Offset(r, t), Offset(r, t + br), strokeW, cap = StrokeCap.Square)
        // Bottom-left L
        drawLine(handleColor, Offset(l, b), Offset(l + br, b), strokeW, cap = StrokeCap.Square)
        drawLine(handleColor, Offset(l, b), Offset(l, b - br), strokeW, cap = StrokeCap.Square)
        // Bottom-right L
        drawLine(handleColor, Offset(r, b), Offset(r - br, b), strokeW, cap = StrokeCap.Square)
        drawLine(handleColor, Offset(r, b), Offset(r, b - br), strokeW, cap = StrokeCap.Square)

        // Midpoint edge bars (top, bottom, left, right)
        val midX = (l + r) * 0.5f
        val midY = (t + b) * 0.5f
        drawLine(handleColor, Offset(midX - midLen * 0.5f, t), Offset(midX + midLen * 0.5f, t), strokeW, cap = StrokeCap.Square)
        drawLine(handleColor, Offset(midX - midLen * 0.5f, b), Offset(midX + midLen * 0.5f, b), strokeW, cap = StrokeCap.Square)
        drawLine(handleColor, Offset(l, midY - midLen * 0.5f), Offset(l, midY + midLen * 0.5f), strokeW, cap = StrokeCap.Square)
        drawLine(handleColor, Offset(r, midY - midLen * 0.5f), Offset(r, midY + midLen * 0.5f), strokeW, cap = StrokeCap.Square)
    }

    // Touch handler keyed ONLY on container dimensions so dragging NEVER cancels mid-gesture
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(widthPx, heightPx) {
                var dragMode = "none"
                val hitSlopPx = 38.dp.toPx()
                detectDragGestures(
                    onDragStart = { p ->
                        val l = latestLeft * widthPx
                        val t = latestTop * heightPx
                        val r = latestRight * widthPx
                        val b = latestBottom * heightPx
                        val nearL = kotlin.math.abs(p.x - l) <= hitSlopPx
                        val nearR = kotlin.math.abs(p.x - r) <= hitSlopPx
                        val nearT = kotlin.math.abs(p.y - t) <= hitSlopPx
                        val nearB = kotlin.math.abs(p.y - b) <= hitSlopPx
                        dragMode = when {
                            nearL && nearT -> "lt"
                            nearR && nearT -> "rt"
                            nearL && nearB -> "lb"
                            nearR && nearB -> "rb"
                            nearL && p.y in (t - hitSlopPx)..(b + hitSlopPx) -> "l"
                            nearR && p.y in (t - hitSlopPx)..(b + hitSlopPx) -> "r"
                            nearT && p.x in (l - hitSlopPx)..(r + hitSlopPx) -> "t"
                            nearB && p.x in (l - hitSlopPx)..(r + hitSlopPx) -> "b"
                            p.x in l..r && p.y in t..b -> "move"
                            else -> "none"
                        }
                    },
                    onDrag = { change, drag ->
                        if (dragMode == "none") return@detectDragGestures
                        change.consume()
                        val dx = drag.x / widthPx.coerceAtLeast(1f)
                        val dy = drag.y / heightPx.coerceAtLeast(1f)
                        val minSpan = 0.14f
                        val l = latestLeft
                        val t = latestTop
                        val r = latestRight
                        val b = latestBottom
                        when (dragMode) {
                            "lt" -> latestOnUpdate(
                                (l + dx).coerceIn(0f, r - minSpan),
                                (t + dy).coerceIn(0f, b - minSpan),
                                r, b
                            )
                            "rt" -> latestOnUpdate(
                                l,
                                (t + dy).coerceIn(0f, b - minSpan),
                                (r + dx).coerceIn(l + minSpan, 1f),
                                b
                            )
                            "lb" -> latestOnUpdate(
                                (l + dx).coerceIn(0f, r - minSpan),
                                t,
                                r,
                                (b + dy).coerceIn(t + minSpan, 1f)
                            )
                            "rb" -> latestOnUpdate(
                                l, t,
                                (r + dx).coerceIn(l + minSpan, 1f),
                                (b + dy).coerceIn(t + minSpan, 1f)
                            )
                            "l" -> latestOnUpdate((l + dx).coerceIn(0f, r - minSpan), t, r, b)
                            "r" -> latestOnUpdate(l, t, (r + dx).coerceIn(l + minSpan, 1f), b)
                            "t" -> latestOnUpdate(l, (t + dy).coerceIn(0f, b - minSpan), r, b)
                            "b" -> latestOnUpdate(l, t, r, (b + dy).coerceIn(t + minSpan, 1f))
                            "move" -> {
                                val w = r - l
                                val h = b - t
                                val nl = (l + dx).coerceIn(0f, 1f - w)
                                val nt = (t + dy).coerceIn(0f, 1f - h)
                                latestOnUpdate(nl, nt, nl + w, nt + h)
                            }
                        }
                    },
                    onDragEnd = { dragMode = "none" },
                    onDragCancel = { dragMode = "none" }
                )
            }
    )
}

@Composable
private fun EditorCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) Color(0xFF25D366) else Color.Black.copy(alpha = 0.56f),
        shape = CircleShape,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Color.Black else Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun EditorChipButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        color = if (highlight) Color(0xFF25D366) else Color(0xFF1F272B),
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlight) Color.Black else Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                color = if (highlight) Color.Black else Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ColorSwatchDot(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 3.dp else 1.5.dp,
                color = if (selected) Color(0xFF25D366) else Color.White.copy(alpha = 0.5f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    )
}
