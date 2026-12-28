package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CommentsDisabled
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.data.security.AppLockManager
import com.example.data.security.AppLockMode
import com.example.media.CallAudioController
import com.example.media.MediaUtils
import com.example.media.StorageAccessManager
import com.example.ui.components.AppUpdateSection
import com.example.ui.components.AutoLockTimerCrownPickerCard
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassDivider
import com.example.ui.components.GlassSubpageTopBar
import com.example.ui.components.InAppLegalPage
import com.example.ui.components.InAppLegalWebViewDialog
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppLanguageManager
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalUChatColors
import com.example.ui.theme.PrivacyAudience
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.backup.ChatBackupPreferences
import com.example.ui.theme.UChatUiPreferences
import com.example.viewmodel.UChatViewModel

private const val UCHAT_TERMS_URL = "https://uchatsocial.pages.dev/terms"
private const val UCHAT_PRIVACY_URL = "https://uchatsocial.pages.dev/privacy"

// =============================================================================
// 3. Privacy & Safety Subpage (PDF Page 5)
// =============================================================================

@Composable
fun PrivacyAndSafetySubpage(
    profile: UserProfile?,
    viewModel: UChatViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val blockedUsers by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val presenceByUid by viewModel.presenceByUidState.collectAsStateWithLifecycle()
    val profilePhotoPrivacy by UChatUiPreferences.profilePhotoPrivacy.collectAsStateWithLifecycle()
    val birthdayPrivacy by UChatUiPreferences.birthdayPrivacy.collectAsStateWithLifecycle()
    val appLockEnabled by AppLockManager.isEnabled.collectAsStateWithLifecycle()
    val appLockBiometricEnabled by AppLockManager.biometricEnabled.collectAsStateWithLifecycle()
    val appLockTimeout by AppLockManager.autoLockTimeout.collectAsStateWithLifecycle()
    val biometricReady = remember(context) { AppLockManager.isBiometricHardwareReady(context) }

    var showBlockedDialog by remember { mutableStateOf(false) }

    val showLastSeen = profile?.showLastSeen ?: true
    val showOnline = profile?.showOnline ?: true
    val readReceipts = profile?.readReceipts ?: true
    val discoverable = profile?.discoverable ?: true
    val showBio = profile?.showAbout ?: true

    fun persistBackendPrivacy(
        lastSeen: Boolean = showLastSeen,
        online: Boolean = showOnline,
        bio: Boolean = showBio,
        receipts: Boolean = readReceipts,
        vis: Boolean = discoverable,
        photo: Boolean? = null,
        birthday: Boolean? = null
    ) {
        viewModel.updatePrivacy(
            showLastSeen = lastSeen,
            showOnline = online,
            showAbout = bio,
            readReceipts = receipts,
            discoverable = vis,
            showProfilePhoto = photo,
            showBirthday = birthday
        )
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    GlassAmbientBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_privacy_safety_page"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTop + 78.dp,
                bottom = navBarBottom + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // App Lock (4-digit PIN + Screenshot-proof Liquid Glass keypad)
            item {
                GlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (appLockEnabled) {
                                    AppLockManager.openFlow(AppLockMode.DISABLE_VERIFY)
                                } else {
                                    AppLockManager.openFlow(AppLockMode.SETUP)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("privacy_app_lock_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App Lock",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (appLockEnabled) {
                                    "4-digit PIN active • Auto-lock after ${appLockTimeout.label}"
                                } else {
                                    "Protect UChat with a 4-digit PIN"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = appLockEnabled,
                            onCheckedChange = { shouldEnable ->
                                if (shouldEnable) {
                                    AppLockManager.openFlow(AppLockMode.SETUP)
                                } else {
                                    AppLockManager.openFlow(AppLockMode.DISABLE_VERIFY)
                                }
                            },
                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedBorderColor = MaterialTheme.colorScheme.primary,
                                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                uncheckedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.testTag("privacy_app_lock_switch")
                        )
                    }

                    if (appLockEnabled) {
                        GlassDivider(startIndent = 16.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { AppLockManager.openFlow(AppLockMode.CHANGE_PIN) }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("privacy_app_lock_change_pin_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Pin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Change 4-digit PIN",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Update your App Lock passcode",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (biometricReady) {
                            GlassDivider(startIndent = 16.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppLockManager.setBiometricEnabled(context, !appLockBiometricEnabled)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("privacy_app_lock_biometric_row"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Fingerprint,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Unlock with Fingerprint",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Use biometrics on the App Lock screen",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = appLockBiometricEnabled,
                                    onCheckedChange = { enabled ->
                                        AppLockManager.setBiometricEnabled(context, enabled)
                                    },
                                    colors = androidx.compose.material3.SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                                        checkedBorderColor = MaterialTheme.colorScheme.primary,
                                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        uncheckedBorderColor = MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier.testTag("privacy_app_lock_biometric_switch")
                                )
                            }
                        }

                        // Auto-Lock Timer (1 min default up to 24 hours) with infinite crowning scroll wheel
                        GlassDivider(startIndent = 16.dp)
                        AutoLockTimerCrownPickerCard(
                            selectedTimeout = appLockTimeout,
                            onTimeoutSelected = { timeout ->
                                AppLockManager.setAutoLockTimeout(context, timeout)
                            }
                        )
                    }
                }
            }

            // Exclusive Affiliate & Admin setting: No one can reply
            if (profile?.hasPrivilegedMessagingPerks() == true) {
                item {
                    val noReplyEnabled = profile.noOneCanReply
                    GlassCard(highlightColor = Color(0xFF1D9BF0)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.updateNoOneCanReply(!noReplyEnabled) }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("privacy_no_one_can_reply_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Color(0xFF1D9BF0).copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CommentsDisabled,
                                    contentDescription = null,
                                    tint = Color(0xFF1D9BF0),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "No one can reply",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = if (noReplyEnabled) {
                                        "Active — recipients can read your messages and see \"You cannot reply\""
                                    } else {
                                        "Block recipients from replying in your direct chats"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = noReplyEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.updateNoOneCanReply(enabled)
                                },
                                colors = androidx.compose.material3.SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    uncheckedBorderColor = MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier.testTag("privacy_no_one_can_reply_switch")
                            )
                        }
                    }
                }
            }

            item {
                GlassCard {
                    PrivacyAudienceRow(
                        title = strings.lastSeen,
                        audience = PrivacyAudience.fromBool(showLastSeen),
                        onSelect = { persistBackendPrivacy(lastSeen = it == PrivacyAudience.EVERYBODY) },
                        testTag = "privacy_last_seen"
                    )
                    GlassDivider(startIndent = 16.dp)
                    PrivacyAudienceRow(
                        title = strings.onlineStatus,
                        audience = PrivacyAudience.fromBool(showOnline),
                        onSelect = { persistBackendPrivacy(online = it == PrivacyAudience.EVERYBODY) },
                        testTag = "privacy_online_status"
                    )
                    GlassDivider(startIndent = 16.dp)
                    PrivacyAudienceRow(
                        title = strings.readReceipts,
                        audience = PrivacyAudience.fromBool(readReceipts),
                        onSelect = { persistBackendPrivacy(receipts = it == PrivacyAudience.EVERYBODY) },
                        testTag = "privacy_read_receipts"
                    )
                    GlassDivider(startIndent = 16.dp)
                    PrivacyAudienceRow(
                        title = strings.visibility,
                        audience = PrivacyAudience.fromBool(discoverable),
                        onSelect = { persistBackendPrivacy(vis = it == PrivacyAudience.EVERYBODY) },
                        testTag = "privacy_visibility"
                    )
                    GlassDivider(startIndent = 16.dp)
                    PrivacyAudienceRow(
                        title = strings.profilePhoto,
                        audience = profilePhotoPrivacy,
                        onSelect = {
                            UChatUiPreferences.setProfilePhotoPrivacy(context, it)
                            persistBackendPrivacy(photo = it == PrivacyAudience.EVERYBODY)
                        },
                        testTag = "privacy_profile_photo"
                    )
                    GlassDivider(startIndent = 16.dp)
                    PrivacyAudienceRow(
                        title = strings.bio,
                        audience = PrivacyAudience.fromBool(showBio),
                        onSelect = { persistBackendPrivacy(bio = it == PrivacyAudience.EVERYBODY) },
                        testTag = "privacy_bio"
                    )
                    GlassDivider(startIndent = 16.dp)
                    PrivacyAudienceRow(
                        title = strings.birthday,
                        audience = birthdayPrivacy,
                        onSelect = {
                            UChatUiPreferences.setBirthdayPrivacy(context, it)
                            persistBackendPrivacy(birthday = it == PrivacyAudience.EVERYBODY)
                        },
                        testTag = "privacy_birthday"
                    )
                }
            }

            // Blocked Users Card
            item {
                GlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showBlockedDialog = true }
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                            .testTag("privacy_blocked_users_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.blockedUsers,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (blockedUsers.isEmpty()) strings.noBlockedUsers else "${blockedUsers.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        GlassSubpageTopBar(
            title = strings.privacyAndSafety,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    if (showBlockedDialog) {
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("${strings.blockedUsers} (${blockedUsers.size})") },
            text = {
                if (blockedUsers.isEmpty()) {
                    Text(strings.noBlockedUsers, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        blockedUsers.forEach { user ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = user.displayName.ifBlank { user.username },
                                    avatarBase64 = presenceByUid[user.blockedUid]?.takeIf { it.showProfilePhoto }?.avatarBase64,
                                    size = 38.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.displayName.ifBlank { "@${user.username}" },
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${user.username}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { viewModel.unblockUser(user.blockedUid) }) {
                                    Text(strings.unblock, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlockedDialog = false }) { Text(strings.done) }
            }
        )
    }
}

@Composable
private fun PrivacyAudienceRow(
    title: String,
    audience: PrivacyAudience,
    onSelect: (PrivacyAudience) -> Unit,
    testTag: String
) {
    val strings = LocalAppStrings.current
    val isDark = LocalUChatColors.current.isDarkTheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf(
                PrivacyAudience.EVERYBODY to strings.everybody,
                PrivacyAudience.NOBODY to strings.nobody
            ).forEach { (option, label) ->
                val selected = audience == option
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                        .clickable { onSelect(option) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("${testTag}_${option.id}")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// =============================================================================
// 4. Alerts & Sounds Subpage (PDF Page 6)
// =============================================================================

@Composable
fun AlertsAndSoundsSubpage(
    settings: UserSettings,
    viewModel: UChatViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.showStatus(
            if (granted) "Notifications enabled" else "Notification permission denied"
        )
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = MediaUtils.queryDisplayName(context, uri) ?: "Custom Ringtone"
            viewModel.updateSettings(
                settings.copy(
                    ringtoneUri = uri.toString(),
                    ringtoneName = displayName
                )
            )
            viewModel.showStatus("Ringtone set to $displayName")
        }
    }

    fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    GlassAmbientBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_alerts_sounds_page"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTop + 78.dp,
                bottom = navBarBottom + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                GlassCard {
                    GlassSwitchRow(
                        title = strings.messageNotification,
                        subtitle = strings.messageNotificationSub,
                        checked = settings.msgNotif,
                        onCheckedChange = { enabled ->
                            if (enabled) requestNotifPermissionIfNeeded()
                            viewModel.updateSettings(settings.copy(msgNotif = enabled))
                        },
                        testTag = "alerts_message_switch"
                    )
                    GlassDivider(startIndent = 16.dp)
                    GlassSwitchRow(
                        title = strings.callNotification,
                        subtitle = strings.callNotificationSub,
                        checked = settings.callNotif,
                        onCheckedChange = { enabled ->
                            if (enabled) requestNotifPermissionIfNeeded()
                            viewModel.updateSettings(settings.copy(callNotif = enabled))
                        },
                        testTag = "alerts_call_switch"
                    )
                    GlassDivider(startIndent = 16.dp)
                    GlassSwitchRow(
                        title = strings.groupNotification,
                        subtitle = strings.groupNotificationSub,
                        checked = settings.groupNotif,
                        onCheckedChange = { enabled ->
                            if (enabled) requestNotifPermissionIfNeeded()
                            viewModel.updateSettings(settings.copy(groupNotif = enabled))
                        },
                        testTag = "alerts_group_switch"
                    )
                    GlassDivider(startIndent = 16.dp)
                    GlassSwitchRow(
                        title = strings.soundAndRingtone,
                        subtitle = strings.soundAndRingtoneSub,
                        checked = settings.soundEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.updateSettings(settings.copy(soundEnabled = enabled))
                        },
                        testTag = "alerts_sound_switch"
                    )
                }
            }

            // Custom Ringtone Picker Card
            item {
                GlassCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.customRingtone,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = settings.ringtoneName.ifBlank { "System Default" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    CallAudioController.previewRingtoneOnce(context, settings.ringtoneUri, scope)
                                },
                                modifier = Modifier.testTag("alerts_preview_ringtone_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = strings.preview,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { ringtonePickerLauncher.launch(arrayOf("audio/*")) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("alerts_pick_ringtone_button")
                            ) {
                                Text(strings.chooseAudio, fontWeight = FontWeight.SemiBold)
                            }
                            if (!settings.ringtoneUri.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.updateSettings(
                                            settings.copy(ringtoneUri = null, ringtoneName = "System Default")
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Text(strings.resetDefault)
                                }
                            }
                        }
                    }
                }
            }
        }

        GlassSubpageTopBar(
            title = strings.alertsAndSounds,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

// =============================================================================
// 5. Media & Storage Subpage (PDF Pages 6–7)
// =============================================================================

@Composable
fun MediaAndStorageSubpage(
    viewModel: UChatViewModel,
    onOpenChatBackups: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val storageSummary by viewModel.storageSummary.collectAsStateWithLifecycle()
    val autoMobile by UChatUiPreferences.autoDownloadMobile.collectAsStateWithLifecycle()
    val autoWifi by UChatUiPreferences.autoDownloadWifi.collectAsStateWithLifecycle()
    val autoRoaming by UChatUiPreferences.autoDownloadRoaming.collectAsStateWithLifecycle()
    val networkBytes by UChatUiPreferences.networkDataUsageBytes.collectAsStateWithLifecycle()
    val grantedFolder by StorageAccessManager.folderLabel.collectAsStateWithLifecycle()
    val backupConfig by ChatBackupPreferences.state.collectAsStateWithLifecycle()

    var showStorageSheet by remember { mutableStateOf(false) }
    var showDataUsageDialog by remember { mutableStateOf(false) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            StorageAccessManager.saveGrantedTreeUri(context, treeUri)
            viewModel.showStatus("Storage folder connected")
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageSummary()
        ChatBackupPreferences.loadForUser(context, viewModel.currentUserId)
    }

    val totalDataUsageBytes = networkBytes + storageSummary.totalMediaBytes

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    GlassAmbientBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_media_storage_page"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTop + 78.dp,
                bottom = navBarBottom + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Disk and Network Usage Card (PDF Page 7)
            item {
                GlassCard {
                    Text(
                        text = strings.diskAndNetworkUsage,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showStorageSheet = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("media_storage_usage_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PieChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = strings.storageUsage,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = MediaUtils.formatBytes(storageSummary.totalBytes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    GlassDivider(startIndent = 52.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDataUsageDialog = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("media_data_usage_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DataUsage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = strings.dataUsage,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = MediaUtils.formatBytes(totalDataUsageBytes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Automatic Media Download Card (PDF Page 7 — Photos/Audio/Files only, no Video!)
            item {
                GlassCard {
                    Text(
                        text = strings.autoMediaDownload,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp)
                    )
                    GlassSwitchRow(
                        title = strings.whenUsingMobileData,
                        subtitle = strings.photosAudioFiles,
                        checked = autoMobile,
                        onCheckedChange = { UChatUiPreferences.setAutoDownloadMobile(context, it) },
                        testTag = "media_auto_mobile_switch"
                    )
                    GlassDivider(startIndent = 16.dp)
                    GlassSwitchRow(
                        title = strings.whenConnectedWifi,
                        subtitle = strings.photosAudioFiles,
                        checked = autoWifi,
                        onCheckedChange = { UChatUiPreferences.setAutoDownloadWifi(context, it) },
                        testTag = "media_auto_wifi_switch"
                    )
                    GlassDivider(startIndent = 16.dp)
                    GlassSwitchRow(
                        title = strings.whenRoaming,
                        subtitle = strings.photosOnly,
                        checked = autoRoaming,
                        onCheckedChange = { UChatUiPreferences.setAutoDownloadRoaming(context, it) },
                        testTag = "media_auto_roaming_switch"
                    )
                }
            }

            // Device Storage Access (SAF) & Local Media Manager
            item {
                GlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { folderPickerLauncher.launch(null) }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("media_saf_folder_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.deviceStorageAccess,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = grantedFolder ?: "Tap to choose folder for saving received files",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    GlassDivider(startIndent = 52.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showStorageSheet = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("media_manage_downloaded_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = strings.manageDownloadedMedia,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Chat Backups (Google Drive Free App Folder)
            item {
                GlassCard {
                    val backupSubtitle = buildString {
                        append(backupConfig.frequency.label)
                        if (!backupConfig.googleEmail.isNullOrBlank()) {
                            append(" • ")
                            append(backupConfig.googleEmail)
                        } else if (backupConfig.lastBackupSizeBytes > 0L) {
                            append(" • ")
                            append(MediaUtils.formatBytes(backupConfig.lastBackupSizeBytes))
                        } else {
                            append(" • Google Drive")
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenChatBackups)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("media_chat_backups_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.chat_backups_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = backupSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        GlassSubpageTopBar(
            title = strings.mediaAndStorage,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    if (showStorageSheet) {
        StorageAndDataSheet(
            viewModel = viewModel,
            onDismiss = {
                showStorageSheet = false
                viewModel.refreshStorageSummary()
            }
        )
    }

    if (showDataUsageDialog) {
        AlertDialog(
            onDismissRequest = { showDataUsageDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text(strings.dataUsage) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${strings.storageUsage}: ${MediaUtils.formatBytes(storageSummary.totalBytes)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Downloaded Media: ${MediaUtils.formatBytes(storageSummary.totalMediaBytes)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Session Network Traffic: ${MediaUtils.formatBytes(networkBytes)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showDataUsageDialog = false }) { Text(strings.done) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        UChatUiPreferences.resetNetworkDataBytes(context)
                        showDataUsageDialog = false
                    }
                ) { Text(strings.resetStatistics) }
            }
        )
    }
}

// =============================================================================
// 6. Linked Devices Subpage (PDF Page 7)
// =============================================================================

@Composable
fun LinkedDevicesSubpage(
    viewModel: UChatViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val strings = LocalAppStrings.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    GlassAmbientBackdrop {
        LinkedDevicesBody(
            viewModel = viewModel,
            topPadding = statusBarTop + 78.dp,
            showHeader = false
        )

        GlassSubpageTopBar(
            title = strings.linkedDevices,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter),
            trailing = {
                IconButton(
                    onClick = { viewModel.refreshLinkedDevices() },
                    modifier = Modifier.testTag("linked_devices_subpage_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        )
    }
}

// =============================================================================
// 7. App Language Subpage (PDF Page 8)
// =============================================================================

@Composable
fun AppLanguageSubpage(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val currentLanguage by AppLanguageManager.language.collectAsStateWithLifecycle()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    GlassAmbientBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_app_language_page"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTop + 78.dp,
                bottom = navBarBottom + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                GlassCard {
                    AppLanguage.entries.forEachIndexed { idx, lang ->
                        val selected = lang == currentLanguage
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { AppLanguageManager.selectLanguage(context, lang) }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("language_option_${lang.code}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lang.nativeName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = lang.englishName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = strings.active,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        if (idx < AppLanguage.entries.lastIndex) {
                            GlassDivider(startIndent = 16.dp)
                        }
                    }
                }
            }
        }

        GlassSubpageTopBar(
            title = strings.appLanguage,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

// =============================================================================
// 8. Help & Legal Subpage (PDF Page 8)
// =============================================================================

@Composable
fun HelpAndLegalSubpage(
    viewModel: UChatViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val configuredRepo by viewModel.configuredUpdateRepo.collectAsStateWithLifecycle()

    var showReportDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var activeLegalPage by remember { mutableStateOf<InAppLegalPage?>(null) }

    fun openExternalUrl(url: String) {
        com.example.ui.components.UChatBrowserController.openSmartLink(context, url)
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    GlassAmbientBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_help_legal_page"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTop + 78.dp,
                bottom = navBarBottom + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                GlassCard {
                    HelpLinkRow(
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        title = strings.helpCenter,
                        subtitle = strings.helpCenterSub,
                        trailing = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        onClick = { showHelpDialog = true },
                        testTag = "help_center_row"
                    )
                    GlassDivider(startIndent = 54.dp)
                    HelpLinkRow(
                        icon = Icons.Filled.BugReport,
                        title = strings.reportProblem,
                        subtitle = strings.reportProblemSub,
                        trailing = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        onClick = { showReportDialog = true },
                        testTag = "help_report_problem_row"
                    )
                    GlassDivider(startIndent = 54.dp)
                    HelpLinkRow(
                        icon = Icons.Filled.Email,
                        title = "Contact Us",
                        subtitle = "services.uchat@gmail.com",
                        trailing = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = {
                            val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:services.uchat@gmail.com")
                                putExtra(Intent.EXTRA_EMAIL, arrayOf("services.uchat@gmail.com"))
                                putExtra(Intent.EXTRA_SUBJECT, "UChat Support")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching {
                                context.startActivity(mailIntent)
                            }.onFailure {
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("UChat Support Email", "services.uchat@gmail.com"))
                                viewModel.showStatus("No email app found. Copied services.uchat@gmail.com")
                            }
                        },
                        testTag = "help_contact_us_row"
                    )
                    GlassDivider(startIndent = 54.dp)
                    HelpLinkRow(
                        icon = Icons.Filled.Description,
                        title = strings.termsAndConditions,
                        subtitle = UCHAT_TERMS_URL,
                        trailing = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        onClick = {
                            activeLegalPage = InAppLegalPage(
                                title = strings.termsAndConditions,
                                url = UCHAT_TERMS_URL
                            )
                        },
                        testTag = "help_terms_row"
                    )
                    GlassDivider(startIndent = 54.dp)
                    HelpLinkRow(
                        icon = Icons.Filled.Policy,
                        title = strings.privacyPolicy,
                        subtitle = UCHAT_PRIVACY_URL,
                        trailing = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        onClick = {
                            activeLegalPage = InAppLegalPage(
                                title = strings.privacyPolicy,
                                url = UCHAT_PRIVACY_URL
                            )
                        },
                        testTag = "help_privacy_policy_row"
                    )
                }
            }

            item {
                AppUpdateSection(
                    currentVersionLabel = viewModel.currentVersionLabel,
                    configuredRepo = configuredRepo,
                    updateState = updateState,
                    onCheckForUpdate = { viewModel.checkForAppUpdate(silent = false) },
                    onDownloadAndInstall = { rel -> viewModel.downloadAndInstallUpdate(rel) },
                    onInstallReadyUpdate = { viewModel.triggerInPlaceInstall(context) },
                    onOpenUpdateUrl = { url -> openExternalUrl(url) },
                    onSaveRepo = { repo -> viewModel.saveUpdateRepo(repo) }
                )
            }
        }

        GlassSubpageTopBar(
            title = strings.helpAndLegal,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    activeLegalPage?.let { legalPage ->
        InAppLegalWebViewDialog(
            page = legalPage,
            onDismiss = { activeLegalPage = null }
        )
    }

    if (showHelpDialog) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showHelpDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            com.example.ui.components.ConfigureEdgeToEdgeDialogWindow(dimAmount = 0f)
            HelpCenterScreen(
                onBack = { showHelpDialog = false },
                onOpenReportProblem = {
                    showHelpDialog = false
                    showReportDialog = true
                },
                onContactSupport = {
                    val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:services.uchat@gmail.com")
                        putExtra(Intent.EXTRA_EMAIL, arrayOf("services.uchat@gmail.com"))
                        putExtra(Intent.EXTRA_SUBJECT, "UChat Support")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching {
                        context.startActivity(mailIntent)
                    }.onFailure {
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("UChat Support Email", "services.uchat@gmail.com"))
                        viewModel.showStatus("No email app found. Copied services.uchat@gmail.com")
                    }
                }
            )
        }
    }

    if (showReportDialog) {
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text(strings.reportProblem) },
            text = {
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(500) },
                    label = { Text("Describe the issue") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitReport("app_feedback", details.trim())
                        showReportDialog = false
                    },
                    enabled = details.isNotBlank(),
                    modifier = Modifier.testTag("help_submit_report_button")
                ) { Text("Submit Report") }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
internal fun GlassSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedBorderColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline
            )
        )
    }
}

@Composable
private fun HelpLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = trailing,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}
