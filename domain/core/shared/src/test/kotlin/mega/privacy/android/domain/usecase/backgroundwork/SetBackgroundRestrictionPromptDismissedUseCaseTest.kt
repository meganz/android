package mega.privacy.android.domain.usecase.backgroundwork

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SetBackgroundRestrictionPromptDismissedUseCaseTest {

    private lateinit var underTest: SetBackgroundRestrictionPromptDismissedUseCase

    private val backgroundWorkRunTimingRepository = mock<BackgroundWorkRunTimingRepository>()
    private val environmentRepository = mock<EnvironmentRepository>()

    @BeforeAll
    fun setUp() {
        underTest = SetBackgroundRestrictionPromptDismissedUseCase(
            backgroundWorkRunTimingRepository = backgroundWorkRunTimingRepository,
            environmentRepository = environmentRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(backgroundWorkRunTimingRepository, environmentRepository)
    }

    @Test
    fun `test that invoke records the current time as the dismissal time`() = runTest {
        val now = 1_800_000_000_000L
        whenever(environmentRepository.now).thenReturn(now)

        underTest()

        verify(backgroundWorkRunTimingRepository).setPromptDismissedAt(now)
        verifyNoMoreInteractions(backgroundWorkRunTimingRepository)
    }
}
