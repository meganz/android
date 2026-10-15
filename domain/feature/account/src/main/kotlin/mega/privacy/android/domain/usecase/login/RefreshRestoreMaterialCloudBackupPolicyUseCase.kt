package mega.privacy.android.domain.usecase.login

import mega.privacy.android.domain.repository.security.RestoreMaterialRepository
import javax.inject.Inject

/**
 * Removes the stored restore material from the cloud backup if end-to-end encryption is no longer
 * available, so that the key material is never uploaded without it.
 */
class RefreshRestoreMaterialCloudBackupPolicyUseCase @Inject constructor(
    private val restoreMaterialRepository: RestoreMaterialRepository,
) {

    /**
     * Invoke.
     */
    suspend operator fun invoke() {
        restoreMaterialRepository.refreshRestoreMaterialCloudBackupPolicy()
    }
}
