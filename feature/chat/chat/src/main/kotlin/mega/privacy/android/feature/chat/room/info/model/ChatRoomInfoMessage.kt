package mega.privacy.android.feature.chat.room.info.model

import mega.privacy.android.domain.entity.chat.ChatPushNotificationMuteOption

/**
 * Outcome of a chat room action that the screen shows to the user once.
 */
sealed interface ChatRoomInfoMessage {

    /**
     * The notifications of the chat room changed.
     *
     * @property option The mute option that was applied.
     */
    data class MuteResult(val option: ChatPushNotificationMuteOption) : ChatRoomInfoMessage

    /**
     * Contacts were invited to the chat room.
     *
     * @property result The outcome of the invitations.
     */
    data class InviteResult(val result: InviteContactToChatResult) : ChatRoomInfoMessage

    /**
     * All the messages of the chat room were deleted.
     */
    data object HistoryCleared : ChatRoomInfoMessage

    /**
     * The messages of the chat room could not be deleted.
     */
    data object ClearHistoryFailed : ChatRoomInfoMessage

    /**
     * The chat room could not be archived.
     */
    data object ArchiveFailed : ChatRoomInfoMessage

    /**
     * The chat room was moved out of the archive.
     */
    data object Unarchived : ChatRoomInfoMessage

    /**
     * The chat room could not be moved out of the archive.
     */
    data object UnarchiveFailed : ChatRoomInfoMessage

    /**
     * The user cannot be in the call of the chat room, because the call has too many
     * participants.
     */
    data object TooManyParticipants : ChatRoomInfoMessage
}
