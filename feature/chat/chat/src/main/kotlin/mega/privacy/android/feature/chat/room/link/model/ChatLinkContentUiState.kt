package mega.privacy.android.feature.chat.room.link.model

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableMap
import mega.privacy.android.feature.chat.room.model.ChatLinkPreview

/**
 * State of the content of the MEGA links in the text messages of a chat room.
 *
 * @property previews The loaded content of each link, by link. A link that is not in the map has
 * not loaded, or has no content to show.
 */
@Stable
data class ChatLinkContentUiState(
    val previews: ImmutableMap<String, ChatLinkPreview>,
)
