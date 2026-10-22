package mega.privacy.android.feature.chat.room.mapper

import mega.privacy.android.feature.chat.room.model.ChatListItem
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Decides the header row between two adjacent messages of the message list. The row goes above
 * a message and below the older message.
 */
class ChatMessageHeaderMapper @Inject constructor() {

    /**
     * Gets the headers above [message].
     *
     * @param message The message below the headers. Null at the newest end of the list.
     * @param olderMessage The message before [message] in the chat history. Null when [message]
     * is the oldest message of the chat.
     * @param unreadHeaderMessageId Id of the message that has the unread messages header above
     * it: the oldest unread message. Null if the list shows no unread messages header.
     * @param zoneId Time zone that decides where a day starts.
     * @return The header row above [message], or null if [message] continues the block of
     * [olderMessage].
     */
    operator fun invoke(
        message: ChatMessageItem?,
        olderMessage: ChatMessageItem?,
        unreadHeaderMessageId: Long?,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ChatListItem.MessageHeaderItem? {
        message ?: return null
        val showsUnreadHeader = message.id == unreadHeaderMessageId
        val showsDate = olderMessage == null || !isSameDay(message, olderMessage, zoneId)
        val startsBlock = olderMessage == null
                || showsUnreadHeader
                || showsDate
                || message is ChatMessageItem.ManagementMessageItem
                || olderMessage is ChatMessageItem.ManagementMessageItem
                || message.senderHandle != olderMessage.senderHandle
                || (message.timeSent - olderMessage.timeSent).seconds > maxTimeInBlock
        if (!startsBlock) return null
        return ChatListItem.MessageHeaderItem(
            messageId = message.id,
            timeSent = message.timeSent,
            senderHandle = message.senderHandle
                .takeUnless { message is ChatMessageItem.ManagementMessageItem },
            isShownAsMine = message.isShownAsMine,
            showsDate = showsDate,
            showsUnreadHeader = showsUnreadHeader,
        )
    }

    private fun isSameDay(
        message: ChatMessageItem,
        olderMessage: ChatMessageItem,
        zoneId: ZoneId,
    ) = localDate(message.timeSent, zoneId) == localDate(olderMessage.timeSent, zoneId)

    private fun localDate(timeInSeconds: Long, zoneId: ZoneId) =
        Instant.ofEpochSecond(timeInSeconds).atZone(zoneId).toLocalDate()

    private companion object {
        val maxTimeInBlock = 3.minutes
    }
}
