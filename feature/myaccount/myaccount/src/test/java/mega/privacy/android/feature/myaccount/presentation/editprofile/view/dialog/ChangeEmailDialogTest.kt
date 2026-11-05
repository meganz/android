package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
class ChangeEmailDialogTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val onConfirm = mock<(String) -> Unit>()
    private val onDismiss = mock<() -> Unit>()

    @Test
    fun `test that the title and the current email are displayed`() {
        setContent()

        composeTestRule.onNodeWithText(sharedR.string.general_change_email_address)
            .assertIsDisplayed()
        inputField().assertTextContains(EMAIL)
    }

    @Test
    fun `test that onConfirm is invoked with the new email when the save button is clicked`() {
        setContent()

        replaceText("bob@example.com")
        clickSave()

        verify(onConfirm).invoke("bob@example.com")
        verify(onDismiss, never()).invoke()
    }

    @Test
    fun `test that the empty email error is displayed when the email is empty`() {
        setContent()

        replaceText("")
        clickSave()

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_enter_email_error)
            .assertIsDisplayed()
        verify(onConfirm, never()).invoke(any())
    }

    @Test
    fun `test that the same email error is displayed when the email is not changed`() {
        setContent()

        clickSave()

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_same_email_error)
            .assertIsDisplayed()
        verify(onConfirm, never()).invoke(any())
    }

    @Test
    fun `test that the invalid email error is displayed when the email format is not valid`() {
        setContent()

        replaceText("bob@")
        clickSave()

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_invalid_email_error)
            .assertIsDisplayed()
        verify(onConfirm, never()).invoke(any())
    }

    @Test
    fun `test that the error is hidden when the user types an email`() {
        setContent()

        replaceText("")
        clickSave()
        replaceText("bob@example.com")

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_enter_email_error)
            .assertDoesNotExist()
    }

    @Test
    fun `test that an email longer than the maximum length is truncated`() {
        setContent()

        val longEmail = "a".repeat(MAX_EMAIL_LENGTH) + "@example.com"
        replaceText(longEmail)

        inputField().assertTextContains(longEmail.take(MAX_EMAIL_LENGTH))
    }

    @Test
    fun `test that onDismiss is invoked when the cancel button is clicked`() {
        setContent()

        composeTestRule.onNodeWithText(sharedR.string.general_dialog_cancel_button).performClick()

        verify(onDismiss).invoke()
        verify(onConfirm, never()).invoke(any())
    }

    private fun clickSave() {
        composeTestRule.onNodeWithText(sharedR.string.general_action_save).performClick()
    }

    private fun replaceText(text: String) {
        inputField().apply {
            performTextClearance()
            if (text.isNotEmpty()) performTextInput(text)
        }
    }

    private fun inputField() = composeTestRule.onNode(
        hasSetTextAction() and hasAnyAncestor(hasTestTag(CHANGE_EMAIL_DIALOG_TAG))
    )

    private fun setContent() {
        composeTestRule.setContent {
            ChangeEmailDialog(
                email = EMAIL,
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }
    }

    private companion object {
        const val EMAIL = "alice@example.com"
    }
}
