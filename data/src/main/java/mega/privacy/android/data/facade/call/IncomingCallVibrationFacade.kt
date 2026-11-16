package mega.privacy.android.data.facade.call

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mega.privacy.android.data.extensions.registerReceiverAsFlow
import mega.privacy.android.data.gateway.call.IncomingCallVibrationGateway
import kotlin.time.Duration.Companion.milliseconds

/**
 * [IncomingCallVibrationGateway] implementation that uses [Vibrator].
 *
 * @property context The application context.
 * @property vibrator The default vibrator of the device.
 */
internal class IncomingCallVibrationFacade(
    private val context: Context,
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

    /**
     * The platform cancels the vibration of an app when the screen turns off, also when the
     * vibration uses the ringtone usage. On Android 13 and higher, the platform does not cancel the
     * vibration at a screen timeout, but cancels it when the user turns off the screen with the
     * power button. The platform does not cancel a vibration that starts after the screen has
     * turned off, so a new vibration continues.
     *
     * On Android 12 and lower, the vibrator service cancels the vibration when it receives
     * [Intent.ACTION_SCREEN_OFF], and this app receives the same broadcast at the same time. The
     * flow emits [SCREEN_OFF_CANCEL_DELAY] after the broadcast, so that the new vibration starts
     * after the vibrator service has cancelled the previous one.
     */
    override fun monitorInterruptions(): Flow<Unit> = context.registerReceiverAsFlow(
        ContextCompat.RECEIVER_NOT_EXPORTED,
        Intent.ACTION_SCREEN_OFF,
    ).map { delay(SCREEN_OFF_CANCEL_DELAY) }

    private companion object {
        val PATTERN_MILLIS = longArrayOf(0, 1000, 500, 500, 1000)
        const val REPEAT_FROM_START = 0
        val SCREEN_OFF_CANCEL_DELAY = 500.milliseconds
    }
}
