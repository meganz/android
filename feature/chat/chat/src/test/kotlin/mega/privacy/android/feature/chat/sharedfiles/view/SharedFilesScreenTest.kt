package mega.privacy.android.feature.chat.sharedfiles.view

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.onNodeWithPlural
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileMessage
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesAvailableActions
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesUiState
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.annotation.Config
import java.time.ZoneOffset
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SharedFilesScreenTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onLoadMore = mock<() -> Unit>()
    private val onFileClick = mock<(SharedFileMessage) -> Unit>()
    private val onDownload = mock<(List<Long>) -> Unit>()
    private val onSaveOffline = mock<(Long) -> Unit>()
    private val onRemoveOffline = mock<(Long) -> Unit>()
    private val onImport = mock<(List<Long>) -> Unit>()
    private val onForward = mock<(List<Long>) -> Unit>()
    private val onRemove = mock<(List<Long>) -> Unit>()

    @Test
    fun `test that the skeleton is shown when the state is loading`() {
        setScreen(SharedFilesUiState.Loading)

        composeRule.onNodeWithTag(SHARED_FILES_LOADING_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the empty view is shown when there are no files`() {
        setScreen(SharedFilesPreviewData.data(items = persistentListOf()))

        composeRule.onNodeWithTag(SHARED_FILES_EMPTY_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that a row shows the file name and the sender`() {
        setScreen()

        composeRule.onNodeWithText("Holiday photo.jpg").assertIsDisplayed()
        composeRule.onNodeWithText(
            fromId(
                sharedR.string.chat_shared_files_item_subtitle,
                "Jane Smith",
                "Mar 10, 2026, 14:05",
            )
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            fromId(
                sharedR.string.chat_shared_files_item_subtitle,
                fromId(sharedR.string.chat_last_message_sender_me),
                "Mar 11, 2026, 14:05",
            )
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            fromId(
                sharedR.string.chat_shared_files_item_subtitle,
                fromId(sharedR.string.chat_last_message_sender_unknown),
                "Mar 9, 2026, 14:05",
            )
        ).assertIsDisplayed()
    }

    @Test
    fun `test that onFileClick is called when a row is clicked outside selection mode`() {
        setScreen()

        composeRule.onNodeWithTag(sharedFileRowTag(2L)).performClick()

        verify(onFileClick).invoke(SharedFilesPreviewData.messages[1])
    }

    @Test
    fun `test that a long click enters selection mode`() {
        setScreen()

        longClickRow(2L)

        composeRule.onNodeWithTag(SHARED_FILES_SELECTION_APP_BAR_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("1").assertIsDisplayed()
        verifyNoInteractions(onFileClick)
    }

    @Test
    fun `test that select all selects every loaded message`() {
        setScreen()

        longClickRow(1L)
        composeRule.onNodeWithTag(CommonMenuAction.SelectAll.testTag).performClick()
        composeRule.onNodeWithTag(SharedFilesSelectionAction.Download.testTag).performClick()

        verify(onDownload).invoke(listOf(1L, 2L, 3L))
    }

    @Test
    fun `test that a click in selection mode adds the row to the selection`() {
        setScreen()

        longClickRow(1L)
        composeRule.onNodeWithTag(sharedFileRowTag(3L)).performClick()
        composeRule.onNodeWithTag(SharedFilesSelectionAction.Forward.testTag).performClick()

        verify(onForward).invoke(listOf(1L, 3L))
        verifyNoInteractions(onFileClick)
    }

    @Test
    fun `test that onImport is called with the selection when the import action is picked`() {
        setScreen()

        longClickRow(2L)
        composeRule.onNodeWithTag(SharedFilesSelectionAction.Import.testTag).performClick()

        verify(onImport).invoke(listOf(2L))
    }

    @Test
    fun `test that onSaveOffline is called when one file is selected and saved offline`() {
        setScreen()

        longClickRow(2L)
        composeRule.onNodeWithTag(SharedFilesSelectionAction.SaveOffline.testTag).performClick()

        verify(onSaveOffline).invoke(2L)
    }

    @Test
    fun `test that the save offline action is hidden when several files are selected`() {
        setScreen()

        longClickRow(1L)
        composeRule.onNodeWithTag(sharedFileRowTag(2L)).performClick()

        composeRule.onNodeWithTag(SharedFilesSelectionAction.SaveOffline.testTag)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the remove action is hidden when a selected message was sent by someone else`() {
        setScreen()

        longClickRow(2L)

        composeRule.onNodeWithTag(SharedFilesSelectionAction.Remove.testTag).assertDoesNotExist()
    }

    @Test
    fun `test that the actions are hidden when the chat does not allow them`() {
        setScreen(
            SharedFilesPreviewData.data(
                availableActions = SharedFilesAvailableActions(
                    canDownload = false,
                    canSaveOffline = false,
                    canImport = false,
                    canForward = false,
                    canDelete = false,
                ),
            )
        )

        longClickRow(1L)

        composeRule.onNodeWithTag(SHARED_FILES_SELECTION_TOOLBAR_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that onRemove is called after the removal is confirmed`() {
        setScreen()

        longClickRow(1L)
        composeRule.onNodeWithTag(SharedFilesSelectionAction.Remove.testTag).performClick()
        composeRule.onNodeWithPlural(sharedR.plurals.chat_shared_files_remove_confirmation, 1)
            .assertIsDisplayed()
        composeRule.onNodeWithText(fromId(sharedR.string.general_remove)).performClick()

        verify(onRemove).invoke(listOf(1L))
    }

    @Test
    fun `test that onRemove is not called when the removal is cancelled`() {
        setScreen()

        longClickRow(1L)
        composeRule.onNodeWithTag(SharedFilesSelectionAction.Remove.testTag).performClick()
        composeRule.onNodeWithText(fromId(sharedR.string.general_dialog_cancel_button))
            .performClick()

        verify(onRemove, never()).invoke(listOf(1L))
        composeRule.onNodeWithTag(REMOVE_SHARED_FILES_DIALOG_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that onLoadMore is called when the list end is visible and more can be loaded`() {
        setScreen(SharedFilesPreviewData.data(hasMore = true))

        composeRule.waitForIdle()

        verify(onLoadMore).invoke()
    }

    @Test
    fun `test that onLoadMore is not called when there is nothing more to load`() {
        setScreen(SharedFilesPreviewData.data(hasMore = false))

        composeRule.waitForIdle()

        verifyNoInteractions(onLoadMore)
    }

    @Test
    fun `test that the options sheet opens when the more button of a row is clicked`() {
        setScreen()

        openOptions(1L)

        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_SHEET_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_REMOVE_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the options sheet hides remove for a message sent by someone else`() {
        setScreen()

        openOptions(2L)

        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_IMPORT_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_REMOVE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the options sheet calls onImport for its message`() {
        setScreen()

        openOptions(2L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_IMPORT_TAG).performClick()
        composeRule.waitForIdle()

        verify(onImport).invoke(listOf(2L))
    }

    @Test
    fun `test that the options sheet calls onDownload for its message`() {
        setScreen()

        openOptions(2L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_DOWNLOAD_TAG).performClick()
        composeRule.waitForIdle()

        verify(onDownload).invoke(listOf(2L))
    }

    @Test
    fun `test that the options sheet calls onForward for its message`() {
        setScreen()

        openOptions(2L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_FORWARD_TAG).performClick()
        composeRule.waitForIdle()

        verify(onForward).invoke(listOf(2L))
    }

    @Test
    fun `test that the offline switch calls onSaveOffline when the file is not offline`() {
        setScreen()

        openOptions(2L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_OFFLINE_SWITCH_TAG).performClick()
        composeRule.waitForIdle()

        verify(onSaveOffline).invoke(2L)
    }

    @Test
    fun `test that the offline switch calls onRemoveOffline when the file is offline`() {
        setScreen()

        openOptions(1L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_OFFLINE_SWITCH_TAG).performClick()
        composeRule.waitForIdle()

        verify(onRemoveOffline).invoke(1L)
    }

    @Test
    fun `test that the options sheet asks for confirmation before onRemove is called`() {
        setScreen()

        openOptions(1L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_REMOVE_TAG).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(fromId(sharedR.string.general_remove)).performClick()

        verify(onRemove).invoke(listOf(1L))
    }

    private fun longClickRow(messageId: Long) {
        composeRule.onNodeWithTag(sharedFileRowTag(messageId))
            .performTouchInput { longClick() }
    }

    private fun openOptions(messageId: Long) {
        composeRule.onNode(
            hasTestTag(MORE_ICON_TAG) and hasAnyAncestor(hasTestTag(sharedFileRowTag(messageId)))
        ).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `test that the options sheet shows when the host requests the options of a message`() {
        val onOptionsRequestHandled = mock<() -> Unit>()
        setScreen(
            requestedOptionsMessageId = 2L,
            onOptionsRequestHandled = onOptionsRequestHandled,
        )

        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_SHEET_TAG).assertIsDisplayed()
        verify(onOptionsRequestHandled).invoke()
    }

    private fun setScreen(
        uiState: SharedFilesUiState = SharedFilesPreviewData.data(),
        requestedOptionsMessageId: Long? = null,
        onOptionsRequestHandled: () -> Unit = {},
    ) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                SharedFilesScreen(
                    uiState = uiState,
                    onBackClick = {},
                    onLoadMore = onLoadMore,
                    onFileClick = onFileClick,
                    onDownload = onDownload,
                    onSaveOffline = onSaveOffline,
                    onRemoveOffline = onRemoveOffline,
                    onImport = onImport,
                    onForward = onForward,
                    onRemove = onRemove,
                    requestedOptionsMessageId = requestedOptionsMessageId,
                    onOptionsRequestHandled = onOptionsRequestHandled,
                    zoneId = ZoneOffset.UTC,
                )
            }
        }
    }

    private companion object {
        /**
         * Test tag that `NodeListViewItem` of `:shared:nodes` puts on its more button.
         */
        const val MORE_ICON_TAG = "node_list_view_item:more_icon"
    }
}
