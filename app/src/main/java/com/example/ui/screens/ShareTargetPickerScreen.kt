package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import com.example.media.AttachmentPolicy
import com.example.media.IncomingSharePayload
import com.example.media.MediaUtils
import com.example.media.StagedShareItem
import com.example.ui.components.UserAvatar
import com.example.ui.components.safeNavAndImePadding
import com.example.ui.theme.LocalUChatColors
import java.io.File

/**
 * Full-screen Share Target Picker shown whenever another Android app shares text, images,
 * PDFs, MP3/FLAC/WAV audio, ZIP, PPT, or DOC files directly to UChat.
 * Supports sending to any existing conversation OR any discoverable UChat user.
 */
@Composable
fun ShareTargetPickerScreen(
    payload: IncomingSharePayload,
    myUid: String,
    conversations: List<Conversation>,
    allProfiles: List<UserProfile>,
    sending: Boolean,
    onDismiss: () -> Unit,
    onSendToTargets: (
        selectedConversations: List<Conversation>,
        selectedUsers: List<UserProfile>,
        captionOrText: String
    ) -> Unit
) {
    BackHandler(enabled = !sending, onBack = onDismiss)

    var searchQuery by remember { mutableStateOf("") }
    var editedText by remember(payload.id) { mutableStateOf(payload.sharedText) }
    var selectedConvIds by remember(payload.id) { mutableStateOf(setOf<String>()) }
    var selectedUserIds by remember(payload.id) { mutableStateOf(setOf<String>()) }

    val existingDirectPeerIds = remember(conversations, myUid) {
        conversations
            .filter { it.kind == "direct" && !it.isSelfChat(myUid) }
            .mapNotNull { it.peerUid(myUid) }
            .toSet()
    }

    val profileByUid = remember(allProfiles) {
        allProfiles.associateBy { it.userId }
    }

    val filteredConversations = remember(conversations, searchQuery, myUid, profileByUid) {
        val q = searchQuery.trim().lowercase()
        val sorted = conversations
            .filter { conv -> !conv.isReadOnlyProtectedPeer(myUid, profileByUid) }
            .sortedByDescending { it.lastMessageAt?.epochMillis ?: 0L }
        if (q.isBlank()) sorted
        else sorted.filter { conv ->
            conv.displayTitle(myUid, profileByUid).lowercase().contains(q) ||
                conv.peerUsername(myUid, profileByUid).lowercase().contains(q)
        }
    }

    val filteredPeople = remember(allProfiles, existingDirectPeerIds, searchQuery, myUid) {
        val q = searchQuery.trim().lowercase()
        allProfiles
            .filter { p ->
                p.userId != myUid &&
                    p.userId !in existingDirectPeerIds &&
                    !p.blocksRepliesFromOthers()
            }
            .filter { p ->
                q.isBlank() ||
                    p.displayName.lowercase().contains(q) ||
                    p.username.lowercase().contains(q)
            }
    }

    val totalSelected = selectedConvIds.size + selectedUserIds.size

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("share_target_picker_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (!LocalUChatColors.current.isDarkTheme) 2.dp else 0.dp
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            enabled = !sending,
                            modifier = Modifier.testTag("share_picker_close_button")
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Cancel share",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Send to...",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (totalSelected == 0) {
                                    "Choose anyone on UChat"
                                } else {
                                    "$totalSelected recipient(s) selected"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Search chats or anyone on UChat
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search chats, groups, or @username...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("share_picker_search_input")
                    )
                    HorizontalDivider(color = LocalUChatColors.current.divider)
                }
            }

            // Blocked video warning banner if any MP4/video was rejected
            if (payload.rejectedReasons.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = payload.rejectedReasons.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Shared items preview strip
            if (payload.items.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(payload.items, key = { it.id }) { item ->
                        SharedItemPreviewCard(item)
                    }
                }
            }

            // Recipient list (Recent Chats + All UChat People)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (filteredConversations.isNotEmpty()) {
                    item {
                        Text(
                            text = "Recent Chats",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                    items(filteredConversations, key = { "conv_${it.id}" }) { conv ->
                        val selected = conv.id in selectedConvIds
                        val isSelf = conv.isSelfChat(myUid)
                        val liveTitle = conv.displayTitle(myUid, profileByUid)
                        val liveHandle = conv.peerUsername(myUid, profileByUid)
                        RecipientRow(
                            title = liveTitle,
                            subtitle = when {
                                isSelf -> "Saved Messages (You)"
                                conv.kind == "group" -> "${conv.memberUids.size} members"
                                else -> liveHandle
                            },
                            avatarBase64 = if (conv.kind == "group") conv.avatarBase64 else conv.peerUid(myUid)?.let { profileByUid[it]?.avatarBase64 } ?: conv.avatarBase64,
                            isGroup = conv.kind == "group",
                            isSelfChat = isSelf,
                            selected = selected,
                            onClick = {
                                selectedConvIds = if (selected) selectedConvIds - conv.id else selectedConvIds + conv.id
                            }
                        )
                    }
                }

                if (filteredPeople.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "All UChat Users",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                    items(filteredPeople, key = { "user_${it.userId}" }) { user ->
                        val selected = user.userId in selectedUserIds
                        RecipientRow(
                            title = user.displayName.ifBlank { user.username },
                            subtitle = "@${user.username}",
                            avatarBase64 = user.avatarBase64,
                            isGroup = false,
                            isSelfChat = false,
                            selected = selected,
                            onClick = {
                                selectedUserIds = if (selected) selectedUserIds - user.userId else selectedUserIds + user.userId
                            }
                        )
                    }
                }

                if (filteredConversations.isEmpty() && filteredPeople.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching chats or users found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Bottom Caption/Text editor + Send button
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (!LocalUChatColors.current.isDarkTheme) 4.dp else 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .safeNavAndImePadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    HorizontalDivider(color = LocalUChatColors.current.divider)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = editedText,
                        onValueChange = { editedText = it.take(4000) },
                        placeholder = {
                            Text(
                                if (payload.items.isNotEmpty()) "Add a caption (optional)..."
                                else "Edit shared text..."
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_picker_caption_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val convTargets = conversations.filter { it.id in selectedConvIds }
                            val userTargets = allProfiles.filter { it.userId in selectedUserIds }
                            onSendToTargets(convTargets, userTargets, editedText.trim())
                        },
                        enabled = !sending && totalSelected > 0 && (payload.items.isNotEmpty() || editedText.isNotBlank()),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("share_picker_send_button")
                    ) {
                        if (sending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Sending...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            val label = if (totalSelected <= 1) "Send Now" else "Send to $totalSelected Chats"
                            Text(label, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SharedItemPreviewCard(item: StagedShareItem) {
    val badge = AttachmentPolicy.fileBadgeLabel(item.displayName, item.messageType)
    val badgeColor = badgeColorForExtension(badge)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
    ) {
        if (item.messageType == "image") {
            Box(modifier = Modifier.size(84.dp)) {
                AsyncImage(
                    model = File(item.localFilePath),
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = badgeColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = if (item.messageType == "audio") Icons.Filled.AudioFile else Icons.Filled.Description,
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
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.width(150.dp)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${badge} • ${MediaUtils.formatBytes(item.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun RecipientRow(
    title: String,
    subtitle: String,
    avatarBase64: String?,
    isGroup: Boolean,
    isSelfChat: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = title,
                avatarBase64 = avatarBase64,
                size = 44.dp,
                isGroup = isGroup,
                isSelfChat = isSelfChat
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = CircleShape,
                modifier = Modifier
                    .size(26.dp)
                    .border(
                        width = 1.5.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
            ) {
                if (selected) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

fun badgeColorForExtension(extUpper: String): Color = when (extUpper.uppercase()) {
    "PDF" -> Color(0xFFE53935)
    "DOC", "DOCX" -> Color(0xFF1E88E5)
    "PPT", "PPTX" -> Color(0xFFFB8C00)
    "ZIP" -> Color(0xFF8E24AA)
    "MP3", "FLAC", "WAV", "OGG", "AAC" -> Color(0xFF00897B)
    else -> Color(0xFF546E7A)
}
