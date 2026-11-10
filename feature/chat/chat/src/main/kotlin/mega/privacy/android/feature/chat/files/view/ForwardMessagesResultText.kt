package mega.privacy.android.feature.chat.files.view

import android.content.res.Resources
import mega.privacy.android.feature.chat.files.model.ForwardMessagesResult
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Text of the snackbar that tells the user the result of forwarding messages.
 *
 * @param resources Resources of the text.
 * @param result Result of forwarding the messages.
 */
fun forwardMessagesResultText(resources: Resources, result: ForwardMessagesResult): String =
    when (result) {
        is ForwardMessagesResult.AllSucceeded -> resources.getQuantityString(
            sharedR.plurals.messages_forwarded_success_plural,
            result.messagesCount,
        )

        is ForwardMessagesResult.AllNotAvailable -> resources.getQuantityString(
            sharedR.plurals.messages_forwarded_error_not_available,
            result.messagesCount,
        )

        is ForwardMessagesResult.SomeNotAvailable -> resources.getQuantityString(
            sharedR.plurals.messages_forwarded_error_not_available,
            result.failuresCount,
        )

        is ForwardMessagesResult.AllFailed -> resources.getQuantityString(
            sharedR.plurals.messages_forwarded_partial_error,
            result.messagesCount,
            result.messagesCount,
        )

        is ForwardMessagesResult.SomeFailed -> resources.getQuantityString(
            sharedR.plurals.messages_forwarded_partial_error,
            result.failuresCount,
            result.failuresCount,
        )
    }

/**
 * Id of the chat that the snackbar can open, because all the forwarded messages went to it.
 */
internal val ForwardMessagesResult.receivingChatId: Long?
    get() = when (this) {
        is ForwardMessagesResult.AllSucceeded -> chatId
        is ForwardMessagesResult.SomeNotAvailable -> chatId
        is ForwardMessagesResult.SomeFailed -> chatId
        is ForwardMessagesResult.AllNotAvailable, is ForwardMessagesResult.AllFailed -> null
    }
