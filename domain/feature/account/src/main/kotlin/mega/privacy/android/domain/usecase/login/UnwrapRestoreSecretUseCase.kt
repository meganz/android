package mega.privacy.android.domain.usecase.login

import mega.privacy.android.domain.exception.login.RestoreSecretException
import mega.privacy.android.domain.repository.security.RestoreSecretRepository
import javax.inject.Inject

/**
 * Unwraps a restore secret that [WrapRestoreSecretUseCase] wrapped.
 */
class UnwrapRestoreSecretUseCase @Inject constructor(
    private val restoreSecretRepository: RestoreSecretRepository,
) {

    /**
     * Invoke.
     *
     * @param wrappedSecret The wrapped secret
     * @param key The key that wrapped the secret
     * @param associatedData The associated data that was used to wrap the secret
     * @return the secret
     * @throws RestoreSecretException if the secret cannot be unwrapped
     */
    suspend operator fun invoke(
        wrappedSecret: ByteArray,
        key: ByteArray,
        associatedData: ByteArray,
    ): ByteArray = restoreSecretRepository.unwrapRestoreSecret(
        wrappedSecret = wrappedSecret,
        key = key,
        associatedData = associatedData,
    )
}
