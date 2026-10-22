package mega.privacy.android.feature.chat.list.model

import androidx.compose.runtime.Stable
import mega.privacy.android.domain.entity.chat.ChatStatus
import mega.privacy.android.domain.entity.chat.MeetingTooltipItem

/**
 * UI state for the chat list screen.
 */
@Stable
sealed interface ChatListUiState {

    /**
     * Chats and meetings are still loading for the first time.
     */
    data object Loading : ChatListUiState

    /**
     * Chats and meetings are loaded.
     *
     * @property chats Content of the Chats tab, already reflecting the active search query.
     * @property meetings Content of the Meetings tab, already reflecting the active search query.
     * @property chatsHaveUnread Whether the Chats tab has any unread chat room, driving its tab
     * badge. Independent of the active search query.
     * @property meetingsHaveUnread Whether the Meetings tab has any unread meeting, driving its tab
     * badge. Independent of the active search query.
     * @property hasAnyContact Whether the user has at least one MEGA contact, driving the call to
     * action offered on the empty Chats tab.
     * @property hasArchivedChats Whether the user has any archived chat, driving the archived
     * chats toolbar action.
     * @property isSearchAvailable Whether there is anything worth searching, driving the search
     * toolbar action. Independent of the active search query.
     * @property chatStatus Presence the user is currently publishing, shown as the toolbar
     * subtitle; null while it is still being resolved.
     * @property isDoNotDisturbEnabled Whether every chat is currently silenced, driving whether the
     * do-not-disturb toolbar action offers to unmute instead of a mute period.
     * @property meetingTooltip Onboarding tooltip still owed to the user on the Meetings tab.
     * @property isOfflineMode Whether the app is offline with Offline Mode on. The list stays
     * readable, but everything that needs the server is withheld.
     */
    data class Data(
        val chats: ChatListTabState,
        val meetings: ChatListTabState,
        val chatsHaveUnread: Boolean,
        val meetingsHaveUnread: Boolean,
        val hasAnyContact: Boolean,
        val hasArchivedChats: Boolean,
        val isSearchAvailable: Boolean,
        val chatStatus: ChatStatus?,
        val isDoNotDisturbEnabled: Boolean,
        val meetingTooltip: MeetingTooltipItem,
        val isOfflineMode: Boolean = false,
    ) : ChatListUiState {

        /**
         * Whether the toolbar actions can be used. Search, open link and do not disturb all need
         * the server, so while offline they stay visible and are shown disabled.
         */
        val areActionsEnabled = !isOfflineMode

        /**
         * Whether actions that need the server are offered: starting a chat or meeting, inviting a
         * contact, and selecting rooms to act on them in bulk.
         */
        val canActOnRooms = !isOfflineMode
    }
}
