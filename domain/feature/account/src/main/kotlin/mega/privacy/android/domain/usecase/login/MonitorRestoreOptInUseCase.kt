package mega.privacy.android.domain.usecase.login

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.repository.security.RestoreOptInRepository
import javax.inject.Inject

/**
 * Monitors whether the user allows sign-in restore on a new device.
 */
class MonitorRestoreOptInUseCase @Inject constructor(
    private val restoreOptInRepository: RestoreOptInRepository,
) {

    /**
     * Invoke.
     *
     * @return the current value and later changes. The value is false if the user never opted in.
     */
    operator fun invoke(): Flow<Boolean> = restoreOptInRepository.monitorRestoreOptIn()
}
