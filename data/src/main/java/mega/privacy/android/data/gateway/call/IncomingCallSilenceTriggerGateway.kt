package mega.privacy.android.data.gateway.call

import kotlinx.coroutines.flow.Flow

/**
 * Reports the user actions that silence an incoming call alert.
 */
internal interface IncomingCallSilenceTriggerGateway {

    /**
     * Monitors the silence triggers.
     *
     * The flow emits each time the ring volume changes or a wired headset disconnects. Changes
     * before the flow is collected are not reported. The platform listeners are registered only
     * while the flow is collected. A screen timeout is not a trigger, because the call must keep
     * ringing when the screen turns off.
     */
    fun monitorSilenceTriggers(): Flow<Unit>
}
