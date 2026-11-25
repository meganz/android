package mega.privacy.android.legacy.core.ui.controls.dialogs

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.shared.original.core.ui.controls.textfields.GENERIC_TEXT_FIELD_ERROR_TAG
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InputDialogTest {

    @get:Rule
    var composeRule = createComposeRule()

    @Test
    fun `test that error text is not shown when error is passed to input dialog`() {
        composeRule.setContent {
            InputDialog(
                text = "text",
                title = "Dialog title",
                confirmButtonText = "confirm",
                cancelButtonText = "cancel",
                onConfirm = {},
                onDismiss = {},
            )
        }
        composeRule.onNodeWithText("text").assertExists()
        composeRule.onNodeWithText("Dialog title").assertExists()
        composeRule.onNodeWithTag(GENERIC_TEXT_FIELD_ERROR_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that error text is shown when error is passed to input dialog`() {
        composeRule.setContent {
            InputDialog(
                text = "text",
                title = "Dialog title",
                confirmButtonText = "confirm",
                cancelButtonText = "cancel",
                onConfirm = {},
                onDismiss = {},
                error = "error text",
            )
        }
        composeRule.onNodeWithText("text").assertExists()
        composeRule.onNodeWithText("Dialog title").assertExists()
        composeRule.onNodeWithTag(GENERIC_TEXT_FIELD_ERROR_TAG).assertExists()
    }

    @Test
    fun `test that onConfirm is called with the typed text when confirm is clicked`() {
        var confirmedText: String? = null
        val changes = mutableListOf<String>()
        composeRule.setContent {
            InputDialog(
                text = "text",
                title = "Dialog title",
                confirmButtonText = "confirm",
                cancelButtonText = "cancel",
                onConfirm = { confirmedText = it },
                onDismiss = {},
                onInputChange = { changes.add(it) },
            )
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("1")
        composeRule.onNodeWithText("confirm").performClick()

        assertThat(confirmedText).isEqualTo("text1")
        assertThat(changes).containsExactly("text1")
    }

    @Test
    fun `test that onKeyboardAction is called when the IME action is pressed`() {
        var actionCount = 0
        composeRule.setContent {
            InputDialog(
                title = "Dialog title",
                confirmButtonText = "confirm",
                cancelButtonText = "cancel",
                onConfirm = {},
                onDismiss = {},
                onKeyboardAction = { actionCount++ },
            )
        }

        composeRule.onNode(hasSetTextAction()).performImeAction()

        assertThat(actionCount).isEqualTo(1)
    }
}
