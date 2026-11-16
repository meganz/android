package mega.privacy.android.data.facade.call

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import mega.privacy.android.data.extensions.registerReceiverAsFlow
import mega.privacy.android.data.gateway.call.IncomingCallSilenceTriggerGateway
import javax.inject.Inject

/**
 * [IncomingCallSilenceTriggerGateway] implementation that uses platform broadcasts.
 */
internal class IncomingCallSilenceTriggerFacade @Inject constructor(
    @ApplicationContext private val context: Context,
) : IncomingCallSilenceTriggerGateway {

    override fun monitorSilenceTriggers(): Flow<Unit> = context.registerReceiverAsFlow(
        ContextCompat.RECEIVER_NOT_EXPORTED,
        AudioManager.ACTION_AUDIO_BECOMING_NOISY,
        VOLUME_CHANGED_ACTION,
    ).filter { it.isSilenceTrigger() }.map { }

    /**
     * Both volume keys silence the alert, the same as in the system dialler. The platform has no
     * public listener for volume changes, so the facade uses [VOLUME_CHANGED_ACTION]. The
     * platform also saves each volume change in the system settings, but an observer of the
     * system settings is not sufficient: the platform saves the change after 500 ms, and it
     * delays the notification to an app in the background by a further 10 s.
     */
    private fun Intent.isSilenceTrigger(): Boolean = when (action) {
        AudioManager.ACTION_AUDIO_BECOMING_NOISY -> true
        VOLUME_CHANGED_ACTION -> isRingVolumeChange()
        else -> false
    }

    private fun Intent.isRingVolumeChange(): Boolean {
        if (getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1) != AudioManager.STREAM_RING) return false
        return getIntExtra(EXTRA_VOLUME_STREAM_VALUE, -1) !=
            getIntExtra(EXTRA_PREV_VOLUME_STREAM_VALUE, -1)
    }

    private companion object {
        /**
         * The broadcast that the platform sends when the volume of a stream changes. It is not
         * in the SDK, but it is the only broadcast that reports a volume change immediately.
         */
        const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
        const val EXTRA_VOLUME_STREAM_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE"
        const val EXTRA_PREV_VOLUME_STREAM_VALUE = "android.media.EXTRA_PREV_VOLUME_STREAM_VALUE"
    }
}
