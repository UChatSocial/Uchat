package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.UChatDeepLinks
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.data.supabase.UChatSession
import com.example.media.MediaUtils
import com.example.ui.components.AppIconPickerSection
import com.example.ui.components.ChatDoodleBackground
import com.example.ui.components.ChatSwipeGesturePickerCard
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassDivider
import com.example.ui.components.GlassSubpageTopBar
import com.example.ui.components.SwipeDirection
import com.example.ui.components.UChatWallpaperPresets
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AppIconManager
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalUChatColors
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemeModeManager
import com.example.ui.theme.UChatAccentPresets
import com.example.ui.theme.UChatIconAccentPresets
import com.example.ui.theme.UChatUiPreferences
import com.example.viewmodel.UChatViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyProfileSubpage(
    profile: UserProfile?,
    savedAccounts: List<UChatSession>,
    viewModel: UChatViewModel,
    onSwitchAccount: (UChatSession) -> Unit,
    onAddAccount: () -> Unit,
    onSignOut: () -> Unit,
    onSignOutAccount: (UChatSession) -> Unit = {},
    onSignOutAllAccounts: () -> Unit = onSignOut,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val savedBirthday by UChatUiPreferences.birthday.collectAsStateWithLifecycle()
    val presenceByUid by viewModel.presenceByUidState.collectAsStateWithLifecycle()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isTesterLocked = BuildConfig.TESTER_ONLY_BUILD || profile?.userId?.startsWith("tst_") == true
    val isDark = LocalUChatColors.current.isDarkTheme

    val testerExpirySummary = remember(profile?.createdAt) {
        val createdMs = profile?.createdAt?.epochMillis
        if (createdMs != null && createdMs > 0L) {
            val expiresMs = createdMs + 7L * 24L * 60L * 60L * 1000L
            val remainingMs = (expiresMs - System.currentTimeMillis()).coerceAtLeast(0L)
            val daysLeft = ((remainingMs + 86_399_999L) / 86_400_000L).toInt()
            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(expiresMs))
            if (daysLeft <= 1) "Less than 1 day left • Auto-deletes $dateStr"
            else "$daysLeft days remaining • Auto-deletes $dateStr"
        } else {
            "Automatically suspended & deleted after 7 days"
        }
    }

    var displayName by remember(profile?.userId, profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var username by remember(profile?.userId, profile?.username) { mutableStateOf(profile?.username.orEmpty()) }
    var bio by remember(profile?.userId, profile?.about) { mutableStateOf(profile?.about.orEmpty()) }
    var avatarBase64 by remember(profile?.userId, profile?.avatarBase64) { mutableStateOf(profile?.avatarBase64) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showBirthdayPicker by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showOtherAccountsPicker by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = MediaUtils.compressProfilePhotoToBase64(context, uri)
                if (compressed != null) {
                    avatarBase64 = compressed
                    profile?.let { current ->
                        viewModel.updateMyProfile(
                            currentUsername = current.username,
                            newUsername = username.ifBlank { current.username },
                            displayName = displayName.ifBlank { current.displayName },
                            about = bio,
                            avatarBase64 = compressed
                        ) { res ->
                            res.onSuccess { viewModel.showStatus("Profile photo updated") }
                                .onFailure { viewModel.showStatus(it.message ?: "Could not update photo") }
                        }
                    }
                }
            }
        }
    }

    GlassAmbientBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .testTag("settings_my_profile_page"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTop + 78.dp,
                bottom = navBarBottom + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Centered Large Avatar Picker
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .then(
                                if (!isTesterLocked) {
                                    Modifier.clickable {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .testTag("profile_change_photo_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(110.dp)
                                .clip(CircleShape)
                                .border(
                                    2.5.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary
                                        )
                                    ),
                                    CircleShape
                                )
                                .padding(4.dp)
                        ) {
                            UserAvatar(
                                name = displayName.ifBlank { username.ifBlank { "U" } },
                                avatarBase64 = avatarBase64,
                                size = 102.dp
                            )
                        }
                        if (!isTesterLocked) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(34.dp)
                                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = strings.changePhoto,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (isTesterLocked) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
                                RoundedCornerShape(50)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Exclusive Tester Account • Profile Locked",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Text(
                                    text = strings.changePhoto,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        val shareHandle = (profile?.username?.takeIf { it.isNotBlank() } ?: username).trim().removePrefix("@").lowercase()
                        if (shareHandle.isNotBlank()) {
                            val profileLink = UChatDeepLinks.profileWebLink(shareHandle)
                            OutlinedButton(
                                onClick = {
                                    val shareText = UChatDeepLinks.profileShareMessage(shareHandle)
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Chat with @$shareHandle on UChat")
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(sendIntent, "Share UChat Profile"))
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("profile_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Share Profile",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("UChat Profile Link", profileLink))
                                        viewModel.showStatus("Profile link copied: $profileLink")
                                    }
                                    .testTag("profile_copy_link_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy profile link",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }

            // Profile Details Form Card (Read-only locked card for Exclusive Tester accounts)
            if (isTesterLocked) {
                item {
                    GlassCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Admin-Managed Test Profile",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = strings.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = displayName.ifBlank { "@$username" },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.testTag("tester_readonly_display_name")
                                )
                            }
                            GlassDivider()
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = strings.username,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "@${username.ifBlank { "tester" }}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.testTag("tester_readonly_username")
                                )
                            }
                            GlassDivider()
                            Text(
                                text = "Name, username, photo, and profile details are locked on Exclusive Tester builds. You can log out below and log back in on this same device using the credentials provided by Admin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    GlassCard(highlightColor = Color(0xFFF59E0B).copy(alpha = 0.65f)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .testTag("tester_seven_day_notice_card"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "7-Day Account Notice",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                )
                            }
                            Text(
                                text = testerExpirySummary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "After 7 days, this Exclusive Tester account will be automatically suspended and permanently deleted from the server. Admin can also delete this account at any time. Linked Devices is disabled and this ID cannot be used on any other device or in the main UChat app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                item {
                    GlassCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(60) },
                            label = { Text(strings.displayName) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_display_name_input")
                        )
                        OutlinedTextField(
                            value = username,
                            onValueChange = {
                                username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(24)
                            },
                            label = { Text(strings.username) },
                            prefix = { Text("@") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_username_input")
                        )
                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it.take(160) },
                            label = { Text(strings.bio) },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_bio_input")
                        )

                        // Birthday Row
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { showBirthdayPicker = true }
                                .testTag("profile_birthday_row")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Cake,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.birthday,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = savedBirthday.ifBlank { strings.addBirthday },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (savedBirthday.isNotBlank()) {
                                            MaterialTheme.colorScheme.onBackground
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                                if (savedBirthday.isNotBlank()) {
                                    TextButton(
                                        onClick = {
                                            UChatUiPreferences.setBirthday(context, "")
                                            viewModel.updateMyBirthday("")
                                        }
                                    ) {
                                        Text(strings.cancel, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        if (errorMsg != null) {
                            Text(
                                text = errorMsg.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Button(
                            onClick = {
                                val current = profile ?: return@Button
                                errorMsg = null
                                saving = true
                                viewModel.updateMyProfile(
                                    currentUsername = current.username,
                                    newUsername = username,
                                    displayName = displayName,
                                    about = bio,
                                    avatarBase64 = avatarBase64,
                                    birthday = savedBirthday
                                ) { res ->
                                    saving = false
                                    res.onSuccess {
                                        viewModel.showStatus("Profile saved")
                                    }.onFailure { err ->
                                        errorMsg = err.message ?: "Failed to save profile"
                                    }
                                }
                            },
                            enabled = !saving && username.length >= 3 && displayName.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("profile_save_button")
                        ) {
                            Text(
                                text = if (saving) "..." else strings.saveChanges,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            }

            // Accounts & Add Account Card (hidden on Exclusive Tester builds/accounts)
            if (!isTesterLocked) {
            item {
                GlassCard {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = strings.savedAccounts,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp)
                        )
                        savedAccounts.forEachIndexed { idx, acc ->
                            val isCurrent = acc.userId == profile?.userId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isCurrent) { onSwitchAccount(acc) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("saved_account_${acc.username}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = acc.displayName.ifBlank { acc.username },
                                    avatarBase64 = if (isCurrent) avatarBase64 else presenceByUid[acc.userId]?.avatarBase64,
                                    size = 40.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = acc.displayName.ifBlank { acc.username },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${acc.username}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = strings.active,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            if (idx < savedAccounts.lastIndex) {
                                GlassDivider(startIndent = 68.dp)
                            }
                        }

                        if (savedAccounts.isNotEmpty()) {
                            GlassDivider(startIndent = 16.dp)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onAddAccount)
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("profile_add_account_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = strings.addAccount,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            }

            // Log Out Card
            item {
                GlassCard(highlightColor = MaterialTheme.colorScheme.error.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSignOutConfirm = true }
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                            .testTag("profile_logout_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.logOut,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        GlassSubpageTopBar(
            title = strings.myProfile,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    if (showBirthdayPicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showBirthdayPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val formatted = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
                            UChatUiPreferences.setBirthday(context, formatted)
                            viewModel.updateMyBirthday(formatted)
                        }
                        showBirthdayPicker = false
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showBirthdayPicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showSignOutConfirm) {
        val otherAccounts = remember(savedAccounts, profile?.userId, isTesterLocked) {
            if (isTesterLocked) emptyList() else savedAccounts.filterNot { it.userId == profile?.userId }
        }
        val hasMultipleAccounts = otherAccounts.isNotEmpty()
        AlertDialog(
            onDismissRequest = {
                showSignOutConfirm = false
                showOtherAccountsPicker = false
            },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = {
                Text(
                    text = if (hasMultipleAccounts) "Log out of UChat" else strings.logOutConfirmTitle,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (!hasMultipleAccounts) {
                    Text(strings.logOutConfirmBody)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "You have ${savedAccounts.size} accounts signed in on this device. Choose how you want to log out:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // 1. Log out current account (auto-switches to another saved account)
                        OutlinedButton(
                            onClick = {
                                showSignOutConfirm = false
                                showOtherAccountsPicker = false
                                onSignOut()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("logout_current_account_button")
                        ) {
                            Text(
                                text = "Log out @${profile?.username ?: "current"}",
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // 2. Log out another account
                        OutlinedButton(
                            onClick = { showOtherAccountsPicker = !showOtherAccountsPicker },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("logout_another_account_button")
                        ) {
                            Text(
                                text = if (showOtherAccountsPicker) "Hide other accounts" else "Log out another account",
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (showOtherAccountsPicker) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                otherAccounts.forEach { acc ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(
                                            name = acc.displayName.ifBlank { acc.username },
                                            avatarBase64 = presenceByUid[acc.userId]?.avatarBase64,
                                            size = 34.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = acc.displayName.ifBlank { acc.username },
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "@${acc.username}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                onSignOutAccount(acc)
                                                if (otherAccounts.size <= 1) {
                                                    showOtherAccountsPicker = false
                                                    showSignOutConfirm = false
                                                }
                                            },
                                            modifier = Modifier.testTag("logout_other_${acc.username}")
                                        ) {
                                            Text(
                                                text = strings.logOut,
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Log out all accounts
                        Button(
                            onClick = {
                                showSignOutConfirm = false
                                showOtherAccountsPicker = false
                                onSignOutAllAccounts()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("logout_all_accounts_button")
                        ) {
                            Text(
                                text = "Log out all accounts (${savedAccounts.size})",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (!hasMultipleAccounts) {
                    Button(
                        onClick = {
                            showSignOutConfirm = false
                            onSignOut()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("confirm_single_logout_button")
                    ) { Text(strings.logOut) }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        showOtherAccountsPicker = false
                    }
                ) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun ChatAndDisplaySubpage(
    settings: UserSettings,
    viewModel: UChatViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val strings = LocalAppStrings.current
    val extended = LocalUChatColors.current
    val isDark = extended.isDarkTheme
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val currentThemeMode by ThemeModeManager.themeMode.collectAsStateWithLifecycle()
    val selectedAppIcon by AppIconManager.currentIcon.collectAsStateWithLifecycle()
    val syncAccentWithIcon by AppIconManager.syncAccentWithIcon.collectAsStateWithLifecycle()
    val bubbleCornerDp by UChatUiPreferences.bubbleCornerDp.collectAsStateWithLifecycle()
    val swipeLeftToRightAction by UChatUiPreferences.chatSwipeAction.collectAsStateWithLifecycle()
    val swipeRightToLeftAction by UChatUiPreferences.chatSwipeRightToLeftAction.collectAsStateWithLifecycle()

    // Map fontScale (0.85..1.35) to Telegram-style display text size 12..24 sp
    var textSizeSp by remember(settings.fontScale) {
        val mapped = ((settings.fontScale.toFloat() - 0.85f) / 0.50f * 12f + 12f).coerceIn(12f, 24f)
        mutableFloatStateOf(mapped)
    }
    var cornerSlider by remember(bubbleCornerDp) { mutableFloatStateOf(bubbleCornerDp.toFloat()) }

    val allAccents = remember { UChatAccentPresets + UChatIconAccentPresets }

    GlassAmbientBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_chat_display_page"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTop + 78.dp,
                bottom = navBarBottom + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Message Text Size + Live Chat Bubble Preview (PDF Page 4)
            item {
                GlassCard {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.messageTextSize,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${textSizeSp.roundToInt()}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = textSizeSp,
                            onValueChange = { textSizeSp = it },
                            onValueChangeFinished = {
                                val nextScale = (0.85 + ((textSizeSp - 12f) / 12f) * 0.50).coerceIn(0.85, 1.35)
                                viewModel.updateSettings(settings.copy(fontScale = nextScale))
                            },
                            valueRange = 12f..24f,
                            steps = 11,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("chat_display_text_size_slider")
                        )

                        // Live Interactive Chat Preview Canvas
                        val previewCorner by animateDpAsState(
                            targetValue = cornerSlider.roundToInt().dp,
                            label = "previewCorner"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(188.dp)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(
                                    1.dp,
                                    if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                                    RoundedCornerShape(18.dp)
                                )
                        ) {
                            ChatDoodleBackground(
                                wallpaperStyle = settings.wallpaperStyle,
                                modifier = Modifier.fillMaxSize()
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                // Incoming bubble preview
                                Surface(
                                    color = extended.incomingBubble,
                                    shape = RoundedCornerShape(
                                        topStart = previewCorner,
                                        topEnd = previewCorner,
                                        bottomEnd = previewCorner,
                                        bottomStart = 4.dp
                                    ),
                                    modifier = Modifier.border(
                                        1.dp,
                                        extended.incomingBubbleBorder,
                                        RoundedCornerShape(
                                            topStart = previewCorner,
                                            topEnd = previewCorner,
                                            bottomEnd = previewCorner,
                                            bottomStart = 4.dp
                                        )
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "Good morning! \uD83D\uDC4B",
                                            fontSize = (textSizeSp * 0.85f).sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            Text(
                                                text = "Do you know what time it is?",
                                                fontSize = textSizeSp.sp,
                                                color = extended.onIncomingBubble
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "00:20",
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                // Outgoing bubble preview
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        color = extended.outgoingBubble,
                                        shape = RoundedCornerShape(
                                            topStart = previewCorner,
                                            topEnd = previewCorner,
                                            bottomStart = previewCorner,
                                            bottomEnd = 4.dp
                                        ),
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .border(
                                                1.dp,
                                                extended.outgoingBubbleBorder,
                                                RoundedCornerShape(
                                                    topStart = previewCorner,
                                                    topEnd = previewCorner,
                                                    bottomStart = previewCorner,
                                                    bottomEnd = 4.dp
                                                )
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.Bottom
                                        ) {
                                            Text(
                                                text = "It's morning in Tokyo \uD83D\uDE0E",
                                                fontSize = textSizeSp.sp,
                                                color = extended.onOutgoingBubble
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "00:20",
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Icon(
                                                imageVector = Icons.Filled.DoneAll,
                                                contentDescription = null,
                                                tint = extended.readTickBlue,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // Change Chat Wallpaper Gallery (Telegram-style doodles & colors)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Wallpaper,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = strings.changeChatWallpaper,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(UChatWallpaperPresets, key = { it.id }) { preset ->
                                val selected = settings.wallpaperStyle.equals(preset.id, ignoreCase = true)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clickable {
                                            viewModel.updateSettings(settings.copy(wallpaperStyle = preset.id))
                                        }
                                        .testTag("wallpaper_preset_${preset.id}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 74.dp, height = 94.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    ) {
                                        ChatDoodleBackground(
                                            wallpaperStyle = preset.id,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(5.dp)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        GlassDivider(startIndent = 16.dp)

                        // Quick Light / Dark Mode Switch Row (PDF Page 4)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK
                                    ThemeModeManager.selectThemeMode(context, next)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("chat_display_quick_theme_toggle"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = if (isDark) strings.switchToLightMode else strings.switchToDarkMode,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (isDark) strings.darkMode else strings.lightMode,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 2. Color Theme & Mode Selector
            item {
                GlassCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = strings.colorTheme,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(12.dp))

                        // Light / Dark / System pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Triple(ThemeMode.LIGHT, strings.lightMode, Icons.Filled.LightMode),
                                Triple(ThemeMode.DARK, strings.darkMode, Icons.Filled.DarkMode),
                                Triple(ThemeMode.SYSTEM, strings.systemDefault, Icons.Filled.Wallpaper)
                            ).forEach { (mode, label, icon) ->
                                val active = currentThemeMode == mode
                                Surface(
                                    color = if (active) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(
                                            width = if (active) 1.5.dp else 1.dp,
                                            color = if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { ThemeModeManager.selectThemeMode(context, mode) }
                                        .testTag("theme_mode_${mode.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Accent color swatches
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(allAccents, key = { it.hex }) { accent ->
                                val selected = settings.accentHex.equals(accent.hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(accent.primary, accent.secondary)
                                            )
                                        )
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onBackground else Color.White.copy(alpha = 0.3f),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            viewModel.updateSettings(settings.copy(accentHex = accent.hex))
                                        }
                                        .testTag("accent_swatch_${accent.name}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = accent.name,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Manage Chat Container Corner (Message Corners) — PDF Pages 4–5
            item {
                GlassCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.messageCorners,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${cornerSlider.roundToInt()} dp",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Slider(
                            value = cornerSlider,
                            onValueChange = {
                                cornerSlider = it
                                UChatUiPreferences.setBubbleCornerDp(context, it.roundToInt())
                            },
                            valueRange = 4f..26f,
                            steps = 21,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_display_corner_slider")
                        )
                    }
                }
            }

            // 4. App Icon Picker (PDF Page 5)
            item {
                GlassCard {
                    AppIconPickerSection(
                        selectedIcon = selectedAppIcon,
                        syncAccentWithIcon = syncAccentWithIcon,
                        onSelectIcon = { icon ->
                            AppIconManager.selectIcon(context, icon)
                            if (syncAccentWithIcon) {
                                viewModel.updateSettings(settings.copy(accentHex = icon.accentHex))
                            }
                            viewModel.showStatus("App icon updated to ${icon.displayName}")
                        },
                        onToggleSyncAccent = { enabled ->
                            AppIconManager.setSyncAccentWithIcon(context, enabled)
                            if (enabled) {
                                viewModel.updateSettings(settings.copy(accentHex = selectedAppIcon.accentHex))
                            }
                        }
                    )
                }
            }

            // 5. Chat List Swipe Gesture — Left to Right (3D Crowning Scroll Wheel + No Action)
            item {
                GlassCard {
                    ChatSwipeGesturePickerCard(
                        selectedAction = swipeLeftToRightAction,
                        strings = strings,
                        direction = SwipeDirection.LEFT_TO_RIGHT,
                        title = "${strings.chatListSwipeGesture} (Left → Right)",
                        subtitle = "Swipe from left edge past middle to run this action",
                        testTagPrefix = "swipe_ltr",
                        onActionSelected = { option ->
                            UChatUiPreferences.setChatSwipeAction(context, option)
                        }
                    )
                }
            }

            // 6. Chat List Swipe Gesture — Right to Left (3D Crowning Scroll Wheel + No Action)
            item {
                GlassCard {
                    ChatSwipeGesturePickerCard(
                        selectedAction = swipeRightToLeftAction,
                        strings = strings,
                        direction = SwipeDirection.RIGHT_TO_LEFT,
                        title = "${strings.chatListSwipeGesture} (Right → Left)",
                        subtitle = "Swipe from right edge past middle to run this action",
                        testTagPrefix = "swipe_rtl",
                        onActionSelected = { option ->
                            UChatUiPreferences.setChatSwipeRightToLeftAction(context, option)
                        }
                    )
                }
            }
        }

        GlassSubpageTopBar(
            title = strings.chatAndDisplay,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}
