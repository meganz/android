package mega.privacy.android.domain.usecase.backgroundwork

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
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
class MonitorPendingBackgroundWorkLatenessEventsUseCaseTest {

    private lateinit var underTest: MonitorPendingBackgroundWorkLatenessEventsUseCase

    private val backgroundWorkRunTimingRepository = mock<BackgroundWorkRunTimingRepository>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorPendingBackgroundWorkLatenessEventsUseCase(
            backgroundWorkRunTimingRepository = backgroundWorkRunTimingRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(backgroundWorkRunTimingRepository)
    }

    @Test
    fun `test that invoke emits the stored events from the repository`() = runTest {
        val first = listOf(mock<BackgroundWorkLatenessEvent>())
        val second = listOf(mock<BackgroundWorkLatenessEvent>(), mock())
        whenever(backgroundWorkRunTimingRepository.monitorPendingLatenessEvents())
            .thenReturn(flowOf(first, second))

        underTest().test {
            assertThat(awaitItem()).isEqualTo(first)
            assertThat(awaitItem()).isEqualTo(second)
            awaitComplete()
        }
    }
}
