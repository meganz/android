package mega.privacy.android.feature.chat.room.view.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingFileAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingVoiceClipMessage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.chat.messages.management.AlterParticipantsMessage
import mega.privacy.android.domain.entity.chat.messages.management.CallMessage
import mega.privacy.android.domain.entity.chat.messages.management.PermissionChangeMessage
import mega.privacy.android.domain.entity.chat.messages.management.PrivateModeSetMessage
import mega.privacy.android.domain.entity.chat.messages.management.RetentionTimeUpdatedMessage
import mega.privacy.android.domain.entity.chat.messages.management.ScheduledMeetingUpdatedMessage
import mega.privacy.android.domain.entity.chat.messages.meta.GiphyMessage
import mega.privacy.android.domain.entity.chat.messages.meta.LocationMessage
import mega.privacy.android.domain.entity.chat.messages.meta.RichPreviewMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextLinkMessage
import mega.privacy.android.domain.entity.chat.messages.normal.TextMessage
import mega.privacy.android.feature.chat.room.model.ChatListItem
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.feature.chat.room.model.InvalidMessageReason
import mega.privacy.android.feature.chat.room.view.row.CallMessageRow
import mega.privacy.android.feature.chat.room.view.row.ChatMessageHeaderRow
import mega.privacy.android.feature.chat.room.view.row.ChatMessageRowCallbacks
import mega.privacy.android.feature.chat.room.view.row.ChatSettingMessageRow
import mega.privacy.android.feature.chat.room.view.row.FirstMessageHeaderRow
import mega.privacy.android.feature.chat.room.view.row.GiphyMessageRow
import mega.privacy.android.feature.chat.room.view.row.InvalidMessageRow
import mega.privacy.android.feature.chat.room.view.row.LocationMessageRow
import mega.privacy.android.feature.chat.room.view.row.ManagementMessageRow
import mega.privacy.android.feature.chat.room.view.row.NodeAttachmentMessageRow
import mega.privacy.android.feature.chat.room.view.row.PendingFileAttachmentMessageRow
import mega.privacy.android.feature.chat.room.view.row.PendingVoiceClipMessageRow
import mega.privacy.android.feature.chat.room.view.row.RichPreviewMessageRow
import mega.privacy.android.feature.chat.room.view.row.TextLinkMessageRow
import mega.privacy.android.feature.chat.room.view.row.TextMessageRow
import mega.privacy.android.feature.chat.room.view.row.VoiceClipMessageRow

/**
 * The chat room data that the rows of the message list show.
 *
 * @property title Title of the chat, which the first message header shows. Null to show no title.
 * @property firstMessageSubtitle Text below the title in the first message header, for example
 * the date and time of a scheduled meeting. Null to show no subtitle.
 * @property isNoteToSelf True if the chat is the note to self chat of the user.
 * @property isOneToOneChat True if the chat is a one-to-one chat. A group chat or a meeting shows
 * the group call texts.
 * @property areTransfersPaused True if the transfers are paused, so that the pending attachments
 * show a warning.
 */
@Immutable
data class ChatMessageListChat(
    val title: String?,
    val firstMessageSubtitle: String?,
    val isNoteToSelf: Boolean,
    val isOneToOneChat: Boolean,
    val areTransfersPaused: Boolean,
)

/**
 * Shows one row of the chat room message list: a header or a message, with the row layout of its
 * type.
 *
 * A message that has no row layout yet, for example a contact attachment, shows the text of an
 * unrecognised message.
 *
 * @param item The row to show.
 * @param drawsSenderAvatar True if the row draws the avatar of the sender, because it is the
 * newest message of a block of messages from the same sender.
 * @param unreadCount Number of unread messages, which the unread messages header shows.
 * @param chat The chat room data that the rows show.
 * @param texts The texts that the caller supplies.
 * @param isSelectMode True if the message list is in select mode.
 * @param isSelected True if the user selected the message of the row.
 * @param source Gives the data that loads for one message or one user.
 * @param callbacks The actions of every message row.
 * @param actions The actions that are specific to one type of message.
 * @param modifier [Modifier]
 */
