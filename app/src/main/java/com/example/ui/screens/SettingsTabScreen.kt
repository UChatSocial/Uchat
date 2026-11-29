package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.media.CallAudioController
import com.example.media.MediaUtils
import com.example.media.StorageAccessManager
import com.example.ui.components.AppIconPickerSection
import com.example.ui.components.AppUpdateSection
import com.example.ui.components.ChatDoodleBackground
import com.example.ui.components.OfficialVerifiedBlue
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.theme.AppIconManager
import com.example.ui.theme.LocalUChatColors
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemeModeManager
import com.example.ui.theme.UChatAccentPresets
import com.example.viewmodel.UChatViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTabScreen(
    viewModel: UChatViewModel,
    onSignOut: () -> Unit,
    onOpenAdminPanel: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val profileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val configuredUpdateRepo by viewModel.configuredUpdateRepo.collectAsStateWithLifecycle()
    val storageSummary by viewModel.storageSummary.collectAsStateWithLifecycle()
    val linkedDevices by viewModel.linkedDevicesState.collectAsStateWithLifecycle()
    val currentAppIcon by AppIconManager.currentIcon.collectAsStateWithLifecycle()
    val syncIconAccent by AppIconManager.syncAccentWithIcon.collectAsStateWithLifecycle()
    val currentThemeMode by ThemeModeManager.themeMode.collectAsStateWithLifecycle()
    val grantedStorageFolder by StorageAccessManager.folderLabel.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data

    LaunchedEffect(Unit) {
        viewModel.refreshStorageSummary()
        viewModel.refreshLinkedDevices()
    }

    var showEditProfileSheet by remember { mutableStateOf(false) }
    var showLinkedDevicesSheet by remember { mutableStateOf(false) }
    var showBlockedSheet by remember { mutableStateOf(false) }
    var showStorageSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var infoDialogContent by remember { mutableStateOf<Pair<String, String>?>(null) }

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = MediaUtils.queryDisplayName(context, uri) ?: "Custom MP3 Ringtone"
            viewModel.updateSettings(
                settings.copy(
                    ringtoneName = displayName.take(80),
                    ringtoneUri = uri.toString().take(500)
                )
            )
            viewModel.showStatus("Ringtone set to $displayName")
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.showStatus(if (granted) "Android notifications enabled" else "Notification permission denied")
    }

    val storageTreeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            StorageAccessManager.saveGrantedTreeUri(context, treeUri)
            viewModel.showStatus("Storage access folder updated")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Account & Profile Card
        item {
            SettingsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showEditProfileSheet = true }
                        .padding(16.dp)
                        .testTag("settings_edit_profile_card"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        name = profile?.displayName ?: "UChat",
                        avatarBase64 = profile?.avatarBase64,
                        size = 62.dp,
                        online = true
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = profile?.displayName ?: "Loading...",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (profile?.isAdminAccount() == true) {
                                Spacer(Modifier.width(6.dp))
                                VerifiedBlueBadge(size = 18.dp, contentDescription = "Official UChat Admin")
                            }
                        }
                        Text(
                            text = "@${profile?.username ?: ""}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = profile?.about ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Icon(Icons.Filled.Edit, contentDescription = "Edit profile", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Admin Panel Entry (exclusively visible on the official @UChat admin account)
        if (profile?.isAdminAccount() == true) {
            item {
                Surface(
                    color = OfficialVerifiedBlue.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, OfficialVerifiedBlue.copy(alpha = 0.36f), RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenAdminPanel)
                        .testTag("settings_admin_panel_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = OfficialVerifiedBlue,
                            shape = CircleShape,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = "Open Admin Panel",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Admin Panel",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(Modifier.width(6.dp))
                                VerifiedBlueBadge(size = 16.dp, contentDescription = "Admin protected")
                            }
                            Text(
                                text = "Dashboard, Official Service Channels & All Members • Passcode protected",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Linked Devices (WhatsApp Web-style QR Login)
        item {
            val activeWebCount = linkedDevices.count { it.deviceType.equals("web", ignoreCase = true) }
            SettingsCard {
                ActionSettingsRow(
                    icon = Icons.Filled.Devices,
                    title = "Linked Devices",
                    subtitle = if (activeWebCount > 0) {
                        "$activeWebCount web browser(s) connected • Scan QR to link another"
                    } else {
                        "Use UChat on your computer via QR code"
                    },
                    onClick = { showLinkedDevicesSheet = true },
                    testTag = "settings_linked_devices_row"
                )
            }
        }

        // App Updates Section
        item {
            AppUpdateSection(
                currentVersionLabel = viewModel.currentVersionLabel,
                configuredRepo = configuredUpdateRepo,
                updateState = updateState,
                onCheckForUpdate = { viewModel.checkForAppUpdate(silent = false) },
                onDownloadAndInstall = { release ->
                    viewModel.downloadAndInstallUpdate(release, autoLaunchInstall = true, silent = false)
                },
                onInstallReadyUpdate = { viewModel.triggerInPlaceInstall(context) },
                onOpenUpdateUrl = { url -> viewModel.openAppUpdateUrl(context, url) },
                onSaveRepo = { raw -> viewModel.saveUpdateRepo(raw) }
            )
        }

        // Privacy Section
        item {
            SectionTitle(Icons.Filled.Security, "Privacy")
            SettingsCard {
                if (profile != null) {
                    ToggleRow("Last Seen Visibility", "Allow contacts to see your last active time", profile.showLastSeen) {
                        viewModel.updatePrivacy(it, profile.showOnline, profile.showAbout, profile.readReceipts, profile.discoverable)
                    }
                    CardDivider()
                    ToggleRow("Online Status", "Show green dot when you are active", profile.showOnline) {
                        viewModel.updatePrivacy(profile.showLastSeen, it, profile.showAbout, profile.readReceipts, profile.discoverable)
                    }
                    CardDivider()
                    ToggleRow("About Visibility", "Display your status line on profile previews", profile.showAbout) {
                        viewModel.updatePrivacy(profile.showLastSeen, profile.showOnline, it, profile.readReceipts, profile.discoverable)
                    }
                    CardDivider()
                    ToggleRow("Read Receipts", "Show blue double-ticks when messages are read", profile.readReceipts) {
                        viewModel.updatePrivacy(profile.showLastSeen, profile.showOnline, profile.showAbout, it, profile.discoverable)
                    }
                    CardDivider()
                    ActionSettingsRow(
                        icon = Icons.Filled.Block,
                        title = "Blocked Users",
                        subtitle = "${blockedUsers.size} blocked",
                        onClick = { showBlockedSheet = true },
                        testTag = "settings_blocked_users_row"
                    )
                }
            }
        }

        // Notifications & Ringtone Section
        item {
            SectionTitle(Icons.Filled.Notifications, "Notifications & Ringtone")
            SettingsCard {
                ToggleRow("Message Notifications", "In-app & Android alerts for direct messages", settings.msgNotif) {
                    if (it && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    viewModel.updateSettings(settings.copy(msgNotif = it))
                }
                CardDivider()
                ToggleRow("Group Notifications", "Alert on new group messages", settings.groupNotif) {
                    viewModel.updateSettings(settings.copy(groupNotif = it))
                }
                CardDivider()
                ToggleRow("Call Notifications", "Incoming ringtone & missed call alerts", settings.callNotif) {
                    viewModel.updateSettings(settings.copy(callNotif = it))
                }
                CardDivider()
                ToggleRow("Sound & Ringtone", "Play ringtone and ringback audio", settings.soundEnabled) {
                    viewModel.updateSettings(settings.copy(soundEnabled = it))
                }
                CardDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { ringtonePicker.launch(arrayOf("audio/*")) }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("settings_pick_ringtone_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Call Ringtone (MP3 / Audio)", style = MaterialTheme.typography.titleSmall)
                        Text(settings.ringtoneName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        CallAudioController.previewRingtoneOnce(context, settings.ringtoneUri, scope)
                    }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Preview ringtone", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                CardDivider()
                Text(
                    text = "Local Android notifications fire while UChat is active over Supabase Realtime.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        // Appearance Section
        item {
            SectionTitle(Icons.Filled.Palette, "Appearance")
            SettingsCard {
                // App Theme Mode (Light / Dark / System) — Light Mode default
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "App Theme",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Switch between clean Light Mode, OLED Dark Mode, or System default",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val themeOptions = listOf(
                            Triple(ThemeMode.LIGHT, "Light", Icons.Filled.LightMode),
                            Triple(ThemeMode.DARK, "Dark", Icons.Filled.DarkMode),
                            Triple(ThemeMode.SYSTEM, "System", Icons.Filled.SettingsBrightness)
                        )
                        themeOptions.forEach { (mode, label, icon) ->
                            val selected = currentThemeMode == mode
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        ThemeModeManager.selectThemeMode(context, mode)
                                    }
                                    .testTag("theme_mode_${mode.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = "$label theme",
                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }
                    }
                }
                CardDivider()
                AppIconPickerSection(
                    selectedIcon = currentAppIcon,
                    syncAccentWithIcon = syncIconAccent,
                    onSelectIcon = { chosen ->
                        if (chosen != currentAppIcon) {
                            AppIconManager.selectIcon(context, chosen)
                            if (syncIconAccent) {
                                viewModel.updateSettings(settings.copy(accentHex = chosen.accentHex))
                            }
                            viewModel.showStatus("App logo changed to ${chosen.displayName}")
                        } else if (syncIconAccent && !settings.accentHex.equals(chosen.accentHex, ignoreCase = true)) {
                            viewModel.updateSettings(settings.copy(accentHex = chosen.accentHex))
                            viewModel.showStatus("Applied ${chosen.displayName} theme accent")
                        }
                    },
                    onToggleSyncAccent = { enabled ->
                        AppIconManager.setSyncAccentWithIcon(context, enabled)
                        if (enabled) {
                            viewModel.updateSettings(settings.copy(accentHex = currentAppIcon.accentHex))
                        }
                    }
                )
                CardDivider()
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Accent Color", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val isDark = LocalUChatColors.current.isDarkTheme
                        UChatAccentPresets.forEach { preset ->
                            val selected = settings.accentHex.equals(preset.hex, ignoreCase = true)
                            val swatchColor = if (isDark) preset.primary else preset.lightPrimary
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        viewModel.updateSettings(settings.copy(accentHex = preset.hex))
                                    }
                                    .testTag("accent_${preset.name.lowercase()}")
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = preset.name,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Wallpaper,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Chat Wallpaper Pattern", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(10.dp))
                    val isDarkTheme = LocalUChatColors.current.isDarkTheme
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        listOf(
                            "doodle" to "Doodle Pattern",
                            "obsidian" to if (isDarkTheme) "Pure Dark" else "Clean Solid"
                        ).forEach { (id, label) ->
                            val active = settings.wallpaperStyle == id
                            Surface(
                                color = if (id == "doodle") {
                                    LocalUChatColors.current.chatCanvasBackground
                                } else {
                                    MaterialTheme.colorScheme.background
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (active) 2.dp else 1.dp,
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { viewModel.updateSettings(settings.copy(wallpaperStyle = id)) }
                                    .testTag("wallpaper_option_$id")
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (id == "doodle") {
                                        ChatDoodleBackground(
                                            modifier = Modifier.fillMaxSize(),
                                            patternAlpha = if (isDarkTheme) 0.34f else 0.24f
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(34.dp)
                                                    .height(9.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(LocalUChatColors.current.incomingBubble)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .width(26.dp)
                                                    .height(9.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.9f))
                                            )
                                        }
                                        Text(
                                            text = label,
                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Font Size (${(settings.fontScale * 100).toInt()}%)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = settings.fontScale.toFloat().coerceIn(0.85f, 1.25f),
                        onValueChange = { viewModel.updateSettings(settings.copy(fontScale = it.toDouble())) },
                        valueRange = 0.85f..1.25f,
                        steps = 3,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        // Storage and Data Section
        item {
            SectionTitle(Icons.Filled.Storage, "Storage and Data")
            SettingsCard {
                ActionSettingsRow(
                    icon = Icons.Filled.FolderOpen,
                    title = "Device Storage Access",
                    subtitle = if (!grantedStorageFolder.isNullOrBlank()) {
                        "Granted folder: $grantedStorageFolder • Tap to change"
                    } else {
                        "Grant folder access to save received PDF, audio, ZIP, PPT & DOC files"
                    },
                    onClick = { storageTreeLauncher.launch(null) },
                    testTag = "settings_storage_access_row"
                )
                CardDivider()
                ActionSettingsRow(
                    icon = Icons.Filled.Storage,
                    title = "Manage Storage",
                    subtitle = "${MediaUtils.formatBytes(storageSummary.totalBytes)} used • DB ${MediaUtils.formatBytes(storageSummary.databaseBytes)} • Media ${MediaUtils.formatBytes(storageSummary.totalMediaBytes)}",
                    onClick = { showStorageSheet = true },
                    testTag = "settings_manage_storage_row"
                )
                CardDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Downloaded Media (${storageSummary.totalMediaCount} files)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Stored locally on device • Messages stay safe when clearing media",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    OutlinedButton(
                        onClick = { showStorageSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("settings_open_storage_button")
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Manage")
                    }
                }
            }
        }

        // Help & Legal Section
        item {
            SectionTitle(Icons.AutoMirrored.Filled.HelpOutline, "Help & Legal")
            SettingsCard {
                ActionSettingsRow(
                    icon = Icons.Filled.Info,
                    title = "Help Center",
                    subtitle = "Messaging, voice notes, channels & calling guide",
                    onClick = {
                        infoDialogContent = "UChat Help Center" to
                            "• Search anyone by their unique @username in Chats -> New Chat.\n" +
                            "• Long-press any message to reply, react, star, forward, copy, edit, or delete.\n" +
                            "• Tap the mic icon in chat to record voice notes with live waveform preview.\n" +
                            "• Create public Channels where only admins post and followers react in real time."
                    }
                )
                CardDivider()
                ActionSettingsRow(
                    icon = Icons.Filled.ReportProblem,
                    title = "Report a Problem",
                    subtitle = "Send a bug report or abuse ticket",
                    onClick = { showReportDialog = true },
                    testTag = "settings_report_problem_row"
                )
                CardDivider()
                ActionSettingsRow(
                    icon = Icons.Filled.Gavel,
                    title = "Terms and Conditions",
                    subtitle = "uchatsocial.pages.dev/terms",
                    trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                    onClick = {
                        runCatching {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://uchatsocial.pages.dev/terms")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }.onFailure {
                            viewModel.showStatus("Unable to open Terms and Conditions link")
                        }
                    },
                    testTag = "settings_terms_row"
                )
                CardDivider()
                ActionSettingsRow(
                    icon = Icons.Filled.PrivacyTip,
                    title = "Privacy Policy",
                    subtitle = "uchatsocial.pages.dev/privacy",
                    trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                    onClick = {
                        runCatching {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://uchatsocial.pages.dev/privacy")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }.onFailure {
                            viewModel.showStatus("Unable to open Privacy Policy link")
                        }
                    },
                    testTag = "settings_privacy_policy_row"
                )
            }
        }

        // Sign Out
        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                    contentColor = MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("settings_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("Sign Out", fontWeight = FontWeight.Bold)
            }
        }
    }

    // Edit Profile Modal Sheet
    if (showEditProfileSheet && profile != null) {
        EditProfileSheet(
            profile = profile,
            viewModel = viewModel,
            onDismiss = { showEditProfileSheet = false }
        )
    }

    // Linked Devices Modal Sheet
    if (showLinkedDevicesSheet) {
        LinkedDevicesSheet(
            viewModel = viewModel,
            onDismiss = { showLinkedDevicesSheet = false }
        )
    }

    // Storage and Data Modal Sheet
    if (showStorageSheet) {
        StorageAndDataSheet(
            viewModel = viewModel,
            onDismiss = {
                showStorageSheet = false
                viewModel.refreshStorageSummary()
            }
        )
    }

    // Blocked Users Sheet
    if (showBlockedSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBlockedSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp).padding(bottom = 24.dp)) {
                Text("Blocked Users", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                if (blockedUsers.isEmpty()) {
                    Text("You haven't blocked anyone.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    blockedUsers.forEach { b ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(b.displayName, style = MaterialTheme.typography.titleSmall)
                                Text("@${b.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { viewModel.unblockUser(b.blockedUid) }) {
                                Text("Unblock")
                            }
                        }
                    }
                }
            }
        }
    }

    // Report Problem Dialog
    if (showReportDialog) {
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Report a Problem") },
            text = {
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(1000) },
                    label = { Text("Describe the issue") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitReport("app_feedback", details)
                        showReportDialog = false
                    },
                    enabled = details.isNotBlank()
                ) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Info Dialog
    infoDialogContent?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { infoDialogContent = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text(title) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { infoDialogContent = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun CardDivider() {
    HorizontalDivider(
        color = LocalUChatColors.current.divider,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String = "",
    trailingIcon: ImageVector? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailingIcon != null) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = "Open external link",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileSheet(
    profile: UserProfile,
    viewModel: UChatViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf(profile.username) }
    var displayName by remember { mutableStateOf(profile.displayName) }
    var about by remember { mutableStateOf(profile.about) }
    var avatarBase64 by remember { mutableStateOf(profile.avatarBase64) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = MediaUtils.compressUriToBase64(context, uri, 320, 140_000)
                if (compressed != null) avatarBase64 = compressed
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Edit Profile", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier.clickable {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            ) {
                UserAvatar(name = displayName.ifBlank { username }, avatarBase64 = avatarBase64, size = 82.dp)
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.BottomEnd).size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.CameraAlt,
                            contentDescription = "Change photo",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(24) },
                label = { Text("Username") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text("Display name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = about,
                onValueChange = { about = it.take(160) },
                label = { Text("About / Status") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            if (errorMsg != null) {
                Spacer(Modifier.height(8.dp))
                Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    errorMsg = null
                    saving = true
                    viewModel.updateMyProfile(profile.username, username, displayName, about, avatarBase64) { res ->
                        saving = false
                        res.onSuccess {
                            viewModel.showStatus("Profile updated")
                            onDismiss()
                        }.onFailure { ex ->
                            errorMsg = ex.message ?: "Failed to update profile"
                        }
                    }
                },
                enabled = !saving && username.length >= 3 && displayName.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(if (saving) "Saving..." else "Save Profile", fontWeight = FontWeight.Bold)
            }
        }
    }
}
