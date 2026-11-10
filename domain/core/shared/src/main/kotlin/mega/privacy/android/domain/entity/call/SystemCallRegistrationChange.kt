package mega.privacy.android.domain.entity.call

/**
 * Change to the registration of a call with the system call integration. The change comes from
 * the state of the chat call, and each change maps to one function of the system call
 * integration.
 */
sealed interface SystemCallRegistrationChange {

    /**
     * The chat of the call.
     */
    val chatId: Long

    /**
     * Registers the call with the system.
     *
     * @property direction The direction of the call.
     * @property isVideo True if the call starts with video, false if it is an audio call.
     */
    data class Register(
        override val chatId: Long,
        val direction: SystemCallDirection,
        val isVideo: Boolean,
    ) : SystemCallRegistrationChange

    /**
     * The local user answered the incoming call.
     *
     * @property isVideo True if the local user answered with video, false if with audio only.
     */
    data class Answer(
        override val chatId: Long,
        val isVideo: Boolean,
    ) : SystemCallRegistrationChange

    /**
     * The call is active.
     */
    data class SetActive(override val chatId: Long) : SystemCallRegistrationChange

    /**
     * The call is on hold.
     */
    data class SetInactive(override val chatId: Long) : SystemCallRegistrationChange

    /**
     * The call ended, and the registration must be removed.
     *
     * @property reason The reason that the call ended.
     */
    data class Disconnect(
        override val chatId: Long,
        val reason: SystemCallDisconnectReason,
    ) : SystemCallRegistrationChange
}
