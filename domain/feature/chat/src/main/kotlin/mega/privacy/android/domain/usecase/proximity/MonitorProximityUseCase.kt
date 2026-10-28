package mega.privacy.android.domain.usecase.proximity

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import mega.privacy.android.domain.entity.chat.ProximitySensorState
import mega.privacy.android.domain.repository.ProximityRepository
import javax.inject.Inject

/**
 * Monitors whether an object, usually the ear of the user, is near the screen.
 */
class MonitorProximityUseCase @Inject constructor(
    private val proximityRepository: ProximityRepository,
) {

    /**
     * Returns the proximity state. The sensor runs only while the flow is collected. The flow emits
     * [ProximitySensorState.Near] or [ProximitySensorState.Far] only when the state changes, and
     * emits nothing when the device has no proximity sensor.
     */
    operator fun invoke(): Flow<ProximitySensorState> =
        proximityRepository.monitorProximity().distinctUntilChanged()
}
