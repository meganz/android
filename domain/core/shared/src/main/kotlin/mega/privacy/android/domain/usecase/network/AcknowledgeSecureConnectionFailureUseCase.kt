package mega.privacy.android.domain.usecase.network

import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.repository.NetworkRepository
import javax.inject.Inject

/**
 * Use case to acknowledge the current secure connection failure.
 *
 * After this, the state is [SecureConnectionState.FailedAcknowledged] until the connection is
 * verified again, so that the user is not asked again about the same failure.
 */
class AcknowledgeSecureConnectionFailureUseCase @Inject constructor(
    private val networkRepository: NetworkRepository,
) {
    /**
     * Invoke
     */
    suspend operator fun invoke() = networkRepository.acknowledgeSecureConnectionFailure()
}
