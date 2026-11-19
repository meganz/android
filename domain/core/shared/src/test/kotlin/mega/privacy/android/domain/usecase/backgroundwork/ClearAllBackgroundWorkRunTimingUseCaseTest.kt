package mega.privacy.android.domain.usecase.backgroundwork

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ClearAllBackgroundWorkRunTimingUseCaseTest {

    private lateinit var underTest: ClearAllBackgroundWorkRunTimingUseCase

    private val backgroundWorkRunTimingRepository = mock<BackgroundWorkRunTimingRepository>()

    @BeforeAll
    fun setUp() {
        underTest = ClearAllBackgroundWorkRunTimingUseCase(
            backgroundWorkRunTimingRepository = backgroundWorkRunTimingRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(backgroundWorkRunTimingRepository)
    }

    @Test
    fun `test that invoke clears all the stored data`() = runTest {
        underTest()

        verify(backgroundWorkRunTimingRepository).clearAll()
        verifyNoMoreInteractions(backgroundWorkRunTimingRepository)
    }
}
