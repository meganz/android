package mega.privacy.android.shared.original.core.ui.controls.textfields

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GenericDescriptionWithCharacterLimitTextFieldTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun setContent(
        state: TextFieldState,
        errorMessage: String? = null,
        onClearText: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            GenericDescriptionWithCharacterLimitTextField(
                state = state,
                maxCharacterLimit = CHARACTER_LIMIT,
                errorMessage = errorMessage,
                modifier = Modifier.padding(top = 10.dp),
                initiallyFocused = true,
                showClearIcon = true,
                onClearText = onClearText,
            )
        }
    }

    @Test
    fun `test that ui components are shown when text field characters are within the range`() {
        val message = "This is a description with a character limit"
        setContent(TextFieldState(message))

        composeTestRule.onNodeWithTag(TEXT_FIELD_LIMIT_TEXT_COUNTER_TEST_TAG)
            .assertIsDisplayed()
            .assert(hasText("${message.length}/$CHARACTER_LIMIT"))
        composeTestRule.onNodeWithTag(TEXT_FIELD_WITH_CHARACTER_LIMIT_VIEW_TEXT_FIELD)
            .assertIsDisplayed()
            .assert(hasText(message))
        composeTestRule.onNodeWithTag(TEXT_FIELD_LIMIT_ERROR_ROW_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that ui components are shown correctly when error message is provided`() {
        val errorMessage = "This field cannot be empty"
        setContent(TextFieldState(), errorMessage = errorMessage)

        composeTestRule.onNodeWithTag(TEXT_FIELD_LIMIT_TEXT_COUNTER_TEST_TAG)
            .assertIsDisplayed()
            .assert(hasText("0/$CHARACTER_LIMIT"))
        composeTestRule.onNodeWithTag(TEXT_FIELD_LIMIT_ERROR_ROW_TEST_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TEXT_FIELD_LIMIT_ICON_ERROR_TEST_TAG)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(errorMessage).assertIsDisplayed()
    }

    @Test
    fun `test that the counter shows a length over the limit when the user types past the limit`() {
        val state = TextFieldState("a".repeat(CHARACTER_LIMIT))
        setContent(state)

        composeTestRule.onNodeWithTag(TEXT_FIELD_WITH_CHARACTER_LIMIT_VIEW_TEXT_FIELD)
            .performTextInput("b")

        assertThat(state.text.length).isEqualTo(CHARACTER_LIMIT + 1)
        composeTestRule.onNodeWithTag(TEXT_FIELD_LIMIT_TEXT_COUNTER_TEST_TAG)
            .assert(hasText("${CHARACTER_LIMIT + 1}/$CHARACTER_LIMIT"))
    }

    @Test
    fun `test that the clear icon clears the text and calls onClearText`() {
        val state = TextFieldState("Some text")
        var clearCount = 0
        setContent(state, onClearText = { clearCount++ })

        composeTestRule.onNodeWithContentDescription("Clear text").performClick()

        assertThat(state.text.toString()).isEmpty()
        assertThat(clearCount).isEqualTo(1)
    }
}

private const val CHARACTER_LIMIT = 120
