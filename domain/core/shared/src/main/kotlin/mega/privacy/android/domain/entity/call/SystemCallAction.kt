package mega.privacy.android.domain.entity.call

/**
 * Request from the system to change a call that is registered with the system call integration.
 * The request comes from the system call UI, a Bluetooth device or a wearable device.
 */
sealed interface SystemCallAction {

    /**
     * The chat of the call.
     */
    val chatId: Long

    /**
     * The system asks to answer the incoming call.
     *
     * @property isVideo True if the system answers the call as a video call, false if it answers
     * the call as an audio call. The system can answer with a call type that is different from the
     * call type at registration.
     */
    data class Answer(override val chatId: Long, val isVideo: Boolean) : SystemCallAction

    /**
     * The system asks to end the call, or to reject the incoming call.
     */
    data class Disconnect(override val chatId: Long) : SystemCallAction

    /**
     * The system asks to resume the call that is on hold.
     */
    data class SetActive(override val chatId: Long) : SystemCallAction

    /**
     * The system asks to put the call on hold, for example because the user answers another call.
     */
    data class SetInactive(override val chatId: Long) : SystemCallAction

    /**
     * The system asks to mute or unmute the microphone of the local user.
     *
     * @property isMuted True if the microphone must be muted, false if it must be unmuted.
     */
    data class Mute(override val chatId: Long, val isMuted: Boolean) : SystemCallAction
}
