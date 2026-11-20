package mega.privacy.android.domain.repository

import mega.privacy.android.domain.entity.AccountType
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
}
