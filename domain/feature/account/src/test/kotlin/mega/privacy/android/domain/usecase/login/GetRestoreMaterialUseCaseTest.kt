package mega.privacy.android.domain.usecase.login

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.login.RestoreMaterial
import mega.privacy.android.domain.exception.login.RestoreMaterialException
import mega.privacy.android.domain.repository.security.RestoreMaterialRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetRestoreMaterialUseCaseTest {
    private lateinit var underTest: GetRestoreMaterialUseCase

    private val restoreMaterialRepository = mock<RestoreMaterialRepository>()

    @BeforeAll
    fun setUp() {
        underTest = GetRestoreMaterialUseCase(
            restoreMaterialRepository = restoreMaterialRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(restoreMaterialRepository)
    }

    @Test
    fun `test that invoke returns the material from the repository`() = runTest {
        val expected = RestoreMaterial(
            credentialId = "credentialId",
            wrappingKey = byteArrayOf(1, 2, 3),
            accessToken = byteArrayOf(4, 5, 6),
        )
        whenever(restoreMaterialRepository.getRestoreMaterial()).thenReturn(expected)

        assertThat(underTest()).isEqualTo(expected)
    }

    @Test
    fun `test that invoke returns null when the repository has no material`() = runTest {
        whenever(restoreMaterialRepository.getRestoreMaterial()).thenReturn(null)

        assertThat(underTest()).isNull()
    }

    @Test
    fun `test that invoke throws when repository fails`() = runTest {
        whenever(restoreMaterialRepository.getRestoreMaterial())
            .thenThrow(RestoreMaterialException())

        assertThrows<RestoreMaterialException> { underTest() }
    }
}
