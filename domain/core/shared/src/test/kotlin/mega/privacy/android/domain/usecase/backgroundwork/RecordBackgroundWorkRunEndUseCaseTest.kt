package mega.privacy.android.domain.usecase.backgroundwork

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RecordBackgroundWorkRunEndUseCaseTest {

    private lateinit var underTest: RecordBackgroundWorkRunEndUseCase

    private val backgroundWorkRunTimingRepository = mock<BackgroundWorkRunTimingRepository>()
    private val environmentRepository = mock<EnvironmentRepository>()

    @BeforeAll
    fun setUp() {
        underTest = RecordBackgroundWorkRunEndUseCase(
            backgroundWorkRunTimingRepository = backgroundWorkRunTimingRepository,
            environmentRepository = environmentRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(backgroundWorkRunTimingRepository, environmentRepository)
    }

    @ParameterizedTest(name = "with {0}")
    @EnumSource(BackgroundWorkKind::class)
    fun `test that invoke records the end of the run with both clocks`(kind: BackgroundWorkKind) =
        runTest {
            whenever(environmentRepository.now).thenReturn(NOW)
            whenever(environmentRepository.getElapsedRealtime()).thenReturn(ELAPSED)

            underTest(kind)

            verify(backgroundWorkRunTimingRepository).recordRunEnd(
                kind = kind,
                finishedAt = NOW,
                finishedElapsedRealtime = ELAPSED,
            )
        }

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val ELAPSED = 500_000_000L
    }
}
