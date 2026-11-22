package mega.privacy.android.domain.usecase.logout

import mega.privacy.android.domain.repository.security.PasscodeRepository
import mega.privacy.android.domain.usecase.passcode.DisablePasscodeUseCase
import javax.inject.Inject

/**
 * Clear passcode data logout task
 *
 * @property passcodeRepository
 */
class ClearPasscodeDataLogoutTask @Inject constructor(
    private val passcodeRepository: PasscodeRepository,
    private val disablePasscodeUseCase: DisablePasscodeUseCase,
) : LogoutTask {

    // The passcode protects the device, so an account switch must keep it.
    override val runsOnAccountSwitch = false

    /**
     * Invoke
     *
     */
    override suspend fun onLogoutSuccess() {
        disablePasscodeUseCase()
        passcodeRepository.setLocked(false)
        passcodeRepository.setFailedAttempts(0)
    }
}