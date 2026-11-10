package mega.privacy.android.domain.usecase.zipbrowser

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.domain.entity.zipbrowser.ZipExtractionState
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.repository.ZipArchiveRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ExtractZipEntriesForUploadUseCaseTest {

    private val zipArchiveRepository = mock<ZipArchiveRepository>()
    private val fileSystemRepository = mock<FileSystemRepository>()

    private val underTest = ExtractZipEntriesForUploadUseCase(
        zipArchiveRepository = zipArchiveRepository,
        fileSystemRepository = fileSystemRepository,
    )

    @TempDir
    lateinit var tempDir: File

    private lateinit var staging: File

    @BeforeEach
    fun setUp() {
        reset(zipArchiveRepository, fileSystemRepository)
        staging = File(tempDir, "staging").apply { mkdirs() }
        zipArchiveRepository.stub {
            onBlocking { newStagingFolderPath() } doAnswer { staging.absolutePath }
            onBlocking { getExtractionFreeBytes() } doAnswer { Long.MAX_VALUE }
        }
    }

    @Test
    fun `test that the selected items are the roots handed to the upload`() = runTest {
        stubIndex(
            entry(0, "photos", isDirectory = true),
            entry(1, "photos/a.jpg"),
            entry(2, "photos/b.jpg"),
            entry(3, "notes.txt"),
        )
        stubExtraction(staging)

        val finished = underTest(ARCHIVE, listOf("photos", "notes.txt")).toList()
            .last() as ZipBatchExtractionState.Finished

        assertThat(finished.rootPaths).containsExactly(
            File(staging, "photos").path,
            File(staging, "notes.txt").path,
        )
        assertThat(finished.extractedPaths).hasSize(3)
        assertThat(finished.filesTotal).isEqualTo(3)
    }

    @Test
    fun `test that everything goes under one folder when a folder name is given`() = runTest {
        stubIndex(entry(0, "photos", isDirectory = true), entry(1, "photos/a.jpg"))
        val output = File(staging, "Summer Trip")
        stubExtraction(output)

        val finished = underTest(ARCHIVE, listOf("photos"), intoFolderNamed = "Summer Trip")
            .toList().last() as ZipBatchExtractionState.Finished

        verify(zipArchiveRepository)
            .extractEntryToFolder(eq(ARCHIVE), eq("photos/a.jpg"), eq(output.path), anyOrNull())
        assertThat(finished.rootPaths).containsExactly(output.path)
    }

    @Test
    fun `test that the extracted files are kept for the upload`() = runTest {
        stubIndex(entry(0, "a.txt"))
        stubExtraction(staging)

        underTest(ARCHIVE, listOf("a.txt")).toList()

        verify(fileSystemRepository, never()).deleteFolderAndItsFiles(any())
    }

    @Test
    fun `test that losing the connection stops the batch and removes what was written`() =
        runTest {
            stubIndex(entry(0, "a.txt"), entry(1, "b.txt"), entry(2, "c.txt"))
            stubExtraction(staging)
            whenever(
                zipArchiveRepository.extractEntryToFolder(
                    eq(ARCHIVE), eq("b.txt"), any(), anyOrNull(),
                )
            ).thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.RemoteReadFailed())))

            val states = underTest(ARCHIVE, listOf("a.txt", "b.txt", "c.txt")).toList()

            assertThat((states.last() as ZipBatchExtractionState.Failed).cause)
                .isInstanceOf(ZipArchiveException.RemoteReadFailed::class.java)
            verify(zipArchiveRepository, never())
                .extractEntryToFolder(eq(ARCHIVE), eq("c.txt"), any(), anyOrNull())
            verify(fileSystemRepository).deleteFolderAndItsFiles(staging.absolutePath)
        }

    @Test
    fun `test that a batch where nothing came out has no roots and leaves nothing behind`() =
        runTest {
            stubIndex(entry(0, "a.txt"))
            whenever(zipArchiveRepository.extractEntryToFolder(any(), any(), any(), anyOrNull()))
                .thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.PasswordRequired)))

            val finished = underTest(ARCHIVE, listOf("a.txt")).toList()
                .last() as ZipBatchExtractionState.Finished

            assertThat(finished.rootPaths).isEmpty()
            assertThat(finished.failures["a.txt"]).isEqualTo(ZipArchiveException.PasswordRequired)
            verify(fileSystemRepository).deleteFolderAndItsFiles(staging.absolutePath)
        }

    @Test
    fun `test that a selected folder with nothing extracted is not a root`() = runTest {
        stubIndex(
            entry(0, "photos", isDirectory = true),
            entry(1, "photos/a.jpg"),
            entry(2, "notes.txt"),
        )
        stubExtraction(staging)
        whenever(
            zipArchiveRepository.extractEntryToFolder(
                eq(ARCHIVE), eq("photos/a.jpg"), any(), anyOrNull(),
            )
        ).thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.PasswordRequired)))

        val finished = underTest(ARCHIVE, listOf("photos", "notes.txt")).toList()
            .last() as ZipBatchExtractionState.Finished

        assertThat(finished.rootPaths).containsExactly(File(staging, "notes.txt").path)
    }

    @Test
    fun `test that invoke keeps the extracted files and the structure when a password is given during the batch`() =
        runTest {
            stubIndex(
                entry(0, "photos", isDirectory = true),
                entry(1, "photos/plain.jpg"),
                entry(2, "photos/secret.jpg"),
            )
            stubLockedExtraction("photos/secret.jpg")
            val requests = mutableListOf<Pair<String, ZipArchiveException>>()

            val finished = underTest(
                archivePath = ARCHIVE,
                entryPaths = listOf("photos"),
                passwordRequest = { entryPath, cause ->
                    requests += entryPath to cause
                    PASSWORD
                },
            ).toList().last() as ZipBatchExtractionState.Finished

            assertThat(requests)
                .containsExactly("photos/secret.jpg" to ZipArchiveException.PasswordRequired)
            assertThat(finished.failures).isEmpty()
            assertThat(finished.extractedPaths).containsExactly(
                File(staging, "photos/plain.jpg").path,
                File(staging, "photos/secret.jpg").path,
            )
            assertThat(finished.rootPaths).containsExactly(File(staging, "photos").path)
            verify(zipArchiveRepository, times(1)).extractEntryToFolder(
                eq(ARCHIVE), eq("photos/plain.jpg"), any(), anyOrNull(),
            )
        }

    @Test
    fun `test that invoke asks again when the archive rejects the password`() = runTest {
        stubIndex(entry(0, "secret.jpg"))
        stubLockedExtraction("secret.jpg")
        val causes = mutableListOf<ZipArchiveException>()
        val wrong = "wrong".toCharArray()

        underTest(
            archivePath = ARCHIVE,
            entryPaths = listOf("secret.jpg"),
            passwordRequest = { _, cause ->
                causes += cause
                if (causes.size == 1) wrong else PASSWORD
            },
        ).toList()

        assertThat(causes).containsExactly(
            ZipArchiveException.PasswordRequired,
            ZipArchiveException.WrongPassword,
        ).inOrder()
    }

    @Test
    fun `test that invoke stops asking for the password after the request is declined`() =
        runTest {
            stubIndex(entry(0, "a.jpg"), entry(1, "b.jpg"))
            stubLockedExtraction("a.jpg", "b.jpg")
            var requestCount = 0

            val finished = underTest(
                archivePath = ARCHIVE,
                entryPaths = listOf("a.jpg", "b.jpg"),
                passwordRequest = { _, _ ->
                    requestCount++
                    null
                },
            ).toList().last() as ZipBatchExtractionState.Finished

            assertThat(requestCount).isEqualTo(1)
            assertThat(finished.failures.keys).containsExactly("a.jpg", "b.jpg")
        }

    private fun stubExtraction(folder: File) {
        whenever(zipArchiveRepository.extractEntryToFolder(any(), any(), any(), anyOrNull()))
            .doAnswer { invocation ->
                val target = File(folder, invocation.arguments[1] as String).apply {
                    parentFile?.mkdirs()
                    writeText("extracted")
                }
                flowOf(ZipExtractionState.Completed(target.absolutePath))
            }
    }

    private fun stubLockedExtraction(vararg lockedPaths: String) {
        whenever(zipArchiveRepository.extractEntryToFolder(any(), any(), any(), anyOrNull()))
            .doAnswer { invocation ->
                val entryPath = invocation.arguments[1] as String
                val password = invocation.arguments[3] as CharArray?
                when {
                    entryPath in lockedPaths && password == null ->
                        flowOf(ZipExtractionState.Failed(ZipArchiveException.PasswordRequired))

                    entryPath in lockedPaths && !password.contentEquals(PASSWORD) ->
                        flowOf(ZipExtractionState.Failed(ZipArchiveException.WrongPassword))

                    else -> {
                        val target = File(staging, entryPath).apply {
                            parentFile?.mkdirs()
                            writeText("extracted")
                        }
                        flowOf(ZipExtractionState.Completed(target.path))
                    }
                }
            }
    }

    private fun stubIndex(vararg entries: ZipArchiveEntry) {
        val index = ZipArchiveIndex(ARCHIVE, entries.associateBy { it.path }, isEncrypted = false)
        zipArchiveRepository.stub { onBlocking { getArchiveIndex(ARCHIVE) } doAnswer { index } }
    }

    private fun entry(
        index: Int,
        path: String,
        isDirectory: Boolean = false,
        size: Long = 1L,
    ) = ZipArchiveEntry(
        index = index,
        path = path,
        name = path.substringAfterLast('/'),
        parentPath = path.substringBeforeLast('/', "").takeIf { it.isNotEmpty() },
        size = size,
        modificationTime = 0L,
        isDirectory = isDirectory,
        isEncrypted = false,
        isNameDecodable = true,
    )

    private companion object {
        const val ARCHIVE = "/storage/a.zip"
        val PASSWORD = "123456".toCharArray()
    }
}
