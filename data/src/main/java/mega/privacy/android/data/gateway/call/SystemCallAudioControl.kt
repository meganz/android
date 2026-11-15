package mega.privacy.android.data.gateway.call

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute

/**
 * Reports and changes the audio output of a call that [SystemCallGateway] added.
 *
 * While the system manages a call, the system owns the audio route of the call. The app must then
 * use this control and not the communication device API of the audio manager.
 */
internal interface SystemCallAudioControl {

    /**
     * Monitors the device that plays the call audio and the devices that are available.
     *
     * The flow emits the first [AudioRoute] when the system has reported the audio outputs of the
     * call, and again each time they change.
     */
    fun monitorAudioRoute(): Flow<AudioRoute>

    /**
     * Requests the system to route the call audio to [device].
     *
     * @return true if the system accepted the request, false if [device] is not available or the
     * system rejected the request.
     */
    suspend fun setDevice(device: AudioDevice): Boolean
}
