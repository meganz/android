package mega.privacy.android.domain.repository

import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.account.AccountSession
import mega.privacy.android.domain.entity.account.RegisteredAccount
import mega.privacy.android.domain.entity.user.UserId

/**
 * Accounts signed in on this device, identified by user handle. The stored credentials hold only
 * the active account, so this registry is the source for switching to another account.
 */
interface MultiAccountRepository {

    /**
     * Registers the signed-in account with its current email, session and login time. If the
     * account is already registered, its name and account type are kept.
     */
    suspend fun registerCurrentAccount()

    /**
     * Registers an account that is not signed in, with its login time. If the account is already
     * registered, its name and account type are kept.
     *
     * @param userId User handle of the account.
     * @param email Email of the account.
     * @param session Session of the account.
     */
    suspend fun registerAccount(userId: UserId, email: String, session: String)

    /**
     * Get all registered accounts.
     */
    suspend fun getRegisteredAccounts(): List<RegisteredAccount>

    /**
     * Get a registered account by its user handle, or null when it is not registered.
     *
     * @param userId User handle of the account.
     */
    suspend fun getAccount(userId: UserId): RegisteredAccount?

    /**
     * Remove a registered account. Only the entry is removed, not the local data of the account.
     *
     * @param userId User handle of the account to remove.
     */
    suspend fun removeAccount(userId: UserId)

    /**
     * Record the account type seen while the account was signed in. Does nothing when the account
     * is not registered.
     *
     * @param userId User handle of the account.
     * @param accountType The account type to store.
     */
    suspend fun saveAccountType(userId: UserId, accountType: AccountType)

    /**
     * Record the full name of the account. Does nothing when the account is not registered.
     *
     * @param userId User handle of the account.
     * @param fullName The full name to store. A blank name is stored as unknown.
     */
    suspend fun saveAccountFullName(userId: UserId, fullName: String)

    /**
     * Log in to an account to add, without affecting the signed-in account.
     *
     * @param email Email of the account.
     * @param password Password of the account.
     * @param pin 2FA code, or null when the account has no 2FA.
     * @return The session of the account. It stays valid, so the app can switch to it.
     * @throws mega.privacy.android.domain.exception.LoginException When the login fails.
     * @throws java.util.concurrent.TimeoutException When the request does not finish in 30 s.
     */
    suspend fun logInToAccountToAdd(email: String, password: String, pin: String?): AccountSession

    /**
     * Check on the server that [session] can be used, without affecting the signed-in account.
     *
     * @param session Session of the account.
     * @throws mega.privacy.android.domain.exception.LoginLoggedOutFromOtherLocation When the server
     * rejects the session.
     * @throws java.util.concurrent.TimeoutException When the request does not finish in 30 s.
     */
    suspend fun validateSession(session: String)

    /**
     * Log out [session] on the server, without affecting the signed-in account. A session that is
     * already invalid is treated as logged out.
     *
     * @param session Session of an account that is not signed in.
     * @throws IllegalArgumentException When [session] is the session of the signed-in account.
     */
    suspend fun logOutSession(session: String)
}
