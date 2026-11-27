package mega.privacy.android.legacy.core.ui.controls.chips

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TextFieldChipTest {
    @get:Rule
    var composeTestRule = createComposeRule()

    @Test
    fun `test that text field chip is shown enabled`() {
        composeTestRule.setContent {
            TextFieldChip(
                state = TextFieldState("1"),
                isDisabled = false,
                onFocusChange = { }
            )
        }
        composeTestRule.onNodeWithTag(TEST_TAG_TEXT_FIELD_CHIP).assertExists()
    }

    @Test
    fun `test that text field chip is shown disabled`() {
        composeTestRule.setContent {
            TextFieldChip(
                state = TextFieldState("1"),
                isDisabled = true,
                onFocusChange = { }
            )
        }
        composeTestRule.onNodeWithTag(TEST_TAG_TEXT_FIELD_CHIP).assertExists()
    }

    @Test
    fun `test that text field chip shows the text of the state`() {
        composeTestRule.setContent {
            TextFieldChip(
                state = TextFieldState("12"),
                onFocusChange = { }
            )
        }
        composeTestRule.onNodeWithTag(TEST_TAG_TEXT_FIELD_CHIP).assertTextEquals("12")
    }

    @Test
    fun `test that text field chip does not accept the text that the input transformation rejects`() {
        val state = TextFieldState("1")
        composeTestRule.setContent {
            TextFieldChip(
                state = state,
                onFocusChange = { },
                inputTransformation = InputTransformation {
                    if (length > 2) revertAllChanges()
                },
            )
        }

        composeTestRule.onNodeWithTag(TEST_TAG_TEXT_FIELD_CHIP).performTextInput("2")
        composeTestRule.onNodeWithTag(TEST_TAG_TEXT_FIELD_CHIP).performTextInput("3")

        assertThat(state.text.toString()).isEqualTo("12")
    }
}
