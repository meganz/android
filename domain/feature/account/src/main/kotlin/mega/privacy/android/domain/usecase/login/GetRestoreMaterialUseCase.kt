package mega.privacy.android.domain.usecase.login

import mega.privacy.android.domain.entity.login.RestoreMaterial
import mega.privacy.android.domain.repository.security.RestoreMaterialRepository
import javax.inject.Inject

/**
 * Gets the stored [RestoreMaterial].
 */
class GetRestoreMaterialUseCase @Inject constructor(
    private val restoreMaterialRepository: RestoreMaterialRepository,
) {

    /**
     * Invoke.
     *
     * @return the material, or null if none is stored or the stored data cannot be read
     */
    suspend operator fun invoke(): RestoreMaterial? =
        restoreMaterialRepository.getRestoreMaterial()
}
