package mega.privacy.android.feature.chat.components.message.giphy

import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GiphyMessagePlaceHolderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that spinner is shown when the GIF loads`() {
        initComposeRuleContent(isLoading = true)

        composeRule.onNodeWithTag(GIPHY_MESSAGE_PLACEHOLDER_LOADING_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithTag(GIPHY_MESSAGE_PLACEHOLDER_GIF_ICON_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that GIF icon is shown when the GIF is not loading`() {
        initComposeRuleContent(isLoading = false)

        composeRule.onNodeWithTag(GIPHY_MESSAGE_PLACEHOLDER_GIF_ICON_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithTag(GIPHY_MESSAGE_PLACEHOLDER_LOADING_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that placeholder has the given size when it shows`() {
        initComposeRuleContent(isLoading = false)

        composeRule.onNodeWithTag(GIPHY_MESSAGE_PLACEHOLDER_TAG)
            .assertWidthIsEqualTo(200.dp)
            .assertHeightIsEqualTo(120.dp)
    }

    private fun initComposeRuleContent(isLoading: Boolean) {
        composeRule.setContent {
            GiphyMessagePlaceHolder(width = 200.dp, height = 120.dp, isLoading = isLoading)
        }
    }
}
