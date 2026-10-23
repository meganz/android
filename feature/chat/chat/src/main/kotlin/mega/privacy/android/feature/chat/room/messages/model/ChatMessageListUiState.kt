package mega.privacy.android.feature.chat.room.messages.model

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableSet

/**
 * State of the chat room message list, apart from the paged messages.
 */
@Stable
sealed interface ChatMessageListUiState {

    /**
     * The number of unread messages is not known yet, so the list cannot load its first page.
     */
    data object Loading : ChatMessageListUiState

    /**
     * The list is loading or showing the paged messages.
     *
     * @property unreadCount Number to show in the unread messages header: the messages that were
     * unread when the chat was opened, plus the messages received after that.
     * @property newMessageIds Ids of the messages received since the user last saw the newest
     * message. The list scrolls to them, or shows how many there are when the user reads older
     * messages.
     * @property hasScrolledToUnreadHeader True if the list already scrolled to the unread
     * messages header, so that it does not scroll there again.
     */
    data class Data(
        val unreadCount: Int,
        val newMessageIds: ImmutableSet<Long>,
        val hasScrolledToUnreadHeader: Boolean,
    ) : ChatMessageListUiState
}
