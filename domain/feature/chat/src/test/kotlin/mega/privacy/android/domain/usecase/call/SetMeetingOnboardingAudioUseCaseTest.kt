package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.CallRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SetMeetingOnboardingAudioUseCaseTest {

    private lateinit var underTest: SetMeetingOnboardingAudioUseCase

    private val callRepository = mock<CallRepository>()

    @BeforeAll
    fun setUp() {
        underTest = SetMeetingOnboardingAudioUseCase(
            callRepository = callRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(callRepository)
    }

    @ParameterizedTest(name = "isNeeded {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke sets the value in the repository`(isNeeded: Boolean) = runTest {
        underTest(isNeeded)

        verify(callRepository).setMeetingOnboardingAudio(isNeeded)
    }
}
