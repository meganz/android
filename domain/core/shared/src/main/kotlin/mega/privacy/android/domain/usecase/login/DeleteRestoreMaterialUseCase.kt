package mega.privacy.android.domain.usecase.login

import mega.privacy.android.domain.repository.security.RestoreMaterialRepository
import javax.inject.Inject

/**
 * Deletes the stored restore material, so that it no longer moves to a new device.
 */
class DeleteRestoreMaterialUseCase @Inject constructor(
    private val restoreMaterialRepository: RestoreMaterialRepository,
) {

    /**
     * Invoke.
     */
    suspend operator fun invoke() {
        restoreMaterialRepository.deleteRestoreMaterial()
    }
}
