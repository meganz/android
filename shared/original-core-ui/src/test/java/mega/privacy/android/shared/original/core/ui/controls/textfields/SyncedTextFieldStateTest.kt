package mega.privacy.android.shared.original.core.ui.controls.textfields

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncedTextFieldStateTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private var viewModelText by mutableStateOf("")
    private val sentTexts = mutableListOf<String>()
    private lateinit var state: TextFieldState

    private fun setContent(initialText: String = "") {
        viewModelText = initialText
        composeTestRule.setContent {
            state = rememberSyncedTextFieldState(
                text = viewModelText,
                onTextChange = {
                    sentTexts.add(it)
                    viewModelText = it
                },
            )
        }
    }

    @Test
    fun `test that the state starts with the view model text`() {
        setContent("initial")

        composeTestRule.runOnIdle {
            assertThat(state.text.toString()).isEqualTo("initial")
            assertThat(sentTexts).isEmpty()
        }
    }

    @Test
    fun `test that onTextChange is called with the full text when the text is edited`() {
        setContent("ab")

        composeTestRule.runOnIdle { state.edit { append("c") } }
        composeTestRule.waitForIdle()

        assertThat(sentTexts).containsExactly("abc")
    }

    @Test
    fun `test that the state shows a text that the view model changes`() {
        setContent("query")

        composeTestRule.runOnIdle { viewModelText = "" }
        composeTestRule.waitForIdle()

        assertThat(state.text.toString()).isEmpty()
    }
}
