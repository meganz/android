package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.exception.ChangeEmailException
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class ChangeEmailResultDialogTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val onDismiss = mock<() -> Unit>()

    @Test
    fun `test that the verification message is displayed when the request succeeds`() {
        setContent(Result.success("alice@example.com"))

        assertTexts(
            title = sharedR.string.edit_profile_email_verification_title,
            message = sharedR.string.edit_profile_email_verification_message,
        )
    }

    @Test
    fun `test that the email in use message is displayed when the email is in use`() {
        setContent(Result.failure(ChangeEmailException.EmailInUse))

        assertTexts(
            title = sharedR.string.edit_profile_email_verification_title,
            message = sharedR.string.edit_profile_email_already_in_use_message,
        )
    }

    @Test
    fun `test that the already requested message is displayed when the change is already requested`() {
        setContent(Result.failure(ChangeEmailException.AlreadyRequested))

        assertTexts(
            title = sharedR.string.edit_profile_email_verification_title,
            message = sharedR.string.edit_profile_email_change_already_requested_message,
        )
    }

    @Test
    fun `test that the too many attempts message is displayed when the user tries too many times`() {
        setContent(Result.failure(ChangeEmailException.TooManyAttemptsException))

        assertTexts(
            title = sharedR.string.edit_profile_email_verification_title,
            message = sharedR.string.resend_signup_link_error,
        )
    }

    @Test
    fun `test that the generic error is displayed when the change fails for an unknown reason`() {
        setContent(Result.failure(ChangeEmailException.Unknown(-1)))

        assertTexts(
            title = sharedR.string.general_error_word,
            message = sharedR.string.general_text_error,
        )
    }

    @Test
    fun `test that onDismiss is invoked when the OK button is clicked`() {
        setContent(Result.success("alice@example.com"))

        composeTestRule.onNodeWithText(sharedR.string.general_ok).performClick()

        verify(onDismiss).invoke()
    }

    private fun setContent(result: Result<String>) {
        composeTestRule.setContent {
            ChangeEmailResultDialog(result = result, onDismiss = onDismiss)
        }
    }

    private fun assertTexts(@StringRes title: Int, @StringRes message: Int) {
        composeTestRule.onNodeWithText(title).assertIsDisplayed()
        composeTestRule.onNodeWithText(message).assertIsDisplayed()
    }
}
