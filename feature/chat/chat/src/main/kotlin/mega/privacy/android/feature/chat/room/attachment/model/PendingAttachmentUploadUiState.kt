package mega.privacy.android.feature.chat.room.attachment.model

/**
 * UI state of the upload of the file of a pending attachment message.
 *
 * @property progress Progress of the compression and the upload from 0 to 1, or null when
 * neither has started.
 */
data class PendingAttachmentUploadUiState(
    val progress: Float?,
)
