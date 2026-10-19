package mega.privacy.android.data.facade.call

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.data.gateway.call.IncomingCallRingtoneGateway
import javax.inject.Inject

/**
 * [IncomingCallRingtoneGateway] implementation that plays the default ringtone with [Ringtone].
 *
 * [Ringtone] plays the fallback ringtone of the system if the ringtone that the user selected is
 * not available. The ringtone uses [AudioAttributes.USAGE_NOTIFICATION_RINGTONE], so the platform
 * applies the ring volume and the Do Not Disturb rules for calls to it.
 *
 * The facade is not thread-safe. The caller must serialise the calls.
 */
internal class IncomingCallRingtoneFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioManager: AudioManager,
) : IncomingCallRingtoneGateway {

    private val audioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    private val focusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(audioAttributes)
            .build()
    }

    private var ringtone: Ringtone? = null
    private var hasAudioFocus = false

    override fun play(requestAudioFocus: Boolean) {
        stop()
        val ringtone = RingtoneManager.getRingtone(context, Settings.System.DEFAULT_RINGTONE_URI)
            ?: return
        ringtone.audioAttributes = audioAttributes
        ringtone.isLooping = true
        if (requestAudioFocus) {
            hasAudioFocus = audioManager.requestAudioFocus(focusRequest) ==
                AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        ringtone.play()
        this.ringtone = ringtone
    }

    override fun stop() {
        ringtone?.stop()
        ringtone = null
        if (hasAudioFocus) {
            audioManager.abandonAudioFocusRequest(focusRequest)
            hasAudioFocus = false
        }
    }
}
