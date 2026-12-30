package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatFilter
import com.example.data.model.ChatPref
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.media.MediaUtils
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import com.example.ui.components.ChristmasHeaderContainer
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PresenceStatusPill
import com.example.ui.components.ProfilePhotoPopupDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.safeNavAndImePadding
import com.example.ui.components.safeNavigationBarsPadding
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.components.WipeSwipeChatRow
import com.example.ui.components.formatTimeOnly
import com.example.ui.components.formatTimestampShort
import com.example.ui.components.stripRichFormatting
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.StoryAuthorGroup
import com.example.media.StoryMediaPreloader
import com.example.ui.components.MorphingTelegramStoryHeader
import com.example.ui.components.StoryEditorOverlay
import com.example.ui.components.StoryViewerOverlay
import com.example.ui.theme.ChatSwipeAction
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalUChatColors
import com.example.ui.theme.SeasonalUiManager
import com.example.ui.theme.UChatUiPreferences
import com.example.viewmodel.UChatViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatsTabScreen(
    viewModel: UChatViewModel,
    onOpenConversation: (String) -> Unit
) {
    val myUid = viewModel.currentUserId
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val chatPrefs by viewModel.chatPrefsState.collectAsStateWithLifecycle()
    val profilesState by viewModel.discoverableProfilesState.collectAsStateWithLifecycle()
    val contacts by viewModel.contactsState.collectAsStateWithLifecycle()
    val presenceByUid by viewModel.presenceByUidState.collectAsStateWithLifecycle()
    val presenceNowMs by viewModel.presenceClockMs.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val filter by viewModel.chatFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.chatSearchQuery.collectAsStateWithLifecycle()

    val blockedIds = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }
    val allProfiles = (profilesState as? UiState.Success)?.data ?: emptyList()
    val profileByUid = remember(allProfiles, presenceByUid) {
        buildMap {
            allProfiles.forEach { put(it.userId, it) }
            putAll(presenceByUid)
        }
    }

    val swipeLeftToRightAction by UChatUiPreferences.chatSwipeAction.collectAsStateWithLifecycle()
    val swipeRightToLeftAction by UChatUiPreferences.chatSwipeRightToLeftAction.collectAsStateWithLifecycle()
    val christmasHeaderEnabled by SeasonalUiManager.christmasHeaderEnabled.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    var showNewChatSheet by remember { mutableStateOf(false) }
    var showNewGroupSheet by remember { mutableStateOf(false) }
    var contextConversation by remember { mutableStateOf<Conversation?>(null) }
    var previewUser by remember { mutableStateOf<UserProfile?>(null) }
    var photoPopupConversation by remember { mutableStateOf<Conversation?>(null) }
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val myProfile = (myProfileState as? UiState.Success)?.data
    val stories by viewModel.storiesState.collectAsStateWithLifecycle()
    val seenStoryIds by viewModel.seenStoryIdsState.collectAsStateWithLifecycle()
    val isStoryUploading by viewModel.isStoryUploading.collectAsStateWithLifecycle()
    val storyUploadProgress by viewModel.storyUploadProgress.collectAsStateWithLifecycle()
    val canUploadStory = myProfile?.hasPrivilegedMessagingPerks() == true

    LaunchedEffect(Unit) {
        viewModel.startObservingStoriesIfNeeded()
    }

    val storyGroups = remember(stories, seenStoryIds) {
        val nowMs = System.currentTimeMillis()
        stories
            .filterNot { it.isExpired(nowMs) }
            .groupBy { it.authorId }
            .map { (authorId, authorStories) ->
                val sorted = authorStories.sortedBy { it.createdAtMs }
                val hasUnseen = sorted.any { it.id !in seenStoryIds }
                StoryAuthorGroup(
                    authorId = authorId,
                    stories = sorted,
                    hasUnseen = hasUnseen,
                    latestTimestampMs = sorted.maxOfOrNull { it.createdAtMs } ?: 0L
                )
            }
            .sortedWith(
                compareByDescending<StoryAuthorGroup> { it.hasUnseen }
                    .thenByDescending { it.latestTimestampMs }
            )
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pullProgress = remember { mutableFloatStateOf(0f) }
    val expandAnim = remember { Animatable(0f) }
    var activeStoryViewerAuthorId by remember { mutableStateOf<String?>(null) }
    var pendingStoryMedia by remember { mutableStateOf<Pair<android.net.Uri, Boolean>?>(null) }

    // Proactively preload active story photos & videos for smooth instant playback
    LaunchedEffect(stories) {
        if (stories.isNotEmpty()) {
            StoryMediaPreloader.preloadStories(context, stories)
        }
    }

    LaunchedEffect(storyGroups.isEmpty()) {
        if (storyGroups.isEmpty() && pullProgress.floatValue > 0f) {
            expandAnim.snapTo(pullProgress.floatValue)
            expandAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) {
                pullProgress.floatValue = value
            }
        }
    }

    val storyMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isVideo = mime.startsWith("video/", ignoreCase = true)
            pendingStoryMedia = uri to isVideo
        }
    }

    val hasStoryGroups = storyGroups.isNotEmpty()
    val pullRangePx = with(androidx.compose.ui.platform.LocalDensity.current) { 104.dp.toPx() }.coerceAtLeast(1f)
    val storyPullConnection = remember(hasStoryGroups, pullRangePx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val cur = pullProgress.floatValue
                if (!hasStoryGroups || available.y >= 0f || cur <= 0f) {
                    return Offset.Zero
                }
                val currentPx = cur * pullRangePx
                val nextPx = (currentPx + available.y).coerceIn(0f, pullRangePx)
                val consumedY = nextPx - currentPx
                pullProgress.floatValue = nextPx / pullRangePx
                return Offset(0f, consumedY)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val cur = pullProgress.floatValue
                if (!hasStoryGroups || source != NestedScrollSource.UserInput || available.y <= 0f) {
                    return Offset.Zero
                }
                if (cur >= 1f) return Offset.Zero
                val currentPx = cur * pullRangePx
                val nextPx = (currentPx + available.y * 0.90f).coerceIn(0f, pullRangePx)
                val consumedY = nextPx - currentPx
                pullProgress.floatValue = nextPx / pullRangePx
                return Offset(0f, consumedY)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!hasStoryGroups) return Velocity.Zero
                val cur = pullProgress.floatValue
                val target = when {
                    available.y > 420f -> 1f
                    available.y < -420f -> 0f
                    cur >= 0.34f -> 1f
                    else -> 0f
                }
                if (cur != target) {
                    expandAnim.snapTo(cur)
                    expandAnim.animateTo(
                        targetValue = target,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) {
                        pullProgress.floatValue = value
                    }
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(storyPullConnection)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Exact Telegram-style morphing header (lambda provider prevents chat list recomposition!)
            MorphingTelegramStoryHeader(
                expandProgressProvider = { pullProgress.floatValue },
                statusBarTop = statusBarTop,
                groups = storyGroups,
                seenStoryIds = seenStoryIds,
                profileByUid = profileByUid,
                onOpenStoryGroup = { grp -> activeStoryViewerAuthorId = grp.authorId },
                trailingActions = {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = { viewModel.openSelfChat() },
                            modifier = Modifier.testTag("header_saved_messages_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = "Saved Messages (Message yourself)",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showNewGroupSheet = true },
                            modifier = Modifier.testTag("header_new_group_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GroupAdd,
                                contentDescription = "New group chat",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        IconButton(
                            onClick = { showNewChatSheet = true },
                            modifier = Modifier.testTag("header_find_users_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PersonAdd,
                                contentDescription = "Find UChat users",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::setChatSearchQuery,
                placeholder = { Text(strings.searchChats, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { viewModel.setChatSearchQuery("") }) {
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
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("chats_search_input")
            )

            // Filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val archivedCount = chatPrefs.values.count { it.archived && !it.hidden }
                val chips = listOf(
                    ChatFilter.ALL to strings.filterAll,
                    ChatFilter.UNREAD to strings.filterUnread,
                    ChatFilter.GROUPS to strings.filterGroups,
                    ChatFilter.ARCHIVED to if (archivedCount > 0) "${strings.filterArchived} ($archivedCount)" else strings.filterArchived
                )
                items(chips) { (chipFilter, label) ->
                    val selected = filter == chipFilter
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setChatFilter(chipFilter) },
                        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("chat_filter_${chipFilter.name.lowercase()}")
                    )
                }
            }

            // Main content
            when (val state = conversationsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is UiState.Error -> {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = "Unable to sync chats",
                        body = state.message
                    )
                }
                is UiState.Success -> {
                    val q = searchQuery.trim().lowercase()
                    val visibleConversations = remember(state.data, chatPrefs, filter, q, blockedIds, profileByUid) {
                        state.data
                            .filter { conv ->
                                val pref = chatPrefs[conv.id]
                                if (pref?.hidden == true) return@filter false
                                val peer = conv.peerUid(myUid)
                                if (peer != null && peer in blockedIds) return@filter false
                                val archived = pref?.archived == true
                                when (filter) {
                                    ChatFilter.ARCHIVED -> archived
                                    ChatFilter.GROUPS -> !archived && conv.kind == "group"
                                    ChatFilter.UNREAD -> !archived && (pref?.unreadCount ?: 0L) > 0L
                                    ChatFilter.ALL -> !archived
                                }
                            }
                            .filter { conv ->
                                if (q.isBlank()) true
                                else conv.displayTitle(myUid, profileByUid).lowercase().contains(q) ||
                                    conv.peerUsername(myUid, profileByUid).lowercase().contains(q) ||
                                    stripRichFormatting(conv.lastMessageText).lowercase().contains(q)
                            }
                            .sortedWith(
                                compareByDescending<Conversation> { chatPrefs[it.id]?.pinned == true }
                                    .thenByDescending { it.lastMessageAt?.seconds ?: 0L }
                            )
                    }

                    val matchingNewUsers = remember(allProfiles, q, blockedIds) {
                        if (q.isBlank()) emptyList()
                        else allProfiles.filter { p ->
                            p.userId != myUid &&
                                p.userId !in blockedIds &&
                                !p.isServiceNotificationAccount() &&
                                (p.usernameLower.contains(q.removePrefix("@")) ||
                                    p.displayNameLower.contains(q))
                        }.take(8)
                    }

                    if (visibleConversations.isEmpty() && matchingNewUsers.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.Chat,
                            title = if (filter == ChatFilter.ARCHIVED) "No archived chats" else "No conversations yet",
                            body = if (filter == ChatFilter.ARCHIVED) {
                                "Long-press any chat to archive it out of your main inbox."
                            } else {
                                "Search for friends by @username or tap the button below to start messaging."
                            },
                            action = {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { showNewChatSheet = true },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.testTag("empty_start_chat_button")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Start a chat")
                                    }
                                    if (filter != ChatFilter.ARCHIVED) {
                                        OutlinedButton(
                                            onClick = { viewModel.openSelfChat() },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.testTag("empty_saved_messages_button")
                                        ) {
                                            Icon(Icons.Filled.Bookmark, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Message yourself (Saved Messages)")
                                        }
                                    }
                                }
                            }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp)
                        ) {
                            items(visibleConversations, key = { it.id }) { conv ->
                                val pref = chatPrefs[conv.id]
                                val peerProfile = conv.peerUid(myUid)?.let { profileByUid[it] }
                                fun swipeLabelFor(act: ChatSwipeAction): String = when (act) {
                                    ChatSwipeAction.NONE -> strings.swipeNoAction
                                    ChatSwipeAction.MUTE -> if (pref?.muted == true) "Unmute" else strings.swipeMute
                                    ChatSwipeAction.PIN -> if (pref?.pinned == true) "Unpin" else strings.swipePin
                                    ChatSwipeAction.ARCHIVE -> if (pref?.archived == true) "Unarchive" else strings.swipeArchive
                                    ChatSwipeAction.DELETE -> strings.swipeDelete
                                }
                                fun swipeIconFor(act: ChatSwipeAction) = when (act) {
                                    ChatSwipeAction.MUTE -> if (pref?.muted == true) Icons.Filled.NotificationsActive else Icons.AutoMirrored.Filled.VolumeOff
                                    ChatSwipeAction.ARCHIVE -> if (pref?.archived == true) Icons.Filled.Unarchive else Icons.Filled.Archive
                                    else -> null
                                }
                                fun executeSwipeAction(act: ChatSwipeAction) {
                                    when (act) {
                                        ChatSwipeAction.NONE -> Unit
                                        ChatSwipeAction.MUTE -> viewModel.toggleMute(conv.id, pref?.muted == true)
                                        ChatSwipeAction.DELETE -> viewModel.hideConversation(conv.id)
                                        ChatSwipeAction.ARCHIVE -> viewModel.toggleArchive(conv.id, pref?.archived == true)
                                        ChatSwipeAction.PIN -> viewModel.togglePin(conv.id, pref?.pinned == true)
                                    }
                                }
                                val ltrRemovesRow = swipeLeftToRightAction == ChatSwipeAction.DELETE ||
                                    swipeLeftToRightAction == ChatSwipeAction.ARCHIVE
                                val rtlRemovesRow = swipeRightToLeftAction == ChatSwipeAction.DELETE ||
                                    swipeRightToLeftAction == ChatSwipeAction.ARCHIVE
                                Column(modifier = Modifier.animateItem()) {
                                    WipeSwipeChatRow(
                                        leftToRightAction = swipeLeftToRightAction,
                                        rightToLeftAction = swipeRightToLeftAction,
                                        strings = strings,
                                        leftToRightRemovesRow = ltrRemovesRow,
                                        rightToLeftRemovesRow = rtlRemovesRow,
                                        stateResetKey = Triple(conv.id, pref?.pinned == true, pref?.muted == true),
                                        leftToRightOverrideLabel = swipeLabelFor(swipeLeftToRightAction),
                                        leftToRightOverrideIcon = swipeIconFor(swipeLeftToRightAction),
                                        rightToLeftOverrideLabel = swipeLabelFor(swipeRightToLeftAction),
                                        rightToLeftOverrideIcon = swipeIconFor(swipeRightToLeftAction),
                                        onTriggerLeftToRight = { executeSwipeAction(swipeLeftToRightAction) },
                                        onTriggerRightToLeft = { executeSwipeAction(swipeRightToLeftAction) }
                                    ) {
                                        ConversationRow(
                                            conversation = conv,
                                            myUid = myUid,
                                            pref = pref,
                                            peerProfile = peerProfile,
                                            profileByUid = profileByUid,
                                            presenceNowMs = presenceNowMs,
                                            onClick = { onOpenConversation(conv.id) },
                                            onLongClick = { contextConversation = conv },
                                            onAvatarClick = {
                                                if (conv.kind == "direct") {
                                                    photoPopupConversation = conv
                                                } else {
                                                    onOpenConversation(conv.id)
                                                }
                                            }
                                        )
                                    }
                                    HorizontalDivider(
                                        color = LocalUChatColors.current.divider.copy(alpha = 0.55f),
                                        modifier = Modifier.padding(start = 82.dp, end = 16.dp)
                                    )
                                }
                            }

                            if (matchingNewUsers.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Global UChat Users",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                    )
                                }
                                items(matchingNewUsers, key = { "u_${it.userId}" }) { profile ->
                                    UserDirectoryRow(
                                        profile = profile,
                                        presenceNowMs = presenceNowMs,
                                        onClick = { previewUser = profile }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom-Right Floating Action Buttons (Admin/Affiliate Story Camera + Compose)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(20.dp)
        ) {
            if (canUploadStory) {
                SmallFloatingActionButton(
                    onClick = {
                        storyMediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), CircleShape)
                        .testTag("fab_add_story")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = "Add story (photo or video)"
                    )
                }
            }

            FloatingActionButton(
                onClick = { showNewChatSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("fab_new_chat")
            ) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Start new conversation")
            }
        }
    }

    // Full-screen Story Preview & Editor (Admin & Affiliates only)
    pendingStoryMedia?.let { (mediaUri, isVideo) ->
        Dialog(
            onDismissRequest = { if (!isStoryUploading) pendingStoryMedia = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            StoryEditorOverlay(
                mediaUri = mediaUri,
                isVideo = isVideo,
                isUploading = isStoryUploading,
                uploadProgress = storyUploadProgress,
                onDismiss = { if (!isStoryUploading) pendingStoryMedia = null },
                onPublish = { caption, overlays ->
                    viewModel.publishStory(
                        mediaUri = mediaUri,
                        isVideo = isVideo,
                        caption = caption,
                        overlays = overlays,
                        onSuccess = { pendingStoryMedia = null }
                    )
                }
            )
        }
    }

    // Full-screen Story Viewer (All users)
    activeStoryViewerAuthorId?.let { startAuthorId ->
        Dialog(
            onDismissRequest = { activeStoryViewerAuthorId = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            StoryViewerOverlay(
                groups = storyGroups,
                initialAuthorId = startAuthorId,
                profileByUid = profileByUid,
                currentUserId = myUid,
                isCurrentUserAdmin = myProfile?.isAdminAccount() == true,
                onMarkSeen = { id -> viewModel.markStorySeen(id) },
                onDeleteStory = { item -> viewModel.deleteStory(item) },
                onDismiss = { activeStoryViewerAuthorId = null }
            )
        }
    }

    // Long-press conversation actions sheet
    contextConversation?.let { conv ->
        val pref = chatPrefs[conv.id]
        val pinned = pref?.pinned == true
        val archived = pref?.archived == true
        val muted = pref?.muted == true
        ModalBottomSheet(
            onDismissRequest = { contextConversation = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeNavigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = conv.displayTitle(myUid, profileByUid),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                SheetActionRow(
                    icon = Icons.Filled.PushPin,
                    label = if (pinned) "Unpin chat" else "Pin chat",
                    onClick = {
                        viewModel.togglePin(conv.id, pinned)
                        contextConversation = null
                    }
                )
                SheetActionRow(
                    icon = if (archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                    label = if (archived) "Unarchive chat" else "Archive chat",
                    onClick = {
                        viewModel.toggleArchive(conv.id, archived)
                        contextConversation = null
                    }
                )
                SheetActionRow(
                    icon = if (muted) Icons.Filled.NotificationsActive else Icons.AutoMirrored.Filled.VolumeOff,
                    label = if (muted) "Unmute notifications" else "Mute notifications",
                    onClick = {
                        viewModel.toggleMute(conv.id, muted)
                        contextConversation = null
                    }
                )
                SheetActionRow(
                    icon = Icons.Filled.DeleteOutline,
                    label = "Delete chat from my list",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = {
                        viewModel.hideConversation(conv.id)
                        contextConversation = null
                    }
                )
            }
        }
    }

    // New Chat & Contacts Directory Sheet (with real-time Online/Offline presence)
    if (showNewChatSheet) {
        UserDirectoryBottomSheet(
            myUid = myUid,
            contacts = contacts.filter { it.contactUid !in blockedIds },
            profiles = allProfiles.filter { it.userId !in blockedIds && !it.isServiceNotificationAccount() },
            presenceByUid = profileByUid,
            presenceNowMs = presenceNowMs,
            onDismiss = { showNewChatSheet = false },
            onOpenSelfChat = {
                showNewChatSheet = false
                viewModel.openSelfChat()
            },
            onCreateGroup = {
                showNewChatSheet = false
                showNewGroupSheet = true
            },
            onSelectUser = { selected ->
                showNewChatSheet = false
                if (selected.userId == myUid) {
                    viewModel.openSelfChat()
                } else {
                    previewUser = selected
                }
            }
        )
    }

    // User Profile Preview Sheet (Message / Voice Call / Add Contact / Block / Report)
    previewUser?.let { target ->
        val liveTarget = profileByUid[target.userId] ?: target
        UserProfilePreviewSheet(
            profile = liveTarget,
            isSelf = liveTarget.userId == myUid,
            presenceNowMs = presenceNowMs,
            onDismiss = { previewUser = null },
            onStartChat = {
                previewUser = null
                viewModel.startDirectChat(liveTarget)
            },
            onAudioCall = {
                previewUser = null
                viewModel.initiateCall(liveTarget, "audio")
            },
            onVideoCall = {
                previewUser = null
                viewModel.initiateCall(liveTarget, "video")
            },
            onAddContact = {
                viewModel.addContact(liveTarget)
                previewUser = null
            },
            onBlock = {
                viewModel.blockUser(liveTarget)
                previewUser = null
            },
            onReport = {
                viewModel.submitReport("user_report", "Reported user @${liveTarget.username}", liveTarget.userId)
                previewUser = null
            }
        )
    }

    // Create Group Sheet
    if (showNewGroupSheet) {
        CreateGroupBottomSheet(
            candidates = allProfiles.filter {
                it.userId != myUid &&
                    it.userId !in blockedIds &&
                    !it.isServiceNotificationAccount() &&
                    !it.blocksRepliesFromOthers()
            },
            onDismiss = { showNewGroupSheet = false },
            onCreate = { title, desc, avatar, selectedMembers ->
                viewModel.createGroup(title, desc, avatar, selectedMembers) {
                    showNewGroupSheet = false
                }
            }
        )
    }

    // WhatsApp-style Profile Photo Popup on clicking a chat avatar
    photoPopupConversation?.let { conv ->
        val isSelfChat = conv.isSelfChat(myUid)
        val peerUid = conv.peerUid(myUid)
        val popupProfile = if (isSelfChat) {
            myProfile ?: UserProfile(
                id = myUid,
                userId = myUid,
                displayName = "Me (You)",
                username = ""
            )
        } else {
            peerUid?.let { profileByUid[it] } ?: UserProfile(
                id = peerUid.orEmpty(),
                userId = peerUid.orEmpty(),
                username = conv.peerUsername(myUid, profileByUid).removePrefix("@"),
                displayName = conv.displayTitle(myUid, profileByUid)
            )
        }
        val popupTitle = if (isSelfChat) "Me (You)" else conv.displayTitle(myUid, profileByUid)
        ProfilePhotoPopupDialog(
            profile = popupProfile,
            displayTitle = popupTitle,
            isSelf = isSelfChat,
            presenceNowMs = presenceNowMs,
            onDismiss = { photoPopupConversation = null },
            onOpenChat = {
                photoPopupConversation = null
                onOpenConversation(conv.id)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: Conversation,
    myUid: String,
    pref: ChatPref?,
    peerProfile: UserProfile?,
    profileByUid: Map<String, UserProfile>,
    presenceNowMs: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAvatarClick: () -> Unit
) {
    val isSelfChat = conversation.isSelfChat(myUid)
    val isServiceChat = conversation.isServiceNotificationChat(myUid)
    val hidePresence = isServiceChat || peerProfile?.hidesPresenceAndCalls() == true
    val showVerifiedBadge = !isSelfChat && conversation.kind == "direct" &&
        (isServiceChat || peerProfile?.hasVerifiedBadge() == true)
    val isOnline = !isSelfChat && !hidePresence && conversation.kind == "direct" && peerProfile?.isCurrentlyOnline(presenceNowMs) == true
    val isTyping = !isSelfChat && !hidePresence && !conversation.typingUid.isNullOrBlank() && conversation.typingUid != myUid
    val avatar = when {
        conversation.kind == "group" -> conversation.avatarBase64
        isServiceChat -> UserProfile.SERVICE_NOTIFICATION_AVATAR_MARKER
        peerProfile?.showProfilePhoto == false -> null
        else -> peerProfile?.avatarBase64
    }
    val unread = pref?.unreadCount ?: 0L
    val liveTitle = conversation.displayTitle(myUid, profileByUid)
    val livePeerHandle = conversation.peerUsername(myUid, profileByUid)
    val previewLastMessage = remember(conversation.lastMessageText) {
        stripRichFormatting(conversation.lastMessageText)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("conversation_row_${conversation.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClickLabel = "View profile photo", onClick = onAvatarClick)
                .testTag("conversation_avatar_${conversation.id}")
        ) {
            UserAvatar(
                name = liveTitle,
                avatarBase64 = avatar,
                size = 54.dp,
                online = isOnline,
                showOfflineDot = !isSelfChat && !hidePresence && conversation.kind == "direct" && peerProfile != null,
                isGroup = conversation.kind == "group",
                isSelfChat = isSelfChat,
                isServiceNotification = isServiceChat
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = liveTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showVerifiedBadge) {
                        Spacer(Modifier.width(5.dp))
                        VerifiedBlueBadge(size = 16.dp)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatTimestampShort(conversation.lastMessageAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (unread > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when {
                        isTyping -> "typing..."
                        previewLastMessage.isNotBlank() -> previewLastMessage
                        isServiceChat -> "Official UChat notification"
                        else -> livePeerHandle
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (pref?.muted == true) {
                        Surface(
                            color = Color(0xFFF59E0B).copy(alpha = 0.16f),
                            shape = CircleShape,
                            modifier = Modifier.testTag("conversation_muted_badge_${conversation.id}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "Muted",
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(14.dp)
                            )
                        }
                    }
                    if (pref?.pinned == true) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Pinned",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (unread > 0L) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        ) {
                            Text(
                                text = if (unread > 99) "99+" else unread.toString(),
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
fun UserDirectoryRow(
    profile: UserProfile,
    presenceNowMs: Long = System.currentTimeMillis(),
    showPresenceBadge: Boolean = true,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val hidePresence = profile.hidesPresenceAndCalls()
    val isOnline = !hidePresence && profile.isCurrentlyOnline(presenceNowMs)
    val lastSeenShort = if (!hidePresence && !isOnline && profile.showLastSeen && profile.lastSeen != null) {
        formatTimeOnly(profile.lastSeen)
    } else null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .testTag("contact_row_${profile.userId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            name = profile.displayName.ifBlank { profile.username },
            avatarBase64 = profile.avatarBase64,
            size = 46.dp,
            online = isOnline && !hidePresence,
            showOfflineDot = !hidePresence,
            isServiceNotification = profile.isServiceNotificationAccount()
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (profile.hasVerifiedBadge()) {
                    Spacer(Modifier.width(5.dp))
                    VerifiedBlueBadge(size = 15.dp)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (profile.username.isNotBlank() && !profile.isServiceNotificationAccount()) {
                    Text(
                        text = "@${profile.username}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!profile.discoverable && !profile.isServiceNotificationAccount()) {
                    Surface(
                        color = Color(0xFFF59E0B).copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "Private",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF59E0B),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
        if (trailing != null) {
            trailing()
        } else if (showPresenceBadge && !hidePresence) {
            PresenceStatusPill(
                online = isOnline,
                lastSeenText = lastSeenShort,
                modifier = Modifier.testTag("contact_presence_${profile.userId}")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserDirectoryBottomSheet(
    myUid: String,
    contacts: List<ContactEntry>,
    profiles: List<UserProfile>,
    presenceByUid: Map<String, UserProfile>,
    presenceNowMs: Long,
    onDismiss: () -> Unit,
    onOpenSelfChat: () -> Unit,
    onCreateGroup: () -> Unit,
    onSelectUser: (UserProfile) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase().removePrefix("@")

    val contactProfiles = remember(contacts, presenceByUid, q, presenceNowMs) {
        contacts.map { entry ->
            presenceByUid[entry.contactUid] ?: UserProfile(
                id = entry.contactUid,
                userId = entry.contactUid,
                username = entry.username,
                usernameLower = entry.username.lowercase(),
                displayName = entry.displayName,
                displayNameLower = entry.displayName.lowercase(),
                avatarBase64 = entry.avatarBase64,
                online = false
            )
        }.filter { p ->
            p.userId != myUid &&
                (q.isBlank() || p.usernameLower.contains(q) || p.displayNameLower.contains(q))
        }.sortedWith(
            compareByDescending<UserProfile> { it.isCurrentlyOnline(presenceNowMs) }
                .thenBy { it.displayNameLower }
        )
    }

    val contactUidSet = remember(contactProfiles) { contactProfiles.map { it.userId }.toSet() }
    val onlineContactsCount = remember(contactProfiles, presenceNowMs) {
        contactProfiles.count { it.isCurrentlyOnline(presenceNowMs) }
    }

    val directoryProfiles = remember(profiles, contactUidSet, q, presenceNowMs) {
        profiles.filter { p ->
            p.userId != myUid &&
                p.userId !in contactUidSet &&
                (q.isBlank() || p.usernameLower.contains(q) || p.displayNameLower.contains(q))
        }.sortedWith(
            compareByDescending<UserProfile> { it.isCurrentlyOnline(presenceNowMs) }
                .thenBy { it.displayNameLower }
        )
    }
    val onlineDirectoryCount = remember(directoryProfiles, presenceNowMs) {
        directoryProfiles.count { it.isCurrentlyOnline(presenceNowMs) }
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
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Contacts & New Chat",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search by @username or display name") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .testTag("directory_search_input")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSelfChat)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("directory_saved_messages_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    name = "Saved Messages",
                    size = 44.dp,
                    isSelfChat = true
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Saved Messages (You)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Message yourself • Notes, media & links",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            SheetActionRow(
                icon = Icons.Filled.GroupAdd,
                label = "Create New Group",
                tint = MaterialTheme.colorScheme.primary,
                onClick = onCreateGroup
            )
            HorizontalDivider(color = LocalUChatColors.current.divider)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
            ) {
                if (contactProfiles.isNotEmpty()) {
                    item {
                        Text(
                            text = "Saved Contacts • $onlineContactsCount online",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                    items(contactProfiles, key = { "contact_${it.userId}" }) { profile ->
                        UserDirectoryRow(
                            profile = profile,
                            presenceNowMs = presenceNowMs,
                            onClick = { onSelectUser(profile) }
                        )
                    }
                }
                if (directoryProfiles.isNotEmpty()) {
                    item {
                        Text(
                            text = "UChat Directory • $onlineDirectoryCount online",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                    items(directoryProfiles, key = { "dir_${it.userId}" }) { profile ->
                        UserDirectoryRow(
                            profile = profile,
                            presenceNowMs = presenceNowMs,
                            onClick = { onSelectUser(profile) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfilePreviewSheet(
    profile: UserProfile,
    isSelf: Boolean,
    presenceNowMs: Long = System.currentTimeMillis(),
    onDismiss: () -> Unit,
    onStartChat: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit,
    onAddContact: () -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit
) {
    val isService = profile.isServiceNotificationAccount()
    val hidePresenceAndCalls = profile.hidesPresenceAndCalls()
    val isOnline = !hidePresenceAndCalls && profile.isCurrentlyOnline(presenceNowMs)
    val lastSeenLabel = if (!hidePresenceAndCalls && !isOnline && profile.showLastSeen && profile.lastSeen != null) {
        "Last seen ${formatTimeOnly(profile.lastSeen)}"
    } else null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .safeNavigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            UserAvatar(
                name = profile.displayName,
                avatarBase64 = profile.avatarBase64,
                size = 82.dp,
                online = isOnline && !hidePresenceAndCalls,
                showOfflineDot = !isSelf && !hidePresenceAndCalls,
                isServiceNotification = isService
            )
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (profile.hasVerifiedBadge()) {
                    Spacer(Modifier.width(6.dp))
                    VerifiedBlueBadge(size = 20.dp)
                }
            }
            if (isService) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Official UChat notification",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (profile.username.isNotBlank()) {
                Text(
                    text = "@${profile.username}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (!isSelf && !hidePresenceAndCalls) {
                Spacer(Modifier.height(8.dp))
                PresenceStatusPill(
                    online = isOnline,
                    lastSeenText = lastSeenLabel
                )
            }
            if (!isService && profile.showAbout && profile.about.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = profile.about,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(20.dp))

            val peerBlocksDirectMessages = !isSelf && profile.blocksRepliesFromOthers()
            if (peerBlocksDirectMessages) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .testTag("preview_readonly_notice")
                ) {
                    Text(
                        text = "Official / Affiliate Account • You cannot send messages",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onStartChat,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).testTag("preview_message_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isSelf) "Message Self" else "Chat", maxLines = 1)
                    }
                    if (!isSelf && !hidePresenceAndCalls) {
                        OutlinedButton(
                            onClick = onAudioCall,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).testTag("preview_audio_call_button")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Audio", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onVideoCall,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).testTag("preview_video_call_button")
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Video", maxLines = 1)
                        }
                    }
                }
            }

            if (!isSelf && !isService) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = onAddContact) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Contact")
                    }
                    TextButton(onClick = onBlock) {
                        Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Block", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = onReport) {
                        Icon(Icons.Filled.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Report", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateGroupBottomSheet(
    candidates: List<UserProfile>,
    onDismiss: () -> Unit,
    onCreate: (String, String, String?, List<UserProfile>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var avatarBase64 by remember { mutableStateOf<String?>(null) }
    val selected = remember { mutableStateListOf<UserProfile>() }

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
            Text("Create Group", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.clickable {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) {
                    UserAvatar(
                        name = title.ifBlank { "G" },
                        avatarBase64 = avatarBase64,
                        size = 58.dp,
                        isGroup = true
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier.align(Alignment.BottomEnd).size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.CameraAlt,
                                contentDescription = "Group photo",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Group name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("create_group_name_input")
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(300) },
                label = { Text("Description (optional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Add members (${selected.size} selected)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            ) {
                items(candidates, key = { it.userId }) { user ->
                    val checked = selected.any { it.userId == user.userId }
                    UserDirectoryRow(
                        profile = user,
                        onClick = {
                            if (checked) selected.removeAll { it.userId == user.userId }
                            else selected.add(user)
                        },
                        trailing = {
                            if (checked) {
                                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onCreate(title, description, avatarBase64, selected.toList()) },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_group_submit_button")
            ) {
                Text("Create Group", fontWeight = FontWeight.Bold)
            }
        }
    }
}
