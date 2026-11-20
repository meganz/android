package mega.privacy.android.data.database.multiaccount

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mega.privacy.android.data.database.dao.RegisteredAccountDao
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * Moves the accounts that were registered in the unencrypted fallback database into the encrypted
 * database once the passphrase can be read again, then deletes the fallback, so that the sessions
 * do not stay in plaintext on disk.
 */
@Singleton
internal class MultiAccountFallbackMerger @Inject constructor(
    @ApplicationContext private val context: Context,
    @Named(MULTI_ACCOUNT_DATABASE_PASSPHRASE) private val passphrase: ByteArray?,
    private val registeredAccountDao: RegisteredAccountDao,
) {
    private val mutex = Mutex()

    @Volatile
    private var isDone = false

    /**
     * Merge the fallback database the first time it is called in this process.
     */
    suspend fun mergeOnce() {
        if (isDone) return
        mutex.withLock {
            if (isDone) return
            // Without a passphrase the fallback is the open database, so there is no target.
            if (passphrase != null && fallbackFileExists()) {
                // A failure keeps the fallback file, so that the next process start tries again.
                runCatching { merge() }
                    .onFailure { Timber.e(it, "Failed to merge the multi-account fallback") }
            }
            isDone = true
        }
    }

    private fun fallbackFileExists() =
        context.getDatabasePath(MULTI_ACCOUNT_FALLBACK_DATABASE_NAME).exists()

    private suspend fun merge() {
        val fallback = MultiAccountDatabase.initFallback(context)
        val accounts = try {
            fallback.registeredAccountDao().getAll()
        } finally {
            fallback.close()
        }
        accounts.forEach { account ->
            registeredAccountDao.update(account.userHandle) { stored ->
                when {
                    stored == null -> account
                    // The account with the later login has the newer session. Its name and type
                    // can still be unknown, because the fallback started empty.
                    account.lastLoginTime > stored.lastLoginTime -> account.copy(
                        fullName = account.fullName ?: stored.fullName,
                        accountType = account.accountType ?: stored.accountType,
                    )

                    else -> null
                }
            }
        }
        context.deleteDatabase(MULTI_ACCOUNT_FALLBACK_DATABASE_NAME)
        Timber.i("Merged ${accounts.size} accounts from the multi-account fallback")
    }
}
