package mega.privacy.android.feature.chat.room.attachment.model

/**
 * UI state of the preview of the file of a node attachment message.
 *
 * @property previewPath Path of the local preview image, or null when the file has no preview or
 * the preview is not loaded yet.
 */
data class NodeAttachmentPreviewUiState(
    val previewPath: String?,
)
