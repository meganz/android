package mega.privacy.android.domain.usecase.passcode

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.security.PasscodeRepository
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class ClearAppPausedTimeUseCaseTest {

    private val passcodeRepository = mock<PasscodeRepository>()

    private val underTest = ClearAppPausedTimeUseCase(passcodeRepository = passcodeRepository)

    @Test
    fun `test that invoke clears the last paused time`() = runTest {
        underTest()

        verify(passcodeRepository).setLastPausedTime(null)
    }
}