@Composable
fun ChatListItemRow(
    item: ChatListItem,
    drawsSenderAvatar: Boolean,
    unreadCount: Int,
    chat: ChatMessageListChat,
    texts: ChatMessageListTexts,
    isSelectMode: Boolean,
    isSelected: Boolean,
    source: ChatMessageRowSource,
    callbacks: ChatMessageRowCallbacks,
    actions: ChatMessageRowActions,
    modifier: Modifier = Modifier,
) {
    when (item) {
        is ChatListItem.MessageHeaderItem -> ChatMessageHeaderRow(
            item = item,
            unreadCount = unreadCount,
            senderName = item.senderHandle?.let { source.userName(it) },
            modifier = modifier,
        )

        ChatListItem.FirstMessageHeaderItem -> FirstMessageHeaderRow(
            isNoteToSelf = chat.isNoteToSelf,
            title = chat.title,
            subtitle = chat.firstMessageSubtitle,
            modifier = modifier,
        )

        is ChatMessageItem -> ChatMessageItemRow(
            item = item,
            senderAvatar = if (drawsSenderAvatar) source.senderAvatar(item.senderHandle) else null,
            chat = chat,
            texts = texts,
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            source = source,
            callbacks = callbacks,
            actions = actions,
            modifier = modifier,
        )
    }
}

@Composable
private fun ChatMessageItemRow(
    item: ChatMessageItem,
    senderAvatar: ChatSenderAvatar?,
    chat: ChatMessageListChat,
    texts: ChatMessageListTexts,
    isSelectMode: Boolean,
    isSelected: Boolean,
    source: ChatMessageRowSource,
    callbacks: ChatMessageRowCallbacks,
    actions: ChatMessageRowActions,
    modifier: Modifier,
) {
    when (item) {
        is ChatMessageItem.UserMessageItem -> UserMessageRow(
            item = item,
            senderAvatar = senderAvatar,
            chat = chat,
            texts = texts,
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            source = source,
            callbacks = callbacks,
            actions = actions,
            modifier = modifier,
        )

        is ChatMessageItem.InvalidMessageItem -> InvalidMessageRow(
            item = item,
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            senderAvatar = senderAvatar,
            callbacks = callbacks,
            modifier = modifier,
        )

        is ChatMessageItem.ManagementMessageItem -> ManagementRow(
            item = item,
            chat = chat,
            texts = texts,
            isSelectMode = isSelectMode,
            source = source,
            callbacks = callbacks,
            modifier = modifier,
        )
    }
}

@Composable
private fun UserMessageRow(
    item: ChatMessageItem.UserMessageItem,
    senderAvatar: ChatSenderAvatar?,
    chat: ChatMessageListChat,
    texts: ChatMessageListTexts,
    isSelectMode: Boolean,
    isSelected: Boolean,
    source: ChatMessageRowSource,
    callbacks: ChatMessageRowCallbacks,
    actions: ChatMessageRowActions,
    modifier: Modifier,
) {
    when (val message = item.message) {
        is TextMessage -> TextMessageRow(
            item = item,
            message = message,
            links = source.links(message.content),
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            senderAvatar = senderAvatar,
            callbacks = callbacks,
            modifier = modifier,
        )

        is TextLinkMessage -> TextLinkMessageRow(
            item = item,
            message = message,
            links = source.links(message.content),
            previews = source.linkPreviews(message),
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            senderAvatar = senderAvatar,
            callbacks = callbacks,
            onNavigate = actions.onNavigate,
            onContactLinkClick = actions.onContactLinkClick,
            modifier = modifier,
        )

        is RichPreviewMessage -> RichPreviewMessageRow(
            item = item,
            message = message,
            links = source.links(message.content),
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            senderAvatar = senderAvatar,
            callbacks = callbacks,
            modifier = modifier,
        )

        is GiphyMessage -> GiphyMessageRow(
            item = item,
            message = message,
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            senderAvatar = senderAvatar,
            callbacks = callbacks,
            onGiphyClick = actions.onGiphyClick,
            modifier = modifier,
        )

        is LocationMessage -> LocationMessageRow(
            item = item,
            message = message,
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            senderAvatar = senderAvatar,
            callbacks = callbacks,
            modifier = modifier,
        )

        is NodeAttachmentMessage -> NodeAttachmentMessageRow(
            item = item,
            message = message,
            previewPath = source.previewPath(message),
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            senderAvatar = senderAvatar,
            callbacks = callbacks,
            onFileClick = actions.onFileClick,
            modifier = modifier,
        )

        is VoiceClipMessage -> VoiceClipRow(
            item = item,
            message = message,
            senderAvatar = senderAvatar,
            texts = texts,
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            source = source,
            callbacks = callbacks,
            actions = actions,
            modifier = modifier,
        )

        is PendingFileAttachmentMessage -> PendingFileAttachmentMessageRow(
            item = item,
            message = message,
            uploadProgress = source.uploadProgress(message),
            showPausedTransfersWarning = chat.areTransfersPaused,
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            senderAvatar = senderAvatar,
            callbacks = callbacks,
            modifier = modifier,
        )

        is PendingVoiceClipMessage -> PendingVoiceClipMessageRow(
            item = item,
            message = message,
            uploadProgress = source.uploadProgress(message),
            showPausedTransfersWarning = chat.areTransfersPaused,
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            senderAvatar = senderAvatar,
            callbacks = callbacks,
            modifier = modifier,
        )

        else -> InvalidMessageRow(
            item = ChatMessageItem.InvalidMessageItem(
                message = message,
                reactions = item.reactions,
                reason = InvalidMessageReason.Unrecognised,
            ),
            isSelectMode = isSelectMode,
            isSelected = isSelected,
            senderAvatar = senderAvatar,
            callbacks = callbacks,
            modifier = modifier,
        )
    }
}

