package mega.privacy.android.domain.usecase.zipbrowser

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.ZipArchiveRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ClearRemoteZipArchivesUseCaseTest {

    private val zipArchiveRepository = mock<ZipArchiveRepository>()
    private lateinit var underTest: ClearRemoteZipArchivesUseCase

    @BeforeAll
    fun setUp() {
        underTest = ClearRemoteZipArchivesUseCase(zipArchiveRepository = zipArchiveRepository)
    }

    @BeforeEach
    fun resetMocks() = reset(zipArchiveRepository)

    @Test
    fun `test that invoke clears the remote archives in the repository`() = runTest {
        underTest()

        verify(zipArchiveRepository).clearRemoteArchives()
    }
}
