package mega.privacy.android.domain.usecase.logout

import mega.privacy.android.domain.usecase.login.ClearRestoreDataAndOptInUseCase
import javax.inject.Inject

/**
 * Clear restore data logout task
 *
 * [mega.privacy.android.domain.usecase.login.LocalLogoutAppUseCase] also clears the restore data
 * and the restore opt-in, but on a user logout it is only reached through the chat SDK logout
 * callback. Clearing here as well means a missed callback cannot leave a restore credential or
 * restore material that signs the user back in after a device restore.
 */
class ClearRestoreDataLogoutTask @Inject constructor(
    private val clearRestoreDataAndOptInUseCase: ClearRestoreDataAndOptInUseCase,
) : LogoutTask {

    override suspend fun onLogoutSuccess() {
        clearRestoreDataAndOptInUseCase()
    }
}
