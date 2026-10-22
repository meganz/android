package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.CallTone
import mega.privacy.android.domain.repository.CallSoundRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StopCallRingbackUseCaseTest {

    private lateinit var underTest: StopCallRingbackUseCase

    private val callSoundRepository = mock<CallSoundRepository>()

    @BeforeAll
    fun setUp() {
        underTest = StopCallRingbackUseCase(
            callSoundRepository = callSoundRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(callSoundRepository)
    }

    @Test
    fun `test that invoke stops only the ringback tone in the repository`() = runTest {
        underTest()

        verify(callSoundRepository).stopTone(CallTone.Ringback)
        verifyNoMoreInteractions(callSoundRepository)
    }
}
