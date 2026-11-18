package mega.privacy.android.app.presentation.versions.view

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.components.menu.TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveMenuAction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VersionsSelectionTopBarTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val downloadTag = DownloadMenuAction().testTag
    private val revertTag = RevertVersionMenuAction.testTag
    private val deleteTag = RemoveMenuAction().testTag

    private var downloadClicks = 0
    private var revertClicks = 0
    private var deleteClicks = 0
    private var selectAllClicks = 0
    private var clearSelectionClicks = 0

    private fun setContent(
        selectedCount: Int = 1,
        showDownload: Boolean = true,
        showRevert: Boolean = true,
        showDelete: Boolean = true,
        showSelectAll: Boolean = true,
        showClearSelection: Boolean = true,
    ) {
        composeTestRule.setContent {
            VersionsSelectionTopBar(
                selectedCount = selectedCount,
                showDownload = showDownload,
                showRevert = showRevert,
                showDelete = showDelete,
                showSelectAll = showSelectAll,
                showClearSelection = showClearSelection,
                onExitSelectionClicked = {},
                onDownloadClicked = { downloadClicks++ },
                onRevertClicked = { revertClicks++ },
                onDeleteClicked = { deleteClicks++ },
                onSelectAllClicked = { selectAllClicks++ },
                onClearSelectionClicked = { clearSelectionClicks++ },
            )
        }
    }

    private fun counts() =
        listOf(downloadClicks, revertClicks, deleteClicks, selectAllClicks, clearSelectionClicks)

    @Test
    fun `test that the title shows the number of selected files`() {
        setContent(selectedCount = 2)

        composeTestRule.onNodeWithText("2 Files").assertIsDisplayed()
    }

    @Test
    fun `test that the download action calls only onDownloadClicked`() {
        setContent()

        composeTestRule.onNodeWithTag(downloadTag, useUnmergedTree = true).performClick()

        assertThat(counts()).containsExactly(1, 0, 0, 0, 0).inOrder()
    }

    @Test
    fun `test that the revert action calls only onRevertClicked`() {
        setContent()

        composeTestRule.onNodeWithTag(revertTag, useUnmergedTree = true).performClick()

        assertThat(counts()).containsExactly(0, 1, 0, 0, 0).inOrder()
    }

    @Test
    fun `test that the remove action calls only onDeleteClicked`() {
        setContent()

        composeTestRule.onNodeWithTag(deleteTag, useUnmergedTree = true).performClick()

        assertThat(counts()).containsExactly(0, 0, 1, 0, 0).inOrder()
    }

    @Test
    fun `test that the select all action in the overflow menu calls only onSelectAllClicked`() {
        setContent()

        composeTestRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE, useUnmergedTree = true)
            .performClick()
        composeTestRule.onNodeWithTag(VERSIONS_SELECTION_TOP_BAR_SELECT_ALL_TAG, useUnmergedTree = true)
            .performClick()

        assertThat(counts()).containsExactly(0, 0, 0, 1, 0).inOrder()
    }

    @Test
    fun `test that the clear selection action in the overflow menu calls only onClearSelectionClicked`() {
        setContent()

        composeTestRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE, useUnmergedTree = true)
            .performClick()
        composeTestRule.onNodeWithTag(
            VERSIONS_SELECTION_TOP_BAR_CLEAR_SELECTION_TAG,
            useUnmergedTree = true,
        ).performClick()

        assertThat(counts()).containsExactly(0, 0, 0, 0, 1).inOrder()
    }

    @Test
    fun `test that only the visible actions are shown`() {
        setContent(
            showDownload = false,
            showRevert = true,
            showDelete = false,
            showSelectAll = false,
            showClearSelection = false,
        )

        composeTestRule.onNodeWithTag(downloadTag, useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(revertTag, useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag(deleteTag, useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE, useUnmergedTree = true)
            .assertDoesNotExist()
    }
}
