package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import coil3.compose.AsyncImage
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.domain.entity.user.ContactAvatar
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.feature.chat.components.message.contact.ContactAttachmentMessageView
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar

/**
 * Shows a contact that a participant attached to the chat: the avatar, the name, the email and
 * the status of the contact, or a verified badge when the credentials of the contact are
 * verified.
 *
 * The avatar loads through the [ContactAvatar] image model, which shows the picture of the
 * contact or the first letter of the name on the colour of the contact.
 *
 * @param item The message of the row.
 * @param message The message of [item], with the attached contact.
 * @param contactName Name to show for the contact.
 * @param contactStatus Status of the contact. [ContactItemStatus.Unknown] shows no status.
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message, or null to leave the avatar place
 * empty.
 * @param callbacks The actions of the row.
 * @param onContactClick Invoked with [message] when the user taps the contact.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 */
@Composable
fun ContactAttachmentMessageRow(
    item: ChatMessageItem.UserMessageItem,
    message: ContactAttachmentMessage,
    contactName: String,
    contactStatus: ContactItemStatus,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    onContactClick: (ContactAttachmentMessage) -> Unit,
    modifier: Modifier = Modifier,
    avatarAlignment: Alignment.Vertical = Alignment.Bottom,
) {
    ChatMessageRow(
        item = item,
        isSelectMode = isSelectMode,
        isSelected = isSelected,
        senderAvatar = senderAvatar,
        callbacks = callbacks,
        modifier = modifier,
        avatarAlignment = avatarAlignment,
    ) {
        ContactAttachmentMessageView(
            isMine = item.isShownAsMine,
            userName = contactName,
            email = message.contactEmail,
            status = contactStatus,
            avatar = {
                AsyncImage(
                    model = ContactAvatar(id = UserId(message.contactHandle)),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .testTag(CONTACT_ATTACHMENT_MESSAGE_ROW_AVATAR_TAG),
                )
            },
            isVerified = message.isVerified,
            modifier = Modifier
                .testTag(CONTACT_ATTACHMENT_MESSAGE_ROW_CONTACT_TAG)
                .messageClickable { onContactClick(message) },
        )
    }
}

/**
 * Test tag for the contact of a contact attachment message row.
 */
const val CONTACT_ATTACHMENT_MESSAGE_ROW_CONTACT_TAG = "contact_attachment_message_row:contact"

/**
 * Test tag for the avatar of the contact in a contact attachment message row.
 */
const val CONTACT_ATTACHMENT_MESSAGE_ROW_AVATAR_TAG = "contact_attachment_message_row:avatar"
