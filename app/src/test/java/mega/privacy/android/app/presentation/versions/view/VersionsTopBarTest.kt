package mega.privacy.android.app.presentation.versions.view

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.components.menu.TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VersionsTopBarTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private var deleteHistoryClicks = 0
    private var selectClicks = 0

    private fun setContent(showDeleteHistory: Boolean, showSelect: Boolean) {
        composeTestRule.setContent {
            VersionsTopBar(
                showDeleteHistory = showDeleteHistory,
                showSelect = showSelect,
                onBackPressed = {},
                onDeleteHistoryClicked = { deleteHistoryClicks++ },
                onSelectClicked = { selectClicks++ },
            )
        }
    }

    @Test
    fun `test that the delete history action calls onDeleteHistoryClicked when it is shown`() {
        setContent(showDeleteHistory = true, showSelect = false)

        composeTestRule.onNodeWithTag(VERSIONS_TOP_BAR_DELETE_HISTORY_TAG, useUnmergedTree = true)
            .performClick()

        assertThat(deleteHistoryClicks).isEqualTo(1)
    }

    @Test
    fun `test that the select action in the overflow menu calls onSelectClicked when it is shown`() {
        setContent(showDeleteHistory = false, showSelect = true)

        composeTestRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE, useUnmergedTree = true)
            .performClick()
        composeTestRule.onNodeWithTag(VERSIONS_TOP_BAR_SELECT_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()

        assertThat(selectClicks).isEqualTo(1)
    }

    @Test
    fun `test that no action is shown when both actions are hidden`() {
        setContent(showDeleteHistory = false, showSelect = false)

        composeTestRule.onNodeWithTag(VERSIONS_TOP_BAR_DELETE_HISTORY_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE, useUnmergedTree = true)
            .assertDoesNotExist()
    }
}
