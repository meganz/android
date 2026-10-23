package mega.privacy.android.data.facade.call

import android.media.AudioManager
import mega.privacy.android.data.gateway.call.IncomingCallAlertMode
import mega.privacy.android.data.gateway.call.IncomingCallAlertModeGateway
import javax.inject.Inject

/**
 * [IncomingCallAlertModeGateway] implementation that uses [AudioManager].
 *
 * The audio mode tells if the device is in a call, which can be a MEGA call or a call in another
 * app, because the call audio session of each app sets it.
 */
internal class IncomingCallAlertModeFacade @Inject constructor(
    private val audioManager: AudioManager,
) : IncomingCallAlertModeGateway {

    override fun getAlertMode(): IncomingCallAlertMode {
        val isInCall = audioManager.mode == AudioManager.MODE_IN_CALL ||
                audioManager.mode == AudioManager.MODE_IN_COMMUNICATION
        return when (audioManager.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> IncomingCallAlertMode(
                playRingtone = !isInCall,
                playCallWaitingTone = isInCall,
                vibrate = !isInCall,
                requestAudioFocus = !isInCall,
            )

            AudioManager.RINGER_MODE_VIBRATE -> IncomingCallAlertMode(
                playRingtone = false,
                playCallWaitingTone = false,
                vibrate = !isInCall,
                requestAudioFocus = false,
            )

            else -> IncomingCallAlertMode(
                playRingtone = false,
                playCallWaitingTone = false,
                vibrate = false,
                requestAudioFocus = false,
            )
        }
    }
}
