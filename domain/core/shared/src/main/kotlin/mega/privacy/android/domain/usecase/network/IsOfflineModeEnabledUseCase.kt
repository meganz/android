package mega.privacy.android.domain.usecase.network

import kotlinx.coroutines.flow.first
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

/**
 * Reports whether the app is offline with Offline Mode Phase 1 enabled.
 */
class IsOfflineModeEnabledUseCase @Inject constructor(
    private val monitorOfflineModeUseCase: MonitorOfflineModeUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) {

    // The connection is read first because the flag can reach the API and wait up to 2 seconds,
    // which keeps that cost on the offline path only.
    suspend operator fun invoke(): Boolean =
        monitorOfflineModeUseCase().first()
                && getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1)
}
