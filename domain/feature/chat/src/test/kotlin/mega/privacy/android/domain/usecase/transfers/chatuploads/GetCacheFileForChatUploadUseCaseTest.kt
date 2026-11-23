package mega.privacy.android.domain.usecase.transfers.chatuploads

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.CacheRepository
import mega.privacy.android.domain.usecase.file.GetFileExtensionFromUriPathUseCase
import mega.privacy.android.domain.usecase.transfers.GetCacheFileForChatUploadUseCase
import mega.privacy.android.domain.usecase.transfers.GetFileNameFromStringUriUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.anyValueClass
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.io.File
import java.util.concurrent.TimeUnit

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetCacheFileForChatUploadUseCaseTest {
    private lateinit var underTest: GetCacheFileForChatUploadUseCase

    private val cacheRepository = mock<CacheRepository>()
    private val getFileExtensionFromUriPathUseCase = mock<GetFileExtensionFromUriPathUseCase>()
    private val getFileNameFromStringUriUseCase = mock<GetFileNameFromStringUriUseCase>()

    @TempDir
    lateinit var chatFolder: File

    @BeforeAll
    fun setup() {
        underTest = GetCacheFileForChatUploadUseCase(
            cacheRepository,
            getFileExtensionFromUriPathUseCase,
            getFileNameFromStringUriUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() = runTest {
        reset(
            cacheRepository,
            getFileExtensionFromUriPathUseCase,
            getFileNameFromStringUriUseCase,
        )
        chatFolder.listFiles()?.forEach { it.deleteRecursively() }
        whenever(getFileExtensionFromUriPathUseCase(anyValueClass())) doReturn EXTENSION
        whenever(cacheRepository.getCacheFolderNameForTransfer(true)) doReturn CHAT_FOLDER_NAME
        whenever(cacheRepository.getCacheFolder(CHAT_FOLDER_NAME)) doReturn chatFolder
    }

    @Test
    fun `test that invoke returns a file with the original name in a new folder of the chat folder`() =
        runTest {
            val actual = underTest(stubContentUri())

            assertThat(actual?.name).isEqualTo(FILE_NAME)
            assertThat(actual?.exists()).isFalse()
            assertThat(actual?.parentFile?.isDirectory).isTrue()
            assertThat(actual?.parentFile?.parentFile).isEqualTo(chatFolder)
        }

    @Test
    fun `test that invoke returns a file with the name of the path when uri is a path`() =
        runTest {
            val actual = underTest(UriPath("/storage/folder/$FILE_NAME"))

            assertThat(actual?.name).isEqualTo(FILE_NAME)
        }

    @Test
    fun `test that invoke returns different files when two sources have the same name and nothing is written yet`() =
        runTest {
            val first = underTest(UriPath("/storage/folder1/$FILE_NAME"))
            val second = underTest(UriPath("/storage/folder2/$FILE_NAME"))

            assertThat(first).isNotNull()
            assertThat(second).isNotNull()
            assertThat(first).isNotEqualTo(second)
            assertThat(first?.parentFile).isNotEqualTo(second?.parentFile)
            assertThat(first?.name).isEqualTo(second?.name)
        }

    @Test
    fun `test that invoke returns a file in the new folder when the name of the content uri contains a path`() =
        runTest {
            val uriPath = UriPath("content://provider/1")
            whenever(getFileNameFromStringUriUseCase(uriPath.value)) doReturn "../../$FILE_NAME"

            val actual = underTest(uriPath)

            assertThat(actual?.name).isEqualTo(FILE_NAME)
            assertThat(actual?.parentFile?.parentFile).isEqualTo(chatFolder)
        }

    @Test
    fun `test that invoke returns a temp file name when the content uri has no name`() =
        runTest {
            val uriPath = UriPath("content://provider/1")
            whenever(getFileNameFromStringUriUseCase(uriPath.value)) doReturn null

            val actual = underTest(uriPath)

            assertThat(actual?.name).isEqualTo("tempFile.$EXTENSION")
        }

    @Test
    fun `test that invoke returns null when the chat folder is not available`() = runTest {
        whenever(cacheRepository.getCacheFolder(CHAT_FOLDER_NAME)) doReturn null

        assertThat(underTest(stubContentUri())).isNull()
    }

    @Test
    fun `test that invoke deletes old empty folders and keeps old folders with files`() =
        runTest {
            val oldTime = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(2)
            val oldEmptyFolder = File(chatFolder, "oldEmpty").apply { mkdir() }
            val oldFolderWithFile = File(chatFolder, "oldWithFile").apply {
                mkdir()
                File(this, FILE_NAME).writeText("content")
            }
            val recentEmptyFolder = File(chatFolder, "recentEmpty").apply { mkdir() }
            oldEmptyFolder.setLastModified(oldTime)
            oldFolderWithFile.setLastModified(oldTime)

            underTest(stubContentUri())

            assertThat(oldEmptyFolder.exists()).isFalse()
            assertThat(oldFolderWithFile.exists()).isTrue()
            assertThat(recentEmptyFolder.exists()).isTrue()
        }

    private suspend fun stubContentUri() = UriPath("content://$FILE_NAME").also {
        whenever(getFileNameFromStringUriUseCase(it.value)) doReturn FILE_NAME
    }

    private companion object {
        private const val EXTENSION = "ext"
        private const val FILE_NAME = "name.$EXTENSION"
        private const val CHAT_FOLDER_NAME = "chatFolder"
    }
}
