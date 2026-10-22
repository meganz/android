package mega.privacy.android.feature.chat.room.actions.mapper

import mega.privacy.android.domain.entity.chat.messages.ForwardResult
import mega.privacy.android.feature.chat.room.actions.model.ForwardMessagesResult
import javax.inject.Inject

/**
 * Maps the results of forwarding each message to each chat to one [ForwardMessagesResult].
 */
class ForwardMessagesResultMapper @Inject constructor() {

    /**
     * @param results One result for each message and chat.
     * @param messagesCount Number of messages that the user forwarded.
     */
    operator fun invoke(
        results: List<ForwardResult>,
        messagesCount: Int,
    ): ForwardMessagesResult {
        val successes = results.filterIsInstance<ForwardResult.Success>()
        val notAvailableCount = results.count { it is ForwardResult.ErrorNotAvailable }
        val errorCount = notAvailableCount + results.count { it is ForwardResult.GeneralError }
        val chatId = successes.map { it.chatId }.distinct().singleOrNull()

        return when {
            successes.size == results.size ->
                ForwardMessagesResult.AllSucceeded(chatId, messagesCount)

            notAvailableCount == results.size -> ForwardMessagesResult.AllNotAvailable(messagesCount)
            errorCount == results.size -> ForwardMessagesResult.AllFailed(messagesCount)
            successes.size + notAvailableCount == results.size ->
                ForwardMessagesResult.SomeNotAvailable(chatId, notAvailableCount)

            else -> ForwardMessagesResult.SomeFailed(chatId, errorCount)
        }
    }
}
