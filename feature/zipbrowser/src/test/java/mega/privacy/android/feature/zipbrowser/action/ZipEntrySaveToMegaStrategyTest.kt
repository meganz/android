package mega.privacy.android.feature.zipbrowser.action

import androidx.navigation3.runtime.NavKey
import android.content.Context
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryToFileUseCase
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.ShareFilesToMegaNavKey
import mega.privacy.android.feature.zipbrowser.password.ZipArchivePasswords
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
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

    private val context = mock<Context>()
    private val postMessage = mock<(String) -> Unit>()
    private var zipArchivePasswords = ZipArchivePasswords()

    private val underTest
        get() = ZipEntrySaveToMegaStrategy(extractZipEntryToFileUseCase, zipArchivePasswords)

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
        zipArchivePasswords = ZipArchivePasswords()
        reset(context, postMessage, extractZipEntryToFileUseCase, viewModel, navigationHandler)
        whenever(context.getString(any())).thenReturn(GENERAL_ERROR)
    }

    @Test
    fun `test that saveToMega uploads the extracted file of the entry`() = runTest {
        whenever(extractZipEntryToFileUseCase(ARCHIVE_PATH, ENTRY_PATH, null))
            .thenReturn(EXTRACTED_PATH)

        underTest.saveToMega(entry, provider(this))
        testScheduler.advanceUntilIdle()

        verify(navigationHandler).navigate(
            ShareFilesToMegaNavKey(localPaths = listOf(EXTRACTED_PATH))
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
    fun `test that saveToMega extracts the entry with the password held for the archive`() = runTest {
        val password = "secret".toCharArray()
        zipArchivePasswords.hold(ARCHIVE_PATH, password)
        whenever(extractZipEntryToFileUseCase(ARCHIVE_PATH, ENTRY_PATH, password))
            .thenAnswer { throw ZipArchiveException.EntryExtractionFailed(ENTRY_PATH) }

        underTest.saveToMega(entry, provider(this))
        testScheduler.advanceUntilIdle()

        verify(extractZipEntryToFileUseCase)(ARCHIVE_PATH, ENTRY_PATH, password)
    }

    @Test
    fun `test that saveToMega tells the user when the archive password is missing`() = runTest {
        whenever(extractZipEntryToFileUseCase(ARCHIVE_PATH, ENTRY_PATH, null))
            .thenAnswer { throw ZipArchiveException.PasswordRequired }
        whenever(context.getString(sharedR.string.zip_browser_password_dialog_message))
            .thenReturn(PASSWORD_REQUIRED)

        underTest.saveToMega(entry, provider(this))
        testScheduler.advanceUntilIdle()

        verify(postMessage)(PASSWORD_REQUIRED)
    }

    @Test
    fun `test that saveToMega tells the user when the archive password is wrong`() = runTest {
        whenever(extractZipEntryToFileUseCase(ARCHIVE_PATH, ENTRY_PATH, null))
            .thenAnswer { throw ZipArchiveException.WrongPassword }
        whenever(context.getString(sharedR.string.zip_browser_password_dialog_error_incorrect))
            .thenReturn(WRONG_PASSWORD)

        underTest.saveToMega(entry, provider(this))
        testScheduler.advanceUntilIdle()

        verify(postMessage)(WRONG_PASSWORD)
    }

    @Test
    fun `test that saveToMega tells the user when the entry cannot be extracted`() = runTest {
        whenever(extractZipEntryToFileUseCase(ARCHIVE_PATH, ENTRY_PATH, null))
            .thenAnswer { throw ZipArchiveException.EntryExtractionFailed(ENTRY_PATH) }

        underTest.saveToMega(entry, provider(this))
        testScheduler.advanceUntilIdle()

        verify(postMessage)(GENERAL_ERROR)
        verify(context).getString(sharedR.string.general_text_error)
    }

    private fun provider(scope: TestScope) = mock<SingleNodeActionProvider> {
        on { viewModel } doReturn viewModel
        on { coroutineScope } doReturn scope
        on { context } doReturn context
        on { postMessage } doReturn postMessage
        on { navigationHandler } doReturn navigationHandler
    }

    companion object {
        private const val ARCHIVE_PATH = "/storage/a.zip"
        private const val GENERAL_ERROR = "An error occurred, try again"
        private const val PASSWORD_REQUIRED = "This ZIP file is password protected."
        private const val WRONG_PASSWORD = "Incorrect password"
        private const val ENTRY_PATH = "docs/a.txt"
        private const val EXTRACTED_PATH = "/cache/zip_browser/abc/docs/a.txt"
    }
}
