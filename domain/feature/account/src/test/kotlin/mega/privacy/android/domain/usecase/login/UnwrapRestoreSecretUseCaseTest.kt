package mega.privacy.android.domain.usecase.login

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.exception.login.RestoreSecretException
import mega.privacy.android.domain.repository.security.RestoreSecretRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UnwrapRestoreSecretUseCaseTest {
    private lateinit var underTest: UnwrapRestoreSecretUseCase

    private val restoreSecretRepository = mock<RestoreSecretRepository>()

    private val wrappedSecret = byteArrayOf(1, 2, 3)
    private val key = ByteArray(32)
    private val associatedData = byteArrayOf(4, 5)

    @BeforeAll
    fun setUp() {
        underTest = UnwrapRestoreSecretUseCase(
            restoreSecretRepository = restoreSecretRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(restoreSecretRepository)
    }

    @Test
    fun `test that invoke returns the secret from the repository`() = runTest {
        val expected = byteArrayOf(9, 8, 7)
        whenever(
            restoreSecretRepository.unwrapRestoreSecret(
                wrappedSecret = wrappedSecret,
                key = key,
                associatedData = associatedData,
            )
        ).thenReturn(expected)

        val actual = underTest(
            wrappedSecret = wrappedSecret,
            key = key,
            associatedData = associatedData,
        )

        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test that invoke throws UnwrapFailed when the repository cannot unwrap the secret`() =
        runTest {
            whenever(
                restoreSecretRepository.unwrapRestoreSecret(
                    wrappedSecret = wrappedSecret,
                    key = key,
                    associatedData = associatedData,
                )
            ).thenThrow(RestoreSecretException.UnwrapFailed())

            assertThrows<RestoreSecretException.UnwrapFailed> {
                underTest(
                    wrappedSecret = wrappedSecret,
                    key = key,
                    associatedData = associatedData,
                )
            }
        }
}
