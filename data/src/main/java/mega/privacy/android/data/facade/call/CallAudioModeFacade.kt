package mega.privacy.android.data.facade.call

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import mega.privacy.android.data.gateway.call.CallAudioModeGateway
import javax.inject.Inject

/**
 * [CallAudioModeGateway] implementation that uses [AudioManager].
 *
 * The facade is not thread-safe. The caller must serialise the calls.
 */
internal class CallAudioModeFacade @Inject constructor(
    private val audioManager: AudioManager,
) : CallAudioModeGateway {

    private val focusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .build()
    }

    private var previousMode: Int? = null
    private var isMicrophoneUnmuted = false

    override fun enterCommunicationMode() {
        if (previousMode != null) return
        previousMode = audioManager.mode
        audioManager.requestAudioFocus(focusRequest)
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        if (audioManager.isMicrophoneMute) {
            audioManager.isMicrophoneMute = false
            isMicrophoneUnmuted = true
        }
    }

    override fun exitCommunicationMode() {
        val mode = previousMode ?: return
        previousMode = null
        audioManager.abandonAudioFocusRequest(focusRequest)
        audioManager.mode = mode
        if (isMicrophoneUnmuted && !audioManager.isMicrophoneMute) {
            audioManager.isMicrophoneMute = true
        }
        isMicrophoneUnmuted = false
    }
}
