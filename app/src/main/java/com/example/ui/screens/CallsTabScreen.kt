package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallRecord
import com.example.data.model.IceCandidateRecord
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.safeNavigationBarsPadding
import com.example.data.security.E2eeCryptoManager
import com.example.media.CallAudioController
import com.example.media.CloudflareRealtimeClient
import com.example.media.RealtimeIceBundle
import com.example.media.WebRtcCallEngine
import com.example.media.WebRtcCallState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IncomingVoiceBlurredBackground
import com.example.ui.components.IncomingVoiceCallerHeader
import com.example.ui.components.IncomingVoiceGlassBackButton
import com.example.ui.components.IncomingVoiceSwipeGlassDock
import com.example.ui.components.UserAvatar
import com.example.ui.components.WebRtcVideoRenderer
import com.example.ui.components.formatDurationSec
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalUChatColors
import com.example.viewmodel.UChatViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsTabScreen(
    viewModel: UChatViewModel
) {
    val myUid = viewModel.currentUserId
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val profilesState by viewModel.discoverableProfilesState.collectAsStateWithLifecycle()
    val presenceByUid by viewModel.presenceByUidState.collectAsStateWithLifecycle()
    val presenceNowMs by viewModel.presenceClockMs.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsersState.collectAsStateWithLifecycle()

    val blockedIds = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }
    val allProfiles = (profilesState as? UiState.Success)?.data ?: emptyList()
    val profileByUid = remember(allProfiles, presenceByUid) {
        buildMap {
            allProfiles.forEach { put(it.userId, it) }
            putAll(presenceByUid)
        }
    }

    var showNewCallSheet by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var selectedCallIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }

    val allCalls = (callsState as? UiState.Success)?.data ?: emptyList()
    val deletableCallIds = remember(allCalls) {
        allCalls.filter { !it.activeCall() }.map { it.id }.toSet()
    }
    val inSelectionMode = selectedCallIds.isNotEmpty()

    LaunchedEffect(deletableCallIds) {
        if (selectedCallIds.isNotEmpty()) {
            selectedCallIds = selectedCallIds.intersect(deletableCallIds)
        }
    }

    BackHandler(enabled = inSelectionMode) {
        selectedCallIds = emptySet()
    }

    fun toggleCallSelection(call: CallRecord) {
        if (call.activeCall()) return
        selectedCallIds = if (call.id in selectedCallIds) {
            selectedCallIds - call.id
        } else {
            selectedCallIds + call.id
        }
    }

    val strings = LocalAppStrings.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (inSelectionMode) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 8.dp, top = statusBarTop + 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { selectedCallIds = emptySet() },
                                modifier = Modifier.testTag("calls_selection_close_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancel selection")
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${selectedCallIds.size} selected",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    selectedCallIds = if (selectedCallIds.size == deletableCallIds.size) {
                                        emptySet()
                                    } else {
                                        deletableCallIds
                                    }
                                },
                                modifier = Modifier.testTag("calls_select_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SelectAll,
                                    contentDescription = "Select all call logs"
                                )
                            }
                            IconButton(
                                onClick = { confirmDeleteSelected = true },
                                modifier = Modifier.testTag("calls_delete_selected_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete selected call logs",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = statusBarTop + 10.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.tabCalls, style = MaterialTheme.typography.headlineMedium)
                    IconButton(
                        onClick = { confirmClearHistory = true },
                        modifier = Modifier.testTag("calls_clear_history_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear call history")
                    }
                }
            }

            when (val state = callsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is UiState.Error -> {
                    EmptyStateCard(Icons.Filled.Call, "Unable to load calls", state.message)
                }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Call,
                            title = "No recent calls",
                            body = "Place a real-time audio or video call with any UChat user.",
                            action = {
                                TextButton(onClick = { showNewCallSheet = true }) {
                                    Icon(Icons.Filled.AddIcCall, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Start a Call")
                                }
                            }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp)
                        ) {
                            items(state.data, key = { it.id }) { call ->
                                val peerProfile = profileByUid[call.peerUid(myUid)]
                                val livePeerName = call.peerName(myUid, profileByUid)
                                val livePeerUsername = call.peerUsername(myUid, profileByUid)
                                val canCallback = peerProfile?.hidesPresenceAndCalls() != true &&
                                    !call.peerUid(myUid).equals(UserProfile.SERVICE_NOTIFICATION_UID, ignoreCase = true)
                                val isSelected = call.id in selectedCallIds
                                CallHistoryRow(
                                    call = call,
                                    myUid = myUid,
                                    peerDisplayName = livePeerName,
                                    avatarBase64 = peerProfile?.avatarBase64,
                                    canCallback = canCallback,
                                    selected = isSelected,
                                    inSelectionMode = inSelectionMode,
                                    onLongPress = { toggleCallSelection(call) },
                                    onToggleSelect = { toggleCallSelection(call) },
                                    onCallback = { callType ->
                                        if (!canCallback) return@CallHistoryRow
                                        val target = peerProfile ?: UserProfile(
                                            userId = call.peerUid(myUid),
                                            username = livePeerUsername,
                                            displayName = livePeerName
                                        )
                                        viewModel.initiateCall(target, callType)
                                    }
                                )
                                HorizontalDivider(
                                    color = LocalUChatColors.current.divider.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(start = 78.dp, end = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!inSelectionMode) {
            FloatingActionButton(
                onClick = { showNewCallSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(20.dp)
                    .testTag("fab_new_call")
            ) {
                Icon(Icons.Filled.AddIcCall, contentDescription = "Start new call")
            }
        }
    }

    if (confirmDeleteSelected && selectedCallIds.isNotEmpty()) {
        val count = selectedCallIds.size
        AlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text(if (count == 1) "Delete Call Log" else "Delete $count Call Logs") },
            text = {
                Text(
                    if (count == 1) {
                        "Remove the selected call entry from your call log?"
                    } else {
                        "Remove the $count selected call entries from your call log?"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSelectedCallLogs(selectedCallIds)
                        selectedCallIds = emptySet()
                        confirmDeleteSelected = false
                    },
                    modifier = Modifier.testTag("calls_confirm_delete_selected_button")
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSelected = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Clear Call History") },
            text = { Text("Remove all completed call entries from your call log?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearCallHistory()
                    confirmClearHistory = false
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            }
        )
    }

    if (showNewCallSheet) {
        val callable = allProfiles.filter {
            it.userId != myUid &&
                it.userId !in blockedIds &&
                !it.hidesPresenceAndCalls()
        }
        ModalBottomSheet(
            onDismissRequest = { showNewCallSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeNavigationBarsPadding()
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Start Audio or Video Call",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                if (callable.isEmpty()) {
                    Text(
                        text = "Invite another user to sign in on UChat to start calling.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(300.dp)) {
                        items(callable, key = { it.userId }) { user ->
                            UserDirectoryRow(
                                profile = user,
                                presenceNowMs = presenceNowMs,
                                onClick = {
                                    showNewCallSheet = false
                                    viewModel.initiateCall(user, "audio")
                                },
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = {
                                            showNewCallSheet = false
                                            viewModel.initiateCall(user, "audio")
                                        }) {
                                            Icon(
                                                Icons.Filled.Call,
                                                contentDescription = "Voice call ${user.displayName}",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = {
                                            showNewCallSheet = false
                                            viewModel.initiateCall(user, "video")
                                        }) {
                                            Icon(
                                                Icons.Filled.Videocam,
                                                contentDescription = "Video call ${user.displayName}",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CallHistoryRow(
    call: CallRecord,
    myUid: String,
    peerDisplayName: String,
    avatarBase64: String?,
    canCallback: Boolean = true,
    selected: Boolean,
    inSelectionMode: Boolean,
    onLongPress: () -> Unit,
    onToggleSelect: () -> Unit,
    onCallback: (String) -> Unit
) {
    val extended = LocalUChatColors.current
    val isVideo = call.callType.equals("video", ignoreCase = true)
    val outgoing = call.outgoing(myUid)
    val missed = !outgoing && (call.status == "missed" || call.status == "rejected" || call.status == "cancelled")
    val directionIcon = when {
        missed -> Icons.AutoMirrored.Filled.CallMissed
        outgoing -> Icons.AutoMirrored.Filled.CallMade
        else -> Icons.AutoMirrored.Filled.CallReceived
    }
    val statusTint = if (missed) extended.missedRed else MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else Color.Transparent
            )
            .combinedClickable(
                onClick = {
                    if (inSelectionMode) onToggleSelect()
                    else if (canCallback) onCallback(if (isVideo) "video" else "audio")
                },
                onLongClick = onLongPress
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("call_history_row_${call.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            UserAvatar(name = peerDisplayName, avatarBase64 = avatarBase64, size = 48.dp)
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = peerDisplayName,
                style = MaterialTheme.typography.titleMedium,
                color = if (missed) extended.missedRed else MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(directionIcon, contentDescription = null, tint = statusTint, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                val typePrefix = if (isVideo) "Video • " else ""
                val durLabel = if (call.durationSec > 0L) " • ${formatDurationSec(call.durationSec)}" else " • ${call.status}"
                Text(
                    text = "$typePrefix${formatTimestampShort(call.createdAt)}$durLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!inSelectionMode && canCallback) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onCallback("audio") }) {
                    Icon(Icons.Filled.Call, contentDescription = "Voice callback", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onCallback("video") }) {
                    Icon(Icons.Filled.Videocam, contentDescription = "Video callback", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun ActiveCallOverlay(
    call: CallRecord,
    myUid: String,
    peerDisplayName: String = call.peerName(myUid),
    peerAvatarBase64: String? = null,
    peerE2eePublicKey: String? = null,
    customRingtoneUri: String?,
    soundEnabled: Boolean,
    candidatesFlow: Flow<List<IceCandidateRecord>>,
    loadRealtimeIceBundle: suspend () -> RealtimeIceBundle = { CloudflareRealtimeClient.peekCachedOrFallback() },
    autoAcceptIncoming: Boolean = false,
    minimized: Boolean = false,
    onMinimize: () -> Unit = {},
    onCallStatusSnapshot: (elapsedSec: Long, isConnected: Boolean, isIncomingRinging: Boolean) -> Unit = { _, _, _ -> },
    onPublishOffer: (String) -> Unit,
    onAcceptWithAnswer: (String) -> Unit,
    onMarkConnected: () -> Unit,
    onSendIceCandidate: (sdp: String, sdpMid: String, sdpMLineIndex: Int) -> Unit,
    onReject: () -> Unit,
    onRingTimeout: () -> Unit = {},
    onEnd: (Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOutgoing = call.outgoing(myUid)
    val isVideo = call.callType.equals("video", ignoreCase = true)

    var micMuted by remember(call.id) { mutableStateOf(false) }
    var speakerOn by remember(call.id) { mutableStateOf(isVideo) }
    val latestSpeakerOn by rememberUpdatedState(speakerOn)
    var cameraOn by remember(call.id) { mutableStateOf(isVideo) }
    var controlsVisible by remember(call.id) { mutableStateOf(true) }
    var showEncryptionDialog by remember(call.id) { mutableStateOf(false) }
    val elapsedSecFlow = remember(call.id) { MutableStateFlow(0L) }
    var calleeAccepted by remember(call.id) {
        mutableStateOf(isOutgoing || call.status != "ringing" || autoAcceptIncoming)
    }
    var offerPublished by remember(call.id) { mutableStateOf(false) }
    var lastAppliedOffer by remember(call.id) { mutableStateOf<String?>(null) }
    var lastAppliedAnswer by remember(call.id) { mutableStateOf<String?>(null) }
    var iceRestartCount by remember(call.id) { mutableLongStateOf(0L) }
    var iceNotice by remember(call.id) { mutableStateOf<String?>(null) }
    val initialCachedBundle = remember(call.id) {
        if (CloudflareRealtimeClient.hasFreshCloudflareCache()) {
            CloudflareRealtimeClient.peekCachedOrFallback()
        } else {
            null
        }
    }
    var iceBundle by remember(call.id) { mutableStateOf(initialCachedBundle) }
    var iceBundleReady by remember(call.id) { mutableStateOf(initialCachedBundle != null) }

    LaunchedEffect(call.id) {
        if (iceBundle == null) {
            val loaded = withTimeoutOrNull(1_500L) {
                runCatching { loadRealtimeIceBundle() }.getOrNull()
            } ?: CloudflareRealtimeClient.peekCachedOrFallback()
            iceBundle = loaded
            iceBundleReady = true
        }
    }

    LaunchedEffect(call.id, autoAcceptIncoming) {
        if (autoAcceptIncoming && !isOutgoing && !calleeAccepted) {
            CallAudioController.stopAllTones()
            calleeAccepted = true
        }
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionsChecked by remember(call.id) {
        mutableStateOf(hasAudioPermission && (!isVideo || hasCameraPermission))
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true || hasAudioPermission
        if (isVideo) {
            hasCameraPermission = results[Manifest.permission.CAMERA] == true || hasCameraPermission
        }
        permissionsChecked = true
    }

    fun requestMissingCallPermissions() {
        val missing = buildList {
            if (!hasAudioPermission) add(Manifest.permission.RECORD_AUDIO)
            if (isVideo && !hasCameraPermission) add(Manifest.permission.CAMERA)
        }
        if (missing.isNotEmpty()) {
            permissionsLauncher.launch(missing.toTypedArray())
        } else {
            permissionsChecked = true
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, call.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val audioNow = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                val camNow = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (audioNow) hasAudioPermission = true
                if (camNow) hasCameraPermission = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(call.id) {
        requestMissingCallPermissions()
    }

    val isIncomingRinging = call.status == "ringing" && !isOutgoing && !calleeAccepted

    // Enter voice-communication audio mode once when call becomes outgoing or accepted
    LaunchedEffect(call.id, isIncomingRinging) {
        if (!isIncomingRinging) {
            CallAudioController.prepareVoiceCallAudio(context, latestSpeakerOn)
        }
    }

    // Single source of truth for earpiece / speakerphone routing toggles (no double-thrashing)
    LaunchedEffect(call.id, isIncomingRinging, speakerOn) {
        if (!isIncomingRinging) {
            CallAudioController.setSpeakerphoneOn(context, speakerOn)
        }
    }

    // Hardware proximity sensor: turn screen off when held near ear in voice earpiece mode
    val useProximitySensor = !isIncomingRinging && !isVideo && !speakerOn
    LaunchedEffect(call.id, useProximitySensor) {
        CallAudioController.setProximityScreenOffEnabled(context, useProximitySensor)
    }

    // Keep screen awake during active video calls or speakerphone calls
    val keepScreenOn = !minimized && (isVideo || speakerOn)
    DisposableEffect(call.id, keepScreenOn) {
        val window = context.findActivity()?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Start WebRTC engine immediately for video calls (even while incoming is ringing) so the
    // camera preview opens instantly with zero delay. For voice-only calls, start once outgoing or accepted.
    val shouldStartWebRtc = if (isVideo) {
        hasCameraPermission || (permissionsChecked && hasAudioPermission && (isOutgoing || calleeAccepted))
    } else {
        permissionsChecked && hasAudioPermission && (isOutgoing || calleeAccepted)
    }
    val rtcEngine = remember(call.id, shouldStartWebRtc, hasAudioPermission) {
        if (!shouldStartWebRtc) {
            null
        } else {
            val bundle = iceBundle ?: CloudflareRealtimeClient.peekCachedOrFallback()
            if (!isIncomingRinging) {
                CallAudioController.prepareVoiceCallAudio(context, latestSpeakerOn)
            }
            WebRtcCallEngine(
                context = context,
                isVideoCall = isVideo,
                canCaptureCamera = isVideo && hasCameraPermission,
                iceServers = bundle.iceServers,
                usingCloudflareRealtime = bundle.usingCloudflareTurn,
                startMicMuted = isIncomingRinging || micMuted,
                onLocalIceCandidate = { cand ->
                    onSendIceCandidate(cand.sdp, cand.sdpMid ?: "0", cand.sdpMLineIndex)
                },
                onIceConnected = {
                    iceNotice = null
                    onMarkConnected()
                },
                onRemoteAudioReady = {
                    CallAudioController.setSpeakerphoneOn(context, latestSpeakerOn)
                },
                onIceDisconnectedOrFailed = { reason ->
                    iceNotice = reason
                }
            )
        }
    }

    // Apply fresh Cloudflare Realtime TURN credentials as soon as the parallel fetch finishes
    LaunchedEffect(rtcEngine, iceBundle) {
        val bundle = iceBundle
        if (rtcEngine != null && bundle != null) {
            rtcEngine.updateIceServers(bundle.iceServers, bundle.usingCloudflareTurn)
        }
    }

    // Keep mic strictly muted during incoming ringing video preview; unmute immediately when accepted
    LaunchedEffect(rtcEngine, isIncomingRinging, micMuted) {
        if (rtcEngine != null) {
            rtcEngine.setMicMuted(if (isIncomingRinging) true else micMuted)
        }
    }

    val rtcState by (rtcEngine?.state?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(WebRtcCallState()) })

    LaunchedEffect(rtcEngine, isVideo, hasCameraPermission) {
        if (rtcEngine != null && isVideo && hasCameraPermission && cameraOn && !rtcState.hasLocalCamera) {
            rtcEngine.enableCameraAfterPermissionGranted()
        }
    }
    val allCandidates by candidatesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val isLiveConnected = call.status == "connected" || rtcState.isConnected

    // Standard call ringing timeout (45s): automatically disconnect unanswered calls
    LaunchedEffect(call.id, call.status, calleeAccepted, isLiveConnected) {
        val isStillRinging = call.status == "ringing" && !isLiveConnected && (isOutgoing || !calleeAccepted)
        if (isStillRinging) {
            val createdMs = call.createdAt?.epochMillis
            val serverAgeMs = if (createdMs != null) System.currentTimeMillis() - createdMs else 0L
            val remainingMs = if (serverAgeMs in 0L until CallRecord.RING_TIMEOUT_MS) {
                (CallRecord.RING_TIMEOUT_MS - serverAgeMs).coerceAtLeast(1_000L)
            } else {
                CallRecord.RING_TIMEOUT_MS
            }
            delay(remainingMs)
            rtcEngine?.release()
            CallAudioController.resetAudioRouting(context)
            onRingTimeout()
        }
    }

    // Caller creates & publishes initial WebRTC SDP Offer once mic + Cloudflare ICE credentials are ready
    LaunchedEffect(rtcEngine, hasAudioPermission, iceBundleReady) {
        if (rtcEngine != null && isOutgoing && hasAudioPermission && iceBundleReady && !offerPublished) {
            offerPublished = true
            rtcEngine.createOffer(iceRestart = false) { offerSdp ->
                onPublishOffer(offerSdp)
            }
        }
    }

    // Caller applies remote SDP Answer whenever callee publishes or updates it (including after ICE restart)
    LaunchedEffect(rtcEngine, call.sdpAnswer) {
        val remoteAnswer = call.sdpAnswer
        if (rtcEngine != null && isOutgoing && !remoteAnswer.isNullOrBlank() && remoteAnswer != lastAppliedAnswer) {
            lastAppliedAnswer = remoteAnswer
            rtcEngine.setRemoteAnswer(remoteAnswer)
        }
    }

    // Callee applies remote SDP Offer and publishes SDP Answer (also handles caller ICE restart offers)
    LaunchedEffect(rtcEngine, calleeAccepted, hasAudioPermission, iceBundleReady, call.sdpOffer) {
        val remoteOffer = call.sdpOffer
        if (rtcEngine != null && !isOutgoing && calleeAccepted && hasAudioPermission && iceBundleReady &&
            !remoteOffer.isNullOrBlank() && remoteOffer != lastAppliedOffer
        ) {
            lastAppliedOffer = remoteOffer
            rtcEngine.handleRemoteOfferAndCreateAnswer(remoteOffer) { answerSdp ->
                onAcceptWithAnswer(answerSdp)
            }
        }
    }

    // Multi-attempt automatic ICE restart if caller stays stuck connecting/disconnected/failed (handles Wi-Fi <-> 5G switches)
    LaunchedEffect(rtcEngine, isOutgoing, lastAppliedAnswer, rtcState.iceState, iceRestartCount) {
        val needsRecovery = rtcState.iceState == "FAILED" ||
            rtcState.iceState == "DISCONNECTED" ||
            (!rtcState.isConnected && !lastAppliedAnswer.isNullOrBlank())
        if (rtcEngine != null && isOutgoing && !lastAppliedAnswer.isNullOrBlank() && needsRecovery && iceRestartCount < 3L) {
            val waitMs = when (rtcState.iceState) {
                "FAILED" -> 2_000L
                "DISCONNECTED" -> 4_500L
                else -> 9_000L
            }
            delay(waitMs)
            val stillBroken = rtcState.iceState == "FAILED" ||
                rtcState.iceState == "DISCONNECTED" ||
                !rtcState.isConnected
            if (stillBroken && iceRestartCount < 3L) {
                iceRestartCount += 1L
                iceNotice = if (isVideo) "Reconnecting video..." else "Reconnecting voice..."
                rtcEngine.createOffer(iceRestart = true) { newOfferSdp ->
                    onPublishOffer(newOfferSdp)
                }
            }
        }
    }

    // Feed incoming remote ICE candidates from Supabase into PeerConnection
    LaunchedEffect(rtcEngine, allCandidates) {
        if (rtcEngine != null) {
            allCandidates
                .filter { it.senderId != myUid }
                .forEach { record ->
                    rtcEngine.addRemoteIceCandidate(
                        sdpMid = record.sdpMid,
                        sdpMLineIndex = record.sdpMLineIndex.toInt(),
                        sdp = record.candidate
                    )
                }
        }
    }

    // Ringtone / Ringback lifecycle (continuous PCM AudioTrack ringback for outgoing, resilient looped ringtone for incoming)
    LaunchedEffect(call.id, call.status, calleeAccepted, soundEnabled) {
        if (call.status == "ringing" && !(!isOutgoing && calleeAccepted) && soundEnabled) {
            if (isOutgoing) {
                CallAudioController.startOutgoingRingback(context, call.id, scope, latestSpeakerOn)
            } else {
                CallAudioController.startIncomingRingtone(context, call.id, customRingtoneUri)
            }
        } else {
            CallAudioController.stopAllTones()
        }
    }

    // Report initial/state transitions upward without recomposing ActiveCallOverlay every second
    val latestOnCallStatusSnapshot by rememberUpdatedState(onCallStatusSnapshot)
    LaunchedEffect(call.id, isLiveConnected, isIncomingRinging) {
        latestOnCallStatusSnapshot(elapsedSecFlow.value, isLiveConnected, isIncomingRinging)
    }

    // Re-apply speaker/earpiece route right after WebRTC audio track connects & count live call duration
    LaunchedEffect(call.id, isLiveConnected) {
        if (isLiveConnected) {
            CallAudioController.stopAllTones()
            CallAudioController.prepareVoiceCallAudio(context, latestSpeakerOn)
            delay(350L)
            CallAudioController.setSpeakerphoneOn(context, latestSpeakerOn)
            while (true) {
                delay(1000L)
                val next = elapsedSecFlow.value + 1L
                elapsedSecFlow.value = next
                latestOnCallStatusSnapshot(next, true, false)
            }
        }
    }

    DisposableEffect(rtcEngine) {
        onDispose {
            rtcEngine?.release()
        }
    }

    DisposableEffect(call.id) {
        onDispose {
            CallAudioController.resetAudioRouting(context)
        }
    }

    // Pressing Back during a running call minimizes it to the green top call timer bar (like WhatsApp)
    BackHandler(enabled = !minimized) {
        onMinimize()
    }

    // When minimized, keep all WebRTC engine/audio/timer effects alive while hiding full-screen UI
    if (minimized) return

    val activeIceNotice = iceNotice
    val staticStatusLabel = when {
        !hasAudioPermission && permissionsChecked -> "Microphone permission required"
        activeIceNotice != null -> activeIceNotice
        call.status == "ringing" && isOutgoing -> "Ringing..."
        isIncomingRinging -> if (isVideo) "Incoming video call" else "Incoming voice call"
        else -> "Connecting..."
    }

    val peerUid = call.peerUid(myUid)
    val callVerification = remember(
        call.id,
        myUid,
        peerUid,
        peerE2eePublicKey,
        rtcState.localDtlsFingerprint,
        rtcState.remoteDtlsFingerprint,
        call.signalingEncrypted
    ) {
        E2eeCryptoManager.computeCallVerification(
            myUid = myUid,
            peerUid = peerUid,
            callId = call.id,
            peerPublicKeyBase64 = peerE2eePublicKey,
            localDtlsFingerprint = rtcState.localDtlsFingerprint,
            remoteDtlsFingerprint = rtcState.remoteDtlsFingerprint,
            signalingEncrypted = call.signalingEncrypted
        )
    }

    val isIncomingVoiceCall = isIncomingRinging && !isVideo
    var incomingSwipeBias by remember(call.id) { mutableFloatStateOf(0f) }
    var incomingCompletingAccept by remember(call.id) { mutableStateOf(false) }
    var incomingDismissingDecline by remember(call.id) { mutableStateOf(false) }
    LaunchedEffect(isIncomingVoiceCall) {
        if (!isIncomingVoiceCall) {
            incomingCompletingAccept = false
        }
    }
    val stageOverlayAlpha by animateFloatAsState(
        targetValue = when {
            incomingDismissingDecline -> 0f
            incomingCompletingAccept -> 0.72f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "incoming_voice_stage_alpha"
    )
    val stageOverlayScale by animateFloatAsState(
        targetValue = when {
            incomingDismissingDecline -> 0.96f
            incomingCompletingAccept -> 0.965f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "incoming_voice_stage_scale"
    )

    val remoteVideoTrack = if (isVideo) rtcState.remoteVideoTrack else null
    val localVideoTrack = if (isVideo && cameraOn && hasCameraPermission) rtcState.localVideoTrack else null
    val showRemoteFullScreen = isVideo && isLiveConnected && remoteVideoTrack != null && rtcEngine != null
    val showLocalFullScreenPreview = isVideo && !showRemoteFullScreen && localVideoTrack != null && rtcEngine != null
    val showLocalPiP = isVideo && showRemoteFullScreen && localVideoTrack != null && rtcEngine != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .scale(stageOverlayScale)
            .alpha(stageOverlayAlpha)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF071D13), Color(0xFF030705), Color(0xFF06130C))
                )
            )
            .clickable(
                enabled = showRemoteFullScreen,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
            }
            .testTag("active_call_overlay")
    ) {
        // 0. Full-bleed blurred caller profile picture backdrop for incoming voice calls with smooth accept crossfade
        AnimatedVisibility(
            visible = isIncomingVoiceCall,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(420, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            IncomingVoiceBlurredBackground(
                peerDisplayName = peerDisplayName,
                peerAvatarBase64 = peerAvatarBase64,
                swipeAmbientBias = incomingSwipeBias,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 1. Full-screen remote video (when connected) or instant full-screen local camera preview (outgoing & incoming ringing)
        if (showRemoteFullScreen && rtcEngine != null && remoteVideoTrack != null) {
            WebRtcVideoRenderer(
                videoTrack = remoteVideoTrack,
                eglBaseContext = rtcEngine.eglBase.eglBaseContext,
                mirror = false,
                zOrderMediaOverlay = false,
                rendererKey = "remote_full_${call.id}",
                modifier = Modifier.fillMaxSize()
            )
            if (!rtcState.remoteFirstFrameReady) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF071D13), Color(0xFF030705), Color(0xFF06130C))
                            )
                        )
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        UserAvatar(
                            name = peerDisplayName,
                            avatarBase64 = peerAvatarBase64,
                            size = 104.dp
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Connecting video...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        } else if (showLocalFullScreenPreview && rtcEngine != null && localVideoTrack != null) {
            WebRtcVideoRenderer(
                videoTrack = localVideoTrack,
                eglBaseContext = rtcEngine.eglBase.eglBaseContext,
                mirror = rtcState.isFrontCamera,
                zOrderMediaOverlay = false,
                rendererKey = "local_full_${call.id}",
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle legibility scrims over live video
        if (showRemoteFullScreen || showLocalFullScreenPreview) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.68f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                    )
            )
        }

        // 2. Floating Picture-in-Picture local camera preview (tap to switch front/back camera)
        if (showLocalPiP && rtcEngine != null && localVideoTrack != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 16.dp)
                    .width(110.dp)
                    .height(158.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF101316))
                    .border(1.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                    .clickable { rtcEngine.switchCamera() }
                    .testTag("call_local_pip_preview")
            ) {
                WebRtcVideoRenderer(
                    videoTrack = localVideoTrack,
                    eglBaseContext = rtcEngine.eglBase.eglBaseContext,
                    mirror = rtcState.isFrontCamera,
                    zOrderMediaOverlay = true,
                    rendererKey = "local_pip_${call.id}",
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 3. Top-left Minimize / Back button so users can collapse the running call into the green top bar
        AnimatedVisibility(
            visible = !showRemoteFullScreen || controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(
                    start = if (isIncomingVoiceCall) 20.dp else 16.dp,
                    top = if (isIncomingVoiceCall) 16.dp else 12.dp
                )
        ) {
            if (isIncomingVoiceCall) {
                IncomingVoiceGlassBackButton(onClick = onMinimize)
            } else {
                Surface(
                    color = Color.Black.copy(alpha = 0.46f),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .clickable(onClick = onMinimize)
                        .testTag("call_minimize_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Minimize call",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // 4. Caller / Peer header identity & live status pill
        val headerTopPadding by animateDpAsState(
            targetValue = when {
                isIncomingVoiceCall -> 74.dp
                showRemoteFullScreen -> 18.dp
                else -> 72.dp
            },
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
            label = "call_header_top_padding"
        )
        AnimatedVisibility(
            visible = !showRemoteFullScreen || controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(
                    top = headerTopPadding,
                    start = if (showRemoteFullScreen) 72.dp else 24.dp,
                    end = if (showLocalPiP) 136.dp else 24.dp
                )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedContent(
                    targetState = isIncomingVoiceCall,
                    transitionSpec = {
                        (fadeIn(tween(320, delayMillis = 60)) + scaleIn(tween(340, delayMillis = 60), initialScale = 0.94f)) togetherWith
                            (fadeOut(tween(220)) + scaleOut(tween(240), targetScale = 1.03f))
                    },
                    label = "call_header_mode_transition"
                ) { incomingVoiceHeader ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (incomingVoiceHeader) {
                            IncomingVoiceCallerHeader(
                                peerDisplayName = peerDisplayName,
                                peerUsername = call.peerUsername(myUid),
                                peerAvatarBase64 = peerAvatarBase64,
                                callVerification = callVerification,
                                onShowEncryptionDialog = { showEncryptionDialog = true }
                            )
                        } else {
                    if (!showRemoteFullScreen) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(116.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
                        ) {
                            UserAvatar(
                                name = peerDisplayName,
                                avatarBase64 = peerAvatarBase64,
                                size = 96.dp
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                    }
                    Text(
                        text = peerDisplayName,
                        style = if (showRemoteFullScreen) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                    if (!showRemoteFullScreen) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "@${call.peerUsername(myUid)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(if (showRemoteFullScreen) 6.dp else 14.dp))
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isLiveConnected) Color(0xFF25D366) else MaterialTheme.colorScheme.primary
                                    )
                            )
                            Spacer(Modifier.width(8.dp))
                            val routePrefix = if (isLiveConnected) {
                                if (speakerOn) "Speaker • " else "Earpiece • "
                            } else ""
                            val transportSuffix = when {
                                isLiveConnected && rtcState.transportMode.isNotBlank() -> " • ${rtcState.transportMode}"
                                isLiveConnected && rtcState.usingCloudflareRealtime -> " • HD"
                                else -> ""
                            }
                            CallStatusPillText(
                                isLiveConnected = isLiveConnected,
                                elapsedSecFlow = elapsedSecFlow,
                                staticStatusLabel = staticStatusLabel,
                                routePrefix = routePrefix,
                                transportSuffix = transportSuffix
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = Color.Black.copy(alpha = 0.48f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(
                                1.dp,
                                Color(0xFF25D366).copy(alpha = if (callVerification.isVerifiedReady) 0.45f else 0.24f),
                                RoundedCornerShape(50)
                            )
                            .clickable { showEncryptionDialog = true }
                            .testTag("call_e2ee_badge")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "End-to-end encrypted call",
                                tint = Color(0xFF25D366),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (callVerification.isVerifiedReady) {
                                    callVerification.emojiStrip
                                } else {
                                    "End-to-End Encrypted"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.94f),
                                fontWeight = FontWeight.Medium
                            )
                        }
                        }
                        }
                    }
                }
                if (!hasAudioPermission && permissionsChecked) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { requestMissingCallPermissions() },
                        modifier = Modifier.testTag("call_allow_mic_button")
                    ) {
                        Text("Allow Microphone")
                    }
                } else if (isVideo && !hasCameraPermission && permissionsChecked) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { requestMissingCallPermissions() },
                        modifier = Modifier.testTag("call_allow_camera_button")
                    ) {
                        Text("Allow Camera")
                    }
                }
                if (isVideo && rtcState.cameraError != null && hasCameraPermission) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { rtcEngine?.retryCamera() },
                        modifier = Modifier.testTag("call_retry_camera_button")
                    ) {
                        Text(
                            text = rtcState.cameraError ?: "Retry Camera",
                            color = Color(0xFFFFD60A),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (rtcState.errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = rtcState.errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // 5. Bottom Floating Call Controls Dock (animated liquid-glass swipe pill -> live call dock)
        AnimatedVisibility(
            visible = isIncomingVoiceCall,
            enter = fadeIn(tween(260)) + slideInVertically(tween(300)) { it / 3 },
            exit = fadeOut(tween(220)) + slideOutVertically(tween(260)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeNavigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 36.dp)
                .fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                IncomingVoiceSwipeGlassDock(
                    onSwipeAmbientBiasChanged = { bias -> incomingSwipeBias = bias },
                    onCommitTransitionStarted = { accepted ->
                        CallAudioController.stopAllTones()
                        if (accepted) {
                            incomingCompletingAccept = true
                        } else {
                            incomingDismissingDecline = true
                        }
                    },
                    onAccept = {
                        CallAudioController.stopAllTones()
                        requestMissingCallPermissions()
                        calleeAccepted = true
                    },
                    onReject = {
                        CallAudioController.stopAllTones()
                        onReject()
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = !isIncomingVoiceCall && (!showRemoteFullScreen || controlsVisible || isIncomingRinging),
            enter = fadeIn(tween(280, delayMillis = 90)) + slideInVertically(tween(320, delayMillis = 90)) { it / 3 },
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeNavigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .fillMaxWidth()
        ) {
                Surface(
                    color = Color(0xFF121417).copy(alpha = 0.90f),
                    shape = RoundedCornerShape(32.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(32.dp))
                ) {
                    if (isIncomingRinging) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp, horizontal = 40.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CallCircleButton(
                                icon = Icons.Filled.CallEnd,
                                label = "Decline",
                                bg = Color(0xFFFF453A),
                                onClick = {
                                    CallAudioController.stopAllTones()
                                    onReject()
                                },
                                testTag = "call_reject_button"
                            )
                            CallCircleButton(
                                icon = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                                label = "Accept",
                                bg = Color(0xFF25D366),
                                iconTint = Color.Black,
                                onClick = {
                                    CallAudioController.stopAllTones()
                                    requestMissingCallPermissions()
                                    calleeAccepted = true
                                },
                                testTag = "call_accept_button"
                            )
                        }
                    } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp, horizontal = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            CallCircleButton(
                                icon = if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                label = if (micMuted) "Unmute" else "Mute",
                                bg = if (micMuted) Color.White else Color.White.copy(alpha = 0.16f),
                                iconTint = if (micMuted) Color.Black else Color.White,
                                buttonSizeDp = if (isVideo) 54 else 58,
                                onClick = {
                                    micMuted = !micMuted
                                    rtcEngine?.setMicMuted(micMuted)
                                    CallAudioController.setMicrophoneMute(context, micMuted)
                                },
                                testTag = "call_mute_button"
                            )
                            if (isVideo) {
                                CallCircleButton(
                                    icon = if (cameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                    label = if (cameraOn) "Video" else "Cam Off",
                                    bg = if (!cameraOn) Color.White else Color.White.copy(alpha = 0.16f),
                                    iconTint = if (!cameraOn) Color.Black else Color.White,
                                    buttonSizeDp = 54,
                                    onClick = {
                                        if (!hasCameraPermission) {
                                            requestMissingCallPermissions()
                                        } else {
                                            cameraOn = !cameraOn
                                            rtcEngine?.setCameraEnabled(cameraOn)
                                        }
                                    },
                                    testTag = "call_camera_toggle_button"
                                )
                                CallCircleButton(
                                    icon = Icons.Filled.Cameraswitch,
                                    label = "Flip",
                                    bg = Color.White.copy(alpha = 0.16f),
                                    iconTint = Color.White,
                                    buttonSizeDp = 54,
                                    onClick = {
                                        if (hasCameraPermission && cameraOn) {
                                            rtcEngine?.switchCamera()
                                        }
                                    },
                                    testTag = "call_flip_camera_button"
                                )
                            }
                            CallCircleButton(
                                icon = if (speakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.Hearing,
                                label = if (speakerOn) "Speaker" else "Earpiece",
                                bg = if (speakerOn) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.16f),
                                iconTint = if (speakerOn) Color.Black else Color.White,
                                buttonSizeDp = if (isVideo) 54 else 58,
                                onClick = {
                                    speakerOn = !speakerOn
                                },
                                testTag = "call_speaker_button"
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        CallCircleButton(
                            icon = Icons.Filled.CallEnd,
                            label = if (call.status == "ringing" && isOutgoing) "Cancel" else "End Call",
                            bg = Color(0xFFFF453A),
                            buttonSizeDp = 64,
                            onClick = {
                                rtcEngine?.release()
                                CallAudioController.resetAudioRouting(context)
                                onEnd(elapsedSecFlow.value)
                            },
                            testTag = "call_end_button"
                        )
                    }
                }
            }
        }

        if (showEncryptionDialog) {
            AlertDialog(
                onDismissRequest = { showEncryptionDialog = false },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = Color(0xFF25D366),
                        modifier = Modifier.size(28.dp)
                    )
                },
                title = {
                    Text(
                        text = "End-to-End Encrypted Call",
                        textAlign = TextAlign.Center
                    )
                },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (callVerification.isVerifiedReady) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        Color(0xFF25D366).copy(alpha = 0.35f),
                                        RoundedCornerShape(18.dp)
                                    )
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = callVerification.emojis.joinToString("  "),
                                        style = MaterialTheme.typography.headlineMedium,
                                        textAlign = TextAlign.Center
                                    )
                                    if (callVerification.shortHexCode.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Verification Code: ${callVerification.shortHexCode}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Compare these 4 emojis with $peerDisplayName. If they match on both screens, this call is 100% end-to-end encrypted — neither UChat nor relay servers can hear or watch.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = "Audio, video, and call setup signaling with $peerDisplayName are protected with End-to-End Encryption. Your 4 verification emojis will appear as soon as the call connects.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Media: ${callVerification.mediaCipherLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "Signaling: ${callVerification.signalingCipherLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (callVerification.localFingerprintShort.isNotBlank()) {
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "DTLS Local: ${callVerification.localFingerprintShort}...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (callVerification.remoteFingerprintShort.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "DTLS Peer: ${callVerification.remoteFingerprintShort}...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = { showEncryptionDialog = false },
                        modifier = Modifier.testTag("call_e2ee_dialog_ok_button")
                    ) {
                        Text("Got it")
                    }
                }
            )
        }
    }
}

@Composable
private fun CallStatusPillText(
    isLiveConnected: Boolean,
    elapsedSecFlow: StateFlow<Long>,
    staticStatusLabel: String,
    routePrefix: String,
    transportSuffix: String
) {
    val elapsedSec by elapsedSecFlow.collectAsStateWithLifecycle()
    val label = if (isLiveConnected) formatDurationSec(elapsedSec) else staticStatusLabel
    Text(
        text = "$routePrefix$label$transportSuffix",
        style = MaterialTheme.typography.labelLarge,
        color = Color.White
    )
}

@Composable
private fun CallCircleButton(
    icon: ImageVector,
    label: String,
    bg: Color,
    iconTint: Color = Color.White,
    buttonSizeDp: Int = 58,
    onClick: () -> Unit,
    testTag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            color = bg,
            shape = CircleShape,
            modifier = Modifier
                .size(buttonSizeDp.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size((buttonSizeDp * 0.45f).dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 1
        )
    }
}
