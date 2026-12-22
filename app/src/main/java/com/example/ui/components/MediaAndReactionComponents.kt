package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddReaction
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.repeatCount
import com.example.data.model.AppTimestamp
import com.example.media.MediaUtils
import kotlinx.coroutines.delay
import java.io.File
import java.text.BreakIterator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val DefaultQuickReactionEmojis = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")
private val ExtraQuickPickerEmojis = listOf("🔥", "👏", "🎉", "💯", "😍", "🥳", "🤝", "✨", "🙌", "😎", "🥺", "💐")

data class FullScreenImagePayload(
    val title: String,
    val subtitle: String,
    val caption: String = "",
    val localFile: File? = null,
    val mediaValue: String? = null,
    val fileName: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val myUid: String = "",
    val canReact: Boolean = false,
    val isPrivateView: Boolean = false,
    val showPrivateInfoOnOpen: Boolean = false,
    val onPrivateViewClosed: (() -> Unit)? = null,
    val onReact: ((String) -> Unit)? = null,
    val onSaveToDevice: (() -> Unit)? = null,
    val onForward: (() -> Unit)? = null
)

/**
 * WhatsApp-style adaptive image container for both Channels and Chats.
 * Dynamically matches the image's natural aspect ratio (clamped between tall portrait and wide landscape)
 * so photos look full-width, crisp, and proportional inside the bubble with minimal uniform margin.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AdaptiveBubbleImage(
    localFile: File? = null,
    mediaValue: String? = null,
    contentDescription: String = "Shared photo",
    cornerRadius: Dp = 12.dp,
    minHeight: Dp = 140.dp,
    maxHeight: Dp = 360.dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    overlayFooter: (@Composable BoxScope.() -> Unit)? = null
) {
    val validLocalFile = remember(localFile?.absolutePath) {
        localFile?.takeIf { it.exists() && it.length() > 0L }
    }
    val isUrl = remember(mediaValue) {
        mediaValue != null && (mediaValue.startsWith("https://") || mediaValue.startsWith("http://"))
    }
    val decodedBitmap = remember(mediaValue, validLocalFile, isUrl) {
        if (validLocalFile == null && !isUrl && !mediaValue.isNullOrBlank()) {
            MediaUtils.decodeBase64ToImageBitmap(mediaValue)
        } else {
            null
        }
    }

    var aspectRatio by remember(validLocalFile?.absolutePath, mediaValue) {
        val initial = if (decodedBitmap != null && decodedBitmap.height > 0) {
            (decodedBitmap.width.toFloat() / decodedBitmap.height.toFloat()).coerceIn(0.62f, 1.85f)
        } else {
            1.15f
        }
        mutableFloatStateOf(initial)
    }

    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight, max = maxHeight)
            .aspectRatio(aspectRatio, matchHeightConstraintsFirst = false)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        when {
            validLocalFile != null -> {
                AsyncImage(
                    model = validLocalFile,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    onSuccess = { state ->
                        val size = state.painter.intrinsicSize
                        if (size.width > 0f && size.height > 0f) {
                            aspectRatio = (size.width / size.height).coerceIn(0.62f, 1.85f)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            isUrl && !mediaValue.isNullOrBlank() -> {
                AsyncImage(
                    model = mediaValue,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    onSuccess = { state ->
                        val size = state.painter.intrinsicSize
                        if (size.width > 0f && size.height > 0f) {
                            aspectRatio = (size.width / size.height).coerceIn(0.62f, 1.85f)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            decodedBitmap != null -> {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (overlayFooter != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.58f))
                        )
                    )
            )
            overlayFooter()
        }
    }
}

/**
 * WhatsApp-style horizontal emoji reaction bar with a "+" custom emoji button that opens the keyboard.
 */
