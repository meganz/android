package mega.privacy.android.domain.usecase.passcode

import mega.privacy.android.domain.repository.security.PasscodeRepository
import javax.inject.Inject

/**
 * Clear the app paused time without evaluating the passcode lock.
 *
 * Use it when the app returns to the foreground and the passcode check is skipped, so that a
 * paused time from that background period is not used by a later lock evaluation.
 */
class ClearAppPausedTimeUseCase @Inject constructor(
    private val passcodeRepository: PasscodeRepository,
) {
    /**
     * Invoke
     */
    suspend operator fun invoke() {
        passcodeRepository.setLastPausedTime(null)
    }
}
