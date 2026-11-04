package mega.privacy.android.domain.usecase.call

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.usecase.meeting.MonitorChatCallUpdatesUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorParticipatingInChatCallUseCaseTest {
    private val monitorChatCallUpdatesUseCase = mock<MonitorChatCallUpdatesUseCase>()
    private val isParticipatingInChatCallUseCase = mock<IsParticipatingInChatCallUseCase>()

    private val underTest = MonitorParticipatingInChatCallUseCase(
        monitorChatCallUpdatesUseCase = monitorChatCallUpdatesUseCase,
        isParticipatingInChatCallUseCase = isParticipatingInChatCallUseCase,
    )

    @BeforeEach
    fun resetMocks() {
        reset(monitorChatCallUpdatesUseCase, isParticipatingInChatCallUseCase)
    }

    @Test
    fun `test that invoke emits the current state before any call update arrives`() = runTest {
        whenever(monitorChatCallUpdatesUseCase()).thenReturn(emptyFlow())
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)

        underTest().test {
            assertThat(awaitItem()).isTrue()
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke emits again when a call update changes the state`() = runTest {
        whenever(monitorChatCallUpdatesUseCase()).thenReturn(flowOf(callUpdate()))
        whenever(isParticipatingInChatCallUseCase()).thenReturn(false, true)

        underTest().test {
            assertThat(awaitItem()).isFalse()
            assertThat(awaitItem()).isTrue()
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke does not emit when a call update leaves the state unchanged`() = runTest {
        whenever(monitorChatCallUpdatesUseCase()).thenReturn(
            flowOf(callUpdate(), callUpdate())
        )
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)

        underTest().test {
            assertThat(awaitItem()).isTrue()
            awaitComplete()
        }
    }

    private fun callUpdate() = ChatCall(chatId = 1L, callId = 2L)
}
