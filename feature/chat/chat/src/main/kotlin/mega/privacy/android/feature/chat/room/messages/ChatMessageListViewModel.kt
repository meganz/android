package mega.privacy.android.feature.chat.room.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.TerminalSeparatorType
import androidx.paging.cachedIn
import androidx.paging.insertFooterItem
import androidx.paging.insertHeaderItem
import androidx.paging.insertSeparators
import androidx.paging.map
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.ChatMessageType
import mega.privacy.android.domain.entity.chat.room.update.ChatRoomMessageUpdate
import mega.privacy.android.domain.entity.chat.room.update.MessageReceived
import mega.privacy.android.domain.entity.chat.room.update.MessageUpdate
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.chat.message.MonitorChatRoomMessageUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.message.MonitorPendingMessagesUseCase
import mega.privacy.android.domain.usecase.chat.message.SetMessageSeenUseCase
import mega.privacy.android.domain.usecase.chat.message.paging.GetChatPagingSourceUseCase
import mega.privacy.android.domain.usecase.chat.message.reactions.MonitorReactionUpdatesUseCase
import mega.privacy.android.feature.chat.room.mapper.ChatMessageHeaderMapper
import mega.privacy.android.feature.chat.room.mapper.ChatMessageItemMapper
import mega.privacy.android.feature.chat.room.messages.model.ChatMessageListUiState
import mega.privacy.android.feature.chat.room.model.ChatListItem
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.paging.PagedChatMessageRemoteMediatorFactory
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber
import kotlin.math.abs

/**
 * Drives the message list of a chat room: pages through the chat history, adds the headers
 * between the messages and keeps the unread messages and the new messages state.
 *
 * The message and reaction updates of the chat are monitored from the first collection until the
 * view model is cleared, because the monitors save the updates to the local message store that
 * the paged list reads.
 */
