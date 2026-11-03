package mega.privacy.android.feature.chat.meeting.guest

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.ChatRequest
import mega.privacy.android.domain.usecase.CheckChatLinkUseCase
import mega.privacy.android.domain.usecase.chat.IsMeetingEndedUseCase
import mega.privacy.android.feature.chat.meeting.guest.model.JoinMeetingAsGuestUiState
import mega.privacy.android.feature.chat.meeting.guest.model.MeetingLinkStatus
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

@ExtendWith(CoroutineMainDispatcherExtension::class)
class JoinMeetingAsGuestViewModelTest {

    private lateinit var underTest: JoinMeetingAsGuestViewModel

    private val checkChatLinkUseCase = mock<CheckChatLinkUseCase>()
    private val isMeetingEndedUseCase = mock<IsMeetingEndedUseCase>()

    private val chatRequest = mock<ChatRequest> {
        on { this.privilege } doReturn PRIVILEGE
        on { this.handleList } doReturn HANDLES
    }

    @BeforeEach
    fun setUp() {
        underTest = JoinMeetingAsGuestViewModel(
            checkChatLinkUseCase = checkChatLinkUseCase,
            isMeetingEndedUseCase = isMeetingEndedUseCase,
            meetingLink = MEETING_LINK,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(checkChatLinkUseCase, isMeetingEndedUseCase)
    }

    @Test
    fun `test that initial state is Ready`() = runTest {
        assertThat(underTest.uiState.value).isEqualTo(JoinMeetingAsGuestUiState.Ready)
    }

    @Test
    fun `test that onJoin emits CheckingLink while the link check runs`() = runTest {
        stubPendingLinkCheck()

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(JoinMeetingAsGuestUiState.Ready)
            underTest.onJoin()
            assertThat(awaitItem()).isEqualTo(JoinMeetingAsGuestUiState.CheckingLink)
        }
    }

    @Test
    fun `test that onJoin triggers Open when the meeting has not ended`() = runTest {
        stubLinkCheck(isEnded = false)

        underTest.uiState.test {
            underTest.onJoin()
            val event = awaitLinkChecked().linkStatusEvent
            assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
            assertThat((event as StateEventWithContentTriggered).content)
                .isEqualTo(MeetingLinkStatus.Open)
        }
    }

    @Test
    fun `test that onJoin triggers Ended when the meeting has ended`() = runTest {
        stubLinkCheck(isEnded = true)

        underTest.uiState.test {
            underTest.onJoin()
            val event = awaitLinkChecked().linkStatusEvent
            assertThat((event as StateEventWithContentTriggered).content)
                .isEqualTo(MeetingLinkStatus.Ended)
        }
    }

    @Test
    fun `test that onJoin checks the meeting with the privilege and the handles of the link`() =
        runTest {
            stubLinkCheck(isEnded = false)

            underTest.uiState.test {
                underTest.onJoin()
                awaitLinkChecked()
            }

            verify(isMeetingEndedUseCase).invoke(PRIVILEGE, HANDLES)
        }

    @Test
    fun `test that onJoin returns to Ready when the link check fails`() = runTest {
        val result = stubPendingLinkCheck()

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(JoinMeetingAsGuestUiState.Ready)
            underTest.onJoin()
            assertThat(awaitItem()).isEqualTo(JoinMeetingAsGuestUiState.CheckingLink)
            result.completeExceptionally(RuntimeException("Failed"))
            assertThat(awaitItem()).isEqualTo(JoinMeetingAsGuestUiState.Ready)
        }
    }

    @Test
    fun `test that onJoin checks the link again when the previous check failed`() = runTest {
        val results = ArrayDeque(
            listOf(CompletableDeferred<ChatRequest>(), CompletableDeferred(chatRequest))
        )
        val firstResult = results.first()
        checkChatLinkUseCase.stub {
            onBlocking { invoke(MEETING_LINK) } doSuspendableAnswer { results.removeFirst().await() }
        }
        isMeetingEndedUseCase.stub {
            onBlocking { invoke(PRIVILEGE, HANDLES) } doReturn false
        }

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(JoinMeetingAsGuestUiState.Ready)
            underTest.onJoin()
            assertThat(awaitItem()).isEqualTo(JoinMeetingAsGuestUiState.CheckingLink)
            firstResult.completeExceptionally(RuntimeException("Failed"))
            assertThat(awaitItem()).isEqualTo(JoinMeetingAsGuestUiState.Ready)
            underTest.onJoin()
            awaitLinkChecked()
        }

        verify(checkChatLinkUseCase, times(2)).invoke(MEETING_LINK)
    }

    @Test
    fun `test that onJoin does not check the link again after a successful check`() = runTest {
        stubLinkCheck(isEnded = false)

        underTest.uiState.test {
            underTest.onJoin()
            awaitLinkChecked()
            underTest.onJoin()
            expectNoEvents()
        }

        verify(checkChatLinkUseCase).invoke(MEETING_LINK)
    }

    @Test
    fun `test that onLinkStatusEventConsumed consumes the link status event`() = runTest {
        stubLinkCheck(isEnded = false)

        underTest.uiState.test {
            underTest.onJoin()
            awaitLinkChecked()
            underTest.onLinkStatusEventConsumed()
            assertThat(awaitItem()).isEqualTo(
                JoinMeetingAsGuestUiState.LinkChecked(StateEventWithContentConsumed)
            )
        }
    }

    private fun stubPendingLinkCheck(): CompletableDeferred<ChatRequest> {
        val result = CompletableDeferred<ChatRequest>()
        checkChatLinkUseCase.stub {
            onBlocking { invoke(MEETING_LINK) } doSuspendableAnswer { result.await() }
        }
        return result
    }

    private fun stubLinkCheck(isEnded: Boolean) {
        checkChatLinkUseCase.stub {
            onBlocking { invoke(MEETING_LINK) } doReturn chatRequest
        }
        isMeetingEndedUseCase.stub {
            onBlocking { invoke(PRIVILEGE, HANDLES) } doReturn isEnded
        }
    }

    private suspend fun ReceiveTurbine<JoinMeetingAsGuestUiState>.awaitLinkChecked():
            JoinMeetingAsGuestUiState.LinkChecked {
        var item = awaitItem()
        while (item !is JoinMeetingAsGuestUiState.LinkChecked) {
            item = awaitItem()
        }
        return item
    }

    private companion object {
        const val MEETING_LINK = "https://mega.app/chat/abcdefgh#0123456789abcdef"
        const val PRIVILEGE = 2
        val HANDLES = listOf(1L)
    }
}
