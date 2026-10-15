package mega.privacy.android.domain.usecase.login

import mega.privacy.android.domain.repository.security.RestoreSecretRepository
import javax.inject.Inject

/**
 * Wraps the restore secret with a client key, so that the server can store the result without
 * being able to read the secret.
 */
class WrapRestoreSecretUseCase @Inject constructor(
    private val restoreSecretRepository: RestoreSecretRepository,
) {

    /**
     * Invoke.
     *
     * @param secret The secret to wrap
     * @param key A key from [GenerateRestoreSecretKeyUseCase]
     * @param associatedData Context that binds the wrapped secret to its use. The unwrap must
     * receive the same bytes.
     * @return the wrapped secret
     */
    suspend operator fun invoke(
        secret: ByteArray,
        key: ByteArray,
        associatedData: ByteArray,
    ): ByteArray = restoreSecretRepository.wrapRestoreSecret(
        secret = secret,
        key = key,
        associatedData = associatedData,
    )
}
