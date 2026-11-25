package mega.privacy.android.feature.chat.room.info

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.call.CallCompositionChanges
import mega.privacy.android.domain.entity.call.CallNotificationType
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallChanges
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.ChatCallTermCodeType
import mega.privacy.android.domain.entity.chat.ChatPushNotificationMuteOption
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.chat.ChatScheduledMeeting
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.entity.meeting.UsersCallLimitReminders
import mega.privacy.android.domain.entity.statistics.EndCallForAll
import mega.privacy.android.domain.exception.chat.ResourceDoesNotExistChatException
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.call.AnswerChatCallUseCase
import mega.privacy.android.domain.usecase.call.HangChatCallUseCase
import mega.privacy.android.domain.usecase.call.StartCallUseCase
import mega.privacy.android.domain.usecase.call.StartChatCallNoRingingUseCase
import mega.privacy.android.domain.usecase.chat.EndCallUseCase
import mega.privacy.android.domain.usecase.chat.HoldChatCallUseCase
import mega.privacy.android.domain.usecase.chat.IsEphemeralPlusPlusUseCase
import mega.privacy.android.domain.usecase.chat.MonitorCallInChatUseCase
import mega.privacy.android.domain.usecase.chat.MonitorParticipatingInACallInOtherChatsUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.meeting.GetScheduledMeetingByChatUseCase
import mega.privacy.android.domain.usecase.meeting.IsScheduledMeetingPendingUseCase
import mega.privacy.android.domain.usecase.meeting.SendStatisticsMeetingsUseCase
import mega.privacy.android.domain.usecase.meeting.SetUsersCallLimitRemindersUseCase
import mega.privacy.android.domain.usecase.meeting.StartMeetingInWaitingRoomChatUseCase
import mega.privacy.android.feature.chat.meeting.call.isJoined
import mega.privacy.android.feature.chat.meeting.call.isStarted
import mega.privacy.android.feature.chat.room.info.model.CallAfterPermission
import mega.privacy.android.feature.chat.room.info.model.CallToOpen
import mega.privacy.android.domain.usecase.chat.ArchiveChatUseCase
import mega.privacy.android.domain.usecase.chat.BroadcastChatArchivedUseCase
import mega.privacy.android.domain.usecase.chat.ClearChatHistoryUseCase
import mega.privacy.android.domain.usecase.chat.CloseChatPreviewUseCase
import mega.privacy.android.domain.usecase.chat.GetChatMuteOptionListUseCase
import mega.privacy.android.domain.usecase.chat.GetCustomSubtitleListUseCase
import mega.privacy.android.domain.usecase.chat.GetOpenChatIdUseCase
import mega.privacy.android.domain.usecase.chat.InviteToChatUseCase
import mega.privacy.android.domain.usecase.chat.IsAnonymousModeUseCase
import mega.privacy.android.domain.usecase.chat.IsChatNotificationMuteUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomConnectedUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.MonitorLeavingChatUseCase
import mega.privacy.android.domain.usecase.chat.MonitorUserChatStatusByHandleUseCase
import mega.privacy.android.domain.usecase.chat.MuteChatNotificationForChatRoomsUseCase
import mega.privacy.android.domain.usecase.chat.OpenChatLinkUseCase
import mega.privacy.android.domain.usecase.chat.SetOpenChatIdUseCase
import mega.privacy.android.domain.usecase.chat.UnmuteChatNotificationUseCase
import mega.privacy.android.domain.usecase.chat.link.JoinPublicChatUseCase
import mega.privacy.android.domain.usecase.chat.link.MonitorJoiningChatUseCase
import mega.privacy.android.domain.usecase.contact.GetUserOnlineStatusByHandleUseCase
import mega.privacy.android.domain.usecase.contact.MonitorAllContactParticipantsInChatUseCase
import mega.privacy.android.domain.usecase.contact.MonitorHasAnyContactUseCase
import mega.privacy.android.domain.usecase.contact.MonitorUserLastGreenUpdatesUseCase
import mega.privacy.android.domain.usecase.contact.RequestUserLastGreenUseCase
import mega.privacy.android.domain.usecase.setting.MonitorUpdatePushNotificationSettingsUseCase
import mega.privacy.android.feature.chat.room.info.mapper.InviteParticipantResultMapper
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoMessage
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.android.feature.chat.room.info.model.ChatRoomMenuOption
import mega.privacy.android.feature.chat.room.info.model.ChatRoomUnavailableReason
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber

