package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.feature.chat.components.ChatBubble
import mega.privacy.android.feature.chat.components.message.text.MessageText
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar

/**
 * Shows a text message with its chat format. The user can tap the links in the text.
 *
 * A tap on a link opens the link as a URI, so that the deep-link handler of the app gets the
 * links that the app can open, for example an autoplay link.
 *
 * @param item The message of the row.
 * @param message The text message of [item].
 * @param links The links in the text of [message]. Only these parts of the text react to a tap.
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message, or null to leave the avatar place
 * empty.
 * @param callbacks The actions of the row.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 * @param richLinkPrompt Content to show below the text in the bubble, for example
 * [EnableRichLinkPrompt], or null to show only the text.
 */
@Composable
fun TextMessageRow(
    item: ChatMessageItem.UserMessageItem,
    message: TextMessage,
    links: ImmutableList<String>,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    modifier: Modifier = Modifier,
    avatarAlignment: Alignment.Vertical = Alignment.Bottom,
    richLinkPrompt: (@Composable () -> Unit)? = null,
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
        MessageTextBubble(
            isMine = message.isMine,
            isNotSent = message.isNotSent(),
            text = message.content,
            isEdited = message.isEdited,
            links = links,
            onLinkClick = { it },
            subContent = richLinkPrompt,
        )
    }
}

/**
 * The bubble of a message that shows the text of the message, with optional content below it.
 *
 * The links in the text react to a tap only when the message was sent. On a message that was not
 * sent, a tap goes to the bubble, so that the user gets the options to send the message again.
 *
 * @param isMine True if the current user sent the message.
 * @param isNotSent True if the message was not sent.
 * @param text The text of the message, with its format tags.
 * @param isEdited True if the message was edited.
 * @param links The links in [text].
 * @param onLinkClick Invoked with the link that the user tapped. Returns the link to open as a
 * URI, or null if the callback already opened the link in the app.
 * @param subContent Content to show below the text, or null.
 */
@Composable
internal fun ChatMessageRowContentScope.MessageTextBubble(
    isMine: Boolean,
    isNotSent: Boolean,
    text: String,
    isEdited: Boolean,
    links: ImmutableList<String>,
    onLinkClick: (String) -> String?,
    subContent: (@Composable () -> Unit)?,
) {
    ChatBubble(
        isMine = isMine,
        modifier = Modifier.messageClickable {},
        subContent = subContent,
    ) {
        MessageText(
            message = text,
            isEdited = isEdited,
            links = links,
            interactionEnabled = interactionEnabled && !isNotSent,
            onLinkClicked = onLinkClick,
            onLongClick = { onMessageLongClick() },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@CombinedThemePreviews
@Composable
private fun TextMessageRowPreview() {
    AndroidThemeForPreviews {
        val message = TextMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isMine = false,
            isDeletable = true,
            isEditable = false,
            userHandle = 3L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = "*Hello* see www.mega.io",
            rowId = 4L,
            isEdited = true,
            hasOtherLink = true,
        )
        TextMessageRow(
            item = ChatMessageItem.UserMessageItem(
                message = message,
                reactions = persistentListOf(),
                showsForwardIcon = false,
            ),
            message = message,
            links = persistentListOf("www.mega.io"),
            isSelectMode = false,
            isSelected = false,
            senderAvatar = ChatSenderAvatar(name = "Ann", imageFilePath = null, color = null),
            callbacks = ChatMessageRowCallbacks(
                onLongClick = {},
                onSelectionChanged = { _, _ -> },
                onForwardClick = {},
                onNotSentClick = {},
                onReactionClick = { _, _ -> },
                onReactionLongClick = { _, _ -> },
                onMoreReactionsClick = {},
            ),
        )
    }
}
