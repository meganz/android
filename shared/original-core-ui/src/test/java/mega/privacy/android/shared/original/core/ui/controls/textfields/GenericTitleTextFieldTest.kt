package mega.privacy.android.shared.original.core.ui.controls.textfields

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GenericTitleTextFieldTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val charLimitErrors = mutableListOf<Boolean>()

    private fun setContent(state: TextFieldState) {
        composeTestRule.setContent {
            GenericTitleTextField(
                state = state,
                charLimit = CHAR_LIMIT,
                shouldInitialFocus = false,
                onCharLimitError = { charLimitErrors.add(it) },
            )
        }
    }

    @Test
    fun `test that the text can be longer than the char limit`() {
        val state = TextFieldState("a".repeat(CHAR_LIMIT))
        setContent(state)

        composeTestRule.onNode(hasSetTextAction()).performTextInput("b")

        assertThat(state.text.length).isEqualTo(CHAR_LIMIT + 1)
    }

    @Test
    fun `test that onCharLimitError is called with true when the text becomes longer than the char limit`() {
        setContent(TextFieldState("a".repeat(CHAR_LIMIT)))

        composeTestRule.onNode(hasSetTextAction()).performTextInput("b")
        composeTestRule.waitForIdle()

        assertThat(charLimitErrors.last()).isTrue()
    }

    @Test
    fun `test that onCharLimitError is called with false when the text is cleared after a char limit error`() {
        setContent(TextFieldState("a".repeat(CHAR_LIMIT + 1)))
        composeTestRule.waitForIdle()
        assertThat(charLimitErrors.last()).isTrue()

        composeTestRule.onNode(hasSetTextAction()).performTextClearance()
        composeTestRule.waitForIdle()

        assertThat(charLimitErrors.last()).isFalse()
    }
}

private const val CHAR_LIMIT = 5
