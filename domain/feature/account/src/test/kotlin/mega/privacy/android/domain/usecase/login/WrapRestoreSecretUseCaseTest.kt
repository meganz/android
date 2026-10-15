package mega.privacy.android.domain.usecase.login

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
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
class WrapRestoreSecretUseCaseTest {
    private lateinit var underTest: WrapRestoreSecretUseCase

    private val restoreSecretRepository = mock<RestoreSecretRepository>()

    private val secret = byteArrayOf(1, 2, 3)
    private val key = ByteArray(32)
    private val associatedData = byteArrayOf(4, 5)

    @BeforeAll
    fun setUp() {
        underTest = WrapRestoreSecretUseCase(
            restoreSecretRepository = restoreSecretRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(restoreSecretRepository)
    }

    @Test
    fun `test that invoke returns the wrapped secret from the repository`() = runTest {
        val expected = byteArrayOf(9, 8, 7)
        whenever(
            restoreSecretRepository.wrapRestoreSecret(
                secret = secret,
                key = key,
                associatedData = associatedData,
            )
        ).thenReturn(expected)

        val actual = underTest(secret = secret, key = key, associatedData = associatedData)

        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test that invoke throws when the repository fails`() = runTest {
        whenever(
            restoreSecretRepository.wrapRestoreSecret(
                secret = secret,
                key = key,
                associatedData = associatedData,
            )
        ).thenThrow(IllegalArgumentException())

        assertThrows<IllegalArgumentException> {
            underTest(secret = secret, key = key, associatedData = associatedData)
        }
    }
}
