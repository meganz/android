package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.first
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.SystemCallRepository
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

/**
 * Checks if a new call must be registered with the system call integration.
 */
class IsSystemCallIntegrationEnabledUseCase @Inject constructor(
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val monitorSystemCallIntegrationSettingUseCase: MonitorSystemCallIntegrationSettingUseCase,
    private val systemCallRepository: SystemCallRepository,
) {

    /**
     * Invoke.
     *
     * @return True when the [ApiFeatures.SystemCallIntegration] flag is on, the user setting is on
     * and the device supports the system call integration. The caller must check again for each
     * new call, so that a change to the setting applies to the next call.
     *
     * [SystemCallRepository.isSupported] is checked last, because the first check registers the
     * app with the system, and the app must not be registered when the flag or the setting is off.
     */
    suspend operator fun invoke(): Boolean =
        getFeatureFlagValueUseCase(ApiFeatures.SystemCallIntegration)
                && monitorSystemCallIntegrationSettingUseCase().first()
                && systemCallRepository.isSupported()
}
