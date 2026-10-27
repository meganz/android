package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.invalid.UnrecognizableInvalidMessage
import mega.privacy.android.feature.chat.components.ChatErrorBubble
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.model.InvalidMessageReason
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shows a message that the app cannot show as an error text that tells why.
 *
 * The body does not react to a tap or a long press, because the message has no content to open.
 * The user can still select the row in select mode.
 *
 * @param item The message of the row.
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message, or null to leave the avatar place
 * empty.
 * @param callbacks The actions of the row.
 * @param signatureInvalidText Text for [InvalidMessageReason.SignatureInvalid].
 * @param formatInvalidText Text for [InvalidMessageReason.FormatInvalid].
 * @param metaInvalidText Text for [InvalidMessageReason.MetaInvalid].
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 */
@Composable
fun InvalidMessageRow(
    item: ChatMessageItem.InvalidMessageItem,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    signatureInvalidText: String,
    formatInvalidText: String,
    metaInvalidText: String,
    modifier: Modifier = Modifier,
    avatarAlignment: Alignment.Vertical = Alignment.Bottom,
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
        ChatErrorBubble(
            errorText = when (item.reason) {
                InvalidMessageReason.SignatureInvalid -> signatureInvalidText
                InvalidMessageReason.FormatInvalid -> formatInvalidText
                InvalidMessageReason.MetaInvalid -> metaInvalidText
                InvalidMessageReason.Unrecognised ->
                    stringResource(sharedR.string.error_message_unrecognizable)
            },
        )
    }
}

@CombinedThemePreviews
@Composable
private fun InvalidMessageRowPreview() {
    AndroidThemeForPreviews {
        InvalidMessageRow(
            item = ChatMessageItem.InvalidMessageItem(
                message = UnrecognizableInvalidMessage(
                    chatId = 1L,
                    msgId = 2L,
                    time = 0L,
                    isDeletable = false,
                    isEditable = false,
                    isMine = false,
                    userHandle = 3L,
                    reactions = emptyList(),
                    status = ChatMessageStatus.SEEN,
                    content = null,
                ),
                reactions = persistentListOf(),
                reason = InvalidMessageReason.Unrecognised,
            ),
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
            signatureInvalidText = "Invalid message signature",
            formatInvalidText = "Invalid message format",
            metaInvalidText = "Message contains invalid metadata",
        )
    }
}
