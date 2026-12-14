package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminTesterAccount
import com.example.data.model.TesterApkReleaseConfig
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatTimestampShort
import com.example.ui.components.safeNavAndImePadding
import com.example.ui.theme.LocalUChatColors
import java.security.SecureRandom

private data class NewlyGeneratedTesterCreds(
    val account: AdminTesterAccount,
    val plainPassword: String
)

private fun generateStrongTesterPassword(length: Int = 10): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789@#$"
    val rng = SecureRandom()
    return buildString(length) {
        repeat(length) {
            append(chars[rng.nextInt(chars.length)])
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareInviteText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Share Exclusive Tester Invite"))
    }
}

private fun buildFullInviteMessage(account: AdminTesterAccount, plainPassword: String? = null): String = buildString {
    appendLine("You're invited to UChat Exclusive Early Testing!")
    appendLine()
    appendLine("Exclusive Tester APK Link (for your account only):")
    appendLine(account.invitePageUrl)
    appendLine()
    appendLine("Sign-In Credentials:")
    appendLine("Username: @${account.username}")
    if (!plainPassword.isNullOrBlank()) {
        appendLine("Password: $plainPassword")
    }
    appendLine()
    append("Note: Works only in the Exclusive Tester APK (not the main UChat app). Sign-Up, profile editing, and Linked Devices are disabled. Locks permanently to your phone on first login and auto-deletes after 7 days (Admin can also delete anytime).")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminTestIdsScreen(
    testersState: UiState<List<AdminTesterAccount>>,
    testerApkRelease: TesterApkReleaseConfig?,
    busy: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCreateTester: (
        username: String,
        displayName: String,
        password: String,
        note: String,
        customApkUrl: String,
        onSuccess: (AdminTesterAccount) -> Unit
    ) -> Unit,
    onSaveTesterApkRelease: (downloadUrl: String, versionName: String, onSuccess: () -> Unit) -> Unit,
    onResetDevice: (AdminTesterAccount) -> Unit,
    onSetRevoked: (AdminTesterAccount, Boolean) -> Unit,
    onDeleteTester: (AdminTesterAccount) -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showCreateSheet by remember { mutableStateOf(false) }
    var showApkLinkDialog by remember { mutableStateOf(false) }
    var newlyCreated by remember { mutableStateOf<NewlyGeneratedTesterCreds?>(null) }
    var confirmResetTarget by remember { mutableStateOf<AdminTesterAccount?>(null) }
    var confirmDeleteTarget by remember { mutableStateOf<AdminTesterAccount?>(null) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_test_ids_screen")
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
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
                                modifier = Modifier.testTag("admin_test_ids_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Admin Panel"
                                )
                            }
                            Surface(
                                color = Color(0xFF00BFA5).copy(alpha = 0.16f),
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Key,
                                        contentDescription = null,
                                        tint = Color(0xFF00BFA5),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Generate Test IDs",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Exclusive tester accounts & 1-device lock",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("admin_test_ids_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh Test IDs",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        HorizontalDivider(color = LocalUChatColors.current.divider)
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showCreateSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .safeNavAndImePadding()
                        .testTag("admin_generate_test_id_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Generate new Test ID")
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .safeNavAndImePadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Card 1: Exclusive Tester APK Link Configuration
                item {
                    TesterApkLinkCard(
                        config = testerApkRelease,
                        onEdit = { showApkLinkDialog = true }
                    )
                }

                // Card 2: One-time freshly generated credentials banner (never stored in plaintext)
                newlyCreated?.let { fresh ->
                    item {
                        NewlyGeneratedCredentialsCard(
                            creds = fresh,
                            onCopyBundle = {
                                copyToClipboard(
                                    context,
                                    "UChat Tester Invite",
                                    buildFullInviteMessage(fresh.account, fresh.plainPassword)
                                )
                                onNotify("Copied @${fresh.account.username} credentials & exclusive link")
                            },
                            onShareBundle = {
                                shareInviteText(context, buildFullInviteMessage(fresh.account, fresh.plainPassword))
                            },
                            onDismiss = { newlyCreated = null }
                        )
                    }
                }

                when (testersState) {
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
                                icon = Icons.Filled.Security,
                                title = "Unable to load Test IDs",
                                body = testersState.message,
                                action = {
                                    Button(onClick = onRefresh, shape = RoundedCornerShape(12.dp)) {
                                        Text("Retry")
                                    }
                                }
                            )
                        }
                    }
                    is UiState.Success -> {
                        val list = testersState.data
                        if (list.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Key,
                                    title = "No Exclusive Test IDs yet",
                                    body = "Tap + to generate a locked Test ID with its own exclusive APK download link. First login binds permanently to that phone.",
                                    action = {
                                        Button(
                                            onClick = { showCreateSheet = true },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("admin_empty_generate_test_id_button")
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Generate First Test ID")
                                        }
                                    }
                                )
                            }
                        } else {
                            item {
                                Text(
                                    text = "Generated Test IDs (${list.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(list, key = { it.userId }) { tester ->
                                TesterAccountCard(
                                    tester = tester,
                                    busy = busy,
                                    onCopyLink = {
                                        copyToClipboard(context, "Exclusive Tester APK Link", tester.invitePageUrl)
                                        onNotify("Copied exclusive APK link for @${tester.username}")
                                    },
                                    onShare = {
                                        shareInviteText(context, buildFullInviteMessage(tester))
                                    },
                                    onRequestResetDevice = { confirmResetTarget = tester },
                                    onToggleRevoke = { onSetRevoked(tester, !tester.isRevoked) },
                                    onRequestDelete = { confirmDeleteTarget = tester }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { if (!busy) showCreateSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CreateTestIdSheetContent(
                busy = busy,
                hasGlobalApkUrl = !testerApkRelease?.downloadUrl.isNullOrBlank(),
                onCancel = { showCreateSheet = false },
                onSubmit = { username, displayName, password, note, customApk ->
                    onCreateTester(username, displayName, password, note, customApk) { created ->
                        showCreateSheet = false
                        newlyCreated = NewlyGeneratedTesterCreds(created, password)
                    }
                }
            )
        }
    }

    if (showApkLinkDialog) {
        EditTesterApkLinkDialog(
            initialUrl = testerApkRelease?.downloadUrl.orEmpty(),
            initialVersion = testerApkRelease?.versionName.orEmpty().ifBlank { "Exclusive Tester Build" },
            busy = busy,
            onDismiss = { if (!busy) showApkLinkDialog = false },
            onSave = { url, version ->
                onSaveTesterApkRelease(url, version) {
                    showApkLinkDialog = false
                }
            }
        )
    }

    confirmResetTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmResetTarget = null },
            title = { Text("Reset Device Lock?") },
            text = {
                Text(
                    "This unlocks @${target.username} from \"${target.boundDeviceName.ifBlank { "current device" }}\" and signs out its active session. The very next phone that signs in with @${target.username} will become its new locked device."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmResetTarget = null
                        onResetDevice(target)
                    }
                ) { Text("Reset Lock") }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetTarget = null }) { Text("Cancel") }
            }
        )
    }

    confirmDeleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteTarget = null },
            title = { Text("Delete Test ID @${target.username}?") },
            text = {
                Text("This permanently deletes this tester account, invalidates its exclusive APK download link, and signs out any active device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteTarget = null
                        onDeleteTester(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TesterApkLinkCard(
    config: TesterApkReleaseConfig?,
    onEdit: () -> Unit
) {
    val configured = !config?.downloadUrl.isNullOrBlank()
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (configured) Color(0xFF00BFA5).copy(alpha = 0.45f) else Color(0xFFFF9800).copy(alpha = 0.6f),
                RoundedCornerShape(18.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Link,
                    contentDescription = null,
                    tint = if (configured) Color(0xFF00BFA5) else Color(0xFFFF9800),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Exclusive Tester APK Link",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("admin_edit_tester_apk_link_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (configured) "Edit" else "Set Link")
                }
            }
            if (configured) {
                Text(
                    text = config?.versionName.orEmpty().ifBlank { "Exclusive Tester Build" },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF00BFA5)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = config?.downloadUrl.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = "Paste the direct URL of the uchat-tester-build-*.apk from GitHub Releases so each Test ID invite link downloads the Sign-Up-disabled tester app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NewlyGeneratedCredentialsCard(
    creds: NewlyGeneratedTesterCreds,
    onCopyBundle: () -> Unit,
    onShareBundle: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = Color(0xFF10B981).copy(alpha = 0.12f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF10B981).copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .testTag("admin_new_test_id_credentials_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF10B981),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Test ID Ready — Save Password Now",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF10B981),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Username: @${creds.account.username}\nPassword: ${creds.plainPassword}\nExclusive Link: ${creds.account.invitePageUrl}",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "For security, the password is hashed on the server and won't be shown again after you dismiss this card.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onCopyBundle,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_copy_new_test_id_bundle")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Invite")
                }
                OutlinedButton(
                    onClick = onShareBundle,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_share_new_test_id_bundle")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}

@Composable
private fun TesterAccountCard(
    tester: AdminTesterAccount,
    busy: Boolean,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
    onRequestResetDevice: () -> Unit,
    onToggleRevoke: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val statusColor = when {
        tester.isRevoked -> MaterialTheme.colorScheme.error
        tester.isDeviceBound -> Color(0xFF10B981)
        else -> Color(0xFFFFA000)
    }
    val statusLabel = when {
        tester.isRevoked -> "Revoked"
        tester.isDeviceBound -> "Locked • ${tester.boundDeviceName.ifBlank { "1 Device" }}"
        else -> "Waiting for First Device"
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "@${tester.username}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (tester.displayName.isNotBlank() && !tester.displayName.equals(tester.username, ignoreCase = true)) {
                        Text(
                            text = tester.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                tester.isRevoked -> Icons.Filled.Block
                                tester.isDeviceBound -> Icons.Filled.Shield
                                else -> Icons.Filled.PhoneAndroid
                            },
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (tester.note.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = tester.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = tester.invitePageUrl,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(6.dp))
            val boundTime = tester.boundAt?.let { " • Bound ${formatTimestampShort(it)}" }.orEmpty()
            val expiryMs = tester.expiresAt?.epochMillis
                ?: tester.createdAt?.epochMillis?.plus(7L * 24L * 60L * 60L * 1000L)
            val expiryLabel = if (expiryMs != null) {
                val remMs = (expiryMs - System.currentTimeMillis()).coerceAtLeast(0L)
                val daysLeft = ((remMs + 86_399_999L) / 86_400_000L).toInt()
                if (remMs <= 0L) "Expired • Purging from server"
                else if (daysLeft <= 1) "Auto-deletes in <1 day"
                else "Auto-deletes in ${daysLeft}d"
            } else {
                "Auto-deletes after 7 days"
            }
            Text(
                text = "Downloads: ${tester.downloadCount} • Logins: ${tester.loginCount}$boundTime",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "$expiryLabel • Profile & Linked Devices locked",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = Color(0xFFF59E0B)
            )

            if (tester.blockedAttempts > 0) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${tester.blockedAttempts} blocked share attempt(s)" +
                                if (tester.lastBlockedDevice.isNotBlank()) " • ${tester.lastBlockedDevice}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyLink,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy Link", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share", maxLines = 1)
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (tester.isDeviceBound) {
                    OutlinedButton(
                        onClick = onRequestResetDevice,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Device", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onToggleRevoke,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (tester.isRevoked) Icons.Filled.Restore else Icons.Filled.Block,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (tester.isRevoked) "Restore" else "Revoke", maxLines = 1)
                }
                IconButton(
                    onClick = onRequestDelete,
                    enabled = !busy
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = "Delete Test ID",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateTestIdSheetContent(
    busy: Boolean,
    hasGlobalApkUrl: Boolean,
    onCancel: () -> Unit,
    onSubmit: (username: String, displayName: String, password: String, note: String, customApkUrl: String) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf(generateStrongTesterPassword()) }
    var showPassword by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("") }
    var customApkUrl by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .safeNavAndImePadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Generate Exclusive Test ID",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Creates a locked tester account and unique APK link. Locks to 1 phone on first login, disables profile edits & Linked Devices, blocks main-app login, and auto-deletes after 7 days (you can also delete anytime).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = username,
            onValueChange = { raw ->
                username = raw.lowercase().filter { it.isLetterOrDigit() || it == '_' }.take(24)
                localError = null
            },
            label = { Text("Test Username (e.g. tester_rohan)") },
            prefix = { Text("@") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_create_test_username_input")
        )

        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it.take(60) },
            label = { Text("Tester Display Name (Optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_create_test_display_name_input")
        )

        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it.take(64)
                localError = null
            },
            label = { Text("Password (min 6 chars)") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { password = generateStrongTesterPassword() }) {
                        Text("Auto", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password"
                        )
                    }
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_create_test_password_input")
        )

        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(200) },
            label = { Text("Internal Note (e.g. Friend / Beta Group 1)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = customApkUrl,
            onValueChange = { customApkUrl = it.take(1000) },
            label = {
                Text(
                    if (hasGlobalApkUrl) "Custom APK URL (Optional — uses default)"
                    else "Exclusive Tester APK URL (Optional)"
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (localError != null) {
            Text(
                text = localError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                enabled = !busy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val cleanUser = username.trim()
                    if (cleanUser.length < 3) {
                        localError = "Username must be at least 3 characters."
                        return@Button
                    }
                    if (password.length < 6) {
                        localError = "Password must be at least 6 characters."
                        return@Button
                    }
                    val apk = customApkUrl.trim()
                    if (apk.isNotBlank() && !apk.matches(Regex("^https?://.+", RegexOption.IGNORE_CASE))) {
                        localError = "Custom APK URL must start with https:// or http://"
                        return@Button
                    }
                    onSubmit(cleanUser, displayName.trim(), password, note.trim(), apk)
                },
                enabled = !busy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_create_test_submit_button")
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Generate ID")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun EditTesterApkLinkDialog(
    initialUrl: String,
    initialVersion: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (url: String, versionName: String) -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var versionName by remember { mutableStateOf(initialVersion) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exclusive Tester APK Link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste the direct download URL for the Sign-Up-disabled Exclusive Tester APK (uchat-tester-build-*.apk from GitHub Releases or R2).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it.take(1000)
                        err = null
                    },
                    label = { Text("Direct APK URL (https://...)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_tester_apk_url_input")
                )
                OutlinedTextField(
                    value = versionName,
                    onValueChange = { versionName = it.take(64) },
                    label = { Text("Version Label") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Text(
                        text = err.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val trimmed = url.trim()
                    if (!trimmed.matches(Regex("^https?://.+", RegexOption.IGNORE_CASE))) {
                        err = "URL must start with https:// or http://"
                        return@Button
                    }
                    onSave(trimmed, versionName.trim())
                },
                modifier = Modifier.testTag("admin_save_tester_apk_url_button")
            ) { Text("Save Link") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        }
    )
}
