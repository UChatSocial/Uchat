package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AdminDashboardStats
import com.example.data.model.AdminMemberRecord
import com.example.data.model.AdminReportRecord
import com.example.data.model.AdminTab
import com.example.data.model.Channel
import com.example.data.model.UiState
import com.example.media.MediaUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfficialVerifiedBlue
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.components.formatTimestampShort
import com.example.ui.components.safeNavAndImePadding
import com.example.ui.theme.LocalUChatColors
import com.example.ui.theme.SeasonalUiManager
import com.example.viewmodel.UChatViewModel
import kotlinx.coroutines.launch

private data class AdminTabSpec(
    val tab: AdminTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val AdminTabs = listOf(
    AdminTabSpec(AdminTab.DASHBOARD, "Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    AdminTabSpec(AdminTab.SERVICE_CHANNELS, "Channels", Icons.Filled.Verified, Icons.Outlined.Verified),
    AdminTabSpec(AdminTab.ALL_MEMBERS, "Members", Icons.Filled.Group, Icons.Outlined.Group),
    AdminTabSpec(AdminTab.MARKETPLACE, "Market", Icons.Filled.Storefront, Icons.Outlined.Storefront),
    AdminTabSpec(AdminTab.REPORTS, "Reports", Icons.Filled.BugReport, Icons.Outlined.BugReport)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    viewModel: UChatViewModel,
    snackbarHostState: SnackbarHostState,
    onOpenChannelInApp: (String) -> Unit,
    onExitAdmin: () -> Unit
) {
    BackHandler(onBack = onExitAdmin)

    var selectedTab by remember { mutableStateOf(AdminTab.DASHBOARD) }
    var showCreateServiceChannelSheet by remember { mutableStateOf(false) }
    var showTestIdsScreen by remember { mutableStateOf(false) }
    var selectedMemberDetailId by remember { mutableStateOf<String?>(null) }
    var selectedReportDetailId by remember { mutableStateOf<String?>(null) }
    var takeoverTargetMember by remember { mutableStateOf<AdminMemberRecord?>(null) }

    val statsState by viewModel.adminDashboardStats.collectAsStateWithLifecycle()
    val membersState by viewModel.adminMembersState.collectAsStateWithLifecycle()
    val reportsState by viewModel.adminReportsState.collectAsStateWithLifecycle()
    val reservedUsernamesState by viewModel.adminReservedUsernamesState.collectAsStateWithLifecycle()
    val testerAccountsState by viewModel.adminTesterAccountsState.collectAsStateWithLifecycle()
    val testerApkRelease by viewModel.testerApkReleaseState.collectAsStateWithLifecycle()
    val publicRollout by viewModel.publicRolloutState.collectAsStateWithLifecycle()
    val latestAdminRelease by viewModel.latestAdminReleaseInfo.collectAsStateWithLifecycle()
    val channelsState by viewModel.channelsState.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val busy by viewModel.adminActionBusy.collectAsStateWithLifecycle()
    val christmasHeaderEnabled by SeasonalUiManager.christmasHeaderEnabled.collectAsStateWithLifecycle()
    val testerCount = remember(testerAccountsState) {
        (testerAccountsState as? UiState.Success)?.data?.size ?: 0
    }
    val allMembersList = remember(membersState) {
        (membersState as? UiState.Success)?.data.orEmpty()
    }
    val allReportsList = remember(reportsState) {
        (reportsState as? UiState.Success)?.data.orEmpty()
    }
    val openReportsCount = remember(reportsState, statsState) {
        val fromList = (reportsState as? UiState.Success)?.data?.count { !it.isResolved }
        fromList ?: ((statsState as? UiState.Success)?.data?.openReports?.toInt() ?: 0)
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAdminData()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                            onClick = onExitAdmin,
                            modifier = Modifier.testTag("admin_exit_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Exit Admin Panel"
                            )
                        }
                        Surface(
                            color = OfficialVerifiedBlue.copy(alpha = 0.14f),
                            shape = CircleShape,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = OfficialVerifiedBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "UChat Admin Panel",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when (selectedTab) {
                                    AdminTab.DASHBOARD -> "Live platform overview"
                                    AdminTab.SERVICE_CHANNELS -> "Official verified channels"
                                    AdminTab.ALL_MEMBERS -> "User moderation & affiliate accounts"
                                    AdminTab.MARKETPLACE -> "Username Marketplace & brand protection"
                                    AdminTab.REPORTS -> "Submitted issues & user reports"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { viewModel.refreshAdminData() },
                            modifier = Modifier.testTag("admin_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh admin data",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    HorizontalDivider(color = LocalUChatColors.current.divider)
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                windowInsets = WindowInsets.navigationBars
            ) {
                AdminTabs.forEach { spec ->
                    val selected = selectedTab == spec.tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectedTab = spec.tab },
                        icon = {
                            if (spec.tab == AdminTab.REPORTS && openReportsCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = MaterialTheme.colorScheme.error) {
                                            Text(
                                                text = if (openReportsCount > 99) "99+" else openReportsCount.toString(),
                                                color = Color.White
                                            )
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                        contentDescription = spec.label
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                    contentDescription = spec.label
                                )
                            }
                        },
                        label = {
                            Text(
                                text = spec.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.testTag("admin_bottom_nav_${spec.tab.name.lowercase()}")
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == AdminTab.SERVICE_CHANNELS) {
                FloatingActionButton(
                    onClick = { showCreateServiceChannelSheet = true },
                    containerColor = OfficialVerifiedBlue,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("admin_create_service_channel_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Create official channel")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .testTag("admin_panel_content")
        ) {
            when (selectedTab) {
                AdminTab.DASHBOARD -> AdminDashboardPage(
                    statsState = statsState,
                    testerCount = testerCount,
                    busy = busy,
                    christmasHeaderEnabled = christmasHeaderEnabled,
                    onToggleChristmasHeader = { enabled -> viewModel.adminSetChristmasBannerEnabled(enabled) },
                    currentBuildNumber = viewModel.currentBuildNumber,
                    latestAdminBuildNumber = latestAdminRelease?.latestBuildNumber,
                    latestAdminReleaseTag = latestAdminRelease?.tagName,
                    latestAdminReleaseNotes = latestAdminRelease?.notes.orEmpty(),
                    publicRolloutBuildNumber = publicRollout?.buildNumber,
                    publicRolloutVersionName = publicRollout?.versionName,
                    onPushUpdateForAll = { build, version, notes ->
                        viewModel.adminPushUpdateForAll(build, version, notes)
                    },
                    onRetry = { viewModel.refreshAdminData() },
                    onNavigateTab = { selectedTab = it },
                    onOpenTestIds = { showTestIdsScreen = true },
                    onPurgeInactiveAccounts = { viewModel.adminPurgeInactiveAccounts(7) },
                    onPurgeNonAdminChannels = { viewModel.adminPurgeNonAdminChannels() },
                    onDeleteAllConversations = { viewModel.adminDeleteAllConversations() }
                )
                AdminTab.SERVICE_CHANNELS -> AdminServiceChannelsPage(
                    channelsState = channelsState,
                    adminUid = viewModel.currentUserId,
                    busy = busy,
                    onCreateOfficialChannel = { showCreateServiceChannelSheet = true },
                    onOpenChannel = onOpenChannelInApp,
                    onDeleteChannel = { ch -> viewModel.adminDeleteChannel(ch) }
                )
                AdminTab.ALL_MEMBERS -> AdminAllMembersPage(
                    membersState = membersState,
                    busy = busy,
                    onRetry = { viewModel.refreshAdminData() },
                    onOpenMemberDetail = { member ->
                        selectedMemberDetailId = member.userId
                    },
                    onToggleAffiliate = { member, affiliate ->
                        viewModel.adminSetUserAffiliate(member, affiliate)
                    },
                    onToggleBlock = { member, blocked ->
                        viewModel.adminSetUserBlocked(member, blocked)
                    },
                    onDeleteMember = { member ->
                        viewModel.adminDeleteUser(member)
                    }
                )
                AdminTab.MARKETPLACE -> AdminUsernameMarketplacePage(
                    reservedState = reservedUsernamesState,
                    members = allMembersList,
                    busy = busy,
                    onRetry = { viewModel.refreshAdminData() },
                    onReserve = { raw, cat, note, onDone ->
                        viewModel.adminReserveUsernames(raw, cat, note) { res ->
                            if (res.isSuccess) onDone()
                        }
                    },
                    onRelease = { username ->
                        viewModel.adminReleaseReservedUsername(username)
                    },
                    onRequestTakeoverMember = { member ->
                        takeoverTargetMember = member
                    }
                )
                AdminTab.REPORTS -> AdminReportsPage(
                    reportsState = reportsState,
                    allMembers = allMembersList,
                    busy = busy,
                    onRetry = { viewModel.refreshAdminData() },
                    onOpenReportDetail = { report ->
                        selectedReportDetailId = report.id
                    },
                    onToggleResolved = { report ->
                        viewModel.adminToggleReportResolved(report)
                    },
                    onDeleteReport = { report ->
                        viewModel.adminDeleteReport(report)
                    }
                )
            }
        }
    }

    val activeDetailMember = remember(selectedMemberDetailId, allMembersList) {
        val id = selectedMemberDetailId ?: return@remember null
        allMembersList.firstOrNull { it.userId == id }
    }
    if (activeDetailMember != null) {
        AdminMemberDetailScreen(
            member = activeDetailMember,
            busy = busy,
            onBack = { selectedMemberDetailId = null },
            onToggleAffiliate = { affiliate ->
                viewModel.adminSetUserAffiliate(activeDetailMember, affiliate)
            },
            onToggleBlock = { blocked ->
                viewModel.adminSetUserBlocked(activeDetailMember, blocked)
            },
            onDelete = {
                viewModel.adminDeleteUser(activeDetailMember)
                selectedMemberDetailId = null
            },
            onOpenTakeoverUsername = {
                takeoverTargetMember = activeDetailMember
            }
        )
    }

    val activeDetailReport = remember(selectedReportDetailId, allReportsList) {
        val id = selectedReportDetailId ?: return@remember null
        allReportsList.firstOrNull { it.id == id }
    }
    if (activeDetailReport != null && activeDetailMember == null) {
        val reporterMember = remember(activeDetailReport.reporterId, allMembersList) {
            allMembersList.firstOrNull { it.userId == activeDetailReport.reporterId }
        }
        val targetMember = remember(activeDetailReport.targetUid, activeDetailReport.targetUsername, allMembersList) {
            val tUid = activeDetailReport.targetUid?.trim().orEmpty()
            val tUser = activeDetailReport.targetUsername?.trim()?.removePrefix("@").orEmpty()
            allMembersList.firstOrNull { m ->
                (tUid.isNotBlank() && m.userId == tUid) ||
                    (tUser.isNotBlank() && m.username.equals(tUser, ignoreCase = true))
            }
        }
        val adminProfile = (myProfileState as? UiState.Success)?.data
        val affiliateMembers = remember(allMembersList) {
            allMembersList.filter { it.isAffiliate && !it.isServiceAccount }
        }
        AdminReportFullScreen(
            report = activeDetailReport,
            reporterMember = reporterMember,
            targetMember = targetMember,
            adminProfile = adminProfile,
            affiliateMembers = affiliateMembers,
            busy = busy,
            onBack = { selectedReportDetailId = null },
            onOpenReporterMemberDetail = { member ->
                selectedMemberDetailId = member.userId
            },
            onOpenTargetMemberDetail = { member ->
                selectedMemberDetailId = member.userId
            },
            onToggleTargetBlocked = { member, blocked ->
                viewModel.adminSetUserBlocked(member, blocked)
            },
            onDeleteTargetUser = { member ->
                viewModel.adminDeleteUser(member)
            },
            onSendWarningToTarget = { senderUid, senderLabel, text, markResolved ->
                viewModel.adminSendWarningToReportedUser(
                    report = activeDetailReport,
                    senderUserId = senderUid,
                    senderLabel = senderLabel,
                    warningText = text,
                    markResolved = markResolved
                )
            },
            onToggleResolved = {
                viewModel.adminToggleReportResolved(activeDetailReport)
            },
            onDelete = {
                viewModel.adminDeleteReport(activeDetailReport)
                selectedReportDetailId = null
            },
            onSendReply = { senderUid, senderLabel, text, markResolved ->
                viewModel.adminReplyToReport(
                    report = activeDetailReport,
                    senderUserId = senderUid,
                    senderLabel = senderLabel,
                    messageText = text,
                    markResolved = markResolved
                )
            }
        )
    }

    takeoverTargetMember?.let { target ->
        val adminProfile = (myProfileState as? UiState.Success)?.data
        val affiliateMembers = remember(allMembersList) {
            allMembersList.filter { it.isAffiliate && !it.isServiceAccount }
        }
        AdminTakeoverUsernameDialog(
            member = target,
            adminProfile = adminProfile,
            affiliateMembers = affiliateMembers,
            busy = busy,
            onDismiss = { takeoverTargetMember = null },
            onConfirm = { newUsername, category, note, reserveOld, notifyUser, noticeSenderUserId, customNoticeText ->
                viewModel.adminTakeoverUsername(
                    member = target,
                    newUsername = newUsername,
                    category = category,
                    note = note,
                    reserveOld = reserveOld,
                    notifyUser = notifyUser,
                    noticeSenderUserId = noticeSenderUserId,
                    customNoticeText = customNoticeText
                ) { res ->
                    if (res.isSuccess) {
                        takeoverTargetMember = null
                    }
                }
            }
        )
    }

    if (showCreateServiceChannelSheet) {
        CreateServiceChannelSheet(
            busy = busy,
            onDismiss = { if (!busy) showCreateServiceChannelSheet = false },
            onCreate = { name, desc, avatar ->
                viewModel.adminCreateServiceChannel(name, desc, avatar) { created ->
                    showCreateServiceChannelSheet = false
                    if (created.id.isNotBlank()) {
                        onOpenChannelInApp(created.id)
                    }
                }
            }
        )
    }
    if (showTestIdsScreen) {
        AdminTestIdsScreen(
            testersState = testerAccountsState,
            testerApkRelease = testerApkRelease,
            busy = busy,
            onBack = { showTestIdsScreen = false },
            onRefresh = { viewModel.refreshAdminData() },
            onCreateTester = { username, displayName, password, note, customApkUrl, onSuccess ->
                viewModel.adminCreateTesterAccount(
                    username = username,
                    displayName = displayName,
                    password = password,
                    note = note,
                    customApkUrl = customApkUrl
                ) { res ->
                    res.onSuccess(onSuccess)
                }
            },
            onSaveTesterApkRelease = { downloadUrl, versionName, onSuccess ->
                viewModel.adminSaveTesterApkRelease(
                    downloadUrl = downloadUrl,
                    versionName = versionName
                ) { res ->
                    if (res.isSuccess) onSuccess()
                }
            },
            onResetDevice = { tester -> viewModel.adminResetTesterDevice(tester) },
            onSetRevoked = { tester, revoked -> viewModel.adminSetTesterRevoked(tester, revoked) },
            onDeleteTester = { tester -> viewModel.adminDeleteTesterAccount(tester) },
            onNotify = { msg -> viewModel.showStatus(msg) }
        )
    }
}

@Composable
private fun AdminDashboardPage(
    statsState: UiState<AdminDashboardStats>,
    testerCount: Int,
    busy: Boolean,
    christmasHeaderEnabled: Boolean,
    onToggleChristmasHeader: (Boolean) -> Unit,
    currentBuildNumber: Int,
    latestAdminBuildNumber: Int?,
    latestAdminReleaseTag: String?,
    latestAdminReleaseNotes: String,
    publicRolloutBuildNumber: Int?,
    publicRolloutVersionName: String?,
    onPushUpdateForAll: (buildNumber: Int, versionName: String, releaseNotes: String) -> Unit,
    onRetry: () -> Unit,
    onNavigateTab: (AdminTab) -> Unit,
    onOpenTestIds: () -> Unit,
    onPurgeInactiveAccounts: () -> Unit,
    onPurgeNonAdminChannels: () -> Unit,
    onDeleteAllConversations: () -> Unit
) {
    var showPushUpdateConfirm by remember { mutableStateOf(false) }
    val targetBuild = maxOf(latestAdminBuildNumber ?: 0, currentBuildNumber)
    val targetVersionLabel = latestAdminReleaseTag?.takeIf { it.isNotBlank() && (latestAdminBuildNumber ?: 0) >= currentBuildNumber }
        ?: "Build #$targetBuild"
    val publicBuild = publicRolloutBuildNumber ?: 0
    val hasPendingPublicPush = targetBuild > publicBuild

    if (showPushUpdateConfirm) {
        AlertDialog(
            onDismissRequest = { showPushUpdateConfirm = false },
            icon = { Icon(Icons.Filled.Campaign, contentDescription = null, tint = OfficialVerifiedBlue) },
            title = { Text("Push Update for All?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Normal user accounts and devices will immediately receive Build #$targetBuild ($targetVersionLabel). Right now only Admin and Affiliate accounts get new builds automatically."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPushUpdateConfirm = false
                        onPushUpdateForAll(targetBuild, targetVersionLabel, latestAdminReleaseNotes)
                    },
                    enabled = !busy,
                    modifier = Modifier.testTag("admin_confirm_push_update_button")
                ) {
                    Text("Push to All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPushUpdateConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    when (statsState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            EmptyStateCard(
                icon = Icons.Filled.Dashboard,
                title = "Dashboard unavailable",
                body = statsState.message,
                action = {
                    Button(onClick = onRetry, shape = RoundedCornerShape(12.dp)) {
                        Text("Retry")
                    }
                }
            )
        }
        is UiState.Success -> {
            val s = statsState.data
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "@UChat Control Center",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    VerifiedBlueBadge(size = 18.dp)
                                }
                                Text(
                                    text = "Real-time account analytics, verified channels & moderation",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Global Christmas Top Bar Animation Control
                item {
                    val accentRed = Color(0xFFD10102)
                    val accentGreen = Color(0xFF0E7C5B)
                    Surface(
                        color = if (christmasHeaderEnabled) accentRed.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (christmasHeaderEnabled) accentRed.copy(alpha = 0.38f) else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(20.dp)
                            )
                            .testTag("admin_christmas_banner_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Christmas Header Animation",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        color = if (christmasHeaderEnabled) accentGreen.copy(alpha = 0.18f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = if (christmasHeaderEnabled) "ON" else "OFF",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (christmasHeaderEnabled) accentGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = if (christmasHeaderEnabled) {
                                        "Live on all devices: Santa sleigh, snow & Merry Christmas banner"
                                    } else {
                                        "Hidden on all devices: standard UChat top bar shown"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = christmasHeaderEnabled,
                                onCheckedChange = onToggleChristmasHeader,
                                enabled = !busy,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = accentGreen,
                                    checkedBorderColor = accentGreen
                                ),
                                modifier = Modifier.testTag("admin_christmas_banner_switch")
                            )
                        }
                    }
                }

                // App Update Rollout Control (Admin & Affiliates first, Push for All on demand)
                item {
                    val liveGreen = Color(0xFF0E7C5B)
                    val accentColor = if (hasPendingPublicPush) OfficialVerifiedBlue else liveGreen
                    Surface(
                        color = accentColor.copy(alpha = 0.09f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                            .testTag("admin_update_rollout_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = accentColor.copy(alpha = 0.16f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (hasPendingPublicPush) Icons.Filled.Campaign else Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "App Update Rollout",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            color = accentColor.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = if (hasPendingPublicPush) "READY" else "LIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accentColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "New builds go only to Admin & Affiliates until you push them to all users.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "Admin & Affiliates",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Build #$targetBuild",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "All Users",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (publicBuild > 0) {
                                                publicRolloutVersionName?.takeIf { it.startsWith("Build #") } ?: "Build #$publicBuild"
                                            } else {
                                                "Not pushed yet"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (publicBuild > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { showPushUpdateConfirm = true },
                                enabled = !busy && hasPendingPublicPush,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OfficialVerifiedBlue,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_push_update_for_all_button")
                            ) {
                                Icon(
                                    imageVector = if (hasPendingPublicPush) Icons.Filled.Campaign else Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (hasPendingPublicPush) {
                                        "Push Update for All (Build #$targetBuild)"
                                    } else {
                                        "All Users Are on Build #$targetBuild"
                                    },
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // App Update Rollout Control (Admin & Affiliates first, Push for All on demand)
                item {
                    val liveGreen = Color(0xFF0E7C5B)
                    val accentColor = if (hasPendingPublicPush) OfficialVerifiedBlue else liveGreen
                    Surface(
                        color = accentColor.copy(alpha = 0.09f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                            .testTag("admin_update_rollout_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = accentColor.copy(alpha = 0.16f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (hasPendingPublicPush) Icons.Filled.Campaign else Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "App Update Rollout",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            color = accentColor.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = if (hasPendingPublicPush) "READY" else "LIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accentColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "New builds go only to Admin & Affiliates until you push them to all users.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "Admin & Affiliates",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Build #$targetBuild",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(
                                            text = "All Users",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (publicBuild > 0) {
                                                publicRolloutVersionName?.takeIf { it.startsWith("Build #") } ?: "Build #$publicBuild"
                                            } else {
                                                "Not pushed yet"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (publicBuild > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { showPushUpdateConfirm = true },
                                enabled = !busy && hasPendingPublicPush,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OfficialVerifiedBlue,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_push_update_for_all_button")
                            ) {
                                Icon(
                                    imageVector = if (hasPendingPublicPush) Icons.Filled.Campaign else Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (hasPendingPublicPush) {
                                        "Push Update for All (Build #$targetBuild)"
                                    } else {
                                        "All Users Are on Build #$targetBuild"
                                    },
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // 2x2 Metrics Grid
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AdminMetricCard(
                            title = "Total Users",
                            value = s.totalUsers.toString(),
                            subtitle = "All registered accounts",
                            icon = Icons.Filled.Group,
                            accent = Color(0xFF1D9BF0),
                            modifier = Modifier.weight(1f).testTag("admin_metric_total_users")
                        )
                        AdminMetricCard(
                            title = "Active Users",
                            value = s.activeUsers.toString(),
                            subtitle = "Active in last 7 days",
                            icon = Icons.Filled.CheckCircle,
                            accent = Color(0xFF25D366),
                            modifier = Modifier.weight(1f).testTag("admin_metric_active_users")
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AdminMetricCard(
                            title = "Last 24 Hours",
                            value = s.createdLast24h.toString(),
                            subtitle = "New accounts created",
                            icon = Icons.Filled.PersonAdd,
                            accent = Color(0xFF7C4DFF),
                            modifier = Modifier.weight(1f).testTag("admin_metric_last_24h")
                        )
                        AdminMetricCard(
                            title = "Deactive Users",
                            value = s.deactiveUsers.toString(),
                            subtitle = "${s.blockedUsers} blocked • inactive",
                            icon = Icons.Filled.PersonOff,
                            accent = Color(0xFFFF7043),
                            modifier = Modifier.weight(1f).testTag("admin_metric_deactive_users")
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AdminMetricCard(
                            title = "Affiliates",
                            value = s.affiliateUsers.toString(),
                            subtitle = "Verified affiliate accounts",
                            icon = Icons.Filled.Verified,
                            accent = OfficialVerifiedBlue,
                            modifier = Modifier.weight(1f).testTag("admin_metric_affiliate_users")
                        )
                        AdminMetricCard(
                            title = "Marketplace",
                            value = s.reservedUsernames.toString(),
                            subtitle = "Reserved @usernames",
                            icon = Icons.Filled.Storefront,
                            accent = Color(0xFF00BFA5),
                            modifier = Modifier.weight(1f).testTag("admin_metric_reserved_usernames")
                        )
                    }
                }

                // Cloudflare R2 Storage Used Analytics Card
                item {
                    val storageLimitBytes = 10L * 1024L * 1024L * 1024L // 10 GB Cloudflare R2 free storage quota
                    val storageRatio = (s.storageUsedBytes.toFloat() / storageLimitBytes.toFloat()).coerceIn(0f, 1f)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                            .testTag("admin_supabase_storage_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color(0xFF00BFA5).copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.CloudQueue,
                                            contentDescription = null,
                                            tint = Color(0xFF00BFA5),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Cloudflare R2 Storage Used",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${s.storageFileCount} file(s) in uchat R2 bucket • Zero Egress",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = MediaUtils.formatBytes(s.storageUsedBytes),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF00BFA5)
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { storageRatio },
                                color = if (storageRatio > 0.85f) MaterialTheme.colorScheme.error else Color(0xFF00BFA5),
                                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${MediaUtils.formatBytes(s.storageUsedBytes)} of 10.00 GB R2 free quota",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (s.databaseUsedBytes > 0L) {
                                    Text(
                                        text = "DB: ${MediaUtils.formatBytes(s.databaseUsedBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Auto-cleanup: Photos pruned 3h after seen • Text & voice 12h after seen • Accounts deleted after 7 days inactive",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Quick Navigation & Maintenance Summary Card
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Quick Actions",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onNavigateTab(AdminTab.SERVICE_CHANNELS) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    VerifiedBlueBadge(size = 16.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text("${s.officialChannels} Official", maxLines = 1)
                                }
                                Button(
                                    onClick = { onNavigateTab(AdminTab.ALL_MEMBERS) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Manage Users", maxLines = 1)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onOpenTestIds,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF00BFA5),
                                    contentColor = Color(0xFF04221C)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_open_generate_test_ids_button")
                            ) {
                                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (testerCount > 0) "Generate Test IDs ($testerCount Exclusive)" else "Generate Test IDs (Exclusive Testers)",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { onNavigateTab(AdminTab.MARKETPLACE) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_dashboard_open_marketplace_btn")
                            ) {
                                Icon(
                                    Icons.Filled.Storefront,
                                    contentDescription = null,
                                    tint = OfficialVerifiedBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Username Marketplace (${s.reservedUsernames} reserved)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { onNavigateTab(AdminTab.REPORTS) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_dashboard_open_reports_btn")
                            ) {
                                Icon(
                                    Icons.Filled.BugReport,
                                    contentDescription = null,
                                    tint = Color(0xFFFF7043),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Issue Reports (${s.openReports} open • ${s.totalReports} total)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onPurgeInactiveAccounts,
                                enabled = !busy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_purge_inactive_btn")
                            ) {
                                Icon(
                                    Icons.Filled.PersonOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Purge 7-Day Inactive Accounts (${s.inactiveOver7Days})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onDeleteAllConversations,
                                enabled = !busy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_delete_all_conversations_btn")
                            ) {
                                Icon(
                                    Icons.Filled.DeleteForever,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Delete All Conversations (All Accounts)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            if (s.nonAdminChannels > 0L) {
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = onPurgeNonAdminChannels,
                                    enabled = !busy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_purge_non_admin_channels_btn")
                                ) {
                                    Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Delete ${s.nonAdminChannels} Non-Admin Channel(s)", fontWeight = FontWeight.SemiBold)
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
private fun AdminMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminServiceChannelsPage(
    channelsState: UiState<List<Channel>>,
    adminUid: String,
    busy: Boolean,
    onCreateOfficialChannel: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onDeleteChannel: (Channel) -> Unit
) {
    when (channelsState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            EmptyStateCard(Icons.Filled.Campaign, "Unable to load channels", channelsState.message)
        }
        is UiState.Success -> {
            val officialChannels = remember(channelsState.data, adminUid) {
                channelsState.data.filter { it.isVerified || it.isOfficial }
            }
            val nonAdminChannels = remember(channelsState.data) {
                channelsState.data.filter { !it.isVerified && !it.isOfficial }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        color = OfficialVerifiedBlue.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OfficialVerifiedBlue.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                VerifiedBlueBadge(size = 22.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Official Service Channels",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Channels created here receive a blue verification badge and are added straight to your Channels page so you can broadcast text, images, and channel profile photos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = onCreateOfficialChannel,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OfficialVerifiedBlue,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_create_official_channel_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Create Official Verified Channel", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (nonAdminChannels.isNotEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Non-Admin Channels (${nonAdminChannels.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                nonAdminChannels.forEach { badCh ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = badCh.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Created by ${badCh.ownerName.ifBlank { badCh.ownerId }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            onClick = { onDeleteChannel(badCh) },
                                            enabled = !busy,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("admin_delete_non_admin_ch_${badCh.id}")
                                        ) {
                                            Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (officialChannels.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Verified,
                            title = "No official service channels yet",
                            body = "Tap \"Create Official Verified Channel\" above to launch your first blue-badge UChat channel."
                        )
                    }
                } else {
                    items(officialChannels, key = { it.id }) { ch ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                                .clickable { onOpenChannel(ch.id) }
                                .testTag("admin_service_channel_${ch.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = ch.name,
                                    avatarBase64 = ch.avatarBase64,
                                    size = 52.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = ch.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        VerifiedBlueBadge(size = 18.dp)
                                    }
                                    Text(
                                        text = ch.lastPostText.ifBlank { ch.description.ifBlank { "Official UChat channel" } },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ch.followerCount} followers • Tap to upload",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OfficialVerifiedBlue
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { onOpenChannel(ch.id) },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open channel",
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class MemberFilter { ALL, AFFILIATES, ACTIVE, BLOCKED }

@Composable
private fun AdminAllMembersPage(
    membersState: UiState<List<AdminMemberRecord>>,
    busy: Boolean,
    onRetry: () -> Unit,
    onOpenMemberDetail: (AdminMemberRecord) -> Unit,
    onToggleAffiliate: (AdminMemberRecord, Boolean) -> Unit,
    onToggleBlock: (AdminMemberRecord, Boolean) -> Unit,
    onDeleteMember: (AdminMemberRecord) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(MemberFilter.ALL) }
    var pendingDeleteMember by remember { mutableStateOf<AdminMemberRecord?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search name, @username, email, IP, or device") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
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
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("admin_members_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filter == MemberFilter.ALL,
                onClick = { filter = MemberFilter.ALL },
                label = { Text("All") }
            )
            FilterChip(
                selected = filter == MemberFilter.AFFILIATES,
                onClick = { filter = MemberFilter.AFFILIATES },
                label = { Text("Affiliates") }
            )
            FilterChip(
                selected = filter == MemberFilter.ACTIVE,
                onClick = { filter = MemberFilter.ACTIVE },
                label = { Text("Active") }
            )
            FilterChip(
                selected = filter == MemberFilter.BLOCKED,
                onClick = { filter = MemberFilter.BLOCKED },
                label = { Text("Blocked") }
            )
        }

        when (membersState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                EmptyStateCard(
                    icon = Icons.Filled.Group,
                    title = "Unable to load members",
                    body = membersState.message,
                    action = {
                        Button(onClick = onRetry, shape = RoundedCornerShape(12.dp)) {
                            Text("Retry")
                        }
                    }
                )
            }
            is UiState.Success -> {
                val q = searchQuery.trim().lowercase().removePrefix("@")
                val sampleNonService = remember(membersState.data) {
                    membersState.data.firstOrNull { !it.isServiceAccount }
                }
                val needsMemberDetailsSql = sampleNonService != null &&
                    (!sampleNonService.hasServerEmailField || !sampleNonService.hasServerDeviceFields)
                val filtered = remember(membersState.data, q, filter) {
                    membersState.data.filter { m ->
                        val matchesQuery = q.isBlank() ||
                            m.displayName.lowercase().contains(q) ||
                            m.usernameLower.contains(q) ||
                            m.email.lowercase().contains(q) ||
                            m.deviceName.lowercase().contains(q) ||
                            m.ipAddress.lowercase().contains(q) ||
                            m.location.lowercase().contains(q) ||
                            m.recentDevices.any { d ->
                                d.deviceName.lowercase().contains(q) ||
                                    d.ipAddress.lowercase().contains(q) ||
                                    d.location.lowercase().contains(q)
                            }
                        val matchesFilter = when (filter) {
                            MemberFilter.ALL -> true
                            MemberFilter.AFFILIATES -> m.isAffiliate || m.isAdmin
                            MemberFilter.ACTIVE -> m.isRecentlyActive()
                            MemberFilter.BLOCKED -> m.isBlocked
                        }
                        matchesQuery && matchesFilter
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Group,
                        title = "No matching members",
                        body = "Try adjusting your search or filter."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (needsMemberDetailsSql) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f),
                                            RoundedCornerShape(14.dp)
                                        )
                                        .testTag("admin_members_sql_warning_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Database update needed to show user emails, device model, IP address, and location. Run supabase_admin_member_details.sql in Supabase SQL Editor, then refresh.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            Text(
                                text = "${filtered.size} account(s) • Tap any member for full email, device, IP & location",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                        items(filtered, key = { it.userId }) { member ->
                            AdminMemberCard(
                                member = member,
                                busy = busy,
                                onClick = { onOpenMemberDetail(member) },
                                onToggleAffiliate = { onToggleAffiliate(member, !member.isAffiliate) },
                                onToggleBlock = { onToggleBlock(member, !member.isBlocked) },
                                onRequestDelete = { pendingDeleteMember = member }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDeleteMember?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMember = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Delete @${target.username}?") },
            text = {
                Text(
                    text = "This permanently deletes ${target.displayName}'s account, active sessions, profile, and settings. This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteMember = null
                        onDeleteMember(target)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("admin_confirm_delete_member")
                ) {
                    Text("Delete Account")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMember = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminMemberCard(
    member: AdminMemberRecord,
    busy: Boolean,
    onClick: () -> Unit,
    onToggleAffiliate: () -> Unit,
    onToggleBlock: () -> Unit,
    onRequestDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("admin_member_card_${member.userId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(
                    name = member.displayName.ifBlank { member.username.ifBlank { "Service Notification" } },
                    avatarBase64 = member.avatarUrl,
                    size = 46.dp,
                    online = member.online && !member.isBlocked && !member.isServiceAccount,
                    showOfflineDot = !member.isServiceAccount,
                    isServiceNotification = member.isServiceAccount
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = member.displayName.ifBlank { member.username.ifBlank { "Service Notification" } },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (member.hasVerifiedBadge()) {
                            Spacer(Modifier.width(5.dp))
                            VerifiedBlueBadge(
                                size = 16.dp,
                                contentDescription = if (member.isAdmin) "Admin account" else "Verified account"
                            )
                        }
                    }
                    Text(
                        text = if (member.isServiceAccount || member.username.isBlank()) {
                            "Automated System Account • Tap for details"
                        } else {
                            "@${member.username} • Joined ${formatTimestampShort(member.createdAt)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!member.isServiceAccount) {
                        Spacer(Modifier.height(3.dp))
                        val emailDisplayText = when {
                            member.email.isNotBlank() -> member.email
                            !member.hasServerEmailField -> "Email requires SQL update"
                            else -> "No email linked"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.testTag("admin_member_email_${member.userId}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Email,
                                contentDescription = null,
                                tint = if (member.email.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = emailDisplayText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (member.email.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (member.email.isNotBlank() && member.emailVerified) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Email verified",
                                    tint = Color(0xFF25D366),
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                        val deviceSummary = listOfNotNull(
                            member.deviceName.takeIf { it.isNotBlank() },
                            member.ipAddress.takeIf { it.isNotBlank() },
                            member.location.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (deviceSummary.isNotBlank() || !member.hasServerDeviceFields) {
                            Spacer(Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.testTag("admin_member_device_${member.userId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhoneAndroid,
                                    contentDescription = null,
                                    tint = if (deviceSummary.isNotBlank()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = deviceSummary.ifBlank { "Device/IP requires SQL update" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                        }
                    }
                }

                // Status pill
                val (pillText, pillColor) = when {
                    member.isAdmin -> "Admin" to OfficialVerifiedBlue
                    member.isServiceAccount -> "Service" to Color(0xFF25D366)
                    member.isAffiliate -> "Affiliate" to OfficialVerifiedBlue
                    member.isBlocked -> "Blocked" to MaterialTheme.colorScheme.error
                    member.isRecentlyActive() -> "Active" to Color(0xFF25D366)
                    else -> "Deactive" to MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    color = pillColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = pillColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (!member.isAdmin && !member.isServiceAccount) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleAffiliate,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(40.dp)
                            .testTag("admin_affiliate_btn_${member.userId}")
                    ) {
                        VerifiedBlueBadge(size = 15.dp)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (member.isAffiliate) "Un-affiliate" else "Affiliate",
                            style = MaterialTheme.typography.labelMedium,
                            color = OfficialVerifiedBlue,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onToggleBlock,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(40.dp)
                            .testTag("admin_block_btn_${member.userId}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Block,
                            contentDescription = null,
                            tint = if (member.isBlocked) MaterialTheme.colorScheme.primary else Color(0xFFFF7043),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (member.isBlocked) "Unblock" else "Block",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (member.isBlocked) MaterialTheme.colorScheme.primary else Color(0xFFFF7043),
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = onRequestDelete,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(40.dp)
                            .testTag("admin_delete_btn_${member.userId}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteForever,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateServiceChannelSheet(
    busy: Boolean,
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Create Official Channel", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(8.dp))
                VerifiedBlueBadge(size = 22.dp)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Includes official blue verification badge and opens on your Channels page.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .clickable(onClickLabel = "Upload official channel photo") {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            .testTag("admin_channel_avatar_picker")
                    ) {
                        UserAvatar(name = name.ifBlank { "U" }, avatarBase64 = avatarBase64, size = 62.dp)
                        Surface(
                            color = OfficialVerifiedBlue,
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
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (avatarBase64 == null) "Add photo" else "Change",
                        style = MaterialTheme.typography.labelSmall,
                        color = OfficialVerifiedBlue
                    )
                }
                Spacer(Modifier.width(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Official channel name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_channel_name_input")
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(300) },
                label = { Text("Channel description") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_channel_desc_input")
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { onCreate(name, description, avatarBase64) },
                enabled = name.isNotBlank() && !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OfficialVerifiedBlue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("admin_channel_submit_button")
            ) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Create Verified Service Channel", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private enum class ReportFilter { ALL, OPEN, RESOLVED }
private enum class ReportCategoryFilter { ALL, USER_REPORTS, BUGS }

@Composable
private fun AdminReportsPage(
    reportsState: UiState<List<AdminReportRecord>>,
    allMembers: List<AdminMemberRecord>,
    busy: Boolean,
    onRetry: () -> Unit,
    onOpenReportDetail: (AdminReportRecord) -> Unit,
    onToggleResolved: (AdminReportRecord) -> Unit,
    onDeleteReport: (AdminReportRecord) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf(ReportCategoryFilter.ALL) }
    var filter by remember { mutableStateOf(ReportFilter.ALL) }
    var pendingDelete by remember { mutableStateOf<AdminReportRecord?>(null) }

    val allReportsList = (reportsState as? UiState.Success)?.data ?: emptyList()
    val userReportsCount = remember(allReportsList) {
        allReportsList.count { it.category.equals("user_report", ignoreCase = true) || !it.targetUid.isNullOrBlank() }
    }
    val openUserReportsCount = remember(allReportsList) {
        allReportsList.count {
            (it.category.equals("user_report", ignoreCase = true) || !it.targetUid.isNullOrBlank()) && !it.isResolved
        }
    }
    val bugReportsCount = remember(allReportsList, userReportsCount) {
        (allReportsList.size - userReportsCount).coerceAtLeast(0)
    }
    val memberByUid = remember(allMembers) { allMembers.associateBy { it.userId } }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search by reporter, reported @username, or reason") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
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
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("admin_reports_search_input")
        )

        // Category selector: All / User Reports / Bugs & Issues
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = categoryFilter == ReportCategoryFilter.ALL,
                onClick = { categoryFilter = ReportCategoryFilter.ALL },
                label = { Text("All (${allReportsList.size})") },
                modifier = Modifier.testTag("admin_reports_cat_all")
            )
            FilterChip(
                selected = categoryFilter == ReportCategoryFilter.USER_REPORTS,
                onClick = { categoryFilter = ReportCategoryFilter.USER_REPORTS },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Flag,
                        contentDescription = null,
                        tint = if (openUserReportsCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        if (openUserReportsCount > 0) "User Reports ($userReportsCount • $openUserReportsCount open)"
                        else "User Reports ($userReportsCount)"
                    )
                },
                modifier = Modifier.testTag("admin_reports_cat_user_reports")
            )
            FilterChip(
                selected = categoryFilter == ReportCategoryFilter.BUGS,
                onClick = { categoryFilter = ReportCategoryFilter.BUGS },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.BugReport,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Bugs ($bugReportsCount)") },
                modifier = Modifier.testTag("admin_reports_cat_bugs")
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filter == ReportFilter.ALL,
                onClick = { filter = ReportFilter.ALL },
                label = { Text("All Status") }
            )
            FilterChip(
                selected = filter == ReportFilter.OPEN,
                onClick = { filter = ReportFilter.OPEN },
                label = { Text("Open") }
            )
            FilterChip(
                selected = filter == ReportFilter.RESOLVED,
                onClick = { filter = ReportFilter.RESOLVED },
                label = { Text("Resolved") }
            )
        }

        when (reportsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                EmptyStateCard(
                    icon = Icons.Filled.BugReport,
                    title = "Unable to load reports",
                    body = reportsState.message,
                    action = {
                        Button(onClick = onRetry, shape = RoundedCornerShape(12.dp)) {
                            Text("Retry")
                        }
                    }
                )
            }
            is UiState.Success -> {
                val q = searchQuery.trim().lowercase().removePrefix("@")
                val filtered = remember(reportsState.data, q, filter, categoryFilter, memberByUid) {
                    reportsState.data.filter { r ->
                        val isUserReport = r.category.equals("user_report", ignoreCase = true) || !r.targetUid.isNullOrBlank()
                        val matchesCategory = when (categoryFilter) {
                            ReportCategoryFilter.ALL -> true
                            ReportCategoryFilter.USER_REPORTS -> isUserReport
                            ReportCategoryFilter.BUGS -> !isUserReport
                        }
                        val targetMember = r.targetUid?.let { memberByUid[it] }
                        val matchesQuery = q.isBlank() ||
                            r.details.lowercase().contains(q) ||
                            r.category.lowercase().contains(q) ||
                            r.reporterUsername.lowercase().contains(q) ||
                            r.reporterDisplayName.lowercase().contains(q) ||
                            (r.targetUsername?.lowercase()?.contains(q) == true) ||
                            (targetMember?.displayName?.lowercase()?.contains(q) == true)
                        val matchesFilter = when (filter) {
                            ReportFilter.ALL -> true
                            ReportFilter.OPEN -> !r.isResolved
                            ReportFilter.RESOLVED -> r.isResolved
                        }
                        matchesCategory && matchesQuery && matchesFilter
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = if (categoryFilter == ReportCategoryFilter.USER_REPORTS) Icons.Filled.Flag else Icons.Filled.BugReport,
                        title = if (reportsState.data.isEmpty()) "No submitted reports yet" else "No matching reports",
                        body = if (reportsState.data.isEmpty()) {
                            "Bug reports and user abuse reports submitted by members will appear here instantly."
                        } else {
                            "Try clearing your search or switching filters."
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                text = "${filtered.size} report(s) • Tap any report to inspect & take admin action",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                        items(filtered, key = { it.id }) { report ->
                            val targetMember = report.targetUid?.let { memberByUid[it] }
                            AdminReportCard(
                                report = report,
                                targetMember = targetMember,
                                busy = busy,
                                onClick = { onOpenReportDetail(report) },
                                onToggleResolved = { onToggleResolved(report) },
                                onRequestDelete = { pendingDelete = report }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Delete this report?") },
            text = {
                Text(
                    text = "This permanently removes the submitted issue from the Admin Panel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDelete = null
                        onDeleteReport(target)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("admin_confirm_delete_report")
                ) {
                    Text("Delete Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminReportCard(
    report: AdminReportRecord,
    targetMember: AdminMemberRecord?,
    busy: Boolean,
    onClick: () -> Unit,
    onToggleResolved: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val isUserReport = report.category.equals("user_report", ignoreCase = true) || !report.targetUid.isNullOrBlank()
    val categoryLabel = when (report.category.lowercase()) {
        "app_feedback" -> "Bug / Feedback"
        "user_report" -> "User Report"
        else -> report.category.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
    val statusColor = if (report.isResolved) Color(0xFF25D366) else Color(0xFFFF7043)
    val badgeColor = if (isUserReport) MaterialTheme.colorScheme.error else OfficialVerifiedBlue

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isUserReport && !report.isResolved) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .testTag("admin_report_card_${report.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(
                    name = report.reporterDisplayName.ifBlank { report.reporterUsername.ifBlank { "U" } },
                    avatarBase64 = report.reporterAvatarUrl,
                    size = 42.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = report.reporterDisplayName.ifBlank {
                                if (report.reporterUsername.isNotBlank()) "@${report.reporterUsername}" else "User"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (report.reporterIsAffiliate) {
                            Spacer(Modifier.width(5.dp))
                            VerifiedBlueBadge(size = 15.dp)
                        }
                    }
                    Text(
                        text = buildString {
                            append("Reported by ")
                            if (report.reporterUsername.isNotBlank()) append("@${report.reporterUsername} • ")
                            append(formatTimestampShort(report.createdAt).ifBlank { "Just now" })
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (report.isResolved) "Resolved" else "Open",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = badgeColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = categoryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (isUserReport) {
                    val againstText = buildString {
                        append("Against: ")
                        val dn = targetMember?.displayName?.takeIf { it.isNotBlank() }
                        val un = targetMember?.username?.takeIf { it.isNotBlank() } ?: report.targetUsername?.takeIf { it.isNotBlank() }
                        if (dn != null && un != null) append("$dn (@$un)")
                        else if (un != null) append("@$un")
                        else append(report.targetUid?.take(10) ?: "Unknown")
                        if (targetMember?.isBlocked == true) append(" • Blocked")
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = againstText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (isUserReport) "Take action →" else "Inspect & reply →",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = OfficialVerifiedBlue
                )
            }

            Spacer(Modifier.height(10.dp))

            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = report.details,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleResolved,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("admin_report_toggle_${report.id}")
                ) {
                    Icon(
                        imageVector = if (report.isResolved) Icons.Filled.Restore else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = if (report.isResolved) MaterialTheme.colorScheme.primary else Color(0xFF25D366),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (report.isResolved) "Reopen" else "Resolve",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (report.isResolved) MaterialTheme.colorScheme.primary else Color(0xFF25D366)
                    )
                }
                Button(
                    onClick = onRequestDelete,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("admin_report_delete_${report.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Delete", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
