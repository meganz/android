package mega.privacy.android.domain.usecase.backgroundwork

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ClearBackgroundWorkRunTimingUseCaseTest {

    private lateinit var underTest: ClearBackgroundWorkRunTimingUseCase

    private val backgroundWorkRunTimingRepository = mock<BackgroundWorkRunTimingRepository>()

    @BeforeAll
    fun setUp() {
        underTest = ClearBackgroundWorkRunTimingUseCase(
            backgroundWorkRunTimingRepository = backgroundWorkRunTimingRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(backgroundWorkRunTimingRepository)
    }

    @ParameterizedTest(name = "with {0}")
    @EnumSource(BackgroundWorkKind::class)
    fun `test that invoke clears the run timing of the kind`(kind: BackgroundWorkKind) = runTest {
        underTest(kind)

        verify(backgroundWorkRunTimingRepository).clearRunTiming(kind)
        verifyNoMoreInteractions(backgroundWorkRunTimingRepository)
    }
}
