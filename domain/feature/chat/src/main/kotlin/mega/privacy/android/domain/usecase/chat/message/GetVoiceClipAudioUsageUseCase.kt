package mega.privacy.android.domain.usecase.chat.message

import kotlinx.coroutines.flow.first
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import mega.privacy.android.domain.usecase.call.MonitorCallAudioRouteUseCase
import javax.inject.Inject

/**
 * Returns the [VoiceClipAudioUsage] that a voice clip must play as.
 *
 * A voice clip never changes the call audio route. It selects its output device only with its own
 * audio usage:
 * - During a call, the voice clip plays as [VoiceClipAudioUsage.VoiceCommunication], so it plays
 *   on the device that plays the call audio.
 * - Outside a call, the voice clip plays as [VoiceClipAudioUsage.VoiceCommunication] while the
 *   phone is near the ear, so it plays on the earpiece. Otherwise it plays as
 *   [VoiceClipAudioUsage.Media].
 */
class GetVoiceClipAudioUsageUseCase @Inject constructor(
    private val monitorCallAudioRouteUseCase: MonitorCallAudioRouteUseCase,
) {

    /**
     * @param isNearEar True if the proximity sensor reports that the phone is near the ear.
     */
    suspend operator fun invoke(isNearEar: Boolean): VoiceClipAudioUsage {
        val isInCall = monitorCallAudioRouteUseCase().first().current != AudioDevice.None
        return if (isNearEar || isInCall) {
            VoiceClipAudioUsage.VoiceCommunication
        } else {
            VoiceClipAudioUsage.Media
        }
    }
}
