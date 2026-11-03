package mega.privacy.android.feature.zipbrowser.action

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.model.ZipFileTypedNode
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryToFileUseCase
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipEntryDownloadStrategyTest {

    private val extractZipEntryToFileUseCase = mock<ExtractZipEntryToFileUseCase>()
    private val viewModel = mock<NodeOptionsActionViewModel>()

    private val underTest = ZipEntryDownloadStrategy(extractZipEntryToFileUseCase)

    private val entry = ZipEntryTypedFileNode(
        entryPath = ENTRY_PATH,
        archivePath = ARCHIVE_PATH,
        isNestedArchive = false,
        id = NodeId(1L),
        name = "a.txt",
        size = 1L,
        modificationTime = 0L,
        type = UnMappedFileTypeInfo(extension = "txt"),
    )

    @BeforeEach
    fun resetMocks() {
        reset(extractZipEntryToFileUseCase, viewModel)
    }

    @Test
    fun `test that download saves the extracted file of the entry`() = runTest {
        whenever(extractZipEntryToFileUseCase(ARCHIVE_PATH, ENTRY_PATH, null))
            .thenReturn(EXTRACTED_PATH)

        underTest.download(entry, provider(this))
        testScheduler.advanceUntilIdle()

        val captor = argumentCaptor<ZipFileTypedNode>()
        verify(viewModel).downloadZipFile(captor.capture(), eq(false))
        assertThat(captor.firstValue.file.path).isEqualTo(EXTRACTED_PATH)
    }

    @Test
    fun `test that download saves nothing when the entry cannot be extracted`() = runTest {
        whenever(extractZipEntryToFileUseCase(ARCHIVE_PATH, ENTRY_PATH, null))
            .thenAnswer { throw ZipArchiveException.EntryExtractionFailed(ENTRY_PATH) }

        underTest.download(entry, provider(this))
        testScheduler.advanceUntilIdle()

        verify(viewModel, never()).downloadZipFile(any(), any())
    }

    private fun provider(scope: TestScope) = mock<SingleNodeActionProvider> {
        on { viewModel } doReturn viewModel
        on { coroutineScope } doReturn scope
    }

    companion object {
        private const val ARCHIVE_PATH = "/storage/a.zip"
        private const val ENTRY_PATH = "docs/a.txt"
        private const val EXTRACTED_PATH = "/cache/zip_browser/abc/docs/a.txt"
    }
}
