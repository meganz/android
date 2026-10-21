package mega.privacy.android.feature.chat.room.info.model

/**
 * Toolbar option that the user can select in the chat room.
 */
sealed interface ChatRoomMenuOption {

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
     * Mute the notifications of the chat room.
     */
    data object Mute : ChatRoomMenuOption

    /**
     * Unmute the notifications of the chat room.
     */
    data object Unmute : ChatRoomMenuOption
}
