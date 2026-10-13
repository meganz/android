package mega.privacy.android.feature.chat.components.composer

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatEditMessageViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that the title and the content show when the view is shown`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(TITLE).assertExists()
        composeRule.onNodeWithText(CONTENT).assertExists()
    }

    @Test
    fun `test that onCloseEditing is called when the user taps the close button`() {
        var isClosed = false
        initComposeRuleContent(onCloseEditing = { isClosed = true })

        composeRule.onNodeWithTag(CHAT_EDIT_MESSAGE_CLOSE_TAG).performClick()

        assertThat(isClosed).isTrue()
    }

    private fun initComposeRuleContent(onCloseEditing: () -> Unit = {}) {
        composeRule.setContent {
            ChatEditMessageView(
                title = TITLE,
                content = CONTENT,
                onCloseEditing = onCloseEditing,
            )
        }
    }

    companion object {
        private const val TITLE = "Edit message"
        private const val CONTENT = "Hello world"
    }
}
