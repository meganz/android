package mega.privacy.android.domain.usecase.call

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.ChatRequest
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.repository.CallRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AnswerChatCallUseCaseTest {

    private lateinit var underTest: AnswerChatCallUseCase

    private val callRepository = mock<CallRepository>()
    private val stopIncomingCallAlertUseCase = mock<StopIncomingCallAlertUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = AnswerChatCallUseCase(
            callRepository = callRepository,
            stopIncomingCallAlertUseCase = stopIncomingCallAlertUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(callRepository, stopIncomingCallAlertUseCase)
    }

    @Test
    fun `test that invoke throws when the chat id is invalid`() = runTest {
        assertThrows<IllegalStateException> {
            underTest(chatId = -1L, video = false, audio = true)
        }

        verifyNoInteractions(callRepository, stopIncomingCallAlertUseCase)
    }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(
        value = ChatCallStatus::class,
        names = ["UserNoPresent", "TerminatingUserParticipation", "Destroyed"],
        mode = EnumSource.Mode.EXCLUDE,
    )
    fun `test that invoke stops the incoming call alert when the user already participates`(
        status: ChatCallStatus,
    ) = runTest {
        whenever(callRepository.getChatCall(CHAT_ID))
            .thenReturn(ChatCall(chatId = CHAT_ID, callId = CALL_ID, status = status))

        underTest(chatId = CHAT_ID, video = false, audio = true)

        verify(stopIncomingCallAlertUseCase).invoke(CHAT_ID)
    }

    @Test
    fun `test that invoke stops the incoming call alert after the call is answered`() = runTest {
        val request = mock<ChatRequest> { on { chatHandle } doReturn CHAT_ID }
        whenever(callRepository.getChatCall(anyOrNull())).thenReturn(null)
        whenever(callRepository.answerChatCall(CHAT_ID, false, true)).thenReturn(request)

        underTest(chatId = CHAT_ID, video = false, audio = true)

        inOrder(callRepository, stopIncomingCallAlertUseCase) {
            verify(callRepository).answerChatCall(CHAT_ID, false, true)
            verify(stopIncomingCallAlertUseCase).invoke(CHAT_ID)
        }
    }

    @Test
    fun `test that invoke does not stop the incoming call alert when the answer fails`() =
        runTest {
            whenever(callRepository.getChatCall(anyOrNull())).thenReturn(null)
            whenever(callRepository.answerChatCall(CHAT_ID, false, true))
                .thenThrow(RuntimeException())

            assertThrows<RuntimeException> {
                underTest(chatId = CHAT_ID, video = false, audio = true)
            }

            verifyNoInteractions(stopIncomingCallAlertUseCase)
        }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(
        value = ChatCallStatus::class,
        names = ["UserNoPresent", "TerminatingUserParticipation", "Destroyed"],
        mode = EnumSource.Mode.EXCLUDE,
    )
    fun `test that invoke returns the current call without answering when the user already participates`(
        status: ChatCallStatus,
    ) = runTest {
        val currentCall = ChatCall(chatId = CHAT_ID, callId = CALL_ID, status = status)
        whenever(callRepository.getChatCall(CHAT_ID)).thenReturn(currentCall)

        val actual = underTest(chatId = CHAT_ID, video = false, audio = true)

        assertThat(actual).isEqualTo(currentCall)
        verify(callRepository, never()).answerChatCall(any(), any(), any())
    }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(
        value = ChatCallStatus::class,
        names = ["UserNoPresent", "TerminatingUserParticipation", "Destroyed"],
    )
    fun `test that invoke answers the call when the user does not participate`(
        status: ChatCallStatus,
    ) = runTest {
        val currentCall = ChatCall(chatId = CHAT_ID, callId = CALL_ID, status = status)
        val answeredCall =
            ChatCall(chatId = CHAT_ID, callId = CALL_ID, status = ChatCallStatus.Joining)
        val request = mock<ChatRequest> { on { chatHandle } doReturn CHAT_ID }
        whenever(callRepository.getChatCall(CHAT_ID)).thenReturn(currentCall, answeredCall)
        whenever(callRepository.answerChatCall(CHAT_ID, true, false)).thenReturn(request)

        val actual = underTest(chatId = CHAT_ID, video = true, audio = false)

        assertThat(actual).isEqualTo(answeredCall)
        verify(callRepository).answerChatCall(CHAT_ID, true, false)
    }

    @Test
    fun `test that invoke answers the call when there is no current call`() = runTest {
        val answeredCall =
            ChatCall(chatId = CHAT_ID, callId = CALL_ID, status = ChatCallStatus.Joining)
        val request = mock<ChatRequest> { on { chatHandle } doReturn CHAT_ID }
        whenever(callRepository.getChatCall(anyOrNull())).thenReturn(null, answeredCall)
        whenever(callRepository.answerChatCall(CHAT_ID, false, true)).thenReturn(request)

        val actual = underTest(chatId = CHAT_ID, video = false, audio = true)

        assertThat(actual).isEqualTo(answeredCall)
        verify(callRepository).answerChatCall(CHAT_ID, false, true)
    }

    private companion object {
        const val CHAT_ID = 123L
        const val CALL_ID = 456L
    }
}
