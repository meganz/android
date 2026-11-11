package mega.privacy.android.data.gateway.call

/**
 * Changes the state of a call that [SystemCallGateway] added. Each function returns true if the
 * system accepted the change.
 */
internal interface SystemCallControl {

    /**
     * Tells the system that the local user answered the incoming call.
     *
     * @param isVideo True if the local user answered with video, false if with audio only.
     */
    suspend fun answer(isVideo: Boolean): Boolean

    /**
     * Tells the system that the call is active.
     */
    suspend fun setActive(): Boolean

    /**
     * Tells the system that the call is on hold.
     */
    suspend fun setInactive(): Boolean

    /**
     * Tells the system that the call ended.
     *
     * @param disconnectCause The code of the reason, one of the `android.telecom.DisconnectCause`
     * constants.
     */
    suspend fun disconnect(disconnectCause: Int): Boolean
}
