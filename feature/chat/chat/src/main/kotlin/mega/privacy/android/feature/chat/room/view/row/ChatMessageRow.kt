package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.profile.SmallProfilePicture
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.feature.chat.components.ChatBubble
import mega.privacy.android.feature.chat.components.ChatMessageContainer
import mega.privacy.android.feature.chat.components.reaction.ReactionsView
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import java.io.File

/**
 * Lays out one message row of the chat room: the avatar of the sender, the message body from
 * [content], the forward button, the reactions and the send error.
 *
 * Every message row type uses this frame and gives only its body. The frame reads from [item]
 * where the row aligns, if it shows the forward button, if it can be selected and if the message
 * was not sent.
 *
 * @param item The message of the row.
 * @param isSelectMode True if the chat room is in select mode. Only a row whose
 * [ChatMessageItem.isSelectable] is true goes to select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message, or null to leave the avatar place
 * empty. The message list decides which row of a block of messages from the same sender draws
 * the avatar. The row ignores it when [ChatMessageItem.showsSenderAvatar] is false.
 * @param callbacks The actions of the row.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message. The message
 * list aligns the avatar to the top while the row scrolls out of the bottom of the list, so that
 * the avatar stays visible.
 * @param content The body of the message. It must use
 * [ChatMessageRowContentScope.messageClickable] on its bubble, so that the user can tap and long
 * press the message.
 */
@Composable
fun ChatMessageRow(
    item: ChatMessageItem,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    modifier: Modifier = Modifier,
    avatarAlignment: Alignment.Vertical = Alignment.Bottom,
    content: @Composable ChatMessageRowContentScope.() -> Unit,
) {
    val rowSelectMode = isSelectMode && item.isSelectable
    val haptic = LocalHapticFeedback.current
    val onLongClick = callbacks.onLongClick
    val contentScope = remember(item, rowSelectMode, onLongClick, callbacks.onNotSentClick) {
        ChatMessageRowContentScope(
            interactionEnabled = !rowSelectMode,
            isNotSent = item.message.isNotSent(),
            onLongClick = onLongClick?.let {
                {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    it(item)
                }
            },
            onNotSentClick = { callbacks.onNotSentClick(item) },
        )
    }
    ChatMessageContainer(
        isMine = item.isShownAsMine,
        modifier = modifier,
        onForwardClick = if (item.showsForwardIcon) {
            { callbacks.onForwardClick(item) }
        } else {
            null
        },
        hasSendError = item.message.isSendError(),
        isSelectMode = rowSelectMode,
        isSelected = rowSelectMode && isSelected,
        onSelectionChanged = { callbacks.onSelectionChanged(item, it) },
        avatar = if (item.showsSenderAvatar) {
            { avatarModifier ->
                senderAvatar?.let { SenderAvatar(avatar = it, modifier = avatarModifier) }
            }
        } else {
            null
        },
        avatarAlignment = avatarAlignment,
        reactions = if (item.reactions.isNotEmpty()) {
            { interactionEnabled ->
                ReactionsView(
                    reactions = item.reactions,
                    isMine = item.isShownAsMine,
                    interactionEnabled = interactionEnabled,
                    onMoreReactionsClick = { callbacks.onMoreReactionsClick(item) },
                    onReactionClick = { callbacks.onReactionClick(item, it) },
                    onReactionLongClick = { callbacks.onReactionLongClick(item, it) },
                )
            }
        } else {
            null
        },
    ) {
        contentScope.content()
    }
}

@Composable
private fun SenderAvatar(
    avatar: ChatSenderAvatar,
    modifier: Modifier,
) {
    SmallProfilePicture(
        imageFile = avatar.imageFilePath?.let(::File),
        name = avatar.name,
        contentDescription = avatar.name,
        avatarColor = avatar.color?.let(::Color) ?: Color.Unspecified,
        modifier = modifier.testTag(CHAT_MESSAGE_ROW_AVATAR_TAG),
    )
}

/**
 * The scope of the body of a [ChatMessageRow]. It gives the body the tap and long press
 * behaviour of the row.
 *
 * @property interactionEnabled False in select mode. Then the body must not react to taps,
 * because a tap selects the row.
 */
@Stable
class ChatMessageRowContentScope internal constructor(
    val interactionEnabled: Boolean,
    private val isNotSent: Boolean,
    private val onLongClick: (() -> Unit)?,
    private val onNotSentClick: () -> Unit,
) {

    /**
     * Makes the element react to a tap and a long press on the message. A long press shows the
     * message actions. A tap or a long press on a message that was not sent shows the options to
     * send it again, instead of [onClick].
     *
     * @param onClick Invoked when the user taps a message that was sent.
     */
    fun Modifier.messageClickable(onClick: () -> Unit): Modifier = when {
        !interactionEnabled -> this
        isNotSent -> combinedClickable(onClick = onNotSentClick, onLongClick = onNotSentClick)
        else -> combinedClickable(onClick = onClick, onLongClick = onLongClick)
    }

    /**
     * Gives a long press on a part of the body that has its own tap action, for example a link
     * in a text, the same result as a long press on the message.
     */
    fun onMessageLongClick() {
        when {
            !interactionEnabled -> Unit
            isNotSent -> onNotSentClick()
            else -> onLongClick?.invoke()
        }
    }
}

@CombinedThemePreviews
@Composable
private fun ChatMessageRowPreview() {
    AndroidThemeForPreviews {
        ChatMessageRow(
            item = ChatMessageItem.UserMessageItem(
                message = TextMessage(
                    chatId = 1L,
                    msgId = 2L,
                    time = 0L,
                    isMine = false,
                    isDeletable = true,
                    isEditable = false,
                    userHandle = 3L,
                    reactions = emptyList(),
                    status = ChatMessageStatus.SEEN,
                    content = "Hello",
                    rowId = 4L,
                    isEdited = false,
                    hasOtherLink = false,
                ),
                reactions = persistentListOf(),
                showsForwardIcon = true,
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
        ) {
            ChatBubble(isMine = false, modifier = Modifier.messageClickable {}) {
                MegaText(
                    text = "Hello",
                    textColor = TextColor.Primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/**
 * Test tag for the avatar of the sender in a message row.
 */
const val CHAT_MESSAGE_ROW_AVATAR_TAG = "chat_message_row:avatar"
