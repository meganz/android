package mega.privacy.android.feature.chat.components.composer

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatTextFieldTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that onEmojiClick is called when the user taps the emoji button`() {
        var isClicked = false
        initComposeRuleContent(onEmojiClick = { isClicked = true })

        composeRule.onNodeWithTag(CHAT_TEXT_FIELD_EMOJI_TAG).performClick()

        assertThat(isClicked).isTrue()
    }

    @Test
    fun `test that the emoji button has the emoji content description`() {
        initComposeRuleContent()

        composeRule.onNodeWithTag(CHAT_TEXT_FIELD_EMOJI_TAG)
            .assertContentDescriptionEquals(
                fromId(sharedR.string.chat_composer_emoji_content_description)
            )
    }

    @Test
    fun `test that the text field opts out of autofill`() {
        initComposeRuleContent()

        composeRule.onNodeWithTag(CHAT_TEXT_FIELD_TAG).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ContentDataType,
                ContentDataType.None,
            )
        )
    }

    @Test
    fun `test that the placeholder shows when the text is empty`() {
        initComposeRuleContent(text = "")

        composeRule.onNodeWithText(PLACEHOLDER).assertExists()
    }

    @Test
    fun `test that the text shows and the placeholder hides when the text is not empty`() {
        initComposeRuleContent(text = "Hello world")

        composeRule.onNodeWithText("Hello world").assertExists()
        composeRule.onNodeWithText(PLACEHOLDER).assertDoesNotExist()
    }

    private fun initComposeRuleContent(
        text: String = "Hello world",
        onEmojiClick: () -> Unit = {},
    ) {
        composeRule.setContent {
            ChatTextField(
                state = rememberTextFieldState(text),
                isExpanded = false,
                isEmojiPickerShown = false,
                onEmojiClick = onEmojiClick,
                placeholder = PLACEHOLDER,
            )
        }
    }

    companion object {
        private const val PLACEHOLDER = "Message"
    }
}
