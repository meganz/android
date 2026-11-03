package mega.privacy.android.feature.zipbrowser.action

import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryToFileUseCase
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.ShareFilesToMegaNavKey
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipEntrySaveToMegaStrategyTest {

    private val extractZipEntryToFileUseCase = mock<ExtractZipEntryToFileUseCase>()
    private val viewModel = mock<NodeOptionsActionViewModel>()
    private val navigationHandler = mock<NavigationHandler>()

    private val underTest = ZipEntrySaveToMegaStrategy(extractZipEntryToFileUseCase)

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
        reset(extractZipEntryToFileUseCase, viewModel, navigationHandler)
    }

    @Test
    fun `test that saveToMega uploads the extracted file of the entry`() = runTest {
        whenever(extractZipEntryToFileUseCase(ARCHIVE_PATH, ENTRY_PATH, null))
            .thenReturn(EXTRACTED_PATH)
        whenever(viewModel.localFileProviderUri(EXTRACTED_PATH)).thenReturn(PROVIDER_URI)

        underTest.saveToMega(entry, provider(this))
        testScheduler.advanceUntilIdle()

        verify(navigationHandler).navigate(
            ShareFilesToMegaNavKey(shareUris = listOf(UriPath(PROVIDER_URI)))
        )
    }

    @Test
    fun `test that saveToMega uploads nothing when the entry cannot be extracted`() = runTest {
        whenever(extractZipEntryToFileUseCase(ARCHIVE_PATH, ENTRY_PATH, null))
            .thenAnswer { throw ZipArchiveException.EntryExtractionFailed(ENTRY_PATH) }

        underTest.saveToMega(entry, provider(this))
        testScheduler.advanceUntilIdle()

        verify(navigationHandler, never()).navigate(any<NavKey>(), anyOrNull())
    }

    @Test
    fun `test that saveToMega uploads nothing when the extracted file has no content uri`() =
        runTest {
            whenever(extractZipEntryToFileUseCase(ARCHIVE_PATH, ENTRY_PATH, null))
                .thenReturn(EXTRACTED_PATH)
            whenever(viewModel.localFileProviderUri(EXTRACTED_PATH)).thenReturn(null)

            underTest.saveToMega(entry, provider(this))
            testScheduler.advanceUntilIdle()

            verify(navigationHandler, never()).navigate(any<NavKey>(), anyOrNull())
        }

    private fun provider(scope: TestScope) = mock<SingleNodeActionProvider> {
        on { viewModel } doReturn viewModel
        on { coroutineScope } doReturn scope
        on { navigationHandler } doReturn navigationHandler
    }

    companion object {
        private const val ARCHIVE_PATH = "/storage/a.zip"
        private const val ENTRY_PATH = "docs/a.txt"
        private const val EXTRACTED_PATH = "/cache/zip_browser/abc/docs/a.txt"
        private const val PROVIDER_URI = "content://provider/cache/zip_browser/abc/docs/a.txt"
    }
}
