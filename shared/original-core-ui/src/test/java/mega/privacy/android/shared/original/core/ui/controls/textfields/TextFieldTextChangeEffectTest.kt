package mega.privacy.android.shared.original.core.ui.controls.textfields

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TextFieldTextChangeEffectTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val changes = mutableListOf<String>()

    private fun setContent(state: TextFieldState) {
        composeTestRule.setContent {
            TextFieldTextChangeEffect(state = state, onTextChange = { changes.add(it) })
            GenericTextField(state = state)
        }
    }

    @Test
    fun `test that onTextChange is not called for the initial text`() {
        setContent(TextFieldState("initial"))

        composeTestRule.waitForIdle()

        assertThat(changes).isEmpty()
    }

    @Test
    fun `test that onTextChange is called with the full text when the user types`() {
        setContent(TextFieldState("ab"))

        composeTestRule.onNodeWithTag(GENERIC_TEXT_FIELD_TEXT_TAG).performTextInput("c")
        composeTestRule.waitForIdle()

        assertThat(changes).containsExactly("abc")
    }

    @Test
    fun `test that onTextChange is called when the text is set by code`() {
        val state = TextFieldState("ab")
        setContent(state)

        composeTestRule.runOnIdle { state.setTextAndPlaceCursorAtEnd("") }
        composeTestRule.waitForIdle()

        assertThat(changes).containsExactly("")
    }
}
