package mega.privacy.android.domain.usecase.login

import mega.privacy.android.domain.repository.AccountRepository
import mega.privacy.android.domain.repository.security.LoginRepository
import javax.inject.Inject

/**
 * Finishes a logout clean-up that did not finish, for example because the app was stopped after
 * the server logout. Without it, the local data of the logged out account, such as the offline
 * files, stays on the device and the next account can see it.
 */
class CompletePendingLogoutCleanupUseCase @Inject constructor(
    private val loginRepository: LoginRepository,
    private val accountRepository: AccountRepository,
    private val localLogoutAppUseCase: LocalLogoutAppUseCase,
) {

    /**
     * Invoke.
     *
     * Does nothing when credentials are stored. If the login with the stored credentials fails
     * because the session is no longer valid, the login failure runs the clean-up. If the login
     * succeeds, the account was not logged out and no clean-up is necessary.
     */
    suspend operator fun invoke() {
        if (!loginRepository.isLogoutCleanupPending()) return
        if (accountRepository.getAccountCredentials() != null) return
        localLogoutAppUseCase()
    }
}
