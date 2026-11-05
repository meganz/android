package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.repository.SettingsRepository
import javax.inject.Inject

/**
 * Sets if the user allows calls to be registered with the system call integration.
 */
class SetSystemCallIntegrationSettingUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {

    /**
     * Invoke.
     *
     * @param enabled True to turn the setting on, false to turn it off.
     */
    suspend operator fun invoke(enabled: Boolean) =
        settingsRepository.setSystemCallIntegrationSetting(enabled)
}
