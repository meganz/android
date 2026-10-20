package mega.privacy.android.feature.chat.room.info.model

/**
 * Toolbar option that the user can select in the chat room.
 */
sealed interface ChatRoomMenuOption {

    /**
     * Start an audio call.
     *
     * @property enabled False when the call cannot start now, for example because the chat
     * room already has a call.
     */
    data class AudioCall(val enabled: Boolean) : ChatRoomMenuOption

    /**
     * Start a video call.
     *
     * @property enabled False when the chat room already has a call.
     */
    data class VideoCall(val enabled: Boolean) : ChatRoomMenuOption

    /**
     * Invite contacts to the group.
     */
    data object AddParticipants : ChatRoomMenuOption

    /**
     * Open the group or contact info.
     */
    data object Info : ChatRoomMenuOption

    /**
     * Delete all the messages of the chat room.
     */
    data object ClearHistory : ChatRoomMenuOption

    /**
     * Move the chat room to the archive.
     */
    data object Archive : ChatRoomMenuOption

    /**
     * Move the chat room out of the archive.
     */
    data object Unarchive : ChatRoomMenuOption

    /**
     * End the call of the chat room for all the participants.
     */
    data object EndCallForAll : ChatRoomMenuOption

    /**
     * Mute the notifications of the chat room.
     */
    data object Mute : ChatRoomMenuOption

    /**
     * Unmute the notifications of the chat room.
     */
    data object Unmute : ChatRoomMenuOption
}
