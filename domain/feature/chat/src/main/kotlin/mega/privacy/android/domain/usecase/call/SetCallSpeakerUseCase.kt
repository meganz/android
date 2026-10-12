package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.first
import mega.privacy.android.domain.entity.call.AudioDevice
import javax.inject.Inject

/**
 * Turns the speaker on or off for call audio.
 */
class SetCallSpeakerUseCase @Inject constructor(
    private val monitorCallAudioRouteUseCase: MonitorCallAudioRouteUseCase,
    private val selectCallAudioDeviceUseCase: SelectCallAudioDeviceUseCase,
    private val resolveCallAudioDeviceUseCase: ResolveCallAudioDeviceUseCase,
) {

    /**
     * Routes call audio to the speaker when [enabled] is true.
     *
     * When [enabled] is false, the use case clears the selection of the speaker and routes call
     * audio to a private device: a connected headset, or else the earpiece. The default device of
     * the call is not used, because the default of a video call is the speaker. A device without
     * an earpiece stays on the speaker. Does nothing when no call audio session is active.
     */
    suspend operator fun invoke(enabled: Boolean) {
        val device = if (enabled) {
            AudioDevice.SpeakerPhone
        } else {
            resolveCallAudioDeviceUseCase(
                available = monitorCallAudioRouteUseCase().first().available,
                userSelection = null,
                defaultDevice = AudioDevice.Earpiece,
            )
        }
        if (device != AudioDevice.None) selectCallAudioDeviceUseCase(device)
    }
}
