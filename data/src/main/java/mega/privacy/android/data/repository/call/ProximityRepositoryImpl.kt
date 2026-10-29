package mega.privacy.android.data.repository.call

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import mega.privacy.android.data.gateway.call.ProximityScreenOffGateway
import mega.privacy.android.data.gateway.call.ProximitySensorGateway
import mega.privacy.android.domain.entity.chat.ProximitySensorState
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.repository.ProximityRepository
import javax.inject.Inject

/**
 * [ProximityRepository] implementation that uses the proximity sensor and the proximity
 * screen-off wake lock.
 *
 * All collectors share one sensor listener, so the in-call screen and a voice clip that monitor
 * the proximity at the same time register the sensor only once. The listener is removed when the
 * last collector stops, and the last state is then discarded, so that a new collector does not
 * receive a state from an earlier registration.
 */
internal class ProximityRepositoryImpl @Inject constructor(
    proximitySensorGateway: ProximitySensorGateway,
    private val proximityScreenOffGateway: ProximityScreenOffGateway,
    @ApplicationScope applicationScope: CoroutineScope,
) : ProximityRepository {

    private val proximity: Flow<ProximitySensorState> = proximitySensorGateway.monitorIsNear()
        .map { isNear -> if (isNear) ProximitySensorState.Near else ProximitySensorState.Far }
        .distinctUntilChanged()
        .shareIn(
            scope = applicationScope,
            started = SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
            replay = 1,
        )

    override fun monitorProximity(): Flow<ProximitySensorState> = proximity

    override suspend fun keepScreenOffWhileNear() =
        proximityScreenOffGateway.keepScreenOffWhileNear()
}
