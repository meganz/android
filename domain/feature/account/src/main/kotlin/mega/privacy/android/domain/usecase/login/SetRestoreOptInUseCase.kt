package mega.privacy.android.domain.usecase.login

import mega.privacy.android.domain.repository.security.RestoreOptInRepository
import javax.inject.Inject

/**
 * Sets whether the user allows sign-in restore on a new device.
 *
 * When the user opts out, the restore data is cleared first and the choice is stored after that.
 * If clearing fails, the option stays on, so that the user can see that restore data can remain
 * and try again. The opposite order can leave restore data on the device with the option off.
 */
class SetRestoreOptInUseCase @Inject constructor(
    private val restoreOptInRepository: RestoreOptInRepository,
    private val clearRestoreDataUseCase: ClearRestoreDataUseCase,
) {

    /**
     * Invoke.
     *
     * @param enabled true if the user opts in
     * @throws Exception if clearing the restore data fails. The choice is then not stored.
     */
    suspend operator fun invoke(enabled: Boolean) {
        if (!enabled) {
            clearRestoreDataUseCase()
        }
        restoreOptInRepository.setRestoreOptIn(enabled)
    }
}
