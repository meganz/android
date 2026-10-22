package mega.privacy.android.feature.chat.room.actions.model

import mega.privacy.android.domain.entity.contacts.InviteContactRequest

/**
 * Outcome of a message action that the screen shows to the user once.
 */
sealed interface ChatRoomActionMessage {

    /**
     * The messages were forwarded, or some or all of them could not be forwarded.
     *
     * @property result The outcome of the forward.
     */
    data class Forwarded(val result: ForwardMessagesResult) : ChatRoomActionMessage

    /**
     * The messages were not forwarded, because no chat could be created with the contacts that
     * the user selected.
     *
     * @property contactsCount Number of contacts that the user selected.
     */
    data class ForwardChatNotCreated(val contactsCount: Int) : ChatRoomActionMessage

    /**
     * The user invited one user as a contact.
     *
     * @property email Email of the invited user.
     * @property request The state of the invitation, or null if the invitation failed.
     */
    data class ContactInvited(
        val email: String,
        val request: InviteContactRequest?,
    ) : ChatRoomActionMessage

    /**
     * The user invited several users as contacts.
     *
     * @property sentCount Number of invitations that were sent.
     * @property alreadySentCount Number of users who had an invitation already.
     * @property failedCount Number of invitations that were not sent for another reason.
     */
    data class ContactsInvited(
        val sentCount: Int,
        val alreadySentCount: Int,
        val failedCount: Int,
    ) : ChatRoomActionMessage

    /**
     * The user could not leave the chat room.
     */
    data object LeaveChatFailed : ChatRoomActionMessage
}
