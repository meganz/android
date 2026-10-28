package mega.privacy.android.domain.usecase.login

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.exception.login.RestoreCredentialException
import mega.privacy.android.domain.repository.security.RestoreOptInRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ClearRestoreDataAndOptInUseCaseTest {
    private lateinit var underTest: ClearRestoreDataAndOptInUseCase

    private val clearRestoreDataUseCase = mock<ClearRestoreDataUseCase>()
    private val restoreOptInRepository = mock<RestoreOptInRepository>()

    @BeforeAll
    fun setUp() {
        underTest = ClearRestoreDataAndOptInUseCase(
            clearRestoreDataUseCase = clearRestoreDataUseCase,
            restoreOptInRepository = restoreOptInRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(clearRestoreDataUseCase, restoreOptInRepository)
    }

    @Test
    fun `test that invoke clears the restore data and sets the opt-in to false`() = runTest {
        underTest()

        verify(clearRestoreDataUseCase).invoke()
        verify(restoreOptInRepository).setRestoreOptIn(false)
    }

    @Test
    fun `test that invoke sets the opt-in to false when clearing the restore data fails`() =
        runTest {
            val dataFailure = RestoreCredentialException.Failed()
            whenever(clearRestoreDataUseCase()).thenThrow(dataFailure)

            val thrown = assertThrows<RestoreCredentialException.Failed> { underTest() }

            assertThat(thrown).isSameInstanceAs(dataFailure)
            verify(restoreOptInRepository).setRestoreOptIn(false)
        }

    @Test
    fun `test that invoke rethrows the opt-in failure when only setting the opt-in fails`() =
        runTest {
            val optInFailure = IllegalStateException("Write failed")
            whenever(restoreOptInRepository.setRestoreOptIn(any())).thenThrow(optInFailure)

            val thrown = assertThrows<IllegalStateException> { underTest() }

            assertThat(thrown).isSameInstanceAs(optInFailure)
            verify(clearRestoreDataUseCase).invoke()
        }

    @Test
    fun `test that invoke rethrows the first failure with the second suppressed when both fail`() =
        runTest {
            val dataFailure = RestoreCredentialException.Failed()
            val optInFailure = IllegalStateException("Write failed")
            whenever(clearRestoreDataUseCase()).thenThrow(dataFailure)
            whenever(restoreOptInRepository.setRestoreOptIn(any())).thenThrow(optInFailure)

            val thrown = assertThrows<RestoreCredentialException.Failed> { underTest() }

            assertThat(thrown).isSameInstanceAs(dataFailure)
            assertThat(thrown.suppressed.toList()).containsExactly(optInFailure)
        }

    @Test
    fun `test that invoke rethrows the cancellation immediately when clearing the restore data is cancelled`() =
        runTest {
            val cancellation = CancellationException("Cancelled")
            whenever(clearRestoreDataUseCase()).thenThrow(cancellation)

            val result = runCatching { underTest() }

            assertThat(result.exceptionOrNull()).isSameInstanceAs(cancellation)
            verify(restoreOptInRepository, never()).setRestoreOptIn(any())
        }
}
