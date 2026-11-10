package mega.privacy.android.feature.chat.meeting.join

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.ChatRequest
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.usecase.CheckChatLinkUseCase
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.chat.IsMeetingEndedUseCase
import mega.privacy.android.domain.usecase.chat.link.JoinPublicChatUseCase
import mega.privacy.android.feature.chat.meeting.join.model.JoinMeetingUiState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

@ExtendWith(CoroutineMainDispatcherExtension::class)
class JoinMeetingViewModelTest {

    private lateinit var underTest: JoinMeetingViewModel

    private val checkChatLinkUseCase = mock<CheckChatLinkUseCase>()
    private val isMeetingEndedUseCase = mock<IsMeetingEndedUseCase>()
    private val getChatRoomUseCase = mock<GetChatRoomUseCase>()
    private val joinPublicChatUseCase = mock<JoinPublicChatUseCase>()

    private val chatRequest = mock<ChatRequest> {
        on { this.privilege } doReturn PRIVILEGE
        on { this.handleList } doReturn HANDLES
    }

    @BeforeEach
    fun setUp() {
        checkChatLinkUseCase.stub {
            onBlocking { invoke(LINK) } doReturn chatRequest
        }
        isMeetingEndedUseCase.stub {
            onBlocking { invoke(PRIVILEGE, HANDLES) } doReturn false
        }
        createViewModel(publicChatHandle = null)
    }

    @AfterEach
    fun tearDown() {
        reset(
            checkChatLinkUseCase,
            isMeetingEndedUseCase,
            getChatRoomUseCase,
            joinPublicChatUseCase,
        )
    }

    @Test
    fun `test that initial state is Ready without a join failure`() = runTest {
        assertThat(underTest.uiState.value)
            .isEqualTo(JoinMeetingUiState.Ready(joinFailedEvent = consumed))
    }

    @Test
    fun `test that onJoin emits Joined without joining the chat when the user is a participant`() =
        runTest {
            stubChatRoom(ownPrivilege = ChatRoomPermission.Standard)

            underTest.uiState.test {
                underTest.onJoin()

                assertThat(awaitFinalState()).isEqualTo(JoinMeetingUiState.Joined)
            }
            verify(joinPublicChatUseCase, never()).invoke(any(), anyOrNull())
        }

    @ParameterizedTest(name = "when the own privilege is {0}")
    @EnumSource(
        value = ChatRoomPermission::class,
        names = ["ReadOnly", "Standard", "Moderator"],
        mode = EnumSource.Mode.EXCLUDE,
    )
    fun `test that onJoin auto joins the chat when the user is not a participant`(
        ownPrivilege: ChatRoomPermission,
    ) = runTest {
        stubChatRoom(ownPrivilege = ownPrivilege)

        underTest.uiState.test {
            underTest.onJoin()

            assertThat(awaitFinalState()).isEqualTo(JoinMeetingUiState.Joined)
        }
        verify(joinPublicChatUseCase).invoke(CHAT_ID, null)
    }

    @Test
    fun `test that onJoin auto joins the chat when the chat is a preview`() = runTest {
        stubChatRoom(ownPrivilege = ChatRoomPermission.ReadOnly, isPreview = true)

        underTest.uiState.test {
            underTest.onJoin()

            assertThat(awaitFinalState()).isEqualTo(JoinMeetingUiState.Joined)
        }
        verify(joinPublicChatUseCase).invoke(CHAT_ID, null)
    }

    @Test
    fun `test that onJoin auto joins the chat when the chat room is not available`() = runTest {
        getChatRoomUseCase.stub {
            onBlocking { invoke(CHAT_ID) } doReturn null
        }

        underTest.uiState.test {
            underTest.onJoin()

            assertThat(awaitFinalState()).isEqualTo(JoinMeetingUiState.Joined)
        }
        verify(joinPublicChatUseCase).invoke(CHAT_ID, null)
    }

    @Test
    fun `test that onJoin rejoins the chat with the public handle when the user was removed`() =
        runTest {
            createViewModel(publicChatHandle = PUBLIC_CHAT_HANDLE)
            stubChatRoom(ownPrivilege = ChatRoomPermission.Removed)

            underTest.uiState.test {
                underTest.onJoin()

                assertThat(awaitFinalState()).isEqualTo(JoinMeetingUiState.Joined)
            }
            verify(joinPublicChatUseCase).invoke(CHAT_ID, PUBLIC_CHAT_HANDLE)
        }

    @Test
    fun `test that onJoin auto joins the chat when a public handle exists but the user was not removed`() =
        runTest {
            createViewModel(publicChatHandle = PUBLIC_CHAT_HANDLE)
            stubChatRoom(ownPrivilege = ChatRoomPermission.Unknown)

            underTest.uiState.test {
                underTest.onJoin()

                assertThat(awaitFinalState()).isEqualTo(JoinMeetingUiState.Joined)
            }
            verify(joinPublicChatUseCase).invoke(CHAT_ID, null)
        }

