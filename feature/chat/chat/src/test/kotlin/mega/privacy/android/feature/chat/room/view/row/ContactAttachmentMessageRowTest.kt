package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.feature.chat.components.message.contact.CONTACT_MESSAGE_CONTENT_VIEW_EMAIL_TAG
import mega.privacy.android.feature.chat.components.message.contact.CONTACT_MESSAGE_CONTENT_VIEW_STATUS_TAG
import mega.privacy.android.feature.chat.components.message.contact.CONTACT_MESSAGE_CONTENT_VIEW_USER_NAME_TAG
import mega.privacy.android.feature.chat.components.message.contact.CONTACT_MESSAGE_CONTENT_VIEW_VERIFIED_TAG
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@RunWith(AndroidJUnit4::class)
class ContactAttachmentMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onContactClick = mock<(ContactAttachmentMessage) -> Unit>()
    private val onNotSentClick = mock<(ChatMessageItem) -> Unit>()

    private fun setRow(
        message: ContactAttachmentMessage,
        contactStatus: ContactItemStatus = ContactItemStatus.Online,
        isSelectMode: Boolean = false,
    ) {
        composeRule.setContent {
            ContactAttachmentMessageRow(
                item = ChatMessageItem.UserMessageItem(
                    message = message,
                    reactions = persistentListOf(),
                    showsForwardIcon = true,
                ),
                message = message,
                contactName = CONTACT_NAME,
                contactStatus = contactStatus,
                isSelectMode = isSelectMode,
                isSelected = false,
                senderAvatar = null,
                callbacks = ChatMessageRowCallbacks(
                    onLongClick = {},
                    onSelectionChanged = { _, _ -> },
                    onForwardClick = {},
                    onNotSentClick = onNotSentClick,
                    onReactionClick = { _, _ -> },
                    onReactionLongClick = { _, _ -> },
                    onMoreReactionsClick = {},
                ),
                onContactClick = onContactClick,
            )
        }
    }

    @Test
    fun `test that the row shows the contact name and the email of the message`() {
        setRow(contactMessage())

        composeRule.onNodeWithTag(CONTACT_MESSAGE_CONTENT_VIEW_USER_NAME_TAG, useUnmergedTree = true)
            .assertTextEquals(CONTACT_NAME)
        composeRule.onNodeWithTag(CONTACT_MESSAGE_CONTENT_VIEW_EMAIL_TAG, useUnmergedTree = true)
            .assertTextEquals(EMAIL)
    }

    @Test
    fun `test that a tap on the contact invokes onContactClick with the message`() {
        val message = contactMessage()
        setRow(message)

        composeRule.onNodeWithTag(CONTACT_ATTACHMENT_MESSAGE_ROW_CONTACT_TAG, useUnmergedTree = true)
            .performClick()

        verify(onContactClick).invoke(message)
    }

    @Test
    fun `test that a tap on the contact invokes onNotSentClick when the message has a send error`() {
        setRow(contactMessage(isMine = true, status = ChatMessageStatus.SERVER_REJECTED))

        composeRule.onNodeWithTag(CONTACT_ATTACHMENT_MESSAGE_ROW_CONTACT_TAG, useUnmergedTree = true)
            .performClick()

        verify(onNotSentClick).invoke(any())
        verifyNoInteractions(onContactClick)
    }

    @Test
    fun `test that a tap on the contact does not invoke onContactClick in select mode`() {
        setRow(contactMessage(), isSelectMode = true)

        composeRule.onNodeWithTag(CONTACT_ATTACHMENT_MESSAGE_ROW_CONTACT_TAG, useUnmergedTree = true)
            .performClick()

        verifyNoInteractions(onContactClick)
    }

    @Test
    fun `test that the row shows the verified badge instead of the status when the contact is verified`() {
        setRow(contactMessage(isVerified = true))

        composeRule.onNodeWithTag(CONTACT_MESSAGE_CONTENT_VIEW_VERIFIED_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(CONTACT_MESSAGE_CONTENT_VIEW_STATUS_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the row shows no status when the status is unknown`() {
        setRow(contactMessage(), contactStatus = ContactItemStatus.Unknown)

        composeRule.onNodeWithTag(CONTACT_MESSAGE_CONTENT_VIEW_STATUS_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    private fun contactMessage(
        isMine: Boolean = false,
        status: ChatMessageStatus = ChatMessageStatus.SEEN,
        isVerified: Boolean = false,
    ) = ContactAttachmentMessage(
        chatId = 1L,
        msgId = 2L,
        time = 0L,
        isDeletable = true,
        isEditable = false,
        isMine = isMine,
        userHandle = 3L,
        reactions = emptyList(),
        status = status,
        content = null,
        rowId = 4L,
        contactEmail = EMAIL,
        contactUserName = "Message name",
        contactHandle = 5L,
        isMe = false,
        isContact = true,
        isVerified = isVerified,
    )

    private companion object {
        const val EMAIL = "contact@example.com"
        const val CONTACT_NAME = "Contact name"
    }
}
