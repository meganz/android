package mega.privacy.android.feature.chat.room.actions.model

/**
 * Outcome of forwarding messages to other chats.
 */
sealed interface ForwardMessagesResult {

    /**
     * All the messages were forwarded.
     *
     * @property chatId Id of the chat that received the messages, or null if the messages went to
     * more than one chat. The screen can offer to open this chat.
     * @property messagesCount Number of messages that the user forwarded.
     */
    data class AllSucceeded(val chatId: Long?, val messagesCount: Int) : ForwardMessagesResult

    /**
     * No message was forwarded because the content of all the messages is not available.
     *
     * @property messagesCount Number of messages that the user forwarded.
     */
    data class AllNotAvailable(val messagesCount: Int) : ForwardMessagesResult

    /**
     * Some messages were not forwarded because their content is not available.
     *
     * @property chatId Id of the chat that received the messages, or null if the messages went to
     * more than one chat.
     * @property failuresCount Number of messages that were not forwarded.
     */
    data class SomeNotAvailable(val chatId: Long?, val failuresCount: Int) : ForwardMessagesResult

    /**
     * No message was forwarded.
     *
     * @property messagesCount Number of messages that the user forwarded.
     */
    data class AllFailed(val messagesCount: Int) : ForwardMessagesResult

    /**
     * Some messages were not forwarded.
     *
     * @property chatId Id of the chat that received the messages, or null if the messages went to
     * more than one chat.
     * @property failuresCount Number of messages that were not forwarded.
     */
    data class SomeFailed(val chatId: Long?, val failuresCount: Int) : ForwardMessagesResult
}
