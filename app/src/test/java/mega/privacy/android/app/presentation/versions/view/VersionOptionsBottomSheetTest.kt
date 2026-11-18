package mega.privacy.android.app.presentation.versions.view

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.versions.model.VersionOptionsVisibility
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.ui.test.fromId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VersionOptionsBottomSheetTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val downloadTag = DownloadMenuAction().testTag
    private val revertTag = RevertVersionMenuAction.testTag

    private var downloadClicks = 0
    private var revertClicks = 0
    private var deleteClicks = 0
    private var dismissRequests = 0

    private val allOptions =
        VersionOptionsVisibility(showDownload = true, showRevert = true, showDelete = true)

    private fun setContent(visibility: VersionOptionsVisibility = allOptions) {
        composeTestRule.setContent {
            VersionOptionsSheetContent(
                item = previewVersionItem(isCurrentVersion = false),
                visibility = visibility,
                onDownloadClicked = { downloadClicks++ },
                onRevertClicked = { revertClicks++ },
                onDeleteClicked = { deleteClicks++ },
            )
        }
    }

    @Test
    fun `test that the header shows the name and the subtitle of the version`() {
        setContent()

        composeTestRule.onNodeWithTag(VERSION_OPTIONS_HEADER_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText("Quarterly report.pdf").assertIsDisplayed()
        composeTestRule.onNodeWithText("1.5", substring = true).assertIsDisplayed()
    }

    @Test
    fun `test that all options are shown when all options are visible`() {
        setContent()

        composeTestRule.onNodeWithTag(downloadTag, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(revertTag, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(VERSION_OPTIONS_DELETE_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(R.string.general_revert)).assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(R.string.delete_button)).assertIsDisplayed()
    }

    @Test
    fun `test that only download is shown when revert and delete are hidden`() {
        setContent(
            VersionOptionsVisibility(showDownload = true, showRevert = false, showDelete = false)
        )

        composeTestRule.onNodeWithTag(downloadTag, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(revertTag, useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VERSION_OPTIONS_DELETE_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that revert is hidden and delete is shown when only revert is hidden`() {
        setContent(
            VersionOptionsVisibility(showDownload = true, showRevert = false, showDelete = true)
        )

        composeTestRule.onNodeWithTag(revertTag, useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VERSION_OPTIONS_DELETE_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that download calls onDownloadClicked only`() {
        setContent()

        composeTestRule.onNodeWithTag(downloadTag, useUnmergedTree = true).performClick()

        assertThat(listOf(downloadClicks, revertClicks, deleteClicks)).containsExactly(1, 0, 0)
            .inOrder()
    }

    @Test
    fun `test that revert calls onRevertClicked only`() {
        setContent()

        composeTestRule.onNodeWithTag(revertTag, useUnmergedTree = true).performClick()

        assertThat(listOf(downloadClicks, revertClicks, deleteClicks)).containsExactly(0, 1, 0)
            .inOrder()
    }

    @Test
    fun `test that delete calls onDeleteClicked only`() {
        setContent()

        composeTestRule.onNodeWithTag(VERSION_OPTIONS_DELETE_TAG, useUnmergedTree = true)
            .performClick()

        assertThat(listOf(downloadClicks, revertClicks, deleteClicks)).containsExactly(0, 0, 1)
            .inOrder()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `test that VersionOptionsBottomSheet shows the content and does not dismiss itself when an option is clicked`() {
        composeTestRule.setContent {
            VersionOptionsBottomSheet(
                item = previewVersionItem(isCurrentVersion = false),
                visibility = allOptions,
                onDownloadClicked = { downloadClicks++ },
                onRevertClicked = { revertClicks++ },
                onDeleteClicked = { deleteClicks++ },
                onDismissRequest = { dismissRequests++ },
            )
        }

        composeTestRule.onNodeWithTag(VERSION_OPTIONS_HEADER_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(revertTag, useUnmergedTree = true).performClick()

        assertThat(revertClicks).isEqualTo(1)
        assertThat(dismissRequests).isEqualTo(0)
    }
}
