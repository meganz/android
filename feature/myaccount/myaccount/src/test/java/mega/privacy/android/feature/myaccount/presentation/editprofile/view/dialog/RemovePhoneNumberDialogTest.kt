package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class RemovePhoneNumberDialogTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val onConfirm = mock<() -> Unit>()
    private val onDismiss = mock<() -> Unit>()

    @Test
    fun `test that the remove texts are displayed when isModify is false`() {
        setContent(isModify = false)

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_remove_phone_number_title)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(sharedR.string.edit_profile_remove_phone_number_message)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the modify texts are displayed when isModify is true`() {
        setContent(isModify = true)

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_modify_phone_number_title)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(sharedR.string.edit_profile_modify_phone_number_message)
            .assertIsDisplayed()
    }

    @Test
    fun `test that onConfirm is invoked when the OK button is clicked`() {
        setContent(isModify = false)

        composeTestRule.onNodeWithText(sharedR.string.general_ok).performClick()

        verify(onConfirm).invoke()
        verify(onDismiss, never()).invoke()
    }

    @Test
    fun `test that onDismiss is invoked when the cancel button is clicked`() {
        setContent(isModify = false)

        composeTestRule.onNodeWithText(sharedR.string.general_dialog_cancel_button).performClick()

        verify(onDismiss).invoke()
        verify(onConfirm, never()).invoke()
    }

    private fun setContent(isModify: Boolean) {
        composeTestRule.setContent {
            RemovePhoneNumberDialog(
                isModify = isModify,
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }
    }
}
