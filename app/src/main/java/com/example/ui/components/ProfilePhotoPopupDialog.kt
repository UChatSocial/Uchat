package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.UserProfile
import com.example.media.MediaUtils
import com.example.ui.theme.LocalUChatColors
import com.example.ui.theme.PrivacyAudience
import com.example.ui.theme.UChatUiPreferences

/**
 * WhatsApp-inspired centered Profile Photo Popup:
 * - Square profile photo (respecting showProfilePhoto privacy) with a subtle top scrim displaying the name.
 * - Sleek bottom action bar with two primary icons:
 *   1. Message icon -> opens the chat directly.
 *   2. Info (i) icon -> opens UserDetailsPrivacyDialog showing Name, Username, Bio & Birthday
 *      strictly filtered to fields meant for everyone.
 * - Tapping the square photo (when visible) expands into FullScreenImageViewer.
 */
@Composable
fun ProfilePhotoPopupDialog(
    profile: UserProfile,
    displayTitle: String,
    isSelf: Boolean,
    presenceNowMs: Long = System.currentTimeMillis(),
    onDismiss: () -> Unit,
    onOpenChat: () -> Unit
) {
    val localBirthday by UChatUiPreferences.birthday.collectAsStateWithLifecycle()
    val localPhotoPrivacy by UChatUiPreferences.profilePhotoPrivacy.collectAsStateWithLifecycle()
    val localBirthdayPrivacy by UChatUiPreferences.birthdayPrivacy.collectAsStateWithLifecycle()

    val isService = profile.isServiceNotificationAccount()
    val canShowPhoto = if (isService || isSelf) {
        true
    } else {
        profile.showProfilePhoto
    }
    val effectivePhoto = if (canShowPhoto && !isService) profile.avatarBase64?.takeIf { it.isNotBlank() } else null
    val effectiveBirthday = if (isSelf) {
        profile.birthday.ifBlank { localBirthday }
    } else {
        profile.birthday
    }
    val canShowBirthday = if (isSelf) {
        localBirthdayPrivacy == PrivacyAudience.EVERYBODY && effectiveBirthday.isNotBlank()
    } else {
        profile.showBirthday && effectiveBirthday.isNotBlank()
    }
    val canShowBio = profile.showAbout && profile.about.isNotBlank()

    var showDetailsDialog by remember { mutableStateOf(false) }
    var showFullScreenPhoto by remember { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val popupScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.84f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "profile_popup_scale"
    )

    if (showFullScreenPhoto && effectivePhoto != null) {
        FullScreenImageViewer(
            payload = FullScreenImagePayload(
                title = displayTitle,
                subtitle = if (!isService && profile.username.isNotBlank()) "@${profile.username}" else "Profile photo",
                mediaValue = effectivePhoto
            ),
            onDismiss = { showFullScreenPhoto = false }
        )
        return
    }

    if (showDetailsDialog) {
        UserDetailsPrivacyDialog(
            profile = profile,
            displayTitle = displayTitle,
            isSelf = isSelf,
            visiblePhoto = effectivePhoto,
            visibleBio = if (canShowBio) profile.about else null,
            visibleBirthday = if (canShowBirthday) effectiveBirthday else null,
            presenceNowMs = presenceNowMs,
            onDismiss = {
                showDetailsDialog = false
                onDismiss()
            },
            onOpenChat = {
                showDetailsDialog = false
                onDismiss()
                onOpenChat()
            }
        )
        return
    }

    val isUrl = remember(effectivePhoto) {
        effectivePhoto != null &&
            (effectivePhoto.startsWith("https://") || effectivePhoto.startsWith("http://"))
    }
    val decodedBmp = remember(effectivePhoto) {
        if (effectivePhoto != null && !isUrl) MediaUtils.decodeBase64ToImageBitmap(effectivePhoto) else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        ConfigureEdgeToEdgeDialogWindow(dimAmount = 0f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .safeSystemBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            val barColor = if (LocalUChatColors.current.isDarkTheme) {
                Color(0xFF131B20)
            } else {
                Color(0xFF172127)
            }
            val actionTint = Color(0xFF25D366)

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = barColor,
                shadowElevation = 18.dp,
                modifier = Modifier
                    .padding(horizontal = 36.dp)
                    .widthIn(max = 310.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = popupScale
                        scaleY = popupScale
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("profile_photo_popup_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Square Profile Photo area with top name scrim (matches WhatsApp layout)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .background(Color(0xFF1E2A32))
                            .clickable(enabled = effectivePhoto != null) {
                                showFullScreenPhoto = true
                            }
                            .testTag("profile_popup_image_area"),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isService -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF0B2418)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                        contentDescription = "UChat Service Notification logo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(0.76f)
                                    )
                                }
                            }
                            isUrl -> {
                                AsyncImage(
                                    model = effectivePhoto,
                                    contentDescription = "$displayTitle profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            decodedBmp != null -> {
                                Image(
                                    bitmap = decodedBmp,
                                    contentDescription = "$displayTitle profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.36f),
                                                    Color(0xFF17222B)
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = displayTitle.trim().take(1).uppercase().ifBlank { "U" },
                                        fontSize = 84.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                            }
                        }

                        // Subtle dark gradient across the top edge for the contact name
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.56f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(horizontal = 14.dp, vertical = 11.dp)
                        ) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .testTag("profile_popup_title")
                            )
                            if (profile.hasVerifiedBadge()) {
                                Spacer(Modifier.width(5.dp))
                                VerifiedBlueBadge(size = 16.dp)
                            }
                        }
                    }

                    // Bottom Action Bar: Message (Left) and Info "i" (Right)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .background(barColor),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clickable {
                                    onDismiss()
                                    onOpenChat()
                                }
                                .testTag("profile_popup_message_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Message,
                                contentDescription = "Open chat with $displayTitle",
                                tint = actionTint,
                                modifier = Modifier.size(25.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clickable { showDetailsDialog = true }
                                .testTag("profile_popup_info_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "View details for $displayTitle",
                                tint = actionTint,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Privacy-filtered User Details dialog opened from the "i" button in ProfilePhotoPopupDialog.
 * Only displays public details meant for everyone (Name, Username, plus Bio / Birthday / Presence
 * strictly when enabled for Everybody).
 */
@Composable
fun UserDetailsPrivacyDialog(
    profile: UserProfile,
    displayTitle: String,
    isSelf: Boolean,
    visiblePhoto: String?,
    visibleBio: String?,
    visibleBirthday: String?,
    presenceNowMs: Long = System.currentTimeMillis(),
    onDismiss: () -> Unit,
    onOpenChat: () -> Unit
) {
    val isDark = LocalUChatColors.current.isDarkTheme
    val isService = profile.isServiceNotificationAccount()
    val hidePresence = profile.hidesPresenceAndCalls()
    val isOnline = !isSelf && !hidePresence && profile.isCurrentlyOnline(presenceNowMs)
    val lastSeenLabel = if (!isSelf && !hidePresence && !isOnline && profile.showLastSeen && profile.lastSeen != null) {
        "Last seen ${formatTimeOnly(profile.lastSeen)}"
    } else null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ConfigureEdgeToEdgeDialogWindow(dimAmount = 0f)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .safeSystemBarsPadding()
                .padding(vertical = 16.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (isDark) Color(0xFF121822) else Color.White,
                shadowElevation = 20.dp,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 380.dp)
                    .heightIn(max = maxHeight)
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                        RoundedCornerShape(24.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("user_details_privacy_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isService) "Service Notification" else "User Details",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close details",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    UserAvatar(
                        name = displayTitle,
                        avatarBase64 = visiblePhoto,
                        size = 86.dp,
                        online = isOnline && !hidePresence,
                        showOfflineDot = !isSelf && profile.showOnline && !hidePresence,
                        isSelfChat = isSelf && visiblePhoto == null,
                        isServiceNotification = isService
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = profile.displayName.ifBlank { displayTitle },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (profile.hasVerifiedBadge()) {
                            Spacer(Modifier.width(6.dp))
                            VerifiedBlueBadge(size = 19.dp)
                        }
                    }

                    if (!isSelf && !hidePresence && (profile.showOnline || lastSeenLabel != null)) {
                        Spacer(Modifier.height(6.dp))
                        PresenceStatusPill(
                            online = isOnline,
                            lastSeenText = lastSeenLabel
                        )
                    } else if (isService) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Official UChat notification",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (!isService) {
                        Spacer(Modifier.height(16.dp))

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDark) Color.White.copy(alpha = 0.05f) else Color(0xFFF4F7FB),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                UserDetailFieldRow(
                                    icon = Icons.Filled.Person,
                                    label = "Name",
                                    value = profile.displayName.ifBlank { displayTitle }
                                )
                                if (profile.username.isNotBlank()) {
                                    HorizontalDivider(
                                        color = LocalUChatColors.current.divider.copy(alpha = 0.5f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                    UserDetailFieldRow(
                                        icon = Icons.Filled.AlternateEmail,
                                        label = "Username",
                                        value = "@${profile.username}"
                                    )
                                }
                                if (!visibleBio.isNullOrBlank()) {
                                    HorizontalDivider(
                                        color = LocalUChatColors.current.divider.copy(alpha = 0.5f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                    UserDetailFieldRow(
                                        icon = Icons.Filled.Info,
                                        label = "Bio",
                                        value = visibleBio
                                    )
                                }
                                if (!visibleBirthday.isNullOrBlank()) {
                                    HorizontalDivider(
                                        color = LocalUChatColors.current.divider.copy(alpha = 0.5f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                    UserDetailFieldRow(
                                        icon = Icons.Filled.Cake,
                                        label = "Birthday",
                                        value = visibleBirthday
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(0.4f)
                        ) {
                            Text("Close")
                        }
                        Button(
                            onClick = onOpenChat,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.6f)
                                .height(46.dp)
                                .testTag("user_details_open_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Message", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserDetailFieldRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}
