package mega.privacy.android.feature.chat.components.reaction

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddReactionsSheetItemTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that the more reactions button has the add more reactions content description`() {
        composeRule.setContent {
            AddReactionsSheetItem(onReactionClicked = {}, onMoreReactionsClicked = {})
        }

        composeRule.onNodeWithContentDescription(
            fromId(sharedR.string.chat_add_more_reactions_content_description),
            useUnmergedTree = true,
        ).assertExists()
    }
}
