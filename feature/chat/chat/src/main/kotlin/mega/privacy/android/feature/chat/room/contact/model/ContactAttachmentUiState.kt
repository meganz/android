package mega.privacy.android.feature.chat.room.contact.model

import de.palm.composestateevents.StateEventWithContent
import mega.android.core.ui.components.contact.state.ContactItemStatus

/**
 * UI state of the contact of one contact attachment message.
 *
 * @property contactName Name to show for the contact: the nickname, else the full name, else the
 * name in the message.
 * @property contactStatus Online status of the contact. [ContactItemStatus.Unknown] when the
 * status is not known or the user is not a visible contact.
 * @property clickResult What the screen must do after the user tapped the contact.
 */
data class ContactAttachmentUiState(
    val contactName: String,
    val contactStatus: ContactItemStatus,
    val clickResult: StateEventWithContent<ContactAttachmentClickResult>,
)
