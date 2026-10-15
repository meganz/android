package mega.privacy.android.domain.usecase.logout

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.login.ClearRestoreDataUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

class ClearRestoreDataLogoutTaskTest {
    private lateinit var underTest: ClearRestoreDataLogoutTask

    private val clearRestoreDataUseCase = mock<ClearRestoreDataUseCase>()

    @BeforeEach
    internal fun setUp() {
        underTest = ClearRestoreDataLogoutTask(
            clearRestoreDataUseCase = clearRestoreDataUseCase,
        )
    }

    @Test
    internal fun `test that onLogoutSuccess clears the restore data`() = runTest {
        underTest.onLogoutSuccess()

        verify(clearRestoreDataUseCase).invoke()
    }

    @Test
    internal fun `test that onLogoutFailed does not clear the restore data`() = runTest {
        underTest.onLogoutFailed(RuntimeException())

        verifyNoInteractions(clearRestoreDataUseCase)
    }
}
