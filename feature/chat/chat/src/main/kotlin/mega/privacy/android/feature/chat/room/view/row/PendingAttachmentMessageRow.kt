package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import mega.privacy.android.core.formatter.mapper.DurationInSecondsTextMapper
import mega.privacy.android.domain.entity.chat.messages.PendingFileAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingVoiceClipMessage
import mega.privacy.android.feature.chat.components.message.voiceclip.VoiceClipMessageView
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar

/**
 * Shows a file that the current user attached and that is not sent yet, with the upload progress.
 *
 * A pending message is never sent, so a tap or a long press on the file shows the options to
 * send it again or to delete it.
 *
 * @param item The message of the row.
 * @param message The message of [item], with the file that uploads.
 * @param uploadProgress Upload progress from 0 to 1, or null when the upload has not started.
 * @param showPausedTransfersWarning True to show that the transfers are paused.
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message.
 * @param callbacks The actions of the row.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 */
@Composable
fun PendingFileAttachmentMessageRow(
    item: ChatMessageItem.UserMessageItem,
    message: PendingFileAttachmentMessage,
    uploadProgress: Float?,
    showPausedTransfersWarning: Boolean,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    modifier: Modifier = Modifier,
    avatarAlignment: Alignment.Vertical = Alignment.Bottom,
) {
    FileAttachmentMessageRow(
        item = item,
        message = message,
        preview = message.uriPath.value,
        loadProgress = uploadProgress ?: 0f,
        showPausedTransfersWarning = showPausedTransfersWarning,
        isSelectMode = isSelectMode,
        isSelected = isSelected,
        senderAvatar = senderAvatar,
        callbacks = callbacks,
        modifier = modifier,
        avatarAlignment = avatarAlignment,
        onClick = {},
    )
}

/**
 * Shows a voice clip that the current user recorded and that is not sent yet, with the upload
 * progress. The user cannot play the voice clip until it is sent.
 *
 * A pending message is never sent, so a tap or a long press on the voice clip shows the options
 * to send it again or to delete it.
 *
 * @param item The message of the row.
 * @param message The message of [item], with the voice clip that uploads.
 * @param uploadProgress Upload progress from 0 to 1, or null when the upload has not started.
 * @param showPausedTransfersWarning True to show that the transfers are paused.
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message.
 * @param callbacks The actions of the row.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 */
@Composable
fun PendingVoiceClipMessageRow(
    item: ChatMessageItem.UserMessageItem,
    message: PendingVoiceClipMessage,
    uploadProgress: Float?,
    showPausedTransfersWarning: Boolean,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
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
        val duration = remember(message.duration) {
            message.duration?.let { DurationInSecondsTextMapper()(it) }
        }
        VoiceClipMessageView(
            isMine = item.isShownAsMine,
            timestamp = duration,
            loadProgress = uploadProgress ?: 0f,
            exists = true,
            interactionEnabled = false,
            showPausedTransfersWarning = showPausedTransfersWarning,
            modifier = Modifier.messageClickable {},
        )
    }
}
