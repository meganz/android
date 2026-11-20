package mega.privacy.android.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.RegisteredAccountsGateway
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.account.RegisteredAccount
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.MultiAccountRepository
import nz.mega.sdk.MegaApiJava
import javax.inject.Inject

/**
 * [MultiAccountRepository] backed by the registered accounts store, keyed by user handle.
 */
internal class MultiAccountRepositoryImpl @Inject constructor(
    private val registeredAccountsGateway: RegisteredAccountsGateway,
    private val megaApiGateway: MegaApiGateway,
    private val deviceGateway: DeviceGateway,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : MultiAccountRepository {

    override suspend fun registerCurrentAccount() = withContext(ioDispatcher) {
        val userId = megaApiGateway.myUserHandle.takeIf { it != MegaApiJava.INVALID_HANDLE }
            ?.let(::UserId) ?: return@withContext
        val email = megaApiGateway.accountEmail?.takeIf { it.isNotBlank() } ?: return@withContext
        val session = megaApiGateway.dumpSession?.takeIf { it.isNotBlank() } ?: return@withContext
        val loginTime = deviceGateway.getCurrentTimeInMillis()
        registeredAccountsGateway.updateAccount(userId) { existing ->
            RegisteredAccount(
                userId = userId,
                email = email,
                session = session,
                fullName = existing?.fullName,
                accountType = existing?.accountType,
                lastLoginTime = loginTime,
            )
        }
    }

    override suspend fun getRegisteredAccounts(): List<RegisteredAccount> =
        withContext(ioDispatcher) { registeredAccountsGateway.getAccounts() }

    override suspend fun getAccount(userId: UserId): RegisteredAccount? =
        withContext(ioDispatcher) { registeredAccountsGateway.getAccount(userId) }

    override suspend fun removeAccount(userId: UserId) = withContext(ioDispatcher) {
        registeredAccountsGateway.removeAccount(userId)
    }

    override suspend fun saveAccountType(userId: UserId, accountType: AccountType) =
        withContext(ioDispatcher) {
            registeredAccountsGateway.updateAccount(userId) {
                it?.copy(accountType = accountType)
            }
        }

    override suspend fun saveAccountFullName(userId: UserId, fullName: String) =
        withContext(ioDispatcher) {
            registeredAccountsGateway.updateAccount(userId) {
                it?.copy(fullName = fullName.ifBlank { null })
            }
        }
}
