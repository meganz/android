package mega.privacy.android.shared.original.core.ui.controls.chat.messages

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChatBubbleTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that ChatBubble shows the content when the text is wider than the maximum constraints width`() {
        composeRule.setContent {
            ChatBubble(
                isMe = true,
                subContent = { Text("Sub content") },
            ) {
                Text(text = "a".repeat(LONG_TEXT_LENGTH), modifier = Modifier.testTag(CONTENT_TAG))
            }
        }

        composeRule.onNodeWithTag(CONTENT_TAG).assertExists()
    }

    @Test
    fun `test that ChatBubble sub content has the width of the content when the content is wider`() {
        composeRule.setContent {
            ChatBubble(
                isMe = true,
                subContent = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .testTag(SUB_CONTENT_TAG)
                    )
                },
            ) {
                Box(modifier = Modifier.size(100.dp))
            }
        }

        // The sub content panel has a padding of 1 dp on each side.
        composeRule.onNodeWithTag(SUB_CONTENT_TAG).assertWidthIsEqualTo(98.dp)
    }
}

private const val LONG_TEXT_LENGTH = 100_000
private const val CONTENT_TAG = "chat_bubble_test:content"
private const val SUB_CONTENT_TAG = "chat_bubble_test:sub_content"
