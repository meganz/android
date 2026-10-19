package mega.privacy.android.data.gateway.call

/**
 * Vibrates the device for an incoming call.
 */
internal interface IncomingCallVibrationGateway {

    /**
     * Starts the incoming call vibration pattern and repeats it until [cancel] is called. Does
     * nothing if the device has no vibrator.
     */
    fun vibrate()

    /**
     * Stops the vibration.
     */
    fun cancel()
}