@OptIn(ExperimentalPagingApi::class, ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = ChatMessageListViewModel.Factory::class)
class ChatMessageListViewModel @AssistedInject constructor(
    private val getChatRoomUseCase: GetChatRoomUseCase,
    private val getChatPagingSourceUseCase: GetChatPagingSourceUseCase,
    private val remoteMediatorFactory: PagedChatMessageRemoteMediatorFactory,
    private val monitorPendingMessagesUseCase: MonitorPendingMessagesUseCase,
    private val monitorChatRoomMessageUpdatesUseCase: MonitorChatRoomMessageUpdatesUseCase,
    private val monitorReactionUpdatesUseCase: MonitorReactionUpdatesUseCase,
    private val setMessageSeenUseCase: SetMessageSeenUseCase,
    private val chatMessageItemMapper: ChatMessageItemMapper,
    private val chatMessageHeaderMapper: ChatMessageHeaderMapper,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val chatId: Long,
) : ViewModel() {

    /**
     * Creates a [ChatMessageListViewModel] for one chat.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param chatId Id of the chat whose messages are shown.
         */
        fun create(chatId: Long): ChatMessageListViewModel
    }

    private val listChanges = Channel<ListChange>(Channel.UNLIMITED)

    private val listState: StateFlow<ListState?> by lazy(LazyThreadSafetyMode.NONE) {
        flow { emit(getInitialUnreadCount()) }
            .flatMapLatest { unreadCount ->
                merge(monitorMessageUpdates(), listChanges.receiveAsFlow())
                    .scan(ListState.opened(unreadCount)) { state, change ->
                        state.copy(messageIdToSetSeen = null).apply(change)
                    }
            }
            .onEach { state -> state.messageIdToSetSeen?.let { setMessageSeen(it) } }
            .catch { Timber.e(it, "Failed to build the message list state") }
            .stateIn(viewModelScope, SharingStarted.Lazily, null)
    }

    /**
     * State of the message list, apart from the paged messages.
     */
    val uiState: StateFlow<ChatMessageListUiState> by lazy(LazyThreadSafetyMode.NONE) {
        listState
            .map { state ->
                state?.let {
                    ChatMessageListUiState.Data(
                        unreadCount = it.initialUnreadCount + it.receivedMessageIds.size,
                        newMessageIds = it.newMessageIds.toImmutableSet(),
                        hasScrolledToUnreadHeader = it.hasScrolledToUnreadHeader,
                    )
                } ?: ChatMessageListUiState.Loading
            }
            .asUiStateFlow(viewModelScope, ChatMessageListUiState.Loading)
    }

    /**
     * The rows of the message list, newest first: the messages, the headers between them, the
     * pending messages at the newest end and the first message header at the oldest end.
     */
    val messages: Flow<PagingData<ChatListItem>> by lazy(LazyThreadSafetyMode.NONE) {
        listState
            .filterNotNull()
            .map { it.initialUnreadCount }
            .distinctUntilChanged()
            .flatMapLatest { unreadCount ->
                val oldestUnreadMessage = OldestUnreadMessage()
                combine(
                    pagedMessages(unreadCount),
                    listState
                        .filterNotNull()
                        .map { it.isUnreadHeaderEnabled }
                        .distinctUntilChanged(),
                    pendingMessages(),
                ) { pagingData, isUnreadHeaderEnabled, pendingMessages ->
                    pagingData
                        .map { message -> message.also { oldestUnreadMessage.update(it) } }
                        .insertSeparators { message: ChatMessageItem?, olderMessage: ChatMessageItem? ->
                            chatMessageHeaderMapper(
                                message = message,
                                olderMessage = olderMessage,
                                unreadHeaderMessageId = oldestUnreadMessage.id
                                    .takeIf { isUnreadHeaderEnabled },
                            )
                        }
                        .insertFooterItem(
                            terminalSeparatorType = TerminalSeparatorType.FULLY_COMPLETE,
                            item = ChatListItem.FirstMessageHeaderItem,
                        )
                        .let { withHeaders ->
                            // The pending messages come oldest first. Each pending message is
                            // inserted above the previous one, so the newest is the first row.
                            pendingMessages.fold(withHeaders) { data, pendingMessage ->
                                data.insertHeaderItem(item = pendingMessage)
                            }
                        }
                }
            }
            .flowOn(ioDispatcher)
            .cachedIn(viewModelScope)
    }

    /**
     * Marks [message] as seen if it is unread, and hides the unread messages header if the
     * current user sent it. Call it each time the newest message of the list changes.
     *
     * @param message The newest message of the list.
     */
    fun onLatestMessageShown(message: ChatMessageItem) {
        if (message.isShownAsMine) {
            listChanges.trySend(ListChange.OwnMessageShown)
        }
        if (message.message.status == ChatMessageStatus.NOT_SEEN) {
            setMessageSeen(message.id)
        }
    }

    /**
     * Clears the new messages, because the user sees the newest message.
     */
    fun onScrolledToLatestMessage() {
        listChanges.trySend(ListChange.ScrolledToLatestMessage)
    }

    /**
     * Records that the list scrolled to the unread messages header.
     */
    fun onScrolledToUnreadHeader() {
        listChanges.trySend(ListChange.ScrolledToUnreadHeader)
    }

    /**
     * Sets as seen the latest message that was received while the chat was hidden. Setting a
     * message as seen also sets the earlier messages as seen. Call it each time the chat becomes
     * visible to the user.
     */
    fun onChatShown() {
        listChanges.trySend(ListChange.ChatShown)
    }

    /**
     * Stops setting received messages as seen, so that the user gets a notification for them.
     * Call it each time the chat stops being visible to the user, for example when the call
     * screen is on top of the chat.
     */
    fun onChatHidden() {
        listChanges.trySend(ListChange.ChatHidden)
    }

    private suspend fun getInitialUnreadCount(): Int =
        runCatchingCancellable { getChatRoomUseCase(chatId)?.unreadCount }
            .onFailure { Timber.e(it, "Failed to get the unread count of the chat") }
            .getOrNull()
            // A negative count means that there are at least that many unread messages.
            ?.let { abs(it) }
            ?: 0

    private fun pagedMessages(unreadCount: Int): Flow<PagingData<ChatMessageItem>> = Pager(
        config = PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = unreadCount.coerceAtLeast(MIN_INITIAL_LOAD_SIZE),
        ),
        remoteMediator = remoteMediatorFactory.create(chatId = chatId),
        pagingSourceFactory = { getChatPagingSourceUseCase(chatId) },
    ).flow
        .map { pagingData -> pagingData.map { chatMessageItemMapper(it) } }
        // The combine collects this flow again for each new value of the other flows. A paging
        // flow can be collected only once, so it must be cached.
        .cachedIn(viewModelScope)

    private fun pendingMessages(): Flow<List<ChatMessageItem>> =
        monitorPendingMessagesUseCase(chatId)
            .map { pendingMessages -> pendingMessages.map { chatMessageItemMapper(it) } }
            .catch {
                Timber.e(it, "Failed to monitor the pending messages")
                emit(emptyList())
            }

    private fun monitorMessageUpdates(): Flow<ListChange> =
        channelFlow<ChatRoomMessageUpdate> {
            launch {
                runCatchingCancellable { monitorReactionUpdatesUseCase(chatId) }
                    .onFailure { Timber.e(it, "Failed to monitor the reaction updates") }
            }
            runCatchingCancellable {
                monitorChatRoomMessageUpdatesUseCase(chatId) { trySend(it) }
            }.onFailure { Timber.e(it, "Failed to monitor the message updates") }
        }.buffer(Channel.UNLIMITED)
            .mapNotNull { it.toListChange() }

    private fun ChatRoomMessageUpdate.toListChange(): ListChange? = when {
        this is MessageReceived -> ListChange.MessageReceived(message.messageId)
        this is MessageUpdate && message.type == ChatMessageType.TRUNCATE ->
            ListChange.HistoryCleared

        this is MessageUpdate && message.isDeleted -> ListChange.MessageDeleted(message.messageId)
        else -> null
    }

    // The call runs in the application scope, so that it is not cancelled when the user leaves the
    // chat just after a message is shown.
    private fun setMessageSeen(messageId: Long) {
        applicationScope.launch {
            runCatchingCancellable { setMessageSeenUseCase(chatId, messageId) }
                .onFailure { Timber.e(it, "Failed to set the message as seen") }
        }
    }

    /**
     * The oldest unread message that the list loaded. Only this message shows the unread messages
     * header, also when a seen message, for example a message that the current user sent from
     * another client, is between the unread messages.
     *
     * The message does not change when it is set as seen, so that the header stays above the
     * messages that were unread when the chat was opened.
     */
    private class OldestUnreadMessage {
        @Volatile
        var id: Long? = null
            private set

        @Volatile
        private var timeSent = Long.MAX_VALUE

        fun update(message: ChatMessageItem) {
            // The list is newest first, so of two messages with the same time, the message that
            // comes later is older.
            if (message.message.status == ChatMessageStatus.NOT_SEEN
                && message.timeSent <= timeSent
            ) {
                id = message.id
                timeSent = message.timeSent
            }
        }
    }

    private sealed interface ListChange {
        data class MessageReceived(val messageId: Long) : ListChange
        data class MessageDeleted(val messageId: Long) : ListChange
        data object HistoryCleared : ListChange
        data object OwnMessageShown : ListChange
        data object ScrolledToLatestMessage : ListChange
        data object ScrolledToUnreadHeader : ListChange
        data object ChatShown : ListChange
        data object ChatHidden : ListChange
    }

    /**
     * @property receivedMessageIds Messages received after the chat was opened. A deleted message
     * lowers the unread count only if it is in this set, because the view model does not know
     * which loaded messages were unread when the chat was opened.
     * @property isChatShown True if the chat is visible to the user. This view model stays alive
     * while the chat is hidden, for example below the call screen. A message received then must
     * stay unseen, so that the user gets a notification for it.
     * @property hiddenReceivedMessageId The latest message received while the chat was hidden.
     * @property messageIdToSetSeen The message to set as seen because of the last change only.
     */
    private data class ListState(
        val initialUnreadCount: Int,
        val receivedMessageIds: Set<Long>,
        val newMessageIds: Set<Long>,
        val hasScrolledToUnreadHeader: Boolean,
        val isUnreadHeaderHidden: Boolean,
        val isChatShown: Boolean,
        val hiddenReceivedMessageId: Long?,
        val messageIdToSetSeen: Long?,
    ) {
        val isUnreadHeaderEnabled: Boolean
            get() = initialUnreadCount > 0 && !isUnreadHeaderHidden

        fun apply(change: ListChange): ListState = when (change) {
            is ListChange.MessageReceived -> copy(
                receivedMessageIds = receivedMessageIds + change.messageId,
                newMessageIds = newMessageIds + change.messageId,
                hiddenReceivedMessageId = change.messageId.takeUnless { isChatShown }
                    ?: hiddenReceivedMessageId,
                messageIdToSetSeen = change.messageId.takeIf { isChatShown },
            )

            is ListChange.MessageDeleted -> copy(
                receivedMessageIds = receivedMessageIds - change.messageId,
                newMessageIds = newMessageIds - change.messageId,
            )

            // The current user read the chat after sending a message, so no message is unread.
            ListChange.OwnMessageShown -> copy(
                receivedMessageIds = emptySet(),
                isUnreadHeaderHidden = true,
            )

            ListChange.HistoryCleared -> copy(isUnreadHeaderHidden = true)
            ListChange.ScrolledToLatestMessage -> copy(newMessageIds = emptySet())
            ListChange.ScrolledToUnreadHeader -> copy(hasScrolledToUnreadHeader = true)
            ListChange.ChatShown -> copy(
                isChatShown = true,
                hiddenReceivedMessageId = null,
                messageIdToSetSeen = hiddenReceivedMessageId,
            )

            ListChange.ChatHidden -> copy(isChatShown = false)
        }

        companion object {
            fun opened(unreadCount: Int) = ListState(
                initialUnreadCount = unreadCount,
                receivedMessageIds = emptySet(),
                newMessageIds = emptySet(),
                hasScrolledToUnreadHeader = false,
                isUnreadHeaderHidden = false,
                isChatShown = false,
                hiddenReceivedMessageId = null,
                messageIdToSetSeen = null,
            )
        }
    }

    private companion object {
        const val PAGE_SIZE = 32
        const val MIN_INITIAL_LOAD_SIZE = PAGE_SIZE * 3
    }
}
