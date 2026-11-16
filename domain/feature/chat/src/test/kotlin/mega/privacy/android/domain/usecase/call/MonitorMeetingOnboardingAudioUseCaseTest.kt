package mega.privacy.android.domain.usecase.call

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.CallRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorMeetingOnboardingAudioUseCaseTest {

    private lateinit var underTest: MonitorMeetingOnboardingAudioUseCase

    private val callRepository = mock<CallRepository>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorMeetingOnboardingAudioUseCase(
            callRepository = callRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(callRepository)
    }

    @Test
    fun `test that invoke emits the values from the repository`() = runTest {
        whenever(callRepository.monitorMeetingOnboardingAudio()).thenReturn(flowOf(false, true))

        underTest().test {
            assertThat(awaitItem()).isFalse()
            assertThat(awaitItem()).isTrue()
            awaitComplete()
        }
    }
}
