package mega.privacy.android.domain.usecase.network

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

/**
 * Monitors whether the app is offline with Offline Mode Phase 1 enabled, so that a screen keeps
 * its previous behaviour while the feature is off. [IsOfflineModeEnabledUseCase] answers the same
 * question once.
 */
class MonitorOfflineModeEnabledUseCase @Inject constructor(
    private val monitorOfflineModeUseCase: MonitorOfflineModeUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) {

    /**
     * Invoke.
     *
     * @return Flow emitting true while the app is offline and the feature is on
     */
    operator fun invoke(): Flow<Boolean> = flow {
        val isEnabled = runCatching {
            getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1)
        }.getOrDefault(false)
        if (isEnabled) emitAll(monitorOfflineModeUseCase()) else emit(false)
    }.distinctUntilChanged()
}
