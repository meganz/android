package mega.privacy.android.feature.chat.room.reactions

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.chat.messages.reactions.Reaction
import mega.privacy.android.domain.entity.contacts.User
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.entity.user.UserVisibility
import mega.privacy.android.domain.usecase.chat.message.reactions.GetReactionsUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.GetParticipantFullNameUseCase
import mega.privacy.android.domain.usecase.contact.GetUserUseCase
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.components.reaction.model.UIReactionUser
import mega.privacy.android.feature.chat.room.mapper.UiReactionMapper
import mega.privacy.android.feature.chat.room.reactions.model.ChatReactionsInfoUiState
import mega.privacy.android.feature.chat.room.reactions.model.ReactionUserClick
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
class ChatReactionsInfoViewModelTest {

    private lateinit var underTest: ChatReactionsInfoViewModel

    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()
    private val getReactionsUseCase = mock<GetReactionsUseCase>()
    private val getParticipantFullNameUseCase = mock<GetParticipantFullNameUseCase>()
    private val getUserUseCase = mock<GetUserUseCase>()
    private val uiReactionMapper = mock<UiReactionMapper>()

    private val reactions = listOf(
        Reaction(reaction = "a", count = 2, userHandles = listOf(MY_HANDLE, OTHER_HANDLE), hasMe = true),
        Reaction(reaction = "b", count = 1, userHandles = listOf(OTHER_HANDLE), hasMe = false),
    )
    private val uiReactions = persistentListOf(
        uiReaction("a", MY_HANDLE, OTHER_HANDLE),
        uiReaction("b", OTHER_HANDLE),
    )

    @BeforeEach
    fun setUp() {
        getMyUserHandleUseCase.stub { onBlocking { invoke() } doReturn MY_HANDLE }
        getReactionsUseCase.stub {
            onBlocking { invoke(CHAT_ID, MESSAGE_ID, MY_HANDLE) } doReturn reactions
        }
        whenever(uiReactionMapper(reactions)) doReturn uiReactions
        getParticipantFullNameUseCase.stub {
            onBlocking { invoke(MY_HANDLE) } doReturn "Me Myself"
            onBlocking { invoke(OTHER_HANDLE) } doReturn "Other User"
        }

        underTest = ChatReactionsInfoViewModel(
            getMyUserHandleUseCase = getMyUserHandleUseCase,
            getReactionsUseCase = getReactionsUseCase,
            getParticipantFullNameUseCase = getParticipantFullNameUseCase,
            getUserUseCase = getUserUseCase,
            uiReactionMapper = uiReactionMapper,
            args = ChatReactionsInfoViewModel.Args(chatId = CHAT_ID, messageId = MESSAGE_ID),
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            getMyUserHandleUseCase,
            getReactionsUseCase,
            getParticipantFullNameUseCase,
            getUserUseCase,
            uiReactionMapper,
        )
    }

