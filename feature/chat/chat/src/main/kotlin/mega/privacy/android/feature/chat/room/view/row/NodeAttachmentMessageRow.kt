package mega.privacy.android.feature.chat.room.view.row

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.core.formatter.mapper.DurationInSecondsTextMapper
import mega.privacy.android.domain.entity.chat.messages.AttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.feature.chat.components.message.file.FileMessageView
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import java.io.File

/**
 * Shows a file that a participant attached to the chat: the preview of the file, or the file
 * type icon, the name and the size.
 *
 * A tap on the file invokes [onFileClick], also when the file does not exist any more, because
 * the action that opens the file must tell the user that the file is not available.
 *
 * @param item The message of the row.
 * @param message The message of [item], with the attached file.
 * @param previewPath Path of the local preview image of the file, or null when the file has no
 * preview or the preview is not loaded yet.
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message, or null to leave the avatar place
 * empty.
 * @param callbacks The actions of the row.
 * @param onFileClick Invoked with [message] when the user taps the file, to open the file.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 */
@Composable
fun NodeAttachmentMessageRow(
    item: ChatMessageItem.UserMessageItem,
    message: NodeAttachmentMessage,
    previewPath: String?,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    onFileClick: (NodeAttachmentMessage) -> Unit,
    modifier: Modifier = Modifier,
    avatarAlignment: Alignment.Vertical = Alignment.Bottom,
) {
    FileAttachmentMessageRow(
        item = item,
        message = message,
        preview = previewPath?.let(::File),
        loadProgress = null,
        showPausedTransfersWarning = false,
        isSelectMode = isSelectMode,
        isSelected = isSelected,
        senderAvatar = senderAvatar,
        callbacks = callbacks,
        modifier = modifier,
        avatarAlignment = avatarAlignment,
        onClick = { onFileClick(message) },
    )
}

/**
 * Shows a file attachment, sent or still uploading, in the row frame.
 *
 * @param item The message of the row.
 * @param message The message of [item], with the name, the size, the type and the duration of
 * the file.
 * @param preview Coil model of the preview image, or null when there is no preview.
 * @param loadProgress Load progress from 0 to 1, or null when the file is loaded.
 * @param showPausedTransfersWarning True to show that the transfers are paused.
 * @param isSelectMode True if the chat room is in select mode.
 * @param isSelected True if the user selected the message.
 * @param senderAvatar The avatar to draw next to the message.
 * @param callbacks The actions of the row.
 * @param onClick Invoked when the user taps a file that was sent.
 * @param modifier [Modifier]
 * @param avatarAlignment Vertical alignment of [senderAvatar] next to the message.
 */
@Composable
internal fun FileAttachmentMessageRow(
    item: ChatMessageItem,
    message: AttachmentMessage,
    preview: Any?,
    loadProgress: Float?,
    showPausedTransfersWarning: Boolean,
    isSelectMode: Boolean,
    isSelected: Boolean,
    senderAvatar: ChatSenderAvatar?,
    callbacks: ChatMessageRowCallbacks,
    onClick: () -> Unit,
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
        val context = LocalContext.current
        val fileSize = remember(message.fileSize) { formatFileSize(message.fileSize, context) }
        val duration = remember(message.duration) {
            message.duration?.let { DurationInSecondsTextMapper()(it) }
        }
        val fileTypeResId = remember(message.fileType.extension) {
            FileTypeIconMapper()(message.fileType.extension)
        }
        FileMessageView(
            isMine = item.isShownAsMine,
            fileTypeResId = fileTypeResId,
            preview = preview,
            duration = duration,
            loadProgress = loadProgress,
            fileName = message.fileName,
            fileSize = fileSize,
            showPausedTransfersWarning = showPausedTransfersWarning,
            modifier = Modifier.messageClickable(onClick),
        )
    }
}
