package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.first
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.chat.ProximitySensorState
import mega.privacy.android.domain.usecase.proximity.MonitorProximityUseCase
import javax.inject.Inject

/**
 * Moves call audio from the speaker to the earpiece while the user holds the phone to the ear.
 *
 * The rules are:
 * - When the phone moves near the ear and the call audio plays on the speaker, the call audio moves
 *   to the earpiece. On another device, for example a headset, the call audio does not move.
 * - When the phone moves away from the ear, the call audio moves back to the speaker, but only if
 *   this use case moved it to the earpiece and it still plays there. If the user or the routing
 *   rules of [RouteCallAudioUseCase] changed the device while the phone was near the ear, the new
 *   device stays.
 */
class RouteCallAudioByProximityUseCase @Inject constructor(
    private val monitorProximityUseCase: MonitorProximityUseCase,
    private val monitorCallAudioRouteUseCase: MonitorCallAudioRouteUseCase,
    private val selectCallAudioDeviceUseCase: SelectCallAudioDeviceUseCase,
) {

    /**
     * Applies the rules for each proximity change until the calling coroutine is cancelled. The
     * proximity sensor runs only while this function runs. Does nothing when no call audio session
     * is active, because the device selection then does nothing.
     */
    suspend operator fun invoke() {
        var isEarpieceForProximity = false
        monitorProximityUseCase().collect { state ->
            val current = monitorCallAudioRouteUseCase().first().current
            when {
                state == ProximitySensorState.Near && current == AudioDevice.SpeakerPhone -> {
                    isEarpieceForProximity = true
                    selectCallAudioDeviceUseCase(AudioDevice.Earpiece)
                }

                state == ProximitySensorState.Far && isEarpieceForProximity -> {
                    isEarpieceForProximity = false
                    if (current == AudioDevice.Earpiece) {
                        selectCallAudioDeviceUseCase(AudioDevice.SpeakerPhone)
                    }
                }
            }
        }
    }
}
