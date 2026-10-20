package mega.privacy.android.feature.chat.room.attachment.model

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.domain.entity.chat.FileGalleryItem

/**
 * State of the device gallery shown in the chat room attachment sheet.
 *
 * @property items Images and videos of the device, newest first. The list grows while
 * [isLoading] is true.
 * @property isLoading Whether the device gallery is still being read.
 */
@Stable
data class ChatGalleryUiState(
    val items: ImmutableList<FileGalleryItem>,
    val isLoading: Boolean,
)
