package mega.privacy.android.app.domain.usecase

import mega.privacy.android.app.domain.repository.QARepository
import javax.inject.Inject

/**
 * Use case to remove the local value of a feature flag, so that the remote or default value
 * applies again
 */
class ClearFeatureFlagUseCase @Inject constructor(
    private val qaRepository: QARepository,
) {

    /**
     * Invoke
     *
     * @param featureName Name of the feature
     */
    suspend operator fun invoke(featureName: String) = qaRepository.clearFeature(featureName)
}
