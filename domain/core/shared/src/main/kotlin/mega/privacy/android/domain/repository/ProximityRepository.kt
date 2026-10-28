package mega.privacy.android.domain.repository

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.chat.ProximitySensorState

/**
 * Reports whether an object, usually the ear of the user, is near the screen.
 *
 * The repository only reports the sensor and applies the platform screen behaviour. The decisions
 * that depend on the proximity, for example the call audio device, are domain policy.
 */
interface ProximityRepository {

    /**
     * Monitors the proximity sensor.
     *
     * The sensor is registered only while the flow has a collector, so a caller starts and stops
     * the sensor with the lifetime of its collection. A new collector receives the current state
     * when the sensor reports it, and then each change. The flow emits only
     * [ProximitySensorState.Near] and [ProximitySensorState.Far]. It emits nothing when the device
     * has no proximity sensor.
     */
    fun monitorProximity(): Flow<ProximitySensorState>

    /**
     * Lets the platform turn off the screen while an object is near it, and suspends until the
     * calling coroutine is cancelled. The screen turns off and on without a change of the activity
     * lifecycle, so that a call or a playback continues.
     *
     * When the coroutine is cancelled while an object is near, the screen stays off until the
     * object moves away. Does nothing but suspend when the device does not support this.
     */
    suspend fun keepScreenOffWhileNear()
}
