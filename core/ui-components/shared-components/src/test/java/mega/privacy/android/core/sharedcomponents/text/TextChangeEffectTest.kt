package mega.privacy.android.core.sharedcomponents.text

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TextChangeEffectTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val changes = mutableListOf<String>()

    private fun setContent(state: TextFieldState) {
        composeTestRule.setContent {
            BasicTextField(state = state)
            TextChangeEffect(state = state, onTextChange = { changes += it })
        }
    }

    @Test
    fun `test that TextChangeEffect does not report the initial text`() {
        setContent(TextFieldState("Photos"))

        composeTestRule.waitForIdle()

        assertThat(changes).isEmpty()
    }

    @Test
    fun `test that TextChangeEffect reports the text that the user types`() {
        setContent(TextFieldState("Photo"))

        composeTestRule.onNode(hasSetTextAction()).performTextInput("s")
        composeTestRule.waitForIdle()

        assertThat(changes).containsExactly("Photos")
    }

    @Test
    fun `test that TextChangeEffect reports a change made from code`() {
        val state = TextFieldState("a.txt")
        setContent(state)

        state.edit { replace(0, length, "a.md") }
        composeTestRule.waitForIdle()

        assertThat(changes).containsExactly("a.md")
    }
}
