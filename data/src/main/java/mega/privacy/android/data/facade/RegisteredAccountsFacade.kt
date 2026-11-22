package mega.privacy.android.data.facade

import android.content.Context
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.data.database.dao.RegisteredAccountDao
import mega.privacy.android.data.database.multiaccount.MULTI_ACCOUNT_DATABASE_NAME
import mega.privacy.android.data.database.multiaccount.MULTI_ACCOUNT_FALLBACK_DATABASE_NAME
import mega.privacy.android.data.database.multiaccount.MultiAccountFallbackMerger
import mega.privacy.android.data.gateway.RegisteredAccountsGateway
import mega.privacy.android.data.mapper.multiaccount.RegisteredAccountEntityMapper
import mega.privacy.android.data.mapper.multiaccount.RegisteredAccountModelMapper
import mega.privacy.android.domain.entity.account.RegisteredAccount
import mega.privacy.android.domain.entity.user.UserId
import javax.inject.Inject

/**
 * [RegisteredAccountsGateway] backed by the multi-account database.
 */
internal class RegisteredAccountsFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    private val registeredAccountDao: Lazy<RegisteredAccountDao>,
    private val multiAccountFallbackMerger: Lazy<MultiAccountFallbackMerger>,
    private val registeredAccountModelMapper: RegisteredAccountModelMapper,
    private val registeredAccountEntityMapper: RegisteredAccountEntityMapper,
) : RegisteredAccountsGateway {

    override suspend fun getAccounts(): List<RegisteredAccount> =
        dao().getAll().map { registeredAccountModelMapper(it) }

    override suspend fun getAccount(userId: UserId): RegisteredAccount? =
        dao().getByUserHandle(userId.id)?.let { registeredAccountModelMapper(it) }

    override suspend fun updateAccount(
        userId: UserId,
        transform: (RegisteredAccount?) -> RegisteredAccount?,
    ) = dao().update(userId.id) { entity ->
        transform(entity?.let { registeredAccountModelMapper(it) })
            ?.let { registeredAccountEntityMapper(it) }
    }

    override suspend fun removeAccount(userId: UserId) {
        // Every logout removes the account, so without this check the first logout would create
        // the database also on devices where no account was ever registered.
        if (!databaseExists()) return
        dao().deleteByUserHandle(userId.id)
    }

    // The accounts registered while encryption was unavailable must be read before any access.
    // The database opens here, on the caller's IO dispatcher, not when this class is injected.
    private suspend fun dao(): RegisteredAccountDao {
        multiAccountFallbackMerger.get().mergeOnce()
        return registeredAccountDao.get()
    }

    private fun databaseExists() =
        listOf(MULTI_ACCOUNT_DATABASE_NAME, MULTI_ACCOUNT_FALLBACK_DATABASE_NAME)
            .any { context.getDatabasePath(it).exists() }
}
