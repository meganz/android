package mega.privacy.android.feature.chat.room.actions.model

import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.domain.entity.chat.messages.TypedMessage

/**
 * Something that the screen must do once for a message action, because it needs the screen: a
 * dialog, a picker, the clipboard, another destination or the composer.
 */
sealed interface ChatRoomActionEvent {

    /**
     * The composer must start to edit the message.
     *
     * @property messageId Id of the message.
     * @property content Text of the message. The composer tells the user that a message without
     * text cannot be edited.
     */
    data class EditMessage(val messageId: Long, val content: String?) : ChatRoomActionEvent

    /**
     * The location picker must open to change the location of the message.
     *
     * @property messageId Id of the location message.
     */
    data class EditLocation(val messageId: Long) : ChatRoomActionEvent

    /**
     * The user must confirm that the messages are deleted.
     *
     * @property messages The messages to delete.
     */
    data class ConfirmDelete(val messages: ImmutableList<TypedMessage>) : ChatRoomActionEvent

    /**
     * The chat picker must open, so that the user selects the chats and contacts that receive
     * the messages.
     *
     * @property messages The messages to forward.
     */
    data class PickForwardDestinations(
        val messages: ImmutableList<TypedMessage>,
    ) : ChatRoomActionEvent

    /**
     * The text must go to the clipboard.
     *
     * @property text The text of the messages, one message on each line.
     */
    data class CopyText(val text: String) : ChatRoomActionEvent

    /**
     * The contact information of the contact must open.
     *
     * @property email Email of the contact.
     */
    data class OpenContactInfo(val email: String) : ChatRoomActionEvent

    /**
     * The chat must open.
     *
     * @property chatId Id of the chat.
     */
    data class OpenChat(val chatId: Long) : ChatRoomActionEvent
}
