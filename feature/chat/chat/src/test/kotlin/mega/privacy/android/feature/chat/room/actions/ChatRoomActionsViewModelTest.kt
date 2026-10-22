package mega.privacy.android.feature.chat.room.actions

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.ForwardResult
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.entity.contacts.InviteContactRequest
import mega.privacy.android.domain.exception.chat.CreateChatException
import mega.privacy.android.domain.usecase.chat.LeaveChatUseCase
import mega.privacy.android.domain.usecase.chat.MonitorLeaveChatUseCase
import mega.privacy.android.domain.usecase.chat.message.GetChatFromContactMessagesUseCase
import mega.privacy.android.domain.usecase.chat.message.ResendMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.delete.DeleteMessagesUseCase
import mega.privacy.android.domain.usecase.chat.message.forward.ForwardMessagesUseCase
import mega.privacy.android.domain.usecase.chat.message.reactions.AddReactionUseCase
import mega.privacy.android.domain.usecase.chat.message.reactions.DeleteReactionUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.GetParticipantFullNameUseCase
import mega.privacy.android.domain.usecase.contact.InviteContactWithHandleUseCase
import mega.privacy.android.domain.usecase.transfers.paused.MonitorPausedTransfersUseCase
import mega.privacy.android.domain.usecase.transfers.paused.PauseTransfersQueueUseCase
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.components.reaction.model.UIReactionUser
import mega.privacy.android.feature.chat.room.actions.mapper.ApplicableMessageActionsMapper
import mega.privacy.android.feature.chat.room.actions.mapper.ForwardMessagesResultMapper
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionEvent
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionMessage
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionsUiState
import mega.privacy.android.feature.chat.room.actions.model.ForwardMessagesResult
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class ChatRoomActionsViewModelTest {

    private lateinit var underTest: ChatRoomActionsViewModel
    private lateinit var applicationScope: CoroutineScope
    private lateinit var pausedTransfers: MutableStateFlow<Boolean>
    private lateinit var leaveChatRequests: MutableSharedFlow<Long>

    private val monitorPausedTransfersUseCase = mock<MonitorPausedTransfersUseCase>()
    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()
    private val getParticipantFullNameUseCase = mock<GetParticipantFullNameUseCase>()
    private val addReactionUseCase = mock<AddReactionUseCase>()
    private val deleteReactionUseCase = mock<DeleteReactionUseCase>()
    private val forwardMessagesUseCase = mock<ForwardMessagesUseCase>()
    private val deleteMessagesUseCase = mock<DeleteMessagesUseCase>()
    private val getChatFromContactMessagesUseCase = mock<GetChatFromContactMessagesUseCase>()
    private val inviteContactWithHandleUseCase = mock<InviteContactWithHandleUseCase>()
    private val resendMessageUseCase = mock<ResendMessageUseCase>()
    private val pauseTransfersQueueUseCase = mock<PauseTransfersQueueUseCase>()
    private val monitorLeaveChatUseCase = mock<MonitorLeaveChatUseCase>()
    private val leaveChatUseCase = mock<LeaveChatUseCase>()
    private val applicableMessageActionsMapper = mock<ApplicableMessageActionsMapper>()
    private val forwardMessagesResultMapper = mock<ForwardMessagesResultMapper>()

    @BeforeEach
    fun setUp() {
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        pausedTransfers = MutableStateFlow(false)
        leaveChatRequests = MutableSharedFlow()
        monitorPausedTransfersUseCase.stub { on { invoke() } doReturn pausedTransfers }
        getMyUserHandleUseCase.stub { onBlocking { invoke() } doReturn MY_HANDLE }
        monitorLeaveChatUseCase.stub { on { invoke() } doReturn leaveChatRequests }

        underTest = ChatRoomActionsViewModel(
            monitorPausedTransfersUseCase = monitorPausedTransfersUseCase,
            getMyUserHandleUseCase = getMyUserHandleUseCase,
            getParticipantFullNameUseCase = getParticipantFullNameUseCase,
            addReactionUseCase = addReactionUseCase,
            deleteReactionUseCase = deleteReactionUseCase,
            forwardMessagesUseCase = forwardMessagesUseCase,
            deleteMessagesUseCase = deleteMessagesUseCase,
            getChatFromContactMessagesUseCase = getChatFromContactMessagesUseCase,
            inviteContactWithHandleUseCase = inviteContactWithHandleUseCase,
            resendMessageUseCase = resendMessageUseCase,
            pauseTransfersQueueUseCase = pauseTransfersQueueUseCase,
            monitorLeaveChatUseCase = monitorLeaveChatUseCase,
            leaveChatUseCase = leaveChatUseCase,
            applicableMessageActionsMapper = applicableMessageActionsMapper,
            forwardMessagesResultMapper = forwardMessagesResultMapper,
            applicationScope = applicationScope,
            chatId = CHAT_ID,
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
        reset(
            monitorPausedTransfersUseCase,
            getMyUserHandleUseCase,
            getParticipantFullNameUseCase,
            addReactionUseCase,
            deleteReactionUseCase,
            forwardMessagesUseCase,
            deleteMessagesUseCase,
            getChatFromContactMessagesUseCase,
            inviteContactWithHandleUseCase,
            resendMessageUseCase,
            pauseTransfersQueueUseCase,
            monitorLeaveChatUseCase,
            leaveChatUseCase,
            applicableMessageActionsMapper,
            forwardMessagesResultMapper,
        )
    }

    @Test
    fun `test that initial state is Loading`() = runTest {
        assertThat(underTest.uiState.value).isEqualTo(ChatRoomActionsUiState.Loading)
    }

    @Test
    fun `test that state follows the paused transfers`() = runTest {
        underTest.uiState.test {
            assertThat(awaitDataState().areTransfersPaused).isFalse()

            pausedTransfers.value = true

            assertThat(awaitDataState().areTransfersPaused).isTrue()
        }
    }

    @Test
    fun `test that state has no paused transfers when the paused transfers cannot be monitored`() =
        runTest {
            monitorPausedTransfersUseCase.stub {
                on { invoke() } doReturn flow { throw RuntimeException() }
            }

            underTest.uiState.test {
                assertThat(awaitDataState().areTransfersPaused).isFalse()
            }
        }

    @ParameterizedTest(name = "transfers paused {0}")
    @ValueSource(booleans = [true, false])
    fun `test that getApplicableActions maps the messages with the paused transfers`(
        areTransfersPaused: Boolean,
    ) = runTest {
        val messages = listOf(mock<TypedMessage>())
        val expected = persistentListOf(MessageAction.Retry)
        whenever(applicableMessageActionsMapper(messages, areTransfersPaused)) doReturn expected
        pausedTransfers.value = areTransfersPaused

        underTest.uiState.test {
            awaitDataState { it.areTransfersPaused == areTransfersPaused }

            assertThat(underTest.getApplicableActions(messages)).isEqualTo(expected)
        }
    }

    @Test
    fun `test that onAddReaction adds the reaction to the message`() = runTest {
        underTest.onAddReaction(MESSAGE_ID, "a")

        verify(addReactionUseCase).invoke(CHAT_ID, MESSAGE_ID, "a")
    }

    @Test
    fun `test that onDeleteReaction deletes the reaction from the message`() = runTest {
        underTest.onDeleteReaction(MESSAGE_ID, "a")

        verify(deleteReactionUseCase).invoke(CHAT_ID, MESSAGE_ID, "a")
    }

    @Test
    fun `test that onReactionClicked deletes the reaction when the current user gave it`() =
        runTest {
            underTest.onReactionClicked(MESSAGE_ID, UIReaction(reaction = "a", count = 1, hasMe = true))

            verify(deleteReactionUseCase).invoke(CHAT_ID, MESSAGE_ID, "a")
            verify(addReactionUseCase, never()).invoke(any(), any(), any())
        }

    @Test
    fun `test that onReactionClicked adds the reaction when the current user did not give it`() =
        runTest {
            underTest.onReactionClicked(MESSAGE_ID, UIReaction(reaction = "a", count = 1, hasMe = false))

            verify(addReactionUseCase).invoke(CHAT_ID, MESSAGE_ID, "a")
            verify(deleteReactionUseCase, never()).invoke(any(), any(), any())
        }

    @Test
    fun `test that onAddReaction does not crash when the reaction cannot be added`() = runTest {
        addReactionUseCase.stub {
            onBlocking { invoke(any(), any(), any()) } doThrow RuntimeException()
        }

        underTest.onAddReaction(MESSAGE_ID, "a")

        verify(addReactionUseCase).invoke(CHAT_ID, MESSAGE_ID, "a")
    }

    @Test
    fun `test that onShowReactionsInfo shows the reactions with the full names of the users`() =
        runTest {
            getParticipantFullNameUseCase.stub {
                onBlocking { invoke(MY_HANDLE) } doReturn "Me Myself"
                onBlocking { invoke(OTHER_HANDLE) } doReturn "Other User"
            }
            val reactions = listOf(
                reaction("a", MY_HANDLE, OTHER_HANDLE),
                reaction("b", OTHER_HANDLE),
            )

            underTest.uiState.test {
                assertThat(awaitDataState().reactionsInfo).isNull()

                underTest.onShowReactionsInfo("b", reactions)

                val actual = awaitDataState { it.reactionsInfo != null }.reactionsInfo
                assertThat(actual?.initialReaction).isEqualTo("b")
                assertThat(actual?.myUserHandle).isEqualTo(MY_HANDLE)
                assertThat(actual?.reactions?.map { it.reaction }).containsExactly("a", "b")
                    .inOrder()
                assertThat(actual?.reactions?.first()?.userList?.map { it.name })
                    .containsExactly("Me Myself", "Other User").inOrder()
                assertThat(actual?.reactions?.last()?.userList?.map { it.name })
                    .containsExactly("Other User")
            }
        }

    @Test
    fun `test that onShowReactionsInfo leaves the name empty when the name cannot be resolved`() =
        runTest {
            getParticipantFullNameUseCase.stub {
                onBlocking { invoke(any()) } doThrow RuntimeException()
            }

            underTest.uiState.test {
                awaitDataState()

                underTest.onShowReactionsInfo("a", listOf(reaction("a", OTHER_HANDLE)))

                val actual = awaitDataState { it.reactionsInfo != null }.reactionsInfo
                assertThat(actual?.reactions?.single()?.userList?.single()?.name).isEmpty()
            }
        }

    @Test
    fun `test that onShowReactionsInfo does not show the sheet when there are no reactions`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()

                underTest.onShowReactionsInfo("a", emptyList())

                expectNoEvents()
            }
        }

    @Test
    fun `test that onReactionsInfoDismissed clears the reactions information`() = runTest {
        underTest.uiState.test {
            awaitDataState()
            underTest.onShowReactionsInfo("a", listOf(reaction("a", OTHER_HANDLE)))
            awaitDataState { it.reactionsInfo != null }

            underTest.onReactionsInfoDismissed()

            assertThat(awaitDataState().reactionsInfo).isNull()
        }
    }

    @Test
    fun `test that onMessageAction hands the message to the composer when the action is edit`() =
        runTest {
            val message = text(id = MESSAGE_ID, content = "hello")

            underTest.uiState.test {
                awaitDataState()
                underTest.onMessageAction(MessageAction.Edit, listOf(message))

                assertThat(awaitActionEvent())
                    .isEqualTo(ChatRoomActionEvent.EditMessage(MESSAGE_ID, "hello"))
            }
        }

    @Test
    fun `test that onMessageAction opens the location picker when the action is edit location`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()
                underTest.onMessageAction(MessageAction.EditLocation, listOf(text(id = MESSAGE_ID)))

                assertThat(awaitActionEvent())
                    .isEqualTo(ChatRoomActionEvent.EditLocation(MESSAGE_ID))
            }
        }

    @Test
    fun `test that onMessageAction copies the texts in the order they were sent when the action is copy`() =
        runTest {
            val messages = listOf(
                text(id = 1L, content = "second", time = 20L),
                text(id = 2L, content = null, time = 30L),
                text(id = 3L, content = "first", time = 10L),
            )

            underTest.uiState.test {
                awaitDataState()
                underTest.onMessageAction(MessageAction.Copy, messages)

                assertThat(awaitActionEvent())
                    .isEqualTo(ChatRoomActionEvent.CopyText("first\nsecond\n"))
            }
        }

    @Test
    fun `test that onMessageAction opens the chat picker when the action is forward`() = runTest {
        val messages = listOf(text(id = 1L), text(id = 2L))

        underTest.uiState.test {
            awaitDataState()
            underTest.onMessageAction(MessageAction.Forward, messages)

            assertThat(awaitActionEvent())
                .isEqualTo(ChatRoomActionEvent.PickForwardDestinations(messages.toImmutableList()))
        }
    }

    @Test
    fun `test that onMessageAction asks for confirmation when the action is delete`() = runTest {
        val messages = listOf(text(id = 1L))

        underTest.uiState.test {
            awaitDataState()
            underTest.onMessageAction(MessageAction.Delete, messages)

            assertThat(awaitActionEvent())
                .isEqualTo(ChatRoomActionEvent.ConfirmDelete(messages.toImmutableList()))
        }
        verifyNoInteractions(deleteMessagesUseCase)
    }

    @Test
    fun `test that onMessageAction opens the contact info when the action is contact info`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()
                underTest.onMessageAction(MessageAction.ContactInfo, listOf(contact()))

                assertThat(awaitActionEvent())
                    .isEqualTo(ChatRoomActionEvent.OpenContactInfo(CONTACT_EMAIL))
            }
        }

    @Test
    fun `test that onMessageAction opens the chat with the contacts when the action is send message`() =
        runTest {
            val messages = listOf(contact())
            getChatFromContactMessagesUseCase.stub {
                onBlocking { invoke(messages) } doReturn OTHER_CHAT_ID
            }

            underTest.uiState.test {
                awaitDataState()
                underTest.onMessageAction(MessageAction.SendMessage, messages)

                assertThat(awaitActionEvent()).isEqualTo(ChatRoomActionEvent.OpenChat(OTHER_CHAT_ID))
            }
        }

    @Test
    fun `test that onMessageAction does not open a chat when the chat with the contacts cannot be found`() =
        runTest {
            getChatFromContactMessagesUseCase.stub {
                onBlocking { invoke(any()) } doThrow RuntimeException()
            }

            underTest.uiState.test {
                awaitDataState()
                underTest.onMessageAction(MessageAction.SendMessage, listOf(contact()))

                expectNoEvents()
            }
        }

    @Test
    fun `test that onMessageAction shows the invitation of one contact when the action is invite`() =
        runTest {
            inviteContactWithHandleUseCase.stub {
                onBlocking { invoke(CONTACT_EMAIL, CONTACT_HANDLE, null) } doReturn
                        InviteContactRequest.Sent
            }

            underTest.uiState.test {
                awaitDataState()
                underTest.onMessageAction(MessageAction.Invite, listOf(contact()))

                assertThat(awaitMessageEvent()).isEqualTo(
                    ChatRoomActionMessage.ContactInvited(CONTACT_EMAIL, InviteContactRequest.Sent)
                )
            }
        }

    @Test
    fun `test that onMessageAction shows a failed invitation when the contact cannot be invited`() =
        runTest {
            inviteContactWithHandleUseCase.stub {
                onBlocking { invoke(any(), any(), anyOrNull()) } doThrow RuntimeException()
            }

            underTest.uiState.test {
                awaitDataState()
                underTest.onMessageAction(MessageAction.Invite, listOf(contact()))

                assertThat(awaitMessageEvent())
                    .isEqualTo(ChatRoomActionMessage.ContactInvited(CONTACT_EMAIL, null))
            }
        }

    @Test
    fun `test that onMessageAction counts the invitations when several contacts are invited`() =
        runTest {
            inviteContactWithHandleUseCase.stub {
                onBlocking { invoke("a@mega.nz", 1L, null) } doReturn InviteContactRequest.Sent
                onBlocking { invoke("b@mega.nz", 2L, null) } doReturn
                        InviteContactRequest.AlreadySent
                onBlocking { invoke("c@mega.nz", 3L, null) } doThrow RuntimeException()
                onBlocking { invoke("d@mega.nz", 4L, null) } doReturn
                        InviteContactRequest.InvalidEmail
            }
            val messages = listOf(
                contact("a@mega.nz", 1L),
                contact("b@mega.nz", 2L),
                contact("c@mega.nz", 3L),
                contact("d@mega.nz", 4L),
            )

            underTest.uiState.test {
                awaitDataState()
                underTest.onMessageAction(MessageAction.Invite, messages)

                assertThat(awaitMessageEvent()).isEqualTo(
                    ChatRoomActionMessage.ContactsInvited(
                        sentCount = 1,
                        alreadySentCount = 1,
                        failedCount = 2,
                    )
                )
            }
        }

    @Test
    fun `test that onMessageAction sends each message again when the action is retry`() = runTest {
        val first = text(id = 1L)
        val second = text(id = 2L)
        resendMessageUseCase.stub { onBlocking { invoke(first) } doThrow RuntimeException() }

        underTest.onMessageAction(MessageAction.Retry, listOf(first, second))

        verify(resendMessageUseCase).invoke(first)
        verify(resendMessageUseCase).invoke(second)
    }

    @Test
    fun `test that onMessageAction resumes the transfers when the action is resume transfers`() =
        runTest {
            underTest.onMessageAction(MessageAction.ResumeTransfers, listOf(text(id = 1L)))

            verify(pauseTransfersQueueUseCase).invoke(false)
        }

    @Test
    fun `test that onMessageAction does nothing when the action is select`() = runTest {
        underTest.uiState.test {
            awaitDataState()
            underTest.onMessageAction(MessageAction.Select, listOf(text(id = 1L)))

            expectNoEvents()
        }
    }

    @Test
    fun `test that onDeleteConfirmed deletes the messages`() = runTest {
        val messages = listOf(text(id = 1L), text(id = 2L))

        underTest.onDeleteConfirmed(messages)

        verify(deleteMessagesUseCase).invoke(messages)
    }

    @Test
    fun `test that onForwardMessages shows the forward result`() = runTest {
        val messages = listOf(text(id = 1L))
        val results = listOf(ForwardResult.Success(OTHER_CHAT_ID))
        val expected = ForwardMessagesResult.AllSucceeded(OTHER_CHAT_ID, 1)
        forwardMessagesUseCase.stub {
            onBlocking { invoke(messages, listOf(OTHER_CHAT_ID), null) } doReturn results
        }
        whenever(forwardMessagesResultMapper(results, 1)) doReturn expected

        underTest.uiState.test {
            awaitDataState()
            underTest.onForwardMessages(messages, listOf(OTHER_CHAT_ID), null)

            assertThat(awaitMessageEvent()).isEqualTo(ChatRoomActionMessage.Forwarded(expected))
        }
    }

    @Test
    fun `test that onForwardMessages shows the contacts count when no chat can be created`() =
        runTest {
            forwardMessagesUseCase.stub {
                onBlocking { invoke(any(), anyOrNull(), anyOrNull()) } doThrow CreateChatException()
            }

            underTest.uiState.test {
                awaitDataState()
                underTest.onForwardMessages(listOf(text(id = 1L)), emptyList(), listOf(5L, 6L))

                assertThat(awaitMessageEvent())
                    .isEqualTo(ChatRoomActionMessage.ForwardChatNotCreated(contactsCount = 2))
            }
        }

    @Test
    fun `test that onForwardMessages shows nothing when the forward fails for another reason`() =
        runTest {
            forwardMessagesUseCase.stub {
                onBlocking { invoke(any(), anyOrNull(), anyOrNull()) } doThrow RuntimeException()
            }

            underTest.uiState.test {
                awaitDataState()
                underTest.onForwardMessages(listOf(text(id = 1L)), listOf(OTHER_CHAT_ID), null)

                expectNoEvents()
            }
        }

    @Test
    fun `test that the chat room is left when the user asks to leave it`() = runTest {
        leaveChatRequests.emit(CHAT_ID)

        verify(leaveChatUseCase).invoke(CHAT_ID)
    }

    @Test
    fun `test that the chat room is not left when the user asks to leave another chat`() =
        runTest {
            leaveChatRequests.emit(OTHER_CHAT_ID)

            verifyNoInteractions(leaveChatUseCase)
        }

    @Test
    fun `test that a failure to leave the chat room is shown`() = runTest {
        leaveChatUseCase.stub { onBlocking { invoke(CHAT_ID) } doThrow RuntimeException() }

        underTest.uiState.test {
            awaitDataState()
            leaveChatRequests.emit(CHAT_ID)

            assertThat(awaitMessageEvent()).isEqualTo(ChatRoomActionMessage.LeaveChatFailed)
        }
    }

    @Test
    fun `test that onActionEventConsumed clears the action event`() = runTest {
        underTest.uiState.test {
            awaitDataState()
            underTest.onMessageAction(MessageAction.EditLocation, listOf(text(id = MESSAGE_ID)))
            awaitActionEvent()

            underTest.onActionEventConsumed()

            assertThat(awaitDataState().actionEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that onMessageEventConsumed clears the message event`() = runTest {
        leaveChatUseCase.stub { onBlocking { invoke(CHAT_ID) } doThrow RuntimeException() }

        underTest.uiState.test {
            awaitDataState()
            leaveChatRequests.emit(CHAT_ID)
            awaitMessageEvent()

            underTest.onMessageEventConsumed()

            assertThat(awaitDataState().messageEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    private fun text(id: Long, content: String? = null, time: Long = 0L): TypedMessage =
        mock<TypedMessage> {
            on { msgId } doReturn id
            on { this.content } doReturn content
            on { this.time } doReturn time
        }

    private fun contact(
        email: String = CONTACT_EMAIL,
        handle: Long = CONTACT_HANDLE,
    ): ContactAttachmentMessage = mock {
        on { contactEmail } doReturn email
        on { contactHandle } doReturn handle
    }

    private suspend fun ReceiveTurbine<ChatRoomActionsUiState>.awaitActionEvent(): ChatRoomActionEvent =
        (awaitDataState { it.actionEvent is StateEventWithContentTriggered }.actionEvent
                as StateEventWithContentTriggered).content

    private suspend fun ReceiveTurbine<ChatRoomActionsUiState>.awaitMessageEvent(): ChatRoomActionMessage =
        (awaitDataState { it.messageEvent is StateEventWithContentTriggered }.messageEvent
                as StateEventWithContentTriggered).content

    private fun reaction(emoji: String, vararg userHandles: Long) = UIReaction(
        reaction = emoji,
        count = userHandles.size,
        hasMe = MY_HANDLE in userHandles,
        userList = userHandles.map { UIReactionUser(userHandle = it) },
    )

    private suspend fun ReceiveTurbine<ChatRoomActionsUiState>.awaitDataState(
        predicate: (ChatRoomActionsUiState.Data) -> Boolean = { true },
    ): ChatRoomActionsUiState.Data {
        var item = awaitItem()
        while (item !is ChatRoomActionsUiState.Data || !predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private companion object {
        const val CHAT_ID = 1L
        const val MESSAGE_ID = 2L
        const val MY_HANDLE = 3L
        const val OTHER_HANDLE = 4L
        const val OTHER_CHAT_ID = 5L
        const val CONTACT_HANDLE = 6L
        const val CONTACT_EMAIL = "contact@mega.nz"
    }
}
