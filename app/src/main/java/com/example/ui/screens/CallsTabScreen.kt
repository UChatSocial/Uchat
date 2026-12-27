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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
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
import com.example.ui.components.GlassmorphismCallControlContainer
import com.example.ui.components.IncomingVoiceBlurredBackground
import com.example.ui.components.IncomingVoiceCallerHeader
import com.example.ui.components.IncomingVoiceSwipeGlassDock
import com.example.ui.components.LiquidGlassCallOptionButton
import com.example.ui.components.LiquidGlassStatusPill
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
    val isBusy = call.isBusySignal()
    val missed = !outgoing && (call.status == "missed" || call.status == "rejected" || call.status == "cancelled" || isBusy)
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
                val statusLabel = if (isBusy) "Busy" else call.status
                val durLabel = if (call.durationSec > 0L) " • ${formatDurationSec(call.durationSec)}" else " • $statusLabel"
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
    isPeerBusy: Boolean = false,
    onDismissBusy: () -> Unit = {},
    minimized: Boolean = false,
    onMinimize: () -> Unit = {},
    externalMuteToggleSignal: Long = 0L,
    externalSpeakerToggleSignal: Long = 0L,
    onAudioStateSnapshot: (micMuted: Boolean, speakerOn: Boolean) -> Unit = { _, _ -> },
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
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val isOutgoing = call.outgoing(myUid)
    val isVideo = call.callType.equals("video", ignoreCase = true)

    // Dismiss any active chat keyboard / text focus immediately so background inputs stay sealed
    LaunchedEffect(call.id, minimized) {
        if (!minimized) {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
        }
    }

    var micMuted by remember(call.id) { mutableStateOf(false) }
    var speakerOn by remember(call.id) { mutableStateOf(isVideo) }
    val latestSpeakerOn by rememberUpdatedState(speakerOn)
    val latestOnAudioStateSnapshot by rememberUpdatedState(onAudioStateSnapshot)
    var cameraOn by remember(call.id) { mutableStateOf(isVideo) }
    var controlsVisible by remember(call.id) { mutableStateOf(true) }
    var showEncryptionDialog by remember(call.id) { mutableStateOf(false) }
    var lastHandledMuteSignal by remember(call.id) { mutableLongStateOf(externalMuteToggleSignal) }
    var lastHandledSpeakerSignal by remember(call.id) { mutableLongStateOf(externalSpeakerToggleSignal) }

    LaunchedEffect(call.id, micMuted, speakerOn) {
        latestOnAudioStateSnapshot(micMuted, speakerOn)
    }

    LaunchedEffect(call.id, externalMuteToggleSignal) {
        if (externalMuteToggleSignal != lastHandledMuteSignal) {
            lastHandledMuteSignal = externalMuteToggleSignal
            val next = !micMuted
            micMuted = next
            CallAudioController.setMicrophoneMute(context, next)
        }
    }

    LaunchedEffect(call.id, externalSpeakerToggleSignal) {
        if (externalSpeakerToggleSignal != lastHandledSpeakerSignal) {
            lastHandledSpeakerSignal = externalSpeakerToggleSignal
            speakerOn = !speakerOn
        }
    }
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

    val isIncomingRinging = !isPeerBusy && call.status == "ringing" && !isOutgoing && !calleeAccepted

    // Enter voice-communication audio mode once when call becomes outgoing or accepted
    LaunchedEffect(call.id, isIncomingRinging, isPeerBusy) {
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
    val useProximitySensor = !isIncomingRinging && !isPeerBusy && !isVideo && !speakerOn
    LaunchedEffect(call.id, useProximitySensor) {
        CallAudioController.setProximityScreenOffEnabled(context, useProximitySensor)
    }

    // Keep screen awake during active video calls or speakerphone calls
    val keepScreenOn = !minimized && (isVideo || speakerOn || isPeerBusy)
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
    // camera preview opens instantly with zero delay. Release immediately if peer is busy.
    val shouldStartWebRtc = if (isPeerBusy) {
        false
    } else if (isVideo) {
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
    val isLiveConnected = !isPeerBusy && (call.status == "connected" || rtcState.isConnected)

    // Standard call ringing timeout (45s): automatically disconnect unanswered calls
    LaunchedEffect(call.id, call.status, calleeAccepted, isLiveConnected, isPeerBusy) {
        val isStillRinging = !isPeerBusy && call.status == "ringing" && !isLiveConnected && (isOutgoing || !calleeAccepted)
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

    val latestOnDismissBusy by rememberUpdatedState(onDismissBusy)

    // Busy-on-another-call tone (2-second dual-tone busy beep, then cleanly close call screen)
    LaunchedEffect(call.id, isPeerBusy, soundEnabled) {
        if (isPeerBusy) {
            CallAudioController.stopAllTones()
            if (soundEnabled) {
                CallAudioController.playBusyTone(context, call.id, scope, latestSpeakerOn)
            }
            delay(2_250L)
            CallAudioController.resetAudioRouting(context)
            latestOnDismissBusy()
        }
    }

    // Ringtone / Ringback lifecycle (continuous PCM AudioTrack ringback for outgoing, resilient looped ringtone for incoming)
    LaunchedEffect(call.id, call.status, calleeAccepted, soundEnabled, isPeerBusy) {
        if (isPeerBusy) return@LaunchedEffect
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

    // Pressing Back on a picked-up or outgoing call minimizes it into the green top bar so the user can keep using UChat
    BackHandler(enabled = !minimized) {
        when {
            isPeerBusy -> {
                CallAudioController.resetAudioRouting(context)
                onDismissBusy()
            }
            !isIncomingRinging -> onMinimize()
        }
    }

    // When minimized, keep all WebRTC engine/audio/timer effects alive while hiding full-screen UI
    if (minimized) return

    val activeIceNotice = iceNotice
    val busyPeerLabel = peerDisplayName.trim().ifBlank { call.peerUsername(myUid).ifBlank { "User" } }
    val staticStatusLabel = when {
        isPeerBusy -> "$busyPeerLabel Busy in Another Call"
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

    val remoteVideoTrack = if (isVideo && !isPeerBusy) rtcState.remoteVideoTrack else null
    val localVideoTrack = if (isVideo && !isPeerBusy && cameraOn && hasCameraPermission) rtcState.localVideoTrack else null
    val showRemoteFullScreen = isVideo && !isPeerBusy && isLiveConnected && remoteVideoTrack != null && rtcEngine != null
    val showLocalFullScreenPreview = isVideo && !isPeerBusy && !showRemoteFullScreen && localVideoTrack != null && rtcEngine != null
    val showLocalPiP = isVideo && !isPeerBusy && showRemoteFullScreen && rtcEngine != null
    val useBlurredVoiceBackdrop = !isVideo || (!showRemoteFullScreen && !showLocalFullScreenPreview)

    // Auto-hide remote full-screen video chrome after 4.5s of inactivity
    var pipDragOffset by remember(call.id) { mutableStateOf(Offset.Zero) }
    var pipTargetCorner by remember(call.id) { mutableStateOf(1) } // 0=TL, 1=TR, 2=BL, 3=BR
    var pipIsDragging by remember(call.id) { mutableStateOf(false) }

    LaunchedEffect(showRemoteFullScreen, controlsVisible) {
        if (showRemoteFullScreen && controlsVisible) {
            delay(4500L)
            controlsVisible = false
        }
    }

    // Always 100% opaque full-screen root (zero alpha/scale shrink on answer so Chat UI NEVER flashes)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D14))
            .testTag("active_call_overlay")
    ) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val density = LocalDensity.current
        val statusBarTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
        val pipWPx = with(density) { 112.dp.toPx() }
        val pipHPx = with(density) { 158.dp.toPx() }
        val pipMarginPx = with(density) { 16.dp.toPx() }
        val pipTopY = statusBarTopPx + with(density) { 14.dp.toPx() }
        val pipBottomY = (containerH - pipHPx - with(density) { 196.dp.toPx() }).coerceAtLeast(pipTopY)
        val pipLeftX = pipMarginPx
        val pipRightX = (containerW - pipWPx - pipMarginPx).coerceAtLeast(pipLeftX)
        val snapTarget = remember(pipTargetCorner, pipLeftX, pipRightX, pipTopY, pipBottomY) {
            when (pipTargetCorner) {
                0 -> Offset(pipLeftX, pipTopY)
                2 -> Offset(pipLeftX, pipBottomY)
                3 -> Offset(pipRightX, pipBottomY)
                else -> Offset(pipRightX, pipTopY)
            }
        }
        val animatedPipPos by animateOffsetAsState(
            targetValue = if (pipIsDragging) pipDragOffset else snapTarget,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "video_pip_snap"
        )
        // 0. Airtight full-screen touch shield below call controls so NO tap/scroll/focus can leak to Chat UI underneath
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(showRemoteFullScreen) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val startPos = down.position
                        var movedPastSlop = false
                        val touchSlop = viewConfiguration.touchSlop
                        while (true) {
                            val event = awaitPointerEvent()
                            var anyPressed = false
                            for (change in event.changes) {
                                if ((change.position - startPos).getDistance() > touchSlop) {
                                    movedPastSlop = true
                                }
                                change.consume()
                                if (change.pressed) anyPressed = true
                            }
                            if (!anyPressed) break
                        }
                        if (!movedPastSlop && showRemoteFullScreen) {
                            controlsVisible = !controlsVisible
                        }
                    }
                }
        )

        // 1. Continuous heavily blurred profile backdrop for ALL voice calls (incoming, outgoing, connecting, connected, busy)
        if (useBlurredVoiceBackdrop) {
            IncomingVoiceBlurredBackground(
                peerDisplayName = peerDisplayName,
                peerAvatarBase64 = peerAvatarBase64,
                swipeAmbientBias = if (isIncomingVoiceCall) incomingSwipeBias else 0f,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Full-screen remote video (when connected) or instant full-screen local camera preview (outgoing & incoming ringing)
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
                    modifier = Modifier.fillMaxSize()
                ) {
                    IncomingVoiceBlurredBackground(
                        peerDisplayName = peerDisplayName,
                        peerAvatarBase64 = peerAvatarBase64,
                        modifier = Modifier.fillMaxSize()
                    )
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
                            color = Color.White.copy(alpha = 0.88f)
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
                    .height(220.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f))
                        )
                    )
            )
        }

        // 3. Draggable, corner-snapping Picture-in-Picture local preview with camera-off fallback & flip badge
        if (showLocalPiP && rtcEngine != null) {
            val activePos = if (pipIsDragging) pipDragOffset else animatedPipPos
            Box(
                modifier = Modifier
                    .offset { IntOffset(activePos.x.roundToInt(), activePos.y.roundToInt()) }
                    .width(112.dp)
                    .height(158.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF10151C))
                    .border(
                        width = 1.5.dp,
                        color = if (pipIsDragging) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.36f),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .pointerInput(pipLeftX, pipRightX, pipTopY, pipBottomY) {
                        detectDragGestures(
                            onDragStart = {
                                pipIsDragging = true
                                pipDragOffset = snapTarget
                            },
                            onDragEnd = {
                                pipIsDragging = false
                                val midX = (pipLeftX + pipRightX) * 0.5f
                                val midY = (pipTopY + pipBottomY) * 0.5f
                                pipTargetCorner = when {
                                    pipDragOffset.x < midX && pipDragOffset.y < midY -> 0
                                    pipDragOffset.x >= midX && pipDragOffset.y < midY -> 1
                                    pipDragOffset.x < midX && pipDragOffset.y >= midY -> 2
                                    else -> 3
                                }
                            },
                            onDragCancel = { pipIsDragging = false },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                pipDragOffset = Offset(
                                    x = (pipDragOffset.x + dragAmount.x).coerceIn(pipLeftX, pipRightX),
                                    y = (pipDragOffset.y + dragAmount.y).coerceIn(pipTopY, pipBottomY)
                                )
                            }
                        )
                    }
                    .clickable(enabled = cameraOn && hasCameraPermission) { rtcEngine.switchCamera() }
                    .testTag("call_local_pip_preview")
            ) {
                if (localVideoTrack != null && cameraOn && hasCameraPermission) {
                    WebRtcVideoRenderer(
                        videoTrack = localVideoTrack,
                        eglBaseContext = rtcEngine.eglBase.eglBaseContext,
                        mirror = rtcState.isFrontCamera,
                        zOrderMediaOverlay = true,
                        rendererKey = "local_pip_${call.id}",
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle camera-switch badge in bottom-right corner
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.54f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cameraswitch,
                            contentDescription = "Switch camera",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    // Clean camera-off card instead of hiding PiP abruptly
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF1A2230), Color(0xFF0E131B))
                                )
                            )
                            .padding(8.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VideocamOff,
                                contentDescription = "Camera off",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Camera off",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 4. Clean, modern, zero-overlap Call Chrome (responsive Column for voice/preview, fading overlay for live remote video)
        val canMinimizeCall = !isPeerBusy && !isIncomingRinging
        val routePrefix = if (isLiveConnected) {
            if (speakerOn) "Speaker • " else "Earpiece • "
        } else ""
        val transportSuffix = when {
            isLiveConnected && rtcState.transportMode.isNotBlank() -> " • ${rtcState.transportMode}"
            isLiveConnected && rtcState.usingCloudflareRealtime -> " • HD"
            else -> ""
        }
        val eyebrowText = when {
            isPeerBusy -> "LINE BUSY"
            isIncomingRinging -> if (isVideo) "INCOMING VIDEO" else "INCOMING CALL"
            call.status == "ringing" && isOutgoing -> if (isVideo) "VIDEO CALLING" else "CALLING"
            isLiveConnected -> if (isVideo) "VIDEO CALL" else "VOICE CALL"
            else -> "CONNECTING"
        }
        val e2eeLabel = if (callVerification.isVerifiedReady) {
            callVerification.emojiStrip
        } else {
            "End-to-end encrypted"
        }
        val statusDotColor = when {
            isPeerBusy -> Color(0xFFEF4444)
            isLiveConnected -> Color(0xFF22C55E)
            else -> Color(0xFF60A5FA)
        }
        val shouldPulseAvatar = !isPeerBusy && (isIncomingRinging || (call.status == "ringing" && isOutgoing))

        if (showRemoteFullScreen) {
            // Live Remote Video Call Overlay (fading top bar + bottom frosted dock)
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(
                        top = 12.dp,
                        start = 12.dp,
                        end = if (showLocalPiP) 138.dp else 16.dp
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canMinimizeCall) {
                        CallTopIconCircleButton(
                            icon = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Minimize call",
                            onClick = onMinimize,
                            testTag = "call_minimize_button"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = peerDisplayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                            CallStatusPillText(
                                isLiveConnected = isLiveConnected,
                                elapsedSecFlow = elapsedSecFlow,
                                staticStatusLabel = staticStatusLabel,
                                routePrefix = routePrefix,
                                transportSuffix = transportSuffix
                            )
                            val qualityLabel = when (rtcState.iceState) {
                                "CONNECTED", "COMPLETED" -> if (rtcState.usingCloudflareRealtime) "HD" else "GOOD"
                                "DISCONNECTED", "FAILED" -> "RECONNECTING"
                                else -> ""
                            }
                            if (qualityLabel.isNotBlank()) {
                                val isHealthy = qualityLabel == "HD" || qualityLabel == "GOOD"
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (isHealthy) Color(0x3822C55E) else Color(0x4DF59E0B)
                                        )
                                        .border(
                                            0.5.dp,
                                            if (isHealthy) Color(0x8822C55E) else Color(0x99FBBF24),
                                            RoundedCornerShape(50)
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = qualityLabel,
                                        color = if (isHealthy) Color(0xFF86EFAC) else Color(0xFFFDE68A),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.4.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 3 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 3 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .safeNavigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CallE2eePill(
                        label = e2eeLabel,
                        verified = callVerification.isVerifiedReady,
                        onClick = { showEncryptionDialog = true }
                    )
                    ModernCallControlDock(
                        isVideo = true,
                        isRingingOutgoing = false,
                        micMuted = micMuted,
                        speakerOn = speakerOn,
                        cameraOn = cameraOn,
                        onToggleMute = {
                            val next = !micMuted
                            micMuted = next
                            rtcEngine?.setMicMuted(next)
                            CallAudioController.setMicrophoneMute(context, next)
                        },
                        onToggleSpeaker = { speakerOn = !speakerOn },
                        onToggleCamera = {
                            if (!hasCameraPermission) {
                                requestMissingCallPermissions()
                            } else {
                                cameraOn = !cameraOn
                                rtcEngine?.setCameraEnabled(cameraOn)
                            }
                        },
                        onFlipCamera = {
                            if (hasCameraPermission && cameraOn) {
                                rtcEngine?.switchCamera()
                            }
                        },
                        onEnd = {
                            rtcEngine?.release()
                            CallAudioController.resetAudioRouting(context)
                            onEnd(elapsedSecFlow.value)
                        }
                    )
                }
            }
        } else {
            // Non-overlapping responsive Column for ALL voice calls, busy state, and pre-connect video previews
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .safeNavigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Bar: Minimize button + centered clean E2EE lock pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.CenterStart) {
                        if (canMinimizeCall) {
                            CallTopIconCircleButton(
                                icon = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Minimize call",
                                onClick = onMinimize,
                                testTag = "call_minimize_button"
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CallE2eePill(
                            label = e2eeLabel,
                            verified = callVerification.isVerifiedReady,
                            onClick = { showEncryptionDialog = true }
                        )
                    }
                    Spacer(modifier = Modifier.size(48.dp))
                }

                // Flexible Center Identity Region (mathematically guaranteed never to collide with top or bottom controls)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = if (showLocalFullScreenPreview) Alignment.TopCenter else Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (showLocalFullScreenPreview) 20.dp else 0.dp, bottom = 12.dp)
                    ) {
                        if (!showLocalFullScreenPreview) {
                            ModernCallAvatar(
                                displayName = peerDisplayName,
                                avatarBase64 = peerAvatarBase64,
                                pulsing = shouldPulseAvatar,
                                size = 112.dp
                            )
                            Spacer(Modifier.height(22.dp))
                        }

                        Text(
                            text = eyebrowText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.6.sp,
                            color = if (isPeerBusy) Color(0xFFFCA5A5) else Color.White.copy(alpha = 0.68f),
                            maxLines = 1
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = peerDisplayName,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        val handle = call.peerUsername(myUid).trim()
                        if (handle.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "@$handle",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.68f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!isIncomingVoiceCall) {
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                color = if (isPeerBusy) Color(0x40EF4444) else Color.Black.copy(alpha = 0.30f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .border(
                                        width = 0.8.dp,
                                        color = if (isPeerBusy) Color(0x80F87171) else Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(50)
                                    )
                                    .testTag(if (isPeerBusy) "call_peer_busy_pill" else "call_status_pill")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(statusDotColor)
                                    )
                                    if (isPeerBusy) {
                                        Text(
                                            text = "$busyPeerLabel busy on another call",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2
                                        )
                                    } else {
                                        CallStatusPillText(
                                            isLiveConnected = isLiveConnected,
                                            elapsedSecFlow = elapsedSecFlow,
                                            staticStatusLabel = staticStatusLabel,
                                            routePrefix = routePrefix,
                                            transportSuffix = transportSuffix
                                        )
                                    }
                                }
                            }
                        }

                        if (!isPeerBusy && !hasAudioPermission && permissionsChecked) {
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = { requestMissingCallPermissions() },
                                modifier = Modifier.testTag("call_allow_mic_button")
                            ) {
                                Text("Allow Microphone")
                            }
                        } else if (!isPeerBusy && isVideo && !hasCameraPermission && permissionsChecked) {
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = { requestMissingCallPermissions() },
                                modifier = Modifier.testTag("call_allow_camera_button")
                            ) {
                                Text("Allow Camera")
                            }
                        }
                        if (!isPeerBusy && isVideo && rtcState.cameraError != null && hasCameraPermission) {
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                onClick = { rtcEngine?.retryCamera() },
                                modifier = Modifier.testTag("call_retry_camera_button")
                            ) {
                                Text(
                                    text = rtcState.cameraError ?: "Retry Camera",
                                    color = Color(0xFFFDE047),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        if (!isPeerBusy && rtcState.errorMessage != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = rtcState.errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFCA5A5),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Bottom Controls Slot (fixed inside Column so overlap is impossible)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp, top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isIncomingVoiceCall -> {
                            IncomingVoiceSwipeGlassDock(
                                onSwipeAmbientBiasChanged = { bias -> incomingSwipeBias = bias },
                                onCommitTransitionStarted = {
                                    CallAudioController.stopAllTones()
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
                        isPeerBusy -> {
                            Surface(
                                color = Color(0xCC161A22),
                                shape = RoundedCornerShape(34.dp),
                                modifier = Modifier
                                    .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(34.dp))
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 40.dp, vertical = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    FlatCallActionButton(
                                        icon = Icons.Filled.CallEnd,
                                        label = "Close",
                                        containerColor = Color(0xFFEF4444),
                                        contentColor = Color.White,
                                        circleSize = 60.dp,
                                        onClick = {
                                            CallAudioController.resetAudioRouting(context)
                                            onDismissBusy()
                                        },
                                        testTag = "call_busy_close_button"
                                    )
                                }
                            }
                        }
                        isIncomingRinging -> {
                            Surface(
                                color = Color(0xCC161A22),
                                shape = RoundedCornerShape(34.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(34.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 36.dp, vertical = 20.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FlatCallActionButton(
                                        icon = Icons.Filled.CallEnd,
                                        label = "Decline",
                                        containerColor = Color(0xFFEF4444),
                                        contentColor = Color.White,
                                        circleSize = 62.dp,
                                        onClick = {
                                            CallAudioController.stopAllTones()
                                            onReject()
                                        },
                                        testTag = "call_reject_button"
                                    )
                                    FlatCallActionButton(
                                        icon = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                                        label = "Accept",
                                        containerColor = Color(0xFF22C55E),
                                        contentColor = Color.White,
                                        circleSize = 62.dp,
                                        onClick = {
                                            CallAudioController.stopAllTones()
                                            requestMissingCallPermissions()
                                            calleeAccepted = true
                                        },
                                        testTag = "call_accept_button"
                                    )
                                }
                            }
                        }
                        else -> {
                            ModernCallControlDock(
                                isVideo = isVideo,
                                isRingingOutgoing = call.status == "ringing" && isOutgoing,
                                micMuted = micMuted,
                                speakerOn = speakerOn,
                                cameraOn = cameraOn,
                                onToggleMute = {
                                    val next = !micMuted
                                    micMuted = next
                                    rtcEngine?.setMicMuted(next)
                                    CallAudioController.setMicrophoneMute(context, next)
                                },
                                onToggleSpeaker = { speakerOn = !speakerOn },
                                onToggleCamera = {
                                    if (!hasCameraPermission) {
                                        requestMissingCallPermissions()
                                    } else {
                                        cameraOn = !cameraOn
                                        rtcEngine?.setCameraEnabled(cameraOn)
                                    }
                                },
                                onFlipCamera = {
                                    if (hasCameraPermission && cameraOn) {
                                        rtcEngine?.switchCamera()
                                    }
                                },
                                onEnd = {
                                    rtcEngine?.release()
                                    CallAudioController.resetAudioRouting(context)
                                    onEnd(elapsedSecFlow.value)
                                }
                            )
                        }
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
        fontWeight = FontWeight.Medium,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun CallTopIconCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun CallE2eePill(
    label: String,
    verified: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = Color.Black.copy(alpha = 0.28f),
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(
                width = 0.8.dp,
                color = Color.White.copy(alpha = if (verified) 0.30f else 0.14f),
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .testTag("call_e2ee_badge")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "End-to-end encrypted",
                tint = Color(0xFF4ADE80),
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ModernCallAvatar(
    displayName: String,
    avatarBase64: String?,
    pulsing: Boolean,
    size: Dp
) {
    val pulseScale: Float
    val pulseAlpha: Float
    if (pulsing) {
        val transition = rememberInfiniteTransition(label = "call_avatar_pulse")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "call_avatar_pulse_progress"
        )
        pulseScale = 1f + (progress * 0.42f)
        pulseAlpha = (1f - progress) * 0.28f
    } else {
        pulseScale = 1f
        pulseAlpha = 0f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size * 1.44f)
    ) {
        if (pulsing) {
            Box(
                modifier = Modifier
                    .size(size)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = pulseAlpha))
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size + 8.dp)
                .clip(CircleShape)
                .border(1.5.dp, Color.White.copy(alpha = 0.26f), CircleShape)
        ) {
            UserAvatar(
                name = displayName,
                avatarBase64 = avatarBase64,
                size = size
            )
        }
    }
}

@Composable
private fun ModernCallControlDock(
    isVideo: Boolean,
    isRingingOutgoing: Boolean,
    micMuted: Boolean,
    speakerOn: Boolean,
    cameraOn: Boolean,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onEnd: () -> Unit
) {
    Surface(
        color = Color(0xCC161A22),
        shape = RoundedCornerShape(34.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(34.dp))
    ) {
        if (!isVideo) {
            // Sleek single-row voice call dock: Mute • Speaker/Earpiece • End/Cancel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top
            ) {
                FlatCallActionButton(
                    icon = if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = if (micMuted) "Unmute" else "Mute",
                    containerColor = if (micMuted) Color.White else Color.White.copy(alpha = 0.14f),
                    contentColor = if (micMuted) Color(0xFF11141B) else Color.White,
                    circleSize = 58.dp,
                    onClick = onToggleMute,
                    testTag = "call_mute_button"
                )
                FlatCallActionButton(
                    icon = if (speakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.Hearing,
                    label = if (speakerOn) "Speaker" else "Earpiece",
                    containerColor = if (speakerOn) Color(0xFF22C55E) else Color.White.copy(alpha = 0.14f),
                    contentColor = Color.White,
                    circleSize = 58.dp,
                    onClick = onToggleSpeaker,
                    testTag = "call_speaker_button"
                )
                FlatCallActionButton(
                    icon = Icons.Filled.CallEnd,
                    label = if (isRingingOutgoing) "Cancel" else "End",
                    containerColor = Color(0xFFEF4444),
                    contentColor = Color.White,
                    circleSize = 58.dp,
                    onClick = onEnd,
                    testTag = "call_end_button"
                )
            }
        } else {
            // Balanced video call dock: 4 controls row + crisp End button row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Top
                ) {
                    FlatCallActionButton(
                        icon = if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        label = if (micMuted) "Unmute" else "Mute",
                        containerColor = if (micMuted) Color.White else Color.White.copy(alpha = 0.14f),
                        contentColor = if (micMuted) Color(0xFF11141B) else Color.White,
                        circleSize = 52.dp,
                        onClick = onToggleMute,
                        testTag = "call_mute_button"
                    )
                    FlatCallActionButton(
                        icon = if (cameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                        label = if (cameraOn) "Video" else "Cam off",
                        containerColor = if (!cameraOn) Color.White else Color.White.copy(alpha = 0.14f),
                        contentColor = if (!cameraOn) Color(0xFF11141B) else Color.White,
                        circleSize = 52.dp,
                        onClick = onToggleCamera,
                        testTag = "call_camera_toggle_button"
                    )
                    FlatCallActionButton(
                        icon = Icons.Filled.Cameraswitch,
                        label = "Flip",
                        containerColor = Color.White.copy(alpha = 0.14f),
                        contentColor = Color.White,
                        circleSize = 52.dp,
                        onClick = onFlipCamera,
                        testTag = "call_flip_camera_button"
                    )
                    FlatCallActionButton(
                        icon = if (speakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.Hearing,
                        label = if (speakerOn) "Speaker" else "Earpiece",
                        containerColor = if (speakerOn) Color(0xFF22C55E) else Color.White.copy(alpha = 0.14f),
                        contentColor = Color.White,
                        circleSize = 52.dp,
                        onClick = onToggleSpeaker,
                        testTag = "call_speaker_button"
                    )
                }
                FlatCallActionButton(
                    icon = Icons.Filled.CallEnd,
                    label = if (isRingingOutgoing) "Cancel" else "End Call",
                    containerColor = Color(0xFFEF4444),
                    contentColor = Color.White,
                    circleSize = 58.dp,
                    onClick = onEnd,
                    testTag = "call_end_button"
                )
            }
        }
    }
}

@Composable
private fun FlatCallActionButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    circleSize: Dp,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .background(containerColor)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(25.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.90f),
            maxLines = 1
        )
    }
}

