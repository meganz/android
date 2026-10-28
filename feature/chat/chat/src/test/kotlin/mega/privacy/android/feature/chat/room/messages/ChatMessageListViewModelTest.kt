package mega.privacy.android.feature.chat.room.messages

import androidx.lifecycle.ViewModelStore
import androidx.paging.ExperimentalPagingApi
import androidx.paging.testing.asPagingSourceFactory
import androidx.paging.testing.asSnapshot
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.chat.ChatHistoryLoadStatus
import mega.privacy.android.domain.entity.chat.ChatMessage
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.ChatMessageType
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.chat.messages.PendingFileAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.entity.chat.messages.UserMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.domain.entity.chat.messages.paging.FetchMessagePageResponse
import mega.privacy.android.domain.entity.chat.room.update.ChatRoomMessageUpdate
import mega.privacy.android.domain.entity.chat.room.update.MessageReceived
import mega.privacy.android.domain.entity.chat.room.update.MessageUpdate
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.chat.message.MonitorChatRoomMessageUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.message.MonitorPendingMessagesUseCase
import mega.privacy.android.domain.usecase.chat.message.SetMessageSeenUseCase
import mega.privacy.android.domain.usecase.chat.message.paging.ClearChatMessagesUseCase
import mega.privacy.android.domain.usecase.chat.message.paging.FetchMessagePageUseCase
import mega.privacy.android.domain.usecase.chat.message.paging.GetChatPagingSourceUseCase
import mega.privacy.android.domain.usecase.chat.message.paging.SaveChatMessagesUseCase
import mega.privacy.android.domain.usecase.chat.message.reactions.MonitorReactionUpdatesUseCase
import mega.privacy.android.feature.chat.room.mapper.ChatMessageHeaderMapper
import mega.privacy.android.feature.chat.room.mapper.ChatMessageItemMapper
import mega.privacy.android.feature.chat.room.messages.model.ChatMessageListUiState
import mega.privacy.android.feature.chat.room.model.ChatListItem
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.paging.PagedChatMessageRemoteMediator
import mega.privacy.android.feature.chat.room.paging.PagedChatMessageRemoteMediatorFactory
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalPagingApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatMessageListViewModelTest {

    private lateinit var underTest: ChatMessageListViewModel
    private lateinit var applicationScope: CoroutineScope

    private var onMessageUpdate: ((ChatRoomMessageUpdate) -> Unit)? = null
    private var storedMessages: List<TypedMessage> = emptyList()

    private val getChatRoomUseCase = mock<GetChatRoomUseCase>()
    private val getChatPagingSourceUseCase = mock<GetChatPagingSourceUseCase>()
    private val remoteMediatorFactory = mock<PagedChatMessageRemoteMediatorFactory>()
    private val fetchMessagePageUseCase = mock<FetchMessagePageUseCase>()
    private val saveChatMessagesUseCase = mock<SaveChatMessagesUseCase>()
    private val clearChatMessagesUseCase = mock<ClearChatMessagesUseCase>()
    private val monitorPendingMessagesUseCase = mock<MonitorPendingMessagesUseCase>()
    private val monitorChatRoomMessageUpdatesUseCase = mock<MonitorChatRoomMessageUpdatesUseCase>()
    private val monitorReactionUpdatesUseCase = mock<MonitorReactionUpdatesUseCase>()
    private val setMessageSeenUseCase = mock<SetMessageSeenUseCase>()
    private val chatMessageItemMapper = mock<ChatMessageItemMapper>()

    @BeforeEach
    fun setUp() {
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        onMessageUpdate = null
        storedMessages = emptyList()
        stubUnreadCount(0)
        getChatPagingSourceUseCase.stub {
            on { invoke(CHAT_ID) } doAnswer { storedMessages.asPagingSourceFactory()() }
        }
        fetchMessagePageUseCase.stub {
            onBlocking { invoke(any()) } doReturn FetchMessagePageResponse(
                chatId = CHAT_ID,
                messages = emptyList(),
                loadResponse = ChatHistoryLoadStatus.NONE,
            )
        }
        remoteMediatorFactory.stub {
            on { create(CHAT_ID) } doAnswer {
                PagedChatMessageRemoteMediator(
                    fetchMessages = fetchMessagePageUseCase,
                    saveMessages = saveChatMessagesUseCase,
                    clearChatMessagesUseCase = clearChatMessagesUseCase,
                    chatId = CHAT_ID,
                )
            }
        }
        monitorPendingMessagesUseCase.stub {
            on { invoke(CHAT_ID) } doReturn flowOf(emptyList())
        }
        monitorChatRoomMessageUpdatesUseCase.stub {
            onBlocking { invoke(any(), any()) } doSuspendableAnswer {
                onMessageUpdate = it.getArgument(1)
                awaitCancellation()
            }
        }
        monitorReactionUpdatesUseCase.stub {
            onBlocking { invoke(any()) } doSuspendableAnswer { awaitCancellation() }
        }
        chatMessageItemMapper.stub {
            on { invoke(any()) } doAnswer { item(it.getArgument(0)) }
        }

        underTest = ChatMessageListViewModel(
            getChatRoomUseCase = getChatRoomUseCase,
            getChatPagingSourceUseCase = getChatPagingSourceUseCase,
            remoteMediatorFactory = remoteMediatorFactory,
            monitorPendingMessagesUseCase = monitorPendingMessagesUseCase,
            monitorChatRoomMessageUpdatesUseCase = monitorChatRoomMessageUpdatesUseCase,
            monitorReactionUpdatesUseCase = monitorReactionUpdatesUseCase,
            setMessageSeenUseCase = setMessageSeenUseCase,
            chatMessageItemMapper = chatMessageItemMapper,
            chatMessageHeaderMapper = ChatMessageHeaderMapper(),
            ioDispatcher = UnconfinedTestDispatcher(),
            applicationScope = applicationScope,
            chatId = CHAT_ID,
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
        reset(
            getChatRoomUseCase,
            getChatPagingSourceUseCase,
            remoteMediatorFactory,
            fetchMessagePageUseCase,
            saveChatMessagesUseCase,
            clearChatMessagesUseCase,
            monitorPendingMessagesUseCase,
            monitorChatRoomMessageUpdatesUseCase,
            monitorReactionUpdatesUseCase,
            setMessageSeenUseCase,
            chatMessageItemMapper,
        )
    }

    @Test
    fun `test that uiState is Loading when the unread count is not known yet`() = runTest {
        getChatRoomUseCase.stub {
            onBlocking { invoke(CHAT_ID) } doSuspendableAnswer { awaitCancellation() }
        }

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(ChatMessageListUiState.Loading)
            expectNoEvents()
        }
    }

    @Test
    fun `test that uiState is Data with the unread count of the chat when the chat is loaded`() =
        runTest {
            stubUnreadCount(5)

            underTest.uiState.test {
                assertThat(awaitData()).isEqualTo(
                    ChatMessageListUiState.Data(
                        unreadCount = 5,
                        newMessageIds = persistentSetOf(),
                        hasScrolledToUnreadHeader = false,
                    )
                )
            }
        }

    @Test
    fun `test that uiState has the absolute unread count when the chat returns a negative count`() =
        runTest {
            stubUnreadCount(-3)

            underTest.uiState.test {
                assertThat(awaitData().unreadCount).isEqualTo(3)
            }
        }

    @Test
    fun `test that uiState has no unread messages when getting the chat fails`() = runTest {
        getChatRoomUseCase.stub {
            onBlocking { invoke(CHAT_ID) } doThrow RuntimeException("chat not found")
        }

        underTest.uiState.test {
            assertThat(awaitData().unreadCount).isEqualTo(0)
        }
    }

    @Test
    fun `test that uiState adds the new message when a message is received`() = runTest {
        stubUnreadCount(2)

        underTest.uiState.test {
            awaitData()
            onMessageUpdate?.invoke(MessageReceived(chatMessage(id = 7L)))

            val actual = awaitData()
            assertThat(actual.unreadCount).isEqualTo(3)
            assertThat(actual.newMessageIds).containsExactly(7L)
        }
    }

    @Test
    fun `test that a received message is set as seen when the chat is shown`() = runTest {
        underTest.uiState.test {
            awaitData()
            underTest.onChatShown()
            onMessageUpdate?.invoke(MessageReceived(chatMessage(id = 7L)))
            awaitData()
        }

        verify(setMessageSeenUseCase).invoke(CHAT_ID, 7L)
    }

    @Test
    fun `test that a received message is not set as seen when the chat is hidden`() = runTest {
        underTest.uiState.test {
            awaitData()
            underTest.onChatShown()
            underTest.onChatHidden()
            onMessageUpdate?.invoke(MessageReceived(chatMessage(id = 7L)))
            awaitData()
        }

        verify(setMessageSeenUseCase, never()).invoke(any(), any())
    }

    @Test
    fun `test that onChatShown sets only the latest message received while hidden as seen`() =
        runTest {
            underTest.uiState.test {
                awaitData()
                underTest.onChatHidden()
                onMessageUpdate?.invoke(MessageReceived(chatMessage(id = 7L)))
                awaitData()
                onMessageUpdate?.invoke(MessageReceived(chatMessage(id = 8L)))
                awaitData()
                underTest.onChatShown()
                cancelAndIgnoreRemainingEvents()
            }

            verify(setMessageSeenUseCase).invoke(CHAT_ID, 8L)
            verify(setMessageSeenUseCase, never()).invoke(CHAT_ID, 7L)
        }

    @Test
    fun `test that onChatShown does not set a message as seen when none was received while hidden`() =
        runTest {
            underTest.uiState.test {
                awaitData()
                underTest.onChatHidden()
                underTest.onChatShown()
                cancelAndIgnoreRemainingEvents()
            }

            verify(setMessageSeenUseCase, never()).invoke(any(), any())
        }

    @Test
    fun `test that uiState removes the new message when a received message is deleted`() =
        runTest {
            stubUnreadCount(2)

            underTest.uiState.test {
                awaitData()
                onMessageUpdate?.invoke(MessageReceived(chatMessage(id = 7L)))
                awaitData()
                onMessageUpdate?.invoke(MessageUpdate(chatMessage(id = 7L, isDeleted = true)))

                val actual = awaitData()
                assertThat(actual.unreadCount).isEqualTo(2)
                assertThat(actual.newMessageIds).isEmpty()
            }
        }

    @Test
    fun `test that uiState does not change when a message that was not received is deleted`() =
        runTest {
            stubUnreadCount(2)

            underTest.uiState.test {
                val initial = awaitData()
                onMessageUpdate?.invoke(MessageUpdate(chatMessage(id = 3L, isDeleted = true)))

                expectNoEvents()
                assertThat(initial.unreadCount).isEqualTo(2)
            }
        }

    @Test
    fun `test that uiState clears the new messages when the list scrolls to the latest message`() =
        runTest {
            stubUnreadCount(2)

            underTest.uiState.test {
                awaitData()
                onMessageUpdate?.invoke(MessageReceived(chatMessage(id = 7L)))
                awaitData()
                underTest.onScrolledToLatestMessage()

                val actual = awaitData()
                assertThat(actual.newMessageIds).isEmpty()
                assertThat(actual.unreadCount).isEqualTo(3)
            }
        }

    @Test
    fun `test that uiState records the scroll when the list scrolls to the unread header`() =
        runTest {
            underTest.uiState.test {
                awaitData()
                underTest.onScrolledToUnreadHeader()

                assertThat(awaitData().hasScrolledToUnreadHeader).isTrue()
            }
        }

    @Test
    fun `test that uiState resets the received messages when the latest message is mine`() =
        runTest {
            stubUnreadCount(2)

            underTest.uiState.test {
                awaitData()
                onMessageUpdate?.invoke(MessageReceived(chatMessage(id = 7L)))
                awaitData()
                underTest.onLatestMessageShown(item(textMessage(id = 8L, isMine = true)))

                assertThat(awaitData().unreadCount).isEqualTo(2)
            }
        }

    @Test
    fun `test that onLatestMessageShown sets the message as seen when the message is unread`() =
        runTest {
            underTest.onLatestMessageShown(
                item(textMessage(id = 8L, status = ChatMessageStatus.NOT_SEEN))
            )

            verify(setMessageSeenUseCase).invoke(CHAT_ID, 8L)
        }

    @Test
    fun `test that onLatestMessageShown does not set the message as seen when the message is seen`() =
        runTest {
            underTest.onLatestMessageShown(item(textMessage(id = 8L)))

            verify(setMessageSeenUseCase, never()).invoke(any(), any())
        }

    @Test
    fun `test that onLatestMessageShown sets the message as seen when the view model is cleared before the call completes`() =
        runTest {
            val callResult = CompletableDeferred<Unit>()
            var isCallCompleted = false
            setMessageSeenUseCase.stub {
                onBlocking { invoke(any(), any()) } doSuspendableAnswer {
                    callResult.await()
                    isCallCompleted = true
                    true
                }
            }
            underTest.onLatestMessageShown(
                item(textMessage(id = 8L, status = ChatMessageStatus.NOT_SEEN))
            )

            ViewModelStore().apply { put(underTest.javaClass.name, underTest) }.clear()
            callResult.complete(Unit)

            assertThat(isCallCompleted).isTrue()
        }

    @Test
    fun `test that messages has only the first message header when the chat is empty`() =
        runTest {
            assertThat(underTest.messages.asSnapshot())
                .containsExactly(ChatListItem.FirstMessageHeaderItem)
        }

    @Test
    fun `test that messages has the headers and the first message header when the history is loaded`() =
        runTest {
            storedMessages = listOf(textMessage(id = 2L), textMessage(id = 1L))

            val actual = underTest.messages.asSnapshot()

            assertThat(actual.map { it.rowId() }).containsExactly(
                "message_2",
                "message_1",
                "header_1",
                "first",
            ).inOrder()
        }

    @Test
    fun `test that messages has the pending messages at the newest end`() = runTest {
        storedMessages = listOf(textMessage(id = 1L))
        val pending = listOf(pendingMessage(id = 9L))
        monitorPendingMessagesUseCase.stub {
            on { invoke(CHAT_ID) } doReturn flowOf(pending)
        }

        val actual = underTest.messages.asSnapshot()

        assertThat(actual.first().rowId()).isEqualTo("message_9")
    }

    @Test
    fun `test that messages has the newest pending message first when there are two pending messages`() =
        runTest {
            storedMessages = listOf(textMessage(id = 1L))
            val pending = listOf(pendingMessage(id = 9L), pendingMessage(id = 10L))
            monitorPendingMessagesUseCase.stub {
                on { invoke(CHAT_ID) } doReturn flowOf(pending)
            }

            val actual = underTest.messages.asSnapshot()

            assertThat(actual.map { it.rowId() }).containsExactly(
                "message_10",
                "message_9",
                "message_1",
                "header_1",
                "first",
            ).inOrder()
        }

    @Test
    fun `test that messages has the unread header above the oldest unread message when the chat has unread messages`() =
        runTest {
            stubUnreadCount(1)
            storedMessages = listOf(
                textMessage(id = 2L, status = ChatMessageStatus.NOT_SEEN),
                textMessage(id = 1L),
            )

            val actual = underTest.messages.asSnapshot()

            assertThat(actual.unreadHeaderMessageIds()).containsExactly(2L)
        }

    @Test
    fun `test that messages has one unread header above the oldest unread message when a seen message of mine is between unread messages`() =
        runTest {
            stubUnreadCount(2)
            storedMessages = listOf(
                textMessage(id = 4L, time = TIME + 30L, status = ChatMessageStatus.NOT_SEEN),
                textMessage(id = 3L, time = TIME + 20L, isMine = true),
                textMessage(id = 2L, time = TIME + 10L, status = ChatMessageStatus.NOT_SEEN),
                textMessage(id = 1L, time = TIME),
            )

            val actual = underTest.messages.asSnapshot()

            assertThat(actual.unreadHeaderMessageIds()).containsExactly(2L)
        }

    @Test
    fun `test that messages has the unread header above the oldest unread message when unread messages have the same time`() =
        runTest {
            stubUnreadCount(2)
            storedMessages = listOf(
                textMessage(id = 3L, status = ChatMessageStatus.NOT_SEEN),
                textMessage(id = 2L, status = ChatMessageStatus.NOT_SEEN),
                textMessage(id = 1L),
            )

            assertThat(underTest.messages.asSnapshot().unreadHeaderMessageIds())
                .containsExactly(2L)
        }

    @Test
    fun `test that messages has no unread header when the chat has no unread messages`() =
        runTest {
            stubUnreadCount(0)
            storedMessages = listOf(
                textMessage(id = 2L, status = ChatMessageStatus.NOT_SEEN),
                textMessage(id = 1L),
            )

            assertThat(underTest.messages.asSnapshot().unreadHeaderMessageIds()).isEmpty()
        }

    @Test
    fun `test that messages hides the unread header when the latest message is mine`() =
        runTest {
            stubUnreadCount(1)
            storedMessages = listOf(
                textMessage(id = 2L, status = ChatMessageStatus.NOT_SEEN),
                textMessage(id = 1L),
            )
            assertThat(underTest.messages.asSnapshot().unreadHeaderMessageIds()).containsExactly(2L)

            underTest.onLatestMessageShown(item(textMessage(id = 3L, isMine = true)))

            assertThat(underTest.messages.asSnapshot().unreadHeaderMessageIds()).isEmpty()
        }

    @Test
    fun `test that messages hides the unread header when the history is truncated`() =
        runTest {
            stubUnreadCount(1)
            storedMessages = listOf(
                textMessage(id = 2L, status = ChatMessageStatus.NOT_SEEN),
                textMessage(id = 1L),
            )
            assertThat(underTest.messages.asSnapshot().unreadHeaderMessageIds()).containsExactly(2L)

            onMessageUpdate?.invoke(
                MessageUpdate(chatMessage(id = 4L, type = ChatMessageType.TRUNCATE))
            )

            assertThat(underTest.messages.asSnapshot().unreadHeaderMessageIds()).isEmpty()
        }

    private suspend fun ReceiveTurbine<ChatMessageListUiState>.awaitData(): ChatMessageListUiState.Data {
        var item = awaitItem()
        while (item !is ChatMessageListUiState.Data) {
            item = awaitItem()
        }
        return item
    }

    private fun List<ChatListItem>.unreadHeaderMessageIds() =
        filterIsInstance<ChatListItem.MessageHeaderItem>()
            .filter { it.showsUnreadHeader }
            .map { it.messageId }

    private fun ChatListItem.rowId() = when (this) {
        is ChatMessageItem -> "message_$id"
        is ChatListItem.MessageHeaderItem -> "header_$messageId"
        ChatListItem.FirstMessageHeaderItem -> "first"
    }

    private fun stubUnreadCount(count: Int) {
        val chatRoom = mock<ChatRoom> { on { this.unreadCount } doReturn count }
        getChatRoomUseCase.stub { onBlocking { invoke(CHAT_ID) } doReturn chatRoom }
    }

    private fun textMessage(
        id: Long,
        isMine: Boolean = false,
        status: ChatMessageStatus = ChatMessageStatus.SEEN,
        time: Long = TIME,
    ) = mock<TextMessage> {
        on { this.msgId } doReturn id
        on { this.time } doReturn time
        on { this.userHandle } doReturn if (isMine) MY_HANDLE else SENDER
        on { this.isMine } doReturn isMine
        on { this.status } doReturn status
    }

    private fun pendingMessage(id: Long) = mock<PendingFileAttachmentMessage> {
        on { this.msgId } doReturn id
        on { this.status } doReturn ChatMessageStatus.SENDING
    }

    private fun item(message: TypedMessage): ChatMessageItem =
        ChatMessageItem.UserMessageItem(
            message = message as UserMessage,
            reactions = persistentListOf(),
            showsForwardIcon = false,
        )

    private fun chatMessage(
        id: Long,
        isDeleted: Boolean = false,
        type: ChatMessageType = ChatMessageType.NORMAL,
    ) = mock<ChatMessage> {
        on { this.messageId } doReturn id
        on { this.isDeleted } doReturn isDeleted
        on { this.type } doReturn type
    }

    private companion object {
        const val CHAT_ID = 100L
        const val SENDER = 10L
        const val MY_HANDLE = 30L
        const val TIME = 1_760_000_000L
    }
}
