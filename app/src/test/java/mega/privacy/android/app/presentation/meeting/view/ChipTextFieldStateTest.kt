package mega.privacy.android.app.presentation.meeting.view

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChipTextFieldStateTest {
    @get:Rule
    var composeTestRule = createComposeRule()

    private val changes = mutableListOf<String>()
    private var value by mutableStateOf("1")
    private lateinit var state: TextFieldState

    private fun setContent() {
        composeTestRule.setContent {
            state = rememberChipTextFieldState(value = value, onValueChange = { changes += it })
            BasicTextField(state = state)
        }
    }

    @Test
    fun `test that rememberChipTextFieldState does not report the initial value`() {
        setContent()

        composeTestRule.waitForIdle()

        assertThat(changes).isEmpty()
    }

    @Test
    fun `test that rememberChipTextFieldState reports the text that the user enters`() {
        setContent()

        composeTestRule.onNode(hasSetTextAction()).performTextInput("2")
        composeTestRule.waitForIdle()

        assertThat(changes).containsExactly("12")
    }

    @Test
    fun `test that rememberChipTextFieldState shows a value changed by the ViewModel without reporting it`() {
        setContent()

        value = "7"
        composeTestRule.waitForIdle()

        assertThat(state.text.toString()).isEqualTo("7")
        assertThat(changes).isEmpty()
    }

    @Test
    fun `test that rememberChipTextFieldState keeps the user text when the ViewModel accepts it`() {
        setContent()

        composeTestRule.onNode(hasSetTextAction()).performTextInput("2")
        composeTestRule.waitForIdle()
        value = "12"
        composeTestRule.waitForIdle()

        assertThat(state.text.toString()).isEqualTo("12")
        assertThat(changes).containsExactly("12")
    }
}
