package mega.privacy.android.app.presentation.meeting.view

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NumberRangeInputTransformationTest {
    @get:Rule
    var composeTestRule = createComposeRule()

    private fun setContent(state: TextFieldState) {
        composeTestRule.setContent {
            BasicTextField(
                state = state,
                inputTransformation = NumberRangeInputTransformation(maximumValue = 31),
            )
        }
    }

    @Test
    fun `test that transformInput accepts a number in the range`() {
        val state = TextFieldState("")
        setContent(state)

        composeTestRule.onNode(hasSetTextAction()).performTextInput("31")

        assertThat(state.text.toString()).isEqualTo("31")
    }

    @Test
    fun `test that transformInput rejects a number above the maximum value`() {
        val state = TextFieldState("3")
        setContent(state)

        composeTestRule.onNode(hasSetTextAction()).performTextInput("2")

        assertThat(state.text.toString()).isEqualTo("3")
    }

    @Test
    fun `test that transformInput rejects zero`() {
        val state = TextFieldState("")
        setContent(state)

        composeTestRule.onNode(hasSetTextAction()).performTextInput("0")

        assertThat(state.text.toString()).isEmpty()
    }

    @Test
    fun `test that transformInput rejects a character that is not a digit`() {
        val state = TextFieldState("1")
        setContent(state)

        composeTestRule.onNode(hasSetTextAction()).performTextInput("-")

        assertThat(state.text.toString()).isEqualTo("1")
    }

    @Test
    fun `test that transformInput accepts an empty text`() {
        val state = TextFieldState("12")
        setContent(state)

        composeTestRule.onNode(hasSetTextAction()).performTextClearance()

        assertThat(state.text.toString()).isEmpty()
    }

    @Test
    fun `test that transformInput rejects a leading zero`() {
        val state = TextFieldState("5")
        setContent(state)

        composeTestRule.onNode(hasSetTextAction()).performTextInputSelection(TextRange(0))
        composeTestRule.onNode(hasSetTextAction()).performTextInput("0")

        assertThat(state.text.toString()).isEqualTo("5")
    }
}
