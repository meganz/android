package mega.privacy.android.feature.chat.room.actions

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.usecase.chat.message.reactions.AddReactionUseCase
import mega.privacy.android.domain.usecase.chat.message.reactions.DeleteReactionUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.GetParticipantFullNameUseCase
import mega.privacy.android.domain.usecase.transfers.paused.MonitorPausedTransfersUseCase
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.components.reaction.model.UIReactionUser
import mega.privacy.android.feature.chat.room.actions.mapper.ApplicableMessageActionsMapper
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionsUiState
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class ChatRoomActionsViewModelTest {

    private lateinit var underTest: ChatRoomActionsViewModel
    private lateinit var applicationScope: CoroutineScope
    private lateinit var pausedTransfers: MutableStateFlow<Boolean>

    private val monitorPausedTransfersUseCase = mock<MonitorPausedTransfersUseCase>()
    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()
    private val getParticipantFullNameUseCase = mock<GetParticipantFullNameUseCase>()
    private val addReactionUseCase = mock<AddReactionUseCase>()
    private val deleteReactionUseCase = mock<DeleteReactionUseCase>()
    private val applicableMessageActionsMapper = mock<ApplicableMessageActionsMapper>()

    @BeforeEach
    fun setUp() {
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        pausedTransfers = MutableStateFlow(false)
        monitorPausedTransfersUseCase.stub { on { invoke() } doReturn pausedTransfers }
        getMyUserHandleUseCase.stub { onBlocking { invoke() } doReturn MY_HANDLE }

        underTest = ChatRoomActionsViewModel(
            monitorPausedTransfersUseCase = monitorPausedTransfersUseCase,
            getMyUserHandleUseCase = getMyUserHandleUseCase,
            getParticipantFullNameUseCase = getParticipantFullNameUseCase,
            addReactionUseCase = addReactionUseCase,
            deleteReactionUseCase = deleteReactionUseCase,
            applicableMessageActionsMapper = applicableMessageActionsMapper,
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
            applicableMessageActionsMapper,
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
    }
}
