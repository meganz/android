package mega.privacy.android.domain.usecase.logout

import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.logging.Log
import mega.privacy.android.domain.repository.AccountRepository
import mega.privacy.android.domain.repository.MultiAccountRepository
import javax.inject.Inject

/**
 * Removes the account that logs out from the registered accounts, because its session is no longer
 * valid after a logout.
 */
class RemoveRegisteredAccountLogoutTask @Inject constructor(
    private val accountRepository: AccountRepository,
    private val multiAccountRepository: MultiAccountRepository,
) : LogoutTask {

    // An account switch keeps the session of the outgoing account, so the account stays listed.
    override val runsOnAccountSwitch = false

    // Read in onPreLogout, because the logout clears the credentials.
    @Volatile
    private var loggingOutUserId: UserId? = null

    // LogoutUseCase stops the logout when onPreLogout throws, so a read error is only logged.
    // The account then stays in the account list, and the user can remove it there.
    override suspend fun onPreLogout() {
        loggingOutUserId = runCatching {
            accountRepository.getAccountCredentials()?.myHandle?.toLongOrNull()?.let(::UserId)
        }.onFailure { Log.e("Failed to read the account that logs out", it) }.getOrNull()
    }

    override suspend fun onLogoutSuccess() {
        val userId = loggingOutUserId ?: return
        loggingOutUserId = null
        multiAccountRepository.removeAccount(userId)
    }

    override suspend fun onLogoutFailed(throwable: Throwable) {
        loggingOutUserId = null
    }
}
