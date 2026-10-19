package mega.privacy.android.feature.chat.components

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatMessageContainerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that the forward button has the forward content description when it shows`() {
        initComposeRuleContent()

        composeRule.onNodeWithContentDescription(
            fromId(sharedR.string.chat_message_forward_content_description),
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun `test that the send error text shows and the forward button hides when hasSendError is true`() {
        initComposeRuleContent(hasSendError = true)

        composeRule.onNodeWithText(sharedR.string.manual_retry_alert).assertExists()
        composeRule.onNodeWithTag(CHAT_MESSAGE_CONTAINER_FORWARD_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the send error text does not show when hasSendError is false`() {
        initComposeRuleContent(hasSendError = false)

        composeRule.onNodeWithTag(CHAT_MESSAGE_CONTAINER_SEND_ERROR_TAG).assertDoesNotExist()
    }

    private fun initComposeRuleContent(hasSendError: Boolean = false) {
        composeRule.setContent {
            ChatMessageContainer(
                isMine = true,
                onForwardClick = {},
                hasSendError = hasSendError,
            ) {
                Text("Message")
            }
        }
    }
}
