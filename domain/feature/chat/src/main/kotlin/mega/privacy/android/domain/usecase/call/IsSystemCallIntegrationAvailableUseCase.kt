package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.SystemCallRepository
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

/**
 * Checks if the user can use the system call integration, independent of the user setting.
 */
class IsSystemCallIntegrationAvailableUseCase @Inject constructor(
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val systemCallRepository: SystemCallRepository,
) {

    /**
     * Invoke.
     *
     * @return True when the [ApiFeatures.SystemCallIntegration] flag is on and the device supports
     * the system call integration.
     *
     * [SystemCallRepository.isSupported] is checked last, because the first check registers the
     * app with the system, and the app must not be registered when the flag is off.
     */
    suspend operator fun invoke(): Boolean =
        getFeatureFlagValueUseCase(ApiFeatures.SystemCallIntegration)
                && systemCallRepository.isSupported()
}
