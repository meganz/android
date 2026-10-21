package mega.privacy.android.shared.original.core.ui.controls.chat

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatEditMessageViewTest {
    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that edit message content view show correctly`() {
        val content = "Hello world"
        composeRule.setContent {
            ChatEditMessageView(
                content = content,
                onCloseEditing = {},
            )
        }
        composeRule.onNodeWithText(content).assertExists()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.edit_chat_message))
            .assertExists()
    }

    @Test
    fun `test that edit message content shows one line when the content is long`() {
        val shortContent = "Hello world"
        val longContent = (1..30).joinToString("\n") { "Line $it of a long message" }
        composeRule.setContent {
            Column {
                ChatEditMessageView(content = shortContent)
                ChatEditMessageView(content = longContent)
            }
        }

        val shortHeight = composeRule.onNodeWithText(shortContent).getUnclippedBoundsInRoot().height
        val longHeight = composeRule.onNodeWithText(longContent).getUnclippedBoundsInRoot().height
        assertThat(longHeight).isEqualTo(shortHeight)
    }
}
