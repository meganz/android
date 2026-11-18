package mega.privacy.android.domain.usecase.logout

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.usecase.backgroundwork.ClearBackgroundWorkRunTimingUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

class ClearBackgroundWorkRunTimingLogoutTaskTest {
    private lateinit var underTest: ClearBackgroundWorkRunTimingLogoutTask

    private val clearBackgroundWorkRunTimingUseCase = mock<ClearBackgroundWorkRunTimingUseCase>()

    @BeforeEach
    fun setUp() {
        underTest = ClearBackgroundWorkRunTimingLogoutTask(
            clearBackgroundWorkRunTimingUseCase = clearBackgroundWorkRunTimingUseCase,
        )
    }

    @Test
    fun `test that onLogoutSuccess clears the run timing of every kind`() = runTest {
        underTest.onLogoutSuccess()

        BackgroundWorkKind.entries.forEach {
            verify(clearBackgroundWorkRunTimingUseCase).invoke(it)
        }
    }

    @Test
    fun `test that onLogoutFailed keeps the run timing`() = runTest {
        underTest.onLogoutFailed(RuntimeException())

        verifyNoInteractions(clearBackgroundWorkRunTimingUseCase)
    }
}