@Composable
private fun VoiceClipRow(
    item: ChatMessageItem.UserMessageItem,
    message: VoiceClipMessage,
    senderAvatar: ChatSenderAvatar?,
    texts: ChatMessageListTexts,
    isSelectMode: Boolean,
    isSelected: Boolean,
    source: ChatMessageRowSource,
    callbacks: ChatMessageRowCallbacks,
    actions: ChatMessageRowActions,
    modifier: Modifier,
) {
    val snackbarHostState = LocalSnackBarHostState.current
    val coroutineScope = rememberCoroutineScope()
    VoiceClipMessageRow(
        item = item,
        message = message,
        voiceClip = source.voiceClip(message),
        isSelectMode = isSelectMode,
        isSelected = isSelected,
        senderAvatar = senderAvatar,
        callbacks = callbacks,
        onShown = { actions.onVoiceClipShown(message) },
        onPlayOrPauseClick = { actions.onVoiceClipPlayOrPauseClick(message) },
        onSeek = { actions.onVoiceClipSeek(message, it) },
        onUnavailableClick = {
            coroutineScope.launch {
                snackbarHostState?.showAutoDurationSnackbar(texts.voiceClipUnavailable)
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun ManagementRow(
    item: ChatMessageItem.ManagementMessageItem,
    chat: ChatMessageListChat,
    texts: ChatMessageListTexts,
    isSelectMode: Boolean,
    source: ChatMessageRowSource,
    callbacks: ChatMessageRowCallbacks,
    modifier: Modifier,
) {
    when (val message = item.message) {
        is CallMessage -> CallMessageRow(
            item = item,
            isOneToOneChat = chat.isOneToOneChat,
            isSelectMode = isSelectMode,
            callbacks = callbacks,
            modifier = modifier,
        )

        is PrivateModeSetMessage,
        is RetentionTimeUpdatedMessage,
        is ScheduledMeetingUpdatedMessage,
            -> ChatSettingMessageRow(
            item = item,
            ownerName = source.userName(message.userHandle),
            isSelectMode = isSelectMode,
            callbacks = callbacks,
            modifier = modifier,
        )

        else -> {
            val targetHandle = when (message) {
                is AlterParticipantsMessage -> message.handleOfAction
                is PermissionChangeMessage -> message.handleOfAction
                else -> null
            }
            ManagementMessageRow(
                item = item,
                ownerName = source.userName(message.userHandle),
                targetName = targetHandle?.let { source.userName(it) },
                isSelectMode = isSelectMode,
                callbacks = callbacks,
                modifier = modifier,
            )
        }
    }
}
