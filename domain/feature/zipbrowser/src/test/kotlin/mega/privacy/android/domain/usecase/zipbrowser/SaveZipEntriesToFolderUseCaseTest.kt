package mega.privacy.android.domain.usecase.zipbrowser

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.uri.UriPath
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
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

/**
 * The archive is already a local file, so saving a selection is a local copy: each file is written
 * out of the archive and copied into the folder the user picked before the next one is taken out.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SaveZipEntriesToFolderUseCaseTest {

    private val zipArchiveRepository = mock<ZipArchiveRepository>()
    private val fileSystemRepository = mock<FileSystemRepository>()

    private val underTest = SaveZipEntriesToFolderUseCase(
        zipArchiveRepository = zipArchiveRepository,
        fileSystemRepository = fileSystemRepository,
    )

    @TempDir
    lateinit var tempDir: File

    private lateinit var staging: File

    private val destination = UriPath("content://tree/primary%3ADownload")

    @BeforeEach
    fun setUp() {
        reset(zipArchiveRepository, fileSystemRepository)
        staging = File(tempDir, "staging").apply { mkdirs() }
        zipArchiveRepository.stub {
            onBlocking { newStagingFolderPath() } doAnswer { staging.absolutePath }
            onBlocking { getExtractionFreeBytes() } doAnswer { Long.MAX_VALUE }
            onBlocking { getUniqueChildName(any(), any()) } doAnswer { it.arguments[1] as String }
            onBlocking { copyExtractedFile(any(), any(), any()) } doAnswer { it.arguments[2] as String }
        }
    }

    @Test
    fun `test that a selected folder keeps the structure it had in the archive`() = runTest {
        stubIndex(
            entry(0, "docs", isDirectory = true),
            entry(1, "docs/deep", isDirectory = true),
            entry(2, "docs/deep/a.txt"),
        )
        stubExtraction()

        val finished = underTest(ARCHIVE, listOf("docs"), destination).toList()
            .last() as ZipBatchExtractionState.Finished

        verify(zipArchiveRepository).copyExtractedFile(
            File(staging, "docs/deep/a.txt").absolutePath,
            destination,
            "docs/deep/a.txt",
        )
        assertThat(finished.extractedPaths).containsExactly("docs/deep/a.txt")
        assertThat(finished.rootPaths).containsExactly("docs")
    }

    @Test
    fun `test that a selected folder clashing with one in the destination gets a free name`() =
        runTest {
            stubIndex(entry(0, "docs", isDirectory = true), entry(1, "docs/a.txt"))
            stubExtraction()
            zipArchiveRepository.stub {
                onBlocking { getUniqueChildName(destination, "docs") } doReturn "docs (1)"
            }

            underTest(ARCHIVE, listOf("docs"), destination).toList()

            verify(zipArchiveRepository)
                .copyExtractedFile(any(), eq(destination), eq("docs (1)/a.txt"))
        }

    @Test
    fun `test that a selected file lands directly in the destination`() = runTest {
        stubIndex(entry(0, "docs", isDirectory = true), entry(1, "docs/a.txt"))
        stubExtraction()

        underTest(ARCHIVE, listOf("docs/a.txt"), destination).toList()

        verify(zipArchiveRepository).copyExtractedFile(any(), eq(destination), eq("a.txt"))
    }

    @Test
    fun `test that everything goes into one new folder when a folder name is given`() = runTest {
        stubIndex(entry(0, "docs", isDirectory = true), entry(1, "docs/a.txt"), entry(2, "b.txt"))
        stubExtraction()
        zipArchiveRepository.stub {
            onBlocking { getUniqueChildName(destination, "Summer Trip") } doReturn "Summer Trip (1)"
        }

        val finished = underTest(
            archivePath = ARCHIVE,
            entryPaths = listOf("docs", "b.txt"),
            destination = destination,
            intoFolderNamed = "Summer Trip",
        ).toList().last() as ZipBatchExtractionState.Finished

        assertThat(finished.extractedPaths)
            .containsExactly("Summer Trip (1)/docs/a.txt", "Summer Trip (1)/b.txt")
        assertThat(finished.rootPaths).containsExactly("Summer Trip (1)")
        verify(zipArchiveRepository, never()).getUniqueChildName(destination, "docs")
    }

    @Test
    fun `test that each file is copied and removed from staging before the next is extracted`() =
        runTest {
            stubIndex(entry(0, "a.txt"), entry(1, "b.txt"))
            stubExtraction()

            underTest(ARCHIVE, listOf("a.txt", "b.txt"), destination).toList()

            inOrder(zipArchiveRepository, fileSystemRepository) {
                verify(zipArchiveRepository).extractEntryToFolder(
                    eq(ARCHIVE), eq("a.txt"), any(), anyOrNull(),
                )
                verify(zipArchiveRepository).copyExtractedFile(any(), any(), eq("a.txt"))
                verify(fileSystemRepository).deleteFile(File(staging, "a.txt"))
                verify(zipArchiveRepository).extractEntryToFolder(
                    eq(ARCHIVE), eq("b.txt"), any(), anyOrNull(),
                )
            }
        }

    @Test
    fun `test that the staging folder is removed once the selection has been saved`() = runTest {
        stubIndex(entry(0, "a.txt"))
        stubExtraction()

        underTest(ARCHIVE, listOf("a.txt"), destination).toList()

        verify(fileSystemRepository).deleteFolderAndItsFiles(staging.absolutePath)
    }

    @Test
    fun `test that nothing is written when the destination has no room for the selection`() =
        runTest {
            stubIndex(entry(0, "a.txt", size = 100L), entry(1, "b.txt", size = 100L))
            zipArchiveRepository.stub {
                onBlocking { getDestinationFreeBytes(UriPath("/out")) } doAnswer { 150L }
            }

            val states = underTest(ARCHIVE, listOf("a.txt", "b.txt"), UriPath("/out")).toList()

            val failure = (states.last() as ZipBatchExtractionState.Failed).cause
            assertThat((failure as ZipArchiveException.InsufficientStorage).requiredBytes)
                .isEqualTo(200L)
            verify(zipArchiveRepository, never())
                .extractEntryToFolder(any(), any(), any(), anyOrNull())
        }

    @Test
    fun `test that nothing is written when the largest file does not fit where it is extracted`() =
        runTest {
            stubIndex(entry(0, "a.txt", size = 100L))
            zipArchiveRepository.stub { onBlocking { getExtractionFreeBytes() } doAnswer { 1L } }

            val states = underTest(ARCHIVE, listOf("a.txt"), UriPath("/out")).toList()

            assertThat(states.last()).isInstanceOf(ZipBatchExtractionState.Failed::class.java)
            verify(zipArchiveRepository, never())
                .extractEntryToFolder(any(), any(), any(), anyOrNull())
        }

    @Test
    fun `test that the selection is saved when only its largest file fits where it is extracted`() =
        runTest {
            stubIndex(entry(0, "a.txt", size = 100L), entry(1, "b.txt", size = 100L))
            stubExtraction()
            zipArchiveRepository.stub {
                onBlocking { getExtractionFreeBytes() } doAnswer { 150L }
                onBlocking { getDestinationFreeBytes(UriPath("/out")) } doAnswer { 1_000L }
            }

            val states = underTest(ARCHIVE, listOf("a.txt", "b.txt"), UriPath("/out")).toList()

            assertThat(states.last()).isInstanceOf(ZipBatchExtractionState.Finished::class.java)
        }

    @Test
    fun `test that an entry that cannot be extracted does not lose the ones that could`() =
        runTest {
            stubIndex(entry(0, "good.txt"), entry(1, "bad.txt"))
            stubExtraction()
            whenever(
                zipArchiveRepository.extractEntryToFolder(
                    eq(ARCHIVE), eq("bad.txt"), any(), anyOrNull(),
                )
            ).thenReturn(
                flowOf(
                    ZipExtractionState.Failed(ZipArchiveException.EntryExtractionFailed("bad.txt"))
                )
            )

            val finished = underTest(ARCHIVE, listOf("good.txt", "bad.txt"), destination)
                .toList().last() as ZipBatchExtractionState.Finished

            assertThat(finished.extractedPaths).containsExactly("good.txt")
            assertThat(finished.failures.keys).containsExactly("bad.txt")
            assertThat(finished.filesTotal).isEqualTo(2)
            assertThat(finished.succeededCount).isEqualTo(1)
        }

    @Test
    fun `test that a file that cannot be copied is reported against that file`() = runTest {
        stubIndex(entry(0, "a.txt"), entry(1, "b.txt"))
        stubExtraction()
        zipArchiveRepository.stub {
            onBlocking { copyExtractedFile(any(), any(), eq("a.txt")) } doAnswer {
                throw IllegalStateException("disk gone")
            }
        }

        val finished = underTest(ARCHIVE, listOf("a.txt", "b.txt"), destination).toList()
            .last() as ZipBatchExtractionState.Finished

        assertThat(finished.extractedPaths).containsExactly("b.txt")
        assertThat(finished.failures["a.txt"])
            .isInstanceOf(ZipArchiveException.EntryCopyFailed::class.java)
        verify(fileSystemRepository).deleteFile(File(staging, "a.txt"))
    }

    @Test
    fun `test that losing the connection stops the batch and clears the staging folder`() =
        runTest {
            stubIndex(entry(0, "a.txt"), entry(1, "b.txt"), entry(2, "c.txt"))
            stubExtraction()
            whenever(
                zipArchiveRepository.extractEntryToFolder(
                    eq(ARCHIVE), eq("b.txt"), any(), anyOrNull(),
                )
            ).thenReturn(flowOf(ZipExtractionState.Failed(ZipArchiveException.RemoteReadFailed())))

            val states = underTest(ARCHIVE, listOf("a.txt", "b.txt", "c.txt"), destination)
                .toList()

            assertThat((states.last() as ZipBatchExtractionState.Failed).cause)
                .isInstanceOf(ZipArchiveException.RemoteReadFailed::class.java)
            verify(zipArchiveRepository, never())
                .extractEntryToFolder(eq(ARCHIVE), eq("c.txt"), any(), anyOrNull())
            verify(fileSystemRepository).deleteFolderAndItsFiles(staging.absolutePath)
        }

    @Test
    fun `test that progress is reported after each file as well as before it`() = runTest {
        stubIndex(entry(0, "a.txt", size = 10L), entry(1, "b.txt", size = 30L))
        stubExtraction()

        val progress = underTest(ARCHIVE, listOf("a.txt", "b.txt"), destination).toList()
            .filterIsInstance<ZipBatchExtractionState.InProgress>()

        assertThat(progress.map { it.filesCompleted }).containsExactly(0, 1, 1, 2).inOrder()
        assertThat(progress.map { it.bytesDone }).containsExactly(0L, 10L, 10L, 40L).inOrder()
    }

    @Test
    fun `test that invoke copies the locked file into the same folder when a password is given during the batch`() =
        runTest {
            stubIndex(
                entry(0, "docs", isDirectory = true),
                entry(1, "docs/plain.txt"),
                entry(2, "docs/secret.txt"),
            )
            whenever(zipArchiveRepository.extractEntryToFolder(any(), any(), any(), anyOrNull()))
                .doAnswer { invocation ->
                    val entryPath = invocation.arguments[1] as String
                    if (entryPath == "docs/secret.txt" && invocation.arguments[3] == null) {
                        flowOf(ZipExtractionState.Failed(ZipArchiveException.PasswordRequired))
                    } else {
                        File(staging, entryPath).apply {
                            parentFile?.mkdirs()
                            writeText("extracted")
                        }
                        flowOf(ZipExtractionState.Completed(File(staging, entryPath).absolutePath))
                    }
                }

            val finished = underTest(
                archivePath = ARCHIVE,
                entryPaths = listOf("docs"),
                destination = destination,
                passwordRequest = { _, _ -> "123456".toCharArray() },
            ).toList().last() as ZipBatchExtractionState.Finished

            assertThat(finished.failures).isEmpty()
            assertThat(finished.extractedPaths)
                .containsExactly("docs/plain.txt", "docs/secret.txt").inOrder()
            assertThat(finished.rootPaths).containsExactly("docs")
        }

    private fun stubExtraction() {
        whenever(zipArchiveRepository.extractEntryToFolder(any(), any(), any(), anyOrNull()))
            .doAnswer { invocation ->
                val entryPath = invocation.arguments[1] as String
                File(staging, entryPath).apply {
                    parentFile?.mkdirs()
                    writeText("extracted")
                }
                flowOf(ZipExtractionState.Completed(File(staging, entryPath).absolutePath))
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
    }
}
