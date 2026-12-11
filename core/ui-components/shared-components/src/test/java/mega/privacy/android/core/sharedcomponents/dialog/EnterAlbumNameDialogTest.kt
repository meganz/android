package mega.privacy.android.core.sharedcomponents.dialog

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EnterAlbumNameDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var confirmedName: String? = null

    private val nameAtLimit = "a".repeat(MAX_ALBUM_NAME_LENGTH)

    private fun setContent(name: String = "") {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                EnterAlbumNameDialog(
                    onConfirm = { confirmedName = it },
                    onDismiss = {},
                    resetErrorMessage = {},
                    positiveButtonText = POSITIVE_BUTTON_TEXT,
                    name = name,
                )
            }
        }
    }

    private fun input() = composeTestRule.onNode(hasSetTextAction())

    private fun confirm() {
        composeTestRule.onNodeWithText(POSITIVE_BUTTON_TEXT).performClick()
    }

    @Test
    fun `test that a name at the maximum length is accepted when it is typed`() {
        setContent()

        input().performTextInput(nameAtLimit)
        confirm()

        assertThat(confirmedName).isEqualTo(nameAtLimit)
    }

    @Test
    fun `test that typed characters are rejected when the name is at the maximum length`() {
        setContent()

        input().performTextInput(nameAtLimit)
        input().performTextInput("bcd")
        confirm()

        assertThat(confirmedName).isEqualTo(nameAtLimit)
    }

    @Test
    fun `test that a character inserted in the middle is rejected when the name is at the maximum length`() {
        setContent()
        val name = "0123456789".repeat(MAX_ALBUM_NAME_LENGTH / 10)

        input().performTextInput(name)
        input().performTextInputSelection(TextRange(5))
        input().performTextInput("X")
        confirm()

        assertThat(confirmedName).isEqualTo(name)
    }

    @Test
    fun `test that a pasted name is rejected when it is longer than the maximum length`() {
        setContent()

        input().performTextInput("Trip")
        input().performTextInput("a".repeat(MAX_ALBUM_NAME_LENGTH))
        confirm()

        assertThat(confirmedName).isEqualTo("Trip")
    }
}

private const val POSITIVE_BUTTON_TEXT = "Rename"
