package mega.privacy.android.data.gateway.call

import kotlinx.coroutines.flow.Flow

/**
 * Vibrates the device for an incoming call.
 */
internal interface IncomingCallVibrationGateway {

    /**
     * Starts the incoming call vibration pattern and repeats it until [cancel] is called or the
     * platform stops it. Does nothing if the device has no vibrator.
     */
    fun vibrate()

    /**
     * Stops the vibration.
     */
    fun cancel()

    /**
     * Monitors the interruptions of the vibration.
     *
     * The flow emits each time the platform may have stopped the vibration that [vibrate] started
     * before [cancel] was called. The caller must call [vibrate] again to continue the vibration.
     * The platform listeners are registered only while the flow is collected.
     */
    fun monitorInterruptions(): Flow<Unit>
}
