package mega.privacy.android.app.presentation.versions.view

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import mega.android.core.ui.components.menu.TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.versions.model.VersionOptionsVisibility
import mega.privacy.android.app.presentation.versions.model.VersionsDialogState
import mega.privacy.android.app.presentation.versions.model.VersionsFileUiState
import mega.privacy.android.app.presentation.versions.model.VersionsMessage
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveMenuAction
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.fromPluralId
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.shares.AccessPermission
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class VersionsFileScreenContentTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val calls = mutableListOf<String>()

    private val defaultState = previewVersionsFileUiState(VersionsFileScreenPreviewState.Default)
    private val selectionState = previewVersionsFileUiState(VersionsFileScreenPreviewState.Selection)

    private fun setContent(uiState: VersionsFileUiState = defaultState) {
        composeTestRule.setContent {
            VersionsFileScreenContent(
                uiState = uiState,
                onBackPressed = { calls += "back" },
                onItemClicked = { calls += "click:${it.longValue}" },
                onItemLongClicked = { calls += "longClick:${it.longValue}" },
                onMoreClicked = { calls += "more:${it.longValue}" },
                onSelectClicked = { calls += "select" },
                onDeleteHistoryClicked = { calls += "deleteHistory" },
                onSelectAllClicked = { calls += "selectAll" },
                onClearSelectionClicked = { calls += "clearSelection" },
                onSelectionDownloadClicked = { calls += "selectionDownload" },
                onSelectionRevertClicked = { calls += "selectionRevert" },
                onSelectionDeleteClicked = { calls += "selectionDelete" },
                onSheetDownloadClicked = { calls += "sheetDownload" },
                onSheetRevertClicked = { calls += "sheetRevert" },
                onSheetDeleteClicked = { calls += "sheetDelete" },
                onOptionsSheetDismissed = { calls += "sheetDismissed" },
                onDeleteVersionsConfirmed = { calls += "deleteVersionsConfirmed" },
                onRevertPermissionConfirmed = { calls += "revertPermissionConfirmed" },
                onDeleteHistoryConfirmed = { calls += "deleteHistoryConfirmed" },
                onDialogDismissed = { calls += "dialogDismissed" },
                onMessageEventConsumed = { calls += "messageConsumed" },
            )
        }
    }

    private fun rows() = composeTestRule.onAllNodesWithTag(VERSION_LIST_ITEM_ROW_TAG)

    @Test
    fun `test that the list shows the current and the previous versions headers`() {
        setContent()

        val titles = composeTestRule.onAllNodesWithTag(
            VERSION_SECTION_HEADER_TITLE_TAG,
            useUnmergedTree = true,
        )
        titles.assertCountEquals(2)
        titles[0].assertTextEquals(fromId(R.string.header_current_section_item))
        titles[1].assertTextEquals(fromPluralId(R.plurals.header_previous_section_item, 2))
    }

    @Test
    fun `test that only the previous versions header shows the total size of all versions`() {
        setContent()

        val sizes = composeTestRule.onAllNodesWithTag(
            VERSION_SECTION_HEADER_SIZE_TAG,
            useUnmergedTree = true,
        )
        sizes.assertCountEquals(1)
        sizes[0].assertTextContains("4.5", substring = true)
    }

    @Test
    fun `test that the list shows one row per version`() {
        setContent()

        rows().assertCountEquals(3)
    }

    @Test
    fun `test that a click on a row calls onItemClicked with the id of the version`() {
        setContent()

        rows()[1].performClick()

        assertThat(calls).containsExactly("click:2")
    }

    @Test
    fun `test that a long click on a previous version calls onItemLongClicked`() {
        setContent()

        rows()[2].performTouchInput { longClick() }

        assertThat(calls).containsExactly("longClick:3")
    }

    @Test
    fun `test that a long click on the current version does not call onItemLongClicked or onItemClicked`() {
        setContent()

        rows()[0].performTouchInput { longClick() }

        assertThat(calls).isEmpty()
    }

    @Test
    fun `test that a long click does not call onItemLongClicked or onItemClicked when the access is not full`() {
        setContent(defaultState.copy(accessPermission = AccessPermission.READWRITE))

        rows()[1].performTouchInput { longClick() }

        assertThat(calls).isEmpty()
    }

    @Test
    fun `test that the more button calls onMoreClicked with the id of the version`() {
        setContent()

        composeTestRule.onAllNodesWithTag(VERSION_LIST_ITEM_MORE_TAG)[2].performClick()

        assertThat(calls).containsExactly("more:3")
    }

    @Test
    fun `test that the default top bar is shown when not in selection mode`() {
        setContent()

        composeTestRule.onNodeWithText(fromId(sharedR.string.title_section_versions))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(VERSIONS_TOP_BAR_DELETE_HISTORY_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the delete history action calls onDeleteHistoryClicked`() {
        setContent()

        composeTestRule.onNodeWithTag(VERSIONS_TOP_BAR_DELETE_HISTORY_TAG, useUnmergedTree = true)
            .performClick()

        assertThat(calls).containsExactly("deleteHistory")
    }

    @Test
    fun `test that the selection top bar is shown in selection mode`() {
        setContent(selectionState)

        composeTestRule.onNodeWithText("1 ${fromPluralId(R.plurals.general_num_files, 1)}")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(sharedR.string.title_section_versions))
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(VERSIONS_TOP_BAR_DELETE_HISTORY_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the selected version shows the selected indicator in selection mode`() {
        setContent(selectionState)

        composeTestRule.onAllNodesWithTag(VERSION_LIST_ITEM_SELECTED_TAG, useUnmergedTree = true)
            .assertCountEquals(1)
    }

    @Test
    fun `test that back calls onClearSelectionClicked in selection mode`() {
        setContent(selectionState)

        pressBack()

        assertThat(calls).containsExactly("clearSelection")
    }

    @Test
    fun `test that the delete versions dialog is shown when the dialog state is DeleteVersions`() {
        setContent(
            defaultState.copy(dialog = VersionsDialogState.DeleteVersions(listOf(NodeId(2L))))
        )

        composeTestRule.onNodeWithTag(DELETE_VERSIONS_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(R.string.context_delete)).performClick()

        assertThat(calls).containsExactly("deleteVersionsConfirmed")
    }

    @Test
    fun `test that the revert permission dialog is shown when the dialog state is RevertPermission`() {
        setContent(defaultState.copy(dialog = VersionsDialogState.RevertPermission(NodeId(2L))))

        composeTestRule.onNodeWithTag(REVERT_VERSION_PERMISSION_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(R.string.create_new_file_action)).performClick()

        assertThat(calls).containsExactly("revertPermissionConfirmed")
    }

    @Test
    fun `test that the delete history dialog is shown when the dialog state is DeleteHistory`() {
        setContent(defaultState.copy(dialog = VersionsDialogState.DeleteHistory))

        composeTestRule.onNodeWithTag(DELETE_VERSION_HISTORY_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(sharedR.string.general_dialog_cancel_button))
            .performClick()

        assertThat(calls).containsExactly("dialogDismissed")
    }

    @Test
    fun `test that no dialog is shown when the dialog state is None`() {
        setContent()

        composeTestRule.onNodeWithTag(DELETE_VERSIONS_DIALOG_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(REVERT_VERSION_PERMISSION_DIALOG_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(DELETE_VERSION_HISTORY_DIALOG_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the options sheet is shown when optionsSheet is not null`() {
        setContent(
            defaultState.copy(
                optionsSheet = defaultState.versions[1],
                optionsVisibility = VersionOptionsVisibility(
                    showDownload = true,
                    showRevert = true,
                    showDelete = true,
                ),
            )
        )

        composeTestRule.onNodeWithTag(VERSION_OPTIONS_HEADER_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(VERSION_OPTIONS_DELETE_TAG).performClick()

        assertThat(calls).containsExactly("sheetDelete")
    }

    @Test
    fun `test that the options sheet is not shown when optionsSheet is null`() {
        setContent()

        composeTestRule.onNodeWithTag(VERSION_OPTIONS_HEADER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the loading indicator is shown and the list is not shown while loading`() {
        setContent(previewVersionsFileUiState(VersionsFileScreenPreviewState.Loading))

        composeTestRule.onNodeWithTag(VERSIONS_FILE_LOADING_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(VERSIONS_FILE_LIST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that no row and no top bar action is shown when the file is missing`() {
        setContent(previewVersionsFileUiState(VersionsFileScreenPreviewState.Empty))

        composeTestRule.onNodeWithTag(VERSIONS_FILE_LOADING_TAG).assertDoesNotExist()
        rows().assertCountEquals(0)
        composeTestRule.onNodeWithTag(VERSIONS_TOP_BAR_DELETE_HISTORY_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the deleted count is shown when all deletions succeed`() {
        setContent(
            defaultState.copy(messageEvent = triggered(VersionsMessage.DeleteResult(2, 0)))
        )

        composeTestRule.onNodeWithText(fromPluralId(R.plurals.versions_deleted_succesfully, 2))
            .assertIsDisplayed()
    }

    @Test
    fun `test that both counts are shown on two lines when some deletions fail`() {
        setContent(
            defaultState.copy(messageEvent = triggered(VersionsMessage.DeleteResult(1, 2)))
        )

        val expected = fromPluralId(R.plurals.versions_deleted_succesfully, 1) + "\n" +
                fromPluralId(R.plurals.versions_not_deleted, 2)
        composeTestRule.onNodeWithText(expected).assertIsDisplayed()
    }

    @Test
    fun `test that the failed count is shown when all deletions fail`() {
        setContent(
            defaultState.copy(messageEvent = triggered(VersionsMessage.DeleteResult(0, 3)))
        )

        composeTestRule.onNodeWithText(fromPluralId(R.plurals.versions_not_deleted, 3))
            .assertIsDisplayed()
    }

    @Test
    fun `test that a text message shows its string`() {
        setContent(
            defaultState.copy(
                messageEvent = triggered(VersionsMessage.Text(R.string.version_restored))
            )
        )

        composeTestRule.onNodeWithText(fromId(R.string.version_restored)).assertIsDisplayed()
    }

    @Test
    fun `test that the back arrow calls onBackPressed outside selection mode`() {
        setContent()

        composeTestRule.onNodeWithContentDescription("Navigation Icon").performClick()

        assertThat(calls).containsExactly("back")
    }

    @Test
    fun `test that the back arrow calls onClearSelectionClicked in selection mode`() {
        setContent(selectionState)

        composeTestRule.onNodeWithContentDescription("Navigation Icon").performClick()

        assertThat(calls).containsExactly("clearSelection")
    }

    @Test
    fun `test that Select of the overflow menu calls onSelectClicked`() {
        setContent()

        composeTestRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE, useUnmergedTree = true)
            .performClick()
        composeTestRule.onNodeWithTag(VERSIONS_TOP_BAR_SELECT_TAG, useUnmergedTree = true)
            .performClick()

        assertThat(calls).containsExactly("select")
    }

    @Test
    fun `test that Download of the selection top bar calls onSelectionDownloadClicked`() {
        setContent(selectionState)

        composeTestRule.onNodeWithTag(DownloadMenuAction().testTag, useUnmergedTree = true)
            .performClick()

        assertThat(calls).containsExactly("selectionDownload")
    }

    @Test
    fun `test that Revert of the selection top bar calls onSelectionRevertClicked`() {
        setContent(selectionState)

        composeTestRule.onNodeWithTag(RevertVersionMenuAction.testTag, useUnmergedTree = true)
            .performClick()

        assertThat(calls).containsExactly("selectionRevert")
    }

    @Test
    fun `test that Remove of the selection top bar calls onSelectionDeleteClicked`() {
        setContent(selectionState)

        composeTestRule.onNodeWithTag(RemoveMenuAction().testTag, useUnmergedTree = true)
            .performClick()

        assertThat(calls).containsExactly("selectionDelete")
    }

    @Test
    fun `test that Select all of the selection top bar calls onSelectAllClicked`() {
        setContent(selectionState)

        composeTestRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE, useUnmergedTree = true)
            .performClick()
        composeTestRule.onNodeWithTag(
            VERSIONS_SELECTION_TOP_BAR_SELECT_ALL_TAG,
            useUnmergedTree = true,
        ).performClick()

        assertThat(calls).containsExactly("selectAll")
    }

    @Test
    fun `test that Clear selection of the selection top bar calls onClearSelectionClicked`() {
        setContent(selectionState)

        composeTestRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE, useUnmergedTree = true)
            .performClick()
        composeTestRule.onNodeWithTag(
            VERSIONS_SELECTION_TOP_BAR_CLEAR_SELECTION_TAG,
            useUnmergedTree = true,
        ).performClick()

        assertThat(calls).containsExactly("clearSelection")
    }

    @Test
    fun `test that Download of the options sheet calls onSheetDownloadClicked`() {
        setContent(sheetState())

        composeTestRule.onNodeWithTag(DownloadMenuAction().testTag, useUnmergedTree = true)
            .performClick()

        assertThat(calls).containsExactly("sheetDownload")
    }

    @Test
    fun `test that Revert of the options sheet calls onSheetRevertClicked`() {
        setContent(sheetState())

        composeTestRule.onNodeWithTag(RevertVersionMenuAction.testTag, useUnmergedTree = true)
            .performClick()

        assertThat(calls).containsExactly("sheetRevert")
    }

    @Test
    fun `test that Delete of the delete history dialog calls onDeleteHistoryConfirmed`() {
        setContent(defaultState.copy(dialog = VersionsDialogState.DeleteHistory))

        composeTestRule.onNodeWithText(fromId(R.string.context_delete)).performClick()

        assertThat(calls).containsExactly("deleteHistoryConfirmed")
    }

    @Test
    fun `test that Cancel of the delete versions dialog calls onDialogDismissed`() {
        setContent(
            defaultState.copy(dialog = VersionsDialogState.DeleteVersions(listOf(NodeId(2L))))
        )

        composeTestRule.onNodeWithText(fromId(sharedR.string.general_dialog_cancel_button))
            .performClick()

        assertThat(calls).containsExactly("dialogDismissed")
    }

    @Test
    fun `test that Cancel of the revert permission dialog calls onDialogDismissed`() {
        setContent(defaultState.copy(dialog = VersionsDialogState.RevertPermission(NodeId(2L))))

        composeTestRule.onNodeWithText(fromId(sharedR.string.general_dialog_cancel_button))
            .performClick()

        assertThat(calls).containsExactly("dialogDismissed")
    }

    private fun sheetState() = defaultState.copy(
        optionsSheet = defaultState.versions[1],
        optionsVisibility = VersionOptionsVisibility(
            showDownload = true,
            showRevert = true,
            showDelete = true,
        ),
    )
}
