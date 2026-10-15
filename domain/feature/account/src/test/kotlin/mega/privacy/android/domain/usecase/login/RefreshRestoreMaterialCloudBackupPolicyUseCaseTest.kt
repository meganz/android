package mega.privacy.android.domain.usecase.login

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.exception.login.RestoreMaterialException
import mega.privacy.android.domain.repository.security.RestoreMaterialRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RefreshRestoreMaterialCloudBackupPolicyUseCaseTest {
    private lateinit var underTest: RefreshRestoreMaterialCloudBackupPolicyUseCase

    private val restoreMaterialRepository = mock<RestoreMaterialRepository>()

    @BeforeAll
    fun setUp() {
        underTest = RefreshRestoreMaterialCloudBackupPolicyUseCase(
            restoreMaterialRepository = restoreMaterialRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(restoreMaterialRepository)
    }

    @Test
    fun `test that invoke refreshes the cloud backup policy in the repository`() = runTest {
        underTest()

        verify(restoreMaterialRepository).refreshRestoreMaterialCloudBackupPolicy()
    }

    @Test
    fun `test that invoke throws when repository fails`() = runTest {
        whenever(restoreMaterialRepository.refreshRestoreMaterialCloudBackupPolicy())
            .thenThrow(RestoreMaterialException())

        assertThrows<RestoreMaterialException> { underTest() }
    }
}
