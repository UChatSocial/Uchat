package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cache.LocalChatCache
import com.example.data.ServiceNotificationManager
import com.example.data.model.AdminDashboardStats
import com.example.data.model.AdminMemberRecord
import com.example.data.model.AdminReportRecord
import com.example.data.model.AdminTesterAccount
import com.example.data.model.AppTimestamp
import com.example.data.model.BlockedUser
import com.example.data.model.CallRecord
import com.example.data.model.Channel
import com.example.data.model.ChannelPost
import com.example.data.model.ChatFilter
import com.example.data.model.ChatMessage
import com.example.data.model.ChatPref
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.IceCandidateRecord
import com.example.data.model.LinkedDevice
import com.example.data.model.LocalStorageSummary
import com.example.data.model.MainTab
import com.example.data.model.ReservedUsernameRecord
import com.example.data.model.StoryItem
import com.example.data.model.StoryTextOverlay
import com.example.data.model.TesterApkReleaseConfig
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.data.repository.AdminRepository
import com.example.data.repository.PublicUpdateRollout
import com.example.data.repository.CallRepository
import com.example.data.repository.ChannelRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.HistorySyncState
import com.example.data.repository.LinkedDeviceRepository
import com.example.data.repository.ProfileRepository
import com.example.data.repository.StoryRepository
import com.example.data.update.ApkVerificationResult
import com.example.data.update.AppReleaseInfo
import com.example.data.update.AppUpdateChecker
import com.example.data.update.AppUpdateInstallReceiver
import com.example.data.update.AppUpdateState
import com.example.data.update.InstallLaunchMode
import com.example.data.update.InstallStatusEvent
import com.example.media.AttachmentPolicy
import com.example.media.IncomingShareHelper
import com.example.media.IncomingSharePayload
import com.example.media.MediaUtils
import com.example.media.NotificationHelper
import com.example.media.RealtimeIceBundle
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private const val VM_TAG = "UChatVM"
private const val STOP_TIMEOUT_MS = 5000L
private const val TARGET_UPDATE_LOADING_MS = 90_000L // Smooth ~1.5 min (1–2 min) update loading progression

