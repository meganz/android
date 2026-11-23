package mega.privacy.android.feature.chat.room.info.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.contacts.UserChatStatus

/**
 * State of the chat room itself: its details, the presence of the other user, its call and the
 * toolbar options.
 */
@Stable
sealed interface ChatRoomInfoUiState {

    /**
     * The chat room is still being opened.
     */
    data object Loading : ChatRoomInfoUiState

    /**
     * The chat room cannot be opened, so the screen shows the reason and closes.
     *
     * @property reason Why the chat room cannot be opened.
     */
    data class Unavailable(val reason: ChatRoomUnavailableReason) : ChatRoomInfoUiState

    /**
     * The opened chat room.
     *
     * @property chatRoom The chat room.
     * @property isJoining True while the user joins the chat room from a chat link.
     * @property isLeaving True while the user leaves the chat room.
     * @property isAnonymousMode True when the user previews the chat room without a session,
     * so that joining requires a log in first.
     * @property isConnected True when the chat room is connected and can be used.
     * @property isOfflineMode True while the chat room is not connected and Offline Mode is
     * enabled. The chat room stays readable, but the toolbar options need the server, so the
     * screen shows [menuOptions] disabled while Back keeps working.
     * @property isNotificationMuted True when the notifications of the chat room are muted.
     * @property participantsCount Number of participants, including the user, for a group.
     * Null for a 1:1 chat room.
     * @property customSubtitleList Names for the subtitle of a group with a custom title.
     * Null when the chat room does not have a custom title.
     * @property userChatStatus Presence of the other user of a 1:1 chat room. Null for a group.
     * @property userLastGreen Minutes since the other user of a 1:1 chat room was last online.
     * Null when the user is online or for a group.
     * @property hasAnyContact True when the user has at least one contact to invite.
     * @property allContactsParticipateInChat True when all the contacts of the user already
     * participate in the group.
     * @property menuOptions Toolbar options of the chat room. While [isOfflineMode] is true,
     * the user cannot select them.
     * @property callInThisChat The call of the chat room. Null when the chat room has no call.
     * @property callsInOtherChats Calls of other chat rooms that are not finished.
     * @property isScheduledMeetingPending True when the scheduled meeting of the chat room has
     * not ended yet.
     * @property scheduledMeetingId Id of the scheduled meeting of the chat room. Null when the
     * chat room has no scheduled meeting.
     * @property isParticipatingWithAnotherClient True when the user is in the call of the chat
     * room from another device.
     * @property isOneToOneCallBeingEnded True when the call of a 1:1 chat room is ending.
     * @property messageEvent Outcome of an action to show once.
     * @property closeEvent Closes the chat room, for example after it is archived.
     * @property openCallEvent Opens the meeting screen for a call that the user started or
     * answered.
     * @property openWaitingRoomEvent Opens the waiting room, because only a host can start or
     * join the meeting directly.
     * @property paywallEvent Opens the paywall instead of a call, because the account is over
     * its storage quota and is blocked.
     * @property microphonePermissionDeniedEvent Shows that a call cannot start because the user
     * denied the microphone permission.
     * @property requestCallPermissionsEvent Requests the call permissions for the call action
     * that the user selected.
     */
    data class Data(
        val chatRoom: ChatRoom,
        val isJoining: Boolean,
        val isLeaving: Boolean,
        val isAnonymousMode: Boolean,
        val isConnected: Boolean,
        val isOfflineMode: Boolean,
        val isNotificationMuted: Boolean,
        val participantsCount: Long?,
        val customSubtitleList: ImmutableList<String>?,
        val userChatStatus: UserChatStatus?,
        val userLastGreen: Int?,
        val hasAnyContact: Boolean,
        val allContactsParticipateInChat: Boolean,
        val menuOptions: ImmutableList<ChatRoomMenuOption>,
        val callInThisChat: ChatCall?,
        val callsInOtherChats: ImmutableList<ChatCall>,
        val isScheduledMeetingPending: Boolean,
        val scheduledMeetingId: Long?,
        val isParticipatingWithAnotherClient: Boolean,
        val isOneToOneCallBeingEnded: Boolean,
        val messageEvent: StateEventWithContent<ChatRoomInfoMessage>,
        val closeEvent: StateEvent,
        val openCallEvent: StateEventWithContent<CallToOpen>,
        val openWaitingRoomEvent: StateEvent,
        val paywallEvent: StateEvent,
        val microphonePermissionDeniedEvent: StateEvent,
        val requestCallPermissionsEvent: StateEvent,
    ) : ChatRoomInfoUiState
}

/**
 * Reason why a chat room cannot be opened.
 */
enum class ChatRoomUnavailableReason {
    /**
     * The chat link does not point to an existing chat room.
     */
    InvalidChatLink,

    /**
     * The chat link could not be opened for another reason.
     */
    ChatLinkError,

    /**
     * The chat room does not exist.
     */
    ChatRoomNotFound,
}
