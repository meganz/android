package mega.privacy.android.app.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mega.privacy.android.app.domain.repository.QARepository
import javax.inject.Inject

/**
 * Use case to monitor the names of the feature flags that have a local value
 */
class MonitorLocalFeatureFlagNamesUseCase @Inject constructor(
    private val qaRepository: QARepository,
) {

    /**
     * Invoke
     *
     * @return Flow of the names of the features with a local value
     */
    operator fun invoke(): Flow<Set<String>> =
        qaRepository.monitorLocalFeatureFlags().map { it.keys }
}
