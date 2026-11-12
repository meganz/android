package mega.privacy.android.domain.usecase.file

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.CacheRepository
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.usecase.environment.GetCurrentTimeInMillisUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File
import java.io.IOException

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CopyExternalContentToCacheUseCaseTest {

    private lateinit var underTest: CopyExternalContentToCacheUseCase

    private val cacheRepository: CacheRepository = mock()
    private val fileSystemRepository: FileSystemRepository = mock()
    private val getCurrentTimeInMillisUseCase: GetCurrentTimeInMillisUseCase = mock()

    @TempDir
    lateinit var tempDir: File

    private val uriPath = UriPath("content://provider/video.mp4")

    @BeforeEach
    fun setUp() = runTest {
        reset(cacheRepository, fileSystemRepository, getCurrentTimeInMillisUseCase)
        tempDir.listFiles()?.forEach { it.deleteRecursively() }
        whenever(cacheRepository.getCacheFolder(any())).doSuspendableAnswer {
            File(tempDir, it.getArgument<String>(0)).apply { mkdirs() }
        }
        whenever(fileSystemRepository.deleteFolderAndItsFiles(any())).doSuspendableAnswer {
            File(it.getArgument<String>(0)).deleteRecursively()
            Unit
        }
        whenever(getCurrentTimeInMillisUseCase()).thenReturn(System.currentTimeMillis())
        underTest = CopyExternalContentToCacheUseCase(
            cacheRepository = cacheRepository,
            fileSystemRepository = fileSystemRepository,
            getCurrentTimeInMillisUseCase = getCurrentTimeInMillisUseCase,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @Test
    fun `test that invoke returns the copy when the copy succeeds`() = runTest {
        whenever(fileSystemRepository.copyContentUriToFile(any(), any())).doAnswer {
            it.getArgument<File>(1).writeText(CONTENT)
            Unit
        }

        val result = underTest(uriPath, FILE_NAME)

        assertThat(result?.name).isEqualTo(FILE_NAME)
        assertThat(result?.readText()).isEqualTo(CONTENT)
    }

    @Test
    fun `test that invoke deletes the copy folder when the copy is cancelled`() = runTest {
        whenever(fileSystemRepository.copyContentUriToFile(any(), any())).doAnswer {
            it.getArgument<File>(1).writeText(CONTENT)
            throw CancellationException("cancelled")
        }

        assertThrows<CancellationException> { underTest(uriPath, FILE_NAME) }

        assertThat(copyFolders()).isEmpty()
    }

    @Test
    fun `test that invoke deletes the copy folder when the copy fails`() = runTest {
        whenever(fileSystemRepository.copyContentUriToFile(any(), any())).doAnswer {
            it.getArgument<File>(1).writeText(CONTENT)
            throw IOException("failed")
        }

        assertThrows<IOException> { underTest(uriPath, FILE_NAME) }

        assertThat(copyFolders()).isEmpty()
    }

    @Test
    fun `test that invoke deletes the copy folder when the copy is missing`() = runTest {
        val result = underTest(uriPath, FILE_NAME)

        assertThat(result).isNull()
        assertThat(copyFolders()).isEmpty()
    }

    @Test
    fun `test that invoke throws the copy error when the folder cannot be deleted`() = runTest {
        whenever(fileSystemRepository.copyContentUriToFile(any(), any()))
            .doAnswer { throw IOException("failed") }
        whenever(fileSystemRepository.deleteFolderAndItsFiles(any()))
            .thenThrow(IllegalStateException("delete failed"))

        assertThrows<IOException> { underTest(uriPath, FILE_NAME) }
    }

    @Test
    fun `test that invoke removes path segments from the file name`() = runTest {
        whenever(fileSystemRepository.copyContentUriToFile(any(), any())).doAnswer {
            it.getArgument<File>(1).writeText(CONTENT)
            Unit
        }

        val result = underTest(uriPath, "../../$FILE_NAME")

        assertThat(result?.name).isEqualTo(FILE_NAME)
        assertThat(result?.parentFile?.parentFile?.name)
            .isEqualTo(CopyExternalContentToCacheUseCase.EXTERNAL_CONTENT_FOLDER)
        verify(fileSystemRepository, never()).deleteFolderAndItsFiles(any())
    }

    private fun copyFolders() =
        File(tempDir, CopyExternalContentToCacheUseCase.EXTERNAL_CONTENT_FOLDER)
            .listFiles().orEmpty().toList()

    private companion object {
        const val FILE_NAME = "video.mp4"
        const val CONTENT = "video bytes"
    }
}
