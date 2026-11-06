package mega.privacy.android.domain.usecase.network

import kotlinx.coroutines.flow.StateFlow
import mega.privacy.android.domain.repository.NetworkRepository
import javax.inject.Inject

/**
 * Use case to monitor whether a secure connection to the API is unavailable.
 */
class MonitorSecureConnectionUnavailableUseCase @Inject constructor(
    private val networkRepository: NetworkRepository,
) {
    /**
     * Invoke
     *
     * @return a hot state flow that is true from an SSL verification failure until the SDK
     * receives a verified response from the server, or until logout
     */
    operator fun invoke(): StateFlow<Boolean> =
        networkRepository.monitorSecureConnectionUnavailable()
}
