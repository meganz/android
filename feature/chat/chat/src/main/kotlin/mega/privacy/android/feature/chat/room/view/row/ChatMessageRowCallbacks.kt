package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Immutable
import mega.privacy.android.feature.chat.room.model.ChatMessageItem

/**
 * The actions that every message row of the chat room sends to the screen. Each callback gets
 * the row item, so that the screen can give the same instance to all the rows.
 *
 * @property onLongClick Invoked when the user long presses the message, to show the message
 * actions. Null if the user cannot act on messages, for example without write permission. Then a
 * long press does nothing.
 * @property onSelectionChanged Invoked with the new selection state when the user taps a
 * selectable row in select mode.
 * @property onForwardClick Invoked when the user taps the forward button of the row.
 * @property onNotSentClick Invoked when the user taps or long presses a message that was not
 * sent, to show the options to send the message again or to delete it.
 * @property onReactionClick Invoked with the emoji when the user taps a reaction of the message.
 * @property onReactionLongClick Invoked with the emoji when the user long presses a reaction of
 * the message, to show who reacted.
 * @property onMoreReactionsClick Invoked when the user taps the button that adds a reaction.
 */
@Immutable
data class ChatMessageRowCallbacks(
    val onLongClick: ((ChatMessageItem) -> Unit)?,
    val onSelectionChanged: (ChatMessageItem, Boolean) -> Unit,
    val onForwardClick: (ChatMessageItem) -> Unit,
    val onNotSentClick: (ChatMessageItem) -> Unit,
    val onReactionClick: (ChatMessageItem, String) -> Unit,
    val onReactionLongClick: (ChatMessageItem, String) -> Unit,
    val onMoreReactionsClick: (ChatMessageItem) -> Unit,
)
