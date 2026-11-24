package mega.privacy.android.domain.usecase.call

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.OutgoingCallsState
import mega.privacy.android.domain.entity.call.UnansweredOutgoingCall
import mega.privacy.android.domain.repository.OutgoingCallRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorUnansweredOutgoingCallsUseCaseTest {
    private lateinit var underTest: MonitorUnansweredOutgoingCallsUseCase

    private val outgoingCallRepository = mock<OutgoingCallRepository>()

    private val unansweredCall = UnansweredOutgoingCall(
        chatId = 1L,
        callId = 2L,
        status = ChatCallStatus.InProgress,
        isOneToOne = true,
    )

    @BeforeAll
    fun setUp() {
        underTest = MonitorUnansweredOutgoingCallsUseCase(
            outgoingCallRepository = outgoingCallRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(outgoingCallRepository)
    }

    @Test
    fun `test that invoke emits the unanswered calls of the current state`() = runTest {
        whenever(outgoingCallRepository.monitorOutgoingCallsState())
            .thenReturn(MutableStateFlow(OutgoingCallsState(unansweredCalls = setOf(unansweredCall))))

        underTest().test {
            assertThat(awaitItem()).containsExactly(unansweredCall)
        }
    }

    @Test
    fun `test that invoke does not emit again when only the history changes`() = runTest {
        val state = MutableStateFlow(OutgoingCallsState(unansweredCalls = setOf(unansweredCall)))
        whenever(outgoingCallRepository.monitorOutgoingCallsState()).thenReturn(state)

        underTest().test {
            assertThat(awaitItem()).containsExactly(unansweredCall)

            state.value = state.value.copy(answeredCallIds = setOf(OTHER_CALL_ID))

            expectNoEvents()
        }
    }

    @Test
    fun `test that invoke emits an empty set when the call is answered`() = runTest {
        val state = MutableStateFlow(OutgoingCallsState(unansweredCalls = setOf(unansweredCall)))
        whenever(outgoingCallRepository.monitorOutgoingCallsState()).thenReturn(state)

        underTest().test {
            assertThat(awaitItem()).containsExactly(unansweredCall)

            state.value = OutgoingCallsState(answeredCallIds = setOf(unansweredCall.callId))

            assertThat(awaitItem()).isEmpty()
        }
    }

    companion object {
        private const val OTHER_CALL_ID = 3L
    }
}
