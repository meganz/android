package mega.privacy.android.app.presentation.versions.view

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.presentation.versions.model.VersionItemUiModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VersionListItemTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private var clicks = 0
    private var longClicks = 0
    private var moreClicks = 0

    private fun setContent(
        item: VersionItemUiModel = previewVersionItem(isCurrentVersion = false),
        isSelected: Boolean = false,
        isInSelectionMode: Boolean = false,
        withLongClick: Boolean = true,
    ) {
        composeTestRule.setContent {
            VersionListItem(
                item = item,
                isSelected = isSelected,
                isInSelectionMode = isInSelectionMode,
                onItemClicked = { clicks++ },
                onLongClicked = if (withLongClick) ({ longClicks++ }) else null,
                onMoreClicked = { moreClicks++ },
            )
        }
    }

    @Test
    fun `test that the row shows the name of the version`() {
        setContent()

        composeTestRule.onNodeWithText("Quarterly report.pdf", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row calls onItemClicked`() {
        setContent()

        composeTestRule.onNodeWithTag(VERSION_LIST_ITEM_ROW_TAG).performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `test that a long click on the row calls onLongClicked`() {
        setContent()

        composeTestRule.onNodeWithTag(VERSION_LIST_ITEM_ROW_TAG).performTouchInput { longClick() }

        assertThat(longClicks).isEqualTo(1)
    }

    @Test
    fun `test that a click on the more button calls onMoreClicked`() {
        setContent()

        composeTestRule.onNodeWithTag(VERSION_LIST_ITEM_MORE_TAG, useUnmergedTree = true)
            .performClick()

        assertThat(moreClicks).isEqualTo(1)
        assertThat(clicks).isEqualTo(0)
    }

    @Test
    fun `test that the current version cannot be clicked when the list is in selection mode`() {
        setContent(
            item = previewVersionItem(isCurrentVersion = true),
            isInSelectionMode = true,
        )

        composeTestRule.onNodeWithTag(VERSION_LIST_ITEM_ROW_TAG).assertHasNoClickAction()
    }

    @Test
    fun `test that the current version can be clicked when the list is not in selection mode`() {
        setContent(item = previewVersionItem(isCurrentVersion = true))

        composeTestRule.onNodeWithTag(VERSION_LIST_ITEM_ROW_TAG).assertHasClickAction()
    }

    @Test
    fun `test that a previous version can be clicked when the list is in selection mode`() {
        setContent(isInSelectionMode = true)

        composeTestRule.onNodeWithTag(VERSION_LIST_ITEM_ROW_TAG).assertHasClickAction()
    }

    @Test
    fun `test that the check mark replaces the thumbnail when the version is selected`() {
        setContent(isSelected = true, isInSelectionMode = true)

        composeTestRule.onNodeWithTag(VERSION_LIST_ITEM_SELECTED_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(VERSION_LIST_ITEM_THUMBNAIL_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the thumbnail is shown when the version is not selected in selection mode`() {
        setContent(isSelected = false, isInSelectionMode = true)

        composeTestRule.onNodeWithTag(VERSION_LIST_ITEM_THUMBNAIL_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(VERSION_LIST_ITEM_SELECTED_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the more button is shown when the list is in selection mode`() {
        setContent(isSelected = true, isInSelectionMode = true)

        composeTestRule.onNodeWithTag(VERSION_LIST_ITEM_MORE_TAG, useUnmergedTree = true)
            .performClick()

        assertThat(moreClicks).isEqualTo(1)
    }
}
