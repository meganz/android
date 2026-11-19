package mega.privacy.android.domain.usecase.network

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.logging.Log
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

/**
 * Monitors whether a navigation entry stays usable without a connection, so that the navigation
 * bar, the Menu and the Home chips apply the same rule.
 */
class MonitorIsAvailableOfflineUseCase @Inject constructor(
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) {

    /**
     * Invoke.
     *
     * @param availableOffline true if the entry is always usable without a connection
     * @param offlineFeature the feature that makes the entry usable without a connection, or null
     * @return Flow emitting true if [availableOffline] is true or [offlineFeature] is enabled.
     * If reading [offlineFeature] fails, the flow emits [availableOffline].
     */
    operator fun invoke(availableOffline: Boolean, offlineFeature: Feature?): Flow<Boolean> = flow {
        emit(availableOffline || offlineFeature?.let { getFeatureFlagValueUseCase(it) } == true)
    }.catch {
        Log.e("Error reading the offline feature ${offlineFeature?.name}", it)
        emit(availableOffline)
    }
}