    @Test
    fun `test that uiState shows the reactions of the message before the names are resolved`() =
        runTest {
            getParticipantFullNameUseCase.stub {
                onBlocking { invoke(any()) } doSuspendableAnswer { awaitCancellation() }
            }

            underTest.uiState.test {
                val actual = awaitDataState()

                assertThat(actual.reactions).isEqualTo(uiReactions)
                assertThat(actual.userClickEvent).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that uiState shows the full names of the users who gave the reactions`() = runTest {
        underTest.uiState.test {
            val actual = awaitDataState { state ->
                state.reactions.all { reaction -> reaction.userList.all { it.name.isNotEmpty() } }
            }

            assertThat(actual.reactions.map { it.reaction }).containsExactly("a", "b").inOrder()
            assertThat(actual.reactions.first().userList.map { it.name })
                .containsExactly("Me Myself", "Other User").inOrder()
            assertThat(actual.reactions.last().userList.map { it.name })
                .containsExactly("Other User")
        }
    }

    @Test
    fun `test that uiState leaves the name empty when the name cannot be resolved`() = runTest {
        getParticipantFullNameUseCase.stub {
            onBlocking { invoke(any()) } doThrow RuntimeException()
        }

        underTest.uiState.test {
            val actual = awaitDataState()

            assertThat(actual.reactions.flatMap { it.userList }.map { it.name })
                .containsExactly("", "", "")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that uiState has the handle of the current user`() = runTest {
        underTest.uiState.test {
            assertThat(awaitDataState().myUserHandle).isEqualTo(MY_HANDLE)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that uiState has no handle of the current user when the handle cannot be loaded`() =
        runTest {
            getMyUserHandleUseCase.stub { onBlocking { invoke() } doThrow RuntimeException() }
            getReactionsUseCase.stub {
                onBlocking { invoke(CHAT_ID, MESSAGE_ID, -1L) } doReturn reactions
            }

            underTest.uiState.test {
                val actual = awaitDataState()

                assertThat(actual.myUserHandle).isNull()
                assertThat(actual.reactions.map { it.reaction }).containsExactly("a", "b")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that uiState has no reactions when the reactions cannot be loaded`() = runTest {
        getReactionsUseCase.stub {
            onBlocking { invoke(any(), any(), any()) } doThrow RuntimeException()
        }

        underTest.uiState.test {
            assertThat(awaitDataState().reactions).isEmpty()
        }
    }

    @Test
    fun `test that onUserClick tells that the user is the current user when the current user is clicked`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()

                underTest.onUserClick(MY_HANDLE)

                assertThat(awaitUserClick()).isEqualTo(ReactionUserClick.Me)
            }
        }

    @Test
    fun `test that onUserClick opens the contact information when the user is a contact`() =
        runTest {
            stubUser(UserVisibility.Visible)

            underTest.uiState.test {
                awaitDataState()

                underTest.onUserClick(OTHER_HANDLE)

                assertThat(awaitUserClick()).isEqualTo(ReactionUserClick.Contact(OTHER_EMAIL))
            }
        }

    @ParameterizedTest(name = "visibility {0}")
    @EnumSource(value = UserVisibility::class, names = ["Visible"], mode = EnumSource.Mode.EXCLUDE)
    fun `test that onUserClick opens nothing when the user is not a contact`(
        visibility: UserVisibility,
    ) = runTest {
        stubUser(visibility)

        underTest.uiState.test {
            awaitDataState()

            underTest.onUserClick(OTHER_HANDLE)

            assertThat(awaitUserClick()).isEqualTo(ReactionUserClick.NotContact)
        }
    }

    @Test
    fun `test that onUserClick opens nothing when the user cannot be found`() = runTest {
        getUserUseCase.stub { onBlocking { invoke(UserId(OTHER_HANDLE)) } doThrow RuntimeException() }

        underTest.uiState.test {
            awaitDataState()

            underTest.onUserClick(OTHER_HANDLE)

            assertThat(awaitUserClick()).isEqualTo(ReactionUserClick.NotContact)
        }
    }

    @Test
    fun `test that onUserClickEventConsumed clears the user click event`() = runTest {
        underTest.uiState.test {
            awaitDataState()
            underTest.onUserClick(MY_HANDLE)
            awaitUserClick()

            underTest.onUserClickEventConsumed()

            assertThat(awaitDataState { it.userClickEvent == consumed() }.userClickEvent)
                .isEqualTo(consumed())
        }
    }

    private fun stubUser(visibility: UserVisibility) {
        getUserUseCase.stub {
            onBlocking { invoke(UserId(OTHER_HANDLE)) } doReturn User(
                handle = OTHER_HANDLE,
                email = OTHER_EMAIL,
                visibility = visibility,
                timestamp = 0L,
                userChanges = emptyList(),
            )
        }
    }

    private fun uiReaction(emoji: String, vararg userHandles: Long) = UIReaction(
        reaction = emoji,
        count = userHandles.size,
        hasMe = MY_HANDLE in userHandles,
        userList = userHandles.map { UIReactionUser(userHandle = it) },
    )

    private suspend fun ReceiveTurbine<ChatReactionsInfoUiState>.awaitUserClick(): ReactionUserClick =
        (awaitDataState { it.userClickEvent is StateEventWithContentTriggered }.userClickEvent
                as StateEventWithContentTriggered).content

    private suspend fun ReceiveTurbine<ChatReactionsInfoUiState>.awaitDataState(
        predicate: (ChatReactionsInfoUiState.Data) -> Boolean = { true },
    ): ChatReactionsInfoUiState.Data {
        var item = awaitItem()
        while (item !is ChatReactionsInfoUiState.Data || !predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private companion object {
        const val CHAT_ID = 1L
        const val MESSAGE_ID = 2L
        const val MY_HANDLE = 3L
        const val OTHER_HANDLE = 4L
        const val OTHER_EMAIL = "other@mega.nz"
    }
}
