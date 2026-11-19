package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.repository.SystemCallRepository
import mega.privacy.android.domain.usecase.chat.HoldChatCallUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HoldChatCallsDuringCellularCallUseCaseTest {

    private lateinit var underTest: HoldChatCallsDuringCellularCallUseCase

    private val systemCallRepository = mock<SystemCallRepository>()
    private val getCallHandleListUseCase = mock<GetCallHandleListUseCase>()
    private val getChatCallUseCase = mock<GetChatCallUseCase>()
    private val holdChatCallUseCase = mock<HoldChatCallUseCase>()

    private val chatId = 1L
    private val otherChatId = 2L

    @BeforeAll
    fun setUp() {
        underTest = HoldChatCallsDuringCellularCallUseCase(
            systemCallRepository = systemCallRepository,
            getCallHandleListUseCase = getCallHandleListUseCase,
            getChatCallUseCase = getChatCallUseCase,
            holdChatCallUseCase = holdChatCallUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(systemCallRepository, getCallHandleListUseCase, getChatCallUseCase, holdChatCallUseCase)
        whenever(systemCallRepository.isRegistered(any())).thenReturn(false)
    }

    @Test
    fun `test that invoke puts the active call on hold when a cellular call starts`() = runTest {
        stubCellularCallStates(true)
        stubCallsInProgress(call(chatId, isOnHold = false))

        underTest()

        verify(holdChatCallUseCase).invoke(chatId = chatId, setOnHold = true)
    }

    @Test
    fun `test that invoke does not change a call that is on hold when a cellular call starts`() =
        runTest {
            stubCellularCallStates(true)
            stubCallsInProgress(call(chatId, isOnHold = true))

            underTest()

            verifyNoInteractions(holdChatCallUseCase)
        }

    @Test
    fun `test that invoke does not change a call that is registered with the system`() =
        runTest {
            stubCellularCallStates(true)
            stubCallsInProgress(call(chatId, isOnHold = false))
            whenever(systemCallRepository.isRegistered(chatId)).thenReturn(true)

            underTest()

            verifyNoInteractions(holdChatCallUseCase)
        }

    @Test
    fun `test that invoke continues the call that it put on hold when the cellular call ends`() =
        runTest {
            stubCellularCallStates(true, false)
            stubCallsInProgress(call(chatId, isOnHold = false))
            whenever(getChatCallUseCase(chatId)).thenReturn(
                call(chatId, isOnHold = false),
                call(chatId, isOnHold = true),
            )

            underTest()

            verify(holdChatCallUseCase).invoke(chatId = chatId, setOnHold = true)
            verify(holdChatCallUseCase).invoke(chatId = chatId, setOnHold = false)
        }

    @Test
    fun `test that invoke does not continue a call that the user put on hold when the cellular call ends`() =
        runTest {
            stubCellularCallStates(true, false)
            stubCallsInProgress(call(chatId, isOnHold = true))

            underTest()

            verifyNoInteractions(holdChatCallUseCase)
        }

    @Test
    fun `test that invoke does not change a call that the user continued during the cellular call`() =
        runTest {
            stubCellularCallStates(true, false)
            stubCallsInProgress(call(chatId, isOnHold = false))
            whenever(getChatCallUseCase(chatId)).thenReturn(call(chatId, isOnHold = false))

            underTest()

            verify(holdChatCallUseCase, never()).invoke(chatId = chatId, setOnHold = false)
        }

    @Test
    fun `test that invoke does not continue a call that ended during the cellular call`() =
        runTest {
            stubCellularCallStates(true, false)
            stubCallsInProgress(call(chatId, isOnHold = false))
            whenever(getChatCallUseCase(chatId)).thenReturn(
                call(chatId, isOnHold = false),
                call(chatId, isOnHold = true, status = ChatCallStatus.Destroyed),
            )

            underTest()

            verify(holdChatCallUseCase, never()).invoke(chatId = chatId, setOnHold = false)
        }

    @Test
    fun `test that invoke does nothing when no cellular call starts`() = runTest {
        stubCellularCallStates(false)

        underTest()

        verifyNoInteractions(getCallHandleListUseCase, holdChatCallUseCase)
    }

    @Test
    fun `test that invoke puts the other calls on hold when one hold fails`() = runTest {
        stubCellularCallStates(true)
        stubCallsInProgress(call(chatId, isOnHold = false), call(otherChatId, isOnHold = false))
        wheneverBlocking { holdChatCallUseCase(chatId = chatId, setOnHold = true) }
            .doThrow(RuntimeException("hold failed"))

        underTest()

        verify(holdChatCallUseCase).invoke(chatId = otherChatId, setOnHold = true)
    }

    @Test
    fun `test that invoke does not continue a call that it failed to put on hold`() = runTest {
        stubCellularCallStates(true, false)
        stubCallsInProgress(call(chatId, isOnHold = false))
        wheneverBlocking { holdChatCallUseCase(chatId = chatId, setOnHold = true) }
            .doThrow(RuntimeException("hold failed"))
        whenever(getChatCallUseCase(chatId)).thenReturn(
            call(chatId, isOnHold = false),
            call(chatId, isOnHold = true),
        )

        underTest()

        verify(holdChatCallUseCase, never()).invoke(chatId = chatId, setOnHold = false)
    }

    private fun stubCellularCallStates(vararg states: Boolean) {
        whenever(systemCallRepository.monitorIsCellularCallInProgress())
            .thenReturn(flowOf(*states.toTypedArray()))
    }

    private fun stubCallsInProgress(vararg calls: ChatCall) {
        wheneverBlocking { getCallHandleListUseCase(ChatCallStatus.InProgress) }
            .doReturn(calls.map { it.chatId })
        calls.forEach { call ->
            wheneverBlocking { getChatCallUseCase(call.chatId) }.doReturn(call)
        }
    }

    private fun call(
        chatId: Long,
        isOnHold: Boolean,
        status: ChatCallStatus = ChatCallStatus.InProgress,
    ) = ChatCall(chatId = chatId, callId = chatId, status = status, isOnHold = isOnHold)
}
