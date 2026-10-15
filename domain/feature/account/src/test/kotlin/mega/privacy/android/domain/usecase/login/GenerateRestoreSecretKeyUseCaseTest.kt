package mega.privacy.android.domain.usecase.login

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.security.RestoreSecretRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GenerateRestoreSecretKeyUseCaseTest {
    private lateinit var underTest: GenerateRestoreSecretKeyUseCase

    private val restoreSecretRepository = mock<RestoreSecretRepository>()

    @BeforeAll
    fun setUp() {
        underTest = GenerateRestoreSecretKeyUseCase(
            restoreSecretRepository = restoreSecretRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(restoreSecretRepository)
    }

    @Test
    fun `test that invoke returns the key from the repository`() = runTest {
        val expected = ByteArray(32) { it.toByte() }
        whenever(restoreSecretRepository.generateRestoreSecretKey()).thenReturn(expected)

        assertThat(underTest()).isEqualTo(expected)
    }
}
