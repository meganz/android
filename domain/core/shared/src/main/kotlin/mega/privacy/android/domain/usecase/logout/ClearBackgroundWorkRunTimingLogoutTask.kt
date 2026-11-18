package mega.privacy.android.domain.usecase.logout

import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.usecase.backgroundwork.ClearBackgroundWorkRunTimingUseCase
import javax.inject.Inject

/**
 * Clears the run timing of every kind of background work on logout, because the store survives
 * logout and the next account must not be measured against the previous account's runs.
 */
class ClearBackgroundWorkRunTimingLogoutTask @Inject constructor(
    private val clearBackgroundWorkRunTimingUseCase: ClearBackgroundWorkRunTimingUseCase,
) : LogoutTask {

    override suspend fun onLogoutSuccess() {
        BackgroundWorkKind.entries.forEach { clearBackgroundWorkRunTimingUseCase(it) }
    }
}
