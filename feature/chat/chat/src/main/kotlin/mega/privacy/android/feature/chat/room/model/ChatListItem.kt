package mega.privacy.android.feature.chat.room.model

import androidx.compose.runtime.Immutable

/**
 * One row of the chat room message list: a message ([ChatMessageItem]) or a header.
 *
 * The list is in reverse order: the newest message is the first item.
 */
@Immutable
sealed interface ChatListItem {

    /**
     * The headers above one message. The row shows, from top to bottom, the unread messages
     * header, the date separator and the time separator.
     *
     * A message has this row when it starts a new block: it is the first message of the chat, of
     * a day or of a sender, it is the oldest unread message, or it comes after a gap in time.
     * Management messages always start a block. Only one message of the list shows the unread
     * messages header.
     *
     * @property messageId Id of the message below the headers.
     * @property timeSent Time when the message was sent, in seconds. The time separator shows it.
     * @property senderHandle Handle of the user who sent the message, so that the time separator
     * can show the name of the sender. Null for a management message, because the message text
     * already names the user.
     * @property isShownAsMine True if the time separator is aligned as a message that the current
     * user sent.
     * @property showsDate True if the row shows the date separator, because the message is the
     * first message of a day.
     * @property showsUnreadHeader True if the row shows the unread messages header, because the
     * message is the oldest unread message.
     */
    data class MessageHeaderItem(
        val messageId: Long,
        val timeSent: Long,
        val senderHandle: Long?,
        val isShownAsMine: Boolean,
        val showsDate: Boolean,
        val showsUnreadHeader: Boolean,
    ) : ChatListItem

    /**
     * The header at the start of the chat history, above the oldest message. The list shows it
     * only when all the history is loaded.
     */
    data object FirstMessageHeaderItem : ChatListItem
}
