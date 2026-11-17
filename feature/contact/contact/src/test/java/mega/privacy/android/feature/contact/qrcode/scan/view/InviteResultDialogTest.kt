package mega.privacy.android.feature.contact.qrcode.scan.view

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.domain.entity.contacts.InviteContactRequest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
class InviteResultDialogTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun setContent(request: InviteContactRequest) {
        composeTestRule.setContent {
            InviteResultDialog(request = request, email = "alice@example.com", onDismiss = {})
        }
    }

    @Test
    fun `test that InviteResultDialog shows the already received message when the scanned user already invited us`() {
        setContent(InviteContactRequest.AlreadyReceived)

        composeTestRule.onNodeWithText(
            fromId(sharedR.string.contacts_qr_invitation_not_sent_dialog_title)
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(fromId(sharedR.string.contacts_invite_already_received))
            .assertIsDisplayed()
    }

    @Test
    fun `test that InviteResultDialog shows the generic error message when the invite fails`() {
        setContent(InviteContactRequest.InvalidStatus)

        composeTestRule.onNodeWithText(fromId(sharedR.string.contacts_qr_invite_error_dialog_body))
            .assertIsDisplayed()
    }
}
