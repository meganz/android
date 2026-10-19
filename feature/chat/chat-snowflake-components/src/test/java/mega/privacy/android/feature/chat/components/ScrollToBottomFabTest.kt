package mega.privacy.android.feature.chat.components

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScrollToBottomFabTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that the button has the scroll to bottom content description`() {
        composeRule.setContent {
            ScrollToBottomFab(unreadCount = 0, onClick = {})
        }

        composeRule.onNodeWithContentDescription(
            fromId(sharedR.string.chat_scroll_to_bottom_content_description),
            useUnmergedTree = true,
        ).assertExists()
    }
}
