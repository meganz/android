package mega.privacy.android.data.gateway.call

/**
 * Adds calls to the call integration of the system.
 */
internal interface SystemCallGateway {

    /**
     * Returns true if the device supports the system call integration and the app is registered
     * with it. The first call registers the app with the system call integration.
     */
    fun isSupported(): Boolean

    /**
     * Adds a call to the system and suspends until the call ends. The caller must cancel the
     * coroutine after [SystemCallControl.disconnect], so that the call ends in all cases. The
     * function also returns when the system disconnects the call.
     *
     * @param isIncoming True if another user calls the local user, false if the local user starts
     * or joins the call.
     * @param isVideo True if the system must show the call as a video call.
     * @param listener Receives the requests of the system for this call.
     * @param onAdded Receives the [SystemCallControl] when the system has added the call.
     */
    suspend fun addCall(
        isIncoming: Boolean,
        isVideo: Boolean,
        listener: SystemCallListener,
        onAdded: (SystemCallControl) -> Unit,
    )
}
