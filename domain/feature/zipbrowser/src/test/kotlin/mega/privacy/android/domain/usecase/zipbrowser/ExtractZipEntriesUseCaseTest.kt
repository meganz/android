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
import mega.privacy.android.domain.repository.ZipArchiveRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ExtractZipEntriesUseCaseTest {

    private val zipArchiveRepository = mock<ZipArchiveRepository>()
    private val underTest = ExtractZipEntriesUseCase(zipArchiveRepository = zipArchiveRepository)

    @BeforeEach
    fun resetMocks() {
        reset(zipArchiveRepository)
    }

    @Test
    fun `test that invoke extracts every selected file`() = runTest {
        stub(entry(0, "a.txt"), entry(1, "b.txt"))

        val states = underTest(ARCHIVE, listOf("a.txt", "b.txt")).toList()

        verify(zipArchiveRepository).extractEntry(ARCHIVE, "a.txt", null)
        verify(zipArchiveRepository).extractEntry(ARCHIVE, "b.txt", null)
        val finished = states.last() as ZipBatchExtractionState.Finished
        assertThat(finished.extractedPaths).containsExactly("/cache/a.txt", "/cache/b.txt")
        assertThat(finished.filesTotal).isEqualTo(2)
    }

    @Test
    fun `test that invoke expands a selected folder to the files below it`() = runTest {
        stub(
            entry(0, "docs", isDirectory = true),
            entry(1, "docs/a.txt"),
            entry(2, "docs/sub", isDirectory = true),
            entry(3, "docs/sub/b.txt"),
            entry(4, "other.txt"),
        )

        val finished = underTest(ARCHIVE, listOf("docs")).toList()
            .last() as ZipBatchExtractionState.Finished

        verify(zipArchiveRepository).extractEntry(ARCHIVE, "docs/a.txt", null)
        verify(zipArchiveRepository).extractEntry(ARCHIVE, "docs/sub/b.txt", null)
        verify(zipArchiveRepository, never()).extractEntry(ARCHIVE, "other.txt", null)
        assertThat(finished.succeededCount).isEqualTo(2)
        assertThat(finished.filesTotal).isEqualTo(2)
    }

    @Test
    fun `test that invoke extracts an entry once when it is selected twice`() = runTest {
        stub(entry(0, "docs", isDirectory = true), entry(1, "docs/a.txt"))

        underTest(ARCHIVE, listOf("docs", "docs/a.txt")).toList()

        verify(zipArchiveRepository).extractEntry(ARCHIVE, "docs/a.txt", null)
    }

    @Test
    fun `test that invoke reports progress before and after each file`() = runTest {
        stub(entry(0, "a.txt"), entry(1, "b.txt"))

        val progress = underTest(ARCHIVE, listOf("a.txt", "b.txt")).toList()
            .filterIsInstance<ZipBatchExtractionState.InProgress>()

        assertThat(progress.map { it.filesCompleted }).containsExactly(0, 1, 1, 2).inOrder()
        assertThat(progress.all { it.filesTotal == 2 }).isTrue()
        assertThat(progress.last().fraction).isEqualTo(1f)
    }

    @Test
    fun `test that invoke reports the bytes of a file while it is being written`() = runTest {
        stub(entry(0, "big.bin", size = 1_000L), entry(1, "small.bin", size = 1_000L))
        whenever(zipArchiveRepository.extractEntry(ARCHIVE, "big.bin", null)).thenReturn(
            flowOf(
                ZipExtractionState.InProgress(500L, 1_000L),
                ZipExtractionState.Completed("/cache/big.bin"),
            )
        )

        val progress = underTest(ARCHIVE, listOf("big.bin", "small.bin")).toList()
            .filterIsInstance<ZipBatchExtractionState.InProgress>()

        assertThat(progress.map { it.bytesDone }).contains(500L)
        assertThat(progress.all { it.bytesTotal == 2_000L }).isTrue()
        assertThat(progress.last().bytesDone).isEqualTo(2_000L)
    }

    @Test
    fun `test that invoke keeps going and summarises when one entry fails`() = runTest {
        stub(entry(0, "a.txt"), entry(1, "bad.txt"), entry(2, "c.txt"))
        whenever(zipArchiveRepository.extractEntry(ARCHIVE, "bad.txt", null)).thenReturn(
            flowOf(ZipExtractionState.Failed(ZipArchiveException.EntryExtractionFailed("bad.txt")))
        )

        val finished = underTest(ARCHIVE, listOf("a.txt", "bad.txt", "c.txt")).toList()
            .last() as ZipBatchExtractionState.Finished

        assertThat(finished.extractedPaths).hasSize(2)
        assertThat(finished.failures.keys).containsExactly("bad.txt")
        assertThat(finished.hasFailures).isTrue()
        assertThat(finished.filesTotal).isEqualTo(3)
    }

    @Test
    fun `test that invoke stops at the first file lost to the connection`() = runTest {
        stub(entry(0, "a.txt"), entry(1, "b.txt"), entry(2, "c.txt"))
        whenever(zipArchiveRepository.extractEntry(ARCHIVE, "b.txt", null)).thenReturn(
            flowOf(ZipExtractionState.Failed(ZipArchiveException.RemoteReadFailed()))
        )

        val states = underTest(ARCHIVE, listOf("a.txt", "b.txt", "c.txt")).toList()

        assertThat((states.last() as ZipBatchExtractionState.Failed).cause)
            .isInstanceOf(ZipArchiveException.RemoteReadFailed::class.java)
        verify(zipArchiveRepository, never()).extractEntry(ARCHIVE, "c.txt", null)
    }

    @Test
    fun `test that invoke fails before writing anything when there is not enough room`() = runTest {
        stub(entry(0, "big.bin", size = 5_000L), freeBytes = 100L)

        val states = underTest(ARCHIVE, listOf("big.bin")).toList()

        val failure = states.single() as ZipBatchExtractionState.Failed
        assertThat(failure.cause).isInstanceOf(ZipArchiveException.InsufficientStorage::class.java)
        verify(zipArchiveRepository, never()).extractEntry(any(), any(), anyOrNull())
    }

    @Test
    fun `test that invoke fails when the archive cannot be read`() = runTest {
        whenever(zipArchiveRepository.getArchiveIndex(ARCHIVE))
            .thenAnswer { throw ZipArchiveException.Corrupted() }

        val states = underTest(ARCHIVE, listOf("a.txt")).toList()

        assertThat((states.single() as ZipBatchExtractionState.Failed).cause)
            .isInstanceOf(ZipArchiveException.Corrupted::class.java)
    }

    @Test
    fun `test that invoke ignores a selection that is not in the archive`() = runTest {
        stub(entry(0, "a.txt"))

        val finished = underTest(ARCHIVE, listOf("gone.txt")).toList()
            .last() as ZipBatchExtractionState.Finished

        assertThat(finished.extractedPaths).isEmpty()
        assertThat(finished.failures).isEmpty()
        assertThat(finished.filesTotal).isEqualTo(0)
    }

    private suspend fun stub(vararg entries: ZipArchiveEntry, freeBytes: Long = Long.MAX_VALUE) {
        val index = ZipArchiveIndex(ARCHIVE, entries.associateBy { it.path }, isEncrypted = false)
        whenever(zipArchiveRepository.getArchiveIndex(ARCHIVE)).thenReturn(index)
        whenever(zipArchiveRepository.getExtractionFreeBytes()).thenReturn(freeBytes)
        whenever(zipArchiveRepository.extractEntry(eq(ARCHIVE), any(), anyOrNull()))
            .thenAnswer { invocation ->
                flowOf(ZipExtractionState.Completed("/cache/${invocation.arguments[1]}"))
            }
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
