package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import coil.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.GifBox
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.klipy.KlipyClient
import com.example.data.klipy.KlipyMediaKind
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.util.UChatSoundEffects
import com.example.media.AttachmentPolicy
import com.example.media.MediaUtils
import com.example.media.StorageAccessManager
import com.example.media.VideoMediaHelper
import com.example.media.VoicePlaybackManager
import com.example.media.VoicePlaybackState
import com.example.media.VoiceRecorderController
import com.example.ui.components.AdaptiveBubbleImage
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.blockBackgroundTouches
import com.example.ui.components.liquidGlassSource
import com.example.ui.components.rememberLiquidGlassState
import com.example.ui.components.AnimatedEmojiGlyph
import com.example.ui.components.AudioWaveformBars
import com.example.ui.components.ChatDoodleBackground
import com.example.ui.components.ChatThemeCustomizationDialog
import com.example.ui.components.ChatSticker
import com.example.ui.components.CustomEmojiInputDialog
import com.example.ui.components.EmojiReactionBar
import com.example.ui.components.FullScreenImagePayload
import com.example.ui.components.FullScreenImageViewer
import com.example.ui.components.FullScreenVideoPayload
import com.example.ui.components.FullScreenVideoPlayerController
import com.example.ui.components.KlipyAnimatedImage
import com.example.ui.components.LocalChatPreferences
import com.example.ui.components.MediaEditorOverlay
import com.example.ui.components.VideoMessageBubble
import com.example.ui.components.MessageStatusTicks
import com.example.ui.components.ProfilePhotoPopupDialog
import com.example.ui.components.RichTextFormattingToolbar
import com.example.ui.components.RichTextVisualTransformation
import com.example.ui.components.StatusBarBlurOverlay
import com.example.ui.components.StickerArtwork
import com.example.ui.components.StickerKeyboardTray
import com.example.ui.components.TransparentRichTextVisualTransformation
import com.example.ui.components.UChatAnimatedEmojiPacks
import com.example.ui.components.UChatStickerPack
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.components.cleanupEmptyRichTagsOnDelete
import com.example.ui.components.extractFirstUrl
import com.example.ui.components.formatDateSeparator
import com.example.ui.components.formatDurationSec
import com.example.ui.components.formatFullViewerTimestamp
import com.example.ui.components.formatTime12Hour
import com.example.ui.components.ExpandableLinkableText
import com.example.ui.components.UChatBrowserController
import com.example.ui.components.parseRichMessageAnnotatedString
import com.example.ui.components.ConfigureEdgeToEdgeDialogWindow
import com.example.ui.components.safeNavAndImePadding
import com.example.ui.components.safeNavigationBarsPadding
import com.example.ui.components.safeStatusBarsPadding
import com.example.ui.components.stripRichFormatting
import com.example.ui.theme.UChatUiPreferences
import com.example.ui.components.formatTimeOnly
import com.example.ui.theme.LocalUChatColors
import com.example.util.ChatExportMetadata
import com.example.util.ChatPdfExporter
import com.example.viewmodel.UChatViewModel
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatDetailScreen(
    conversation: Conversation,
    viewModel: UChatViewModel,
    showBackButton: Boolean = true,
    onBack: () -> Unit
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myUid = viewModel.currentUserId

    val messagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val totalMessageCount by viewModel.activeConversationTotalMessages.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val profilesState by viewModel.discoverableProfilesState.collectAsStateWithLifecycle()
    val presenceByUid by viewModel.presenceByUidState.collectAsStateWithLifecycle()
    val presenceNowMs by viewModel.presenceClockMs.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val contacts by viewModel.contactsState.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val disappearingTimers by viewModel.disappearingTimersState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val chatPrefs by viewModel.chatPrefsState.collectAsStateWithLifecycle()
    val isChatMuted = chatPrefs[conversation.id]?.muted == true
    val deletedForMeIds by viewModel.deletedForMeIds.collectAsStateWithLifecycle()

    val myProfile = (myProfileState as? UiState.Success)?.data
    val allProfiles = (profilesState as? UiState.Success)?.data ?: emptyList()
    val profileByUid = remember(allProfiles, presenceByUid, myProfile) {
        buildMap {
            allProfiles.forEach { put(it.userId, it) }
            putAll(presenceByUid)
            if (myProfile != null && myProfile.userId.isNotBlank()) {
                put(myProfile.userId, myProfile)
            }
        }
    }
    val isSelfChat = conversation.isSelfChat(myUid)
    val isServiceChat = conversation.isServiceNotificationChat(myUid)
    val peerUid = conversation.peerUid(myUid)
    val peerProfile = remember(profileByUid, peerUid) {
        peerUid?.let { profileByUid[it] }
    }
    val peerHasVerifiedBadge = !isSelfChat && conversation.kind == "direct" &&
        (isServiceChat || peerProfile?.hasVerifiedBadge() == true)
    val isAffiliatePeer = !isSelfChat && !isServiceChat && conversation.kind == "direct" &&
        (peerProfile?.isAffiliate == true || peerProfile?.isAdminAccount() == true)
    val hidePeerPresenceAndCalls = isServiceChat || isAffiliatePeer
    val isPeerBlockedByMe = !isSelfChat && conversation.kind == "direct" && !peerUid.isNullOrBlank() &&
        blockedUsers.any { it.blockedUid == peerUid }
    val activeDisappearingSec = disappearingTimers[conversation.id] ?: viewModel.getDisappearingTimerSeconds(conversation.id)
    val showE2eeTopBanner = !isSelfChat && !isServiceChat && conversation.kind == "direct"
    val peerBlocksReplies = !isSelfChat && conversation.kind == "direct" &&
        (isServiceChat || peerProfile?.blocksRepliesFromOthers() == true || conversation.isReadOnlyProtectedPeer(myUid, profileByUid))
    val disallowEmojiReactions = isServiceChat || peerBlocksReplies
    val requiresPrivilegedSendConfirm = myProfile?.hasPrivilegedMessagingPerks() == true
    val canFormatRichText = requiresPrivilegedSendConfirm && !peerBlocksReplies && !isPeerBlockedByMe
    val liveChatTitle = conversation.displayTitle(myUid, profileByUid)
    val livePeerHandle = conversation.peerUsername(myUid, profileByUid)
    val allConversations = (conversationsState as? UiState.Success)?.data ?: emptyList()

    val voiceRecorder = remember(context) { VoiceRecorderController(context, scope) }
    val voicePlayer = remember(context) { VoicePlaybackManager(context, scope) }
    val recState by voiceRecorder.state.collectAsStateWithLifecycle()
    val playState by voicePlayer.state.collectAsStateWithLifecycle()

    DisposableEffect(conversation.id) {
        onDispose {
            voiceRecorder.release()
            voicePlayer.stop()
            viewModel.setTyping(conversation.id, false)
        }
    }

    var composerText by remember(conversation.id) { mutableStateOf(TextFieldValue("")) }
    var showChatFormattingBar by remember(conversation.id) { mutableStateOf(true) }
    var pendingPrivilegedSendDraft by remember(conversation.id) { mutableStateOf<TextFieldValue?>(null) }
    var replyTarget by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    var selectedMessage by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    var forwardMessage by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    val lastTrayTab by LocalChatPreferences.lastTrayTab.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        LocalChatPreferences.ensureTrayTabLoaded(context)
        UChatSoundEffects.preload(context)
    }

    var perChatTheme by remember(conversation.id) {
        mutableStateOf(LocalChatPreferences.loadChatTheme(context, conversation.id))
    }
    var showOverflowMenu by remember(conversation.id) { mutableStateOf(false) }
    var showChatThemeDialog by remember(conversation.id) { mutableStateOf(false) }
    var showClearChatConfirmDialog by remember(conversation.id) { mutableStateOf(false) }
    var showExportPdfDialog by remember(conversation.id) { mutableStateOf(false) }
    var isExportingPdf by remember(conversation.id) { mutableStateOf(false) }

    var showStickerTray by remember(conversation.id) { mutableStateOf(false) }
    var composerFocused by remember(conversation.id) { mutableStateOf(false) }
    var showAttachmentSheet by remember(conversation.id) { mutableStateOf(false) }
    var showContactPicker by remember(conversation.id) { mutableStateOf(false) }
    var showGroupInfoSheet by remember(conversation.id) { mutableStateOf(false) }
    var showProfilePopup by remember(conversation.id) { mutableStateOf(false) }
    var showSearchBar by remember(conversation.id) { mutableStateOf(false) }
    var searchQuery by remember(conversation.id) { mutableStateOf("") }
    var pendingSaveMessage by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    var fullScreenImageMessageId by remember(conversation.id) { mutableStateOf<String?>(null) }
    var customEmojiTargetMessageId by remember(conversation.id) { mutableStateOf<String?>(null) }
    var pendingEditorUris by remember(conversation.id) { mutableStateOf<List<Uri>>(emptyList()) }
    var pendingVideoPreviewUri by remember(conversation.id) { mutableStateOf<Uri?>(null) }
    var deleteDialogMessage by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    var undoDeleteTargetId by remember(conversation.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(undoDeleteTargetId) {
        if (undoDeleteTargetId != null) {
            delay(3000L)
            undoDeleteTargetId = null
        }
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val composerFocusRequester = remember { FocusRequester() }

    BackHandler(enabled = showStickerTray) {
        showStickerTray = false
    }

    // Typing indicator debounce (throttled to avoid per-keystroke Supabase PATCH + conversation reloads)
    var wasTypingSent by remember(conversation.id) { mutableStateOf(false) }
    var lastTypingSentMs by remember(conversation.id) { mutableStateOf(0L) }
    LaunchedEffect(composerText.text) {
        if (!peerBlocksReplies && composerText.text.isNotBlank()) {
            val now = System.currentTimeMillis()
            if (!wasTypingSent || (now - lastTypingSentMs) >= 2_000L) {
                wasTypingSent = true
                lastTypingSentMs = now
                viewModel.setTyping(conversation.id, true)
            }
            delay(2_500L)
            if (wasTypingSent) {
                wasTypingSent = false
                viewModel.setTyping(conversation.id, false)
            }
        } else if (wasTypingSent) {
            wasTypingSent = false
            viewModel.setTyping(conversation.id, false)
        }
    }

    // Mark messages delivered & read whenever snapshot updates (filtering out deleted & Delete-for-Me messages)
    val messagesList = remember(messagesState, deletedForMeIds) {
        ((messagesState as? UiState.Success)?.data ?: emptyList())
            .filter { !it.deleted && it.text != "This message was deleted" && it.id !in deletedForMeIds }
    }
    LaunchedEffect(messagesList.size, conversation.id) {
        if (messagesList.isNotEmpty()) {
            viewModel.markConversationRead(conversation.id, messagesList)
        }
    }

    // Launchers
    val createDocumentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { targetUri ->
        val msgToSave = pendingSaveMessage
        pendingSaveMessage = null
        if (targetUri != null && msgToSave != null) {
            scope.launch {
                val localPath = msgToSave.localMediaPath
                val src = localPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
                val savedOk = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes: ByteArray? = when {
                            src != null -> src.readBytes()
                            !msgToSave.mediaBase64.isNullOrBlank() &&
                                (msgToSave.mediaBase64.startsWith("https://") || msgToSave.mediaBase64.startsWith("http://")) ->
                                URL(msgToSave.mediaBase64).openStream().use { it.readBytes() }
                            !msgToSave.mediaBase64.isNullOrBlank() ->
                                android.util.Base64.decode(msgToSave.mediaBase64.substringAfter("base64,", msgToSave.mediaBase64), android.util.Base64.DEFAULT)
                            else -> null
                        }
                        if (bytes == null || bytes.isEmpty()) false
                        else context.contentResolver.openOutputStream(targetUri)?.use { out ->
                            out.write(bytes)
                        } != null
                    }.getOrDefault(false)
                }
                if (savedOk) {
                    viewModel.showStatus("Saved ${msgToSave.mediaName ?: src?.name ?: "file"} to device")
                } else {
                    viewModel.showStatus("Could not save file to selected location.")
                }
            }
        }
    }

    fun saveChatImageToDevice(msg: ChatMessage) {
        val localFile = msg.localMediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        val fileName = AttachmentPolicy.ensureFileExtension(
            msg.mediaName?.takeIf { it.isNotBlank() } ?: localFile?.name ?: "uchat_photo_${msg.id.take(6)}.jpg",
            "image/jpeg"
        )
        if (StorageAccessManager.grantedTreeUri.value != null) {
            scope.launch {
                val res = if (localFile != null) {
                    StorageAccessManager.exportLocalFileToGrantedFolder(context, localFile, fileName, "image/jpeg")
                } else {
                    val bytes = withContext(Dispatchers.IO) {
                        runCatching {
                            val mv = msg.mediaBase64 ?: return@runCatching null
                            if (mv.startsWith("https://") || mv.startsWith("http://")) {
                                URL(mv).openStream().use { it.readBytes() }
                            } else {
                                android.util.Base64.decode(mv.substringAfter("base64,", mv), android.util.Base64.DEFAULT)
                            }
                        }.getOrNull()
                    }
                    if (bytes == null || bytes.isEmpty()) {
                        Result.failure(IllegalStateException("Photo unavailable to save."))
                    } else {
                        val tmp = File(context.cacheDir, fileName)
                        withContext(Dispatchers.IO) { tmp.writeBytes(bytes) }
                        StorageAccessManager.exportLocalFileToGrantedFolder(context, tmp, fileName, "image/jpeg")
                            .also { runCatching { tmp.delete() } }
                    }
                }
                res.onSuccess { savedName -> viewModel.showStatus("Saved $savedName to device storage") }
                    .onFailure { err -> viewModel.showStatus(err.message ?: "Failed to save photo.") }
            }
        } else {
            pendingSaveMessage = msg
            createDocumentLauncher.launch(fileName)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingEditorUris = (pendingEditorUris + uris).distinct().take(5)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingVideoPreviewUri = uri
        }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            scope.launch {
                val tmpUri = withContext(Dispatchers.IO) {
                    runCatching {
                        val tmp = File(context.cacheDir, "uchat_cam_${System.currentTimeMillis()}.jpg")
                        tmp.outputStream().use { out ->
                            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 94, out)
                        }
                        Uri.fromFile(tmp)
                    }.getOrNull()
                }
                if (tmpUri != null) {
                    pendingEditorUris = listOf(tmpUri)
                } else {
                    val base64 = MediaUtils.bitmapToFullQualityBase64(bmp)
                    if (base64 != null) {
                        viewModel.sendMessage(conversation, messageType = "image", text = "", mediaBase64 = base64, replyTo = replyTarget)
                        UChatSoundEffects.playMessageSend(context)
                        replyTarget = null
                    }
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) cameraPreviewLauncher.launch(null)
        else viewModel.showStatus("Camera permission is required to capture photos.")
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (!voiceRecorder.startRecording()) {
                viewModel.showStatus("Could not access device microphone.")
            }
        } else {
            viewModel.showStatus("Microphone permission is required for voice messages.")
        }
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val quickName = MediaUtils.queryDisplayName(context, uri)
                val quickMime = AttachmentPolicy.resolveUriMimeType(context, uri, quickName)
                if (AttachmentPolicy.isVideoFormat(mimeType = quickMime, fileName = quickName)) {
                    val meta = VideoMediaHelper.inspectVideo(context, uri)
                    when {
                        meta == null -> viewModel.showStatus("Could not read selected video.")
                        meta.sizeBytes > AttachmentPolicy.MAX_VIDEO_BYTES ->
                            viewModel.showStatus("Video is too large (${VideoMediaHelper.formatCompactSizeMb(meta.sizeBytes)}). Maximum allowed is 100 MB.")
                        meta.durationMs > AttachmentPolicy.MAX_VIDEO_DURATION_MS ->
                            viewModel.showStatus("Video is too long (${VideoMediaHelper.formatVideoDuration(meta.durationSec.toLong())}). Maximum duration is 3 minutes.")
                        else -> {
                            val targetReply = replyTarget
                            replyTarget = null
                            viewModel.sendVideoMessage(conversation, uri, caption = "", replyTo = targetReply)
                            UChatSoundEffects.playMessageSend(context)
                        }
                    }
                    return@launch
                }
                val (rawName, bytes) = viewModel.readUriBytesForAttachment(uri)
                val resolvedMime = AttachmentPolicy.resolveUriMimeType(context, uri, rawName)
                if (bytes == null) {
                    viewModel.showStatus("File could not be sent. Documents & audio max size is 8 MB (use Video picker for up to 100 MB).")
                    return@launch
                }
                val finalName = AttachmentPolicy.ensureFileExtension(rawName, resolvedMime)
                val classified = AttachmentPolicy.classifyAllowedMessageType(resolvedMime, finalName, bytes)
                if (classified == null) {
                    viewModel.showStatus("Unsupported file format. Supported: Photos, Videos (max 100 MB / 3 min), PDF, DOC, PPT, ZIP, MP3, FLAC, WAV.")
                    return@launch
                }
                if (classified == "image") {
                    val base64 = MediaUtils.readFullQualityImageAsBase64(context, uri)
                    if (base64 != null) {
                        viewModel.sendMessage(
                            conversation = conversation,
                            messageType = "image",
                            text = "",
                            mediaBase64 = base64,
                            mediaName = finalName,
                            replyTo = replyTarget
                        )
                        UChatSoundEffects.playMessageSend(context)
                        replyTarget = null
                    } else {
                        viewModel.showStatus("Photo exceeds the 8 MB upload limit or could not be read.")
                    }
                } else {
                    val encoded = withContext(Dispatchers.Default) {
                        android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    }
                    viewModel.sendMessage(
                        conversation = conversation,
                        messageType = classified,
                        text = finalName,
                        mediaBase64 = encoded,
                        mediaName = finalName,
                        replyTo = replyTarget
                    )
                    UChatSoundEffects.playMessageSend(context)
                    replyTarget = null
                }
            }
        }
    }

    val audioFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val (rawName, bytes) = viewModel.readUriBytesForAttachment(uri)
                val resolvedMime = AttachmentPolicy.resolveUriMimeType(context, uri, rawName)
                if (AttachmentPolicy.isBlockedVideoType(mimeType = resolvedMime, fileName = rawName, headerBytes = bytes)) {
                    viewModel.showStatus(AttachmentPolicy.BLOCKED_VIDEO_MESSAGE)
                    return@launch
                }
                if (bytes == null) {
                    viewModel.showStatus("Audio file could not be sent. Video/MP4 files are blocked and max size is 8 MB.")
                    return@launch
                }
                val finalName = AttachmentPolicy.ensureFileExtension(rawName, resolvedMime)
                val classified = AttachmentPolicy.classifyAllowedMessageType(resolvedMime, finalName, bytes)
                if (classified != "audio") {
                    viewModel.showStatus("Unsupported audio format. Supported: MP3, FLAC, WAV, OGG, AAC.")
                    return@launch
                }
                val encoded = withContext(Dispatchers.Default) {
                    android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                }
                viewModel.sendMessage(
                    conversation = conversation,
                    messageType = "audio",
                    text = finalName,
                    mediaBase64 = encoded,
                    mediaName = finalName,
                    replyTo = replyTarget
                )
                UChatSoundEffects.playMessageSend(context)
                replyTarget = null
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun shareCurrentLocation() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                viewModel.sendMessage(
                    conversation = conversation,
                    messageType = "location",
                    text = "Shared location (${String.format("%.4f", loc.latitude)}, ${String.format("%.4f", loc.longitude)})",
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    replyTo = replyTarget
                )
                UChatSoundEffects.playMessageSend(context)
                replyTarget = null
            } else {
                viewModel.showStatus("Unable to read GPS coordinates right now. Ensure location services are enabled.")
            }
        }.addOnFailureListener {
            viewModel.showStatus("Location unavailable on this device.")
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) shareCurrentLocation()
        else viewModel.showStatus("Location permission denied.")
    }

    val listState = rememberLazyListState()
    val filteredMessages = remember(messagesList, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) messagesList
        else messagesList.filter { it.text.lowercase().contains(q) || (it.mediaName?.lowercase()?.contains(q) == true) }
    }

    var hasInitiallyPositioned by remember(conversation.id) { mutableStateOf(false) }
    var lastSeenBottomId by remember(conversation.id) { mutableStateOf<String?>(null) }

    val hasEarlierMessagesGlobal = searchQuery.isBlank() && totalMessageCount > messagesList.size
    val headerItemsCount = (if (showE2eeTopBanner) 1 else 0) +
        (if (activeDisappearingSec > 0L) 1 else 0) +
        (if (hasEarlierMessagesGlobal) 1 else 0)

    LaunchedEffect(conversation.id, filteredMessages.lastOrNull()?.id, headerItemsCount) {
        val newestId = filteredMessages.lastOrNull()?.id
        if (filteredMessages.isNotEmpty() && newestId != null) {
            val targetIndex = (filteredMessages.lastIndex + headerItemsCount).coerceAtLeast(0)
            if (!hasInitiallyPositioned) {
                listState.scrollToItem(targetIndex)
                hasInitiallyPositioned = true
                lastSeenBottomId = newestId
            } else if (newestId != lastSeenBottomId) {
                listState.animateScrollToItem(targetIndex)
                lastSeenBottomId = newestId
            }
        }
    }

    val densityLocal = LocalDensity.current
    val navBottomSafeDp = com.example.ui.components.rememberSafeNavigationBarBottomDp()
    var composerOverlayHeightDp by remember { mutableStateOf(66.dp) }
    val chatGlassState = com.example.ui.components.rememberLiquidGlassState()
    var overflowMenuAnchorTopDp by remember { mutableStateOf(96.dp) }
    val isDarkChatTheme = LocalUChatColors.current.isDarkTheme
    val effectiveWallpaperStyle = perChatTheme?.wallpaperId ?: settings.wallpaperStyle
    val effectiveWallpaperBrightness = perChatTheme?.brightness ?: 1.0f
    val activeWallpaperPreset = remember(effectiveWallpaperStyle) {
        com.example.ui.components.wallpaperPresetForId(effectiveWallpaperStyle)
    }
    val isLiveWallpaperActive = activeWallpaperPreset.isLive && perChatTheme?.customWallpaperPath.isNullOrBlank() && effectiveWallpaperStyle != "custom"
    val isDarkWallpaperSurface = remember(effectiveWallpaperStyle, effectiveWallpaperBrightness, isDarkChatTheme, perChatTheme?.customWallpaperPath) {
        val styleForCheck = if (!perChatTheme?.customWallpaperPath.isNullOrBlank()) "custom" else effectiveWallpaperStyle
        com.example.ui.components.isWallpaperVisuallyDark(
            wallpaperStyle = styleForCheck,
            appIsDark = isDarkChatTheme,
            brightness = effectiveWallpaperBrightness
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .blockBackgroundTouches()
    ) {
        // Real-time liquid glass backdrop source: wallpaper + top bar + live scrolling messages
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassSource(chatGlassState, recordEnabled = showOverflowMenu)
        ) {
        // Extended edge-to-edge doodle wallpaper spanning behind the entire chat, top bar tint, floating composer pill & bottom wire nav bar
        ChatDoodleBackground(
            wallpaperStyle = perChatTheme?.wallpaperId ?: settings.wallpaperStyle,
            customWallpaperPath = perChatTheme?.customWallpaperPath,
            brightness = perChatTheme?.brightness ?: 1.0f,
            modifier = Modifier.fillMaxSize()
        )
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Chat App Bar (slightly translucent so extended doodles subtly breathe through)
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (LocalUChatColors.current.isDarkTheme) 0.94f else 0.95f),
                shadowElevation = if (!LocalUChatColors.current.isDarkTheme) 2.dp else 0.dp
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showBackButton) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("chat_back_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to chats",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    keyboardController?.hide()
                                    if (conversation.kind == "group") {
                                        showGroupInfoSheet = true
                                    } else {
                                        showProfilePopup = true
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("chat_header_profile_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isOnline = !isSelfChat && !hidePeerPresenceAndCalls && conversation.kind == "direct" && peerProfile?.isCurrentlyOnline(presenceNowMs) == true
                            val headerAvatar = when {
                                conversation.kind == "group" -> conversation.avatarBase64
                                isServiceChat -> UserProfile.SERVICE_NOTIFICATION_AVATAR_MARKER
                                isSelfChat -> myProfile?.avatarBase64
                                peerProfile?.showProfilePhoto == false -> null
                                else -> peerProfile?.avatarBase64
                            }
                            UserAvatar(
                                name = liveChatTitle,
                                avatarBase64 = headerAvatar,
                                size = 40.dp,
                                online = isOnline,
                                showOfflineDot = !isSelfChat && !hidePeerPresenceAndCalls && conversation.kind == "direct" && peerProfile != null,
                                isGroup = conversation.kind == "group",
                                isSelfChat = isSelfChat,
                                isServiceNotification = isServiceChat
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = liveChatTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (peerHasVerifiedBadge) {
                                        Spacer(Modifier.width(5.dp))
                                        VerifiedBlueBadge(size = 16.dp)
                                    }
                                }
                                val subtitle = when {
                                    isServiceChat -> "Official UChat notification"
                                    isAffiliatePeer -> livePeerHandle
                                    isSelfChat -> "Message yourself • Synced across devices"
                                    !conversation.typingUid.isNullOrBlank() && conversation.typingUid != myUid -> "typing..."
                                    conversation.kind == "group" -> "${conversation.memberUids.size} members • Tap for group info"
                                    isOnline -> "Online"
                                    peerProfile?.showLastSeen == true && peerProfile.lastSeen != null ->
                                        "Offline • Last seen ${formatTimeOnly(peerProfile.lastSeen)}"
                                    peerProfile != null -> "Offline"
                                    else -> livePeerHandle
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isServiceChat || isSelfChat || subtitle == "typing..." || subtitle == "Online") {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (conversation.kind == "direct" && !isSelfChat && !hidePeerPresenceAndCalls && peerUid != null) {
                            val callTarget = peerProfile ?: UserProfile(
                                userId = peerUid,
                                username = livePeerHandle.removePrefix("@"),
                                displayName = liveChatTitle
                            )
                            IconButton(
                                onClick = { viewModel.initiateCall(callTarget, "audio") },
                                modifier = Modifier.testTag("chat_audio_call_button")
                            ) {
                                Icon(
                                    Icons.Filled.Call,
                                    contentDescription = "Voice call",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { viewModel.initiateCall(callTarget, "video") },
                                modifier = Modifier.testTag("chat_video_call_button")
                            ) {
                                Icon(
                                    Icons.Filled.Videocam,
                                    contentDescription = "Video call",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else if (conversation.kind == "group") {
                            IconButton(
                                onClick = { showGroupInfoSheet = true },
                                modifier = Modifier.testTag("chat_group_info_button")
                            ) {
                                Icon(
                                    Icons.Filled.Group,
                                    contentDescription = "Group settings",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // Borderless 3-dots header icon (menu itself renders as an in-window blurred glass overlay)
                        IconButton(
                            onClick = { showOverflowMenu = !showOverflowMenu },
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    val bottomPx = coords.positionInRoot().y + coords.size.height
                                    overflowMenuAnchorTopDp = with(densityLocal) { bottomPx.toDp() } + 4.dp
                                }
                                .testTag("chat_overflow_menu_button")
                        ) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = "Chat options",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }

                    if (showSearchBar) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search messages...") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { showSearchBar = false; searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close message search")
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    HorizontalDivider(color = LocalUChatColors.current.divider)
                }
            }

            // Full-height Chat Area (Extended doodle wallpaper already fills entire root Box underneath)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize()) {
                when (messagesState) {
                    is UiState.Loading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    is UiState.Error -> {
                        Text(
                            text = (messagesState as UiState.Error).message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.align(Alignment.Center).padding(24.dp)
                        )
                    }
                    is UiState.Success -> {
                        val disappearingBannerLabel = when (activeDisappearingSec) {
                            300L -> "5 minutes"
                            3600L -> "1 hour"
                            86_400L -> "24 hours"
                            604_800L -> "7 days"
                            7_776_000L -> "90 days"
                            else -> ""
                        }
                        if (filteredMessages.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (showE2eeTopBanner) {
                                    ChatE2eeNoticeBanner(
                                        onClick = { showProfilePopup = true }
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                                if (activeDisappearingSec > 0L && disappearingBannerLabel.isNotBlank()) {
                                    ChatDisappearingNoticePill(
                                        label = disappearingBannerLabel,
                                        onClick = { showProfilePopup = true }
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                                Spacer(Modifier.weight(1f))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                                ) {
                                    Text(
                                        text = if (isSelfChat) {
                                            "Your personal cloud space. Save notes, links, photos, voice memos, or files to yourself across devices."
                                        } else {
                                            "Say hello to start chatting!"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                            }
                        } else {
                            val hasEarlierMessages = hasEarlierMessagesGlobal
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 12.dp,
                                    bottom = composerOverlayHeightDp + 14.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (showE2eeTopBanner) {
                                    item(key = "e2ee_top_banner") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 2.dp, bottom = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ChatE2eeNoticeBanner(
                                                onClick = { showProfilePopup = true }
                                            )
                                        }
                                    }
                                }
                                if (activeDisappearingSec > 0L && disappearingBannerLabel.isNotBlank()) {
                                    item(key = "disappearing_timer_banner") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ChatDisappearingNoticePill(
                                                label = disappearingBannerLabel,
                                                onClick = { showProfilePopup = true }
                                            )
                                        }
                                    }
                                }
                                if (hasEarlierMessages) {
                                    item(key = "load_earlier_messages") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            TextButton(
                                                onClick = { viewModel.loadEarlierMessages() },
                                                modifier = Modifier.testTag("load_earlier_messages_button")
                                            ) {
                                                Text("Load earlier messages (${totalMessageCount - messagesList.size} more)")
                                            }
                                        }
                                    }
                                }
                                itemsIndexed(filteredMessages, key = { _, m -> m.id }) { index, msg ->
                                    val dateLabel = formatDateSeparator(msg.createdAt)
                                    val prevDateLabel = if (index > 0) formatDateSeparator(filteredMessages[index - 1].createdAt) else null
                                    if (dateLabel != prevDateLabel) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = dateLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    val senderProfile = profileByUid[msg.senderId]
                                    val liveSenderName = senderProfile?.displayName?.takeIf { it.isNotBlank() }
                                        ?: msg.senderName
                                    val sharedContactAvatar = if (msg.messageType == "contact" && !msg.contactUsername.isNullOrBlank()) {
                                        val cleanContactHandle = msg.contactUsername.trim().removePrefix("@").lowercase()
                                        profileByUid.values.firstOrNull {
                                            it.usernameLower.equals(cleanContactHandle, ignoreCase = true) ||
                                                it.username.equals(cleanContactHandle, ignoreCase = true)
                                        }?.takeIf { it.showProfilePhoto }?.avatarBase64
                                    } else {
                                        null
                                    }
                                    MessageBubbleItem(
                                        message = msg.copy(senderName = liveSenderName),
                                        isMine = msg.senderId == myUid,
                                        isGroup = conversation.kind == "group",
                                        isSelfChat = isSelfChat,
                                        senderIsVerified = senderProfile?.hasVerifiedBadge() == true,
                                        contactAvatarBase64 = sharedContactAvatar,
                                        showReadReceipts = myProfile?.readReceipts ?: true,
                                        playbackState = playState,
                                        customOutgoingBubble = perChatTheme?.outgoingBubbleArgb?.let { Color(it.toInt()) },
                                        customOutgoingBubbleEnd = perChatTheme?.outgoingBubbleEndArgb?.let { Color(it.toInt()) },
                                        customIncomingBubble = perChatTheme?.incomingBubbleArgb?.let { Color(it.toInt()) },
                                        customIncomingBubbleEnd = null,
                                        customOutgoingText = perChatTheme?.outgoingTextArgb?.let { Color(it.toInt()) },
                                        customIncomingText = perChatTheme?.incomingTextArgb?.let { Color(it.toInt()) },
                                        onPlayVoice = {
                                            val localPath = msg.localMediaPath
                                            if (!localPath.isNullOrBlank() && File(localPath).let { it.exists() && it.length() > 0L }) {
                                                voicePlayer.togglePlayFile(
                                                    msg.id,
                                                    localPath,
                                                    (msg.mediaDurationSec ?: 1L).toInt()
                                                )
                                            } else if (!msg.mediaClearedLocally && !msg.mediaBase64.isNullOrBlank()) {
                                                voicePlayer.togglePlayBase64(
                                                    msg.id,
                                                    msg.mediaBase64,
                                                    (msg.mediaDurationSec ?: 1L).toInt()
                                                )
                                            } else {
                                                viewModel.redownloadMessageMedia(msg.id)
                                            }
                                        },
                                        onCycleSpeed = { voicePlayer.cycleSpeed() },
                                        onRetrySend = { viewModel.retryMessage(msg.id) },
                                        onRedownloadMedia = { viewModel.redownloadMessageMedia(msg.id) },
                                        onOpenUrl = { url ->
                                            val uchatHandle = com.example.data.UChatDeepLinks.extractProfileUsername(url)
                                            if (uchatHandle != null) {
                                                viewModel.openDirectChatByUsername(uchatHandle)
                                            } else {
                                                UChatBrowserController.openSmartLink(context, url)
                                            }
                                        },
                                        onOpenDocument = { file, displayName ->
                                            runCatching {
                                                val contentUri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    file
                                                )
                                                val mime = AttachmentPolicy.resolveMimeType(displayName, null, "documents")
                                                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(contentUri, mime)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(viewIntent, "Open $displayName"))
                                            }.onFailure {
                                                viewModel.showStatus("No app found to open $displayName. Long-press to save it to your device.")
                                            }
                                        },
                                        onOpenImage = { fullScreenImageMessageId = msg.id },
                                        onPlayVideo = { videoFile ->
                                            FullScreenVideoPlayerController.show(
                                                FullScreenVideoPayload(
                                                    title = if (msg.senderId == myUid) "You" else liveSenderName,
                                                    subtitle = formatFullViewerTimestamp(msg.createdAt),
                                                    caption = msg.text,
                                                    localFile = videoFile,
                                                    displayName = msg.mediaName,
                                                    onSaveToGallery = {
                                                        scope.launch {
                                                            VideoMediaHelper.saveVideoToGallery(
                                                                context = context,
                                                                sourceFile = videoFile,
                                                                displayName = msg.mediaName
                                                            ).onSuccess {
                                                                viewModel.showStatus("Saved to Gallery (Movies/UChat)")
                                                            }.onFailure { err ->
                                                                viewModel.showStatus(err.message ?: "Could not save video to Gallery")
                                                            }
                                                        }
                                                    },
                                                    onForward = { forwardMessage = msg }
                                                )
                                            )
                                        },
                                        onDownloadVideo = { viewModel.downloadVideoMessage(msg.id) },
                                        onCancelVideoTransfer = { viewModel.cancelVideoTransfer(msg.id) },
                                        onRetryVideoUpload = { viewModel.retryVideoUpload(msg.id) },
                                        onFetchVideoSize = { url -> viewModel.fetchVideoRemoteSizeIfMissing(url) },
                                        onLongPress = { selectedMessage = msg }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
            }
            }
            }

            // Smooth subtle fade veil underneath the floating composer pill (adapts to dark/live wallpapers in Light Theme!)
            val bottomFadeBase = if (isDarkWallpaperSurface) Color.Black else Color.White
            val bottomVeilAlphaScale = if (isLiveWallpaperActive && !isDarkChatTheme) 0.45f else 1.0f
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(composerOverlayHeightDp.coerceAtLeast(navBottomSafeDp + 64.dp) + 18.dp)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.30f to bottomFadeBase.copy(alpha = (if (showStickerTray) 0.14f else 0.30f) * bottomVeilAlphaScale),
                                0.70f to bottomFadeBase.copy(alpha = (if (showStickerTray) 0.22f else 0.56f) * bottomVeilAlphaScale),
                                1.00f to bottomFadeBase.copy(alpha = (if (showStickerTray) 0.26f else 0.78f) * bottomVeilAlphaScale)
                            )
                        )
                    )
            )

            val imeBottomOnlyDp = with(densityLocal) {
                androidx.compose.foundation.layout.WindowInsets.ime.getBottom(this).toDp().coerceAtLeast(0.dp)
            }
            val navAndImeBottomDp = com.example.ui.components.rememberSafeNavAndImeBottomDp()
            val composerBottomPadDp = if (showStickerTray) imeBottomOnlyDp else navAndImeBottomDp

            // Floating Telegram-style Reply Banner + Single Floating Message Pill over Doodle Wallpaper & Messages
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        val hDp = with(densityLocal) { coords.size.height.toDp() }
                        if (hDp > 0.dp && kotlin.math.abs((hDp - composerOverlayHeightDp).value) > 2f) {
                            composerOverlayHeightDp = hDp
                        }
                    }
                    .padding(bottom = composerBottomPadDp)
            ) {
            replyTarget?.let { target ->
                Surface(
                    color = if (LocalUChatColors.current.isDarkTheme) Color(0xFF1E242D) else Color.White,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(34.dp)
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            val liveReplySender = profileByUid[target.senderId]?.displayName?.takeIf { it.isNotBlank() }
                                ?: target.senderName
                            Text(
                                text = "Replying to $liveReplySender",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = when (target.messageType) {
                                    "sticker", "klipy_sticker" -> if (!target.mediaName.isNullOrBlank()) "🎨 Sticker • ${target.mediaName}" else "🎨 Sticker"
                                    "gif" -> if (!target.mediaName.isNullOrBlank()) "🎞️ GIF • ${target.mediaName}" else "🎞️ GIF"
                                    "animated_emoji" -> "${target.text.ifBlank { "✨" }} Animated Emoji"
                                    else -> stripRichFormatting(target.text).ifBlank { "[${target.messageType}]" }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { replyTarget = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply")
                        }
                    }
                }
            }

            // Floating Voice Recorder Bar OR Floating Telegram-style Message Pill (no opaque bar / divider behind it!)
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (peerBlocksReplies) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("chat_cannot_reply_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, LocalUChatColors.current.divider, RoundedCornerShape(24.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "You cannot reply",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else if (myProfile?.isBlocked == true) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("chat_admin_blocked_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Your account has been restricted by an administrator. You cannot send messages.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else if (isPeerBlockedByMe && !peerUid.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("chat_peer_blocked_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Block,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "You blocked $liveChatTitle",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { viewModel.unblockUser(peerUid) },
                                        modifier = Modifier.testTag("chat_unblock_peer_button")
                                    ) {
                                        Text(
                                            text = "Unblock",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    } else if (recState.recording || recState.previewReady) {
                        VoiceRecorderComposerBar(
                            recState = recState,
                            playbackState = playState,
                            onTogglePauseResume = { voiceRecorder.togglePauseResume() },
                            onStopToPreview = { voiceRecorder.stopForPreview() },
                            onPlayPreview = {
                                recState.previewFilePath?.let { path ->
                                    voicePlayer.togglePlayFile("voice_preview", path, recState.durationSec)
                                }
                            },
                            onCancel = {
                                voicePlayer.stop()
                                voiceRecorder.cancelRecording()
                            },
                            onSend = {
                                voicePlayer.stop()
                                val payload = voiceRecorder.finalizeForSend()
                                if (payload != null) {
                                    viewModel.sendMessage(
                                        conversation = conversation,
                                        messageType = "voice",
                                        text = "",
                                        mediaBase64 = payload.first,
                                        mediaDurationSec = payload.second,
                                        waveform = payload.third,
                                        replyTo = replyTarget
                                    )
                                    UChatSoundEffects.playMessageSend(context)
                                    replyTarget = null
                                } else {
                                    viewModel.showStatus("Voice note was empty or exceeded limit.")
                                }
                            }
                        )
                    } else {
                        if (canFormatRichText && showChatFormattingBar) {
                            RichTextFormattingToolbar(
                                value = composerText,
                                onValueChange = { composerText = it },
                                darkSurface = isDarkWallpaperSurface,
                                onClose = { showChatFormattingBar = false }
                            )
                        }
                        val isDark = isDarkWallpaperSurface
                        val isMultiLineComposer = composerText.text.contains('\n') || composerText.text.length > 34
                        val pillShape = if (isMultiLineComposer) RoundedCornerShape(26.dp) else RoundedCornerShape(percent = 50)
                        val pillBorderColor = if (composerFocused || showStickerTray) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.58f)
                        } else if (isDark) {
                            Color.White.copy(alpha = 0.18f)
                        } else {
                            Color.Black.copy(alpha = 0.10f)
                        }
                        val topHighlightColor = if (isDark) {
                            Color.White.copy(alpha = 0.16f)
                        } else {
                            Color.White.copy(alpha = 0.78f)
                        }
                        val composerIconTint = if (isDark) Color(0xFFB4B4BC) else Color(0xFF5F6368)
                        val placeholderColor = if (isDark) Color(0xFF8E8E94) else Color(0xFF6B7280)
                        val actionCircleColor = MaterialTheme.colorScheme.primary
                        val actionCircleContentColor = MaterialTheme.colorScheme.onPrimary

                        val leftTrayIcon = when {
                            showStickerTray -> Icons.Filled.Keyboard
                            lastTrayTab == LocalChatPreferences.TAB_GIFS -> Icons.Outlined.GifBox
                            lastTrayTab == LocalChatPreferences.TAB_STICKERS -> Icons.Outlined.StickyNote2
                            else -> Icons.Outlined.Mood
                        }
                        val leftTrayContentDesc = when {
                            showStickerTray -> "Switch to keyboard"
                            lastTrayTab == LocalChatPreferences.TAB_GIFS -> "GIFs"
                            lastTrayTab == LocalChatPreferences.TAB_STICKERS -> "Stickers"
                            else -> "Emojis"
                        }

                        val hasSpecialInComposer = remember(composerText.text) {
                            com.example.ui.components.SpecialEmojiCatalog.containsSpecialEmoji(composerText.text)
                        }

                        // Exact PDF #1 Slim 50dp Liquid Glass pill with REAL backdrop blur + tight gap to keyboard/tray
                        val pillTintBrush = if (isDark) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x94242428),
                                    Color(0x82141418),
                                    Color(0x8C0E0E11)
                                )
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x9EFFFFFF),
                                    Color(0x8AF1F5F9)
                                )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 4.dp,
                                    bottom = if (showStickerTray || imeBottomOnlyDp > 0.dp) 4.dp else 8.dp
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            com.example.ui.components.LiquidGlassSurface(
                                glassState = chatGlassState,
                                shape = pillShape,
                                blurRadius = 22.dp,
                                tintBrush = pillTintBrush,
                                fallbackTintColor = if (isDark) Color(0xDC1C1C1E) else Color(0xECFFFFFF),
                                borderWidth = 1.dp,
                                borderColor = pillBorderColor,
                                topHighlightColor = topHighlightColor,
                                highlightInset = 20.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 480.dp)
                                    .heightIn(min = 50.dp)
                                    .shadow(
                                        elevation = if (isDark) 14.dp else 8.dp,
                                        shape = pillShape,
                                        ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.14f),
                                        spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.14f)
                                    )
                                    .testTag("composer_glass_pill")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 7.dp, end = 5.dp, top = 4.dp, bottom = 4.dp)
                                ) {
                                    // Slim 38x42 hit slot (keeps outer glass pill EXACTLY 50dp tall on single line!)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(width = 38.dp, height = 42.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                if (showStickerTray) {
                                                    showStickerTray = false
                                                    composerFocusRequester.requestFocus()
                                                    keyboardController?.show()
                                                } else {
                                                    focusManager.clearFocus()
                                                    keyboardController?.hide()
                                                    showStickerTray = true
                                                }
                                            }
                                            .testTag("composer_sticker_button")
                                    ) {
                                        Icon(
                                            imageVector = leftTrayIcon,
                                            contentDescription = leftTrayContentDesc,
                                            tint = if (showStickerTray) actionCircleColor else composerIconTint,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    val composerTextColor = if (isDark) Color.White else Color(0xFF111827)
                                    val slimTextStyle = remember(composerTextColor, hasSpecialInComposer) {
                                        androidx.compose.ui.text.TextStyle(
                                            color = if (hasSpecialInComposer) Color.Transparent else composerTextColor,
                                            fontSize = 16.sp,
                                            lineHeight = if (hasSpecialInComposer) 30.sp else 20.sp,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        )
                                    }
                                    Box(
                                        contentAlignment = Alignment.CenterStart,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 38.dp, max = 128.dp)
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        if (composerText.text.isEmpty()) {
                                            Text(
                                                text = if (isSelfChat) "Write a note..." else "Message",
                                                color = placeholderColor,
                                                fontSize = 16.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = composerText,
                                            onValueChange = { next ->
                                                composerText = if (canFormatRichText) {
                                                    cleanupEmptyRichTagsOnDelete(composerText, next, maxLength = 4000)
                                                } else {
                                                    if (next.text.length <= 4000) next
                                                    else next.copy(text = next.text.take(4000))
                                                }
                                            },
                                            visualTransformation = when {
                                                hasSpecialInComposer -> TransparentRichTextVisualTransformation
                                                canFormatRichText -> RichTextVisualTransformation
                                                else -> VisualTransformation.None
                                            },
                                            textStyle = slimTextStyle,
                                            cursorBrush = SolidColor(
                                                if (hasSpecialInComposer) Color.Transparent else actionCircleColor
                                            ),
                                            maxLines = 5,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(composerFocusRequester)
                                                .onFocusChanged { state ->
                                                    composerFocused = state.isFocused
                                                    if (state.isFocused && showStickerTray) {
                                                        showStickerTray = false
                                                        keyboardController?.show()
                                                    }
                                                }
                                                .testTag("composer_text_input")
                                        )
                                        if (hasSpecialInComposer) {
                                            com.example.ui.components.InlineComposerRichText(
                                                rawText = composerText.text,
                                                color = composerTextColor,
                                                fontSizeSp = 16f,
                                                specialPlaceholderSp = 29f,
                                                specialDrawDp = 28f,
                                                maxHeightDp = 124,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("composer_inline_special_text")
                                            )
                                        }
                                        // Instant tray-to-keyboard tap intercept when emoji/GIF/sticker tray is open
                                        if (showStickerTray) {
                                            Box(
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .clickable(
                                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        showStickerTray = false
                                                        composerFocusRequester.requestFocus()
                                                        keyboardController?.show()
                                                    }
                                            )
                                        }
                                    }

                                    if (canFormatRichText && !showChatFormattingBar) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(width = 36.dp, height = 42.dp)
                                                .clip(CircleShape)
                                                .clickable { showChatFormattingBar = true }
                                                .testTag("composer_show_format_button")
                                        ) {
                                            Text(
                                                text = "Aa",
                                                color = composerIconTint,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    // Paperclip icon (slim 38x42 hit slot matching 50dp pill height)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(width = 38.dp, height = 42.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                showStickerTray = false
                                                showAttachmentSheet = true
                                            }
                                            .testTag("composer_attach_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AttachFile,
                                            contentDescription = "Attach media",
                                            tint = composerIconTint,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .graphicsLayer { rotationZ = 42f }
                                        )
                                    }

                                    // 40dp circular Mic / Send button using the selected theme primary color
                                    if (composerText.text.isNotBlank()) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(actionCircleColor)
                                                .clickable {
                                                    showStickerTray = false
                                                    if (requiresPrivilegedSendConfirm) {
                                                        pendingPrivilegedSendDraft = composerText
                                                    } else {
                                                        val textToSend = composerText.text
                                                        composerText = TextFieldValue("")
                                                        viewModel.sendMessage(conversation, messageType = "text", text = textToSend, replyTo = replyTarget)
                                                        UChatSoundEffects.playMessageSend(context)
                                                        replyTarget = null
                                                    }
                                                }
                                                .testTag("composer_send_button")
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Send message",
                                                tint = actionCircleContentColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    } else {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(actionCircleColor)
                                                .clickable {
                                                    showStickerTray = false
                                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                                    if (granted) {
                                                        if (!voiceRecorder.startRecording()) {
                                                            viewModel.showStatus("Unable to start voice recording.")
                                                        }
                                                    } else {
                                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                    }
                                                }
                                                .testTag("composer_voice_button")
                                        ) {
                                            Icon(
                                                Icons.Filled.Mic,
                                                contentDescription = "Record voice message",
                                                tint = actionCircleContentColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Instant tray collapse (ExitTransition.None) eliminates the 1s delay switching back to keyboard
                        AnimatedVisibility(
                            visible = showStickerTray,
                            enter = fadeIn(tween(90)),
                            exit = ExitTransition.None
                        ) {
                            StickerKeyboardTray(
                                customerId = myUid,
                                initialTab = lastTrayTab,
                                onTabChanged = { tabIdx ->
                                    LocalChatPreferences.saveLastTrayTab(context, tabIdx)
                                },
                                onSelectSticker = { sticker ->
                                    viewModel.sendMessage(
                                        conversation = conversation,
                                        messageType = "sticker",
                                        text = sticker.id,
                                        mediaName = sticker.label,
                                        replyTo = replyTarget
                                    )
                                    UChatSoundEffects.playMessageSend(context)
                                    replyTarget = null
                                },
                                onSelectEmoji = { emoji ->
                                    composerText = com.example.ui.components.insertEmojiIntoTextField(composerText, emoji)
                                },
                                onBackspaceEmoji = {
                                    composerText = com.example.ui.components.deletePreviousGrapheme(composerText)
                                },
                                onSelectAnimatedEmoji = { emojiItem ->
                                    viewModel.sendMessage(
                                        conversation = conversation,
                                        messageType = "animated_emoji",
                                        text = emojiItem.emoji,
                                        mediaName = emojiItem.id,
                                        replyTo = replyTarget
                                    )
                                    UChatSoundEffects.playMessageSend(context)
                                    replyTarget = null
                                },
                                onSelectKlipyGif = { gifItem ->
                                    KlipyClient.trackShareAsync(KlipyMediaKind.GIFS, gifItem.slug, myUid)
                                    viewModel.sendMessage(
                                        conversation = conversation,
                                        messageType = "gif",
                                        text = "",
                                        mediaBase64 = gifItem.sendUrl,
                                        mediaName = gifItem.title.ifBlank { "GIF" },
                                        replyTo = replyTarget
                                    )
                                    UChatSoundEffects.playMessageSend(context)
                                    replyTarget = null
                                },
                                onSelectKlipySticker = { stickerItem ->
                                    KlipyClient.trackShareAsync(KlipyMediaKind.STICKERS, stickerItem.slug, myUid)
                                    viewModel.sendMessage(
                                        conversation = conversation,
                                        messageType = "klipy_sticker",
                                        text = "",
                                        mediaBase64 = stickerItem.sendUrl,
                                        mediaName = stickerItem.title.ifBlank { "Sticker" },
                                        replyTo = replyTarget
                                    )
                                    UChatSoundEffects.playMessageSend(context)
                                    replyTarget = null
                                },
                                onSwitchToKeyboard = {
                                    showStickerTray = false
                                    composerFocusRequester.requestFocus()
                                    keyboardController?.show()
                                },
                                navBarBottomPadding = if (imeBottomOnlyDp > 0.dp) 0.dp else navBottomSafeDp
                            )
                        }
                    }
                }
            }
        }
        StatusBarBlurOverlay(modifier = Modifier.align(Alignment.TopCenter))

        // In-window pure-black Liquid Glass 3-dots popup menu with REAL live backdrop blur
        BackHandler(enabled = showOverflowMenu) { showOverflowMenu = false }
        AnimatedVisibility(
            visible = showOverflowMenu,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(100)),
            modifier = Modifier.fillMaxSize()
        ) {
            val menuTextColor = if (isDarkChatTheme) Color(0xFFF4F6FA) else Color(0xFF0F172A)
            val menuIconColor = if (isDarkChatTheme) Color(0xFFD8DEE8) else Color(0xFF334155)
            val menuShape = RoundedCornerShape(22.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (isDarkChatTheme) 0.14f else 0.06f))
                    .blockBackgroundTouches()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { showOverflowMenu = false }
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = overflowMenuAnchorTopDp.coerceAtLeast(52.dp), end = 12.dp)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) {}
                ) {
                    AnimatedVisibility(
                        visible = showOverflowMenu,
                        enter = fadeIn(tween(120)) + scaleIn(
                            initialScale = 0.88f,
                            transformOrigin = TransformOrigin(1f, 0f),
                            animationSpec = tween(150)
                        ),
                        exit = fadeOut(tween(90)) + scaleOut(
                            targetScale = 0.92f,
                            transformOrigin = TransformOrigin(1f, 0f),
                            animationSpec = tween(110)
                        )
                    ) {
                        LiquidGlassSurface(
                            glassState = chatGlassState,
                            shape = menuShape,
                            blurRadius = 26.dp,
                            captureOnceOnOpen = true,
                            tintBrush = if (isDarkChatTheme) {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x88090B0E),
                                        Color(0x72030406),
                                        Color(0x8A050608)
                                    )
                                )
                            } else {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xB0FFFFFF),
                                        Color(0x9CF8FAFC)
                                    )
                                )
                            },
                            fallbackTintColor = if (isDarkChatTheme) Color(0xCC040507) else Color(0xE0FFFFFF),
                            borderWidth = 1.dp,
                            borderColor = if (isDarkChatTheme) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.10f),
                            topHighlightColor = Color.White.copy(alpha = if (isDarkChatTheme) 0.34f else 0.78f),
                            leftHighlightColor = Color.White.copy(alpha = if (isDarkChatTheme) 0.18f else 0.48f),
                            highlightInset = 18.dp,
                            modifier = Modifier
                                .width(226.dp)
                                .shadow(
                                    elevation = 22.dp,
                                    shape = menuShape,
                                    ambientColor = Color.Black.copy(alpha = 0.50f),
                                    spotColor = Color.Black.copy(alpha = 0.60f)
                                )
                                .testTag("chat_overflow_glass_menu")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                ChatGlassMenuItem(
                                    label = if (conversation.kind == "group") "Group info" else "View contact",
                                    icon = if (conversation.kind == "group") Icons.Filled.Group else Icons.Filled.Person,
                                    textColor = menuTextColor,
                                    iconColor = menuIconColor,
                                    onClick = {
                                        showOverflowMenu = false
                                        keyboardController?.hide()
                                        if (conversation.kind == "group") {
                                            showGroupInfoSheet = true
                                        } else {
                                            showProfilePopup = true
                                        }
                                    }
                                )
                                ChatGlassMenuItem(
                                    label = "Search",
                                    icon = Icons.Filled.Search,
                                    textColor = menuTextColor,
                                    iconColor = menuIconColor,
                                    onClick = {
                                        showOverflowMenu = false
                                        showSearchBar = !showSearchBar
                                        if (!showSearchBar) searchQuery = ""
                                    }
                                )
                                ChatGlassMenuItem(
                                    label = if (isChatMuted) "Unmute notifications" else "Mute notifications",
                                    icon = if (isChatMuted) Icons.Filled.Notifications else Icons.Filled.NotificationsOff,
                                    textColor = menuTextColor,
                                    iconColor = menuIconColor,
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.toggleMute(conversation.id, isChatMuted)
                                    }
                                )
                                ChatGlassMenuItem(
                                    label = "Export chat",
                                    icon = Icons.Filled.PictureAsPdf,
                                    textColor = menuTextColor,
                                    iconColor = menuIconColor,
                                    onClick = {
                                        showOverflowMenu = false
                                        showExportPdfDialog = true
                                    }
                                )
                                ChatGlassMenuItem(
                                    label = "Chat theme",
                                    icon = Icons.Filled.Palette,
                                    textColor = menuTextColor,
                                    iconColor = menuIconColor,
                                    onClick = {
                                        showOverflowMenu = false
                                        showChatThemeDialog = true
                                    }
                                )
                                HorizontalDivider(
                                    color = if (isDarkChatTheme) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                                )
                                ChatGlassMenuItem(
                                    label = "Clear chat",
                                    icon = Icons.Filled.DeleteSweep,
                                    textColor = MaterialTheme.colorScheme.error,
                                    iconColor = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.testTag("chat_menu_clear_chat"),
                                    onClick = {
                                        showOverflowMenu = false
                                        showClearChatConfirmDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-Screen Contact Profile Page on direct / self chat header tap
        if (showProfilePopup && conversation.kind == "direct") {
            val infoProfile = if (isSelfChat) {
                myProfile ?: UserProfile(
                    id = myUid,
                    userId = myUid,
                    displayName = "Me (You)",
                    username = ""
                )
            } else {
                peerProfile ?: UserProfile(
                    id = peerUid.orEmpty(),
                    userId = peerUid.orEmpty(),
                    username = if (isServiceChat) "" else livePeerHandle.removePrefix("@"),
                    displayName = liveChatTitle
                )
            }
            ChatContactInfoScreen(
                conversation = conversation,
                peerProfile = infoProfile,
                displayTitle = if (isSelfChat) "Me (You)" else liveChatTitle,
                isSelfChat = isSelfChat,
                isServiceChat = isServiceChat,
                hidePeerPresenceAndCalls = hidePeerPresenceAndCalls,
                messages = messagesList,
                allConversations = allConversations,
                profileByUid = profileByUid,
                presenceNowMs = presenceNowMs,
                voicePlayer = voicePlayer,
                viewModel = viewModel,
                onDismiss = { showProfilePopup = false }
            )
        }

        // Per-Chat Theme & Live Wallpaper Customizer (in-window full-screen edge-to-edge overlay so no OEM clips it above nav bar)
        if (showChatThemeDialog) {
            ChatThemeCustomizationDialog(
                conversationId = conversation.id,
                chatTitle = liveChatTitle,
                defaultWallpaperStyle = settings.wallpaperStyle,
                initialTheme = perChatTheme,
                onApply = { updated ->
                    val normalized = updated.copy(incomingBubbleEndArgb = null)
                    LocalChatPreferences.saveChatTheme(context, conversation.id, normalized)
                    perChatTheme = normalized
                    showChatThemeDialog = false
                    viewModel.showStatus("Chat theme updated for this chat.")
                },
                onReset = {
                    LocalChatPreferences.resetChatTheme(context, conversation.id)
                    perChatTheme = null
                    showChatThemeDialog = false
                    viewModel.showStatus("Chat theme reset to default.")
                },
                onDismiss = { showChatThemeDialog = false }
            )
        }

        // Floating 3-second Undo bar after "Delete for me"
        val pendingUndoId = undoDeleteTargetId
        AnimatedVisibility(
            visible = pendingUndoId != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeNavAndImePadding()
                .padding(horizontal = 16.dp, vertical = 78.dp)
                .zIndex(20f)
        ) {
            Surface(
                color = Color(0xFF1F242B),
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                    .testTag("undo_delete_for_me_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Message deleted for you",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                    TextButton(
                        onClick = {
                            if (pendingUndoId != null) {
                                viewModel.undoDeleteMessageForMe(pendingUndoId)
                            }
                            undoDeleteTargetId = null
                        },
                        modifier = Modifier.testTag("undo_delete_for_me_button")
                    ) {
                        Text(
                            text = "UNDO",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    // Attachment Picker Sheet
    if (showAttachmentSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachmentSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeNavigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text("Share in Chat", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Photos, Videos (max 100 MB / 3 min), PDF, DOC, PPT, ZIP & Audio",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    AttachmentTile(Icons.Filled.Image, "Photo", Color(0xFF25D366)) {
                        showAttachmentSheet = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    AttachmentTile(Icons.Filled.Videocam, "Video", Color(0xFF0EA5E9)) {
                        showAttachmentSheet = false
                        val quota = com.example.data.video.VideoTransferManager.checkVideoSendQuota(context, myUid)
                        if (!quota.allowed) {
                            viewModel.showStatus(quota.errorMessage ?: "Video sending limit reached.")
                        } else {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                    }
                    AttachmentTile(Icons.Filled.Description, "Document", Color(0xFF7C4DFF)) {
                        showAttachmentSheet = false
                        docPicker.launch(AttachmentPolicy.SUPPORTED_DOCUMENT_MIME_TYPES)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    AttachmentTile(Icons.Filled.AudioFile, "Audio", Color(0xFFFFB300)) {
                        showAttachmentSheet = false
                        audioFilePicker.launch(AttachmentPolicy.SUPPORTED_AUDIO_MIME_TYPES)
                    }
                    AttachmentTile(Icons.Filled.LocationOn, "Location", Color(0xFF00BFA5)) {
                        showAttachmentSheet = false
                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fine || coarse) shareCurrentLocation()
                        else locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                    AttachmentTile(Icons.Filled.Person, "Contact", Color(0xFF29B6F6)) {
                        showAttachmentSheet = false
                        showContactPicker = true
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    AttachmentTile(Icons.Filled.CameraAlt, "Camera", Color(0xFFFF5252)) {
                        showAttachmentSheet = false
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (granted) cameraPreviewLauncher.launch(null)
                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                    Spacer(Modifier.width(72.dp))
                    Spacer(Modifier.width(72.dp))
                }
            }
        }
    }

    // Share Contact Picker Dialog
    if (showContactPicker) {
        val shareable = contacts.map { c ->
            Triple(c.contactUid, c.displayName, c.username)
        }.ifEmpty {
            allProfiles.filter { it.userId != myUid }.map { Triple(it.userId, it.displayName, it.username) }
        }
        AlertDialog(
            onDismissRequest = { showContactPicker = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Share UChat Contact") },
            text = {
                if (shareable.isEmpty()) {
                    Text("No contacts available to share yet.")
                } else {
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(shareable.size) { idx ->
                            val (uid, name, uname) = shareable[idx]
                            val liveContact = presenceByUid[uid]
                            val hideContactPresence = liveContact?.hidesPresenceAndCalls() == true
                            val isContactOnline = !hideContactPresence && liveContact?.isCurrentlyOnline(presenceNowMs) == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.sendMessage(
                                            conversation = conversation,
                                            messageType = "contact",
                                            text = "$name (@$uname)",
                                            contactName = name,
                                            contactUsername = uname,
                                            replyTo = replyTarget
                                        )
                                        UChatSoundEffects.playMessageSend(context)
                                        replyTarget = null
                                        showContactPicker = false
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = name,
                                    avatarBase64 = liveContact?.avatarBase64,
                                    size = 38.dp,
                                    online = isContactOnline,
                                    showOfflineDot = !hideContactPresence
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (hideContactPresence) "@$uname" else "@$uname • ${if (isContactOnline) "Online" else "Offline"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isContactOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showContactPicker = false }) { Text("Close") }
            }
        )
    }

    // Message Action Sheet (React, Reply, Forward, Copy, Star, Edit, Delete)
    selectedMessage?.let { msg ->
        val isMine = msg.senderId == myUid
        val starred = myUid in msg.starredBy
        ModalBottomSheet(
            onDismissRequest = { selectedMessage = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeNavigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp)
            ) {
                if (!disallowEmojiReactions) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmojiReactionBar(
                            selectedEmoji = msg.reactions[myUid],
                            onSelectEmoji = { emoji ->
                                viewModel.reactToMessage(conversation.id, msg, emoji)
                                selectedMessage = null
                            },
                            onOpenCustomEmojiPicker = {
                                val targetId = msg.id
                                selectedMessage = null
                                customEmojiTargetMessageId = targetId
                            }
                        )
                    }
                    HorizontalDivider(color = LocalUChatColors.current.divider)
                }
                if (!peerBlocksReplies) {
                    MessageActionOption(Icons.AutoMirrored.Filled.Reply, "Reply") {
                        replyTarget = msg
                        selectedMessage = null
                    }
                }
                if (msg.messageType != "private_image" && !AttachmentPolicy.isBlockedVideoType(messageType = msg.messageType, fileName = msg.mediaName)) {
                    MessageActionOption(Icons.AutoMirrored.Filled.Forward, "Forward") {
                        forwardMessage = msg
                        selectedMessage = null
                    }
                }
                val savableLocalFile = msg.localMediaPath
                    ?.let { File(it) }
                    ?.takeIf { it.exists() && it.length() > 0L }
                if (!msg.deleted && savableLocalFile != null &&
                    msg.messageType in setOf("image", "video", "document", "audio", "voice")
                ) {
                    MessageActionOption(
                        Icons.Filled.Download,
                        if (msg.messageType == "video") "Save to Gallery" else "Save to device"
                    ) {
                        selectedMessage = null
                        if (msg.messageType == "video") {
                            scope.launch {
                                VideoMediaHelper.saveVideoToGallery(
                                    context = context,
                                    sourceFile = savableLocalFile,
                                    displayName = msg.mediaName
                                ).onSuccess {
                                    viewModel.showStatus("Saved video to Gallery (Movies/UChat)")
                                }.onFailure { err ->
                                    viewModel.showStatus(err.message ?: "Failed to save video to Gallery.")
                                }
                            }
                            return@MessageActionOption
                        }
                        val category = when (msg.messageType) {
                            "image" -> "images"
                            "audio" -> "audio"
                            "voice" -> "voice"
                            else -> "documents"
                        }
                        val displayName = AttachmentPolicy.ensureFileExtension(
                            msg.mediaName?.takeIf { it.isNotBlank() } ?: savableLocalFile.name,
                            AttachmentPolicy.resolveMimeType(msg.mediaName, null, category)
                        )
                        val mimeType = AttachmentPolicy.resolveMimeType(displayName, null, category)
                        if (StorageAccessManager.grantedTreeUri.value != null) {
                            scope.launch {
                                val res = StorageAccessManager.exportLocalFileToGrantedFolder(
                                    context = context,
                                    sourceFile = savableLocalFile,
                                    displayName = displayName,
                                    mimeType = mimeType
                                )
                                res.onSuccess { savedName ->
                                    viewModel.showStatus("Saved $savedName to device storage")
                                }.onFailure { err ->
                                    viewModel.showStatus(err.message ?: "Failed to save file to device.")
                                }
                            }
                        } else {
                            pendingSaveMessage = msg
                            createDocumentLauncher.launch(displayName)
                        }
                    }
                }
                if (msg.text.isNotBlank() && !msg.deleted) {
                    MessageActionOption(Icons.Filled.ContentCopy, "Copy text") {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("UChat Message", stripRichFormatting(msg.text)))
                        viewModel.showStatus("Copied to clipboard")
                        selectedMessage = null
                    }
                }
                MessageActionOption(
                    if (starred) Icons.Filled.Star else Icons.Filled.StarOutline,
                    if (starred) "Unstar message" else "Star message"
                ) {
                    viewModel.toggleStarMessage(conversation.id, msg)
                    selectedMessage = null
                }
                if (isMine && !msg.deleted && msg.messageType == "text") {
                    MessageActionOption(Icons.Filled.Edit, "Edit message") {
                        editingMessage = msg
                        selectedMessage = null
                    }
                }
                if (!msg.deleted) {
                    MessageActionOption(Icons.Filled.DeleteOutline, "Delete message", MaterialTheme.colorScheme.error) {
                        deleteDialogMessage = msg
                        selectedMessage = null
                    }
                }
            }
        }
    }

    // Admin & Affiliate Review / Edit / Confirm Send Popup (positioned higher on screen above keyboard)
    pendingPrivilegedSendDraft?.let { initialDraft ->
        var reviewDraft by remember(initialDraft) { mutableStateOf(initialDraft) }
        val previewAnnotated = remember(reviewDraft.text) {
            parseRichMessageAnnotatedString(raw = reviewDraft.text)
        }
        val senderRoleBadge = if (myProfile?.isAdminAccount() == true) {
            "Official @UChat Admin"
        } else {
            "UChat Affiliate (@${myProfile?.username.orEmpty()})"
        }
        Dialog(
            onDismissRequest = {
                composerText = reviewDraft
                pendingPrivilegedSendDraft = null
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            ConfigureEdgeToEdgeDialogWindow(dimAmount = 0f)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .safeStatusBarsPadding()
                    .safeNavAndImePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(22.dp),
                    tonalElevation = 8.dp,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .heightIn(max = maxHeight)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(22.dp)
                        )
                        .testTag("privileged_send_confirm_popup")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                VerifiedBlueBadge(size = 20.dp)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Review & Confirm Message",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$senderRoleBadge → $liveChatTitle",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    composerText = reviewDraft
                                    pendingPrivilegedSendDraft = null
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel send"
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Higher preview box showing the written message above the editor
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Message Written (Recipient View):",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    color = LocalUChatColors.current.outgoingBubble,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .testTag("privileged_send_confirm_preview")
                                ) {
                                    Text(
                                        text = previewAnnotated,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    )
                                }
                            }

                            // Editable box with rich text formatting right inside the confirmation popup
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Edit Before Sending (Optional):",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                RichTextFormattingToolbar(
                                    value = reviewDraft,
                                    onValueChange = { updated ->
                                        reviewDraft = updated
                                        composerText = updated
                                    }
                                )
                                OutlinedTextField(
                                    value = reviewDraft,
                                    onValueChange = { next ->
                                        val cleaned = cleanupEmptyRichTagsOnDelete(reviewDraft, next, maxLength = 4000)
                                        reviewDraft = cleaned
                                        composerText = cleaned
                                    },
                                    visualTransformation = RichTextVisualTransformation,
                                    placeholder = { Text("Edit your message...") },
                                    minLines = 2,
                                    maxLines = 6,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("privileged_send_confirm_editor")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    composerText = reviewDraft
                                    pendingPrivilegedSendDraft = null
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("privileged_send_cancel_button")
                            ) {
                                Text("Cancel", fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = {
                                    val finalToSend = reviewDraft.text.trim()
                                    if (stripRichFormatting(finalToSend).isNotBlank()) {
                                        pendingPrivilegedSendDraft = null
                                        composerText = TextFieldValue("")
                                        viewModel.sendMessage(
                                            conversation = conversation,
                                            messageType = "text",
                                            text = finalToSend,
                                            replyTo = replyTarget
                                        )
                                        UChatSoundEffects.playMessageSend(context)
                                        replyTarget = null
                                    }
                                },
                                enabled = stripRichFormatting(reviewDraft.text).isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("privileged_send_confirm_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Send", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit Message Dialog (renders animated special emojis cleanly with no raw [ue:...] tokens)
    editingMessage?.let { msg ->
        var editedValue by remember(msg.id) { mutableStateOf(TextFieldValue(msg.text)) }
        val editHasSpecial = remember(editedValue.text) {
            com.example.ui.components.SpecialEmojiCatalog.containsSpecialEmoji(editedValue.text)
        }
        val editTextColor = MaterialTheme.colorScheme.onSurface
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Edit Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (canFormatRichText) {
                        RichTextFormattingToolbar(
                            value = editedValue,
                            onValueChange = { editedValue = it }
                        )
                    }
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = editedValue,
                            onValueChange = { next ->
                                editedValue = if (canFormatRichText) {
                                    cleanupEmptyRichTagsOnDelete(editedValue, next, maxLength = 4000)
                                } else {
                                    if (next.text.length <= 4000) next else editedValue
                                }
                            },
                            visualTransformation = when {
                                editHasSpecial -> TransparentRichTextVisualTransformation
                                canFormatRichText -> RichTextVisualTransformation
                                else -> VisualTransformation.None
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 16.sp,
                                lineHeight = if (editHasSpecial) 32.sp else 22.sp
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = if (editHasSpecial) Color.Transparent else editTextColor,
                                unfocusedTextColor = if (editHasSpecial) Color.Transparent else editTextColor,
                                cursorColor = if (editHasSpecial) Color.Transparent else MaterialTheme.colorScheme.primary
                            ),
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (editHasSpecial) {
                            com.example.ui.components.InlineComposerRichText(
                                rawText = editedValue.text,
                                color = editTextColor,
                                fontSizeSp = 16f,
                                specialPlaceholderSp = 30f,
                                specialDrawDp = 29f,
                                maxHeightDp = 152,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.editMessage(conversation.id, msg.id, editedValue.text)
                        editingMessage = null
                    },
                    enabled = stripRichFormatting(editedValue.text).isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("Cancel") }
            }
        )
    }

    // Clear Chat Confirmation Dialog (local clear for this user + distinct clearing sound)
    if (showClearChatConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearChatConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Clear this chat?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "All messages currently in this chat will be cleared from your view. This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearChatConfirmDialog = false
                        val allIds = messagesList.map { it.id }
                        if (allIds.isNotEmpty()) {
                            viewModel.clearChatForMe(conversation.id, allIds)
                        }
                        UChatSoundEffects.playChatClear(context)
                        viewModel.showStatus("Chat cleared")
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_clear_chat_button")
                ) {
                    Text("Clear Chat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Export Chat to A4 White-Page PDF Dialog (All dates or specific date)
    if (showExportPdfDialog) {
        val dayKeyFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
        val dayLabelFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
        val availableDays = remember(messagesList) {
            messagesList
                .mapNotNull { it.createdAt?.epochMillis }
                .map { ms ->
                    val d = Date(ms)
                    dayKeyFmt.format(d) to dayLabelFmt.format(d)
                }
                .distinctBy { it.first }
                .sortedByDescending { it.first }
        }
        var selectedDayKey by remember(showExportPdfDialog) { mutableStateOf<String?>(null) }
        var selectedDayLabel by remember(showExportPdfDialog) { mutableStateOf("All messages") }

        AlertDialog(
            onDismissRequest = { if (!isExportingPdf) showExportPdfDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Export Chat as A4 PDF", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Generates a clean white A4 PDF with both users' details, timestamps, messages, photos, video thumbnails, GIFs, stickers, and special emojis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedDayKey = null
                                selectedDayLabel = "All messages"
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (selectedDayKey == null) "✓ All dates" else "All dates", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance()
                                android.app.DatePickerDialog(
                                    context,
                                    { _, year, month, dayOfMonth ->
                                        val picked = Calendar.getInstance().apply {
                                            set(year, month, dayOfMonth, 0, 0, 0)
                                        }.time
                                        selectedDayKey = dayKeyFmt.format(picked)
                                        selectedDayLabel = dayLabelFmt.format(picked)
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Pick date", maxLines = 1)
                        }
                    }
                    if (availableDays.isNotEmpty()) {
                        Text(
                            text = "Recent chat dates:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableDays.take(12).forEach { (key, label) ->
                                val active = selectedDayKey == key
                                Surface(
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            selectedDayKey = key
                                            selectedDayLabel = label
                                        }
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "Selected: $selectedDayLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isExportingPdf) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Generating A4 PDF...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isExportingPdf,
                    onClick = {
                        isExportingPdf = true
                        val exportMeta = ChatExportMetadata(
                            chatTitle = liveChatTitle,
                            myDisplayName = myProfile?.displayName?.ifBlank { "You" } ?: "You",
                            myUsername = myProfile?.username ?: "",
                            peerDisplayName = if (conversation.kind == "group") liveChatTitle else (peerProfile?.displayName?.ifBlank { liveChatTitle } ?: liveChatTitle),
                            peerUsername = if (conversation.kind == "group") "group" else (peerProfile?.username ?: livePeerHandle.removePrefix("@")),
                            filterDateLabel = selectedDayLabel,
                            filterDayKey = selectedDayKey
                        )
                        val snapshot = messagesList.toList()
                        scope.launch {
                            val result = ChatPdfExporter.exportToA4Pdf(
                                context = context,
                                messages = snapshot,
                                myUid = myUid,
                                meta = exportMeta,
                                senderNameResolver = { uid ->
                                    profileByUid[uid]?.displayName?.takeIf { it.isNotBlank() }
                                        ?: snapshot.firstOrNull { it.senderId == uid }?.senderName
                                        ?: "User"
                                }
                            )
                            isExportingPdf = false
                            showExportPdfDialog = false
                            result.onSuccess { pdfFile ->
                                runCatching { ChatPdfExporter.sharePdfFile(context, pdfFile, liveChatTitle) }
                                    .onFailure { viewModel.showStatus("PDF saved to cache: ${pdfFile.name}") }
                            }.onFailure { err ->
                                viewModel.showStatus("Failed to export PDF: ${err.message ?: "unknown error"}")
                            }
                        }
                    }
                ) {
                    Text("Export & Share")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isExportingPdf,
                    onClick = { showExportPdfDialog = false }
                ) { Text("Cancel") }
            }
        )
    }

    // Forward Message Dialog (excludes Service Notification, Admin, and Affiliate read-only accounts)
    forwardMessage?.let { msg ->
        val forwardableConversations = remember(allConversations, myUid, profileByUid) {
            allConversations.filter { targetConv ->
                !targetConv.isReadOnlyProtectedPeer(myUid, profileByUid)
            }
        }
        AlertDialog(
            onDismissRequest = { forwardMessage = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Forward to...") },
            text = {
                if (forwardableConversations.isEmpty()) {
                    Text(
                        text = "No eligible conversations available for forwarding.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(240.dp)) {
                        items(forwardableConversations.size) { idx ->
                            val targetConv = forwardableConversations[idx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (AttachmentPolicy.isBlockedVideoType(messageType = msg.messageType, fileName = msg.mediaName)) {
                                            viewModel.showStatus(AttachmentPolicy.BLOCKED_VIDEO_MESSAGE)
                                            forwardMessage = null
                                            return@clickable
                                        }
                                        viewModel.sendMessage(
                                            conversation = targetConv,
                                            messageType = msg.messageType,
                                            text = msg.text,
                                            mediaBase64 = msg.mediaBase64,
                                            mediaName = msg.mediaName,
                                            mediaDurationSec = msg.mediaDurationSec?.toInt(),
                                            waveform = msg.waveform?.map { it.toInt() },
                                            latitude = msg.latitude,
                                            longitude = msg.longitude,
                                            contactName = msg.contactName,
                                            contactUsername = msg.contactUsername,
                                            forwarded = true
                                        )
                                        UChatSoundEffects.playMessageSend(context)
                                        val targetLiveTitle = targetConv.displayTitle(myUid, profileByUid)
                                        viewModel.showStatus("Forwarded to $targetLiveTitle")
                                        forwardMessage = null
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val targetLiveTitle = targetConv.displayTitle(myUid, profileByUid)
                                val targetIsService = targetConv.isServiceNotificationChat(myUid)
                                val targetPeer = targetConv.peerUid(myUid)?.let { profileByUid[it] }
                                val targetAvatar = when {
                                    targetConv.kind == "group" -> targetConv.avatarBase64
                                    targetIsService -> UserProfile.SERVICE_NOTIFICATION_AVATAR_MARKER
                                    targetConv.isSelfChat(myUid) -> myProfile?.avatarBase64
                                    targetPeer?.showProfilePhoto == false -> null
                                    else -> targetPeer?.avatarBase64
                                }
                                UserAvatar(
                                    name = targetLiveTitle,
                                    avatarBase64 = targetAvatar,
                                    size = 38.dp,
                                    isGroup = targetConv.kind == "group",
                                    isSelfChat = targetConv.isSelfChat(myUid),
                                    isServiceNotification = targetIsService
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(targetLiveTitle, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardMessage = null }) { Text("Close") }
            }
        )
    }

    // Group Info & Admin Management Sheet
    if (showGroupInfoSheet && conversation.kind == "group") {
        GroupInfoBottomSheet(
            conversation = conversation,
            myUid = myUid,
            allProfiles = allProfiles,
            profileByUid = profileByUid,
            onDismiss = { showGroupInfoSheet = false },
            onSave = { title, desc, members, admins, names, usernames ->
                viewModel.updateGroup(conversation, title, desc, members, admins, names, usernames)
                showGroupInfoSheet = false
            }
        )
    }

    // Contact Profile Page is rendered full-screen inside the root Box above when showProfilePopup is true.

    // Custom Emoji Keyboard Input Dialog for Chat Reactions
    val customEmojiMsg = remember(customEmojiTargetMessageId, messagesList) {
        customEmojiTargetMessageId?.let { id -> messagesList.firstOrNull { it.id == id } }
    }
    if (customEmojiMsg != null && !disallowEmojiReactions) {
        CustomEmojiInputDialog(
            onDismiss = { customEmojiTargetMessageId = null },
            onEmojiSelected = { emoji ->
                viewModel.reactToMessage(conversation.id, customEmojiMsg, emoji)
                customEmojiTargetMessageId = null
            }
        )
    }

    // Full-Screen Image Viewer for Chat Photos
    val fullScreenMsg = remember(fullScreenImageMessageId, messagesList) {
        fullScreenImageMessageId?.let { id -> messagesList.firstOrNull { it.id == id } }
    }
    if (fullScreenMsg != null && !fullScreenMsg.deleted) {
        val isPrivatePhoto = fullScreenMsg.messageType == "private_image"
        val isPrivateOpened = isPrivatePhoto && (
            fullScreenMsg.mediaName == "opened" ||
                (fullScreenMsg.senderId != myUid && fullScreenMsg.mediaBase64.isNullOrBlank() && fullScreenMsg.localMediaPath.isNullOrBlank())
            )
        val localPhotoFile = remember(fullScreenMsg.localMediaPath) {
            fullScreenMsg.localMediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        }
        val mediaVal = if (!fullScreenMsg.mediaClearedLocally && !isPrivateOpened) fullScreenMsg.mediaBase64 else null
        if (!isPrivateOpened && (localPhotoFile != null || !mediaVal.isNullOrBlank())) {
            FullScreenImageViewer(
                payload = FullScreenImagePayload(
                    title = if (fullScreenMsg.senderId == myUid) {
                        "You"
                    } else {
                        profileByUid[fullScreenMsg.senderId]?.displayName?.takeIf { it.isNotBlank() }
                            ?: fullScreenMsg.senderName
                    },
                    subtitle = formatFullViewerTimestamp(fullScreenMsg.createdAt),
                    caption = fullScreenMsg.text,
                    localFile = localPhotoFile,
                    mediaValue = mediaVal,
                    fileName = fullScreenMsg.mediaName,
                    reactions = if (isPrivatePhoto) emptyMap() else fullScreenMsg.reactions,
                    myUid = myUid,
                    canReact = !isPrivatePhoto && !disallowEmojiReactions,
                    isPrivateView = isPrivatePhoto,
                    showPrivateInfoOnOpen = isPrivatePhoto && fullScreenMsg.senderId != myUid,
                    onPrivateViewClosed = if (isPrivatePhoto) {
                        { viewModel.markPrivatePhotoOpened(conversation.id, fullScreenMsg) }
                    } else null,
                    onReact = if (isPrivatePhoto) null else ({ emoji -> viewModel.reactToMessage(conversation.id, fullScreenMsg, emoji) }),
                    onSaveToDevice = if (isPrivatePhoto) null else ({ saveChatImageToDevice(fullScreenMsg) }),
                    onForward = if (isPrivatePhoto) null else ({ forwardMessage = fullScreenMsg })
                ),
                onDismiss = { fullScreenImageMessageId = null }
            )
        }
    }

    // Delete message confirmation dialog (Sender: Cancel / Delete for me / Delete for everyone; Receiver: Cancel / Delete for me)
    deleteDialogMessage?.let { msgToDelete ->
        val isMineDelete = msgToDelete.senderId == myUid
        AlertDialog(
            onDismissRequest = { deleteDialogMessage = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = {
                Text(
                    text = if (isMineDelete) "Delete message?" else "Delete for me?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isMineDelete) {
                            "Choose whether to remove this message only on this device, or permanently delete it for everyone from UChat servers."
                        } else {
                            "This message will be cleared from this device only. Other participants will still see it."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    if (isMineDelete) {
                        Button(
                            onClick = {
                                viewModel.deleteMessage(conversation.id, msgToDelete.id)
                                deleteDialogMessage = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("delete_for_everyone_button")
                        ) {
                            Text("Delete for everyone", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.deleteMessageForMe(msgToDelete.id)
                            undoDeleteTargetId = msgToDelete.id
                            deleteDialogMessage = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("delete_for_me_button")
                    ) {
                        Text(
                            text = "Delete for me",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(
                        onClick = { deleteDialogMessage = null },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("delete_cancel_button")
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {}
        )
    }

    // WhatsApp-style multi-image preview & editor (up to 5 photos, no HD/Sticker/AI buttons)
    if (pendingEditorUris.isNotEmpty()) {
        MediaEditorOverlay(
            initialUris = pendingEditorUris,
            recipientLabel = if (isSelfChat) "Me (You)" else liveChatTitle,
            allowPrivateView = true,
            onAddMoreClick = if (pendingEditorUris.size < 5) {
                { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            } else null,
            onRemoveUri = { removed -> pendingEditorUris = pendingEditorUris.filterNot { it == removed } },
            onSaveMessage = { msg -> viewModel.showStatus(msg) },
            onDismiss = { pendingEditorUris = emptyList() },
            onSend = { outputs ->
                pendingEditorUris = emptyList()
                val targetReply = replyTarget
                replyTarget = null
                outputs.forEachIndexed { idx, edited ->
                    viewModel.sendMessage(
                        conversation = conversation,
                        messageType = if (edited.isPrivateView) "private_image" else "image",
                        text = edited.caption,
                        mediaBase64 = edited.base64Jpeg,
                        mediaName = if (edited.isPrivateView) "private_view" else null,
                        replyTo = if (idx == 0) targetReply else null
                    )
                }
                if (outputs.isNotEmpty()) {
                    UChatSoundEffects.playMessageSend(context)
                }
            }
        )
    }

    // Full-screen Video Preview & Complete-Duration 3-Minute Trimmer
    pendingVideoPreviewUri?.let { selectedVideoUri ->
        com.example.ui.components.VideoPreviewTrimmerOverlay(
            videoUri = selectedVideoUri,
            recipientLabel = if (isSelfChat) "Me (You)" else liveChatTitle,
            canFormatRichText = canFormatRichText,
            onDismiss = { pendingVideoPreviewUri = null },
            onSend = { caption, trimStartMs, trimEndMs ->
                pendingVideoPreviewUri = null
                val targetReply = replyTarget
                replyTarget = null
                viewModel.sendVideoMessage(
                    conversation = conversation,
                    videoUri = selectedVideoUri,
                    caption = caption,
                    replyTo = targetReply,
                    trimStartMs = trimStartMs,
                    trimEndMs = trimEndMs
                )
                UChatSoundEffects.playMessageSend(context)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleItem(
    message: ChatMessage,
    isMine: Boolean,
    isGroup: Boolean,
    isSelfChat: Boolean,
    senderIsVerified: Boolean = false,
    contactAvatarBase64: String? = null,
    showReadReceipts: Boolean,
    playbackState: VoicePlaybackState,
    customOutgoingBubble: Color? = null,
    customOutgoingBubbleEnd: Color? = null,
    customIncomingBubble: Color? = null,
    customIncomingBubbleEnd: Color? = null,
    customOutgoingText: Color? = null,
    customIncomingText: Color? = null,
    onPlayVoice: () -> Unit,
    onCycleSpeed: () -> Unit,
    onRetrySend: () -> Unit,
    onRedownloadMedia: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenDocument: (File, String) -> Unit,
    onOpenImage: () -> Unit,
    onPlayVideo: (File) -> Unit,
    onDownloadVideo: () -> Unit,
    onCancelVideoTransfer: () -> Unit,
    onRetryVideoUpload: () -> Unit,
    onFetchVideoSize: (String) -> Unit,
    onLongPress: () -> Unit
) {
    val extended = LocalUChatColors.current
    val bubbleColor = if (isMine) {
        customOutgoingBubble ?: extended.outgoingBubble
    } else {
        customIncomingBubble ?: extended.incomingBubble
    }
    val bubbleEndColor = if (isMine) customOutgoingBubbleEnd else customIncomingBubbleEnd
    val bubbleGradientBrush = remember(bubbleColor, bubbleEndColor) {
        if (bubbleEndColor != null) Brush.linearGradient(colors = listOf(bubbleColor, bubbleEndColor)) else null
    }
    val bubbleBorderColor = if (isMine) {
        customOutgoingBubble?.copy(alpha = 0.45f) ?: extended.outgoingBubbleBorder
    } else {
        customIncomingBubble?.copy(alpha = 0.45f) ?: extended.incomingBubbleBorder
    }
    val bubbleTextColor = if (isMine) {
        customOutgoingText ?: extended.onOutgoingBubble
    } else {
        customIncomingText ?: extended.onIncomingBubble
    }
    val bubbleSubtleSurface = if (extended.isDarkTheme) {
        Color.Black.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    }
    val cornerRadiusDp by UChatUiPreferences.bubbleCornerDp.collectAsStateWithLifecycle()
    val tailCorner = (cornerRadiusDp / 4).coerceIn(3, 6).dp
    val bubbleShape = RoundedCornerShape(
        topStart = cornerRadiusDp.dp,
        topEnd = cornerRadiusDp.dp,
        bottomStart = if (isMine) cornerRadiusDp.dp else tailCorner,
        bottomEnd = if (isMine) tailCorner else cornerRadiusDp.dp
    )

    val resolvedSticker = remember(message.messageType, message.text, message.deleted) {
        if (message.messageType == "sticker" && !message.deleted) {
            UChatStickerPack.findById(message.text)
        } else {
            null
        }
    }

    val resolvedAnimatedEmoji = remember(message.messageType, message.mediaName, message.text, message.deleted) {
        if (message.messageType == "animated_emoji" && !message.deleted) {
            UChatAnimatedEmojiPacks.findByIdOrEmoji(message.mediaName)
                ?: UChatAnimatedEmojiPacks.findByIdOrEmoji(message.text)
        } else {
            null
        }
    }

    val isKlipySticker = remember(message.messageType, message.mediaBase64, message.deleted) {
        message.messageType == "klipy_sticker" && !message.deleted &&
            !message.mediaBase64.isNullOrBlank() &&
            (message.mediaBase64.startsWith("https://") || message.mediaBase64.startsWith("http://"))
    }
    val isKlipyGif = remember(message.messageType, message.mediaBase64, message.deleted) {
        message.messageType == "gif" && !message.deleted &&
            !message.mediaBase64.isNullOrBlank() &&
            (message.mediaBase64.startsWith("https://") || message.mediaBase64.startsWith("http://"))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        if (resolvedSticker != null || resolvedAnimatedEmoji != null || isKlipySticker || isKlipyGif) {
            val isPineappleSticker = resolvedSticker is ChatSticker.AnimatedPineappleSticker
            var stickerBurstTick by remember(message.id) { mutableIntStateOf(0) }
            // WhatsApp & Telegram-style borderless transparent sticker, GIF, or animated emoji
            Column(
                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                modifier = Modifier
                    .widthIn(max = if (isKlipyGif) 252.dp else 224.dp)
                    .zIndex(if (isPineappleSticker && stickerBurstTick > 0) 6f else 0f)
                    .graphicsLayer { clip = false }
                    .combinedClickable(
                        onClick = {
                            if (isPineappleSticker) {
                                stickerBurstTick++
                            } else if (isKlipyGif) {
                                onOpenImage()
                            }
                        },
                        onLongClick = onLongPress
                    )
                    .testTag("message_bubble_${message.id}")
            ) {
                if (isGroup && !isMine) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(50),
                        shadowElevation = if (!extended.isDarkTheme) 1.dp else 0.dp,
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (senderIsVerified) {
                                Spacer(Modifier.width(4.dp))
                                VerifiedBlueBadge(size = 13.dp)
                            }
                        }
                    }
                }

                if (message.forwarded) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Text(
                            text = "Forwarded",
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                        )
                    }
                }

                if (!message.replyToText.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = if (!extended.isDarkTheme) 1.dp else 0.dp,
                        modifier = Modifier
                            .widthIn(max = 210.dp)
                            .padding(bottom = 4.dp)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(26.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                            )
                            Spacer(Modifier.width(7.dp))
                            Column {
                                Text(
                                    text = message.replyToSender ?: "Reply",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stripRichFormatting(message.replyToText),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (resolvedSticker != null) {
                    StickerArtwork(
                        sticker = resolvedSticker,
                        burstSignal = stickerBurstTick,
                        modifier = Modifier
                            .size(168.dp)
                            .testTag("sticker_message_image_${resolvedSticker.id}")
                    )
                } else if (resolvedAnimatedEmoji != null) {
                    AnimatedEmojiGlyph(
                        item = resolvedAnimatedEmoji,
                        size = 128.dp,
                        modifier = Modifier
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("animated_emoji_message_${resolvedAnimatedEmoji.id}")
                    )
                } else if (isKlipySticker && !message.mediaBase64.isNullOrBlank()) {
                    KlipyAnimatedImage(
                        url = message.mediaBase64,
                        contentDescription = message.mediaName ?: "KLIPY sticker",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(168.dp)
                            .testTag("klipy_sticker_message_${message.id}")
                    )
                } else if (isKlipyGif && !message.mediaBase64.isNullOrBlank()) {
                    var gifRatio by remember(message.id, message.mediaBase64) { mutableFloatStateOf(1.35f) }
                    Box(
                        modifier = Modifier
                            .widthIn(min = 164.dp, max = 248.dp)
                            .heightIn(min = 100.dp, max = 236.dp)
                            .aspectRatio(gifRatio.coerceIn(0.68f, 1.85f), matchHeightConstraintsFirst = false)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                            .border(1.dp, bubbleBorderColor, RoundedCornerShape(16.dp))
                            .testTag("gif_message_card_${message.id}")
                    ) {
                        KlipyAnimatedImage(
                            url = message.mediaBase64,
                            contentDescription = message.mediaName ?: "GIF",
                            contentScale = ContentScale.Crop,
                            onSuccessRatio = { ratio -> gifRatio = ratio.coerceIn(0.68f, 1.85f) },
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.52f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(7.dp)
                        ) {
                            Text(
                                text = "GIF",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Floating translucent timestamp & ticks pill like WhatsApp / Telegram
                Surface(
                    color = Color.Black.copy(alpha = 0.56f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (message.starredBy.isNotEmpty()) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = "Starred",
                                tint = Color(0xFFFFB300),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = formatTimeOnly(message.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        if (isMine) {
                            if (message.syncStatus == "failed") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable(onClick = onRetrySend)
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = "Retry sending",
                                        tint = Color(0xFFFF6B6B),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = "Retry",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFF6B6B)
                                    )
                                }
                            } else {
                                MessageStatusTicks(
                                    deliveredCount = message.deliveredTo.size,
                                    readCount = message.readBy.size,
                                    showBlueRead = showReadReceipts,
                                    isSelfChat = isSelfChat,
                                    syncStatus = message.syncStatus
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val localImageFile = remember(message.messageType, message.localMediaPath, message.deleted) {
                if (message.messageType == "image" && !message.deleted) {
                    message.localMediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
                } else {
                    null
                }
            }
            val availableImageMedia = remember(message.messageType, message.mediaBase64, message.mediaClearedLocally, message.deleted) {
                if (message.messageType == "image" && !message.deleted && !message.mediaClearedLocally && !message.mediaBase64.isNullOrBlank()) {
                    message.mediaBase64
                } else {
                    null
                }
            }
            val isWhatsAppImageBubble = message.messageType == "image" && !message.deleted &&
                (localImageFile != null || availableImageMedia != null)
            val isWhatsAppVideoBubble = message.messageType == "video" && !message.deleted
            val isWhatsAppMediaBubble = isWhatsAppImageBubble || isWhatsAppVideoBubble
            val isCaptionlessImage = isWhatsAppMediaBubble && message.text.isBlank()

            val hasVideoCaption = isWhatsAppVideoBubble && message.text.isNotBlank()
            Surface(
                color = if (bubbleGradientBrush != null) Color.Transparent else bubbleColor,
                shape = bubbleShape,
                shadowElevation = if (!extended.isDarkTheme) 1.5.dp else 0.dp,
                modifier = Modifier
                    .then(
                        if (hasVideoCaption) {
                            Modifier.width(276.dp)
                        } else {
                            Modifier.widthIn(min = if (isWhatsAppMediaBubble) 180.dp else 96.dp, max = if (isWhatsAppMediaBubble) 316.dp else 304.dp)
                        }
                    )
                    .then(
                        if (bubbleGradientBrush != null) Modifier.background(bubbleGradientBrush, bubbleShape)
                        else Modifier
                    )
                    .border(1.dp, bubbleBorderColor, bubbleShape)
                    .clip(bubbleShape)
                    .combinedClickable(onClick = {}, onLongClick = onLongPress)
                    .testTag("message_bubble_${message.id}")
            ) {
                Column(
                    modifier = if (isWhatsAppMediaBubble) {
                        Modifier.padding(4.dp)
                    } else {
                        Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
                    }
                ) {
                    if (isGroup && !isMine) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = if (isWhatsAppMediaBubble) Modifier.padding(horizontal = 8.dp, vertical = 3.dp) else Modifier
                        ) {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (senderIsVerified) {
                                Spacer(Modifier.width(4.dp))
                                VerifiedBlueBadge(size = 13.dp)
                            }
                        }
                        if (!isWhatsAppMediaBubble) Spacer(Modifier.height(2.dp))
                    }

                    if (message.forwarded && !message.deleted) {
                        Text(
                            text = "Forwarded",
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = if (isWhatsAppMediaBubble) Modifier.padding(horizontal = 8.dp, vertical = 2.dp) else Modifier
                        )
                        if (!isWhatsAppMediaBubble) Spacer(Modifier.height(3.dp))
                    }

                    // Reply quote box
                    if (!message.replyToText.isNullOrBlank() && !message.deleted) {
                        Surface(
                            color = bubbleSubtleSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = if (isWhatsAppMediaBubble) 4.dp else 0.dp,
                                    end = if (isWhatsAppMediaBubble) 4.dp else 0.dp,
                                    bottom = 6.dp
                                )
                        ) {
                            Row(modifier = Modifier.padding(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(28.dp)
                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = message.replyToSender ?: "Reply",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stripRichFormatting(message.replyToText),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Content by message type
                    if (message.deleted) {
                        Text(
                            text = "This message was deleted",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        when (message.messageType) {
                            "image" -> {
                                val isUrl = message.mediaBase64 != null &&
                                    (message.mediaBase64.startsWith("https://") || message.mediaBase64.startsWith("http://"))
                                if (isWhatsAppImageBubble) {
                                    AdaptiveBubbleImage(
                                        localFile = localImageFile,
                                        mediaValue = availableImageMedia,
                                        contentDescription = message.text.ifBlank { "Shared photo" },
                                        cornerRadius = 14.dp,
                                        onClick = onOpenImage,
                                        onLongClick = onLongPress,
                                        modifier = Modifier.testTag("chat_image_bubble_${message.id}"),
                                        overlayFooter = if (isCaptionlessImage) {
                                            {
                                                Row(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (message.starredBy.isNotEmpty()) {
                                                        Icon(
                                                            Icons.Filled.Star,
                                                            contentDescription = "Starred",
                                                            tint = Color(0xFFFFB300),
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = formatTime12Hour(message.createdAt),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White
                                                    )
                                                    if (isMine) {
                                                        if (message.syncStatus == "failed") {
                                                            Icon(
                                                                Icons.Filled.Refresh,
                                                                contentDescription = "Retry sending message",
                                                                tint = Color(0xFFFF6B6B),
                                                                modifier = Modifier
                                                                    .size(14.dp)
                                                                    .clickable(onClick = onRetrySend)
                                                            )
                                                        } else {
                                                            MessageStatusTicks(
                                                                deliveredCount = message.deliveredTo.size,
                                                                readCount = message.readBy.size,
                                                                showBlueRead = showReadReceipts,
                                                                isSelfChat = isSelfChat,
                                                                syncStatus = message.syncStatus
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                    if (message.text.isNotBlank()) {
                                        ExpandableLinkableText(
                                            rawText = message.text,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = bubbleTextColor,
                                            onOpenUrl = onOpenUrl,
                                            onLongPress = onLongPress,
                                            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 2.dp)
                                        )
                                    }
                                } else {
                                    ClearedMediaPlaceholder(
                                        label = "Photo cleared from device",
                                        canRedownload = isUrl,
                                        onRedownload = onRedownloadMedia
                                    )
                                    if (message.text.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        ExpandableLinkableText(
                                            rawText = message.text,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = bubbleTextColor,
                                            onOpenUrl = onOpenUrl,
                                            onLongPress = onLongPress
                                        )
                                    }
                                }
                            }
                            "private_image" -> {
                                val isOpened = message.mediaName == "opened" ||
                                    (!isMine && message.mediaBase64.isNullOrBlank() && message.localMediaPath.isNullOrBlank())
                                com.example.ui.components.PrivateViewPhotoBubble(
                                    isMine = isMine,
                                    isOpened = isOpened,
                                    contentColor = bubbleTextColor,
                                    subtleColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    onClick = onOpenImage
                                )
                            }
                            "video" -> {
                                VideoMessageBubble(
                                    message = message,
                                    isMine = isMine,
                                    cornerRadius = 14.dp,
                                    fillContainerWidth = message.text.isNotBlank(),
                                    overlayFooter = if (isCaptionlessImage) {
                                        {
                                            Row(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (message.starredBy.isNotEmpty()) {
                                                    Icon(
                                                        Icons.Filled.Star,
                                                        contentDescription = "Starred",
                                                        tint = Color(0xFFFFB300),
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                                Text(
                                                    text = formatTime12Hour(message.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White
                                                )
                                                if (isMine) {
                                                    if (message.syncStatus == "failed") {
                                                        Icon(
                                                            Icons.Filled.Refresh,
                                                            contentDescription = "Retry video upload",
                                                            tint = Color(0xFFFF6B6B),
                                                            modifier = Modifier
                                                                .size(14.dp)
                                                                .clickable(onClick = onRetryVideoUpload)
                                                        )
                                                    } else {
                                                        MessageStatusTicks(
                                                            deliveredCount = message.deliveredTo.size,
                                                            readCount = message.readBy.size,
                                                            showBlueRead = showReadReceipts,
                                                            isSelfChat = isSelfChat,
                                                            syncStatus = message.syncStatus
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    onPlayVideo = onPlayVideo,
                                    onDownloadVideo = onDownloadVideo,
                                    onCancelTransfer = onCancelVideoTransfer,
                                    onRetryUpload = onRetryVideoUpload,
                                    onFetchRemoteSize = onFetchVideoSize,
                                    onLongPress = onLongPress
                                )
                                if (message.text.isNotBlank()) {
                                    ExpandableLinkableText(
                                        rawText = message.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = bubbleTextColor,
                                        onOpenUrl = onOpenUrl,
                                        onLongPress = onLongPress,
                                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 2.dp)
                                    )
                                }
                            }
                            "voice" -> {
                                val localFile = remember(message.localMediaPath) {
                                    message.localMediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
                                }
                                val canRedownload = message.mediaBase64?.startsWith("http") == true
                                val active = playbackState.activeId == message.id
                                val playing = active && playbackState.playing
                                val progress = if (active) playbackState.progress else 0f
                                val durText = if (active) {
                                    formatDurationSec(playbackState.currentSec.toLong())
                                } else {
                                    formatDurationSec(message.mediaDurationSec ?: 0L)
                                }
                                if (localFile == null && message.mediaClearedLocally) {
                                    ClearedMediaPlaceholder(
                                        label = "Voice note cleared from device",
                                        canRedownload = canRedownload,
                                        onRedownload = onRedownloadMedia
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.widthIn(min = 210.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = CircleShape,
                                            modifier = Modifier.size(38.dp).clickable(onClick = onPlayVoice)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                    contentDescription = if (playing) "Pause voice note" else "Play voice note",
                                                    tint = MaterialTheme.colorScheme.onPrimary
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            AudioWaveformBars(
                                                amplitudes = message.waveform?.map { it.toInt() } ?: emptyList(),
                                                progress = progress,
                                                activeColor = MaterialTheme.colorScheme.primary,
                                                inactiveColor = bubbleTextColor.copy(alpha = 0.28f),
                                                modifier = Modifier.fillMaxWidth().height(26.dp)
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(durText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Surface(
                                                    color = bubbleSubtleSurface,
                                                    shape = RoundedCornerShape(50),
                                                    modifier = Modifier.clickable(onClick = onCycleSpeed)
                                                ) {
                                                    Text(
                                                        text = "${playbackState.speed}x",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            "document", "audio" -> {
                                val localFile = remember(message.localMediaPath) {
                                    message.localMediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
                                }
                                val canRedownload = message.mediaBase64?.startsWith("http") == true
                                val displayName = message.mediaName?.takeIf { it.isNotBlank() }
                                    ?: message.text.ifBlank { if (message.messageType == "audio") "Audio file" else "Document" }
                                val badge = AttachmentPolicy.fileBadgeLabel(displayName, message.messageType)
                                val badgeColor = badgeColorForExtension(badge)
                                val isAudioActive = message.messageType == "audio" && playbackState.activeId == message.id
                                val isAudioPlaying = isAudioActive && playbackState.playing

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .widthIn(min = 200.dp)
                                        .clickable {
                                            when {
                                                message.messageType == "audio" && localFile != null -> onPlayVoice()
                                                message.messageType == "document" && localFile != null -> onOpenDocument(localFile, displayName)
                                                localFile == null && canRedownload -> onRedownloadMedia()
                                            }
                                        }
                                ) {
                                    Surface(
                                        color = badgeColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        if (message.messageType == "audio" && localFile != null) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (isAudioPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                    contentDescription = if (isAudioPlaying) "Pause audio" else "Play audio",
                                                    tint = badgeColor,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        } else {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Icon(
                                                    imageVector = if (message.messageType == "audio") Icons.Filled.AudioFile else Icons.Filled.Description,
                                                    contentDescription = null,
                                                    tint = badgeColor,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeColor
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = bubbleTextColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sizeLabel = when {
                                            message.messageType == "audio" && isAudioPlaying ->
                                                "Playing $badge • ${formatDurationSec(playbackState.currentSec.toLong())}"
                                            message.messageType == "audio" && localFile != null ->
                                                "$badge • ${MediaUtils.formatBytes(localFile.length())} • Tap to play"
                                            localFile != null ->
                                                "$badge • ${MediaUtils.formatBytes(localFile.length())} • Tap to open"
                                            message.mediaClearedLocally && canRedownload ->
                                                "$badge • Cleared • Tap to download"
                                            message.mediaClearedLocally ->
                                                "$badge • Removed from device"
                                            canRedownload ->
                                                "$badge • Tap to download"
                                            else ->
                                                "$badge attachment"
                                        }
                                        Text(
                                            text = sizeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            "location" -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable {
                                        if (message.latitude != null && message.longitude != null) {
                                            onOpenUrl("https://maps.google.com/?q=${message.latitude},${message.longitude}")
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("Shared GPS Location", style = MaterialTheme.typography.titleSmall, color = bubbleTextColor)
                                        Text(
                                            text = "${String.format("%.4f", message.latitude ?: 0.0)}, ${String.format("%.4f", message.longitude ?: 0.0)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            "contact" -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    UserAvatar(
                                        name = message.contactName ?: "U",
                                        avatarBase64 = contactAvatarBase64,
                                        size = 38.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(message.contactName ?: "UChat Contact", style = MaterialTheme.typography.titleSmall, color = bubbleTextColor)
                                        Text("@${message.contactUsername ?: ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            else -> {
                                ExpandableLinkableText(
                                    rawText = message.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = bubbleTextColor,
                                    onOpenUrl = onOpenUrl,
                                    onLongPress = onLongPress
                                )
                            }
                        }
                    }

                    if (!isCaptionlessImage) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .align(Alignment.End)
                                .then(
                                    if (isWhatsAppMediaBubble) {
                                        Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp)
                                    } else {
                                        Modifier
                                    }
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (message.starredBy.isNotEmpty()) {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = "Starred",
                                    tint = Color(0xFFFFB300),
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            if (message.edited && !message.deleted) {
                                Text("edited", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = formatTime12Hour(message.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isMine && !message.deleted) {
                                if (message.syncStatus == "failed") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable(onClick = onRetrySend)
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Refresh,
                                            contentDescription = "Retry sending message",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            text = "Retry",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                } else {
                                    MessageStatusTicks(
                                        deliveredCount = message.deliveredTo.size,
                                        readCount = message.readBy.size,
                                        showBlueRead = showReadReceipts,
                                        isSelfChat = isSelfChat,
                                        syncStatus = message.syncStatus
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Reactions badge strip
        if (message.reactions.isNotEmpty() && !message.deleted) {
            val grouped = message.reactions.values.groupingBy { it }.eachCount()
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(50),
                shadowElevation = if (!extended.isDarkTheme) 1.5.dp else 0.dp,
                modifier = Modifier
                    .padding(top = 3.dp, start = 8.dp, end = 8.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    grouped.forEach { (emoji, count) ->
                        val specialDef = com.example.ui.components.SpecialEmojiCatalog.findByToken(emoji)
                        if (specialDef != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                com.example.ui.components.SpecialAnimatedEmoji(
                                    def = specialDef,
                                    size = 18.dp
                                )
                                if (count > 1) {
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = if (count > 1) "$emoji $count" else emoji,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClearedMediaPlaceholder(
    label: String,
    canRedownload: Boolean,
    onRedownload: () -> Unit
) {
    val isDark = LocalUChatColors.current.isDarkTheme
    Surface(
        color = if (isDark) Color.Black.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (canRedownload) Modifier.clickable(onClick = onRedownload) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (canRedownload) Icons.Filled.CloudDownload else Icons.Filled.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (canRedownload) {
                    Text(
                        text = "Tap to download again",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceRecorderComposerBar(
    recState: com.example.media.VoiceRecordingState,
    playbackState: VoicePlaybackState,
    onTogglePauseResume: () -> Unit,
    onStopToPreview: () -> Unit,
    onPlayPreview: () -> Unit,
    onCancel: () -> Unit,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onCancel, modifier = Modifier.testTag("voice_cancel_button")) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Cancel voice recording", tint = MaterialTheme.colorScheme.error)
        }
        if (recState.recording) {
            IconButton(onClick = onTogglePauseResume, modifier = Modifier.testTag("voice_pause_resume_button")) {
                Icon(
                    imageVector = if (recState.paused) Icons.Filled.Mic else Icons.Filled.Pause,
                    contentDescription = if (recState.paused) "Resume recording" else "Pause recording",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onStopToPreview, modifier = Modifier.testTag("voice_stop_preview_button")) {
                Icon(Icons.Filled.Stop, contentDescription = "Preview voice message", tint = MaterialTheme.colorScheme.onSurface)
            }
        } else {
            val previewPlaying = playbackState.activeId == "voice_preview" && playbackState.playing
            IconButton(onClick = onPlayPreview, modifier = Modifier.testTag("voice_preview_play_button")) {
                Icon(
                    imageVector = if (previewPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = "Play voice preview",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
            AudioWaveformBars(
                amplitudes = recState.waveform,
                progress = if (recState.previewReady && playbackState.activeId == "voice_preview") playbackState.progress else 1f,
                activeColor = if (recState.recording && !recState.paused) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth().height(24.dp)
            )
            Text(
                text = when {
                    recState.previewReady -> "Preview • ${formatDurationSec(recState.durationSec.toLong())}"
                    recState.paused -> "Paused • ${formatDurationSec(recState.durationSec.toLong())}"
                    else -> "Recording • ${formatDurationSec(recState.durationSec.toLong())}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = CircleShape,
            modifier = Modifier.size(46.dp).clickable(onClick = onSend).testTag("voice_send_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send voice message", tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
private fun AttachmentTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Surface(
            color = tint.copy(alpha = 0.18f),
            shape = CircleShape,
            modifier = Modifier.size(54.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun MessageActionOption(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupInfoBottomSheet(
    conversation: Conversation,
    myUid: String,
    allProfiles: List<UserProfile>,
    profileByUid: Map<String, UserProfile> = emptyMap(),
    onDismiss: () -> Unit,
    onSave: (String, String, List<String>, List<String>, Map<String, String>, Map<String, String>) -> Unit
) {
    val isAdmin = myUid in conversation.adminUids
    var title by remember { mutableStateOf(conversation.title) }
    var description by remember { mutableStateOf(conversation.description) }
    var members by remember { mutableStateOf(conversation.memberUids) }
    var admins by remember { mutableStateOf(conversation.adminUids) }
    var names by remember { mutableStateOf(conversation.memberNames) }
    var usernames by remember { mutableStateOf(conversation.memberUsernames) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .safeNavAndImePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Group Info", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { if (isAdmin) title = it.take(80) },
                enabled = isAdmin,
                label = { Text("Group name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { if (isAdmin) description = it.take(300) },
                enabled = isAdmin,
                label = { Text("Group description") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Members (${members.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                items(members.size) { idx ->
                    val uid = members[idx]
                    val name = names[uid] ?: "UChat User"
                    val uname = usernames[uid] ?: ""
                    val memberIsAdmin = uid in admins
                    val memberProfile = profileByUid[uid]
                    val memberAvatar = if (uid == myUid || memberProfile?.showProfilePhoto != false) {
                        memberProfile?.avatarBase64
                    } else {
                        null
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = name,
                            avatarBase64 = memberAvatar,
                            size = 36.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (memberIsAdmin) "@$uname • Admin" else "@$uname",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (memberIsAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isAdmin && uid != myUid) {
                            TextButton(onClick = {
                                members = members.filterNot { it == uid }
                                admins = admins.filterNot { it == uid }
                            }) {
                                Text("Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            if (isAdmin) {
                val addable = allProfiles.filter { it.userId !in members }
                if (addable.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Add member", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        addable.take(3).forEach { candidate ->
                            TextButton(onClick = {
                                members = (members + candidate.userId).distinct()
                                names = names + (candidate.userId to candidate.displayName)
                                usernames = usernames + (candidate.userId to candidate.username)
                            }) {
                                Text("+ ${candidate.displayName.take(14)}")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Group Calling Note: Large multi-party audio/video rooms require a WebRTC SFU room session. One-to-one audio and video calls work directly in UChat via Cloudflare Realtime.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { onSave(title, description, members, admins, names, usernames) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Group Changes")
                }
            }
        }
    }
}

@Composable
private fun ChatE2eeNoticeBanner(
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .widthIn(max = 340.dp)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("chat_e2ee_top_notice")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "End-to-end encrypted",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "Messages are end to end encrypted. Only people in this chat can read, listen and share.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ChatDisappearingNoticePill(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("chat_disappearing_notice_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Timer,
                contentDescription = "Disappearing messages active",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Disappearing messages on • $label",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ChatGlassMenuItem(
    label: String,
    icon: ImageVector,
    textColor: Color,
    iconColor: Color,
    fontWeight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            color = textColor,
            fontSize = 15.sp,
            fontWeight = fontWeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
