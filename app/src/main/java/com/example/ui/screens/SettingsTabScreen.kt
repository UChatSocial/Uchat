package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.data.supabase.UChatSession
import com.example.media.MediaUtils
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassDivider
import com.example.ui.components.GlassIconTile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AppLanguageManager
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalUChatColors
import com.example.viewmodel.UChatViewModel
import kotlinx.coroutines.launch

private enum class SettingsSubpage {
    MY_PROFILE,
    CHAT_AND_DISPLAY,
    PRIVACY_AND_SAFETY,
    ALERTS_AND_SOUNDS,
    MEDIA_AND_STORAGE,
    CHAT_BACKUPS,
    LINKED_DEVICES,
    APP_LANGUAGE,
    HELP_AND_LEGAL
}

private data class SettingsMenuEntry(
    val subpage: SettingsSubpage,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badgeColor: Color,
    val testTag: String,
    val enabled: Boolean = true
)

@Composable
fun SettingsTabScreen(
    viewModel: UChatViewModel,
    onSignOut: () -> Unit,
    onSignOutAccount: (UChatSession) -> Unit = {},
    onSignOutAllAccounts: () -> Unit = onSignOut,
    onOpenAdminPanel: () -> Unit = {},
    onOpenProfileQr: () -> Unit = {},
    savedAccounts: List<UChatSession> = emptyList(),
    onSwitchAccount: (UChatSession) -> Unit = {},
    onAddAccount: () -> Unit = {}
) {
    val profileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val isTesterLocked = BuildConfig.TESTER_ONLY_BUILD || profile?.userId?.startsWith("tst_") == true
    var activeSubpage by remember { mutableStateOf<SettingsSubpage?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageSummary()
    }
    LaunchedEffect(isTesterLocked, activeSubpage) {
        if (isTesterLocked && activeSubpage == SettingsSubpage.LINKED_DEVICES) {
            activeSubpage = null
        }
    }

    AnimatedContent(
        targetState = activeSubpage,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 4 } + fadeOut())
            }
        },
        label = "settings_subpage_transition"
    ) { page ->
        when (page) {
            null -> SettingsMainOverview(
                profile = profile,
                settings = settings,
                isTesterLocked = isTesterLocked,
                viewModel = viewModel,
                onOpenSubpage = { activeSubpage = it },
                onOpenAdminPanel = onOpenAdminPanel,
                onOpenProfileQr = onOpenProfileQr
            )
            SettingsSubpage.MY_PROFILE -> MyProfileSubpage(
                profile = profile,
                savedAccounts = savedAccounts,
                viewModel = viewModel,
                onSwitchAccount = onSwitchAccount,
                onAddAccount = onAddAccount,
                onSignOut = onSignOut,
                onSignOutAccount = onSignOutAccount,
                onSignOutAllAccounts = onSignOutAllAccounts,
                onBack = { activeSubpage = null }
            )
            SettingsSubpage.CHAT_AND_DISPLAY -> ChatAndDisplaySubpage(
                settings = settings,
                viewModel = viewModel,
                onBack = { activeSubpage = null }
            )
            SettingsSubpage.PRIVACY_AND_SAFETY -> PrivacyAndSafetySubpage(
                profile = profile,
                viewModel = viewModel,
                onBack = { activeSubpage = null }
            )
            SettingsSubpage.ALERTS_AND_SOUNDS -> AlertsAndSoundsSubpage(
                settings = settings,
                viewModel = viewModel,
                onBack = { activeSubpage = null }
            )
            SettingsSubpage.MEDIA_AND_STORAGE -> MediaAndStorageSubpage(
                viewModel = viewModel,
                onOpenChatBackups = { activeSubpage = SettingsSubpage.CHAT_BACKUPS },
                onBack = { activeSubpage = null }
            )
            SettingsSubpage.CHAT_BACKUPS -> ChatBackupsSubpage(
                viewModel = viewModel,
                onBack = { activeSubpage = SettingsSubpage.MEDIA_AND_STORAGE }
            )
            SettingsSubpage.LINKED_DEVICES -> if (!isTesterLocked) {
                LinkedDevicesSubpage(
                    viewModel = viewModel,
                    onBack = { activeSubpage = null }
                )
            } else {
                SettingsMainOverview(
                    profile = profile,
                    settings = settings,
                    isTesterLocked = true,
                    viewModel = viewModel,
                    onOpenSubpage = { activeSubpage = it },
                    onOpenAdminPanel = onOpenAdminPanel,
                    onOpenProfileQr = onOpenProfileQr
                )
            }
            SettingsSubpage.APP_LANGUAGE -> AppLanguageSubpage(
                onBack = { activeSubpage = null }
            )
            SettingsSubpage.HELP_AND_LEGAL -> HelpAndLegalSubpage(
                viewModel = viewModel,
                onBack = { activeSubpage = null }
            )
        }
    }
}

