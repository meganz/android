package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.management.AlterParticipantsMessage
import mega.privacy.android.domain.entity.chat.messages.management.ChatLinkRemovedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ManagementMessage
import mega.privacy.android.domain.entity.chat.messages.management.PermissionChangeMessage
import mega.privacy.android.domain.entity.chat.messages.management.TitleChangeMessage
import mega.privacy.android.domain.entity.chat.messages.management.TruncateHistoryMessage
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.room.model.ChatMessageItem

/**
 * Screenshot tests for the rows of the chat room messages that the chat creates for an event.
 */
class ManagementMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ManagementMessageRowParticipantAdded() {
        Row(message = alterParticipants(ChatRoomPermission.Standard, handleOfAction = TARGET_HANDLE))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ManagementMessageRowParticipantLeft() {
        Row(message = alterParticipants(ChatRoomPermission.Removed, handleOfAction = OWNER_HANDLE))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ManagementMessageRowParticipantJoinedWithChatLink() {
        Row(message = alterParticipants(ChatRoomPermission.Standard, handleOfAction = OWNER_HANDLE))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ManagementMessageRowPermissionChangedToHost() {
        Row(
            message = PermissionChangeMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isDeletable = false,
                isEditable = false,
                isMine = false,
                userHandle = OWNER_HANDLE,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = null,
                privilege = ChatRoomPermission.Moderator,
                handleOfAction = TARGET_HANDLE,
            ),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ManagementMessageRowTitleChangedLongTitle() {
        Row(
            message = TitleChangeMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isDeletable = false,
                isEditable = false,
                isMine = false,
                userHandle = OWNER_HANDLE,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = "Planning for the summer release of the new chat room and its rows",
            ),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ManagementMessageRowHistoryCleared() {
        Row(
            message = TruncateHistoryMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isDeletable = false,
                isEditable = false,
                isMine = false,
                userHandle = OWNER_HANDLE,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = null,
            ),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ManagementMessageRowChatLinkRemovedWithReactions() {
        Row(
            message = ChatLinkRemovedMessage(
                chatId = 1L,
                msgId = 2L,
                time = 0L,
                isDeletable = false,
                isEditable = false,
                isMine = false,
                userHandle = OWNER_HANDLE,
                reactions = emptyList(),
                status = ChatMessageStatus.SEEN,
                content = null,
            ),
            reactions = persistentListOf(
                UIReaction(reaction = "👍", count = 2, hasMe = true),
                UIReaction(reaction = "😂", count = 1, hasMe = false),
            ),
        )
    }

    @Composable
    private fun Row(
        message: ManagementMessage,
        reactions: ImmutableList<UIReaction> = persistentListOf(),
    ) {
        AndroidThemeForPreviews {
            ManagementMessageRow(
                item = ChatMessageItem.ManagementMessageItem(
                    message = message,
                    reactions = reactions,
                ),
                ownerName = "Ann Smith",
                targetName = "Bob Jones",
                isSelectMode = false,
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

    private fun alterParticipants(privilege: ChatRoomPermission, handleOfAction: Long) =
        AlterParticipantsMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = false,
            isEditable = false,
            isMine = false,
            userHandle = OWNER_HANDLE,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = null,
            privilege = privilege,
            handleOfAction = handleOfAction,
        )

    private companion object {
        const val OWNER_HANDLE = 1L
        const val TARGET_HANDLE = 2L
    }
}
