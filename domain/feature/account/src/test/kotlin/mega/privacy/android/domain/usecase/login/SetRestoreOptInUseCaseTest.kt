package mega.privacy.android.domain.usecase.login

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.exception.login.RestoreCredentialException
import mega.privacy.android.domain.repository.security.RestoreOptInRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SetRestoreOptInUseCaseTest {
    private lateinit var underTest: SetRestoreOptInUseCase

    private val restoreOptInRepository = mock<RestoreOptInRepository>()
    private val clearRestoreDataUseCase = mock<ClearRestoreDataUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = SetRestoreOptInUseCase(
            restoreOptInRepository = restoreOptInRepository,
            clearRestoreDataUseCase = clearRestoreDataUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(restoreOptInRepository, clearRestoreDataUseCase)
    }

    @Test
    fun `test that invoke stores true without clearing the restore data when enabled is true`() =
        runTest {
            underTest(enabled = true)

            verify(restoreOptInRepository).setRestoreOptIn(true)
            verifyNoInteractions(clearRestoreDataUseCase)
        }

    @Test
    fun `test that invoke clears the restore data before it stores false when enabled is false`() =
        runTest {
            underTest(enabled = false)

            inOrder(clearRestoreDataUseCase, restoreOptInRepository) {
                verify(clearRestoreDataUseCase).invoke()
                verify(restoreOptInRepository).setRestoreOptIn(false)
            }
        }

    @Test
    fun `test that invoke does not store false when clearing the restore data fails`() =
        runTest {
            whenever(clearRestoreDataUseCase()).thenThrow(RestoreCredentialException.Failed())

            assertThrows<RestoreCredentialException.Failed> { underTest(enabled = false) }

            verify(restoreOptInRepository, never()).setRestoreOptIn(any())
        }
}
