package mega.privacy.android.domain.usecase.backgroundwork

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLatenessEvent
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TakePendingBackgroundWorkLatenessEventsUseCaseTest {

    private lateinit var underTest: TakePendingBackgroundWorkLatenessEventsUseCase

    private val backgroundWorkRunTimingRepository = mock<BackgroundWorkRunTimingRepository>()

    @BeforeAll
    fun setUp() {
        underTest = TakePendingBackgroundWorkLatenessEventsUseCase(
            backgroundWorkRunTimingRepository = backgroundWorkRunTimingRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(backgroundWorkRunTimingRepository)
    }

    @Test
    fun `test that invoke returns the events taken from the repository`() = runTest {
        val events = listOf(mock<BackgroundWorkLatenessEvent>(), mock())
        whenever(backgroundWorkRunTimingRepository.takePendingLatenessEvents()).thenReturn(events)

        assertThat(underTest()).isEqualTo(events)
    }
}