@Composable
fun EmojiReactionBar(
    selectedEmoji: String?,
    onSelectEmoji: (String) -> Unit,
    onOpenCustomEmojiPicker: () -> Unit,
    emojis: List<String> = DefaultQuickReactionEmojis,
    darkSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    val containerColor = if (darkSurface) Color(0xFF1F272B) else MaterialTheme.colorScheme.surface
    val borderColor = if (darkSurface) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    val plusBg = if (darkSurface) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant
    val plusTint = if (darkSurface) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50),
        shadowElevation = 6.dp,
        modifier = modifier
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .testTag("emoji_reaction_bar")
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            emojis.forEach { emoji ->
                val active = selectedEmoji == emoji
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                            else Color.Transparent
                        )
                        .clickable { onSelectEmoji(emoji) }
                        .testTag("quick_reaction_$emoji")
                ) {
                    Text(
                        text = emoji,
                        fontSize = 24.sp
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(plusBg)
                    .clickable(onClick = onOpenCustomEmojiPicker)
                    .testTag("custom_emoji_add_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add custom emoji from keyboard",
                    tint = plusTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Dialog that opens the Android system keyboard so the user can enter ANY emoji as a reaction.
 */
@Composable
fun CustomEmojiInputDialog(
    onDismiss: () -> Unit,
    onEmojiSelected: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        delay(120L)
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    fun submitCurrent() {
        val grapheme = extractFirstGrapheme(input)
        if (grapheme != null) {
            keyboardController?.hide()
            onEmojiSelected(grapheme)
        }
    }

    AlertDialog(
        onDismissRequest = {
            keyboardController?.hide()
            onDismiss()
        },
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = {
            Text(
                text = "React with any emoji",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Tap the emoji key on your keyboard to pick any reaction.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { next ->
                        val grapheme = extractFirstGrapheme(next)
                        if (grapheme != null && isLikelyEmoji(grapheme)) {
                            keyboardController?.hide()
                            onEmojiSelected(grapheme)
                        } else {
                            input = next.take(12)
                        }
                    },
                    placeholder = { Text("Pick an emoji from keyboard...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitCurrent() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("custom_emoji_keyboard_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExtraQuickPickerEmojis.forEach { emoji ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    keyboardController?.hide()
                                    onEmojiSelected(emoji)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submitCurrent() },
                enabled = extractFirstGrapheme(input) != null,
                modifier = Modifier.testTag("custom_emoji_confirm_button")
            ) {
                Text("React")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    keyboardController?.hide()
                    onDismiss()
                }
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Global Activity-root controller for Full-Screen Image / GIF / Profile Photo viewer.
 * Rendering inside the host Activity root Box (instead of a Compose Dialog window)
 * guarantees 100% pure black edge-to-edge coverage behind permanent 3-button wire
 * navigation bars on ColorOS, Realme UI, OxygenOS, MIUI, FuntouchOS, OneUI, and Pixel.
 */
object FullScreenViewerController {
    data class Entry(
        val key: Any,
        val payload: FullScreenImagePayload,
        val onDismiss: () -> Unit
    )

    private val _current = androidx.compose.runtime.mutableStateOf<Entry?>(null)
    val current: Entry? get() = _current.value

    fun show(key: Any, payload: FullScreenImagePayload, onDismiss: () -> Unit) {
        _current.value = Entry(key = key, payload = payload, onDismiss = onDismiss)
    }

    fun updatePayload(key: Any, payload: FullScreenImagePayload, onDismiss: () -> Unit) {
        if (_current.value?.key == key) {
            _current.value = Entry(key = key, payload = payload, onDismiss = onDismiss)
        }
    }

    fun dismiss(key: Any? = null) {
        val cur = _current.value ?: return
        if (key == null || cur.key == key) {
            _current.value = null
        }
    }
}

/**
 * Call-site wrapper that mounts the full-screen viewer directly in [FullScreenViewerHost]
 * at the root of MainActivity so chat doodles never peek behind the 3-button nav bar.
 */
@Composable
fun FullScreenImageViewer(
    payload: FullScreenImagePayload,
    onDismiss: () -> Unit
) {
    val ownerKey = remember { Any() }
    val latestOnDismiss by androidx.compose.runtime.rememberUpdatedState(onDismiss)
    DisposableEffect(ownerKey) {
        FullScreenViewerController.show(ownerKey, payload) { latestOnDismiss() }
        onDispose {
            FullScreenViewerController.dismiss(ownerKey)
        }
    }
    LaunchedEffect(ownerKey, payload) {
        FullScreenViewerController.updatePayload(ownerKey, payload) { latestOnDismiss() }
    }
}

/**
 * Mounted once at the very top layer of MainActivity's edge-to-edge root Box.
 */
@Composable
fun FullScreenViewerHost() {
    val entry = FullScreenViewerController.current ?: return
    val payload = entry.payload
    val onDismiss = {
        val cb = entry.onDismiss
        FullScreenViewerController.dismiss(entry.key)
        cb()
    }
    FullScreenImageViewerContent(payload = payload, onDismiss = onDismiss)
}

/**
 * WhatsApp-style Full-Screen Image Viewer with pure black edge-to-edge background, pinch-to-zoom,
 * top bar (title, timestamp, download/forward), bounded scrollable caption + Read more, and live reaction pill.
 */
@Composable
private fun FullScreenImageViewerContent(
    payload: FullScreenImagePayload,
    onDismiss: () -> Unit
) {
    var showChrome by remember(payload.mediaValue, payload.localFile?.absolutePath) { mutableStateOf(true) }
    var scale by remember(payload.mediaValue, payload.localFile?.absolutePath) { mutableFloatStateOf(1f) }
    var offset by remember(payload.mediaValue, payload.localFile?.absolutePath) { mutableStateOf(Offset.Zero) }
    var showReactionBar by remember(payload.mediaValue, payload.localFile?.absolutePath) { mutableStateOf(false) }
    var showCustomEmojiDialog by remember(payload.mediaValue, payload.localFile?.absolutePath) { mutableStateOf(false) }
    var showPrivateInfoSheet by remember(payload.mediaValue, payload.localFile?.absolutePath, payload.showPrivateInfoOnOpen) {
        mutableStateOf(payload.isPrivateView && payload.showPrivateInfoOnOpen)
    }

    val viewerCtx = androidx.compose.ui.platform.LocalContext.current
    val validLocalFile = remember(payload.localFile?.absolutePath) {
        payload.localFile?.takeIf { it.exists() && it.length() > 0L }
    }
    val rawMedia = payload.mediaValue?.trim().orEmpty()
    val isUriOrUrl = remember(rawMedia) {
        rawMedia.startsWith("https://", ignoreCase = true) ||
            rawMedia.startsWith("http://", ignoreCase = true) ||
            rawMedia.startsWith("content://", ignoreCase = true) ||
            rawMedia.startsWith("file://", ignoreCase = true)
    }
    val decodedBitmap = remember(rawMedia, validLocalFile, isUriOrUrl) {
        if (validLocalFile == null && !isUriOrUrl && rawMedia.isNotBlank()) {
            MediaUtils.decodeBase64ToImageBitmap(rawMedia)
        } else {
            null
        }
    }
    var imageLoadFailed by remember(rawMedia, validLocalFile) { mutableStateOf(false) }
    var imageLoading by remember(rawMedia, validLocalFile) {
        mutableStateOf(validLocalFile != null || isUriOrUrl)
    }

    BackHandler(enabled = true) {
        when {
            showPrivateInfoSheet -> showPrivateInfoSheet = false
            showCustomEmojiDialog -> showCustomEmojiDialog = false
            else -> onDismiss()
        }
    }

    val view = LocalView.current
    val latestOnPrivateClosed by androidx.compose.runtime.rememberUpdatedState(payload.onPrivateViewClosed)
    val privateClosedFired = remember(payload.mediaValue, payload.localFile?.absolutePath, payload.isPrivateView) {
        java.util.concurrent.atomic.AtomicBoolean(false)
    }
    DisposableEffect(view, payload.isPrivateView) {
        val activityWindow = view.context.findActivityWindow()
        val actController = activityWindow?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val prevLightStatus = actController?.isAppearanceLightStatusBars
        val prevLightNav = actController?.isAppearanceLightNavigationBars
        val hadSecureFlag = activityWindow?.let {
            (it.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0
        } ?: false
        @Suppress("DEPRECATION")
        val prevStatusColor = activityWindow?.statusBarColor
        @Suppress("DEPRECATION")
        val prevNavColor = activityWindow?.navigationBarColor

        activityWindow?.let { w ->
            if (payload.isPrivateView) {
                w.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
            WindowCompat.setDecorFitsSystemWindows(w, false)
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            @Suppress("DEPRECATION")
            w.clearFlags(
                android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                    android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
            )
            // Pure black bars guarantee zero chat bleed on old/short Android 7–10 / MIUI / ColorOS ROMs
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
            if (payload.isPrivateView && privateClosedFired.compareAndSet(false, true)) {
                latestOnPrivateClosed?.invoke()
            }
            activityWindow?.let { w ->
                if (payload.isPrivateView && !hadSecureFlag) {
                    w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                }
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

    val safeTopDp = rememberSafeStatusBarTopDp()
    val safeBottomDp = rememberSafeNavigationBarBottomDp()

    // Pure black Box covering 100% of the Activity root window (all the way behind the 3-button wire nav bar)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("fullscreen_image_viewer")
        ) {
            val maxCaptionExpandedHeight = (maxHeight * 0.36f).coerceIn(140.dp, 320.dp)
            // Zoomable & pannable photo canvas spanning cleanly edge-to-edge on pure black
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (showReactionBar) {
                                    showReactionBar = false
                                } else {
                                    showChrome = !showChrome
                                }
                            },
                            onDoubleTap = {
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4.5f)
                            scale = newScale
                            if (newScale > 1f) {
                                val maxX = (size.width * (newScale - 1f)) / 2f
                                val maxY = (size.height * (newScale - 1f)) / 2f
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            } else {
                                offset = Offset.Zero
                            }
                        }
                    }
            ) {
                val imgModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
                val gifLoader = remember(viewerCtx) { UChatGifImageLoader.get(viewerCtx) }
                when {
                    validLocalFile != null -> {
                        val isLikelyAnimated = remember(validLocalFile.absolutePath, payload.fileName) {
                            val name = (payload.fileName ?: validLocalFile.name).lowercase(Locale.US)
                            name.endsWith(".gif") || name.endsWith(".webp") || name.contains("gif")
                        }
                        val req = remember(viewerCtx, validLocalFile.absolutePath, isLikelyAnimated) {
                            ImageRequest.Builder(viewerCtx)
                                .data(validLocalFile)
                                .repeatCount(-1)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .apply {
                                    if (!isLikelyAnimated) allowHardware(false)
                                }
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = req,
                            imageLoader = gifLoader,
                            contentDescription = payload.caption.ifBlank { "Full screen photo" },
                            contentScale = ContentScale.Fit,
                            onLoading = { imageLoading = true; imageLoadFailed = false },
                            onSuccess = { imageLoading = false; imageLoadFailed = false },
                            onError = { imageLoading = false; imageLoadFailed = true },
                            modifier = imgModifier
                        )
                    }
                    isUriOrUrl -> {
                        val isLikelyAnimated = remember(rawMedia, payload.fileName) {
                            val lowerUrl = rawMedia.lowercase(Locale.US)
                            val lowerName = payload.fileName?.lowercase(Locale.US).orEmpty()
                            lowerUrl.contains(".gif") ||
                                lowerUrl.contains(".webp") ||
                                lowerUrl.contains("klipy") ||
                                lowerName.endsWith(".gif") ||
                                lowerName.endsWith(".webp")
                        }
                        val req = remember(viewerCtx, rawMedia, isLikelyAnimated) {
                            ImageRequest.Builder(viewerCtx)
                                .data(rawMedia)
                                .repeatCount(-1)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .apply {
                                    if (!isLikelyAnimated) allowHardware(false)
                                }
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = req,
                            imageLoader = gifLoader,
                            contentDescription = payload.caption.ifBlank { "Full screen media" },
                            contentScale = ContentScale.Fit,
                            onLoading = { imageLoading = true; imageLoadFailed = false },
                            onSuccess = { imageLoading = false; imageLoadFailed = false },
                            onError = { imageLoading = false; imageLoadFailed = true },
                            modifier = imgModifier
                        )
                    }
                    decodedBitmap != null -> {
                        Image(
                            bitmap = decodedBitmap,
                            contentDescription = payload.caption.ifBlank { "Full screen photo" },
                            contentScale = ContentScale.Fit,
                            modifier = imgModifier
                        )
                    }
                    else -> {
                        Text(
                            text = "Unable to display image",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }

                if (imageLoading && !imageLoadFailed) {
                    androidx.compose.material3.CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(32.dp)
                    )
                } else if (imageLoadFailed && decodedBitmap == null) {
                    Text(
                        text = "Could not load image",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }

            // Top Chrome Bar (clean dark gradient over edge-to-edge black background)
            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(safeTopDp)
                            .background(Color.Black)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.50f), Color.Transparent)
                                )
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("fullscreen_viewer_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close full screen image",
                                tint = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            Text(
                                text = payload.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (payload.subtitle.isNotBlank()) {
                                Text(
                                    text = payload.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (payload.isPrivateView) {
                            Surface(
                                color = Color(0xFF25D366).copy(alpha = 0.22f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { showPrivateInfoSheet = true }
                                    .testTag("fullscreen_viewer_private_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PrivateViewCircleBadge(
                                        active = true,
                                        size = 18.dp,
                                        activeColor = Color(0xFF25D366)
                                    )
                                    Text(
                                        text = "Private",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF86EFAC),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        } else {
                            if (payload.onSaveToDevice != null) {
                                IconButton(
                                    onClick = { payload.onSaveToDevice.invoke() },
                                    modifier = Modifier.testTag("fullscreen_viewer_save_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = "Save image to device",
                                        tint = Color.White
                                    )
                                }
                            }
                            if (payload.onForward != null) {
                                IconButton(
                                    onClick = {
                                        onDismiss()
                                        payload.onForward.invoke()
                                    },
                                    modifier = Modifier.testTag("fullscreen_viewer_forward_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Forward,
                                        contentDescription = "Forward image",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                        }
                    }
                }
            }

            // Bottom Caption & Reaction Overlay (bounded scrollable area with Read more so caption never covers the photo)
            AnimatedVisibility(
                visible = showChrome && (payload.caption.isNotBlank() || (!payload.isPrivateView && payload.canReact && payload.onReact != null)),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                var captionExpanded by remember(payload.caption) { mutableStateOf(false) }
                var captionHasOverflow by remember(payload.caption) { mutableStateOf(false) }
                val captionScrollState = rememberScrollState()
                val viewerAnnotatedCaption = remember(payload.caption) {
                    parseRichMessageAnnotatedString(payload.caption)
                }
                val canToggleCaption = captionHasOverflow ||
                    viewerAnnotatedCaption.text.length > 140 ||
                    viewerAnnotatedCaption.text.count { it == '\n' } >= 3

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.76f),
                                    Color.Black.copy(alpha = 0.88f)
                                )
                            )
                        )
                        .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = safeBottomDp + 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (payload.caption.isNotBlank()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (captionExpanded) {
                                            Modifier
                                                .heightIn(max = maxCaptionExpandedHeight)
                                                .verticalScroll(captionScrollState)
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                Text(
                                    text = viewerAnnotatedCaption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    textAlign = TextAlign.Start,
                                    maxLines = if (captionExpanded) Int.MAX_VALUE else 3,
                                    overflow = TextOverflow.Ellipsis,
                                    onTextLayout = { res ->
                                        if (!captionExpanded && res.hasVisualOverflow) {
                                            captionHasOverflow = true
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pointerInput(viewerAnnotatedCaption) {
                                            detectTapGestures(
                                                onTap = {
                                                    // Keep chrome visible when tapping caption
                                                }
                                            )
                                        }
                                )
                            }
                            if (canToggleCaption) {
                                Text(
                                    text = if (captionExpanded) "Show less" else "Read more",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF4ADE80),
                                    modifier = Modifier
                                        .align(Alignment.Start)
                                        .padding(top = 6.dp)
                                        .clickable { captionExpanded = !captionExpanded }
                                        .testTag("fullscreen_viewer_read_more_btn")
                                )
                            }
                        }
                    }

                    if (showReactionBar && payload.canReact && payload.onReact != null) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            EmojiReactionBar(
                                selectedEmoji = payload.reactions[payload.myUid],
                                onSelectEmoji = { emoji ->
                                    payload.onReact.invoke(emoji)
                                    showReactionBar = false
                                },
                                onOpenCustomEmojiPicker = {
                                    showReactionBar = false
                                    showCustomEmojiDialog = true
                                },
                                darkSurface = true
                            )
                        }
                    }

                    if (payload.canReact && payload.onReact != null) {
                        val counts = remember(payload.reactions) {
                            payload.reactions.values
                                .groupingBy { it }
                                .eachCount()
                                .entries
                                .sortedByDescending { it.value }
                        }
                        val totalCount = payload.reactions.size
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (counts.isNotEmpty()) {
                                Surface(
                                    color = Color(0xFF1F272B),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .clickable { showReactionBar = !showReactionBar }
                                        .testTag("fullscreen_viewer_reactions_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        counts.take(4).forEach { (emoji, _) ->
                                            Text(text = emoji, fontSize = 17.sp)
                                        }
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            text = formatCompactCount(totalCount),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = Color(0xFF1F272B),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { showReactionBar = !showReactionBar }
                                    .testTag("fullscreen_viewer_add_reaction_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.AddReaction,
                                        contentDescription = "React to photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomEmojiDialog && payload.onReact != null) {
        CustomEmojiInputDialog(
            onDismiss = { showCustomEmojiDialog = false },
            onEmojiSelected = { emoji ->
                payload.onReact.invoke(emoji)
                showCustomEmojiDialog = false
            }
        )
    }

    if (showPrivateInfoSheet && payload.isPrivateView) {
        PrivateViewInfoSheetOverlay(
            safeBottomDp = safeBottomDp,
            onDismiss = { showPrivateInfoSheet = false },
            onConfirm = { showPrivateInfoSheet = false }
        )
    }
}

fun formatTime12Hour(timestamp: AppTimestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date).lowercase(Locale.getDefault())
}

fun formatFullViewerTimestamp(timestamp: AppTimestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("d MMMM, h:mm a", Locale.getDefault()).format(date)
}

fun formatCompactCount(count: Int): String = when {
    count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000f).replace(".0M", "M")
    count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000f).replace(".0K", "K")
    else -> count.toString()
}

fun extractFirstGrapheme(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(trimmed)
    val start = iterator.first()
    val end = iterator.next()
    if (start == BreakIterator.DONE || end == BreakIterator.DONE || end <= start) return null
    return trimmed.substring(start, end).takeIf { it.isNotBlank() }
}

private fun isLikelyEmoji(grapheme: String): Boolean {
    if (grapheme.isEmpty()) return false
    val cp = grapheme.codePointAt(0)
    val type = Character.getType(cp)
    return cp > 0x2000 && (
        type == Character.OTHER_SYMBOL.toInt() ||
            type == Character.MODIFIER_SYMBOL.toInt() ||
            cp in 0x1F000..0x1FAFF ||
            cp in 0x2600..0x27BF ||
            grapheme.length >= 2
        )
}

private tailrec fun Context.findActivityWindow(): android.view.Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findActivityWindow()
    else -> null
}
