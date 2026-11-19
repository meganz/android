package mega.privacy.android.domain.usecase.logout

import mega.privacy.android.domain.usecase.backgroundwork.ClearAllBackgroundWorkRunTimingUseCase
import javax.inject.Inject

/**
 * Clears all stored run timing data on logout, because the store survives logout and the next
 * account must start without the previous account's runs, long-late count or prompt dismissal.
 */
class ClearBackgroundWorkRunTimingLogoutTask @Inject constructor(
    private val clearAllBackgroundWorkRunTimingUseCase: ClearAllBackgroundWorkRunTimingUseCase,
) : LogoutTask {

    override suspend fun onLogoutSuccess() {
        clearAllBackgroundWorkRunTimingUseCase()
    }
}
