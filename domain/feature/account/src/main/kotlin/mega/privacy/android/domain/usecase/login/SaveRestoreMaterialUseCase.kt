package mega.privacy.android.domain.usecase.login

import mega.privacy.android.domain.entity.login.RestoreMaterial
import mega.privacy.android.domain.repository.security.RestoreMaterialRepository
import javax.inject.Inject

/**
 * Saves the [RestoreMaterial] so that it moves to a new device together with the restore
 * credential.
 */
class SaveRestoreMaterialUseCase @Inject constructor(
    private val restoreMaterialRepository: RestoreMaterialRepository,
) {

    /**
     * Invoke.
     */
    suspend operator fun invoke(material: RestoreMaterial) {
        restoreMaterialRepository.saveRestoreMaterial(material)
    }
}