/**
 * Drives the state of the chat room itself: opens it, from a chat link if necessary, keeps its
 * details, the presence of the other user and its call up to date, and runs the toolbar and
 * call actions.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = ChatRoomInfoViewModel.Factory::class)
class ChatRoomInfoViewModel @AssistedInject constructor(
    private val getChatRoomUseCase: GetChatRoomUseCase,
    private val monitorChatRoomUpdatesUseCase: MonitorChatRoomUpdatesUseCase,
    private val openChatLinkUseCase: OpenChatLinkUseCase,
    private val joinPublicChatUseCase: JoinPublicChatUseCase,
    private val closeChatPreviewUseCase: CloseChatPreviewUseCase,
    private val monitorJoiningChatUseCase: MonitorJoiningChatUseCase,
    private val monitorLeavingChatUseCase: MonitorLeavingChatUseCase,
    private val isAnonymousModeUseCase: IsAnonymousModeUseCase,
    private val monitorChatRoomConnectedUseCase: MonitorChatRoomConnectedUseCase,
    private val isChatNotificationMuteUseCase: IsChatNotificationMuteUseCase,
    private val monitorUpdatePushNotificationSettingsUseCase: MonitorUpdatePushNotificationSettingsUseCase,
    private val getCustomSubtitleListUseCase: GetCustomSubtitleListUseCase,
    private val getUserOnlineStatusByHandleUseCase: GetUserOnlineStatusByHandleUseCase,
    private val monitorUserChatStatusByHandleUseCase: MonitorUserChatStatusByHandleUseCase,
    private val requestUserLastGreenUseCase: RequestUserLastGreenUseCase,
    private val monitorUserLastGreenUpdatesUseCase: MonitorUserLastGreenUpdatesUseCase,
    private val monitorHasAnyContactUseCase: MonitorHasAnyContactUseCase,
    private val monitorAllContactParticipantsInChatUseCase: MonitorAllContactParticipantsInChatUseCase,
    private val getChatMuteOptionListUseCase: GetChatMuteOptionListUseCase,
    private val muteChatNotificationForChatRoomsUseCase: MuteChatNotificationForChatRoomsUseCase,
    private val unmuteChatNotificationUseCase: UnmuteChatNotificationUseCase,
    private val inviteToChatUseCase: InviteToChatUseCase,
    private val inviteParticipantResultMapper: InviteParticipantResultMapper,
    private val clearChatHistoryUseCase: ClearChatHistoryUseCase,
    private val archiveChatUseCase: ArchiveChatUseCase,
    private val broadcastChatArchivedUseCase: BroadcastChatArchivedUseCase,
    private val monitorCallInChatUseCase: MonitorCallInChatUseCase,
    private val monitorParticipatingInACallInOtherChatsUseCase: MonitorParticipatingInACallInOtherChatsUseCase,
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
    private val getScheduledMeetingByChatUseCase: GetScheduledMeetingByChatUseCase,
    private val isScheduledMeetingPendingUseCase: IsScheduledMeetingPendingUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val setUsersCallLimitRemindersUseCase: SetUsersCallLimitRemindersUseCase,
    private val isEphemeralPlusPlusUseCase: IsEphemeralPlusPlusUseCase,
    private val startCallUseCase: StartCallUseCase,
    private val startChatCallNoRingingUseCase: StartChatCallNoRingingUseCase,
    private val startMeetingInWaitingRoomChatUseCase: StartMeetingInWaitingRoomChatUseCase,
    private val answerChatCallUseCase: AnswerChatCallUseCase,
    private val holdChatCallUseCase: HoldChatCallUseCase,
    private val hangChatCallUseCase: HangChatCallUseCase,
    private val endCallUseCase: EndCallUseCase,
    private val sendStatisticsMeetingsUseCase: SendStatisticsMeetingsUseCase,
    private val setOpenChatIdUseCase: SetOpenChatIdUseCase,
    private val getOpenChatIdUseCase: GetOpenChatIdUseCase,
    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val args: Args,
) : ViewModel() {

    /**
     * Creates a [ChatRoomInfoViewModel] for the chat room the destination was opened with.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param args the chat room to open.
         */
        fun create(args: Args): ChatRoomInfoViewModel
    }

    /**
     * Identifies the chat room to open.
     *
     * @property chatId Id of the chat room.
     * @property chatLink Chat link the chat room is opened from, if any.
     */
    data class Args(
        val chatId: Long,
        val chatLink: String?,
    ) {
        /**
         * Omits [chatLink] because the link grants access to the chat room and must not be
         * written to logs.
         */
        override fun toString() =
            "Args(chatId=$chatId, hasChatLink=${chatLink != null})"
    }

    private val chatId = args.chatId

    private val messageEventChannel =
        Channel<StateEventWithContent<ChatRoomInfoMessage>>(Channel.BUFFERED)
    private val closeEventChannel = Channel<StateEvent>(Channel.BUFFERED)
    private val openCallEventChannel = Channel<StateEventWithContent<CallToOpen>>(Channel.BUFFERED)
    private val openWaitingRoomEventChannel = Channel<StateEvent>(Channel.BUFFERED)
    private val paywallEventChannel = Channel<StateEvent>(Channel.BUFFERED)
    private val microphonePermissionDeniedEventChannel = Channel<StateEvent>(Channel.BUFFERED)
    private val requestCallPermissionsEventChannel = Channel<StateEvent>(Channel.BUFFERED)

    /*
     * The call action that waits for the result of the call permissions request. Only the main
     * thread reads and writes it.
     */
    private var pendingCall: CallAfterPermission? = null

    /*
     * Lazily started and never stopped, because opening a chat link must run only once for the
     * life of the view model, not each time the screen collects the state again.
     */
    private val roomState: StateFlow<RoomState> by lazy(LazyThreadSafetyMode.NONE) {
        monitorRoomState()
            .catch { Timber.e(it, "Failed to monitor the chat room") }
            .stateIn(viewModelScope, SharingStarted.Lazily, RoomState.Loading)
    }

    /*
     * Never stopped once started, so that a call limit reported by a call update is shown only
     * once, and not again when the screen collects the state again.
     */
    private val callInThisChat: StateFlow<ChatCall?> by lazy(LazyThreadSafetyMode.NONE) {
        monitorCallInChatUseCase(chatId)
            .onEach { call -> call?.let { handleCallLimitTermCode(it) } }
            .catch { Timber.e(it, "Failed to monitor the call of the chat room") }
            .stateIn(viewModelScope, SharingStarted.Lazily, null)
    }

    private val callsInOtherChats: StateFlow<List<ChatCall>> by lazy(LazyThreadSafetyMode.NONE) {
        monitorParticipatingInACallInOtherChatsUseCase(chatId)
            .catch { Timber.e(it, "Failed to monitor the calls in other chat rooms") }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    }

    private val scheduledMeeting: StateFlow<ChatScheduledMeeting?> by lazy(LazyThreadSafetyMode.NONE) {
        flow {
            emit(
                runCatchingCancellable { getScheduledMeetingByChatUseCase(chatId) }
                    .onFailure { Timber.e(it, "Failed to get the scheduled meeting") }
                    .getOrNull()
                    ?.firstOrNull { it.parentSchedId == INVALID_HANDLE }
            )
        }.stateIn(viewModelScope, SharingStarted.Lazily, null)
    }

    val uiState: StateFlow<ChatRoomInfoUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            roomState,
            monitorRoomDetails(),
            monitorCallDetails(),
            monitorEvents(),
        ) { roomState, details, callDetails, events ->
            when (roomState) {
                RoomState.Loading -> ChatRoomInfoUiState.Loading
                is RoomState.Unavailable -> ChatRoomInfoUiState.Unavailable(roomState.reason)
                is RoomState.Loaded -> buildData(roomState, details, callDetails, events)
            }
        }.catch { Timber.e(it, "Failed to build the chat room state") }
            .asUiStateFlow(viewModelScope, ChatRoomInfoUiState.Loading)
    }

    private fun buildData(
        roomState: RoomState.Loaded,
        details: RoomDetails,
        callDetails: CallDetails,
        events: Events,
    ): ChatRoomInfoUiState.Data {
        val chatRoom = roomState.chatRoom
        val isGroup = chatRoom.isGroup
        val call = callDetails.callInThisChat
        val myUserHandle = callDetails.myUserHandle
        val isOfflineMode = details.isOfflineModeEnabled && !details.isConnected
        return ChatRoomInfoUiState.Data(
            chatRoom = chatRoom,
            isJoining = roomState.isJoining,
            isLeaving = details.isLeaving,
            isAnonymousMode = details.isAnonymousMode,
            isConnected = details.isConnected,
            isOfflineMode = isOfflineMode,
            isNotificationMuted = details.isNotificationMuted,
            participantsCount = chatRoom.participantsCount(),
            customSubtitleList = details.customSubtitleList.takeIf { isGroup },
            userChatStatus = details.presence?.status.takeUnless { isGroup },
            userLastGreen = details.presence?.lastGreen.takeUnless { isGroup },
            hasAnyContact = details.hasAnyContact,
            allContactsParticipateInChat = details.allContactsParticipateInChat,
            menuOptions = menuOptions(
                chatRoom = chatRoom,
                isAvailable = !roomState.isJoining && !details.isLeaving
                        && (details.isConnected || isOfflineMode),
                isNotificationMuted = details.isNotificationMuted,
                hasCall = call != null,
            ),
            callInThisChat = call,
            callsInOtherChats = callDetails.callsInOtherChats.toImmutableList(),
            isScheduledMeetingPending = callDetails.isScheduledMeetingPending,
            scheduledMeetingId = callDetails.scheduledMeetingId,
            isParticipatingWithAnotherClient = myUserHandle != null
                    && call?.status == ChatCallStatus.UserNoPresent
                    && call.peerIdParticipants?.contains(myUserHandle) == true,
            isOneToOneCallBeingEnded = chatRoom.isOneToOneChat
                    && call?.changes?.contains(ChatCallChanges.CallComposition) == true
                    && call.callCompositionChange == CallCompositionChanges.Removed
                    && (call.peerIdCallCompositionChange == myUserHandle || call.numParticipants == 0),
            messageEvent = events.messageEvent,
            closeEvent = events.closeEvent,
            openCallEvent = events.openCallEvent,
            openWaitingRoomEvent = events.openWaitingRoomEvent,
            paywallEvent = events.paywallEvent,
            microphonePermissionDeniedEvent = events.microphonePermissionDeniedEvent,
            requestCallPermissionsEvent = events.requestCallPermissionsEvent,
        )
    }

    private fun monitorRoomState(): Flow<RoomState> = flow {
        val linkError = openChatLink()
        if (linkError != null) {
            emit(RoomState.Unavailable(linkError))
            return@flow
        }
        val joining = monitorJoiningChatUseCase(chatId)
            .catch {
                Timber.e(it, "Failed to monitor the joining state")
                emit(false)
            }
            .startWithNotInProgress()
            .distinctUntilChanged()
        emitAll(
            combine(joining, monitorChatRoom(joining)) { isJoining, chatRoom ->
                isJoining to chatRoom
            }.scan<Pair<Boolean, ChatRoom?>, RoomState>(RoomState.Loading) { previous, (isJoining, chatRoom) ->
                when {
                    chatRoom == null -> RoomState.Unavailable(ChatRoomUnavailableReason.ChatRoomNotFound)
                    else -> RoomState.Loaded(
                        chatRoom = chatRoom,
                        // The chat room stays a preview for a short time after the join
                        // completes, so the join is shown until the chat room updates.
                        isJoining = isJoining
                                || (previous is RoomState.Loaded && previous.isJoining && chatRoom.isPreview),
                    )
                }
            }
        )
    }

    private suspend fun openChatLink(): ChatRoomUnavailableReason? {
        val chatLink = args.chatLink?.takeIf { it.isNotBlank() } ?: return null
        return runCatchingCancellable {
            openChatLinkUseCase(chatLink = chatLink, chatId = chatId)
        }.fold(
            onSuccess = { null },
            onFailure = {
                Timber.e(it, "Failed to open the chat link")
                if (it is ResourceDoesNotExistChatException) {
                    ChatRoomUnavailableReason.InvalidChatLink
                } else {
                    ChatRoomUnavailableReason.ChatLinkError
                }
            },
        )
    }

    /**
     * Gets the chat room again each time a join completes, because joining changes the chat
     * room from a preview to a chat room the user participates in.
     */
    private fun monitorChatRoom(joining: Flow<Boolean>): Flow<ChatRoom?> = joining
        .withIndex()
        .filter { (index, isJoining) -> index == 0 || !isJoining }
        .flatMapLatest {
            flow {
                val chatRoom = runCatchingCancellable { getChatRoomUseCase(chatId) }
                    .onFailure { Timber.e(it, "Failed to get the chat room") }
                    .getOrNull()
                emit(chatRoom)
                if (chatRoom != null) {
                    emitAll(
                        monitorChatRoomUpdatesUseCase(chatId)
                            .catch { Timber.e(it, "Failed to monitor the chat room updates") }
                    )
                }
            }
        }

    private fun monitorLoadedChatRoom(): Flow<ChatRoom> =
        roomState.filterIsInstance<RoomState.Loaded>().map { it.chatRoom }

    private fun monitorRoomDetails(): Flow<RoomDetails> = combine(
        combine(
            monitorLeavingChatUseCase(chatId)
                .catch {
                    Timber.e(it, "Failed to monitor the leaving state")
                    emit(false)
                }
                .startWithNotInProgress(),
            isAnonymousMode(),
            monitorIsConnected(),
            monitorNotificationMute(),
            isOfflineModeEnabled(),
            ::RoomFlags,
        ),
        monitorCustomSubtitleList(),
        monitorPresence(),
        monitorHasAnyContact(),
        monitorAllContactParticipantsInChat(),
    ) { flags, customSubtitleList, presence, hasAnyContact, allContactsParticipateInChat ->
        RoomDetails(
            isLeaving = flags.isLeaving,
            isAnonymousMode = flags.isAnonymousMode,
            isConnected = flags.isConnected,
            isNotificationMuted = flags.isNotificationMuted,
            isOfflineModeEnabled = flags.isOfflineModeEnabled,
            customSubtitleList = customSubtitleList,
            presence = presence,
            hasAnyContact = hasAnyContact,
            allContactsParticipateInChat = allContactsParticipateInChat,
        )
    }

    /**
     * The joining and leaving states emit only when a join or a leave starts or ends, and never
     * when they are collected. Each state must start with false, because the chat room must
     * load when no join or leave occurs, as in the legacy chat room.
     */
    private fun Flow<Boolean>.startWithNotInProgress(): Flow<Boolean> = onStart { emit(false) }

    private fun isAnonymousMode(): Flow<Boolean> = flow {
        emit(
            runCatchingCancellable { isAnonymousModeUseCase() }
                .onFailure { Timber.e(it, "Failed to check the anonymous mode") }
                .getOrDefault(false)
        )
    }

    private fun isOfflineModeEnabled(): Flow<Boolean> = flow {
        emit(
            runCatchingCancellable { getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1) }
                .onFailure { Timber.e(it, "Failed to get the offline mode flag") }
                .getOrDefault(false)
        )
    }

    /**
     * Checks the connection again when the chat room changes between a preview and a joined
     * chat room, because the connection of a preview starts only after the chat link is opened.
     */
    private fun monitorIsConnected(): Flow<Boolean> = monitorLoadedChatRoom()
        .map { it.isPreview }
        .distinctUntilChanged()
        .flatMapLatest { monitorChatRoomConnectedUseCase(chatId) }
        .catch {
            Timber.e(it, "Failed to monitor the chat connection")
            emit(false)
        }
        .onStart { emit(false) }
        .distinctUntilChanged()

    private fun monitorNotificationMute(): Flow<Boolean> = flow {
        emit(Unit)
        emitAll(
            monitorUpdatePushNotificationSettingsUseCase()
                .filter { it }
                .map { }
        )
    }.map {
        runCatchingCancellable { isChatNotificationMuteUseCase(chatId) }
            .onFailure { Timber.e(it, "Failed to get the notification mute state") }
            .getOrDefault(false)
    }.catch { Timber.e(it, "Failed to monitor the notification settings") }

    private fun monitorCustomSubtitleList(): Flow<ImmutableList<String>?> =
        monitorLoadedChatRoom()
            .map { chatRoom ->
                chatRoom.takeIf { !it.isPreview && it.isGroup && it.hasCustomTitle }
                    ?.let { it.title to it.peerHandlesList }
            }
            .distinctUntilChanged()
            .mapLatest { key ->
                key?.let { (_, peerHandles) ->
                    runCatchingCancellable { getCustomSubtitleListUseCase(chatId, peerHandles) }
                        .onFailure { Timber.w(it, "Failed to get the custom subtitle list") }
                        .getOrNull()
                        ?.toImmutableList()
                }
            }
            .onStart { emit(null) }

    private fun monitorPresence(): Flow<Presence?> = monitorLoadedChatRoom()
        .map { chatRoom -> chatRoom.takeUnless { it.isGroup }?.peerHandlesList?.firstOrNull() }
        .distinctUntilChanged()
        .flatMapLatest { userHandle ->
            if (userHandle == null) flowOf(null) else monitorPresence(userHandle)
        }
        .catch { Timber.e(it, "Failed to monitor the presence of the contact") }
        .onStart { emit(null) }

    private fun monitorPresence(userHandle: Long): Flow<Presence> = combine(
        flow {
            runCatchingCancellable { getUserOnlineStatusByHandleUseCase(userHandle) }
                .onSuccess { emit(it) }
                .onFailure { Timber.e(it, "Failed to get the status of the contact") }
            emitAll(monitorUserChatStatusByHandleUseCase(userHandle))
        }.onEach { status ->
            if (status != UserChatStatus.Online) {
                // The last green time is only received after a request.
                runCatchingCancellable { requestUserLastGreenUseCase(userHandle) }
                    .onFailure { Timber.e(it, "Failed to request the last green time") }
            }
        },
        monitorUserLastGreenUpdatesUseCase(userHandle)
            .map<Int, Int?> { it }
            .onStart { emit(null) },
    ) { status, lastGreen ->
        Presence(
            status = status,
            lastGreen = lastGreen.takeUnless { status == UserChatStatus.Online },
        )
    }

    private fun monitorHasAnyContact(): Flow<Boolean> = monitorHasAnyContactUseCase()
        .catch {
            Timber.e(it, "Failed to monitor the contacts")
            emit(false)
        }

    private fun monitorAllContactParticipantsInChat(): Flow<Boolean> = monitorLoadedChatRoom()
        .map { chatRoom -> chatRoom.peerHandlesList.takeIf { chatRoom.isGroup } }
        .distinctUntilChanged()
        .flatMapLatest { peerHandles ->
            if (peerHandles == null) {
                flowOf(false)
            } else {
                monitorAllContactParticipantsInChatUseCase(peerHandles)
            }
        }
        .catch { Timber.e(it, "Failed to monitor the contacts in the chat room") }
        .onStart { emit(false) }

    private fun monitorCallDetails(): Flow<CallDetails> = combine(
        callInThisChat,
        callsInOtherChats,
        scheduledMeeting,
        flow {
            emit(
                runCatchingCancellable { getMyUserHandleUseCase() }
                    .onFailure { Timber.e(it, "Failed to get the user handle") }
                    .getOrNull()
            )
        },
    ) { callInThisChat, callsInOtherChats, scheduledMeeting, myUserHandle ->
        CallDetails(
            callInThisChat = callInThisChat,
            callsInOtherChats = callsInOtherChats,
            isScheduledMeetingPending = scheduledMeeting?.let { isScheduledMeetingPendingUseCase(it) } == true,
            scheduledMeetingId = scheduledMeeting?.schedId,
            myUserHandle = myUserHandle,
        )
    }

    private fun monitorEvents(): Flow<Events> = combine(
        messageEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        closeEventChannel.receiveAsFlow().onStart { emit(consumed) },
        openCallEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        openWaitingRoomEventChannel.receiveAsFlow().onStart { emit(consumed) },
        combine(
            paywallEventChannel.receiveAsFlow().onStart { emit(consumed) },
            microphonePermissionDeniedEventChannel.receiveAsFlow().onStart { emit(consumed) },
            requestCallPermissionsEventChannel.receiveAsFlow().onStart { emit(consumed) },
            ::CallEvents,
        ),
    ) { messageEvent, closeEvent, openCallEvent, openWaitingRoomEvent, callEvents ->
        Events(
            messageEvent = messageEvent,
            closeEvent = closeEvent,
            openCallEvent = openCallEvent,
            openWaitingRoomEvent = openWaitingRoomEvent,
            paywallEvent = callEvents.paywallEvent,
            microphonePermissionDeniedEvent = callEvents.microphonePermissionDeniedEvent,
            requestCallPermissionsEvent = callEvents.requestCallPermissionsEvent,
        )
    }

    /**
     * A term code is meaningful only when the SFU ends the participation of the user in the
     * call, or when it reports a limit as an SFU error in a generic notification while the call
     * continues.
     */
    private suspend fun handleCallLimitTermCode(call: ChatCall) {
        val reportsTermCode = call.status == ChatCallStatus.TerminatingUserParticipation
                || (call.changes?.contains(ChatCallChanges.GenericNotification) == true
                && call.notificationType == CallNotificationType.SFUError)
        if (!reportsTermCode) return

        if (call.termCode == ChatCallTermCodeType.TooManyParticipants) {
            messageEventChannel.send(triggered(ChatRoomInfoMessage.TooManyParticipants))
        }
    }

    private suspend fun setUsersCallLimitReminder(reminder: UsersCallLimitReminders) {
        runCatchingCancellable { setUsersCallLimitRemindersUseCase(reminder) }
            .onFailure { Timber.e(it, "Failed to set the users call limit reminder") }
    }

    private fun ChatRoom.participantsCount(): Long? {
        if (!isGroup) return null
        val hasReadPermission = ownPrivilege != ChatRoomPermission.Unknown
                && ownPrivilege != ChatRoomPermission.Removed
        return peerCount + if (hasReadPermission) 1 else 0
    }

    private fun menuOptions(
        chatRoom: ChatRoom,
        isAvailable: Boolean,
        isNotificationMuted: Boolean,
        hasCall: Boolean,
    ): ImmutableList<ChatRoomMenuOption> = buildList {
        if (!isAvailable || chatRoom.isPreview) return@buildList
        with(chatRoom) {
            val isModerator = ownPrivilege == ChatRoomPermission.Moderator
            val isReadOnly = ownPrivilege == ChatRoomPermission.ReadOnly
            val canWrite = isModerator || ownPrivilege == ChatRoomPermission.Standard

            if (canWrite && !isNoteToSelf) {
                add(ChatRoomMenuOption.AudioCall(enabled = !hasCall && (!isWaitingRoom || isModerator)))
                if (!isGroup) {
                    add(ChatRoomMenuOption.VideoCall(enabled = !hasCall))
                }
            }
            if (!isNoteToSelf && isGroup && (isModerator || isActive && isOpenInvite)) {
                add(ChatRoomMenuOption.AddParticipants)
            }
            if (isNoteToSelf || isGroup || !isReadOnly) {
                add(ChatRoomMenuOption.Info)
            }
            if (isNoteToSelf || (isGroup && isModerator) || (!isGroup && !isReadOnly)) {
                add(ChatRoomMenuOption.ClearHistory)
            }
            add(if (isArchived) ChatRoomMenuOption.Unarchive else ChatRoomMenuOption.Archive)
            if (!isNoteToSelf && isModerator && (isGroup || isMeeting) && hasCall) {
                add(ChatRoomMenuOption.EndCallForAll)
            }
            if (!isNoteToSelf && ((isGroup && isActive) || (!isGroup && isModerator))) {
                add(if (isNotificationMuted) ChatRoomMenuOption.Unmute else ChatRoomMenuOption.Mute)
            }
        }
    }.toImmutableList()

    /**
     * Marks the chat room as the open chat while it is shown, so that new messages in it do not
     * show a notification.
     */
    fun onChatShown() {
        setOpenChatIdUseCase(chatId)
    }

    /**
     * Clears the open chat when the chat room is not shown, so that new messages in it show a
     * notification again. The open chat is cleared only if it is still this chat room, because
     * when one chat room replaces another, the new chat room can be shown before the old chat
     * room is hidden.
     */
    fun onChatHidden() {
        if (getOpenChatIdUseCase() == chatId) {
            setOpenChatIdUseCase(null)
        }
    }

    /**
     * Joins the chat room that is previewed from a chat link. A user without a session does not
     * join, because that user must log in first, and the chat room does not support the log in yet.
     */
    fun onJoinChat() {
        viewModelScope.launch {
            if (isAnonymousMode().first()) return@launch
            runCatchingCancellable { joinPublicChatUseCase(chatId) }
                .onFailure { Timber.e(it, "Failed to join the chat room") }
        }
    }

    /**
     * The mute periods that the user can select for the chat room.
     */
    fun muteOptions(): List<ChatPushNotificationMuteOption> =
        runCatching { getChatMuteOptionListUseCase() }
            .onFailure { Timber.e(it, "Failed to get the mute options") }
            .getOrDefault(emptyList())

    /**
     * Mutes the notifications of the chat room.
     *
     * @param option How long the notifications stay muted.
     */
    fun onMute(option: ChatPushNotificationMuteOption) {
        viewModelScope.launch {
            runCatchingCancellable { muteChatNotificationForChatRoomsUseCase(listOf(chatId), option) }
                .onSuccess { messageEventChannel.send(triggered(ChatRoomInfoMessage.MuteResult(option))) }
                .onFailure { Timber.e(it, "Failed to mute the chat room") }
        }
    }

    /**
     * Unmutes the notifications of the chat room.
     */
    fun onUnmute() {
        viewModelScope.launch {
            runCatchingCancellable { unmuteChatNotificationUseCase(chatId) }
                .onSuccess {
                    messageEventChannel.send(
                        triggered(ChatRoomInfoMessage.MuteResult(ChatPushNotificationMuteOption.Unmute))
                    )
                }
                .onFailure { Timber.e(it, "Failed to unmute the chat room") }
        }
    }

    /**
     * Invites contacts to the chat room.
     *
     * @param contactEmails Emails of the contacts to invite.
     */
    fun onInviteContacts(contactEmails: List<String>) {
        viewModelScope.launch {
            runCatchingCancellable { inviteToChatUseCase(chatId, contactEmails) }
                .onSuccess { results ->
                    messageEventChannel.send(
                        triggered(ChatRoomInfoMessage.InviteResult(inviteParticipantResultMapper(results)))
                    )
                }
                .onFailure { Timber.e(it, "Failed to invite the contacts") }
        }
    }

    /**
     * Deletes all the messages of the chat room.
     */
    fun onClearHistory() {
        viewModelScope.launch {
            val message = runCatchingCancellable { clearChatHistoryUseCase(chatId) }
                .onFailure { Timber.e(it, "Failed to clear the chat history") }
                .fold(
                    onSuccess = { ChatRoomInfoMessage.HistoryCleared },
                    onFailure = { ChatRoomInfoMessage.ClearHistoryFailed },
                )
            messageEventChannel.send(triggered(message))
        }
    }

    /**
     * Moves the chat room to the archive and closes it.
     *
     * @param title Title of the chat room as the screen shows it. The screen supplies it,
     * because the title of the note to self chat is a localised string.
     */
    fun onArchive(title: String) {
        viewModelScope.launch {
            runCatchingCancellable { archiveChatUseCase(chatId, true) }
                .onSuccess {
                    runCatchingCancellable { broadcastChatArchivedUseCase(title) }
                        .onFailure { Timber.e(it, "Failed to broadcast the archived chat room") }
                    closeEventChannel.send(triggered)
                }
                .onFailure {
                    Timber.e(it, "Failed to archive the chat room")
                    messageEventChannel.send(triggered(ChatRoomInfoMessage.ArchiveFailed))
                }
        }
    }

    /**
     * Moves the chat room out of the archive.
     */
    fun onUnarchive() {
        viewModelScope.launch {
            val message = runCatchingCancellable { archiveChatUseCase(chatId, false) }
                .onFailure { Timber.e(it, "Failed to unarchive the chat room") }
                .fold(
                    onSuccess = { ChatRoomInfoMessage.Unarchived },
                    onFailure = { ChatRoomInfoMessage.UnarchiveFailed },
                )
            messageEventChannel.send(triggered(message))
        }
    }

    /**
     * Asks the screen to request the call permissions for a call action. A PayWall account sees
     * the paywall instead, before the permission request, as in the legacy chat room.
     *
     * @param call The call action that runs when the user grants the call permissions.
     */
    fun onCallRequested(call: CallAfterPermission) {
        if (isBlockedByPaywall()) return
        pendingCall = call
        requestCallPermissionsEventChannel.trySend(triggered)
    }

    /**
     * Runs the call action of [onCallRequested] when the user granted the microphone permission,
     * or shows that the permission is denied. The storage state is checked again, because it can
     * change to PayWall while the permission request is open.
     *
     * @param isMicrophoneGranted True when the user granted the microphone permission.
     */
    fun onCallPermissionsResult(isMicrophoneGranted: Boolean) {
        val call = pendingCall ?: return
        pendingCall = null
        if (!isMicrophoneGranted) {
            microphonePermissionDeniedEventChannel.trySend(triggered)
            return
        }
        if (isBlockedByPaywall()) return
        when (call) {
            CallAfterPermission.AudioCall -> startCall(isVideo = false)
            CallAfterPermission.VideoCall -> startCall(isVideo = true)
            CallAfterPermission.StartOrJoinMeeting -> startOrJoinMeeting()
            CallAfterPermission.AnswerCall -> viewModelScope.launch { answerCall() }
            CallAfterPermission.HoldAndAnswerCall -> holdAndAnswerCall()
            CallAfterPermission.EndAndAnswerCall -> endAndAnswerCall()
        }
    }

    private fun startCall(isVideo: Boolean) {
        viewModelScope.launch {
            setUsersCallLimitReminder(UsersCallLimitReminders.Enabled)
            runCatchingCancellable { startCallUseCase(chatId = chatId, audio = true, video = isVideo) }
                .onSuccess { call -> call?.let { openCall(it, isAnswer = false) } }
                .onFailure { Timber.e(it, "Failed to start the call") }
        }
    }

    /**
     * Joins the meeting of the chat room when it has started, or starts it otherwise. A
     * participant who is not a host goes to the waiting room of a meeting with a waiting room.
     */
    private fun startOrJoinMeeting() {
        val chatRoom = (roomState.value as? RoomState.Loaded)?.chatRoom ?: return
        val isStarted = callInThisChat.value?.status?.isStarted == true
        val isHost = chatRoom.ownPrivilege == ChatRoomPermission.Moderator
        viewModelScope.launch {
            setUsersCallLimitReminder(UsersCallLimitReminders.Enabled)
            when {
                chatRoom.isWaitingRoom && !isHost -> openWaitingRoomEventChannel.send(triggered)
                isStarted -> answerCall()
                chatRoom.isWaitingRoom -> startMeetingInWaitingRoom()
                else -> startMeeting()
            }
        }
    }

    private suspend fun startMeetingInWaitingRoom() {
        runCatchingCancellable {
            startMeetingInWaitingRoomChatUseCase(
                chatId = chatId,
                schedIdWr = scheduledMeeting.value?.schedId ?: INVALID_HANDLE,
                enabledVideo = false,
                enabledAudio = true,
            )
        }.onSuccess { call -> call?.let { openCall(it, isAnswer = false) } }
            .onFailure { Timber.e(it, "Failed to start the meeting in the waiting room") }
    }

    private suspend fun startMeeting() {
        runCatchingCancellable {
            startChatCallNoRingingUseCase(
                chatId = chatId,
                schedId = requireNotNull(scheduledMeeting.value) { "No scheduled meeting" }.schedId,
                enabledVideo = false,
                enabledAudio = true,
            )
        }.onSuccess { call -> call?.let { openCall(it, isAnswer = false) } }
            .onFailure { Timber.e(it, "Failed to start the meeting") }
    }

    /**
     * Puts the call the user is in, in another chat room, on hold, then answers the call of
     * this chat room.
     */
    private fun holdAndAnswerCall() {
        viewModelScope.launch {
            val callToHold = callsInOtherChats.value.find { it.status?.isJoined == true }
            if (callToHold == null || callToHold.isOnHold) {
                answerCall()
                return@launch
            }
            runCatchingCancellable { holdChatCallUseCase(chatId = callToHold.chatId, setOnHold = true) }
                .onSuccess { answerCall() }
                .onFailure { Timber.e(it, "Failed to put the call on hold") }
        }
    }

    /**
     * Ends the call the user is in, in another chat room, then answers the call of this chat
     * room.
     */
    private fun endAndAnswerCall() {
        viewModelScope.launch {
            val callToEnd = callsInOtherChats.value
                .find { it.status?.isJoined == true && !it.isOnHold }
            if (callToEnd == null) {
                answerCall()
                return@launch
            }
            runCatchingCancellable { hangChatCallUseCase(callToEnd.callId) }
                .onSuccess { answerCall() }
                .onFailure { Timber.e(it, "Failed to end the call") }
        }
    }

    private suspend fun answerCall() {
        setUsersCallLimitReminder(UsersCallLimitReminders.Enabled)
        runCatchingCancellable { answerChatCallUseCase(chatId = chatId, video = false, audio = true) }
            .onSuccess { call -> call?.let { openCall(it, isAnswer = true) } }
            .onFailure { Timber.w(it, "Failed to answer the call") }
    }

    /**
     * A PayWall account is blocked until the user frees storage or upgrades, so it must not start
     * or join a call. When the account is PayWall, the screen shows the paywall.
     */
    private fun isBlockedByPaywall(): Boolean {
        val isPaywall = runCatching {
            monitorStorageStateEventUseCase().value.storageState == StorageState.PayWall
        }.onFailure { Timber.e(it, "Failed to get the storage state") }
            .getOrDefault(false)
        if (isPaywall) paywallEventChannel.trySend(triggered)
        return isPaywall
    }

    private suspend fun openCall(call: ChatCall, isAnswer: Boolean) {
        val isGuest = runCatchingCancellable { isEphemeralPlusPlusUseCase() }
            .onFailure { Timber.e(it, "Failed to check the ephemeral account") }
            .getOrDefault(false)
        openCallEventChannel.send(
            triggered(
                CallToOpen(
                    chatId = call.chatId,
                    callId = call.callId,
                    hasLocalVideo = call.hasLocalVideo,
                    isOutgoing = call.isOutgoing,
                    isAnswer = isAnswer,
                    isGuest = isGuest,
                )
            )
        )
    }

    /**
     * Ends the call of the chat room for all the participants.
     */
    fun onEndCallForAll() {
        viewModelScope.launch {
            runCatchingCancellable {
                endCallUseCase(chatId)
                sendStatisticsMeetingsUseCase(EndCallForAll())
            }.onFailure { Timber.e(it, "Failed to end the call for all") }
        }
    }

    /**
     * Clears the open call event once the screen has opened the call.
     */
    fun onOpenCallEventConsumed() {
        openCallEventChannel.trySend(consumed())
    }

    /**
     * Clears the open waiting room event once the screen has opened the waiting room.
     */
    fun onOpenWaitingRoomEventConsumed() {
        openWaitingRoomEventChannel.trySend(consumed)
    }

    /**
     * Clears the paywall event once the screen has opened the paywall.
     */
    fun onPaywallEventConsumed() {
        paywallEventChannel.trySend(consumed)
    }

    /**
     * Clears the microphone permission denied event once the screen has shown it.
     */
    fun onMicrophonePermissionDeniedEventConsumed() {
        microphonePermissionDeniedEventChannel.trySend(consumed)
    }

    /**
     * Clears the request call permissions event once the screen has requested the permissions.
     */
    fun onRequestCallPermissionsEventConsumed() {
        requestCallPermissionsEventChannel.trySend(consumed)
    }

    /**
     * Clears the message event once the screen has shown it.
     */
    fun onMessageEventConsumed() {
        messageEventChannel.trySend(consumed())
    }

    /**
     * Clears the close event once the screen has closed.
     */
    fun onCloseEventConsumed() {
        closeEventChannel.trySend(consumed)
    }

    override fun onCleared() {
        val isPreview = (roomState.value as? RoomState.Loaded)?.chatRoom?.isPreview == true
        if (isPreview) {
            // The view model scope is already cancelled, and the preview must be closed so that
            // the chat room is not kept open after the user leaves it.
            applicationScope.launch {
                runCatchingCancellable { closeChatPreviewUseCase(chatId) }
                    .onFailure { Timber.e(it, "Failed to close the chat preview") }
            }
        }
        super.onCleared()
    }

    private sealed interface RoomState {
        data object Loading : RoomState
        data class Unavailable(val reason: ChatRoomUnavailableReason) : RoomState
        data class Loaded(val chatRoom: ChatRoom, val isJoining: Boolean) : RoomState
    }

    private data class RoomFlags(
        val isLeaving: Boolean,
        val isAnonymousMode: Boolean,
        val isConnected: Boolean,
        val isNotificationMuted: Boolean,
        val isOfflineModeEnabled: Boolean,
    )

    private data class RoomDetails(
        val isLeaving: Boolean,
        val isAnonymousMode: Boolean,
        val isConnected: Boolean,
        val isNotificationMuted: Boolean,
        val isOfflineModeEnabled: Boolean,
        val customSubtitleList: ImmutableList<String>?,
        val presence: Presence?,
        val hasAnyContact: Boolean,
        val allContactsParticipateInChat: Boolean,
    )

    private data class Presence(val status: UserChatStatus, val lastGreen: Int?)

    private data class CallDetails(
        val callInThisChat: ChatCall?,
        val callsInOtherChats: List<ChatCall>,
        val isScheduledMeetingPending: Boolean,
        val scheduledMeetingId: Long?,
        val myUserHandle: Long?,
    )

    private data class Events(
        val messageEvent: StateEventWithContent<ChatRoomInfoMessage>,
        val closeEvent: StateEvent,
        val openCallEvent: StateEventWithContent<CallToOpen>,
        val openWaitingRoomEvent: StateEvent,
        val paywallEvent: StateEvent,
        val microphonePermissionDeniedEvent: StateEvent,
        val requestCallPermissionsEvent: StateEvent,
    )

    private data class CallEvents(
        val paywallEvent: StateEvent,
        val microphonePermissionDeniedEvent: StateEvent,
        val requestCallPermissionsEvent: StateEvent,
    )

    private companion object {
        const val INVALID_HANDLE = -1L
    }
}
