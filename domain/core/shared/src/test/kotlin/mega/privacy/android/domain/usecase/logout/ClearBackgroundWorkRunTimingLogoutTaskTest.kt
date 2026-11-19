package mega.privacy.android.domain.usecase.logout

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.backgroundwork.ClearAllBackgroundWorkRunTimingUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

class ClearBackgroundWorkRunTimingLogoutTaskTest {
    private lateinit var underTest: ClearBackgroundWorkRunTimingLogoutTask

    private val clearAllBackgroundWorkRunTimingUseCase =
        mock<ClearAllBackgroundWorkRunTimingUseCase>()

    @BeforeEach
    fun setUp() {
        underTest = ClearBackgroundWorkRunTimingLogoutTask(
            clearAllBackgroundWorkRunTimingUseCase = clearAllBackgroundWorkRunTimingUseCase,
        )
    }

    @Test
    fun `test that onLogoutSuccess clears all the stored run timing data`() = runTest {
        underTest.onLogoutSuccess()

        verify(clearAllBackgroundWorkRunTimingUseCase).invoke()
    }

    @Test
    fun `test that onLogoutFailed keeps the run timing`() = runTest {
        underTest.onLogoutFailed(RuntimeException())

        verifyNoInteractions(clearAllBackgroundWorkRunTimingUseCase)
    }
}