@OptIn(ExperimentalCoroutinesApi::class)
class UChatViewModel(
    val currentUserId: String,
    private val profileRepo: ProfileRepository,
    private val chatRepo: ChatRepository,
    private val channelRepo: ChannelRepository,
    private val callRepo: CallRepository,
    private val linkedDeviceRepo: LinkedDeviceRepository? = null,
    private val localCache: LocalChatCache? = null,
    private val updateChecker: AppUpdateChecker? = null,
    private val adminRepo: AdminRepository? = null,
    private val storyRepo: StoryRepository? = null
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(MainTab.CHATS)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _chatFilter = MutableStateFlow(ChatFilter.ALL)
    val chatFilter: StateFlow<ChatFilter> = _chatFilter.asStateFlow()

    private val _chatSearchQuery = MutableStateFlow("")
    val chatSearchQuery: StateFlow<String> = _chatSearchQuery.asStateFlow()

    private val _channelSearchQuery = MutableStateFlow("")
    val channelSearchQuery: StateFlow<String> = _channelSearchQuery.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _activeChannelId = MutableStateFlow<String?>(null)
    val activeChannelId: StateFlow<String?> = _activeChannelId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _deletedForMeIds = MutableStateFlow(localCache?.getDeletedForMeIds(currentUserId).orEmpty())
    val deletedForMeIds: StateFlow<Set<String>> = _deletedForMeIds.asStateFlow()

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private val _configuredUpdateRepo = MutableStateFlow(updateChecker?.getConfiguredRepo().orEmpty())
    val configuredUpdateRepo: StateFlow<String> = _configuredUpdateRepo.asStateFlow()

    @Volatile
    private var lastNotifiedUpdateBuild: Int = -1

    private val _adminDashboardStats = MutableStateFlow<UiState<AdminDashboardStats>>(UiState.Loading)
    val adminDashboardStats: StateFlow<UiState<AdminDashboardStats>> = _adminDashboardStats.asStateFlow()

    private val _adminMembersState = MutableStateFlow<UiState<List<AdminMemberRecord>>>(UiState.Loading)
    val adminMembersState: StateFlow<UiState<List<AdminMemberRecord>>> = _adminMembersState.asStateFlow()

    private val _adminReportsState = MutableStateFlow<UiState<List<AdminReportRecord>>>(UiState.Loading)
    val adminReportsState: StateFlow<UiState<List<AdminReportRecord>>> = _adminReportsState.asStateFlow()

    private val _adminReservedUsernamesState = MutableStateFlow<UiState<List<ReservedUsernameRecord>>>(UiState.Loading)
    val adminReservedUsernamesState: StateFlow<UiState<List<ReservedUsernameRecord>>> = _adminReservedUsernamesState.asStateFlow()

    private val _adminTesterAccountsState = MutableStateFlow<UiState<List<AdminTesterAccount>>>(UiState.Loading)
    val adminTesterAccountsState: StateFlow<UiState<List<AdminTesterAccount>>> = _adminTesterAccountsState.asStateFlow()

    private val _testerApkReleaseState = MutableStateFlow<TesterApkReleaseConfig?>(null)
    val testerApkReleaseState: StateFlow<TesterApkReleaseConfig?> = _testerApkReleaseState.asStateFlow()

    private val _publicRolloutState = MutableStateFlow<PublicUpdateRollout?>(null)
    val publicRolloutState: StateFlow<PublicUpdateRollout?> = _publicRolloutState.asStateFlow()

    private val _latestAdminReleaseInfo = MutableStateFlow<AppReleaseInfo?>(null)
    val latestAdminReleaseInfo: StateFlow<AppReleaseInfo?> = _latestAdminReleaseInfo.asStateFlow()

    @Volatile
    private var lastCheckedEarlyAccessRole: Boolean? = null

    private val _adminActionBusy = MutableStateFlow(false)
    val adminActionBusy: StateFlow<Boolean> = _adminActionBusy.asStateFlow()

    private var updateDownloadJob: Job? = null
    private var pendingInstallRelease: AppReleaseInfo? = null
    private var pendingInstallApkPath: String? = null
    private var triedSystemInstallerFallback: Boolean = false
    private var launchedViaSystemInstaller: Boolean = false

    init {
        viewModelScope.launch {
            runCatching { callRepo.getRealtimeIceBundle() }
        }
        viewModelScope.launch {
            while (true) {
                runCatching { chatRepo.sweepDueVideoDeletions() }
                kotlinx.coroutines.delay(60_000L)
            }
        }
        viewModelScope.launch {
            AppUpdateInstallReceiver.events.collect { event ->
                val release = pendingInstallRelease
                val apkPath = pendingInstallApkPath
                when (event) {
                    is InstallStatusEvent.PendingUserConfirmation -> {
                        if (release != null) {
                            _updateState.value = AppUpdateState.Installing(
                                release = release,
                                statusText = "Confirm update in the Android prompt..."
                            )
                        }
                    }
                    is InstallStatusEvent.Succeeded -> {
                        if (apkPath != null) runCatching { File(apkPath).delete() }
                        pendingInstallRelease = null
                        pendingInstallApkPath = null
                        triedSystemInstallerFallback = false
                        launchedViaSystemInstaller = false
                        val latest = release?.latestBuildNumber ?: (updateChecker?.currentBuildNumber ?: 1)
                        _updateState.value = AppUpdateState.UpToDate(
                            currentBuild = latest,
                            latestBuild = latest
                        )
                        showStatus("UChat updated successfully!")
                    }
                    is InstallStatusEvent.AbortedByUser -> {
                        if (release != null && apkPath != null && File(apkPath).exists()) {
                            _updateState.value = AppUpdateState.ReadyToInstall(release, apkPath)
                        } else if (release != null) {
                            _updateState.value = AppUpdateState.UpdateAvailable(release)
                        }
                    }
                    is InstallStatusEvent.Failed -> {
                        val checker = updateChecker
                        val apkFile = apkPath?.let { File(it) }
                        if (event.shouldFallbackToSystemInstaller &&
                            !triedSystemInstallerFallback &&
                            checker != null &&
                            release != null &&
                            apkFile != null &&
                            apkFile.exists()
                        ) {
                            triedSystemInstallerFallback = true
                            checker.launchSystemPackageInstaller(apkFile)
                                .onSuccess {
                                    launchedViaSystemInstaller = true
                                    _updateState.value = AppUpdateState.Installing(
                                        release = release,
                                        statusText = "Confirm update in the Android installer..."
                                    )
                                }
                                .onFailure { err ->
                                    val msg = err.message ?: event.message
                                    _updateState.value = AppUpdateState.Error(
                                        message = msg,
                                        release = release,
                                        isSignatureMismatch = event.isSignatureConflict
                                    )
                                    showStatus(msg)
                                }
                        } else {
                            _updateState.value = AppUpdateState.Error(
                                message = event.message,
                                release = release,
                                isSignatureMismatch = event.isSignatureConflict
                            )
                            showStatus(event.message)
                        }
                    }
                }
            }
        }
    }

    val currentVersionLabel: String
        get() = updateChecker?.let { "v${it.currentVersionName} (Build #${it.currentBuildNumber})" } ?: "v1.1"

    val currentBuildNumber: Int
        get() = updateChecker?.currentBuildNumber ?: 1

    private val _messagePageLimit = MutableStateFlow(60)
    val messagePageLimit: StateFlow<Int> = _messagePageLimit.asStateFlow()

    private val _storageSummary = MutableStateFlow(LocalStorageSummary())
    val storageSummary: StateFlow<LocalStorageSummary> = _storageSummary.asStateFlow()

    private val _storageLoading = MutableStateFlow(false)
    val storageLoading: StateFlow<Boolean> = _storageLoading.asStateFlow()

    private val _linkedDevicesState = MutableStateFlow<List<LinkedDevice>>(emptyList())
    val linkedDevicesState: StateFlow<List<LinkedDevice>> = _linkedDevicesState.asStateFlow()

    private val _linkedDevicesLoading = MutableStateFlow(false)
    val linkedDevicesLoading: StateFlow<Boolean> = _linkedDevicesLoading.asStateFlow()

    private val _historySyncState = MutableStateFlow(HistorySyncState())
    val historySyncState: StateFlow<HistorySyncState> = _historySyncState.asStateFlow()

    private val _storiesState = MutableStateFlow<List<StoryItem>>(emptyList())
    val storiesState: StateFlow<List<StoryItem>> = _storiesState.asStateFlow()

    val seenStoryIdsState: StateFlow<Set<String>> =
        storyRepo?.seenStoryIdsFlow(currentUserId)
            ?: MutableStateFlow<Set<String>>(emptySet()).asStateFlow()

    private val _isStoryUploading = MutableStateFlow(false)
    val isStoryUploading: StateFlow<Boolean> = _isStoryUploading.asStateFlow()

    private val _storyUploadProgress = MutableStateFlow(0f)
    val storyUploadProgress: StateFlow<Float> = _storyUploadProgress.asStateFlow()

    private fun <T> Flow<T>.toUiState(
        label: String,
        initial: UiState<T> = UiState.Loading,
        started: SharingStarted = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS)
    ): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { err ->
                Log.w(VM_TAG, "Error observing $label", err)
                emit(UiState.Error(err.message ?: "Unable to sync $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = started,
                initialValue = initial
            )

    private val _profileRetryTick = MutableStateFlow(0)

    private val initialProfile: UiState<UserProfile?> =
        localCache?.getMyProfile(currentUserId)?.let { UiState.Success(it) } ?: UiState.Loading

    val myProfileState: StateFlow<UiState<UserProfile?>> =
        _profileRetryTick.flatMapLatest {
            profileRepo.observeMyProfile(currentUserId)
                .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
                .catch { err ->
                    Log.w(VM_TAG, "Error observing profile", err)
                    emit(UiState.Error(err.message ?: "Unable to sync profile"))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = initialProfile
        )

    init {
        viewModelScope.launch {
            refreshSeasonalUi()
            adminRepo?.tableChanges?.collect { table ->
                if (table == "app_seasonal_ui" || table == "*") {
                    refreshSeasonalUi()
                }
                if (table == "app_releases" || table == "*") {
                    refreshPublicUpdateRollout()
                    checkForAppUpdate(silent = true)
                }
            }
        }
        viewModelScope.launch {
            myProfileState.collect { state ->
                val profile = (state as? UiState.Success)?.data ?: return@collect
                val earlyAccess = profile.isAdminAccount() || profile.isAffiliate
                if (lastCheckedEarlyAccessRole == false && earlyAccess) {
                    checkForAppUpdate(silent = true)
                }
            }
        }
    }

    fun retryProfileSync() {
        _profileRetryTick.value += 1
    }

    private val initialDiscoverable: UiState<List<UserProfile>> = UiState.Loading

    val discoverableProfilesState: StateFlow<UiState<List<UserProfile>>> =
        combine(
            _profileRetryTick,
            myProfileState.map { (it as? UiState.Success)?.data?.hasPrivilegedMessagingPerks() == true }.distinctUntilChanged()
        ) { _, includePrivate -> includePrivate }
            .flatMapLatest { includePrivate -> profileRepo.observeDirectoryProfiles(includePrivate = includePrivate) }
            .toUiState("users", initial = initialDiscoverable)

    val settingsState: StateFlow<UserSettings> =
        _profileRetryTick.flatMapLatest {
            profileRepo.observeSettings(currentUserId)
                .catch { err ->
                    Log.w(VM_TAG, "Settings fallback", err)
                    emit(localCache?.getSettings(currentUserId) ?: UserSettings())
                }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            localCache?.getSettings(currentUserId) ?: UserSettings()
        )

    private val _optimisticAddedContacts = MutableStateFlow<Map<String, ContactEntry>>(emptyMap())
    private val _optimisticRemovedContactUids = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticBlockedAdditions = MutableStateFlow<Map<String, BlockedUser>>(emptyMap())
    private val _optimisticBlockedRemovals = MutableStateFlow<Set<String>>(emptySet())
    private val _disappearingTimers = MutableStateFlow<Map<String, Long>>(emptyMap())
    val disappearingTimersState: StateFlow<Map<String, Long>> = _disappearingTimers.asStateFlow()

    val contactsState: StateFlow<List<ContactEntry>> =
        combine(
            _profileRetryTick.flatMapLatest {
                profileRepo.observeContacts(currentUserId)
                    .catch { emit(emptyList()) }
            },
            _optimisticAddedContacts,
            _optimisticRemovedContactUids
        ) { remote, added, removed ->
            val merged = LinkedHashMap<String, ContactEntry>()
            remote.forEach { if (it.contactUid !in removed) merged[it.contactUid] = it }
            added.forEach { (uid, entry) -> if (uid !in removed) merged[uid] = entry }
            merged.values.toList()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val initialConversations: UiState<List<Conversation>> =
        localCache?.getConversations(currentUserId)?.let { UiState.Success(it) } ?: UiState.Loading

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        _profileRetryTick.flatMapLatest { chatRepo.observeConversations(currentUserId) }
            .toUiState("conversations", initial = initialConversations, started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS))

    val blockedUsersState: StateFlow<List<BlockedUser>> =
        combine(
            _profileRetryTick.flatMapLatest {
                profileRepo.observeBlockedUsers(currentUserId)
                    .catch { emit(emptyList()) }
            },
            _optimisticBlockedAdditions,
            _optimisticBlockedRemovals
        ) { remote, added, removed ->
            val merged = LinkedHashMap<String, BlockedUser>()
            remote.forEach { if (it.blockedUid !in removed) merged[it.blockedUid] = it }
            added.forEach { (uid, entry) -> if (uid !in removed) merged[uid] = entry }
            merged.values.toList()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val presenceByUidState: StateFlow<Map<String, UserProfile>> =
        combine(
            discoverableProfilesState.map { (it as? UiState.Success)?.data ?: emptyList() },
            combine(
                contactsState.map { contacts -> contacts.map { it.contactUid } },
                conversationsState.map { state ->
                    (state as? UiState.Success)?.data.orEmpty()
                        .flatMap { it.memberUids }
                        .filter { it != currentUserId }
                },
                blockedUsersState.map { blocked -> blocked.map { it.blockedUid } },
                profileRepo.observeSavedAccountUserIds()
            ) { contactIds, convPeerIds, blockedIds, savedIds ->
                (contactIds + convPeerIds + blockedIds + savedIds).distinct().sorted()
            }.distinctUntilChanged().flatMapLatest { ids ->
                profileRepo.observeProfilesByIds(ids)
                    .catch { emit(emptyMap()) }
            }
        ) { discoverable, trackedProfiles ->
            buildMap {
                put(UserProfile.SERVICE_NOTIFICATION_UID, ServiceNotificationManager.syntheticServiceProfile())
                discoverable.forEach { put(it.userId, it) }
                putAll(trackedProfiles)
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            mapOf(UserProfile.SERVICE_NOTIFICATION_UID to ServiceNotificationManager.syntheticServiceProfile())
        )

    val presenceClockMs: StateFlow<Long> =
        flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(30_000L)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), System.currentTimeMillis())

    private val _optimisticChatPrefs = MutableStateFlow<Map<String, ChatPref>>(emptyMap())

    val chatPrefsState: StateFlow<Map<String, ChatPref>> =
        combine(
            _profileRetryTick.flatMapLatest {
                chatRepo.observeChatPrefs(currentUserId)
                    .catch { emit(localCache?.getChatPrefs(currentUserId) ?: emptyMap()) }
            },
            _optimisticChatPrefs
        ) { remote, optimistic ->
            if (optimistic.isEmpty()) remote else remote + optimistic
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            localCache?.getChatPrefs(currentUserId) ?: emptyMap()
        )

    private fun applyOptimisticChatPref(
        conversationId: String,
        pinned: Boolean? = null,
        archived: Boolean? = null,
        muted: Boolean? = null,
        hidden: Boolean? = null,
        unreadCount: Long? = null
    ) {
        val current = chatPrefsState.value[conversationId] ?: ChatPref(conversationId = conversationId)
        val updated = current.copy(
            pinned = pinned ?: current.pinned,
            archived = archived ?: current.archived,
            muted = muted ?: current.muted,
            hidden = hidden ?: current.hidden,
            unreadCount = unreadCount?.coerceAtLeast(0L) ?: current.unreadCount
        )
        _optimisticChatPrefs.update { it + (conversationId to updated) }
        localCache?.putChatPrefs(currentUserId, chatPrefsState.value + (conversationId to updated))
    }

    val activeConversationTotalMessages: StateFlow<Int> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId.isNullOrBlank()) flowOf(0)
                else chatRepo.observeMessageCount(currentUserId, convId)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        combine(_activeConversationId, _messagePageLimit, _profileRetryTick) { convId, limit, _ ->
            convId to limit
        }.flatMapLatest { (convId, limit) ->
            if (convId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                chatRepo.observeMessages(convId, currentUserId, limit)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { err ->
                        Log.w(VM_TAG, "Error observing messages", err)
                        emit(UiState.Error(err.message ?: "Unable to load messages"))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val initialChannels: UiState<List<Channel>> =
        localCache?.getChannels(currentUserId)?.let { UiState.Success(it) } ?: UiState.Loading

    val channelsState: StateFlow<UiState<List<Channel>>> =
        _profileRetryTick.flatMapLatest { channelRepo.observePublicChannels() }
            .toUiState("channels", initial = initialChannels, started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS))

    val followedChannelIdsState: StateFlow<Set<String>> =
        _profileRetryTick.flatMapLatest {
            channelRepo.observeFollowedChannels(currentUserId)
                .catch { emit(emptySet()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val activeChannelPostsState: StateFlow<UiState<List<ChannelPost>>> =
        combine(_activeChannelId, _profileRetryTick) { chanId, _ -> chanId }
            .flatMapLatest { chanId ->
                if (chanId.isNullOrBlank()) flowOf(emptyList())
                else channelRepo.observeChannelPosts(chanId)
            }
            .toUiState("channel posts")

    private val initialCalls: UiState<List<CallRecord>> =
        localCache?.getCalls(currentUserId)?.let { UiState.Success(it) } ?: UiState.Loading

    val callsState: StateFlow<UiState<List<CallRecord>>> =
        _profileRetryTick.flatMapLatest { callRepo.observeCalls(currentUserId) }
            .toUiState("calls", initial = initialCalls, started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS))

    init {
        viewModelScope.launch {
            profileRepo.setOnlineStatus(true)
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun setChatFilter(filter: ChatFilter) {
        _chatFilter.value = filter
    }

    fun setChatSearchQuery(q: String) {
        _chatSearchQuery.value = q
    }

    fun setChannelSearchQuery(q: String) {
        _channelSearchQuery.value = q
    }

    fun openConversation(conversationId: String?) {
        _messagePageLimit.value = 60
        _activeConversationId.value = conversationId
        if (!conversationId.isNullOrBlank()) {
            applyOptimisticChatPref(conversationId, unreadCount = 0L, hidden = false)
            viewModelScope.launch {
                chatRepo.updateChatPref(conversationId, unreadCount = 0L, hidden = false)
            }
        }
    }

    fun loadEarlierMessages() {
        _messagePageLimit.update { (it + 60).coerceAtMost(2000) }
    }

    fun openChannel(channelId: String?) {
        _activeChannelId.value = channelId
    }

    fun showStatus(message: String) {
        _statusBanner.value = message
    }

    fun clearStatus() {
        _statusBanner.value = null
    }

    fun validateUsername(raw: String): String? = profileRepo.validateUsernameFormat(raw)

    suspend fun checkUsernameAvailable(raw: String): Result<Boolean> =
        profileRepo.isUsernameAvailable(raw)

    suspend fun completeProfileSetup(
        username: String,
        displayName: String,
        about: String,
        avatarBase64: String?
    ): Result<Unit> = profileRepo.createInitialProfile(username, displayName, about, avatarBase64)

    fun updateMyProfile(
        currentUsername: String,
        newUsername: String,
        displayName: String,
        about: String,
        avatarBase64: String?,
        birthday: String? = null,
        onDone: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = profileRepo.updateProfile(currentUsername, newUsername, displayName, about, avatarBase64, birthday)
            if (res.isSuccess) {
                launch {
                    chatRepo.propagateUserProfileRename(
                        userId = currentUserId,
                        newDisplayName = displayName,
                        newUsername = newUsername
                    )
                }
            }
            onDone(res)
        }
    }

    fun updateMyBirthday(birthday: String) {
        viewModelScope.launch {
            profileRepo.updateBirthday(birthday)
        }
    }

    fun updatePrivacy(
        showLastSeen: Boolean,
        showOnline: Boolean,
        showAbout: Boolean,
        readReceipts: Boolean,
        discoverable: Boolean,
        showProfilePhoto: Boolean? = null,
        showBirthday: Boolean? = null
    ) {
        viewModelScope.launch {
            profileRepo.updatePrivacy(
                showLastSeen = showLastSeen,
                showOnline = showOnline,
                showAbout = showAbout,
                readReceipts = readReceipts,
                discoverable = discoverable,
                showProfilePhoto = showProfilePhoto,
                showBirthday = showBirthday
            ).onFailure { showStatus(it.message ?: "Failed to save privacy settings") }
        }
    }

    fun updateNoOneCanReply(enabled: Boolean) {
        val me = (myProfileState.value as? UiState.Success)?.data
        if (me?.hasPrivilegedMessagingPerks() != true) {
            showStatus("Only Affiliate and Admin accounts can enable No one can reply.")
            return
        }
        viewModelScope.launch {
            profileRepo.updateNoOneCanReply(enabled)
                .onSuccess {
                    showStatus(
                        if (enabled) "No one can reply enabled"
                        else "Replies re-enabled for your chats"
                    )
                }
                .onFailure { showStatus(it.message ?: "Failed to update reply setting") }
        }
    }

    fun updateSettings(updated: UserSettings) {
        viewModelScope.launch {
            profileRepo.updateSettings(updated)
                .onFailure { showStatus(it.message ?: "Failed to save settings") }
        }
    }

    fun setPresenceOnline(online: Boolean) {
        viewModelScope.launch {
            profileRepo.setOnlineStatus(online)
        }
    }

    suspend fun markOfflineBeforeSignOut() {
        profileRepo.setOnlineStatus(false)
        localCache?.clearUserCache(currentUserId)
    }

    fun clearUserLocalCache() {
        localCache?.clearUserCache(currentUserId)
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        val checker = updateChecker ?: return
        val current = _updateState.value
        if (current is AppUpdateState.Checking ||
            current is AppUpdateState.Downloading ||
            current is AppUpdateState.Installing
        ) return
        if (silent && checker.getConfiguredRepo().isBlank()) return
        viewModelScope.launch {
            if (!silent) {
                _updateState.value = AppUpdateState.Checking
            }
            val me = (myProfileState.value as? UiState.Success)?.data
                ?: localCache?.getMyProfile(currentUserId)
            val isEarlyAccess = me?.isAdminAccount() == true || me?.isAffiliate == true
            lastCheckedEarlyAccessRole = isEarlyAccess

            val result: AppUpdateState = if (isEarlyAccess) {
                if (me?.isAdminAccount() == true) {
                    refreshPublicUpdateRollout()
                }
                checker.checkForUpdate(maxAllowedBuildNumber = null)
            } else {
                val repo = adminRepo
                val rolloutResult = repo?.fetchPublicUpdateRollout()
                if (rolloutResult == null || rolloutResult.isFailure) {
                    // Fail closed so normal accounts never pull unreleased admin/affiliate builds
                    AppUpdateState.UpToDate(
                        currentBuild = checker.currentBuildNumber,
                        latestBuild = checker.currentBuildNumber
                    )
                } else {
                    val rollout = rolloutResult.getOrNull()
                    _publicRolloutState.value = rollout
                    if (rollout == null || rollout.buildNumber <= checker.currentBuildNumber) {
                        AppUpdateState.UpToDate(
                            currentBuild = checker.currentBuildNumber,
                            latestBuild = checker.currentBuildNumber
                        )
                    } else {
                        checker.checkForUpdate(maxAllowedBuildNumber = rollout.buildNumber)
                    }
                }
            }

            if (silent && result is AppUpdateState.Error) {
                return@launch
            }
            if (isEarlyAccess && result is AppUpdateState.UpdateAvailable) {
                _latestAdminReleaseInfo.value = result.release
            }
            _updateState.value = result
            when (result) {
                is AppUpdateState.UpdateAvailable -> {
                    val versionLabel = "Build #${result.release.latestBuildNumber}"
                    if (lastNotifiedUpdateBuild != result.release.latestBuildNumber) {
                        lastNotifiedUpdateBuild = result.release.latestBuildNumber
                        NotificationHelper.showUpdateAvailable(
                            context = checker.context,
                            versionLabel = versionLabel,
                            releaseNotes = result.release.notes
                        )
                    }
                    if (result.release.apkDownloadUrl != null) {
                        // Automatically download in the background (no browser!) and update in-place
                        downloadAndInstallUpdate(
                            release = result.release,
                            autoLaunchInstall = true,
                            silent = silent
                        )
                    } else if (!silent) {
                        showStatus("Update available: $versionLabel")
                    }
                }
                is AppUpdateState.UpToDate -> {
                    if (!silent) showStatus("UChat is up to date")
                }
                else -> Unit
            }
        }
    }

    fun downloadAndInstallUpdate(
        release: AppReleaseInfo,
        autoLaunchInstall: Boolean = true,
        silent: Boolean = false
    ) {
        val checker = updateChecker ?: return
        if (updateDownloadJob?.isActive == true) return
        updateDownloadJob = viewModelScope.launch {
            val startedAtMs = System.currentTimeMillis()
            val expectedTotalBytes = (release.apkSizeBytes ?: 0L).coerceAtLeast(1L)

            val realProgressRef = java.util.concurrent.atomic.AtomicReference(0f)
            val realDownloadedRef = java.util.concurrent.atomic.AtomicLong(0L)
            val realTotalRef = java.util.concurrent.atomic.AtomicLong(expectedTotalBytes)

            _updateState.value = AppUpdateState.Downloading(
                release = release,
                progress = 0.01f,
                downloadedBytes = 0L,
                totalBytes = release.apkSizeBytes ?: 0L
            )

            val versionLabel = "Build #${release.latestBuildNumber}"
            var lastNotifMs = 0L
            NotificationHelper.showUpdateDownloadProgress(
                context = checker.context,
                versionLabel = versionLabel,
                progress = 0.01f,
                downloadedText = MediaUtils.formatBytes(0L),
                totalText = if ((release.apkSizeBytes ?: 0L) > 0L) MediaUtils.formatBytes(release.apkSizeBytes ?: 0L) else ""
            )

            // Run the real APK download at full speed in parallel while pacing visible progress smoothly over ~90s (1–2 min)
            val downloadDeferred = async(Dispatchers.IO) {
                checker.downloadReleaseApk(release) { progress, downloaded, total ->
                    realProgressRef.set(progress.coerceIn(0f, 1f))
                    realDownloadedRef.set(downloaded)
                    if (total > 0L) realTotalRef.set(total)
                }
            }

            while (true) {
                val elapsedMs = System.currentTimeMillis() - startedAtMs
                val timeFraction = (elapsedMs.toFloat() / TARGET_UPDATE_LOADING_MS.toFloat()).coerceIn(0f, 1f)
                val downloadDone = downloadDeferred.isCompleted
                val latestRealProgress = realProgressRef.get()
                val latestRealDownloaded = realDownloadedRef.get()
                val latestRealTotal = realTotalRef.get()

                val stepProgress: Float
                val stepDownloaded: Long
                val stepTotal: Long

                if (downloadDone) {
                    val result = downloadDeferred.await()
                    if (result.isFailure) {
                        val err = result.exceptionOrNull()
                        val msg = err?.message ?: "Unable to download update."
                        NotificationHelper.showUpdateFailed(checker.context, msg)
                        if (silent) {
                            _updateState.value = AppUpdateState.UpdateAvailable(release)
                        } else {
                            _updateState.value = AppUpdateState.Error(msg, release = release)
                            showStatus(msg)
                        }
                        return@launch
                    }
                    if (timeFraction >= 1f) {
                        val finalTotal = latestRealTotal.coerceAtLeast(latestRealDownloaded)
                        _updateState.value = AppUpdateState.Downloading(
                            release = release,
                            progress = 1f,
                            downloadedBytes = finalTotal,
                            totalBytes = finalTotal
                        )
                        NotificationHelper.showUpdateDownloadProgress(
                            context = checker.context,
                            versionLabel = versionLabel,
                            progress = 1f,
                            downloadedText = MediaUtils.formatBytes(finalTotal),
                            totalText = MediaUtils.formatBytes(finalTotal)
                        )
                        break
                    }
                    stepProgress = timeFraction.coerceIn(0.02f, 0.99f)
                    stepTotal = latestRealTotal.coerceAtLeast(latestRealDownloaded)
                    stepDownloaded = (stepTotal * stepProgress).toLong()
                    _updateState.value = AppUpdateState.Downloading(
                        release = release,
                        progress = stepProgress,
                        downloadedBytes = stepDownloaded,
                        totalBytes = stepTotal
                    )
                } else {
                    stepProgress = if (latestRealProgress > 0f) {
                        minOf(latestRealProgress, timeFraction).coerceIn(0.01f, 0.98f)
                    } else {
                        (timeFraction * 0.25f).coerceIn(0.01f, 0.25f)
                    }
                    stepTotal = latestRealTotal.coerceAtLeast(latestRealDownloaded)
                    stepDownloaded = (stepTotal * stepProgress).toLong()
                    _updateState.value = AppUpdateState.Downloading(
                        release = release,
                        progress = stepProgress,
                        downloadedBytes = stepDownloaded,
                        totalBytes = stepTotal
                    )
                }
                val now = System.currentTimeMillis()
                if (now - lastNotifMs >= 450L) {
                    lastNotifMs = now
                    NotificationHelper.showUpdateDownloadProgress(
                        context = checker.context,
                        versionLabel = versionLabel,
                        progress = stepProgress,
                        downloadedText = MediaUtils.formatBytes(stepDownloaded),
                        totalText = if (stepTotal > 0L) MediaUtils.formatBytes(stepTotal) else ""
                    )
                }
                delay(250L)
            }

            val downloadResult = downloadDeferred.await()
            downloadResult.onFailure { err ->
                val msg = err.message ?: "Unable to download update."
                NotificationHelper.showUpdateFailed(checker.context, msg)
                if (silent) {
                    _updateState.value = AppUpdateState.UpdateAvailable(release)
                } else {
                    _updateState.value = AppUpdateState.Error(msg, release = release)
                    showStatus(msg)
                }
                return@launch
            }.onSuccess { apkFile ->
                when (val check = checker.verifyApkCompatibility(apkFile)) {
                    is ApkVerificationResult.Invalid -> {
                        apkFile.delete()
                        NotificationHelper.showUpdateFailed(checker.context, check.message)
                        _updateState.value = AppUpdateState.Error(check.message, release = release)
                        if (!silent) showStatus(check.message)
                        return@launch
                    }
                    is ApkVerificationResult.SignatureMismatch -> {
                        pendingInstallRelease = release
                        pendingInstallApkPath = apkFile.absolutePath
                        NotificationHelper.showUpdateFailed(checker.context, check.message)
                        _updateState.value = AppUpdateState.Error(
                            message = check.message,
                            release = release,
                            isSignatureMismatch = true
                        )
                        if (!silent) showStatus("Signing key migration needed once to enable automatic updates.")
                        return@launch
                    }
                    is ApkVerificationResult.Compatible -> {
                        pendingInstallRelease = release
                        pendingInstallApkPath = apkFile.absolutePath
                        NotificationHelper.showUpdateReadyToInstall(checker.context, versionLabel)
                        if (!checker.canRequestPackageInstalls()) {
                            _updateState.value = AppUpdateState.NeedsInstallPermission(release, apkFile.absolutePath)
                            if (!silent) {
                                showStatus("Update downloaded. Allow app installs once to apply automatically.")
                            }
                            return@launch
                        }
                        if (autoLaunchInstall) {
                            launchInPlaceInstall(release, apkFile)
                        } else {
                            _updateState.value = AppUpdateState.ReadyToInstall(release, apkFile.absolutePath)
                        }
                    }
                }
            }
        }
    }

    fun triggerInPlaceInstall(context: Context) {
        val checker = updateChecker ?: return
        val state = _updateState.value
        val (release, apkPath) = when (state) {
            is AppUpdateState.ReadyToInstall -> state.release to state.apkPath
            is AppUpdateState.NeedsInstallPermission -> state.release to state.apkPath
            is AppUpdateState.UpdateAvailable -> {
                downloadAndInstallUpdate(state.release, autoLaunchInstall = true, silent = false)
                return
            }
            else -> {
                val r = pendingInstallRelease
                val p = pendingInstallApkPath
                if (r != null && p != null) r to p else return
            }
        }

        val apkFile = File(apkPath)
        if (!apkFile.exists()) {
            downloadAndInstallUpdate(release, autoLaunchInstall = true, silent = false)
            return
        }

        if (!checker.canRequestPackageInstalls()) {
            _updateState.value = AppUpdateState.NeedsInstallPermission(release, apkPath)
            checker.openInstallPermissionSettings(context).onFailure {
                showStatus("Enable 'Install unknown apps' for UChat in Android Settings.")
            }
            return
        }

        viewModelScope.launch {
            launchInPlaceInstall(release, apkFile)
        }
    }

    fun resumePendingInstallIfPermitted() {
        val checker = updateChecker ?: return
        val state = _updateState.value
        if (state is AppUpdateState.NeedsInstallPermission && checker.canRequestPackageInstalls()) {
            val apkFile = File(state.apkPath)
            if (apkFile.exists()) {
                viewModelScope.launch {
                    launchInPlaceInstall(state.release, apkFile)
                }
            } else {
                downloadAndInstallUpdate(state.release, autoLaunchInstall = true, silent = false)
            }
        } else if (state is AppUpdateState.Installing && launchedViaSystemInstaller) {
            // If user returned to UChat after cancelling the Android installer dialog,
            // restore ReadyToInstall so they can tap Install Update again cleanly.
            launchedViaSystemInstaller = false
            val apkPath = pendingInstallApkPath
            if (apkPath != null && File(apkPath).exists()) {
                _updateState.value = AppUpdateState.ReadyToInstall(state.release, apkPath)
            } else {
                _updateState.value = AppUpdateState.UpdateAvailable(state.release)
            }
        }
    }

    private suspend fun launchInPlaceInstall(release: AppReleaseInfo, apkFile: File) {
        val checker = updateChecker ?: return
        pendingInstallRelease = release
        pendingInstallApkPath = apkFile.absolutePath
        triedSystemInstallerFallback = false
        launchedViaSystemInstaller = false
        _updateState.value = AppUpdateState.Installing(
            release = release,
            statusText = "Preparing in-place update..."
        )
        checker.installApkInPlace(apkFile)
            .onSuccess { mode ->
                NotificationHelper.cancelUpdateProgress(checker.context)
                if (mode == InstallLaunchMode.SYSTEM_INSTALLER) {
                    launchedViaSystemInstaller = true
                    _updateState.value = AppUpdateState.Installing(
                        release = release,
                        statusText = "Confirm update in the Android installer..."
                    )
                }
            }
            .onFailure { err ->
                val msg = err.message ?: "Failed to start update installer."
                NotificationHelper.showUpdateFailed(checker.context, msg)
                _updateState.value = AppUpdateState.Error(msg, release = release)
                showStatus(msg)
            }
    }

    fun saveUpdateRepo(rawInput: String): Result<String> {
        val checker = updateChecker ?: return Result.failure(IllegalStateException("Update checker unavailable"))
        val res = checker.saveCustomRepo(rawInput)
        res.onSuccess { saved ->
            _configuredUpdateRepo.value = saved
        }
        return res
    }

    fun openAppUpdateUrl(context: Context, url: String) {
        val checker = updateChecker ?: return
        checker.openUpdateUrl(context, url).onFailure { err ->
            showStatus(err.message ?: "Unable to open update link")
        }
    }

    fun addContact(profile: UserProfile) {
        if (profile.userId.isBlank()) return
        val optimistic = ContactEntry(
            id = profile.userId,
            contactUid = profile.userId,
            username = profile.username,
            displayName = profile.displayName.ifBlank { profile.username },
            avatarBase64 = profile.avatarBase64,
            createdAt = AppTimestamp.now()
        )
        _optimisticRemovedContactUids.value = _optimisticRemovedContactUids.value - profile.userId
        _optimisticAddedContacts.value = _optimisticAddedContacts.value + (profile.userId to optimistic)
        viewModelScope.launch {
            profileRepo.addContact(profile)
                .onSuccess {
                    showStatus("Added ${profile.displayName.ifBlank { "@${profile.username}" }} to contacts")
                }
                .onFailure { err ->
                    _optimisticAddedContacts.value = _optimisticAddedContacts.value - profile.userId
                    showStatus(err.message ?: "Could not add contact")
                }
        }
    }

    fun deleteContact(
        contactUid: String,
        displayName: String = "",
        conversationId: String? = null
    ) {
        if (contactUid.isBlank()) return
        // Instant optimistic removal from Contacts list
        _optimisticAddedContacts.value = _optimisticAddedContacts.value - contactUid
        _optimisticRemovedContactUids.value = _optimisticRemovedContactUids.value + contactUid

        // Also hide the direct chat from the user's visible chat list & close if currently open
        val targetConvId = conversationId?.takeIf { it.isNotBlank() }
            ?: (conversationsState.value as? UiState.Success)?.data
                ?.firstOrNull { it.kind == "direct" && it.peerUid(currentUserId) == contactUid }?.id
        if (!targetConvId.isNullOrBlank()) {
            applyOptimisticChatPref(targetConvId, hidden = true)
            if (_activeConversationId.value == targetConvId) {
                _activeConversationId.value = null
            }
        }

        val label = displayName.ifBlank { "Contact" }
        showStatus("Deleted $label from contacts")

        viewModelScope.launch {
            profileRepo.deleteContact(contactUid)
                .onFailure { err ->
                    _optimisticRemovedContactUids.value = _optimisticRemovedContactUids.value - contactUid
                    showStatus(err.message ?: "Could not delete contact")
                }
            if (!targetConvId.isNullOrBlank()) {
                chatRepo.updateChatPref(targetConvId, hidden = true)
            }
        }
    }

    fun getDisappearingTimerSeconds(conversationId: String): Long =
        _disappearingTimers.value[conversationId] ?: chatRepo.getDisappearingTimerSeconds(conversationId)

    fun setDisappearingTimerSeconds(conversationId: String, seconds: Long) {
        val clean = seconds.coerceAtLeast(0L)
        chatRepo.setDisappearingTimerSeconds(conversationId, clean)
        _disappearingTimers.value = if (clean == 0L) {
            _disappearingTimers.value - conversationId
        } else {
            _disappearingTimers.value + (conversationId to clean)
        }
        val label = when (clean) {
            300L -> "5 minutes"
            3_600L -> "1 hour"
            86_400L -> "24 hours"
            604_800L -> "7 days"
            7_776_000L -> "90 days"
            else -> "Off"
        }
        showStatus(
            if (clean > 0L) "Disappearing messages set to $label"
            else "Disappearing messages turned off"
        )
        if (clean > 0L && currentUserId.isNotBlank()) {
            viewModelScope.launch {
                chatRepo.enforceDisappearingMessages(currentUserId, conversationId)
            }
        }
    }

    suspend fun loadConversationEncryptionFingerprint(
        conversationId: String,
        peerUid: String?
    ): com.example.data.security.E2eeCryptoManager.SecurityFingerprint {
        val uid = currentUserId
        val targetUid = peerUid.orEmpty()
        // Ensure our own ECDH public key is generated and published right away
        val myPub = com.example.data.security.E2eeCryptoManager.getOrCreatePublicKeyBase64(uid)
        if (!myPub.isNullOrBlank()) {
            runCatching { profileRepo.publishE2eePublicKey(uid, myPub) }
        }
        val livePeerKey = if (targetUid.isNotBlank()) {
            chatRepo.getPeerPublicKey(targetUid, forceRefresh = true)?.takeIf { it.isNotBlank() }
                ?: presenceByUidState.value[targetUid]?.e2eePublicKey?.takeIf { it.isNotBlank() }
        } else null
        return com.example.data.security.E2eeCryptoManager.computeSecurityFingerprint(
            myUid = uid,
            peerUid = targetUid,
            conversationId = conversationId,
            peerPublicKeyBase64 = livePeerKey
        )
    }

    fun shareContactToConversation(targetConversation: Conversation, profile: UserProfile) {
        sendMessage(
            conversation = targetConversation,
            messageType = "contact",
            text = "${profile.displayName} (@${profile.username})",
            contactName = profile.displayName,
            contactUsername = profile.username
        )
        showStatus("Shared @${profile.username} to ${targetConversation.displayTitle(currentUserId)}")
    }

    fun blockUser(profile: UserProfile) {
        if (profile.userId.isBlank()) return
        val handle = profile.username.trim().removePrefix("@")
        val optimistic = BlockedUser(
            id = profile.userId,
            blockedUid = profile.userId,
            username = handle,
            displayName = profile.displayName.ifBlank { handle.ifBlank { "User" } },
            createdAt = AppTimestamp.now()
        )
        _optimisticBlockedRemovals.value = _optimisticBlockedRemovals.value - profile.userId
        _optimisticBlockedAdditions.value = _optimisticBlockedAdditions.value + (profile.userId to optimistic)
        showStatus("Blocked ${if (handle.isNotBlank()) "@$handle" else optimistic.displayName}")
        viewModelScope.launch {
            profileRepo.blockUser(profile.copy(username = handle, displayName = optimistic.displayName))
                .onFailure { err ->
                    _optimisticBlockedAdditions.value = _optimisticBlockedAdditions.value - profile.userId
                    showStatus(err.message ?: "Could not block user")
                }
        }
    }

    fun unblockUser(blockedUid: String) {
        if (blockedUid.isBlank()) return
        _optimisticBlockedAdditions.value = _optimisticBlockedAdditions.value - blockedUid
        _optimisticBlockedRemovals.value = _optimisticBlockedRemovals.value + blockedUid
        showStatus("User unblocked")
        viewModelScope.launch {
            profileRepo.unblockUser(blockedUid)
                .onFailure { err ->
                    _optimisticBlockedRemovals.value = _optimisticBlockedRemovals.value - blockedUid
                    showStatus(err.message ?: "Could not unblock user")
                }
        }
    }

    fun reportUser(
        peerProfile: UserProfile,
        reasons: List<String>,
        customDetails: String = "",
        conversation: Conversation? = null,
        lastMessagesForReport: List<ChatMessage> = emptyList(),
        onDone: (Boolean) -> Unit = {}
    ) {
        val cleanReasons = reasons.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val cleanCustom = customDetails.trim()
        if (cleanReasons.isEmpty()) {
            showStatus("Please select at least one reason to report.")
            onDone(false)
            return
        }
        if ("Other" in cleanReasons && cleanCustom.isBlank()) {
            showStatus("Please specify the reason under Other.")
            onDone(false)
            return
        }
        val handle = peerProfile.username.trim().removePrefix("@")
        val targetLabel = buildString {
            append(peerProfile.displayName.ifBlank { if (handle.isNotBlank()) "@$handle" else "User" })
            if (handle.isNotBlank()) append(" (@$handle)")
        }
        val eligibleMsgs = lastMessagesForReport
            .filter { !it.deleted && (it.messageType == "text" || it.messageType == "voice") }
            .takeLast(5)

        viewModelScope.launch {
            val timeFmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
            val evidenceLines = eligibleMsgs.mapIndexed { index, msg ->
                val senderLabel = if (msg.senderId == currentUserId) {
                    "You"
                } else {
                    msg.senderName.ifBlank { peerProfile.displayName.ifBlank { "Contact" } }
                }
                val ts = msg.createdAt?.epochMillis?.let { timeFmt.format(java.util.Date(it)) } ?: "Unknown time"
                val content = if (msg.messageType == "voice") {
                    val dur = msg.mediaDurationSec ?: 0L
                    val rawCaption = msg.text.trim()
                    val decCaption = if (rawCaption.isNotBlank() && conversation != null) {
                        chatRepo.ensureDecryptedText(conversation.id, conversation.memberUids, rawCaption)
                    } else {
                        rawCaption
                    }
                    if (decCaption.isNotBlank()) "[Voice ${dur}s] $decCaption" else "[Voice message • ${dur}s]"
                } else {
                    val rawText = msg.text.trim()
                    val decText = if (conversation != null) {
                        chatRepo.ensureDecryptedText(conversation.id, conversation.memberUids, rawText)
                    } else {
                        rawText
                    }
                    decText.ifBlank { "[Empty message]" }
                }
                "${index + 1}. [$ts] $senderLabel: ${content.take(420)}"
            }

            val detailsText = buildString {
                append("Reported User: $targetLabel\n")
                append("Reason(s): ${cleanReasons.joinToString(", ")}")
                if (cleanCustom.isNotBlank()) {
                    append("\nDetails: $cleanCustom")
                }
                append("\n\n--- Last 5 Conversations (Decrypted) ---\n")
                if (evidenceLines.isEmpty()) {
                    append("(No text or voice messages available in this chat)")
                } else {
                    append(evidenceLines.joinToString("\n"))
                }
            }
            profileRepo.submitReport(
                category = "user_report",
                details = detailsText,
                targetUid = peerProfile.userId
            ).onSuccess {
                showStatus("Report sent to UChat Admin Panel. Thank you.")
                if (adminRepo != null) {
                    refreshAdminData()
                }
                onDone(true)
            }.onFailure { err ->
                showStatus(err.message ?: "Could not send report")
                onDone(false)
            }
        }
    }

    fun submitReport(category: String, details: String, targetUid: String? = null) {
        viewModelScope.launch {
            profileRepo.submitReport(category, details, targetUid)
                .onSuccess {
                    showStatus("Report submitted to UChat Admin Panel. Thank you.")
                    if (adminRepo != null) {
                        refreshAdminData()
                    }
                }
                .onFailure { showStatus(it.message ?: "Could not submit report") }
        }
    }

    fun startDirectChat(peer: UserProfile) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        if (peer.userId != me.userId && peer.blocksRepliesFromOthers()) {
            val existingConv = (conversationsState.value as? UiState.Success)?.data
                ?.firstOrNull { it.kind == "direct" && it.peerUid(currentUserId) == peer.userId }
            if (existingConv != null) {
                applyOptimisticChatPref(existingConv.id, hidden = false)
                _selectedTab.value = MainTab.CHATS
                _activeConversationId.value = existingConv.id
            } else {
                showStatus("You cannot send messages to ${peer.displayName.ifBlank { "@${peer.username}" }}")
            }
            return
        }
        viewModelScope.launch {
            chatRepo.getOrCreateDirectConversation(me, peer)
                .onSuccess { convId ->
                    applyOptimisticChatPref(convId, hidden = false)
                    _selectedTab.value = MainTab.CHATS
                    _activeConversationId.value = convId
                }
                .onFailure { showStatus(it.message ?: "Unable to start chat") }
        }
    }

    fun openDirectChatByUsername(rawUsername: String) {
        val clean = rawUsername.trim().removePrefix("@").lowercase()
        if (clean.isBlank()) return
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        if (me.usernameLower.equals(clean, ignoreCase = true) || me.username.equals(clean, ignoreCase = true)) {
            openSelfChat()
            return
        }
        viewModelScope.launch {
            val knownProfiles = (discoverableProfilesState.value as? UiState.Success)?.data.orEmpty()
            val peer = knownProfiles.firstOrNull {
                it.usernameLower.equals(clean, ignoreCase = true) || it.username.equals(clean, ignoreCase = true)
            } ?: profileRepo.findProfileByUsername(clean).getOrNull()

            if (peer == null) {
                showStatus("User @$clean not found on UChat")
                return@launch
            }
            if (peer.userId == me.userId) {
                openSelfChat()
                return@launch
            }
            if (peer.blocksRepliesFromOthers()) {
                val existingConv = (conversationsState.value as? UiState.Success)?.data
                    ?.firstOrNull { it.kind == "direct" && it.peerUid(currentUserId) == peer.userId }
                if (existingConv != null) {
                    applyOptimisticChatPref(existingConv.id, hidden = false, archived = false)
                    _selectedTab.value = MainTab.CHATS
                    _activeConversationId.value = existingConv.id
                } else {
                    showStatus("You cannot send messages to @$clean")
                }
                return@launch
            }
            chatRepo.getOrCreateDirectConversation(me, peer)
                .onSuccess { convId ->
                    applyOptimisticChatPref(convId, hidden = false, archived = false)
                    _selectedTab.value = MainTab.CHATS
                    _activeConversationId.value = convId
                }
                .onFailure { showStatus(it.message ?: "Unable to open chat with @$clean") }
        }
    }

    fun openSelfChat() {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            chatRepo.getOrCreateDirectConversation(me, me)
                .onSuccess { convId ->
                    applyOptimisticChatPref(convId, hidden = false, archived = false)
                    _selectedTab.value = MainTab.CHATS
                    _activeConversationId.value = convId
                }
                .onFailure { showStatus(it.message ?: "Unable to open Saved Messages") }
        }
    }

    fun createGroup(
        title: String,
        description: String,
        avatarBase64: String?,
        members: List<UserProfile>,
        onCreated: () -> Unit
    ) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            chatRepo.createGroupConversation(me, title, description, avatarBase64, members)
                .onSuccess { convId ->
                    _selectedTab.value = MainTab.CHATS
                    _activeConversationId.value = convId
                    onCreated()
                }
                .onFailure { showStatus(it.message ?: "Unable to create group") }
        }
    }

    fun updateGroup(
        conversation: Conversation,
        title: String,
        description: String,
        memberUids: List<String>,
        adminUids: List<String>,
        memberNames: Map<String, String>,
        memberUsernames: Map<String, String>
    ) {
        viewModelScope.launch {
            chatRepo.updateGroupInfo(
                conversation, title, description, memberUids, adminUids, memberNames, memberUsernames
            ).onSuccess {
                showStatus("Group updated")
            }.onFailure {
                showStatus(it.message ?: "Failed to update group")
            }
        }
    }

    fun sendMessage(
        conversation: Conversation,
        messageType: String = "text",
        text: String = "",
        mediaBase64: String? = null,
        mediaName: String? = null,
        mediaDurationSec: Int? = null,
        waveform: List<Int>? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        contactName: String? = null,
        contactUsername: String? = null,
        replyTo: ChatMessage? = null,
        forwarded: Boolean = false
    ) {
        val me = (myProfileState.value as? UiState.Success)?.data
        if (me?.isBlocked == true) {
            showStatus("Your account has been restricted by an administrator. You cannot send messages.")
            return
        }
        if (conversation.isReadOnlyProtectedPeer(currentUserId, presenceByUidState.value)) {
            showStatus("You cannot reply")
            return
        }
        val directPeerUid = if (conversation.kind == "direct") conversation.peerUid(currentUserId) else null
        if (!directPeerUid.isNullOrBlank() && blockedUsersState.value.any { it.blockedUid == directPeerUid }) {
            showStatus("You blocked this user. Unblock them to send messages.")
            return
        }
        val senderName = me?.displayName?.ifBlank { me.username } ?: "UChat User"
        val cleanText = text.trim().take(4000)
        if (AttachmentPolicy.isBlockedVideoType(messageType = messageType, fileName = mediaName)) {
            showStatus(AttachmentPolicy.BLOCKED_VIDEO_MESSAGE)
            return
        }
        if (messageType == "text" && cleanText.isBlank()) return

        viewModelScope.launch {
            val result = chatRepo.sendMessage(
                conversation = conversation,
                senderName = senderName,
                messageType = messageType,
                text = cleanText,
                mediaBase64 = mediaBase64,
                mediaName = mediaName,
                mediaDurationSec = mediaDurationSec,
                waveform = waveform,
                latitude = latitude,
                longitude = longitude,
                contactName = contactName,
                contactUsername = contactUsername,
                replyTo = replyTo,
                forwarded = forwarded
            )
            if (result.isFailure) {
                val errMsg = result.exceptionOrNull()?.message
                if (errMsg == AttachmentPolicy.BLOCKED_VIDEO_MESSAGE) {
                    showStatus(AttachmentPolicy.BLOCKED_VIDEO_MESSAGE)
                } else {
                    showStatus("Saved locally — will send when back online (tap to retry)")
                }
            }
        }
    }

    /**
     * Dispatches text, images, PDFs, audio (MP3/FLAC/WAV), ZIP, PPT, or DOC received from
     * Android's system share sheet to one or more conversations or UChat users.
     */
    fun sendIncomingShare(
        context: Context,
        payload: IncomingSharePayload,
        selectedConversations: List<Conversation>,
        selectedUsers: List<UserProfile>,
        captionOrText: String,
        onComplete: () -> Unit
    ) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: run {
            onComplete()
            return
        }
        if (me.isBlocked) {
            showStatus("Your account has been restricted by an administrator. You cannot send messages.")
            onComplete()
            return
        }
        val senderName = me.displayName.ifBlank { me.username }
        viewModelScope.launch {
            val liveMap = presenceByUidState.value
            val resolvedTargets = mutableListOf<Conversation>()
            resolvedTargets.addAll(
                selectedConversations.filter { !it.isReadOnlyProtectedPeer(currentUserId, liveMap) }
            )

            val existingConvs = (conversationsState.value as? UiState.Success)?.data ?: emptyList()
            for (peer in selectedUsers) {
                if (peer.blocksRepliesFromOthers()) continue
                val convIdRes = chatRepo.getOrCreateDirectConversation(me, peer)
                val convId = convIdRes.getOrNull() ?: continue
                val existing = existingConvs.firstOrNull { it.id == convId }
                resolvedTargets.add(
                    existing ?: Conversation(
                        id = convId,
                        kind = "direct",
                        memberUids = listOf(me.userId, peer.userId).distinct().sorted(),
                        memberNames = mapOf(
                            me.userId to senderName,
                            peer.userId to peer.displayName.ifBlank { peer.username }
                        ),
                        memberUsernames = mapOf(
                            me.userId to me.username,
                            peer.userId to peer.username
                        )
                    )
                )
            }

            if (resolvedTargets.isEmpty()) {
                showStatus("You cannot share media or messages to official or affiliate accounts.")
                onComplete()
                return@launch
            }

            // Prepare encoded payloads once so sending to multiple chats reuses bytes cleanly
            val preparedItems = withContext(Dispatchers.IO) {
                payload.items.mapNotNull { item ->
                    val file = File(item.localFilePath)
                    if (!file.exists() || file.length() <= 0L) return@mapNotNull null
                    if (AttachmentPolicy.isBlockedVideoType(
                            messageType = item.messageType,
                            mimeType = item.mimeType,
                            fileName = item.displayName
                        )
                    ) {
                        return@mapNotNull null
                    }
                    val encoded = if (item.messageType == "image") {
                        MediaUtils.readFullQualityImageAsBase64(
                            context = context.applicationContext,
                            uri = Uri.fromFile(file)
                        )
                    } else {
                        val raw = runCatching { file.readBytes() }.getOrNull()
                        if (raw != null && raw.size <= AttachmentPolicy.MAX_ATTACHMENT_BYTES &&
                            !AttachmentPolicy.isBlockedVideoType(
                                messageType = item.messageType,
                                mimeType = item.mimeType,
                                fileName = item.displayName,
                                headerBytes = raw
                            )
                        ) {
                            Base64.encodeToString(raw, Base64.NO_WRAP)
                        } else {
                            null
                        }
                    } ?: return@mapNotNull null
                    Triple(item, encoded, item.displayName)
                }
            }

            val cleanCaption = captionOrText.trim().take(4000)
            var sentCount = 0

            for (conv in resolvedTargets) {
                if (preparedItems.isEmpty()) {
                    if (cleanCaption.isNotBlank()) {
                        chatRepo.sendMessage(
                            conversation = conv,
                            senderName = senderName,
                            messageType = "text",
                            text = cleanCaption
                        )
                        sentCount++
                    }
                } else {
                    preparedItems.forEachIndexed { idx, (item, encoded, fileName) ->
                        val msgText = when {
                            item.messageType == "image" && idx == 0 -> cleanCaption
                            item.messageType == "image" -> ""
                            else -> fileName
                        }
                        chatRepo.sendMessage(
                            conversation = conv,
                            senderName = senderName,
                            messageType = item.messageType,
                            text = msgText,
                            mediaBase64 = encoded,
                            mediaName = if (item.messageType == "image") null else fileName
                        )
                        sentCount++
                    }
                    // If user shared a document/audio AND also wrote a note/caption, send the note right after
                    val firstPreparedType = preparedItems.firstOrNull()?.first?.messageType
                    if (cleanCaption.isNotBlank() && firstPreparedType != null && firstPreparedType != "image") {
                        chatRepo.sendMessage(
                            conversation = conv,
                            senderName = senderName,
                            messageType = "text",
                            text = cleanCaption
                        )
                    }
                }
            }

            IncomingShareHelper.cleanupPayload(payload)

            val singleTarget = resolvedTargets.singleOrNull()
            if (singleTarget != null) {
                _selectedTab.value = MainTab.CHATS
                _activeConversationId.value = singleTarget.id
            }
            if (sentCount > 0) {
                val targetLabel = if (singleTarget != null) {
                    singleTarget.displayTitle(currentUserId)
                } else {
                    "${resolvedTargets.size} chats"
                }
                showStatus("Shared to $targetLabel")
            }
            onComplete()
        }
    }

    fun retryMessage(messageId: String) {
        viewModelScope.launch {
            chatRepo.retryMessage(currentUserId, messageId)
                .onSuccess { showStatus("Message sent") }
                .onFailure { showStatus(it.message ?: "Still offline — queued locally") }
        }
    }

    fun redownloadMessageMedia(messageId: String) {
        viewModelScope.launch {
            chatRepo.redownloadMessageMedia(currentUserId, messageId)
                .onSuccess { showStatus("Media downloaded to device") }
                .onFailure { showStatus(it.message ?: "Media is no longer available on server") }
        }
    }

    fun sendVideoMessage(
        conversation: Conversation,
        videoUri: Uri,
        caption: String = "",
        replyTo: ChatMessage? = null,
        trimStartMs: Long? = null,
        trimEndMs: Long? = null
    ) {
        val me = (myProfileState.value as? UiState.Success)?.data
        if (me?.isBlocked == true) {
            showStatus("Your account has been restricted by an administrator. You cannot send messages.")
            return
        }
        if (conversation.isReadOnlyProtectedPeer(currentUserId, presenceByUidState.value)) {
            showStatus("You cannot reply")
            return
        }
        val directPeerUid = if (conversation.kind == "direct") conversation.peerUid(currentUserId) else null
        if (!directPeerUid.isNullOrBlank() && blockedUsersState.value.any { it.blockedUid == directPeerUid }) {
            showStatus("You blocked this user. Unblock them to send messages.")
            return
        }
        val senderName = me?.displayName?.ifBlank { me.username } ?: "UChat User"
        var createdId: String? = null
        val job = viewModelScope.launch {
            val result = chatRepo.sendVideoFromUri(
                conversation = conversation,
                senderName = senderName,
                videoUri = videoUri,
                caption = caption,
                replyTo = replyTo,
                trimStartMs = trimStartMs,
                trimEndMs = trimEndMs,
                onCreatedMessageId = { msgId ->
                    createdId = msgId
                }
            )
            createdId?.let { com.example.data.video.VideoTransferManager.clearJob(it) }
            result.onFailure { err ->
                showStatus(err.message ?: "Video upload failed — tap to retry.")
            }
        }
        // Job registration happens inside retry or right after message ID is created; track cleanly
        viewModelScope.launch {
            var waited = 0
            while (createdId == null && job.isActive && waited < 40) {
                kotlinx.coroutines.delay(50)
                waited++
            }
            createdId?.let { com.example.data.video.VideoTransferManager.registerJob(it, job) }
        }
    }

    fun retryVideoUpload(messageId: String) {
        val job = viewModelScope.launch {
            chatRepo.retryVideoUpload(currentUserId, messageId)
                .onFailure { err -> showStatus(err.message ?: "Video upload failed — try again.") }
        }
        com.example.data.video.VideoTransferManager.registerJob(messageId, job)
    }

    fun downloadVideoMessage(messageId: String) {
        val job = viewModelScope.launch {
            chatRepo.downloadVideoMessage(currentUserId, messageId)
                .onSuccess { savedToGallery ->
                    if (savedToGallery) {
                        showStatus("Video downloaded & saved to Gallery (Movies/UChat)")
                    } else {
                        showStatus("Video downloaded to chat")
                    }
                }
                .onFailure { err ->
                    showStatus(err.message ?: "Could not download video")
                }
        }
        com.example.data.video.VideoTransferManager.registerJob(messageId, job)
    }

    fun cancelVideoTransfer(messageId: String) {
        com.example.data.video.VideoTransferManager.cancelTransfer(messageId)
    }

    fun fetchVideoRemoteSizeIfMissing(url: String) {
        viewModelScope.launch {
            chatRepo.fetchVideoRemoteSizeIfMissing(url)
        }
    }

    fun sweepDueVideoDeletionsNow() {
        viewModelScope.launch {
            runCatching { chatRepo.sweepDueVideoDeletions() }
        }
    }

    fun markPrivatePhotoOpened(conversationId: String, message: ChatMessage) {
        viewModelScope.launch {
            runCatching { chatRepo.markPrivatePhotoOpened(conversationId, message) }
        }
    }

    suspend fun readUriBytesForAttachment(uri: android.net.Uri): Pair<String, ByteArray?> =
        chatRepo.mediaStore.readUriBytesForAttachment(uri)

    fun refreshStorageSummary() {
        viewModelScope.launch {
            _storageLoading.value = true
            updateChecker?.cleanupOldApks()
            val conversations = (conversationsState.value as? UiState.Success)?.data ?: emptyList()
            _storageSummary.value = chatRepo.computeStorageSummary(currentUserId, conversations)
            _storageLoading.value = false
        }
    }

    fun deleteLocalMediaItems(mediaIds: List<String>) {
        if (mediaIds.isEmpty()) return
        viewModelScope.launch {
            val count = chatRepo.deleteLocalMediaItems(currentUserId, mediaIds)
            refreshStorageSummary()
            if (count > 0) {
                showStatus(if (count == 1) "Deleted 1 media file (messages kept)" else "Deleted $count media files (messages kept)")
            }
        }
    }

    fun clearLocalMediaCategory(category: String, label: String) {
        viewModelScope.launch {
            val count = chatRepo.clearLocalMediaByCategory(currentUserId, category)
            refreshStorageSummary()
            showStatus(if (count > 0) "Cleared $count $label file(s) • Messages kept" else "No $label files to clear")
        }
    }

    fun clearLocalMediaConversation(conversationId: String, title: String) {
        viewModelScope.launch {
            val count = chatRepo.clearLocalMediaByConversation(currentUserId, conversationId)
            refreshStorageSummary()
            showStatus(if (count > 0) "Cleared $count media file(s) in $title • Messages kept" else "No media files in $title")
        }
    }

    fun clearAllDownloadedMedia() {
        viewModelScope.launch {
            val count = chatRepo.clearAllDownloadedMedia(currentUserId)
            refreshStorageSummary()
            showStatus(if (count > 0) "Cleared $count downloaded media files • Messages kept" else "No downloaded media files to clear")
        }
    }

    fun refreshLinkedDevices() {
        val repo = linkedDeviceRepo ?: return
        viewModelScope.launch {
            _linkedDevicesLoading.value = true
            repo.listLinkedDevices()
                .onSuccess { list -> _linkedDevicesState.value = list }
                .onFailure { err ->
                    Log.w(VM_TAG, "Linked devices fetch warning: ${err.message}")
                }
            _linkedDevicesLoading.value = false
        }
    }

    fun approveQrLink(
        code: String,
        customDeviceName: String? = null,
        onDone: (Result<LinkedDevice>) -> Unit
    ) {
        val repo = linkedDeviceRepo ?: run {
            onDone(Result.failure(IllegalStateException("Linked devices service unavailable")))
            return
        }
        viewModelScope.launch {
            val result = repo.approveQrLink(code, customDeviceName)
            result.onSuccess { device ->
                showStatus("Linked ${device.deviceName} — syncing chat history...")
                refreshLinkedDevices()
                syncHistoryToDevice(device)
            }
            onDone(result)
        }
    }

    fun syncHistoryToDevice(device: LinkedDevice) {
        val repo = linkedDeviceRepo ?: return
        if (!device.deviceType.equals("web", ignoreCase = true)) return
        viewModelScope.launch {
            _historySyncState.value = HistorySyncState(
                inProgress = true,
                deviceName = device.deviceName,
                statusText = "Preparing local chat history for ${device.deviceName}..."
            )
            repo.syncLocalHistoryToWebSession(
                userId = currentUserId,
                targetSessionId = device.id,
                onProgress = { sent, total, msgCount ->
                    _historySyncState.value = HistorySyncState(
                        inProgress = true,
                        deviceName = device.deviceName,
                        sentBatches = sent,
                        totalBatches = total,
                        syncedMessages = msgCount,
                        statusText = "Syncing $msgCount local message(s) ($sent/$total) to ${device.deviceName}..."
                    )
                }
            ).onSuccess { count ->
                val summary = if (count > 0) {
                    "Synced $count local message(s) to ${device.deviceName}"
                } else {
                    "${device.deviceName} linked & ready"
                }
                _historySyncState.value = HistorySyncState(
                    inProgress = false,
                    deviceName = device.deviceName,
                    syncedMessages = count,
                    statusText = summary
                )
                if (count > 0) showStatus(summary)
            }.onFailure { err ->
                _historySyncState.value = HistorySyncState(
                    inProgress = false,
                    deviceName = device.deviceName,
                    statusText = "History sync skipped: ${err.message ?: "run latest SQL schema"}"
                )
            }
        }
    }

    fun revokeLinkedDevice(device: LinkedDevice) {
        val repo = linkedDeviceRepo ?: return
        viewModelScope.launch {
            repo.revokeLinkedDevice(device.id)
                .onSuccess {
                    showStatus("Logged out ${device.deviceName}")
                    refreshLinkedDevices()
                }
                .onFailure { err ->
                    showStatus(err.message ?: "Could not log out device")
                }
        }
    }

    fun revokeAllWebDevices() {
        val repo = linkedDeviceRepo ?: return
        viewModelScope.launch {
            repo.revokeAllWebDevices()
                .onSuccess { count ->
                    showStatus(if (count > 0) "Logged out $count web device(s)" else "No active web sessions")
                    refreshLinkedDevices()
                }
                .onFailure { err ->
                    showStatus(err.message ?: "Could not log out web devices")
                }
        }
    }

    fun setTyping(conversationId: String, typing: Boolean) {
        viewModelScope.launch {
            chatRepo.setTyping(conversationId, typing)
        }
    }

    fun editMessage(conversationId: String, messageId: String, newText: String) {
        viewModelScope.launch {
            chatRepo.editMessage(conversationId, messageId, newText)
                .onFailure { showStatus(it.message ?: "Could not edit message") }
        }
    }

    fun deleteMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            chatRepo.softDeleteMessage(conversationId, messageId)
                .onFailure { showStatus(it.message ?: "Could not delete message") }
        }
    }

    fun deleteMessageForMe(messageId: String) {
        val updated = localCache?.addDeletedForMeId(currentUserId, messageId)
            ?: (_deletedForMeIds.value + messageId)
        _deletedForMeIds.value = updated
    }

    fun undoDeleteMessageForMe(messageId: String) {
        val updated = localCache?.removeDeletedForMeId(currentUserId, messageId)
            ?: (_deletedForMeIds.value - messageId)
        _deletedForMeIds.value = updated
    }

    fun clearChatForMe(conversationId: String, messageIds: Collection<String>) {
        if (messageIds.isEmpty()) return
        val updated = localCache?.addDeletedForMeIds(currentUserId, messageIds)
            ?: (_deletedForMeIds.value + messageIds)
        _deletedForMeIds.value = updated
    }

    fun reactToMessage(conversationId: String, message: ChatMessage, emoji: String) {
        val conv = (conversationsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == conversationId }
        val peerUid = conv?.peerUid(currentUserId)
        val peerProfile = peerUid?.let { presenceByUidState.value[it] }
        val isServiceConv = conv?.isServiceNotificationChat(currentUserId) == true ||
            conversationId.contains(UserProfile.SERVICE_NOTIFICATION_UID, ignoreCase = true)
        if (isServiceConv || peerProfile?.blocksRepliesFromOthers() == true) {
            showStatus("You cannot react with emojis in this chat")
            return
        }
        viewModelScope.launch {
            chatRepo.reactToMessage(conversationId, message, emoji)
        }
    }

    fun toggleStarMessage(conversationId: String, message: ChatMessage) {
        viewModelScope.launch {
            chatRepo.toggleStarMessage(conversationId, message)
        }
    }

    fun markConversationRead(conversationId: String, messages: List<ChatMessage>) {
        val me = (myProfileState.value as? UiState.Success)?.data
        val readReceipts = me?.readReceipts ?: true
        viewModelScope.launch {
            chatRepo.markMessagesDeliveredAndRead(conversationId, messages, readReceipts)
        }
    }

    fun togglePin(conversationId: String, current: Boolean) {
        val next = !current
        applyOptimisticChatPref(conversationId, pinned = next)
        showStatus(if (next) "Chat pinned" else "Chat unpinned")
        viewModelScope.launch {
            chatRepo.updateChatPref(conversationId, pinned = next)
        }
    }

    fun toggleArchive(conversationId: String, current: Boolean) {
        val next = !current
        applyOptimisticChatPref(conversationId, archived = next)
        showStatus(if (next) "Chat archived" else "Chat unarchived")
        viewModelScope.launch {
            chatRepo.updateChatPref(conversationId, archived = next)
        }
    }

    fun toggleMute(conversationId: String, current: Boolean) {
        val next = !current
        applyOptimisticChatPref(conversationId, muted = next)
        showStatus(if (next) "Chat muted" else "Chat unmuted")
        viewModelScope.launch {
            chatRepo.updateChatPref(conversationId, muted = next)
        }
    }

    fun toggleReadUnread(conversationId: String, currentUnreadCount: Long) {
        val nextUnread = if (currentUnreadCount > 0L) 0L else 1L
        applyOptimisticChatPref(conversationId, unreadCount = nextUnread)
        showStatus(if (nextUnread == 0L) "Marked as read" else "Marked as unread")
        viewModelScope.launch {
            chatRepo.updateChatPref(conversationId, unreadCount = nextUnread)
        }
    }

    fun hideConversation(conversationId: String) {
        applyOptimisticChatPref(conversationId, hidden = true)
        if (_activeConversationId.value == conversationId) {
            _activeConversationId.value = null
        }
        showStatus("Conversation removed from your chat list")
        viewModelScope.launch {
            chatRepo.updateChatPref(conversationId, hidden = true)
        }
    }

    fun createChannel(name: String, description: String, avatarBase64: String?, onDone: () -> Unit) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            channelRepo.createChannel(name, description, me.displayName.ifBlank { me.username }, avatarBase64)
                .onSuccess { chanId ->
                    _activeChannelId.value = chanId
                    onDone()
                }
                .onFailure { showStatus(it.message ?: "Unable to create channel") }
        }
    }

    fun updateChannelAvatar(
        channel: Channel,
        avatarBase64: String?,
        onComplete: (Result<String?>) -> Unit = {}
    ) {
        if (channel.ownerId != currentUserId) {
            val err = IllegalAccessException("Only the channel admin can update the channel photo")
            showStatus(err.message ?: "Permission denied")
            onComplete(Result.failure(err))
            return
        }
        viewModelScope.launch {
            val result = channelRepo.updateChannelAvatar(channel, avatarBase64)
            result
                .onSuccess { newUrl ->
                    showStatus(
                        if (newUrl.isNullOrBlank()) "Channel profile photo removed"
                        else "Channel profile photo updated"
                    )
                }
                .onFailure { err ->
                    showStatus(err.message ?: "Unable to update channel photo")
                }
            onComplete(result)
        }
    }

    fun toggleFollowChannel(channel: Channel, currentlyFollowing: Boolean) {
        viewModelScope.launch {
            channelRepo.toggleFollowChannel(channel, currentlyFollowing)
                .onFailure { showStatus(it.message ?: "Unable to update follow status") }
        }
    }

    fun publishChannelPost(channel: Channel, text: String, imageBase64: String?) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            channelRepo.publishPost(channel, me.displayName.ifBlank { me.username }, text, imageBase64)
                .onFailure { showStatus(it.message ?: "Unable to publish post") }
        }
    }

    fun reactToChannelPost(channelId: String, post: ChannelPost, emoji: String) {
        viewModelScope.launch {
            channelRepo.reactToPost(channelId, post, emoji)
                .onFailure { showStatus(it.message ?: "Unable to save reaction") }
        }
    }

    fun deleteChannelPost(channel: Channel, post: ChannelPost) {
        val me = (myProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            channelRepo.deletePost(channel, post, isAppAdmin = me?.isAdminAccount() == true)
                .onSuccess { showStatus("Broadcast deleted") }
                .onFailure { showStatus(it.message ?: "Unable to delete broadcast") }
        }
    }

    fun observeCallCandidates(callId: String): Flow<List<IceCandidateRecord>> =
        callRepo.observeIceCandidates(callId, currentUserId)
            .catch {
                emit(emptyList())
            }

    suspend fun loadRealtimeIceBundle(forceRefresh: Boolean = false): RealtimeIceBundle =
        callRepo.getRealtimeIceBundle(forceRefresh)

    fun initiateCall(peer: UserProfile, callType: String = "audio") {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        if (peer.userId == currentUserId) {
            showStatus("Cannot start a call with yourself")
            return
        }
        val livePeer = presenceByUidState.value[peer.userId] ?: peer
        if (peer.hidesPresenceAndCalls() || livePeer.hidesPresenceAndCalls()) {
            showStatus("Voice and video calls are unavailable for this account")
            return
        }
        if (blockedUsersState.value.any { it.blockedUid == peer.userId }) {
            showStatus("You blocked this user. Unblock them before calling.")
            return
        }
        val currentCalls = (callsState.value as? UiState.Success)?.data ?: emptyList()
        if (currentCalls.any { it.activeCall() && !it.isStaleRinging() }) {
            showStatus("You are already in another call")
            return
        }
        val normalizedType = if (callType.equals("video", ignoreCase = true)) "video" else "audio"
        viewModelScope.launch {
            launch { runCatching { callRepo.getRealtimeIceBundle() } }
            callRepo.startCall(me, livePeer, normalizedType)
                .onFailure { showStatus(it.message ?: "Unable to place call") }
        }
    }

    private fun resolvePeerE2eeKey(peerUid: String): String? {
        if (peerUid.isBlank()) return null
        presenceByUidState.value[peerUid]?.e2eePublicKey?.takeIf { it.isNotBlank() }?.let { return it }
        val allProfiles = (discoverableProfilesState.value as? UiState.Success)?.data ?: emptyList()
        return allProfiles.firstOrNull { it.userId == peerUid }?.e2eePublicKey?.takeIf { it.isNotBlank() }
    }

    fun publishSdpOffer(call: CallRecord, sdpOffer: String) {
        val peerKey = resolvePeerE2eeKey(call.peerUid(currentUserId))
        viewModelScope.launch {
            callRepo.publishSdpOffer(call, sdpOffer, peerKey)
                .onFailure { showStatus(it.message ?: "Unable to send WebRTC offer") }
        }
    }

    fun acceptCall(call: CallRecord, sdpAnswer: String) {
        val peerKey = resolvePeerE2eeKey(call.peerUid(currentUserId))
        viewModelScope.launch {
            callRepo.acceptCall(call, sdpAnswer, peerKey)
                .onFailure { showStatus(it.message ?: "Unable to send WebRTC answer") }
        }
    }

    fun markCallConnected(callId: String) {
        viewModelScope.launch {
            callRepo.markCallConnected(callId)
        }
    }

    fun sendIceCandidate(call: CallRecord, sdp: String, sdpMid: String, sdpMLineIndex: Int) {
        val peerKey = resolvePeerE2eeKey(call.peerUid(currentUserId))
        viewModelScope.launch {
            callRepo.addIceCandidate(call, sdp, sdpMid, sdpMLineIndex, peerKey)
        }
    }

    fun finishCall(callId: String, status: String, durationSec: Long) {
        viewModelScope.launch {
            callRepo.finishCall(callId, status, durationSec)
        }
    }

    fun markCallBusy(callId: String) {
        viewModelScope.launch {
            callRepo.markCallBusy(callId)
        }
    }

    fun timeoutUnansweredCall(callId: String, isOutgoing: Boolean) {
        viewModelScope.launch {
            callRepo.markCallMissedIfRinging(callId)
            if (isOutgoing) {
                showStatus("No answer")
            }
        }
    }

    fun deleteSelectedCallLogs(callIds: Set<String>) {
        if (callIds.isEmpty()) return
        val calls = (callsState.value as? UiState.Success)?.data ?: return
        val targets = calls.filter { it.id in callIds }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            callRepo.deleteCallLogs(targets)
                .onSuccess { deleted ->
                    if (deleted > 0) {
                        showStatus(if (deleted == 1) "Call log deleted" else "$deleted call logs deleted")
                    }
                }
                .onFailure { showStatus(it.message ?: "Could not delete selected call logs") }
        }
    }

    fun clearCallHistory() {
        val calls = (callsState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            callRepo.clearCallHistory(calls)
                .onSuccess { showStatus("Call history cleared") }
                .onFailure { showStatus(it.message ?: "Could not clear call history") }
        }
    }

    // =========================================================================
    // ADMIN PANEL ACTIONS (Verified server-side for @UChat admin account)
    // =========================================================================

    fun verifyAdminPasscode(passcode: String, onResult: (Result<Boolean>) -> Unit) {
        val repo = adminRepo ?: run {
            onResult(Result.failure(IllegalStateException("Admin service unavailable.")))
            return
        }
        viewModelScope.launch {
            val result = repo.verifyPasscode(passcode)
            onResult(result)
        }
    }

    fun publishMyE2eePublicKey() {
        viewModelScope.launch {
            val pubKey = com.example.data.security.E2eeCryptoManager.getOrCreatePublicKeyBase64(currentUserId)
            if (!pubKey.isNullOrBlank()) {
                profileRepo.publishE2eePublicKey(currentUserId, pubKey)
            }
        }
    }

    suspend fun checkSevenDayInactivityDeletion(): Boolean {
        return profileRepo.checkAndDeleteIfInactiveSevenDays(currentUserId).getOrDefault(false)
    }

    suspend fun purgeCurrentAccountLocalBackup() {
        chatRepo.purgeUserLocalBackup(currentUserId)
        com.example.data.security.E2eeCryptoManager.clearUserKeys(currentUserId)
    }

    fun refreshAdminData() {
        val repo = adminRepo ?: return
        viewModelScope.launch {
            if (_adminDashboardStats.value !is UiState.Success) {
                _adminDashboardStats.value = UiState.Loading
            }
            if (_adminMembersState.value !is UiState.Success) {
                _adminMembersState.value = UiState.Loading
            }
            if (_adminReportsState.value !is UiState.Success) {
                _adminReportsState.value = UiState.Loading
            }
            if (_adminReservedUsernamesState.value !is UiState.Success) {
                _adminReservedUsernamesState.value = UiState.Loading
            }

            // Automatically clean up any unauthorized channel created by non-admin users
            val purgedChannels = repo.purgeNonAdminChannels().getOrDefault(0)
            if (purgedChannels > 0) {
                showStatus("Removed $purgedChannels non-admin channel(s) from Supabase")
            }

            repo.fetchDashboardStats()
                .onSuccess { _adminDashboardStats.value = UiState.Success(it) }
                .onFailure { _adminDashboardStats.value = UiState.Error(it.message ?: "Unable to load admin stats.") }

            repo.fetchAllMembers()
                .onSuccess { _adminMembersState.value = UiState.Success(it) }
                .onFailure { _adminMembersState.value = UiState.Error(it.message ?: "Unable to load members list.") }

            repo.fetchAllReports()
                .onSuccess { _adminReportsState.value = UiState.Success(it) }
                .onFailure { _adminReportsState.value = UiState.Error(it.message ?: "Unable to load submitted reports.") }

            repo.fetchReservedUsernames()
                .onSuccess { _adminReservedUsernamesState.value = UiState.Success(it) }
                .onFailure { _adminReservedUsernamesState.value = UiState.Error(it.message ?: "Unable to load reserved usernames.") }

            repo.fetchTesterAccounts()
                .onSuccess { _adminTesterAccountsState.value = UiState.Success(it) }
                .onFailure { _adminTesterAccountsState.value = UiState.Error(it.message ?: "Run latest supabase_schema.sql to enable Test IDs.") }

            repo.fetchTesterApkRelease()
                .onSuccess { _testerApkReleaseState.value = it }

            refreshPublicUpdateRollout()
            refreshSeasonalUi()
        }
    }

    fun adminDeleteChannel(channel: Channel) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.deleteChannel(channel.id)
                .onSuccess {
                    showStatus("Channel \"${channel.name}\" deleted")
                    refreshAdminData()
                }
                .onFailure { showStatus(it.message ?: "Failed to delete channel") }
            _adminActionBusy.value = false
        }
    }

    fun adminPurgeNonAdminChannels() {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.purgeNonAdminChannels()
                .onSuccess { count ->
                    showStatus(
                        if (count > 0) "Deleted $count non-admin channel(s)"
                        else "No non-admin channels found"
                    )
                    refreshAdminData()
                }
                .onFailure { showStatus(it.message ?: "Failed to purge non-admin channels") }
            _adminActionBusy.value = false
        }
    }

    fun adminPurgeInactiveAccounts(inactiveDays: Int = 7) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.purgeInactiveAccounts(inactiveDays)
                .onSuccess { count ->
                    showStatus(
                        if (count > 0) "Deleted $count account(s) inactive for $inactiveDays+ days"
                        else "No accounts inactive for $inactiveDays+ days"
                    )
                    refreshAdminData()
                }
                .onFailure { showStatus(it.message ?: "Failed to clean up inactive accounts") }
            _adminActionBusy.value = false
        }
    }

    fun adminDeleteAllConversations() {
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            runCatching {
                chatRepo.purgeAllConversationsEverywhere(currentUserId)
            }.onSuccess {
                _activeConversationId.value = null
                _optimisticChatPrefs.value = emptyMap()
                showStatus("Deleted all conversations across all accounts (including Admin & Service Notification)")
                refreshAdminData()
            }.onFailure {
                showStatus(it.message ?: "Failed to delete all conversations")
            }
            _adminActionBusy.value = false
        }
    }

    fun adminSetUserBlocked(member: AdminMemberRecord, blocked: Boolean) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.setUserBlocked(member.userId, blocked)
                .onSuccess {
                    showStatus(
                        if (blocked) "@${member.username} blocked from sending messages"
                        else "@${member.username} unblocked"
                    )
                    refreshAdminData()
                }
                .onFailure { showStatus(it.message ?: "Failed to update user restriction") }
            _adminActionBusy.value = false
        }
    }

    fun adminDeleteUser(member: AdminMemberRecord) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.deleteUserAccount(member.userId)
                .onSuccess {
                    showStatus("Account @${member.username} deleted permanently")
                    refreshAdminData()
                }
                .onFailure { showStatus(it.message ?: "Failed to delete user account") }
            _adminActionBusy.value = false
        }
    }

    fun adminCreateServiceChannel(
        name: String,
        description: String,
        avatarBase64: String?,
        onCreated: (Channel) -> Unit = {}
    ) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.createOfficialServiceChannel(name, description, avatarBase64)
                .onSuccess { channel ->
                    showStatus("Official channel \"${channel.name}\" created & added to Channels")
                    refreshAdminData()
                    onCreated(channel)
                }
                .onFailure { showStatus(it.message ?: "Failed to create official channel") }
            _adminActionBusy.value = false
        }
    }

    fun adminToggleReportResolved(report: AdminReportRecord) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        val nextStatus = if (report.isResolved) "open" else "resolved"
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.updateReportStatus(report.id, nextStatus)
                .onSuccess {
                    showStatus(if (nextStatus == "resolved") "Report marked resolved" else "Report reopened")
                    refreshAdminData()
                }
                .onFailure { showStatus(it.message ?: "Failed to update report status") }
            _adminActionBusy.value = false
        }
    }

    fun adminDeleteReport(report: AdminReportRecord) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.deleteReport(report.id)
                .onSuccess {
                    showStatus("Report deleted")
                    refreshAdminData()
                }
                .onFailure { showStatus(it.message ?: "Failed to delete report") }
            _adminActionBusy.value = false
        }
    }

    fun adminSetUserAffiliate(member: AdminMemberRecord, affiliate: Boolean, onDone: () -> Unit = {}) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.setUserAffiliate(member.userId, affiliate)
                .onSuccess {
                    showStatus(
                        if (affiliate) "@${member.username} is now a UChat Affiliate"
                        else "Affiliate status removed from @${member.username}"
                    )
                    refreshAdminData()
                    onDone()
                }
                .onFailure { showStatus(it.message ?: "Failed to update affiliate status") }
            _adminActionBusy.value = false
        }
    }

    fun adminReplyToReport(
        report: AdminReportRecord,
        senderUserId: String,
        senderLabel: String,
        messageText: String,
        markResolved: Boolean,
        onDone: (Result<String>) -> Unit = {}
    ) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            val result = repo.replyToReportAsSender(
                senderUserId = senderUserId,
                recipientUserId = report.reporterId,
                messageText = messageText,
                reportId = report.id,
                markResolved = markResolved
            )
            result.onSuccess {
                showStatus("Reply sent as $senderLabel to @${report.reporterUsername.ifBlank { "user" }}")
                refreshAdminData()
            }.onFailure {
                showStatus(it.message ?: "Failed to send reply")
            }
            _adminActionBusy.value = false
            onDone(result)
        }
    }

    fun adminSendWarningToReportedUser(
        report: AdminReportRecord,
        senderUserId: String,
        senderLabel: String,
        warningText: String,
        markResolved: Boolean,
        onDone: (Result<String>) -> Unit = {}
    ) {
        val repo = adminRepo ?: return
        val targetUid = report.targetUid?.trim().orEmpty()
        if (targetUid.isBlank()) {
            showStatus("No reported user target found on this report.")
            return
        }
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            val result = repo.replyToReportAsSender(
                senderUserId = senderUserId,
                recipientUserId = targetUid,
                messageText = warningText,
                reportId = report.id,
                markResolved = markResolved
            )
            result.onSuccess {
                showStatus("Warning sent as $senderLabel to @${report.targetUsername.orEmpty().ifBlank { "user" }}")
                refreshAdminData()
            }.onFailure {
                showStatus(it.message ?: "Failed to send warning")
            }
            _adminActionBusy.value = false
            onDone(result)
        }
    }

    fun adminReserveUsernames(
        rawUsernames: String,
        category: String,
        note: String,
        onDone: (Result<Int>) -> Unit = {}
    ) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        val parsedList = rawUsernames
            .split(",", "\n", " ", ";")
            .map { it.trim().removePrefix("@").lowercase() }
            .filter { it.isNotBlank() }
        viewModelScope.launch {
            _adminActionBusy.value = true
            val result = repo.reserveUsernames(parsedList, category, note)
            result.onSuccess { count ->
                showStatus("Reserved $count username(s) in Marketplace")
                refreshAdminData()
            }.onFailure {
                showStatus(it.message ?: "Failed to reserve username(s)")
            }
            _adminActionBusy.value = false
            onDone(result)
        }
    }

    fun adminReleaseReservedUsername(username: String) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.releaseReservedUsername(username)
                .onSuccess {
                    showStatus("@$username released back to public signup")
                    refreshAdminData()
                }
                .onFailure { showStatus(it.message ?: "Failed to release username") }
            _adminActionBusy.value = false
        }
    }

    fun adminTakeoverUsername(
        member: AdminMemberRecord,
        newUsername: String,
        category: String,
        note: String,
        reserveOld: Boolean,
        notifyUser: Boolean,
        noticeSenderUserId: String? = null,
        customNoticeText: String? = null,
        onDone: (Result<String>) -> Unit = {}
    ) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            val result = repo.takeoverUserUsername(
                targetUserId = member.userId,
                oldUsername = member.username,
                newUsername = newUsername,
                category = category,
                note = note,
                reserveOld = reserveOld,
                notifyUser = notifyUser,
                noticeSenderUserId = noticeSenderUserId,
                customNoticeText = customNoticeText
            )
            result.onSuccess { assigned ->
                showStatus("Reassigned @${member.username} → @$assigned")
                refreshAdminData()
            }.onFailure {
                showStatus(it.message ?: "Failed to take over username")
            }
            _adminActionBusy.value = false
            onDone(result)
        }
    }

    fun adminCreateTesterAccount(
        username: String,
        displayName: String,
        password: String,
        note: String = "",
        customApkUrl: String = "",
        onDone: (Result<AdminTesterAccount>) -> Unit = {}
    ) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            val result = repo.createTesterAccount(
                username = username,
                displayName = displayName,
                password = password,
                note = note,
                customApkUrl = customApkUrl
            )
            result.onSuccess { created ->
                showStatus("Test ID @${created.username} generated")
                refreshAdminData()
            }.onFailure {
                showStatus(it.message ?: "Failed to generate Test ID")
            }
            _adminActionBusy.value = false
            onDone(result)
        }
    }

    fun adminResetTesterDevice(tester: AdminTesterAccount) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.resetTesterDevice(tester.userId)
                .onSuccess {
                    showStatus("Device lock cleared for @${tester.username}. Next login binds a new phone.")
                    refreshAdminData()
                }
                .onFailure { showStatus(it.message ?: "Failed to reset device lock") }
            _adminActionBusy.value = false
        }
    }

    fun adminSetTesterRevoked(tester: AdminTesterAccount, revoked: Boolean) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.setTesterRevoked(tester.userId, revoked)
                .onSuccess {
                    showStatus(
                        if (revoked) "Revoked access for @${tester.username}"
                        else "Restored access for @${tester.username}"
                    )
                    refreshAdminData()
                }
                .onFailure { showStatus(it.message ?: "Failed to update Test ID status") }
            _adminActionBusy.value = false
        }
    }

    fun adminDeleteTesterAccount(tester: AdminTesterAccount) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.deleteTesterAccount(tester.userId)
                .onSuccess {
                    showStatus("Deleted Test ID @${tester.username}")
                    refreshAdminData()
                }
                .onFailure { showStatus(it.message ?: "Failed to delete Test ID") }
            _adminActionBusy.value = false
        }
    }

    fun adminSaveTesterApkRelease(
        downloadUrl: String,
        versionName: String,
        releaseNotes: String = "",
        onDone: (Result<TesterApkReleaseConfig>) -> Unit = {}
    ) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            val result = repo.saveTesterApkRelease(downloadUrl, versionName, releaseNotes)
            result.onSuccess { saved ->
                _testerApkReleaseState.value = saved
                showStatus("Exclusive Tester APK link saved")
                refreshAdminData()
            }.onFailure {
                showStatus(it.message ?: "Failed to save Tester APK link")
            }
            _adminActionBusy.value = false
            onDone(result)
        }
    }

    fun refreshSeasonalUi() {
        val repo = adminRepo ?: return
        viewModelScope.launch {
            repo.fetchChristmasBannerEnabled()
                .onSuccess { enabled ->
                    com.example.ui.theme.SeasonalUiManager.setChristmasHeaderEnabled(enabled)
                }
        }
    }

    fun adminSetChristmasBannerEnabled(enabled: Boolean) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        val previous = com.example.ui.theme.SeasonalUiManager.christmasHeaderEnabled.value
        com.example.ui.theme.SeasonalUiManager.setChristmasHeaderEnabled(enabled)
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.setChristmasBannerEnabled(enabled)
                .onSuccess { saved ->
                    com.example.ui.theme.SeasonalUiManager.setChristmasHeaderEnabled(saved)
                    showStatus(
                        if (saved) "Christmas animation turned ON for all devices"
                        else "Christmas animation turned OFF for all devices"
                    )
                }
                .onFailure { err ->
                    com.example.ui.theme.SeasonalUiManager.setChristmasHeaderEnabled(previous)
                    showStatus(err.message ?: "Run latest supabase_schema.sql to sync this toggle across devices")
                }
            _adminActionBusy.value = false
        }
    }

    fun refreshPublicUpdateRollout() {
        val repo = adminRepo ?: return
        viewModelScope.launch {
            repo.fetchPublicUpdateRollout()
                .onSuccess { rollout -> _publicRolloutState.value = rollout }
        }
    }

    fun adminPushUpdateForAll(
        buildNumber: Int,
        versionName: String,
        releaseNotes: String = ""
    ) {
        val repo = adminRepo ?: return
        if (_adminActionBusy.value) return
        viewModelScope.launch {
            _adminActionBusy.value = true
            repo.pushUpdateForAll(
                buildNumber = buildNumber,
                versionName = versionName,
                releaseNotes = releaseNotes
            ).onSuccess { saved ->
                _publicRolloutState.value = saved
                showStatus("Build #${saved.buildNumber} pushed to all UChat users!")
            }.onFailure { err ->
                showStatus(err.message ?: "Run supabase_update_rollout.sql in Supabase first")
            }
            _adminActionBusy.value = false
        }
    }

    fun startObservingStoriesIfNeeded() {
        val repo = storyRepo ?: return
        viewModelScope.launch {
            repo.observeActiveStories()
                .catch { /* Keep last good stories list */ }
                .collect { items ->
                    _storiesState.value = items
                }
        }
    }

    fun refreshStories() {
        val repo = storyRepo ?: return
        viewModelScope.launch {
            val latest = repo.fetchActiveStories()
            _storiesState.value = latest
        }
    }

    fun markStorySeen(storyId: String) {
        storyRepo?.markStorySeen(currentUserId, storyId)
    }

    fun publishStory(
        mediaUri: Uri,
        isVideo: Boolean,
        caption: String,
        overlays: List<StoryTextOverlay>,
        onSuccess: () -> Unit = {}
    ) {
        val repo = storyRepo ?: return
        if (_isStoryUploading.value) return
        val myProfile = (myProfileState.value as? UiState.Success)?.data
        val allowed = myProfile?.hasPrivilegedMessagingPerks() == true
        if (!allowed) {
            showStatus("Only UChat Admins and Affiliates can upload stories.")
            return
        }
        viewModelScope.launch {
            _isStoryUploading.value = true
            _storyUploadProgress.value = 0.05f
            repo.publishStory(
                authorId = currentUserId,
                mediaUri = mediaUri,
                isVideo = isVideo,
                caption = caption,
                overlays = overlays,
                onProgress = { p -> _storyUploadProgress.value = p }
            ).onSuccess { created ->
                _storiesState.update { current ->
                    (current.filterNot { it.id == created.id } + created).sortedBy { it.createdAtMs }
                }
                showStatus("Story shared!")
                onSuccess()
            }.onFailure { err ->
                showStatus(err.message ?: "Unable to share story right now.")
            }
            _isStoryUploading.value = false
            _storyUploadProgress.value = 0f
        }
    }

    fun deleteStory(story: StoryItem) {
        val repo = storyRepo ?: return
        val myProfile = (myProfileState.value as? UiState.Success)?.data
        val canDelete = story.authorId == currentUserId || myProfile?.isAdminAccount() == true
        if (!canDelete) return
        viewModelScope.launch {
            repo.deleteStory(story)
                .onSuccess {
                    _storiesState.update { list -> list.filterNot { it.id == story.id } }
                    showStatus("Story deleted.")
                }
                .onFailure { err ->
                    showStatus(err.message ?: "Could not delete story.")
                }
        }
    }
}
