package mega.privacy.android.core.sharedcomponents.text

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
class ControlledTextFieldStateTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val changes = mutableListOf<String>()
    private var text by mutableStateOf("a")
    private lateinit var state: TextFieldState

    private fun setContent(storeText: (String) -> String = { it }) {
        composeTestRule.setContent {
            state = rememberControlledTextFieldState(
                text = text,
                onTextChange = {
                    changes += it
                    text = storeText(it)
                },
            )
            BasicTextField(state = state)
        }
    }

    @Test
    fun `test that rememberControlledTextFieldState does not report the initial text`() {
        setContent()

        composeTestRule.waitForIdle()

        assertThat(state.text.toString()).isEqualTo("a")
        assertThat(changes).isEmpty()
    }

    @Test
    fun `test that rememberControlledTextFieldState reports the text that the user types`() {
        setContent()

        composeTestRule.onNode(hasSetTextAction()).performTextInput("b")
        composeTestRule.waitForIdle()

        assertThat(state.text.toString()).isEqualTo("ab")
        assertThat(changes).containsExactly("ab")
    }

    @Test
    fun `test that rememberControlledTextFieldState shows a text changed by the ViewModel without reporting it`() {
        setContent()

        text = ""
        composeTestRule.waitForIdle()

        assertThat(state.text.toString()).isEmpty()
        assertThat(changes).isEmpty()
    }

    @Test
    fun `test that rememberControlledTextFieldState keeps the typed text when the ViewModel stores it trimmed`() {
        setContent(storeText = { it.trim() })

        composeTestRule.onNode(hasSetTextAction()).performTextInput(" ")
        composeTestRule.waitForIdle()

        assertThat(state.text.toString()).isEqualTo("a ")
        assertThat(text).isEqualTo("a")
        assertThat(changes).containsExactly("a ")
    }
}
