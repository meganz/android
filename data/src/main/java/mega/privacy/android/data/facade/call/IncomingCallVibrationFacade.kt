package mega.privacy.android.data.facade.call

import android.media.AudioAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import mega.privacy.android.data.gateway.call.IncomingCallVibrationGateway

/**
 * [IncomingCallVibrationGateway] implementation that uses [Vibrator].
 *
 * @property vibrator The default vibrator of the device.
 */
internal class IncomingCallVibrationFacade(
    private val vibrator: Vibrator,
) : IncomingCallVibrationGateway {

    private val effect: VibrationEffect by lazy {
        VibrationEffect.createWaveform(PATTERN_MILLIS, REPEAT_FROM_START)
    }

    private val audioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    // The overload with AudioAttributes is the only one that sets the ringtone usage on all
    // supported API levels. The usage makes the platform apply the ringer mode, the ringtone
    // vibration intensity and the Do Not Disturb rules for calls to the vibration.
    @Suppress("DEPRECATION")
    override fun vibrate() {
        if (!vibrator.hasVibrator()) return
        vibrator.vibrate(effect, audioAttributes)
    }

    override fun cancel() {
        vibrator.cancel()
    }

    private companion object {
        val PATTERN_MILLIS = longArrayOf(0, 1000, 500, 500, 1000)
        const val REPEAT_FROM_START = 0
    }
}
