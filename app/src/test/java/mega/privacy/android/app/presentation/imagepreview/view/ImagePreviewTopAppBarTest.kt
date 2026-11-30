package mega.privacy.android.app.presentation.imagepreview.view

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class ImagePreviewTopAppBarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var clickedAction: String? = null

    @Test
    fun `test that the file name and the page counter with grouping separators are shown`() {
        setContent(currentPage = 25, pageCount = 10_003)

        composeTestRule.onNodeWithText(FILE_NAME).assertIsDisplayed()
        composeTestRule.onNodeWithText("25 of 10,003").assertIsDisplayed()
    }

    @Test
    fun `test that the page counter is not shown when the preview has one file`() {
        setContent(currentPage = 1, pageCount = 1)

        composeTestRule.onNodeWithText(FILE_NAME).assertIsDisplayed()
        composeTestRule.onNodeWithText("1 of 1").assertDoesNotExist()
    }

    @Test
    fun `test that the filled heart is shown when the file is a favourite`() {
        setContent(isFavourite = true)

        composeTestRule.onNodeWithTag(IMAGE_PREVIEW_TOP_APP_BAR_REMOVE_FAVOURITE).assertIsDisplayed()
        composeTestRule.onNodeWithTag(IMAGE_PREVIEW_TOP_APP_BAR_ADD_FAVOURITE).assertDoesNotExist()
    }

    @Test
    fun `test that the outlined heart is shown when the file is not a favourite`() {
        setContent(isFavourite = false)

        composeTestRule.onNodeWithTag(IMAGE_PREVIEW_TOP_APP_BAR_ADD_FAVOURITE).assertIsDisplayed()
        composeTestRule.onNodeWithTag(IMAGE_PREVIEW_TOP_APP_BAR_REMOVE_FAVOURITE).assertDoesNotExist()
    }

    @Test
    fun `test that the actions are not shown when they are not available`() {
        setContent(showFavourite = false, showInfo = false, showMore = false)

        composeTestRule.onNodeWithTag(IMAGE_PREVIEW_TOP_APP_BAR_ADD_FAVOURITE).assertDoesNotExist()
        composeTestRule.onNodeWithTag(IMAGE_PREVIEW_TOP_APP_BAR_INFO).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CommonMenuAction.More.testTag).assertDoesNotExist()
    }

    @Test
    fun `test that tapping Favourite calls onClickFavourite`() {
        setContent(isFavourite = true)

        composeTestRule.onNodeWithTag(IMAGE_PREVIEW_TOP_APP_BAR_REMOVE_FAVOURITE).performClick()

        assertThat(clickedAction).isEqualTo("favourite")
    }

    @Test
    fun `test that tapping Info calls onClickInfo`() {
        setContent()

        composeTestRule.onNodeWithTag(IMAGE_PREVIEW_TOP_APP_BAR_INFO).performClick()

        assertThat(clickedAction).isEqualTo("info")
    }

    @Test
    fun `test that tapping More calls onClickMore`() {
        setContent()

        composeTestRule.onNodeWithTag(CommonMenuAction.More.testTag).performClick()

        assertThat(clickedAction).isEqualTo("more")
    }

    @Test
    fun `test that formatPageCounter uses the number format of the locale`() {
        val text = formatPageCounter(
            pattern = "%1\$d von %2\$d",
            currentPage = 1_250,
            pageCount = 10_003,
            locale = Locale.GERMANY,
        )

        assertThat(text).isEqualTo("1.250 von 10.003")
    }

    @Test
    fun `test that formatPageCounter keeps the order of the placeholders in the pattern`() {
        val text = formatPageCounter(
            pattern = "%2\$d / %1\$d",
            currentPage = 25,
            pageCount = 10_003,
            locale = Locale.US,
        )

        assertThat(text).isEqualTo("10,003 / 25")
    }

    private fun setContent(
        currentPage: Int = 25,
        pageCount: Int = 10_003,
        isFavourite: Boolean = false,
        showFavourite: Boolean = true,
        showInfo: Boolean = true,
        showMore: Boolean = true,
    ) {
        composeTestRule.setContent {
            AndroidTheme(isDark = false) {
                ImagePreviewTopAppBar(
                    fileName = FILE_NAME,
                    currentPage = currentPage,
                    pageCount = pageCount,
                    isFavourite = isFavourite,
                    showFavourite = showFavourite,
                    showInfo = showInfo,
                    showMore = showMore,
                    onClickBack = { clickedAction = "back" },
                    onClickFavourite = { clickedAction = "favourite" },
                    onClickInfo = { clickedAction = "info" },
                    onClickMore = { clickedAction = "more" },
                )
            }
        }
    }

    private companion object {
        const val FILE_NAME = "IMG_20261130_101530.jpg"
    }
}
