package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.AppTimestamp
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import com.example.data.security.E2eeCryptoManager
import com.example.media.MediaUtils
import com.example.media.VoicePlaybackManager
import com.example.ui.components.FullScreenImagePayload
import com.example.ui.components.FullScreenImageViewer
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.components.formatDurationSec
import com.example.ui.components.formatFullViewerTimestamp
import com.example.ui.components.stripRichFormatting
import com.example.viewmodel.UChatViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LINK_EXTRACT_REGEX = Regex(
    pattern = """(https?://[^\s<>"]+|www\.[^\s<>"]+)""",
    option = RegexOption.IGNORE_CASE
)

private data class SharedLinkItem(
    val messageId: String,
    val url: String,
    val host: String,
    val snippet: String,
    val timestamp: AppTimestamp?
)

private enum class ContactInfoTab { MEDIA, LINKS }
private enum class MediaSubFilter { ALL, PHOTOS, AUDIO, FILES }

@Composable
fun ChatContactInfoScreen(
    conversation: Conversation,
    peerProfile: UserProfile,
    displayTitle: String,
    isSelfChat: Boolean,
    isServiceChat: Boolean,
    hidePeerPresenceAndCalls: Boolean,
    messages: List<ChatMessage>,
    allConversations: List<Conversation>,
    profileByUid: Map<String, UserProfile>,
    presenceNowMs: Long,
    voicePlayer: VoicePlaybackManager,
    viewModel: UChatViewModel,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val myUid = viewModel.currentUserId
    val chatPrefs by viewModel.chatPrefsState.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val playState by voicePlayer.state.collectAsStateWithLifecycle()

    val isMuted = chatPrefs[conversation.id]?.muted == true
    val isBlocked = remember(blockedUsers, peerProfile.userId) {
        blockedUsers.any { it.blockedUid == peerProfile.userId }
    }
    val canCallPeer = !isSelfChat && !hidePeerPresenceAndCalls && conversation.kind == "direct" && peerProfile.userId.isNotBlank()
    val peerHasVerifiedBadge = !isSelfChat && (isServiceChat || peerProfile.hasVerifiedBadge())

    val visibleAvatar = when {
        isServiceChat -> UserProfile.SERVICE_NOTIFICATION_AVATAR_MARKER
        isSelfChat -> peerProfile.avatarBase64
        peerProfile.showProfilePhoto -> peerProfile.avatarBase64
        else -> null
    }

    // Last seen strictly respects privacy ("if allowed to everyone can see")
    val lastSeenLabel = remember(peerProfile, isSelfChat, hidePeerPresenceAndCalls, presenceNowMs) {
        when {
            isServiceChat -> "Official UChat notification"
            isSelfChat -> "Saved messages"
            hidePeerPresenceAndCalls -> ""
            peerProfile.isCurrentlyOnline(presenceNowMs) && peerProfile.showOnline -> "online"
            peerProfile.showLastSeen && peerProfile.lastSeen != null ->
                "last seen ${formatContactLastSeen(peerProfile.lastSeen)}"
            else -> ""
        }
    }

    val cleanUsername = remember(peerProfile.username, conversation, myUid, profileByUid) {
        peerProfile.username.trim().removePrefix("@").ifBlank {
            conversation.peerUsername(myUid, profileByUid).trim().removePrefix("@")
        }
    }

    // Shared Media (Photos, Audio/Voice, Files/Documents) & Links from this chat
    val photoMessages = remember(messages) {
        messages.filter { !it.deleted && it.messageType == "image" }.reversed()
    }
    val audioMessages = remember(messages) {
        messages.filter { !it.deleted && (it.messageType == "audio" || it.messageType == "voice") }.reversed()
    }
    val fileMessages = remember(messages) {
        messages.filter { !it.deleted && it.messageType == "document" }.reversed()
    }
    val totalMediaCount = photoMessages.size + audioMessages.size + fileMessages.size

    val sharedLinks = remember(messages) {
        buildList {
            for (msg in messages.asReversed()) {
                if (msg.deleted || msg.text.isBlank()) continue
                val clean = stripRichFormatting(msg.text)
                val matches = LINK_EXTRACT_REGEX.findAll(clean).toList()
                for (m in matches) {
                    val rawUrl = m.value.trimEnd('.', ',', ')', ']', ';', '!', '?')
                    val fullUrl = if (rawUrl.startsWith("http://", ignoreCase = true) ||
                        rawUrl.startsWith("https://", ignoreCase = true)
                    ) rawUrl else "https://$rawUrl"
                    val host = runCatching {
                        Uri.parse(fullUrl).host?.removePrefix("www.").orEmpty()
                    }.getOrDefault("").ifBlank { rawUrl.take(32) }
                    val snippet = clean.replace(rawUrl, "").trim().ifBlank { host }
                    add(
                        SharedLinkItem(
                            messageId = "${msg.id}_${m.range.first}",
                            url = fullUrl,
                            host = host,
                            snippet = snippet.take(180),
                            timestamp = msg.createdAt
                        )
                    )
                }
            }
        }
    }

    var selectedTab by remember(totalMediaCount, sharedLinks.size) {
        mutableStateOf(
            if (totalMediaCount == 0 && sharedLinks.isNotEmpty()) ContactInfoTab.LINKS
            else ContactInfoTab.MEDIA
        )
    }
    var mediaFilter by remember { mutableStateOf(MediaSubFilter.ALL) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showShareContactDialog by remember { mutableStateOf(false) }
    var showBlockConfirmDialog by remember { mutableStateOf(false) }
    var showDeleteContactDialog by remember { mutableStateOf(false) }
    var showEncryptionKeyDialog by remember { mutableStateOf(false) }
    var fullScreenPayload by remember { mutableStateOf<FullScreenImagePayload?>(null) }

    var disappearingSeconds by remember(conversation.id) {
        mutableLongStateOf(viewModel.getDisappearingTimerSeconds(conversation.id))
    }

    val heroGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF42B5B2),
            Color(0xFF399FC4),
            Color(0xFF3282CF),
            Color(0xFF2B6EC2)
        )
    )
    val pageBackground = Color(0xFF000000)
    val cardBackground = Color(0xFF14161A)
    val cardBorder = Color.White.copy(alpha = 0.06f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
            .testTag("chat_contact_info_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // 1. Full-bleed Telegram-inspired Hero Section
            item(key = "contact_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroGradient)
                ) {
                    // If user has a real profile photo, render a subtle atmospheric full-bleed backdrop + clear hero avatar
                    val hasRealPhoto = !visibleAvatar.isNullOrBlank() &&
                        visibleAvatar != UserProfile.SERVICE_NOTIFICATION_AVATAR_MARKER
                    val decodedHeroBitmap = remember(visibleAvatar, hasRealPhoto) {
                        if (hasRealPhoto && !visibleAvatar!!.startsWith("http")) {
                            MediaUtils.decodeBase64ToImageBitmap(visibleAvatar)
                        } else null
                    }

                    if (hasRealPhoto) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable {
                                    fullScreenPayload = FullScreenImagePayload(
                                        title = displayTitle,
                                        subtitle = if (cleanUsername.isNotBlank()) "@$cleanUsername" else "",
                                        mediaValue = visibleAvatar
                                    )
                                }
                        ) {
                            if (visibleAvatar!!.startsWith("http")) {
                                AsyncImage(
                                    model = visibleAvatar,
                                    contentDescription = "$displayTitle profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (decodedHeroBitmap != null) {
                                Image(
                                    bitmap = decodedHeroBitmap,
                                    contentDescription = "$displayTitle profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            // Gradient scrim for guaranteed white-text legibility at top & bottom
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.30f),
                                                Color.Transparent,
                                                Color.Black.copy(alpha = 0.58f),
                                                Color(0xFF1A4E8A).copy(alpha = 0.88f)
                                            )
                                        )
                                    )
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        // Top Back + 3-Dot Overflow Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.28f))
                                    .testTag("contact_info_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to chat",
                                    tint = Color.White
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.28f))
                                        .testTag("contact_info_more_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = "More contact options",
                                        tint = Color.White
                                    )
                                }

                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("Disappearing messages")
                                                if (disappearingSeconds > 0L) {
                                                    Text(
                                                        text = formatDisappearingLabel(disappearingSeconds),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Timer, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showDisappearingDialog = true
                                        },
                                        modifier = Modifier.testTag("contact_menu_disappearing")
                                    )
                                    if (!isSelfChat && !isServiceChat) {
                                        DropdownMenuItem(
                                            text = { Text("Share contact") },
                                            leadingIcon = {
                                                Icon(Icons.Filled.Share, contentDescription = null)
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                showShareContactDialog = true
                                            },
                                            modifier = Modifier.testTag("contact_menu_share")
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (isBlocked) "Unblock user" else "Block user",
                                                    color = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Filled.Block,
                                                    contentDescription = null,
                                                    tint = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                showBlockConfirmDialog = true
                                            },
                                            modifier = Modifier.testTag("contact_menu_block")
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Delete contact",
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Filled.PersonRemove,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                showDeleteContactDialog = true
                                            },
                                            modifier = Modifier.testTag("contact_menu_delete")
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Encryption key") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Key, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showEncryptionKeyDialog = true
                                        },
                                        modifier = Modifier.testTag("contact_menu_encryption")
                                    )
                                }
                            }
                        }

                        // Large Centered Avatar Area
                        Spacer(Modifier.height(if (hasRealPhoto) 150.dp else 14.dp))
                        if (!hasRealPhoto) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                UserAvatar(
                                    name = displayTitle,
                                    avatarBase64 = visibleAvatar,
                                    size = 148.dp,
                                    isSelfChat = isSelfChat,
                                    isServiceNotification = isServiceChat
                                )
                            }
                            Spacer(Modifier.height(22.dp))
                        }

                        // Contact Name + Verified Badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = displayTitle,
                                color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (peerHasVerifiedBadge) {
                                Spacer(Modifier.width(6.dp))
                                VerifiedBlueBadge(size = 20.dp)
                            }
                        }

                        if (lastSeenLabel.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = lastSeenLabel,
                                color = Color.White.copy(alpha = 0.84f),
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        // 4 Quick Action Glass Tiles: Message, Mute, Call, Video
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroActionTile(
                                icon = Icons.Filled.ChatBubble,
                                label = "Message",
                                onClick = onDismiss,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("contact_action_message")
                            )
                            HeroActionTile(
                                icon = if (isMuted) Icons.Filled.NotificationsOff else Icons.Filled.Notifications,
                                label = if (isMuted) "Unmute" else "Mute",
                                onClick = { viewModel.toggleMute(conversation.id, isMuted) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("contact_action_mute")
                            )
                            if (canCallPeer) {
                                HeroActionTile(
                                    icon = Icons.Filled.Call,
                                    label = "Call",
                                    onClick = {
                                        viewModel.initiateCall(peerProfile, "audio")
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("contact_action_call")
                                )
                                HeroActionTile(
                                    icon = Icons.Filled.Videocam,
                                    label = "Video",
                                    onClick = {
                                        viewModel.initiateCall(peerProfile, "video")
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("contact_action_video")
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }

            // 2. Username & Info Card (replaces mobile number with @username)
            item(key = "username_card") {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val shownHandle = when {
                            isServiceChat -> "@uchat_service"
                            cleanUsername.isNotBlank() -> "@$cleanUsername"
                            else -> "No username"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = cleanUsername.isNotBlank() || isServiceChat) {
                                    copyToClipboard(context, "Username", shownHandle)
                                    viewModel.showStatus("Copied $shownHandle")
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                                .testTag("contact_username_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = shownHandle,
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Username",
                                    color = Color(0xFF8A919C),
                                    fontSize = 13.sp
                                )
                            }
                            if (cleanUsername.isNotBlank() || isServiceChat) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy username",
                                    tint = Color(0xFF7B8594),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (!isSelfChat && peerProfile.showAbout && peerProfile.about.isNotBlank()) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.06f),
                                modifier = Modifier.padding(horizontal = 18.dp)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp)
                            ) {
                                Text(
                                    text = peerProfile.about,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    lineHeight = 21.sp
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Bio",
                                    color = Color(0xFF8A919C),
                                    fontSize = 13.sp
                                )
                            }
                        }

                        if (disappearingSeconds > 0L) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.06f),
                                modifier = Modifier.padding(horizontal = 18.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showDisappearingDialog = true }
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = Color(0xFF5EB5F7),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Disappearing messages: ${formatDisappearingLabel(disappearingSeconds)}",
                                    color = Color(0xFF5EB5F7),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // 3. Centered Pill Switcher: Media & Links
            item(key = "media_links_tabs") {
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionPillTab(
                        label = if (totalMediaCount > 0) "Media ($totalMediaCount)" else "Media",
                        selected = selectedTab == ContactInfoTab.MEDIA,
                        onClick = { selectedTab = ContactInfoTab.MEDIA },
                        modifier = Modifier.testTag("contact_tab_media")
                    )
                    Spacer(Modifier.width(10.dp))
                    SectionPillTab(
                        label = if (sharedLinks.isNotEmpty()) "Links (${sharedLinks.size})" else "Links",
                        selected = selectedTab == ContactInfoTab.LINKS,
                        onClick = { selectedTab = ContactInfoTab.LINKS },
                        modifier = Modifier.testTag("contact_tab_links")
                    )
                }
                Spacer(Modifier.height(14.dp))
            }

            // 4. Tab Content: Media (Photos, Audio, Files) OR Links
            if (selectedTab == ContactInfoTab.MEDIA) {
                item(key = "media_sub_filters") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            MediaFilterChip(
                                label = "All ($totalMediaCount)",
                                selected = mediaFilter == MediaSubFilter.ALL,
                                onClick = { mediaFilter = MediaSubFilter.ALL }
                            )
                        }
                        item {
                            MediaFilterChip(
                                label = "Photos (${photoMessages.size})",
                                selected = mediaFilter == MediaSubFilter.PHOTOS,
                                onClick = { mediaFilter = MediaSubFilter.PHOTOS }
                            )
                        }
                        item {
                            MediaFilterChip(
                                label = "Audio (${audioMessages.size})",
                                selected = mediaFilter == MediaSubFilter.AUDIO,
                                onClick = { mediaFilter = MediaSubFilter.AUDIO }
                            )
                        }
                        item {
                            MediaFilterChip(
                                label = "Files (${fileMessages.size})",
                                selected = mediaFilter == MediaSubFilter.FILES,
                                onClick = { mediaFilter = MediaSubFilter.FILES }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                val showPhotos = (mediaFilter == MediaSubFilter.ALL || mediaFilter == MediaSubFilter.PHOTOS) && photoMessages.isNotEmpty()
                val showAudio = (mediaFilter == MediaSubFilter.ALL || mediaFilter == MediaSubFilter.AUDIO) && audioMessages.isNotEmpty()
                val showFiles = (mediaFilter == MediaSubFilter.ALL || mediaFilter == MediaSubFilter.FILES) && fileMessages.isNotEmpty()

                if (!showPhotos && !showAudio && !showFiles) {
                    item(key = "media_empty") {
                        ContactInfoEmptyCard(
                            icon = Icons.Filled.PermMedia,
                            title = "No shared media yet",
                            subtitle = "Photos, audio tracks, voice messages, and files shared in this chat will appear here."
                        )
                    }
                } else {
                    if (showPhotos) {
                        item(key = "photos_header") {
                            SectionSubHeader("Photos (${photoMessages.size})")
                        }
                        val photoRows = photoMessages.chunked(3)
                        items(photoRows, key = { row -> "photo_row_${row.first().id}" }) { rowMsgs ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowMsgs.forEach { photoMsg ->
                                    SharedPhotoTile(
                                        msg = photoMsg,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            val localFile = photoMsg.localMediaPath?.let { File(it) }
                                                ?.takeIf { it.exists() && it.length() > 0L }
                                            fullScreenPayload = FullScreenImagePayload(
                                                title = if (photoMsg.senderId == myUid) "You" else displayTitle,
                                                subtitle = formatFullViewerTimestamp(photoMsg.createdAt),
                                                caption = stripRichFormatting(photoMsg.text),
                                                localFile = localFile,
                                                mediaValue = photoMsg.mediaBase64,
                                                fileName = photoMsg.mediaName
                                            )
                                        }
                                    )
                                }
                                repeat(3 - rowMsgs.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        item(key = "photos_spacer") { Spacer(Modifier.height(12.dp)) }
                    }

                    if (showAudio) {
                        item(key = "audio_header") {
                            SectionSubHeader("Audio & Voice (${audioMessages.size})")
                        }
                        items(audioMessages, key = { "audio_${it.id}" }) { audioMsg ->
                            val isPlayingThis = playState.activeId == audioMsg.id && playState.playing
                            SharedAudioCard(
                                msg = audioMsg,
                                isPlaying = isPlayingThis,
                                onTogglePlay = {
                                    val localPath = audioMsg.localMediaPath
                                    val dur = (audioMsg.mediaDurationSec ?: 0L).toInt().coerceAtLeast(1)
                                    if (!localPath.isNullOrBlank() && File(localPath).exists()) {
                                        voicePlayer.togglePlayFile(audioMsg.id, localPath, dur)
                                    } else if (!audioMsg.mediaBase64.isNullOrBlank()) {
                                        voicePlayer.togglePlayBase64(audioMsg.id, audioMsg.mediaBase64, dur)
                                    } else {
                                        viewModel.showStatus("Audio file is not available locally yet.")
                                    }
                                }
                            )
                        }
                        item(key = "audio_spacer") { Spacer(Modifier.height(10.dp)) }
                    }

                    if (showFiles) {
                        item(key = "files_header") {
                            SectionSubHeader("Files (${fileMessages.size})")
                        }
                        items(fileMessages, key = { "file_${it.id}" }) { fileMsg ->
                            SharedFileCard(
                                msg = fileMsg,
                                onClick = { openSharedDocument(context, fileMsg, viewModel) }
                            )
                        }
                    }
                }
            } else {
                // LINKS TAB (matching screenshot link cards)
                if (sharedLinks.isEmpty()) {
                    item(key = "links_empty") {
                        ContactInfoEmptyCard(
                            icon = Icons.Filled.Link,
                            title = "No shared links yet",
                            subtitle = "Links sent in this conversation will be collected here for quick access."
                        )
                    }
                } else {
                    items(sharedLinks, key = { it.messageId }) { item ->
                        SharedLinkCard(
                            item = item,
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(item.url)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }.onFailure {
                                    viewModel.showStatus("Unable to open link")
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Full-screen photo preview viewer
    fullScreenPayload?.let { payload ->
        FullScreenImageViewer(
            payload = payload,
            onDismiss = { fullScreenPayload = null }
        )
    }

    // 1. Disappearing Messages Dialog
    if (showDisappearingDialog) {
        val options = listOf(
            0L to "Off",
            86_400L to "24 hours",
            604_800L to "7 days",
            7_776_000L to "90 days"
        )
        AlertDialog(
            onDismissRequest = { showDisappearingDialog = false },
            icon = { Icon(Icons.Filled.Timer, contentDescription = null) },
            title = { Text("Disappearing messages") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Messages older than the selected duration will be automatically removed from this chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    options.forEach { (sec, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    disappearingSeconds = sec
                                    viewModel.setDisappearingTimerSeconds(conversation.id, sec)
                                    showDisappearingDialog = false
                                }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = disappearingSeconds == sec,
                                onClick = {
                                    disappearingSeconds = sec
                                    viewModel.setDisappearingTimerSeconds(conversation.id, sec)
                                    showDisappearingDialog = false
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDisappearingDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // 2. Share Contact Dialog (into another UChat conversation or external app)
    if (showShareContactDialog) {
        val shareableConversations = remember(allConversations, myUid, profileByUid) {
            allConversations.filter { target ->
                target.id != conversation.id && !target.isReadOnlyProtectedPeer(myUid, profileByUid)
            }
        }
        AlertDialog(
            onDismissRequest = { showShareContactDialog = false },
            icon = { Icon(Icons.Filled.Share, contentDescription = null) },
            title = { Text("Share contact") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Share $displayTitle (@$cleanUsername)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (shareableConversations.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(shareableConversations, key = { it.id }) { targetConv ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                        .clickable {
                                            val shareProfile = peerProfile.copy(
                                                username = cleanUsername,
                                                displayName = displayTitle
                                            )
                                            viewModel.shareContactToConversation(targetConv, shareProfile)
                                            showShareContactDialog = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(
                                        name = targetConv.displayTitle(myUid, profileByUid),
                                        avatarBase64 = targetConv.avatarBase64,
                                        size = 34.dp,
                                        isGroup = targetConv.kind == "group"
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = targetConv.displayTitle(myUid, profileByUid),
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "No other UChat chats available. Use \"Other apps\" below to share.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showShareContactDialog = false
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Connect with $displayTitle on UChat: @$cleanUsername"
                            )
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, "Share contact"))
                        }
                    }
                ) {
                    Text("Other apps")
                }
            },
            dismissButton = {
                TextButton(onClick = { showShareContactDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 3. Block / Unblock Confirmation Dialog
    if (showBlockConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showBlockConfirmDialog = false },
            icon = {
                Icon(
                    Icons.Filled.Block,
                    contentDescription = null,
                    tint = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            },
            title = { Text(if (isBlocked) "Unblock $displayTitle?" else "Block $displayTitle?") },
            text = {
                Text(
                    if (isBlocked) {
                        "$displayTitle will be able to message and call you on UChat again."
                    } else {
                        "Blocked users won't be able to send you messages or call you on UChat."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isBlocked) {
                            viewModel.unblockUser(peerProfile.userId)
                        } else {
                            viewModel.blockUser(
                                peerProfile.copy(
                                    username = cleanUsername,
                                    displayName = displayTitle
                                )
                            )
                        }
                        showBlockConfirmDialog = false
                    }
                ) {
                    Text(
                        text = if (isBlocked) "Unblock" else "Block",
                        color = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 4. Delete Contact Confirmation Dialog
    if (showDeleteContactDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteContactDialog = false },
            icon = {
                Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Delete contact?") },
            text = {
                Text("Remove $displayTitle (@$cleanUsername) from your UChat contacts list?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteContact(peerProfile.userId, displayTitle)
                        showDeleteContactDialog = false
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteContactDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 5. End-to-End Encryption Key Verification Dialog
    if (showEncryptionKeyDialog) {
        EncryptionKeyVerificationDialog(
            conversationId = conversation.id,
            peerUid = peerProfile.userId,
            peerDisplayName = displayTitle,
            isServiceOrSelf = isServiceChat || isSelfChat,
            viewModel = viewModel,
            onDismiss = { showEncryptionKeyDialog = false }
        )
    }
}

@Composable
private fun HeroActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF133966).copy(alpha = 0.52f))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectionPillTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) Color(0xFF1A222E) else Color(0xFF101216),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .border(
                width = 1.dp,
                color = if (selected) Color(0xFF4BA6E8).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF63B8FF) else Color(0xFF8A919C),
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun MediaFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) Color(0xFF1E2D3D) else Color(0xFF14161A),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(
                1.dp,
                if (selected) Color(0xFF4BA6E8).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.06f),
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF74C2FF) else Color(0xFF9BA3B0),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun SectionSubHeader(title: String) {
    Text(
        text = title,
        color = Color(0xFF8E96A4),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
    )
}

@Composable
private fun SharedPhotoTile(
    msg: ChatMessage,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val localFile = remember(msg.localMediaPath) {
        msg.localMediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
    }
    val isRemoteUrl = remember(msg.mediaBase64) {
        msg.mediaBase64?.startsWith("http") == true
    }
    val decodedBitmap = remember(msg.mediaBase64, localFile, isRemoteUrl) {
        if (localFile == null && !isRemoteUrl && !msg.mediaBase64.isNullOrBlank()) {
            MediaUtils.decodeBase64ToImageBitmap(msg.mediaBase64)
        } else null
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1A1E24))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when {
            localFile != null -> AsyncImage(
                model = localFile,
                contentDescription = "Shared photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            isRemoteUrl -> AsyncImage(
                model = msg.mediaBase64,
                contentDescription = "Shared photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            decodedBitmap != null -> Image(
                bitmap = decodedBitmap,
                contentDescription = "Shared photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            else -> Icon(
                imageVector = Icons.Filled.PermMedia,
                contentDescription = "Photo",
                tint = Color(0xFF647082),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun SharedAudioCard(
    msg: ChatMessage,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF14161A),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onTogglePlay)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2188E5)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause audio" else "Play audio",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = msg.mediaName?.ifBlank { null }
                        ?: if (msg.messageType == "voice") "Voice message" else "Audio track",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val durText = msg.mediaDurationSec?.takeIf { it > 0L }?.let { formatDurationSec(it) }
                val dateText = formatContactLastSeen(msg.createdAt)
                Text(
                    text = listOfNotNull(durText, dateText.takeIf { it.isNotBlank() }).joinToString(" • "),
                    color = Color(0xFF8A919C),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (msg.messageType == "voice") Icons.Filled.GraphicEq else Icons.Filled.AudioFile,
                contentDescription = null,
                tint = Color(0xFF5EB5F7),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SharedFileCard(
    msg: ChatMessage,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF14161A),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E324A)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Description,
                    contentDescription = "Document",
                    tint = Color(0xFF63B8FF),
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = msg.mediaName?.ifBlank { null } ?: msg.text.ifBlank { "Document" },
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val sizeLabel = msg.mediaSizeBytes?.takeIf { it > 0L }?.let { MediaUtils.formatBytes(it) }
                val dateLabel = formatContactLastSeen(msg.createdAt)
                Text(
                    text = listOfNotNull(sizeLabel, dateLabel.takeIf { it.isNotBlank() }).joinToString(" • "),
                    color = Color(0xFF8A919C),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SharedLinkCard(
    item: SharedLinkItem,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF14161A),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E2A3A)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.host.take(1).uppercase(Locale.US).ifBlank { "L" },
                    color = Color(0xFF63B8FF),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.host.uppercase(Locale.US),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.snippet.isNotBlank() && !item.snippet.equals(item.host, ignoreCase = true)) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = item.snippet,
                        color = Color(0xFFD0D5DD),
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = item.url,
                    color = Color(0xFF5EB5F7),
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ContactInfoEmptyCard(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF14161A),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF5B6575),
                modifier = Modifier.size(34.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = Color(0xFF8A919C),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun EncryptionKeyVerificationDialog(
    conversationId: String,
    peerUid: String,
    peerDisplayName: String,
    isServiceOrSelf: Boolean,
    viewModel: UChatViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var fingerprint by remember(conversationId, peerUid) {
        mutableStateOf<E2eeCryptoManager.SecurityFingerprint?>(null)
    }

    LaunchedEffect(conversationId, peerUid) {
        if (!isServiceOrSelf) {
            fingerprint = viewModel.loadConversationEncryptionFingerprint(conversationId, peerUid)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Encryption key",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Encryption Key") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isServiceOrSelf) {
                    Text(
                        text = "Official system chats and Saved Messages use TLS transport encryption and do not use a 2-party ECDH safety key.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (fingerprint == null) {
                    Text(
                        text = "Loading cryptographic key fingerprint...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val fp = fingerprint!!
                    if (fp.isActive) {
                        // Visual 8x8 Cryptographic Identicon Grid (Telegram-style key visualization)
                        EncryptionIdenticonGrid(
                            bytes = fp.gridBytes,
                            modifier = Modifier
                                .size(136.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF25D366),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "End-to-End Encryption Active",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF25D366)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = fp.formattedSafetyNumber,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 8.dp)
                            )
                        }
                        Text(
                            text = "If this visual grid and 60-digit key match $peerDisplayName's device, your chat is 100% end-to-end encrypted (${fp.algorithmLabel}).",
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = fp.statusNote,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            val activeFp = fingerprint?.takeIf { it.isActive }
            if (activeFp != null) {
                TextButton(
                    onClick = {
                        copyToClipboard(context, "UChat Encryption Key", activeFp.formattedSafetyNumber)
                        viewModel.showStatus("Encryption key copied")
                    }
                ) {
                    Text("Copy Key")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }
        },
        dismissButton = {
            if (fingerprint?.isActive == true) {
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}

@Composable
private fun EncryptionIdenticonGrid(
    bytes: ByteArray,
    modifier: Modifier = Modifier
) {
    val palette = remember {
        listOf(
            Color(0xFF0E294B),
            Color(0xFF1F6FEB),
            Color(0xFF38BDF8),
            Color(0xFF25D366)
        )
    }
    Canvas(modifier = modifier) {
        val cells = 8
        val cellW = size.width / cells
        val cellH = size.height / cells
        for (row in 0 until cells) {
            for (col in 0 until cells) {
                val bitIndex = (row * cells + col) * 2
                val byteIdx = (bitIndex / 8) % bytes.size.coerceAtLeast(1)
                val shift = bitIndex % 8
                val colorIdx = ((bytes.getOrElse(byteIdx) { 0 }.toInt() ushr shift) and 0x03) % palette.size
                drawRect(
                    color = palette[colorIdx],
                    topLeft = Offset(col * cellW, row * cellH),
                    size = Size(cellW + 0.5f, cellH + 0.5f)
                )
            }
        }
    }
}

private fun formatContactLastSeen(timestamp: AppTimestamp?): String {
    if (timestamp == null) return ""
    return runCatching {
        SimpleDateFormat("MMM d 'at' h:mm a", Locale.US).format(Date(timestamp.epochMillis))
    }.getOrDefault("")
}

private fun formatDisappearingLabel(seconds: Long): String = when (seconds) {
    86_400L -> "24 hours"
    604_800L -> "7 days"
    7_776_000L -> "90 days"
    else -> "Off"
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun openSharedDocument(context: Context, msg: ChatMessage, viewModel: UChatViewModel) {
    val localFile = msg.localMediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
    if (localFile != null) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile)
            val mimeType = com.example.media.AttachmentPolicy.resolveMimeType(
                fileName = msg.mediaName ?: localFile.name,
                category = "documents"
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, msg.mediaName ?: "Open file"))
        }.onFailure {
            viewModel.showStatus("No app found to open this file.")
        }
    } else if (msg.mediaBase64?.startsWith("http") == true) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(msg.mediaBase64)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.onFailure {
            viewModel.showStatus("Unable to open file link.")
        }
    } else {
        viewModel.showStatus("File is not downloaded locally yet.")
    }
}
