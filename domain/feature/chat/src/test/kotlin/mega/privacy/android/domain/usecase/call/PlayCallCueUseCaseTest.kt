package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.CallCue
import mega.privacy.android.domain.repository.CallSoundRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PlayCallCueUseCaseTest {

    private lateinit var underTest: PlayCallCueUseCase

    private val callSoundRepository = mock<CallSoundRepository>()

    @BeforeAll
    fun setUp() {
        underTest = PlayCallCueUseCase(
            callSoundRepository = callSoundRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(callSoundRepository)
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(CallCue::class)
    fun `test that invoke plays the cue in the repository`(cue: CallCue) = runTest {
        underTest(cue)

        verify(callSoundRepository).playCue(cue)
    }
}
