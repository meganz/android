package mega.privacy.android.data.gateway

import mega.privacy.android.domain.entity.account.RegisteredAccount
import mega.privacy.android.domain.entity.user.UserId

/**
 * Storage of the accounts registered on this device, keyed by user handle.
 */
internal interface RegisteredAccountsGateway {

    /**
     * Get all registered accounts.
     */
    suspend fun getAccounts(): List<RegisteredAccount>

    /**
     * Get the registered account with [userId], or null when it is not registered.
     */
    suspend fun getAccount(userId: UserId): RegisteredAccount?

    /**
     * Replace the account with [userId] by the result of [transform] in one atomic edit.
     *
     * @param transform Receives the stored account, or null when it is not registered, and returns
     * the account to store, or null to leave the store unchanged.
     */
    suspend fun updateAccount(
        userId: UserId,
        transform: (RegisteredAccount?) -> RegisteredAccount?,
    )

    /**
     * Remove the account with [userId]. When no account was registered on this device, the
     * database is not created.
     */
    suspend fun removeAccount(userId: UserId)
}
