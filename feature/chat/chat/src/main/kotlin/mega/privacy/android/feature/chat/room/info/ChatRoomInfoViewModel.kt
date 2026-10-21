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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.ChatConnectionStatus
import mega.privacy.android.domain.entity.chat.ChatPushNotificationMuteOption
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.exception.chat.ResourceDoesNotExistChatException
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.call.IsChatStatusConnectedForCallUseCase
import mega.privacy.android.domain.usecase.chat.ArchiveChatUseCase
import mega.privacy.android.domain.usecase.chat.BroadcastChatArchivedUseCase
import mega.privacy.android.domain.usecase.chat.ClearChatHistoryUseCase
import mega.privacy.android.domain.usecase.chat.CloseChatPreviewUseCase
import mega.privacy.android.domain.usecase.chat.GetCustomSubtitleListUseCase
import mega.privacy.android.domain.usecase.chat.InviteToChatUseCase
import mega.privacy.android.domain.usecase.chat.IsAnonymousModeUseCase
import mega.privacy.android.domain.usecase.chat.IsChatNotificationMuteUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatConnectionStateUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.MonitorLeavingChatUseCase
import mega.privacy.android.domain.usecase.chat.MonitorUserChatStatusByHandleUseCase
import mega.privacy.android.domain.usecase.chat.MuteChatNotificationForChatRoomsUseCase
import mega.privacy.android.domain.usecase.chat.OpenChatLinkUseCase
import mega.privacy.android.domain.usecase.chat.UnmuteChatNotificationUseCase
import mega.privacy.android.domain.usecase.chat.link.JoinPublicChatUseCase
import mega.privacy.android.domain.usecase.chat.link.MonitorJoiningChatUseCase
import mega.privacy.android.domain.usecase.contact.GetUserOnlineStatusByHandleUseCase
import mega.privacy.android.domain.usecase.contact.MonitorAllContactParticipantsInChatUseCase
import mega.privacy.android.domain.usecase.contact.MonitorHasAnyContactUseCase
import mega.privacy.android.domain.usecase.contact.MonitorUserLastGreenUpdatesUseCase
import mega.privacy.android.domain.usecase.contact.RequestUserLastGreenUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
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
 * details and the presence of the other user up to date, and runs the toolbar actions.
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
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val monitorChatConnectionStateUseCase: MonitorChatConnectionStateUseCase,
    private val isChatStatusConnectedForCallUseCase: IsChatStatusConnectedForCallUseCase,
    private val isChatNotificationMuteUseCase: IsChatNotificationMuteUseCase,
    private val monitorUpdatePushNotificationSettingsUseCase: MonitorUpdatePushNotificationSettingsUseCase,
    private val getCustomSubtitleListUseCase: GetCustomSubtitleListUseCase,
    private val getUserOnlineStatusByHandleUseCase: GetUserOnlineStatusByHandleUseCase,
    private val monitorUserChatStatusByHandleUseCase: MonitorUserChatStatusByHandleUseCase,
    private val requestUserLastGreenUseCase: RequestUserLastGreenUseCase,
    private val monitorUserLastGreenUpdatesUseCase: MonitorUserLastGreenUpdatesUseCase,
    private val monitorHasAnyContactUseCase: MonitorHasAnyContactUseCase,
    private val monitorAllContactParticipantsInChatUseCase: MonitorAllContactParticipantsInChatUseCase,
    private val muteChatNotificationForChatRoomsUseCase: MuteChatNotificationForChatRoomsUseCase,
    private val unmuteChatNotificationUseCase: UnmuteChatNotificationUseCase,
    private val inviteToChatUseCase: InviteToChatUseCase,
    private val inviteParticipantResultMapper: InviteParticipantResultMapper,
    private val clearChatHistoryUseCase: ClearChatHistoryUseCase,
    private val archiveChatUseCase: ArchiveChatUseCase,
    private val broadcastChatArchivedUseCase: BroadcastChatArchivedUseCase,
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
     * @property requireJoin True when the user must join the chat room of [chatLink], not only
     * preview it.
     */
    data class Args(
        val chatId: Long,
        val chatLink: String?,
        val requireJoin: Boolean,
    ) {
        /**
         * Omits [chatLink] because the link grants access to the chat room and must not be
         * written to logs.
         */
        override fun toString() =
            "Args(chatId=$chatId, hasChatLink=${chatLink != null}, requireJoin=$requireJoin)"
    }

    private val chatId = args.chatId

    private val messageEventChannel =
        Channel<StateEventWithContent<ChatRoomInfoMessage>>(Channel.BUFFERED)
    private val closeEventChannel = Channel<StateEvent>(Channel.BUFFERED)

    /*
     * Lazily started and never stopped, because opening a chat link must run only once for the
     * life of the view model, not each time the screen collects the state again.
     */
    private val roomState: StateFlow<RoomState> by lazy(LazyThreadSafetyMode.NONE) {
        monitorRoomState()
            .catch { Timber.e(it, "Failed to monitor the chat room") }
            .stateIn(viewModelScope, SharingStarted.Lazily, RoomState.Loading)
    }

    val uiState: StateFlow<ChatRoomInfoUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            roomState,
            monitorRoomDetails(),
            monitorEvents(),
        ) { roomState, details, events ->
            when (roomState) {
                RoomState.Loading -> ChatRoomInfoUiState.Loading
                is RoomState.Unavailable -> ChatRoomInfoUiState.Unavailable(roomState.reason)
                is RoomState.Loaded -> buildData(roomState, details, events)
            }
        }.catch { Timber.e(it, "Failed to build the chat room state") }
            .asUiStateFlow(viewModelScope, ChatRoomInfoUiState.Loading)
    }

    private fun buildData(
        roomState: RoomState.Loaded,
        details: RoomDetails,
        events: Events,
    ): ChatRoomInfoUiState.Data {
        val chatRoom = roomState.chatRoom
        val isGroup = chatRoom.isGroup
        return ChatRoomInfoUiState.Data(
            chatRoom = chatRoom,
            isJoining = roomState.isJoining,
            isLeaving = details.isLeaving,
            isAnonymousMode = details.isAnonymousMode,
            isConnected = details.isConnected,
            isNotificationMuted = details.isNotificationMuted,
            participantsCount = chatRoom.participantsCount(),
            customSubtitleList = details.customSubtitleList.takeIf { isGroup },
            userChatStatus = details.presence?.status.takeUnless { isGroup },
            userLastGreen = details.presence?.lastGreen.takeUnless { isGroup },
            hasAnyContact = details.hasAnyContact,
            allContactsParticipateInChat = details.allContactsParticipateInChat,
            menuOptions = menuOptions(
                chatRoom = chatRoom,
                isAvailable = !roomState.isJoining && !details.isLeaving && details.isConnected,
                isNotificationMuted = details.isNotificationMuted,
            ),
            messageEvent = events.messageEvent,
            closeEvent = events.closeEvent,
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
            openChatLinkUseCase(chatLink = chatLink, chatId = chatId, requireJoin = args.requireJoin)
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
                },
            isAnonymousMode(),
            monitorIsConnected(),
            monitorNotificationMute(),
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
            customSubtitleList = customSubtitleList,
            presence = presence,
            hasAnyContact = hasAnyContact,
            allContactsParticipateInChat = allContactsParticipateInChat,
        )
    }

    private fun isAnonymousMode(): Flow<Boolean> = flow {
        emit(
            runCatchingCancellable { isAnonymousModeUseCase() }
                .onFailure { Timber.e(it, "Failed to check the anonymous mode") }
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
        .flatMapLatest {
            merge(
                monitorConnectivityUseCase().map { isOnline -> isOnline && isChatConnected() },
                monitorChatConnectionStateUseCase()
                    .filter { it.chatId == chatId }
                    .map { it.chatConnectionStatus == ChatConnectionStatus.Online && isChatConnected() },
            ).onStart { emit(isChatConnected()) }
        }
        .catch {
            Timber.e(it, "Failed to monitor the chat connection")
            emit(false)
        }
        .onStart { emit(false) }
        .distinctUntilChanged()

    private suspend fun isChatConnected() =
        runCatchingCancellable { isChatStatusConnectedForCallUseCase(chatId = chatId) }
            .onFailure { Timber.e(it, "Failed to get the chat connection state") }
            .getOrDefault(false)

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

    private fun monitorEvents(): Flow<Events> = combine(
        messageEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        closeEventChannel.receiveAsFlow().onStart { emit(consumed) },
        ::Events,
    )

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
    ): ImmutableList<ChatRoomMenuOption> = buildList {
        if (!isAvailable || chatRoom.isPreview) return@buildList
        with(chatRoom) {
            val isModerator = ownPrivilege == ChatRoomPermission.Moderator
            val isReadOnly = ownPrivilege == ChatRoomPermission.ReadOnly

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
            if (!isNoteToSelf && ((isGroup && isActive) || (!isGroup && isModerator))) {
                add(if (isNotificationMuted) ChatRoomMenuOption.Unmute else ChatRoomMenuOption.Mute)
            }
        }
    }.toImmutableList()

    /**
     * Joins the chat room that is previewed from a chat link.
     */
    fun onJoinChat() {
        viewModelScope.launch {
            runCatchingCancellable { joinPublicChatUseCase(chatId) }
                .onFailure { Timber.e(it, "Failed to join the chat room") }
        }
    }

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
    )

    private data class RoomDetails(
        val isLeaving: Boolean,
        val isAnonymousMode: Boolean,
        val isConnected: Boolean,
        val isNotificationMuted: Boolean,
        val customSubtitleList: ImmutableList<String>?,
        val presence: Presence?,
        val hasAnyContact: Boolean,
        val allContactsParticipateInChat: Boolean,
    )

    private data class Presence(val status: UserChatStatus, val lastGreen: Int?)

    private data class Events(
        val messageEvent: StateEventWithContent<ChatRoomInfoMessage>,
        val closeEvent: StateEvent,
    )
}
