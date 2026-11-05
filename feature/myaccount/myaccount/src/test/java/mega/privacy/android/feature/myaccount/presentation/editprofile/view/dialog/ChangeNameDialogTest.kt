package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class ChangeNameDialogTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val onConfirm = mock<(String, String) -> Unit>()
    private val onDismiss = mock<() -> Unit>()

    @Test
    fun `test that the title and the current names are displayed`() {
        setContent()

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_change_name_title)
            .assertIsDisplayed()
        inputField(CHANGE_NAME_DIALOG_FIRST_NAME_TAG).assertTextContains(FIRST_NAME)
        inputField(CHANGE_NAME_DIALOG_LAST_NAME_TAG).assertTextContains(LAST_NAME)
    }

    @Test
    fun `test that onConfirm is invoked with the new names when the save button is clicked`() {
        setContent()

        replaceText(CHANGE_NAME_DIALOG_FIRST_NAME_TAG, "Bob")
        replaceText(CHANGE_NAME_DIALOG_LAST_NAME_TAG, "Brown")
        composeTestRule.onNodeWithText(sharedR.string.general_action_save).performClick()

        verify(onConfirm).invoke("Bob", "Brown")
        verify(onDismiss, never()).invoke()
    }

    @Test
    fun `test that the first name error is displayed when the first name is empty`() {
        setContent()

        replaceText(CHANGE_NAME_DIALOG_FIRST_NAME_TAG, "")
        composeTestRule.onNodeWithText(sharedR.string.general_action_save).performClick()

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_enter_first_name_error)
            .assertIsDisplayed()
        verify(onConfirm, never()).invoke(any(), any())
    }

    @Test
    fun `test that the last name error is displayed when the last name is empty`() {
        setContent()

        replaceText(CHANGE_NAME_DIALOG_LAST_NAME_TAG, "")
        composeTestRule.onNodeWithText(sharedR.string.general_action_save).performClick()

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_enter_last_name_error)
            .assertIsDisplayed()
        verify(onConfirm, never()).invoke(any(), any())
    }

    @Test
    fun `test that the first name error is hidden when the user types a first name`() {
        setContent()

        replaceText(CHANGE_NAME_DIALOG_FIRST_NAME_TAG, "")
        composeTestRule.onNodeWithText(sharedR.string.general_action_save).performClick()
        replaceText(CHANGE_NAME_DIALOG_FIRST_NAME_TAG, "Bob")

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_enter_first_name_error)
            .assertDoesNotExist()
    }

    @Test
    fun `test that a name longer than the maximum length is truncated`() {
        setContent()

        replaceText(CHANGE_NAME_DIALOG_FIRST_NAME_TAG, "a".repeat(MAX_NAME_LENGTH + 5))
        composeTestRule.onNodeWithText(sharedR.string.general_action_save).performClick()

        verify(onConfirm).invoke("a".repeat(MAX_NAME_LENGTH), LAST_NAME)
    }

    @Test
    fun `test that onDismiss is invoked when the cancel button is clicked`() {
        setContent()

        composeTestRule.onNodeWithText(sharedR.string.general_dialog_cancel_button).performClick()

        verify(onDismiss).invoke()
        verify(onConfirm, never()).invoke(any(), any())
    }

    private fun replaceText(tag: String, text: String) {
        inputField(tag).apply {
            performTextClearance()
            if (text.isNotEmpty()) performTextInput(text)
        }
    }

    private fun inputField(tag: String) =
        composeTestRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)))

    private fun setContent() {
        composeTestRule.setContent {
            ChangeNameDialog(
                firstName = FIRST_NAME,
                lastName = LAST_NAME,
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }
    }

    private companion object {
        const val FIRST_NAME = "Alice"
        const val LAST_NAME = "Anderson"
    }
}
