package mega.privacy.android.feature.chat.components.message.contact

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContactAttachmentMessageViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that user name and email are shown when the message shows`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(USER_NAME).assertExists()
        composeRule.onNodeWithText(EMAIL).assertExists()
    }

    @Test
    fun `test that status is shown when the contact is not verified and status is known`() {
        initComposeRuleContent(status = ContactItemStatus.Online)

        composeRule.onNodeWithTag(CONTACT_MESSAGE_CONTENT_VIEW_STATUS_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithTag(CONTACT_MESSAGE_CONTENT_VIEW_VERIFIED_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that status is not shown when status is unknown`() {
        initComposeRuleContent(status = ContactItemStatus.Unknown)

        composeRule.onNodeWithTag(CONTACT_MESSAGE_CONTENT_VIEW_STATUS_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that verified badge is shown instead of the status when the contact is verified`() {
        initComposeRuleContent(status = ContactItemStatus.Online, isVerified = true)

        composeRule.onNodeWithTag(CONTACT_MESSAGE_CONTENT_VIEW_VERIFIED_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithTag(CONTACT_MESSAGE_CONTENT_VIEW_STATUS_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that verified badge has the verified content description when the contact is verified`() {
        initComposeRuleContent(isVerified = true)

        composeRule.onNodeWithContentDescription(
            fromId(sharedR.string.chat_contact_attachment_verified_content_description),
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun `test that avatar is shown when the message shows`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(AVATAR_TEXT).assertExists()
    }

    private fun initComposeRuleContent(
        status: ContactItemStatus = ContactItemStatus.Online,
        isVerified: Boolean = false,
    ) {
        composeRule.setContent {
            ContactAttachmentMessageView(
                isMine = true,
                userName = USER_NAME,
                email = EMAIL,
                status = status,
                avatar = { Text(AVATAR_TEXT) },
                isVerified = isVerified,
            )
        }
    }

    private companion object {
        const val USER_NAME = "John Doe"
        const val EMAIL = "john.doe@mega.co.nz"
        const val AVATAR_TEXT = "JD"
    }
}
