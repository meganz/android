package mega.privacy.android.app.domain.usecase

import mega.privacy.android.app.domain.repository.QARepository
import javax.inject.Inject

/**
 * Use case to remove the local values of all feature flags, so that the remote or default values
 * apply again
 */
class ClearAllFeatureFlagsUseCase @Inject constructor(
    private val qaRepository: QARepository,
) {

    /**
     * Invoke
     */
    suspend operator fun invoke() = qaRepository.clearAllFeatures()
}