    @Test
    fun `test that onJoin emits MeetingEnded without joining the chat when the meeting has ended`() =
        runTest {
            isMeetingEndedUseCase.stub {
                onBlocking { invoke(PRIVILEGE, HANDLES) } doReturn true
            }

            underTest.uiState.test {
                underTest.onJoin()

                assertThat(awaitFinalState()).isEqualTo(JoinMeetingUiState.MeetingEnded)
            }
            verify(joinPublicChatUseCase, never()).invoke(any(), anyOrNull())
        }

    @Test
    fun `test that onJoin emits Ready with a join failure when the link check fails`() = runTest {
        checkChatLinkUseCase.stub {
            onBlocking { invoke(LINK) } doThrow RuntimeException("Link check failed")
        }

        underTest.uiState.test {
            underTest.onJoin()

            assertThat(awaitFinalState())
                .isEqualTo(JoinMeetingUiState.Ready(joinFailedEvent = triggered))
        }
        verify(joinPublicChatUseCase, never()).invoke(any(), anyOrNull())
    }

    @Test
    fun `test that onJoin emits Ready with a join failure when the join fails`() = runTest {
        stubChatRoom(ownPrivilege = ChatRoomPermission.Unknown)
        joinPublicChatUseCase.stub {
            onBlocking { invoke(CHAT_ID, null) } doThrow RuntimeException("Join failed")
        }

        underTest.uiState.test {
            underTest.onJoin()

            assertThat(awaitFinalState())
                .isEqualTo(JoinMeetingUiState.Ready(joinFailedEvent = triggered))
        }
    }

    @Test
    fun `test that onJoin joins again after a failed join`() = runTest {
        stubChatRoom(ownPrivilege = ChatRoomPermission.Unknown)
        joinPublicChatUseCase.stub {
            onBlocking { invoke(CHAT_ID, null) }
                .doThrow(RuntimeException("Join failed"))
                .doReturn(Unit)
        }

        underTest.uiState.test {
            underTest.onJoin()
            assertThat(awaitFinalState())
                .isEqualTo(JoinMeetingUiState.Ready(joinFailedEvent = triggered))

            underTest.onJoin()
            assertThat(awaitFinalState()).isEqualTo(JoinMeetingUiState.Joined)
        }
        verify(joinPublicChatUseCase, times(2)).invoke(CHAT_ID, null)
    }

    @Test
    fun `test that onJoin does nothing after a successful join`() = runTest {
        stubChatRoom(ownPrivilege = ChatRoomPermission.Unknown)

        underTest.uiState.test {
            underTest.onJoin()
            assertThat(awaitFinalState()).isEqualTo(JoinMeetingUiState.Joined)

            underTest.onJoin()
            expectNoEvents()
        }
        verify(joinPublicChatUseCase).invoke(CHAT_ID, null)
    }

    @Test
    fun `test that onJoinFailedEventConsumed emits Ready without a join failure`() = runTest {
        checkChatLinkUseCase.stub {
            onBlocking { invoke(LINK) } doThrow RuntimeException("Link check failed")
        }

        underTest.uiState.test {
            underTest.onJoin()
            assertThat(awaitFinalState())
                .isEqualTo(JoinMeetingUiState.Ready(joinFailedEvent = triggered))

            underTest.onJoinFailedEventConsumed()
            assertThat(awaitItem())
                .isEqualTo(JoinMeetingUiState.Ready(joinFailedEvent = consumed))
        }
    }

    private fun createViewModel(publicChatHandle: Long?) {
        underTest = JoinMeetingViewModel(
            checkChatLinkUseCase = checkChatLinkUseCase,
            isMeetingEndedUseCase = isMeetingEndedUseCase,
            getChatRoomUseCase = getChatRoomUseCase,
            joinPublicChatUseCase = joinPublicChatUseCase,
            args = JoinMeetingViewModel.Args(
                chatId = CHAT_ID,
                link = LINK,
                publicChatHandle = publicChatHandle,
            ),
        )
    }

    private fun stubChatRoom(ownPrivilege: ChatRoomPermission, isPreview: Boolean = false) {
        val chatRoom = mock<ChatRoom> {
            on { this.ownPrivilege } doReturn ownPrivilege
            on { this.isPreview } doReturn isPreview
        }
        getChatRoomUseCase.stub {
            onBlocking { invoke(CHAT_ID) } doReturn chatRoom
        }
    }

    /**
     * Skips the initial state and [JoinMeetingUiState.Joining], and returns the state that ends
     * the join attempt.
     */
    private suspend fun ReceiveTurbine<JoinMeetingUiState>.awaitFinalState(): JoinMeetingUiState {
        var item = awaitItem()
        while (item == JoinMeetingUiState.Joining || item == initialState) {
            item = awaitItem()
        }
        return item
    }

    private companion object {
        const val CHAT_ID = 123L
        const val PUBLIC_CHAT_HANDLE = 456L
        const val PRIVILEGE = 7
        const val LINK = "https://mega.nz/chat/abcdefgh#ijklmnop"
        val HANDLES = listOf(789L)
        val initialState = JoinMeetingUiState.Ready(joinFailedEvent = consumed)
    }
}
