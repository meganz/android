package mega.privacy.android.domain.usecase.login

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.exception.login.RestoreCredentialException
import mega.privacy.android.domain.exception.login.RestoreMaterialException
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ClearRestoreDataUseCaseTest {
    private lateinit var underTest: ClearRestoreDataUseCase

    private val clearRestoreCredentialUseCase = mock<ClearRestoreCredentialUseCase>()
    private val deleteRestoreMaterialUseCase = mock<DeleteRestoreMaterialUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = ClearRestoreDataUseCase(
            clearRestoreCredentialUseCase = clearRestoreCredentialUseCase,
            deleteRestoreMaterialUseCase = deleteRestoreMaterialUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(clearRestoreCredentialUseCase, deleteRestoreMaterialUseCase)
    }

    @Test
    fun `test that invoke clears the credential and deletes the material`() = runTest {
        underTest()

        verify(clearRestoreCredentialUseCase).invoke()
        verify(deleteRestoreMaterialUseCase).invoke()
    }

    @Test
    fun `test that invoke deletes the material when clearing the credential fails`() = runTest {
        val credentialFailure = RestoreCredentialException.Failed()
        whenever(clearRestoreCredentialUseCase()).thenThrow(credentialFailure)

        val thrown = assertThrows<RestoreCredentialException.Failed> { underTest() }

        assertThat(thrown).isSameInstanceAs(credentialFailure)
        verify(deleteRestoreMaterialUseCase).invoke()
    }

    @Test
    fun `test that invoke clears the credential when deleting the material fails`() = runTest {
        val materialFailure = RestoreMaterialException()
        whenever(deleteRestoreMaterialUseCase()).thenThrow(materialFailure)

        val thrown = assertThrows<RestoreMaterialException> { underTest() }

        assertThat(thrown).isSameInstanceAs(materialFailure)
        verify(clearRestoreCredentialUseCase).invoke()
    }

    @Test
    fun `test that invoke rethrows the first failure with the second suppressed when both fail`() =
        runTest {
            val credentialFailure = RestoreCredentialException.Failed()
            val materialFailure = RestoreMaterialException()
            whenever(clearRestoreCredentialUseCase()).thenThrow(credentialFailure)
            whenever(deleteRestoreMaterialUseCase()).thenThrow(materialFailure)

            val thrown = assertThrows<RestoreCredentialException.Failed> { underTest() }

            assertThat(thrown).isSameInstanceAs(credentialFailure)
            assertThat(thrown.suppressed.toList()).containsExactly(materialFailure)
        }

    @Test
    fun `test that invoke rethrows the cancellation immediately when clearing the credential is cancelled`() =
        runTest {
            val cancellation = CancellationException("Cancelled")
            whenever(clearRestoreCredentialUseCase()).thenThrow(cancellation)

            val result = runCatching { underTest() }

            assertThat(result.exceptionOrNull()).isSameInstanceAs(cancellation)
            verify(deleteRestoreMaterialUseCase, never()).invoke()
        }
}
