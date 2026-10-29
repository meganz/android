package mega.privacy.android.data.facade.call

import android.annotation.SuppressLint
import android.os.PowerManager
import kotlinx.coroutines.awaitCancellation
import mega.privacy.android.data.gateway.call.ProximityScreenOffGateway

/**
 * [ProximityScreenOffGateway] implementation that uses
 * [PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK].
 *
 * @property powerManager The power service of the device.
 */
internal class ProximityScreenOffFacade(
    private val powerManager: PowerManager,
) : ProximityScreenOffGateway {

    // The wake lock has no timeout because a call or a voice clip has no known length. The finally
    // block releases it when the caller stops.
    @SuppressLint("WakelockTimeout")
    override suspend fun keepScreenOffWhileNear() {
        if (!powerManager.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            awaitCancellation()
        }
        val wakeLock =
            powerManager.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, WAKE_LOCK_TAG)
        wakeLock.setReferenceCounted(false)
        wakeLock.acquire()
        try {
            awaitCancellation()
        } finally {
            wakeLock.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
        }
    }

    private companion object {
        const val WAKE_LOCK_TAG = "MEGA:ProximityScreenOff"
    }
}
