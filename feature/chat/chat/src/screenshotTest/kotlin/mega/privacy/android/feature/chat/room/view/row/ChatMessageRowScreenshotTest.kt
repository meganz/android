package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.management.TitleChangeMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.feature.chat.components.ChatBubble
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar

/**
 * Screenshot tests for the frame of a chat room message row.
 */
class ChatMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageRowOtherWithAvatar() {
        Row(item = userItem(isMine = false), senderAvatar = senderAvatar)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageRowOtherWithoutAvatar() {
        Row(item = userItem(isMine = false), senderAvatar = null)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageRowOtherAvatarAlignedTop() {
        Row(
            item = userItem(isMine = false),
            senderAvatar = senderAvatar,
            avatarAlignment = Alignment.Top,
            text = LONG_TEXT,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageRowMine() {
        Row(item = userItem(isMine = true), senderAvatar = senderAvatar)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageRowMineWithoutForward() {
        Row(item = userItem(isMine = true, showsForwardIcon = false), senderAvatar = null)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageRowMineSendError() {
        Row(
            item = userItem(isMine = true, status = ChatMessageStatus.SERVER_REJECTED),
            senderAvatar = null,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageRowOtherWithReactions() {
        Row(item = userItem(isMine = false, reactions = reactions), senderAvatar = senderAvatar)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageRowMineWithReactions() {
        Row(item = userItem(isMine = true, reactions = reactions), senderAvatar = null)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageRowSelectModeSelected() {
        Row(
            item = userItem(isMine = false),
            senderAvatar = senderAvatar,
            isSelectMode = true,
            isSelected = true,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageRowSelectModeNotSelected() {
        Row(
            item = userItem(isMine = true),
            senderAvatar = null,
            isSelectMode = true,
            isSelected = false,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatMessageRowNotSelectableInSelectMode() {
        Row(item = managementItem, senderAvatar = null, isSelectMode = true)
    }

    @Composable
    private fun Row(
        item: ChatMessageItem,
        senderAvatar: ChatSenderAvatar?,
        isSelectMode: Boolean = false,
        isSelected: Boolean = false,
        avatarAlignment: Alignment.Vertical = Alignment.Bottom,
        text: String = "Short message",
    ) {
        AndroidThemeForPreviews {
            ChatMessageRow(
                item = item,
                isSelectMode = isSelectMode,
                isSelected = isSelected,
                senderAvatar = senderAvatar,
                callbacks = callbacks,
                avatarAlignment = avatarAlignment,
            ) {
                ChatBubble(isMine = item.isShownAsMine, modifier = Modifier.messageClickable {}) {
                    MegaText(
                        text = text,
                        textColor = if (item.isShownAsMine) TextColor.Inverse else TextColor.Primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }

    private fun userItem(
        isMine: Boolean,
        status: ChatMessageStatus = ChatMessageStatus.SEEN,
        showsForwardIcon: Boolean = true,
        reactions: List<UIReaction> = emptyList(),
    ) = ChatMessageItem.UserMessageItem(
        message = TextMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isMine = isMine,
            isDeletable = true,
            isEditable = true,
            userHandle = 3L,
            reactions = emptyList(),
            status = status,
            content = "Short message",
            rowId = 4L,
            isEdited = false,
            hasOtherLink = false,
        ),
        reactions = reactions.toImmutableList(),
        showsForwardIcon = showsForwardIcon,
    )

    private val managementItem = ChatMessageItem.ManagementMessageItem(
        message = TitleChangeMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = false,
            isEditable = false,
            isMine = false,
            userHandle = 3L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = "New title",
        ),
        reactions = persistentListOf(),
    )

    private val senderAvatar = ChatSenderAvatar(
        name = "Ann",
        imageFilePath = null,
        color = 0xFF00ACC1.toInt(),
    )

    private val reactions = listOf(
        UIReaction(reaction = "👍", count = 2, hasMe = true),
        UIReaction(reaction = "😂", count = 1, hasMe = false),
    )

    private val callbacks = ChatMessageRowCallbacks(
        onLongClick = {},
        onSelectionChanged = { _, _ -> },
        onForwardClick = {},
        onNotSentClick = {},
        onReactionClick = { _, _ -> },
        onReactionLongClick = { _, _ -> },
        onMoreReactionsClick = {},
    )

    private companion object {
        const val LONG_TEXT = "Krakatoa is a caldera in the Sunda Strait between the islands " +
                "of Java and Sumatra in Indonesia. The volcano erupted in 1883 and the sound " +
                "was heard thousands of kilometres away."
    }
}