@Composable
private fun SettingsMainOverview(
    profile: UserProfile?,
    settings: UserSettings,
    isTesterLocked: Boolean,
    viewModel: UChatViewModel,
    onOpenSubpage: (SettingsSubpage) -> Unit,
    onOpenAdminPanel: () -> Unit,
    onOpenProfileQr: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val isDark = LocalUChatColors.current.isDarkTheme
    val currentLanguage by AppLanguageManager.language.collectAsStateWithLifecycle()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val quickAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && profile != null) {
            scope.launch {
                val compressed = MediaUtils.compressProfilePhotoToBase64(context, uri)
                if (compressed != null) {
                    viewModel.updateMyProfile(
                        currentUsername = profile.username,
                        newUsername = profile.username,
                        displayName = profile.displayName,
                        about = profile.about,
                        avatarBase64 = compressed
                    ) { res ->
                        res.onSuccess { viewModel.showStatus("Profile photo updated") }
                            .onFailure { viewModel.showStatus(it.message ?: "Failed to update photo") }
                    }
                }
            }
        }
    }

    val primaryEntries = remember(strings, currentLanguage, isTesterLocked) {
        buildList {
            add(
                SettingsMenuEntry(
                    subpage = SettingsSubpage.MY_PROFILE,
                    title = strings.myProfile,
                    subtitle = if (isTesterLocked) "Locked tester profile • Log out" else strings.myProfileSub,
                    icon = Icons.Filled.Person,
                    badgeColor = Color(0xFF3B82F6),
                    testTag = "settings_row_my_profile"
                )
            )
            add(
                SettingsMenuEntry(
                    subpage = SettingsSubpage.CHAT_AND_DISPLAY,
                    title = strings.chatAndDisplay,
                    subtitle = strings.chatAndDisplaySub,
                    icon = Icons.Filled.ChatBubble,
                    badgeColor = Color(0xFFF59E0B),
                    testTag = "settings_row_chat_display"
                )
            )
            add(
                SettingsMenuEntry(
                    subpage = SettingsSubpage.PRIVACY_AND_SAFETY,
                    title = strings.privacyAndSafety,
                    subtitle = strings.privacyAndSafetySub,
                    icon = Icons.Filled.Shield,
                    badgeColor = Color(0xFF22C55E),
                    testTag = "settings_row_privacy_safety"
                )
            )
            add(
                SettingsMenuEntry(
                    subpage = SettingsSubpage.ALERTS_AND_SOUNDS,
                    title = strings.alertsAndSounds,
                    subtitle = strings.alertsAndSoundsSub,
                    icon = Icons.Filled.Notifications,
                    badgeColor = Color(0xFFEF4444),
                    testTag = "settings_row_alerts_sounds"
                )
            )
            add(
                SettingsMenuEntry(
                    subpage = SettingsSubpage.MEDIA_AND_STORAGE,
                    title = strings.mediaAndStorage,
                    subtitle = strings.mediaAndStorageSub,
                    icon = Icons.Filled.Storage,
                    badgeColor = Color(0xFF0EA5E9),
                    testTag = "settings_row_media_storage"
                )
            )
            add(
                SettingsMenuEntry(
                    subpage = SettingsSubpage.LINKED_DEVICES,
                    title = strings.linkedDevices,
                    subtitle = if (isTesterLocked) "Disabled on test accounts" else strings.linkedDevicesSub,
                    icon = Icons.Filled.Devices,
                    badgeColor = if (isTesterLocked) Color(0xFF94A3B8) else Color(0xFFA855F7),
                    testTag = "settings_row_linked_devices",
                    enabled = !isTesterLocked
                )
            )
            add(
                SettingsMenuEntry(
                    subpage = SettingsSubpage.APP_LANGUAGE,
                    title = strings.appLanguage,
                    subtitle = "${currentLanguage.nativeName} (${currentLanguage.englishName})",
                    icon = Icons.Filled.Language,
                    badgeColor = Color(0xFF6366F1),
                    testTag = "settings_row_app_language"
                )
            )
        }
    }

    val query = searchQuery.trim()
    val filteredEntries = remember(primaryEntries, query) {
        if (query.isBlank()) primaryEntries
        else primaryEntries.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.subtitle.contains(query, ignoreCase = true)
        }
    }
    val showHelpEntry = query.isBlank() ||
        strings.helpAndLegal.contains(query, ignoreCase = true) ||
        strings.helpAndLegalSub.contains(query, ignoreCase = true)

    GlassAmbientBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_main_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTop + 12.dp,
                bottom = navBarBottom + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar with top-left circular glass QR Code icon & top-right circular glass Search icon
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.80f),
                            modifier = Modifier
                                .size(42.dp)
                                .border(
                                    1.dp,
                                    if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.08f),
                                    CircleShape
                                )
                        ) {
                            IconButton(
                                onClick = onOpenProfileQr,
                                modifier = Modifier.testTag("settings_qr_code_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QrCode2,
                                    contentDescription = "My Profile QR Code",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.80f),
                            modifier = Modifier
                                .size(42.dp)
                                .border(
                                    1.dp,
                                    if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.08f),
                                    CircleShape
                                )
                        ) {
                            IconButton(
                                onClick = {
                                    searchExpanded = !searchExpanded
                                    if (!searchExpanded) searchQuery = ""
                                },
                                modifier = Modifier.testTag("settings_search_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                                    contentDescription = strings.searchSettings,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = searchExpanded) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(strings.searchSettings) },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.85f),
                                focusedContainerColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.95f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .testTag("settings_search_input")
                        )
                    }
                }
            }

            // Centered Profile Pic + Name + @username (PDF Page 2)
            if (query.isBlank()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .then(
                                    if (!isTesterLocked) {
                                        Modifier.clickable {
                                            quickAvatarPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .testTag("settings_profile_avatar_hero")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(106.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                                Color(0xFF7C4DFF).copy(alpha = 0.35f)
                                            )
                                        )
                                    )
                                    .border(
                                        width = 2.dp,
                                        brush = Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.7f),
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                            )
                                        ),
                                        shape = CircleShape
                                    )
                                    .padding(4.dp)
                            ) {
                                UserAvatar(
                                    name = profile?.displayName?.ifBlank { profile.username } ?: "UChat",
                                    avatarBase64 = profile?.avatarBase64,
                                    size = 98.dp
                                )
                            }
                            if (!isTesterLocked) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(32.dp)
                                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.CameraAlt,
                                            contentDescription = strings.changePhoto,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = profile?.displayName?.ifBlank { "@${profile.username}" } ?: "UChat User",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (profile?.hasVerifiedBadge() == true) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = "Verified",
                                    tint = Color(0xFF1D9BF0),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "@${profile?.username ?: "username"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (isTesterLocked) {
                            val daysLeftText = remember(profile?.createdAt) {
                                val createdMs = profile?.createdAt?.epochMillis
                                if (createdMs != null && createdMs > 0L) {
                                    val expiresMs = createdMs + 7L * 24L * 60L * 60L * 1000L
                                    val remMs = (expiresMs - System.currentTimeMillis()).coerceAtLeast(0L)
                                    val days = ((remMs + 86_399_999L) / 86_400_000L).toInt()
                                    if (days <= 1) "Test ID • <1 day left (auto-deletes after 7 days)"
                                    else "Test ID • ${days}d left (auto-deletes after 7 days)"
                                } else {
                                    "Exclusive Tester • Auto-deletes after 7 days"
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        Color(0xFFF59E0B).copy(alpha = 0.36f),
                                        RoundedCornerShape(50)
                                    )
                                    .testTag("settings_tester_expiry_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = daysLeftText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Exclusive @UChat Admin Panel Glass Card (preserved for @UChat admin account)
            if (profile?.isAdminAccount() == true && query.isBlank()) {
                item {
                    GlassCard(highlightColor = Color(0xFF1D9BF0)) {
                        SettingsGlassRow(
                            icon = Icons.Filled.AdminPanelSettings,
                            badgeColor = Color(0xFF1D9BF0),
                            title = strings.adminPanel,
                            subtitle = strings.adminPanelSub,
                            onClick = onOpenAdminPanel,
                            testTag = "settings_admin_panel_button"
                        )
                    }
                }
            }

            // Main Grouped Glassmorphic Settings Card (7 Core Entries from PDF Page 2)
            if (filteredEntries.isNotEmpty()) {
                item {
                    GlassCard {
                        filteredEntries.forEachIndexed { idx, entry ->
                            SettingsGlassRow(
                                icon = entry.icon,
                                badgeColor = entry.badgeColor,
                                title = entry.title,
                                subtitle = entry.subtitle,
                                enabled = entry.enabled,
                                onClick = {
                                    if (entry.enabled) {
                                        onOpenSubpage(entry.subpage)
                                    }
                                },
                                testTag = entry.testTag
                            )
                            if (idx < filteredEntries.lastIndex) {
                                GlassDivider(startIndent = 66.dp)
                            }
                        }
                    }
                }
            }

            // Help & Legal Glass Card at Bottom (PDF Page 8)
            if (showHelpEntry) {
                item {
                    GlassCard {
                        SettingsGlassRow(
                            icon = Icons.AutoMirrored.Filled.HelpOutline,
                            badgeColor = Color(0xFF14B8A6),
                            title = strings.helpAndLegal,
                            subtitle = strings.helpAndLegalSub,
                            onClick = { onOpenSubpage(SettingsSubpage.HELP_AND_LEGAL) },
                            testTag = "settings_row_help_legal"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGlassRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.48f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconTile(
            icon = icon,
            containerColor = badgeColor
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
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
            imageVector = if (enabled) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Filled.Lock,
            contentDescription = if (enabled) null else "Disabled",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier.size(if (enabled) 20.dp else 18.dp)
        )
    }
}
