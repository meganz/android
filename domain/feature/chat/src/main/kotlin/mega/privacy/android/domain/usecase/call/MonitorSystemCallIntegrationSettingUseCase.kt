package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.repository.SettingsRepository
import javax.inject.Inject

/**
 * Monitors if the user allows calls to be registered with the system call integration.
 */
class MonitorSystemCallIntegrationSettingUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {

    /**
     * Invoke.
     *
     * @return True if the setting is on. Emits true when the user has not changed the setting.
     */
    operator fun invoke(): Flow<Boolean> =
        settingsRepository.monitorSystemCallIntegrationSetting()
}
