package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminMemberRecord
import com.example.data.model.AdminReportRecord
import com.example.data.model.ReservedUsernameRecord
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfficialVerifiedBlue
import com.example.ui.components.RichTextFormattingToolbar
import com.example.ui.components.RichTextVisualTransformation
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.components.cleanupEmptyRichTagsOnDelete
import com.example.ui.components.formatFullDateTime
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.LocalUChatColors

private val MarketplaceCategories = listOf(
    "Bank",
    "Celebrity",
    "Brand",
    "Official",
    "Government",
    "Legal",
    "Reserved"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminMemberDetailScreen(
    member: AdminMemberRecord,
    busy: Boolean,
    onBack: () -> Unit,
    onToggleAffiliate: (Boolean) -> Unit,
    onToggleBlock: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onOpenTakeoverUsername: () -> Unit
) {
    BackHandler(onBack = onBack)
    val clipboard = LocalClipboardManager.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_member_detail_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("admin_member_detail_back")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to members"
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Member Profile & Details",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (member.isServiceAccount) "Automated System Account"
                                else "@${member.username}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = LocalUChatColors.current.divider)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        UserAvatar(
                            name = member.displayName.ifBlank { member.username.ifBlank { "Service Notification" } },
                            avatarBase64 = member.avatarUrl,
                            size = 78.dp,
                            online = member.online && !member.isBlocked && !member.isServiceAccount,
                            showOfflineDot = !member.isServiceAccount,
                            isServiceNotification = member.isServiceAccount
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = member.displayName.ifBlank { member.username.ifBlank { "Service Notification" } },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (member.hasVerifiedBadge()) {
                                Spacer(Modifier.width(6.dp))
                                VerifiedBlueBadge(size = 20.dp)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (member.isServiceAccount || member.username.isBlank()) {
                                "No username • Official UChat Automated Account"
                            } else {
                                "@${member.username}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (member.isAdmin) {
                                RoleBadgePill("Official Admin", OfficialVerifiedBlue)
                            }
                            if (member.isAffiliate) {
                                RoleBadgePill("UChat Affiliate", OfficialVerifiedBlue)
                            }
                            if (member.isServiceAccount) {
                                RoleBadgePill("Service Account", Color(0xFF25D366))
                            }
                            if (member.isBlocked) {
                                RoleBadgePill("Blocked", MaterialTheme.colorScheme.error)
                            } else if (member.isRecentlyActive()) {
                                RoleBadgePill("Active", Color(0xFF25D366))
                            } else {
                                RoleBadgePill("Inactive", MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!member.discoverable) {
                                RoleBadgePill("Private Account", Color(0xFFFFB300))
                            }
                            if (member.noOneCanReply || member.isServiceAccount) {
                                RoleBadgePill("No One Can Reply", Color(0xFF7C4DFF))
                            }
                        }
                    }
                }

                // Account Timestamps & Identity Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Account Details & Timestamps",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (!member.isServiceAccount) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = "Email Address",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (member.email.isNotBlank() && member.emailVerified) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "Email verified",
                                                tint = Color(0xFF25D366),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Verified",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF25D366),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    Text(
                                        text = when {
                                            member.email.isNotBlank() -> member.email
                                            !member.hasServerEmailField -> "Run supabase_admin_member_details.sql to load email"
                                            else -> "No email linked"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = if (member.email.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("admin_member_detail_email_value")
                                    )
                                }
                                if (member.email.isNotBlank()) {
                                    IconButton(
                                        onClick = { clipboard.setText(AnnotatedString(member.email)) },
                                        modifier = Modifier.testTag("admin_member_copy_email_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = "Copy Email Address",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = LocalUChatColors.current.divider)
                        }
                        DetailKeyValueRow(
                            label = "Account Created",
                            value = formatFullDateTime(member.createdAt),
                            testTag = "admin_member_created_at_value"
                        )
                        HorizontalDivider(color = LocalUChatColors.current.divider)
                        DetailKeyValueRow(
                            label = "Last Seen",
                            value = if (member.isServiceAccount) "Always automated"
                            else if (member.online) "Online right now (${formatFullDateTime(member.lastSeen)})"
                            else formatFullDateTime(member.lastSeen)
                        )
                        HorizontalDivider(color = LocalUChatColors.current.divider)
                        DetailKeyValueRow(
                            label = "Last Profile Update",
                            value = formatFullDateTime(member.updatedAt)
                        )
                        HorizontalDivider(color = LocalUChatColors.current.divider)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "User ID",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = member.userId,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(member.userId)) }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy User ID",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (member.about.isNotBlank()) {
                            HorizontalDivider(color = LocalUChatColors.current.divider)
                            DetailKeyValueRow(label = "Bio / About", value = member.about)
                        }
                        if (member.birthday.isNotBlank()) {
                            HorizontalDivider(color = LocalUChatColors.current.divider)
                            DetailKeyValueRow(label = "Birthday", value = member.birthday)
                        }
                    }
                }

                // Device, IP Address & Location Card (Admin-only)
                if (!member.isServiceAccount) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                            .testTag("admin_member_device_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Device, IP & Location",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (!member.hasServerDeviceFields) {
                                Text(
                                    text = "Run supabase_admin_member_details.sql in Supabase SQL Editor, then refresh to load device model, IP address, and location.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            } else {
                                DetailKeyValueRow(
                                    label = "Device Model",
                                    value = member.deviceName.ifBlank { "Not recorded yet" },
                                    testTag = "admin_member_detail_device_value"
                                )
                                HorizontalDivider(color = LocalUChatColors.current.divider)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "IP Address",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = member.ipAddress.ifBlank { "Not recorded yet" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = if (member.ipAddress.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("admin_member_detail_ip_value")
                                        )
                                    }
                                    if (member.ipAddress.isNotBlank()) {
                                        IconButton(
                                            onClick = { clipboard.setText(AnnotatedString(member.ipAddress)) },
                                            modifier = Modifier.testTag("admin_member_copy_ip_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = "Copy IP Address",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = LocalUChatColors.current.divider)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.LocationOn,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Location / Address",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = member.location.ifBlank { "Not recorded yet" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = if (member.location.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("admin_member_detail_location_value")
                                        )
                                    }
                                    if (member.location.isNotBlank()) {
                                        IconButton(
                                            onClick = { clipboard.setText(AnnotatedString(member.location)) },
                                            modifier = Modifier.testTag("admin_member_copy_location_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = "Copy Location",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                if (member.lastLoginAt != null) {
                                    HorizontalDivider(color = LocalUChatColors.current.divider)
                                    DetailKeyValueRow(
                                        label = "Last Login Recorded",
                                        value = formatFullDateTime(member.lastLoginAt),
                                        testTag = "admin_member_detail_last_login_value"
                                    )
                                }
                                if (member.recentDevices.size > 1) {
                                    HorizontalDivider(color = LocalUChatColors.current.divider)
                                    Text(
                                        text = "Recent Devices (${member.recentDevices.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    member.recentDevices.forEach { dev ->
                                        val meta = listOfNotNull(
                                            dev.ipAddress.takeIf { it.isNotBlank() },
                                            dev.location.takeIf { it.isNotBlank() },
                                            dev.lastSeenAt?.let { formatTimestampShort(it) }
                                        ).joinToString(" • ")
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = dev.deviceName.ifBlank { "Android Device" },
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Privacy & Permissions Configuration Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Privacy & Messaging Configuration",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        DetailKeyValueRow(
                            label = "Publicly Discoverable",
                            value = if (member.discoverable) "Yes (Public)" else "No (Private Account)"
                        )
                        DetailKeyValueRow(
                            label = "No One Can Reply Mode",
                            value = if (member.noOneCanReply || member.isServiceAccount) "Enabled (Replies blocked)" else "Disabled"
                        )
                        DetailKeyValueRow(
                            label = "Read Receipts",
                            value = if (member.readReceipts) "Enabled" else "Hidden"
                        )
                        DetailKeyValueRow(
                            label = "Show Online / Last Seen",
                            value = "${if (member.showOnline) "Online visible" else "Online hidden"} • ${if (member.showLastSeen) "Last seen visible" else "Last seen hidden"}"
                        )
                    }
                }

                // Administrative Actions Card
                if (!member.isServiceAccount) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Administrative Controls",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )

                            if (!member.isAdmin) {
                                Button(
                                    onClick = { onToggleAffiliate(!member.isAffiliate) },
                                    enabled = !busy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (member.isAffiliate) {
                                            MaterialTheme.colorScheme.surface
                                        } else {
                                            OfficialVerifiedBlue
                                        },
                                        contentColor = if (member.isAffiliate) {
                                            OfficialVerifiedBlue
                                        } else {
                                            Color.White
                                        }
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_member_detail_affiliate_btn")
                                ) {
                                    VerifiedBlueBadge(size = 18.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (member.isAffiliate) {
                                            "Remove UChat Affiliate Status"
                                        } else {
                                            "Make UChat Affiliate Account"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                OutlinedButton(
                                    onClick = onOpenTakeoverUsername,
                                    enabled = !busy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_member_detail_takeover_username_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SwapHoriz,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Take @${member.username} & Assign New Username",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                OutlinedButton(
                                    onClick = { onToggleBlock(!member.isBlocked) },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_member_detail_block_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Block,
                                        contentDescription = null,
                                        tint = if (member.isBlocked) MaterialTheme.colorScheme.primary else Color(0xFFFF7043),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (member.isBlocked) "Unblock Account" else "Block Account from Messaging",
                                        color = if (member.isBlocked) MaterialTheme.colorScheme.primary else Color(0xFFFF7043),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Button(
                                    onClick = { showDeleteConfirm = true },
                                    enabled = !busy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_member_detail_delete_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteForever,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Delete Account Permanently", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text(
                                    text = "This is the primary @UChat Administrator account and has all Affiliate & Official verification perks permanently enabled.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Delete @${member.username}?") },
            text = {
                Text(
                    "This permanently deletes ${member.displayName}'s account, sessions, profile, and settings. This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun RoleBadgePill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DetailKeyValueRow(
    label: String,
    value: String,
    testTag: String? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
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
            color = MaterialTheme.colorScheme.onSurface,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

private data class ReplySenderChoice(
    val userId: String,
    val displayName: String,
    val username: String,
    val isAdmin: Boolean
) {
    val label: String
        get() = if (isAdmin) "${displayName.ifBlank { "UChat" }} (@${username.ifBlank { "UChat" }} • Admin)"
        else "${displayName.ifBlank { username }} (@$username • Affiliate)"
}

@Composable
fun AdminReportFullScreen(
    report: AdminReportRecord,
    reporterMember: AdminMemberRecord?,
    targetMember: AdminMemberRecord? = null,
    adminProfile: UserProfile?,
    affiliateMembers: List<AdminMemberRecord>,
    busy: Boolean,
    onBack: () -> Unit,
    onOpenReporterMemberDetail: (AdminMemberRecord) -> Unit,
    onOpenTargetMemberDetail: (AdminMemberRecord) -> Unit = {},
    onToggleTargetBlocked: (AdminMemberRecord, Boolean) -> Unit = { _, _ -> },
    onDeleteTargetUser: (AdminMemberRecord) -> Unit = {},
    onSendWarningToTarget: (senderUserId: String, senderLabel: String, text: String, markResolved: Boolean) -> Unit = { _, _, _, _ -> },
    onToggleResolved: () -> Unit,
    onDelete: () -> Unit,
    onSendReply: (senderUserId: String, senderLabel: String, text: String, markResolved: Boolean) -> Unit
) {
    BackHandler(onBack = onBack)

    val senderChoices = remember(adminProfile, affiliateMembers) {
        val list = mutableListOf<ReplySenderChoice>()
        val adminUid = adminProfile?.userId?.ifBlank { adminProfile.id }.orEmpty()
        if (adminUid.isNotBlank()) {
            list.add(
                ReplySenderChoice(
                    userId = adminUid,
                    displayName = adminProfile?.displayName?.ifBlank { "UChat" } ?: "UChat",
                    username = adminProfile?.username?.ifBlank { "UChat" } ?: "UChat",
                    isAdmin = true
                )
            )
        }
        affiliateMembers
            .filter { it.isAffiliate && it.userId != adminUid && !it.isServiceAccount }
            .forEach { aff ->
                list.add(
                    ReplySenderChoice(
                        userId = aff.userId,
                        displayName = aff.displayName.ifBlank { aff.username },
                        username = aff.username,
                        isAdmin = false
                    )
                )
            }
        list
    }

    var selectedSender by remember(senderChoices) {
        mutableStateOf(senderChoices.firstOrNull())
    }
    var replyFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    var markResolvedOnSend by remember { mutableStateOf(true) }
    var warningText by remember(report.id) { mutableStateOf("") }
    var markResolvedOnWarning by remember { mutableStateOf(true) }
    var confirmDeleteTarget by remember { mutableStateOf(false) }

    val isUserReport = report.category.equals("user_report", ignoreCase = true) ||
        !report.targetUid.isNullOrBlank() ||
        !report.targetUsername.isNullOrBlank()

    val categoryLabel = when (report.category.lowercase()) {
        "app_feedback" -> "Bug Report / App Feedback"
        "user_report" -> "User Report"
        else -> report.category.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
    val statusColor = if (report.isResolved) Color(0xFF25D366) else Color(0xFFFF7043)

    val reporterName = reporterMember?.displayName?.ifBlank { null }
        ?: report.reporterDisplayName.ifBlank { report.reporterUsername.ifBlank { "Unknown User" } }
    val reporterUsername = reporterMember?.username?.ifBlank { null } ?: report.reporterUsername
    val reporterCreatedAt = reporterMember?.createdAt ?: report.reporterCreatedAt
    val reporterLastSeen = reporterMember?.lastSeen ?: report.reporterLastSeen
    val reporterOnline = reporterMember?.online ?: report.reporterOnline
    val reporterAbout = reporterMember?.about?.ifBlank { null } ?: report.reporterAbout
    val reporterIsAffiliate = reporterMember?.isAffiliate ?: report.reporterIsAffiliate
    val reporterIsBlocked = reporterMember?.isBlocked ?: report.reporterIsBlocked

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_report_full_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("admin_report_detail_back")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to reports"
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isUserReport) "User Report & Admin Actions" else "Bug Report & User Details",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Submitted ${formatFullDateTime(report.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = statusColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (report.isResolved) "Resolved" else "Open",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = LocalUChatColors.current.divider)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Full Report Content Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BugReport,
                                contentDescription = null,
                                tint = OfficialVerifiedBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = categoryLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = OfficialVerifiedBlue
                            )
                        }

                        if (!report.targetUsername.isNullOrBlank() || !report.targetUid.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "Reported Target: ${
                                        if (!report.targetUsername.isNullOrBlank()) "@${report.targetUsername}"
                                        else report.targetUid.orEmpty()
                                    }",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = report.details,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp)
                            )
                        }

                        DetailKeyValueRow(
                            label = "Submitted At",
                            value = formatFullDateTime(report.createdAt)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onToggleResolved,
                                enabled = !busy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (report.isResolved) Icons.Filled.Restore else Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (report.isResolved) "Reopen Report" else "Mark Resolved")
                            }
                            OutlinedButton(
                                onClick = onDelete,
                                enabled = !busy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteForever,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Delete", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Reported User & Direct Admin Actions Card (shown for user reports)
                if (isUserReport) {
                    val targetName = targetMember?.displayName?.ifBlank { null }
                        ?: report.targetUsername?.takeIf { it.isNotBlank() }?.let { "@$it" }
                        ?: "Reported Account"
                    val targetUsername = targetMember?.username?.ifBlank { null }
                        ?: report.targetUsername?.ifBlank { null }
                        ?: ""
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                            .testTag("admin_reported_user_actions_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Flag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Reported User & Actions",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                if (targetMember != null) {
                                    TextButton(
                                        onClick = { onOpenTargetMemberDetail(targetMember) },
                                        modifier = Modifier.testTag("admin_reported_target_profile_button")
                                    ) {
                                        Text("Open Profile")
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                UserAvatar(
                                    name = targetName,
                                    avatarBase64 = targetMember?.avatarUrl,
                                    size = 52.dp,
                                    online = targetMember?.online == true && targetMember.isBlocked != true,
                                    showOfflineDot = targetMember != null
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = targetName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (targetMember?.isAffiliate == true || targetMember?.isAdmin == true) {
                                            Spacer(Modifier.width(5.dp))
                                            VerifiedBlueBadge(size = 18.dp)
                                        }
                                    }
                                    Text(
                                        text = if (targetUsername.isNotBlank()) "@$targetUsername" else "UID: ${report.targetUid.orEmpty()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (targetMember != null) {
                                    Surface(
                                        color = if (targetMember.isBlocked) MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                                        else Color(0xFF25D366).copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = if (targetMember.isBlocked) "Blocked" else "Active",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (targetMember.isBlocked) MaterialTheme.colorScheme.error else Color(0xFF25D366),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = LocalUChatColors.current.divider)
                            if (!report.targetUid.isNullOrBlank()) {
                                DetailKeyValueRow(
                                    label = "Reported User ID",
                                    value = report.targetUid
                                )
                            }
                            if (targetMember != null) {
                                DetailKeyValueRow(
                                    label = "Joined",
                                    value = formatFullDateTime(targetMember.createdAt)
                                )
                                if (targetMember.about.isNotBlank()) {
                                    DetailKeyValueRow(
                                        label = "Bio / About",
                                        value = targetMember.about
                                    )
                                }
                            } else {
                                Text(
                                    text = "Account profile not found in active member list (may already be deleted).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (targetMember != null && !targetMember.isAdmin) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { onToggleTargetBlocked(targetMember, !targetMember.isBlocked) },
                                        enabled = !busy,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (targetMember.isBlocked) Color(0xFF25D366) else Color(0xFFFF7043),
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("admin_report_block_target_button")
                                    ) {
                                        Icon(
                                            imageVector = if (targetMember.isBlocked) Icons.Filled.LockOpen else Icons.Filled.Block,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (targetMember.isBlocked) "Unblock User" else "Block User",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { confirmDeleteTarget = true },
                                        enabled = !busy,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("admin_report_delete_target_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteForever,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Delete Account", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }

                            if (!report.targetUid.isNullOrBlank()) {
                                HorizontalDivider(color = LocalUChatColors.current.divider)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = Color(0xFFFFA726),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Send Official Warning to Reported User",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = warningText,
                                    onValueChange = { warningText = it.take(1500) },
                                    label = { Text("Official warning to ${if (targetUsername.isNotBlank()) "@$targetUsername" else targetName}") },
                                    placeholder = { Text("Your account received a policy violation report. Please follow UChat community guidelines or your account may be suspended.") },
                                    minLines = 2,
                                    maxLines = 4,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_report_warning_input")
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { markResolvedOnWarning = !markResolvedOnWarning }
                                ) {
                                    Checkbox(
                                        checked = markResolvedOnWarning,
                                        onCheckedChange = { markResolvedOnWarning = it }
                                    )
                                    Text(
                                        text = "Mark report resolved after sending warning",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Button(
                                    onClick = {
                                        val sender = selectedSender ?: return@Button
                                        val cleanWarn = warningText.trim().ifBlank {
                                            "Official UChat Warning: Your account has been reported for violating UChat community guidelines. Repeated violations will result in permanent restriction."
                                        }
                                        onSendWarningToTarget(
                                            sender.userId,
                                            "@${sender.username}",
                                            cleanWarn,
                                            markResolvedOnWarning
                                        )
                                        warningText = ""
                                    },
                                    enabled = !busy && selectedSender != null,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFF7043),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("admin_report_send_warning_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Send Warning as @${selectedSender?.username ?: "UChat"}",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Reporter Full Details Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Reporter Account Details",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            if (reporterMember != null) {
                                TextButton(
                                    onClick = { onOpenReporterMemberDetail(reporterMember) }
                                ) {
                                    Text("Open Full Profile")
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UserAvatar(
                                name = reporterName,
                                avatarBase64 = reporterMember?.avatarUrl ?: report.reporterAvatarUrl,
                                size = 54.dp,
                                online = reporterOnline && !reporterIsBlocked,
                                showOfflineDot = true
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = reporterName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (reporterIsAffiliate || reporterMember?.isAdmin == true) {
                                        Spacer(Modifier.width(5.dp))
                                        VerifiedBlueBadge(size = 18.dp)
                                    }
                                }
                                Text(
                                    text = if (reporterUsername.isNotBlank()) "@$reporterUsername" else "User ID: ${report.reporterId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider(color = LocalUChatColors.current.divider)
                        DetailKeyValueRow(
                            label = "Reporter User ID",
                            value = report.reporterId
                        )
                        DetailKeyValueRow(
                            label = "Account Created Date & Time",
                            value = formatFullDateTime(reporterCreatedAt)
                        )
                        DetailKeyValueRow(
                            label = "Online / Last Seen",
                            value = if (reporterOnline) "Online now (${formatFullDateTime(reporterLastSeen)})"
                            else formatFullDateTime(reporterLastSeen)
                        )
                        if (reporterAbout.isNotBlank()) {
                            DetailKeyValueRow(
                                label = "Bio / About",
                                value = reporterAbout
                            )
                        }
                        DetailKeyValueRow(
                            label = "Account Status",
                            value = buildString {
                                append(if (reporterIsBlocked) "Blocked" else "Active")
                                if (reporterIsAffiliate) append(" • UChat Affiliate")
                            }
                        )
                    }
                }

                // Reply to Reporter Card (select Admin or any Affiliate account)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, OfficialVerifiedBlue.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            VerifiedBlueBadge(size = 20.dp)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Reply to Reporter",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Select your Admin account or any UChat Affiliate account to send a direct message reply",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = "Send Reply As:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            senderChoices.forEach { choice ->
                                val isSelected = selectedSender?.userId == choice.userId
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedSender = choice },
                                    leadingIcon = { VerifiedBlueBadge(size = 15.dp) },
                                    label = {
                                        Text(
                                            text = if (choice.isAdmin) "@${choice.username} (Admin)"
                                            else "@${choice.username} (Affiliate)"
                                        )
                                    },
                                    modifier = Modifier.testTag("admin_reply_sender_chip_${choice.username}")
                                )
                            }
                        }

                        if (affiliateMembers.none { it.isAffiliate && !it.isAdmin }) {
                            Text(
                                text = "Tip: You can promote any account to UChat Affiliate in the Members tab to reply from that affiliate identity here.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Rich text formatting toolbar for Admin / Affiliate reply
                        RichTextFormattingToolbar(
                            value = replyFieldValue,
                            onValueChange = { replyFieldValue = it }
                        )

                        OutlinedTextField(
                            value = replyFieldValue,
                            onValueChange = { next ->
                                replyFieldValue = cleanupEmptyRichTagsOnDelete(replyFieldValue, next, maxLength = 4000)
                            },
                            visualTransformation = RichTextVisualTransformation,
                            label = {
                                Text(
                                    "Message to @${reporterUsername.ifBlank { reporterName }}"
                                )
                            },
                            placeholder = {
                                Text("Write your response regarding their report...")
                            },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_report_reply_input")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { markResolvedOnSend = !markResolvedOnSend }
                        ) {
                            Checkbox(
                                checked = markResolvedOnSend,
                                onCheckedChange = { markResolvedOnSend = it }
                            )
                            Text(
                                text = "Mark report as resolved after sending reply",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Button(
                            onClick = {
                                val sender = selectedSender ?: return@Button
                                val cleanText = replyFieldValue.text.trim()
                                if (cleanText.isNotBlank()) {
                                    onSendReply(
                                        sender.userId,
                                        "@${sender.username}",
                                        cleanText,
                                        markResolvedOnSend
                                    )
                                    replyFieldValue = TextFieldValue("")
                                }
                            },
                            enabled = !busy && selectedSender != null && replyFieldValue.text.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OfficialVerifiedBlue,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_report_send_reply_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Send Reply as @${selectedSender?.username ?: "UChat"}",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmDeleteTarget && targetMember != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteTarget = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Delete @${targetMember.username}?") },
            text = {
                Text(
                    text = "This permanently deletes the reported user's account and removes their profile from UChat.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteTarget = false
                        onDeleteTargetUser(targetMember)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete Account")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteTarget = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun AdminUsernameMarketplacePage(
    reservedState: UiState<List<ReservedUsernameRecord>>,
    members: List<AdminMemberRecord>,
    busy: Boolean,
    onRetry: () -> Unit,
    onReserve: (rawUsernames: String, category: String, note: String, onSuccess: () -> Unit) -> Unit,
    onRelease: (String) -> Unit,
    onRequestTakeoverMember: (AdminMemberRecord) -> Unit
) {
    var rawUsernamesInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Brand") }
    var noteInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var showMemberPickerDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_marketplace_page"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Reserve New / Bulk Usernames Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, OfficialVerifiedBlue.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = OfficialVerifiedBlue.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Storefront,
                                    contentDescription = null,
                                    tint = OfficialVerifiedBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Username Marketplace & Protection",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Reserve bank, celebrity, brand, or legal @usernames so they appear as not available on signup.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = rawUsernamesInput,
                        onValueChange = { rawUsernamesInput = it },
                        label = { Text("Username(s) to register / reserve") },
                        placeholder = { Text("e.g. sbi, hdfcbank, rbi, viratkohli, apple") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_marketplace_usernames_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MarketplaceCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it.take(200) },
                        label = { Text("Reservation note / legal reason (optional)") },
                        placeholder = { Text("Reserved for official brand / trademark protection") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_marketplace_note_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onReserve(rawUsernamesInput, selectedCategory, noteInput) {
                                    rawUsernamesInput = ""
                                    noteInput = ""
                                }
                            },
                            enabled = !busy && rawUsernamesInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OfficialVerifiedBlue,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_marketplace_reserve_btn")
                        ) {
                            Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reserve Username(s)", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { showMemberPickerDialog = true },
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("admin_marketplace_takeover_existing_btn")
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Take Username from Existing User & Reassign",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Search bar for reserved usernames
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search reserved marketplace @usernames or category") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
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
                    .testTag("admin_marketplace_search_input")
            )
        }

        when (reservedState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Storefront,
                        title = "Marketplace unavailable",
                        body = reservedState.message,
                        action = {
                            Button(onClick = onRetry, shape = RoundedCornerShape(12.dp)) {
                                Text("Retry")
                            }
                        }
                    )
                }
            }
            is UiState.Success -> {
                val q = searchQuery.trim().lowercase().removePrefix("@")
                val filtered = reservedState.data.filter { item ->
                    q.isBlank() ||
                        item.usernameLower.lowercase().contains(q) ||
                        item.category.lowercase().contains(q) ||
                        item.note.lowercase().contains(q)
                }

                item {
                    Text(
                        text = "${filtered.size} reserved username(s) protected from public signup",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Storefront,
                            title = if (reservedState.data.isEmpty()) "No reserved usernames yet" else "No matching usernames",
                            body = "Add bank, celebrity, brand, or legal @usernames above to block them from public registration."
                        )
                    }
                } else {
                    items(filtered, key = { it.usernameLower }) { record ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                                .testTag("admin_reserved_username_${record.usernameLower}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "@${record.usernameLower}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        RoleBadgePill(record.category, OfficialVerifiedBlue)
                                    }
                                    if (record.note.isNotBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = record.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Reserved ${formatTimestampShort(record.createdAt).ifBlank { "recently" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onRelease(record.usernameLower) },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LockOpen,
                                        contentDescription = "Release username",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Release")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMemberPickerDialog) {
        AdminPickMemberForTakeoverDialog(
            members = members.filter { !it.isAdmin && !it.isServiceAccount && it.username.isNotBlank() },
            onDismiss = { showMemberPickerDialog = false },
            onSelectMember = { chosen ->
                showMemberPickerDialog = false
                onRequestTakeoverMember(chosen)
            }
        )
    }
}

@Composable
private fun AdminPickMemberForTakeoverDialog(
    members: List<AdminMemberRecord>,
    onDismiss: () -> Unit,
    onSelectMember: (AdminMemberRecord) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(members, query) {
        val q = query.trim().lowercase().removePrefix("@")
        if (q.isBlank()) members
        else members.filter {
            it.usernameLower.contains(q) || it.displayName.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = { Text("Select User to Claim @Username") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search user by @username or name") },
                    leadingIcon = { Icon(Icons.Filled.PersonSearch, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No matching user accounts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.userId }) { m ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectMember(m) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(
                                        name = m.displayName.ifBlank { m.username },
                                        avatarBase64 = m.avatarUrl,
                                        size = 36.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = m.displayName.ifBlank { m.username },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (m.hasVerifiedBadge()) {
                                                Spacer(Modifier.width(4.dp))
                                                VerifiedBlueBadge(size = 14.dp)
                                            }
                                        }
                                        Text(
                                            text = "@${m.username}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OfficialVerifiedBlue
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Take username",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun AdminTakeoverUsernameDialog(
    member: AdminMemberRecord,
    adminProfile: UserProfile? = null,
    affiliateMembers: List<AdminMemberRecord> = emptyList(),
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        newUsername: String,
        category: String,
        note: String,
        reserveOld: Boolean,
        notifyUser: Boolean,
        noticeSenderUserId: String?,
        customNoticeText: String?
    ) -> Unit
) {
    var replacementUsername by remember(member.username) {
        mutableStateOf("${member.usernameLower.take(16)}_${(100..999).random()}")
    }
    var selectedCategory by remember { mutableStateOf("Legal") }
    var note by remember { mutableStateOf("Claimed by UChat Admin for official/brand marketplace protection") }
    var reserveOld by remember { mutableStateOf(true) }
    var notifyUser by remember { mutableStateOf(true) }

    // null = Official Service Notification, non-null = Admin or Affiliate userId
    var selectedNoticeSenderId by remember(member.userId) { mutableStateOf<String?>(null) }
    var customNoticeValue by remember(member.userId) { mutableStateOf(TextFieldValue("")) }

    val extraNoticeSenders = remember(adminProfile, affiliateMembers) {
        buildList {
            val adminUid = adminProfile?.userId?.ifBlank { adminProfile.id }.orEmpty()
            if (adminProfile != null && adminUid.isNotBlank()) {
                add(
                    AdminMemberRecord(
                        userId = adminUid,
                        displayName = adminProfile.displayName.ifBlank { "UChat Admin" },
                        username = adminProfile.username.ifBlank { "uchat" },
                        usernameLower = adminProfile.username.lowercase(),
                        isAdmin = true,
                        isAffiliate = true,
                        isServiceAccount = false
                    )
                )
            }
            affiliateMembers
                .filter { it.isAffiliate && !it.isServiceAccount && it.userId != adminUid }
                .forEach { add(it) }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = {
            Text("Claim @${member.username} & Reassign")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Taking @${member.username} from ${member.displayName} will reserve @${member.username} in the Username Marketplace and assign a new username to this user.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = replacementUsername,
                    onValueChange = {
                        replacementUsername = it.trim().removePrefix("@").lowercase().take(24)
                    },
                    label = { Text("New @username for ${member.displayName}") },
                    placeholder = { Text("Leave blank to auto-generate") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_takeover_new_username_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MarketplaceCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text("Marketplace note") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { reserveOld = !reserveOld }
                ) {
                    Checkbox(checked = reserveOld, onCheckedChange = { reserveOld = it })
                    Text(
                        text = "Reserve @${member.username} in Marketplace (blocks future signup)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { notifyUser = !notifyUser }
                ) {
                    Checkbox(checked = notifyUser, onCheckedChange = { notifyUser = it })
                    Text(
                        text = "Send official notice to user",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (notifyUser) {
                    Text(
                        text = "Send Notice From:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedNoticeSenderId == null,
                            onClick = { selectedNoticeSenderId = null },
                            leadingIcon = { VerifiedBlueBadge(size = 14.dp) },
                            label = { Text("Service Notification") },
                            modifier = Modifier.testTag("takeover_sender_service")
                        )
                        extraNoticeSenders.forEach { sender ->
                            FilterChip(
                                selected = selectedNoticeSenderId == sender.userId,
                                onClick = { selectedNoticeSenderId = sender.userId },
                                leadingIcon = { VerifiedBlueBadge(size = 14.dp) },
                                label = {
                                    Text(
                                        if (sender.isAdmin) "@${sender.username} (Admin)"
                                        else "@${sender.username} (Affiliate)"
                                    )
                                },
                                modifier = Modifier.testTag("takeover_sender_${sender.username}")
                            )
                        }
                    }

                    if (selectedNoticeSenderId != null) {
                        RichTextFormattingToolbar(
                            value = customNoticeValue,
                            onValueChange = { customNoticeValue = it }
                        )
                        OutlinedTextField(
                            value = customNoticeValue,
                            onValueChange = { next ->
                                customNoticeValue = cleanupEmptyRichTagsOnDelete(customNoticeValue, next, maxLength = 2000)
                            },
                            visualTransformation = RichTextVisualTransformation,
                            label = { Text("Custom notice message (optional)") },
                            placeholder = {
                                Text("Leave blank to send standard official notice about @${member.username}")
                            },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_takeover_custom_notice_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        replacementUsername,
                        selectedCategory,
                        note,
                        reserveOld,
                        notifyUser,
                        if (notifyUser) selectedNoticeSenderId else null,
                        if (notifyUser && selectedNoticeSenderId != null) customNoticeValue.text.trim().ifBlank { null } else null
                    )
                },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OfficialVerifiedBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("admin_takeover_confirm_btn")
            ) {
                Text("Claim & Reassign")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Cancel")
            }
        }
    )
}
