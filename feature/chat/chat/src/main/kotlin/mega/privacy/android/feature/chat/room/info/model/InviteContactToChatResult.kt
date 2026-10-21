package mega.privacy.android.feature.chat.room.info.model

/**
 * Outcome of inviting contacts to a chat room.
 */
sealed interface InviteContactToChatResult {

    /**
     * More than one contact was added.
     *
     * @property success Number of contacts added.
     */
    data class MultipleContactsAdded(val success: Int) : InviteContactToChatResult

    /**
     * One contact was added.
     */
    data object OnlyOneContactAdded : InviteContactToChatResult

    /**
     * The only failed contact already participates in the chat room.
     */
    data object AlreadyExistsError : InviteContactToChatResult

    /**
     * The only failed contact could not be added for another reason.
     */
    data object GeneralError : InviteContactToChatResult

    /**
     * More than one contact could not be added.
     *
     * @property success Number of contacts added.
     * @property error Number of contacts not added.
     */
    data class SomeAddedSomeNot(val success: Int, val error: Int) : InviteContactToChatResult
}
