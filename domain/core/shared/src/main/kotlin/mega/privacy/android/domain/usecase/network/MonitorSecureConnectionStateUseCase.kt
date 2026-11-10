package mega.privacy.android.domain.usecase.network

import kotlinx.coroutines.flow.StateFlow
import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.repository.NetworkRepository
import javax.inject.Inject

/**
 * Use case to monitor the state of the secure connection to the API.
 */
class MonitorSecureConnectionStateUseCase @Inject constructor(
    private val networkRepository: NetworkRepository,
) {
    /**
     * Invoke
     *
     * @return a hot state flow of the current [SecureConnectionState]
     */
    operator fun invoke(): StateFlow<SecureConnectionState> =
        networkRepository.monitorSecureConnectionState()
}
