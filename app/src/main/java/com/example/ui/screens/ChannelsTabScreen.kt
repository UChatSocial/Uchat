package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.Channel
import com.example.data.model.ChannelPost
import com.example.data.model.UiState
import com.example.media.MediaUtils
import com.example.media.StorageAccessManager
import com.example.ui.components.AdaptiveBubbleImage
import com.example.ui.components.ChatDoodleBackground
import com.example.ui.components.CustomEmojiInputDialog
import com.example.ui.components.RichTextFormattingToolbar
import com.example.ui.components.RichTextVisualTransformation
import com.example.ui.components.cleanupEmptyRichTagsOnDelete
import com.example.ui.components.ExpandableLinkableText
import com.example.ui.components.UChatBrowserController
import com.example.ui.components.parseRichMessageAnnotatedString
import com.example.ui.components.stripRichFormatting
import com.example.ui.components.EmojiReactionBar
import com.example.ui.components.EmptyStateCard
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import com.example.ui.components.ConfigureEdgeToEdgeDialogWindow
import com.example.ui.components.FullScreenImagePayload
import com.example.ui.components.FullScreenImageViewer
import com.example.ui.components.MediaEditorOverlay
import com.example.ui.components.StatusBarBlurOverlay
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.components.safeNavAndImePadding
import com.example.ui.components.safeNavigationBarsPadding
import com.example.ui.components.safeStatusBarsPadding
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatDateSeparator
import com.example.ui.components.formatFullViewerTimestamp
import com.example.ui.components.formatTime12Hour
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalUChatColors
import com.example.ui.theme.UChatUiPreferences
import com.example.viewmodel.UChatViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelsTabScreen(
    viewModel: UChatViewModel,
    onOpenChannel: (String) -> Unit
) {
    val channelsState by viewModel.channelsState.collectAsStateWithLifecycle()
    val followedIds by viewModel.followedChannelIdsState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.channelSearchQuery.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val profilesState by viewModel.discoverableProfilesState.collectAsStateWithLifecycle()
    val presenceByUid by viewModel.presenceByUidState.collectAsStateWithLifecycle()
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
    val strings = LocalAppStrings.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = statusBarTop + 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(strings.tabChannels, style = MaterialTheme.typography.headlineMedium)
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::setChannelSearchQuery,
                placeholder = { Text("Search public channels") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { viewModel.setChannelSearchQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("channels_search_input")
            )

            when (val state = channelsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is UiState.Error -> {
                    EmptyStateCard(Icons.Filled.Campaign, "Unable to load channels", state.message)
                }
                is UiState.Success -> {
                    val q = searchQuery.trim().lowercase()
                    val filtered = remember(state.data, q) {
                        state.data.filter { ch ->
                            (ch.isOfficial || ch.isVerified) &&
                                (q.isBlank() || ch.name.lowercase().contains(q) || ch.description.lowercase().contains(q))
                        }
                    }
                    val following = filtered.filter { it.id in followedIds }
                    val discover = filtered.filter { it.id !in followedIds }

                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Campaign,
                            title = "No channels yet",
                            body = "Official UChat channels published by administrators will appear here."
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp)
                        ) {
                            if (following.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Following",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                    )
                                }
                                items(following, key = { "f_${it.id}" }) { ch ->
                                    val liveOwnerName = profileByUid[ch.ownerId]?.displayName?.takeIf { it.isNotBlank() }
                                        ?: ch.ownerName
                                    ChannelRow(
                                        channel = ch.copy(ownerName = liveOwnerName),
                                        following = true,
                                        isOwner = ch.ownerId == viewModel.currentUserId,
                                        onClick = { onOpenChannel(ch.id) },
                                        onToggleFollow = { viewModel.toggleFollowChannel(ch, true) }
                                    )
                                }
                            }
                            if (discover.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Discover Public Channels",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                    )
                                }
                                items(discover, key = { "d_${it.id}" }) { ch ->
                                    val liveOwnerName = profileByUid[ch.ownerId]?.displayName?.takeIf { it.isNotBlank() }
                                        ?: ch.ownerName
                                    ChannelRow(
                                        channel = ch.copy(ownerName = liveOwnerName),
                                        following = false,
                                        isOwner = ch.ownerId == viewModel.currentUserId,
                                        onClick = { onOpenChannel(ch.id) },
                                        onToggleFollow = { viewModel.toggleFollowChannel(ch, false) }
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

@Composable
private fun ChannelRow(
    channel: Channel,
    following: Boolean,
    isOwner: Boolean,
    onClick: () -> Unit,
    onToggleFollow: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("channel_row_${channel.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            name = channel.name,
            avatarBase64 = channel.avatarBase64,
            size = 52.dp
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (channel.isVerified || channel.isOfficial) {
                    Spacer(Modifier.width(5.dp))
                    VerifiedBlueBadge(
                        size = 18.dp,
                        modifier = Modifier.testTag("channel_verified_badge_${channel.id}")
                    )
                }
            }
            Text(
                text = channel.lastPostText.ifBlank { channel.description.ifBlank { "${channel.followerCount} followers" } },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (channel.isVerified || channel.isOfficial) {
                    "${channel.followerCount} followers • Official Channel"
                } else {
                    "${channel.followerCount} followers • by ${channel.ownerName}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.width(8.dp))
        if (!isOwner) {
            if (following) {
                OutlinedButton(
                    onClick = onToggleFollow,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Following", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Button(
                    onClick = onToggleFollow,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text("Follow", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    HorizontalDivider(
        color = LocalUChatColors.current.divider.copy(alpha = 0.5f),
        modifier = Modifier.padding(start = 82.dp, end = 16.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChannelDetailScreen(
    channel: Channel,
    following: Boolean,
    viewModel: UChatViewModel,
    showBackButton: Boolean = true,
    onBack: () -> Unit
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val postsState by viewModel.activeChannelPostsState.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val myProfile = (myProfileState as? UiState.Success)?.data
    val isOwner = channel.ownerId == viewModel.currentUserId
    val canDeletePosts = isOwner || myProfile?.isAdminAccount() == true

    var postText by remember { mutableStateOf(TextFieldValue("")) }
    var pendingChannelPostDraft by remember(channel.id) { mutableStateOf<TextFieldValue?>(null) }
    var attachedImageBase64 by remember { mutableStateOf<String?>(null) }
    var showAdminPhotoSheet by remember(channel.id) { mutableStateOf(false) }

    var activeActionPostId by remember(channel.id) { mutableStateOf<String?>(null) }
    var customEmojiTargetPostId by remember(channel.id) { mutableStateOf<String?>(null) }
    var deleteConfirmPost by remember(channel.id) { mutableStateOf<ChannelPost?>(null) }
    var fullScreenPostId by remember(channel.id) { mutableStateOf<String?>(null) }
    var pendingSaveImageBytes by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }
    var pendingEditorUris by remember(channel.id) { mutableStateOf<List<Uri>>(emptyList()) }

    val postsList = remember(postsState) {
        ((postsState as? UiState.Success)?.data ?: emptyList())
            .sortedBy { it.createdAt?.epochMillis ?: 0L }
    }

    val listState = rememberLazyListState()
    var hasInitiallyScrolled by remember(channel.id) { mutableStateOf(false) }
    var lastSeenBottomPostId by remember(channel.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(channel.id, postsList.lastOrNull()?.id) {
        val newestId = postsList.lastOrNull()?.id
        if (postsList.isNotEmpty() && newestId != null) {
            val targetIdx = postsList.lastIndex
            if (!hasInitiallyScrolled) {
                listState.scrollToItem(targetIdx)
                hasInitiallyScrolled = true
                lastSeenBottomPostId = newestId
            } else if (newestId != lastSeenBottomPostId) {
                listState.animateScrollToItem(targetIdx)
                lastSeenBottomPostId = newestId
            }
        }
    }

    val createImageDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        val pending = pendingSaveImageBytes
        pendingSaveImageBytes = null
        if (uri != null && pending != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(pending.second)
                        } != null
                    }.getOrDefault(false)
                }
                viewModel.showStatus(if (ok) "Saved ${pending.first} to device" else "Could not save photo.")
            }
        }
    }

    fun saveChannelImageToDevice(post: ChannelPost) {
        val mediaVal = post.mediaBase64 ?: return
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    if (mediaVal.startsWith("https://") || mediaVal.startsWith("http://")) {
                        URL(mediaVal).openStream().use { it.readBytes() }
                    } else {
                        val cleaned = mediaVal.substringAfter("base64,", mediaVal)
                        Base64.decode(cleaned, Base64.DEFAULT)
                    }
                }.getOrNull()
            }
            if (bytes == null || bytes.isEmpty()) {
                viewModel.showStatus("Unable to download photo right now.")
                return@launch
            }
            val fileName = "uchat_${channel.name.replace(Regex("[^A-Za-z0-9_]"), "_").take(20)}_${post.id.take(6)}.jpg"
            if (StorageAccessManager.grantedTreeUri.value != null) {
                val tmp = File(context.cacheDir, fileName)
                withContext(Dispatchers.IO) { tmp.writeBytes(bytes) }
                val res = StorageAccessManager.exportLocalFileToGrantedFolder(context, tmp, fileName, "image/jpeg")
                runCatching { tmp.delete() }
                res.onSuccess { savedName -> viewModel.showStatus("Saved $savedName to device storage") }
                    .onFailure { err -> viewModel.showStatus(err.message ?: "Could not save photo.") }
            } else {
                pendingSaveImageBytes = fileName to bytes
                createImageDocLauncher.launch(fileName)
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingEditorUris = (pendingEditorUris + uris).distinct().take(5)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
        // WhatsApp-style Channel Top Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = if (!LocalUChatColors.current.isDarkTheme) 2.dp else 0.dp
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("channel_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to channels")
                        }
                    }
                    Box(
                        modifier = if (isOwner) {
                            Modifier
                                .clickable(onClickLabel = "Edit channel profile photo") {
                                    showAdminPhotoSheet = true
                                }
                                .testTag("channel_header_avatar_button")
                        } else {
                            Modifier
                        }
                    ) {
                        UserAvatar(name = channel.name, avatarBase64 = channel.avatarBase64, size = 42.dp)
                        if (isOwner) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(18.dp)
                                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = "Change channel profile photo",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (isOwner) {
                                    Modifier.clickable(onClickLabel = "Edit channel profile photo") {
                                        showAdminPhotoSheet = true
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (channel.isVerified || channel.isOfficial) {
                                Spacer(Modifier.width(5.dp))
                                VerifiedBlueBadge(
                                    size = 18.dp,
                                    modifier = Modifier.testTag("channel_detail_verified_badge")
                                )
                            }
                        }
                        Text(
                            text = when {
                                isOwner && (channel.isVerified || channel.isOfficial) -> "${channel.followerCount} followers • Official Admin"
                                isOwner -> "${channel.followerCount} followers • Channel Admin"
                                channel.isVerified || channel.isOfficial -> "${channel.followerCount} followers • Official Channel"
                                else -> "${channel.followerCount} followers"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isOwner) {
                        IconButton(
                            onClick = { showAdminPhotoSheet = true },
                            modifier = Modifier.testTag("channel_admin_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = "Upload channel profile photo",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Button(
                            onClick = { viewModel.toggleFollowChannel(channel, following) },
                            shape = RoundedCornerShape(50),
                            colors = if (following) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text(if (following) "Following" else "Follow", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                HorizontalDivider(color = LocalUChatColors.current.divider)
            }
        }

        // WhatsApp-style Broadcast Feed (doodle confined strictly here, never behind bottom bar; newest messages at bottom)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            ChatDoodleBackground(
                wallpaperStyle = settings.wallpaperStyle,
                modifier = Modifier.fillMaxSize()
            )
            when (val state = postsState) {
                is UiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                is UiState.Error -> Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center).padding(20.dp)
                )
                is UiState.Success -> {
                    if (postsList.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Campaign,
                            title = channel.name,
                            body = channel.description.ifBlank {
                                if (isOwner) "Publish your first broadcast update below."
                                else "No broadcasts yet. Follow to receive real-time updates."
                            }
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().testTag("channel_posts_list"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(postsList, key = { _, post -> post.id }) { index, post ->
                                val dateLabel = formatDateSeparator(post.createdAt)
                                val prevDateLabel = if (index > 0) formatDateSeparator(postsList[index - 1].createdAt) else null
                                if (dateLabel != prevDateLabel) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                                            shape = RoundedCornerShape(50),
                                            shadowElevation = if (!LocalUChatColors.current.isDarkTheme) 1.dp else 0.dp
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

                                ChannelPostBubble(
                                    post = post,
                                    myUid = viewModel.currentUserId,
                                    onOpenImage = { fullScreenPostId = post.id },
                                    onOpenReactions = { activeActionPostId = post.id },
                                    onLongPress = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        activeActionPostId = post.id
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Bar: Admin broadcast composer OR Follower footer (opaque surface covers navigation bar cleanly)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = if (!LocalUChatColors.current.isDarkTheme) 4.dp else 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().safeNavAndImePadding()) {
                HorizontalDivider(color = LocalUChatColors.current.divider)
                if (isOwner) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        if (attachedImageBase64 != null) {
                            val previewBmp = remember(attachedImageBase64) {
                                MediaUtils.decodeBase64ToImageBitmap(attachedImageBase64)
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    if (previewBmp != null) {
                                        Image(
                                            bitmap = previewBmp,
                                            contentDescription = "Attached broadcast photo preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Text(
                                        text = "Photo attached • Add a caption or send",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { attachedImageBase64 = null },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Remove attached photo",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        RichTextFormattingToolbar(
                            value = postText,
                            onValueChange = { postText = it },
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("channel_attach_image_button")
                            ) {
                                Icon(
                                    Icons.Filled.Image,
                                    contentDescription = "Attach broadcast photo",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            OutlinedTextField(
                                value = postText,
                                onValueChange = { next ->
                                    postText = cleanupEmptyRichTagsOnDelete(postText, next, maxLength = 2000)
                                },
                                visualTransformation = RichTextVisualTransformation,
                                placeholder = { Text("Write a channel update...") },
                                maxLines = 4,
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                modifier = Modifier.weight(1f).testTag("channel_post_input")
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (stripRichFormatting(postText.text).isNotBlank() || attachedImageBase64 != null) {
                                            if (myProfile?.hasPrivilegedMessagingPerks() == true && stripRichFormatting(postText.text).isNotBlank()) {
                                                pendingChannelPostDraft = postText
                                            } else {
                                                viewModel.publishChannelPost(channel, postText.text, attachedImageBase64)
                                                postText = TextFieldValue("")
                                                attachedImageBase64 = null
                                            }
                                        }
                                    }
                                    .testTag("channel_publish_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Publish broadcast",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Only channel admins can send updates • Long-press any message to react",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        }
        StatusBarBlurOverlay(modifier = Modifier.align(Alignment.TopCenter))
    }

    // Long-press Emoji Reaction & Admin Action Sheet
    val actionPost = remember(activeActionPostId, postsList) {
        activeActionPostId?.let { id -> postsList.firstOrNull { it.id == id } }
    }
    if (actionPost != null) {
        ModalBottomSheet(
            onDismissRequest = { activeActionPostId = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeNavigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmojiReactionBar(
                        selectedEmoji = actionPost.reactions[viewModel.currentUserId],
                        onSelectEmoji = { emoji ->
                            viewModel.reactToChannelPost(channel.id, actionPost, emoji)
                            activeActionPostId = null
                        },
                        onOpenCustomEmojiPicker = {
                            val targetId = actionPost.id
                            activeActionPostId = null
                            customEmojiTargetPostId = targetId
                        }
                    )
                }

                HorizontalDivider(
                    color = LocalUChatColors.current.divider,
                    modifier = Modifier.padding(top = 6.dp)
                )

                if (!actionPost.mediaBase64.isNullOrBlank()) {
                    ChannelActionSheetRow(
                        icon = Icons.Filled.Fullscreen,
                        label = "View photo full screen",
                        onClick = {
                            val targetId = actionPost.id
                            activeActionPostId = null
                            fullScreenPostId = targetId
                        }
                    )
                    ChannelActionSheetRow(
                        icon = Icons.Filled.Download,
                        label = "Save photo to device",
                        onClick = {
                            activeActionPostId = null
                            saveChannelImageToDevice(actionPost)
                        }
                    )
                }

                if (actionPost.text.isNotBlank()) {
                    ChannelActionSheetRow(
                        icon = Icons.Filled.ContentCopy,
                        label = "Copy text",
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("UChat Channel Update", stripRichFormatting(actionPost.text)))
                            viewModel.showStatus("Copied to clipboard")
                            activeActionPostId = null
                        }
                    )
                }

                if (canDeletePosts) {
                    ChannelActionSheetRow(
                        icon = Icons.Filled.DeleteOutline,
                        label = "Delete message",
                        tint = MaterialTheme.colorScheme.error,
                        testTag = "channel_delete_post_option",
                        onClick = {
                            activeActionPostId = null
                            deleteConfirmPost = actionPost
                        }
                    )
                }
            }
        }
    }

    // Custom Emoji Keyboard Input Dialog
    val customEmojiPost = remember(customEmojiTargetPostId, postsList) {
        customEmojiTargetPostId?.let { id -> postsList.firstOrNull { it.id == id } }
    }
    if (customEmojiPost != null) {
        CustomEmojiInputDialog(
            onDismiss = { customEmojiTargetPostId = null },
            onEmojiSelected = { emoji ->
                viewModel.reactToChannelPost(channel.id, customEmojiPost, emoji)
                customEmojiTargetPostId = null
            }
        )
    }

    // Admin / Affiliate Review & Confirm Channel Broadcast Popup (positioned higher on screen above keyboard)
    pendingChannelPostDraft?.let { initialDraft ->
        var reviewDraft by remember(initialDraft) { mutableStateOf(initialDraft) }
        val previewAnnotated = remember(reviewDraft.text) {
            parseRichMessageAnnotatedString(raw = reviewDraft.text)
        }
        Dialog(
            onDismissRequest = {
                postText = reviewDraft
                pendingChannelPostDraft = null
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
                        .testTag("channel_publish_confirm_popup")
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
                                        text = "Review & Confirm Broadcast",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = channel.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    postText = reviewDraft
                                    pendingChannelPostDraft = null
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel broadcast"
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
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Message Written (Follower View):",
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
                                ) {
                                    Text(
                                        text = previewAnnotated,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    )
                                }
                            }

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
                                        postText = updated
                                    }
                                )
                                OutlinedTextField(
                                    value = reviewDraft,
                                    onValueChange = { next ->
                                        val cleaned = cleanupEmptyRichTagsOnDelete(reviewDraft, next, maxLength = 2000)
                                        reviewDraft = cleaned
                                        postText = cleaned
                                    },
                                    visualTransformation = RichTextVisualTransformation,
                                    placeholder = { Text("Edit your channel update...") },
                                    minLines = 2,
                                    maxLines = 6,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("channel_publish_confirm_editor")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    postText = reviewDraft
                                    pendingChannelPostDraft = null
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("channel_publish_cancel_button")
                            ) {
                                Text("Cancel", fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = {
                                    val finalToSend = reviewDraft.text.trim()
                                    if (stripRichFormatting(finalToSend).isNotBlank() || attachedImageBase64 != null) {
                                        pendingChannelPostDraft = null
                                        viewModel.publishChannelPost(channel, finalToSend, attachedImageBase64)
                                        postText = TextFieldValue("")
                                        attachedImageBase64 = null
                                    }
                                },
                                enabled = stripRichFormatting(reviewDraft.text).isNotBlank() || attachedImageBase64 != null,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("channel_publish_confirm_button")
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

    // Admin Delete Confirmation Dialog
    deleteConfirmPost?.let { postToDelete ->
        AlertDialog(
            onDismissRequest = { deleteConfirmPost = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Delete channel message?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This broadcast will be permanently deleted for all followers and removed from UChat servers."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteChannelPost(channel, postToDelete)
                        deleteConfirmPost = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_channel_post_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmPost = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Full-Screen Image Viewer for Channel Broadcast Photos
    val fullScreenPost = remember(fullScreenPostId, postsList) {
        fullScreenPostId?.let { id -> postsList.firstOrNull { it.id == id } }
    }
    if (fullScreenPost != null && !fullScreenPost.mediaBase64.isNullOrBlank()) {
        FullScreenImageViewer(
            payload = FullScreenImagePayload(
                title = channel.name,
                subtitle = formatFullViewerTimestamp(fullScreenPost.createdAt),
                caption = fullScreenPost.text,
                mediaValue = fullScreenPost.mediaBase64,
                reactions = fullScreenPost.reactions,
                myUid = viewModel.currentUserId,
                canReact = true,
                onReact = { emoji -> viewModel.reactToChannelPost(channel.id, fullScreenPost, emoji) },
                onSaveToDevice = { saveChannelImageToDevice(fullScreenPost) }
            ),
            onDismiss = { fullScreenPostId = null }
        )
    }

    if (showAdminPhotoSheet && isOwner) {
        ChannelAdminPhotoSheet(
            channel = channel,
            viewModel = viewModel,
            onDismiss = { showAdminPhotoSheet = false }
        )
    }

    // WhatsApp-style multi-image preview & editor for Channel broadcasts (up to 5 photos, no HD/Sticker/AI)
    if (pendingEditorUris.isNotEmpty()) {
        MediaEditorOverlay(
            initialUris = pendingEditorUris,
            recipientLabel = channel.name,
            onAddMoreClick = if (pendingEditorUris.size < 5) {
                { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            } else null,
            onRemoveUri = { removed -> pendingEditorUris = pendingEditorUris.filterNot { it == removed } },
            onSaveMessage = { msg -> viewModel.showStatus(msg) },
            onDismiss = { pendingEditorUris = emptyList() },
            onSend = { outputs ->
                pendingEditorUris = emptyList()
                val draftFallbackCaption = postText.text.trim()
                if (draftFallbackCaption.isNotBlank()) {
                    postText = TextFieldValue("")
                }
                outputs.forEachIndexed { idx, edited ->
                    val finalCaption = edited.caption.ifBlank {
                        if (idx == 0) draftFallbackCaption else ""
                    }
                    viewModel.publishChannelPost(channel, finalCaption, edited.base64Jpeg)
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelPostBubble(
    post: ChannelPost,
    myUid: String,
    onOpenImage: () -> Unit,
    onOpenReactions: () -> Unit,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    val extended = LocalUChatColors.current
    val cornerRadiusDp by UChatUiPreferences.bubbleCornerDp.collectAsStateWithLifecycle()
    val hasImage = !post.mediaBase64.isNullOrBlank()
    val hasCaption = post.text.isNotBlank()
    val bubbleShape = RoundedCornerShape(
        topStart = (cornerRadiusDp / 3).coerceIn(4, 8).dp,
        topEnd = cornerRadiusDp.dp,
        bottomStart = cornerRadiusDp.dp,
        bottomEnd = cornerRadiusDp.dp
    )
    val reactionCounts = remember(post.reactions) {
        post.reactions.values
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
    }
    val hasReactions = reactionCounts.isNotEmpty()
    val myReaction = post.reactions[myUid]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (hasReactions) 4.dp else 0.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Surface(
            color = extended.incomingBubble,
            shape = bubbleShape,
            shadowElevation = if (!extended.isDarkTheme) 1.5.dp else 0.dp,
            modifier = Modifier
                .widthIn(min = 132.dp, max = 320.dp)
                .border(1.dp, extended.incomingBubbleBorder, bubbleShape)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongPress
                )
                .testTag("channel_post_bubble_${post.id}")
        ) {
            if (hasImage) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AdaptiveBubbleImage(
                        mediaValue = post.mediaBase64,
                        contentDescription = post.text.ifBlank { "Channel broadcast photo" },
                        cornerRadius = 0.dp,
                        onClick = onOpenImage,
                        onLongClick = onLongPress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("channel_post_image_${post.id}"),
                        overlayFooter = if (!hasCaption) {
                            {
                                Text(
                                    text = formatTime12Hour(post.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            null
                        }
                    )
                    if (hasCaption) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(extended.incomingBubble)
                                .padding(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 7.dp)
                        ) {
                            ExpandableLinkableText(
                                rawText = post.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = extended.onIncomingBubble,
                                onOpenUrl = { url -> UChatBrowserController.openSmartLink(context, url) },
                                onLongPress = onLongPress
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = formatTime12Hour(post.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    ExpandableLinkableText(
                        rawText = post.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = extended.onIncomingBubble,
                        onOpenUrl = { url -> UChatBrowserController.openSmartLink(context, url) },
                        onLongPress = onLongPress
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatTime12Hour(post.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }

        // WhatsApp-style compact reaction pill tucked cleanly under the bubble
        if (hasReactions) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(50),
                shadowElevation = if (!extended.isDarkTheme) 2.dp else 0.dp,
                modifier = Modifier
                    .padding(start = 10.dp)
                    .offset(y = (-6).dp)
                    .border(
                        width = 1.dp,
                        color = if (myReaction != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(50)
                    )
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenReactions)
                    .testTag("channel_post_reactions_pill_${post.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    reactionCounts.take(4).forEach { (emoji, _) ->
                        val specialDef = com.example.ui.components.SpecialEmojiCatalog.findByToken(emoji)
                        if (specialDef != null) {
                            com.example.ui.components.SpecialAnimatedEmoji(
                                def = specialDef,
                                size = 18.dp
                            )
                        } else {
                            Text(text = emoji, fontSize = 15.sp)
                        }
                    }
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = formatCompactCount(post.reactions.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (myReaction != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (myReaction != null) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelActionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateChannelSheet(
    onDismiss: () -> Unit,
    onCreate: (String, String, String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var avatarBase64 by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                avatarBase64 = MediaUtils.compressProfilePhotoToBase64(context, uri)
            }
        }
    }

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
            Text("Create Broadcast Channel", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .clickable(onClickLabel = "Upload channel profile photo") {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            .testTag("create_channel_avatar_picker")
                    ) {
                        UserAvatar(name = name.ifBlank { "C" }, avatarBase64 = avatarBase64, size = 62.dp)
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .border(1.5.dp, MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Add channel photo",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (avatarBase64 == null) "Add photo" else "Change",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Channel name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("create_channel_name_input")
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(300) },
                label = { Text("Channel description") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("create_channel_desc_input")
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { onCreate(name, description, avatarBase64) },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_channel_submit_button")
            ) {
                Text("Create Channel", fontWeight = FontWeight.Bold)
            }
        }
    }
}
