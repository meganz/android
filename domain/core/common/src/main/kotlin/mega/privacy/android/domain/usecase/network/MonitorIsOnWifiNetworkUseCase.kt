package mega.privacy.android.domain.usecase.network

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import mega.privacy.android.domain.entity.ConnectivityState
import mega.privacy.android.domain.repository.NetworkRepository
import javax.inject.Inject

/**
 * Monitors whether the device is connected to the internet through a Wi-Fi network.
 */
class MonitorIsOnWifiNetworkUseCase @Inject constructor(
    private val networkRepository: NetworkRepository,
) {

    /**
     * Emits true when the device is connected through Wi-Fi, and false when it is connected
     * through another network or is disconnected. Emits again only when the value changes.
     */
    operator fun invoke(): Flow<Boolean> = networkRepository.monitorConnectivityChanges()
        .onStart {
            emit(
                runCatching { networkRepository.getCurrentConnectivityState() }
                    .getOrDefault(ConnectivityState.Disconnected)
            )
        }
        .map { (it as? ConnectivityState.Connected)?.isOnWifi == true }
        .distinctUntilChanged()
}
