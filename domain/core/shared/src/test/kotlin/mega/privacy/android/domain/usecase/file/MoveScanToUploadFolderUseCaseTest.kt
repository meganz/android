package mega.privacy.android.domain.usecase.file

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.FileSystemRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.io.File

/**
 * Test class for [MoveScanToUploadFolderUseCase]
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MoveScanToUploadFolderUseCaseTest {

    private lateinit var underTest: MoveScanToUploadFolderUseCase

    private val fileSystemRepository = mock<FileSystemRepository>()

    @BeforeAll
    fun setup() {
        underTest = MoveScanToUploadFolderUseCase(fileSystemRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(fileSystemRepository)
    }

    @Test
    fun `test that invoke returns the file moved by the repository`() =
        runTest {
            val originalUriPath = UriPath("originalUriPath")
            val newFilename = "newFilename"
            val renamedFile = mock<File>()
            whenever(
                fileSystemRepository.moveScanToUploadFolder(
                    originalUriPath = originalUriPath,
                    newFilename = newFilename,
                )
            ).thenReturn(renamedFile)

            assertThat(
                underTest(
                    originalUriPath = originalUriPath,
                    newFilename = newFilename,
                )
            ).isEqualTo(renamedFile)
        }
}