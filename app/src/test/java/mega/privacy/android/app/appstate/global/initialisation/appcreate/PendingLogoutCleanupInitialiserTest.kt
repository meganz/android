package mega.privacy.android.app.appstate.global.initialisation.appcreate

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.usecase.login.CompletePendingLogoutCleanupUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PendingLogoutCleanupInitialiserTest {

    private val completePendingLogoutCleanupUseCase = mock<CompletePendingLogoutCleanupUseCase>()

    private val underTest = PendingLogoutCleanupInitialiser(
        completePendingLogoutCleanupUseCase = { completePendingLogoutCleanupUseCase },
    )

    @BeforeEach
    fun resetMocks() {
        reset(completePendingLogoutCleanupUseCase)
    }

    @Test
    fun `test that invoke completes the pending logout clean-up`() = runTest {
        underTest()

        verify(completePendingLogoutCleanupUseCase).invoke()
    }

    @Test
    fun `test that invoke does not throw when the clean-up fails with an SDK error`() = runTest {
        completePendingLogoutCleanupUseCase.stub {
            onBlocking { invoke() } doAnswer {
                throw MegaException(errorCode = -11, errorString = "Access denied")
            }
        }

        underTest()

        verify(completePendingLogoutCleanupUseCase).invoke()
    }

    @Test
    fun `test that invoke rethrows a cancellation`() = runTest {
        completePendingLogoutCleanupUseCase.stub {
            onBlocking { invoke() } doAnswer { throw CancellationException("cancelled") }
        }

        assertThrows<CancellationException> { underTest() }
    }
}
