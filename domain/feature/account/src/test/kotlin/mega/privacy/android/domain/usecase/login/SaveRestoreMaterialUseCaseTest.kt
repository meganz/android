package mega.privacy.android.domain.usecase.login

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.login.RestoreMaterial
import mega.privacy.android.domain.exception.login.RestoreMaterialException
import mega.privacy.android.domain.repository.security.RestoreMaterialRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SaveRestoreMaterialUseCaseTest {
    private lateinit var underTest: SaveRestoreMaterialUseCase

    private val restoreMaterialRepository = mock<RestoreMaterialRepository>()

    private val material = RestoreMaterial(
        credentialId = "credentialId",
        wrappingKey = byteArrayOf(1, 2, 3),
        accessToken = byteArrayOf(4, 5, 6),
    )

    @BeforeAll
    fun setUp() {
        underTest = SaveRestoreMaterialUseCase(
            restoreMaterialRepository = restoreMaterialRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(restoreMaterialRepository)
    }

    @Test
    fun `test that invoke saves the material in the repository`() = runTest {
        underTest(material)

        verify(restoreMaterialRepository).saveRestoreMaterial(material)
    }

    @Test
    fun `test that invoke throws when repository fails`() = runTest {
        whenever(restoreMaterialRepository.saveRestoreMaterial(any()))
            .thenThrow(RestoreMaterialException())

        assertThrows<RestoreMaterialException> { underTest(material) }
    }
}
