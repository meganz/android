package mega.privacy.android.data.gateway.call

/**
 * Receives the requests of the system for a call that [SystemCallGateway] added.
 *
 * Each function must return immediately, because the system disconnects the call if the app does
 * not reply to a request in 5 seconds.
 */
internal interface SystemCallListener {

    /**
     * The system answers the incoming call.
     *
     * @param isVideo True if the system answers with video, false if with audio only.
     */
    fun onAnswer(isVideo: Boolean)

    /**
     * The system ends the call, or rejects the incoming call.
     */
    fun onDisconnect()

    /**
     * The system resumes the call that is on hold.
     */
    fun onSetActive()

    /**
     * The system puts the call on hold.
     */
    fun onSetInactive()

    /**
     * The system mutes or unmutes the microphone for the call.
     *
     * @param isMuted True if the microphone is muted.
     */
    fun onMuteChanged(isMuted: Boolean)
}
