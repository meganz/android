package mega.privacy.android.data.facade.call

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import mega.privacy.android.data.extensions.registerReceiverAsFlow
import mega.privacy.android.data.gateway.call.IncomingCallSilenceTriggerGateway
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

/**
 * [IncomingCallSilenceTriggerGateway] implementation that uses public platform broadcasts and the
 * system settings.
 */
internal class IncomingCallSilenceTriggerFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioManager: AudioManager,
) : IncomingCallSilenceTriggerGateway {

    override fun monitorSilenceTriggers(): Flow<Unit> = merge(
        context.registerReceiverAsFlow(
            ContextCompat.RECEIVER_NOT_EXPORTED,
            AudioManager.ACTION_AUDIO_BECOMING_NOISY,
        ).map { },
        monitorRingVolumeChange(),
    )

    /**
     * The platform has no public listener for volume changes. It saves each volume change in the
     * system settings, so an observer of the system settings detects the change of the ring volume
     * that a volume key makes. Both volume keys silence the alert, the same as in the system
     * dialler. The observer compares the ring volume with the last value, because the observer is
     * also called for changes of other system settings.
     */
    private fun monitorRingVolumeChange(): Flow<Unit> = callbackFlow {
        val previousVolume = AtomicInteger(audioManager.getStreamVolume(AudioManager.STREAM_RING))
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                val volume = audioManager.getStreamVolume(AudioManager.STREAM_RING)
                if (volume != previousVolume.getAndSet(volume)) {
                    trySend(Unit)
                }
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.System.CONTENT_URI,
            true,
            observer,
        )
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }
}
