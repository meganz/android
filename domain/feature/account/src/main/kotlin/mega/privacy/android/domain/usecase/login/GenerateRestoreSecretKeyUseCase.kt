package mega.privacy.android.domain.usecase.login

import mega.privacy.android.domain.repository.security.RestoreSecretRepository
import javax.inject.Inject

/**
 * Generates a new 256-bit client key to wrap the restore secret.
 */
class GenerateRestoreSecretKeyUseCase @Inject constructor(
    private val restoreSecretRepository: RestoreSecretRepository,
) {

    /**
     * Invoke.
     *
     * @return the raw key bytes, 32 bytes long
     */
    suspend operator fun invoke(): ByteArray =
        restoreSecretRepository.generateRestoreSecretKey()
}
