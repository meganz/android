package mega.privacy.android.data.gateway.call

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute

/**
 * Reports the output devices that call audio can use and routes call audio to one of them.
 *
 * The implementations only work while the platform is in communication mode, which
 * [CallAudioModeGateway] sets.
 */
internal interface CallAudioDeviceGateway {

    /**
     * Monitors the device that plays call audio and the devices that are available.
     *
     * The flow emits the current [AudioRoute] when it is collected and again each time a device
     * connects or disconnects, or the routed device changes. The platform listeners are registered
     * only while the flow is collected.
     */
    fun monitorAudioRoute(): Flow<AudioRoute>

    /**
     * Routes call audio to [device].
     *
     * @return true if the platform accepted the request, false if [device] is not available.
     */
    fun setDevice(device: AudioDevice): Boolean

    /**
     * Removes the routing request, so that the platform chooses the device again.
     */
    fun clearDevice()
}
