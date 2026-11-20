package mega.privacy.android.data.database.multiaccount

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import mega.privacy.android.data.database.dao.RegisteredAccountDao
import mega.privacy.android.data.database.entity.multiaccount.RegisteredAccountEntity

/**
 * Device-level database for the multi-account feature, such as the accounts signed in on this
 * device. It is separate from [mega.privacy.android.data.database.MegaDatabase], because a logout
 * clears the data of the account and this data must stay.
 */
@Database(
    entities = [RegisteredAccountEntity::class],
    version = DATABASE_VERSION,
    exportSchema = true,
)
internal abstract class MultiAccountDatabase : RoomDatabase() {

    /**
     * Registered account dao
     */
    abstract fun registeredAccountDao(): RegisteredAccountDao

    companion object {

        /**
         * Create the database. Room opens the file at the first query.
         *
         * @param factory Opens the file. A SQLCipher factory makes the database encrypted.
         */
        fun init(
            context: Context,
            factory: SupportSQLiteOpenHelper.Factory,
        ): MultiAccountDatabase = build(context, factory, MULTI_ACCOUNT_DATABASE_NAME)

        /**
         * Create the unencrypted database that is used while the passphrase cannot be read.
         */
        fun initFallback(context: Context): MultiAccountDatabase = build(
            context,
            FrameworkSQLiteOpenHelperFactory(),
            MULTI_ACCOUNT_FALLBACK_DATABASE_NAME,
        )

        // Both databases are created here, so a manual migration must be added in this builder,
        // otherwise an old fallback file cannot be opened and is never merged.
        private fun build(
            context: Context,
            factory: SupportSQLiteOpenHelper.Factory,
            name: String,
        ): MultiAccountDatabase = Room.databaseBuilder(
            context,
            MultiAccountDatabase::class.java,
            name
        ).openHelperFactory(factory).build()
    }
}

/**
 * Multi-account database name
 */
const val MULTI_ACCOUNT_DATABASE_NAME = "multi_account_database"

/**
 * Name of the unencrypted database that is used while the passphrase cannot be read, so that the
 * encrypted database is kept until encryption is available again.
 */
const val MULTI_ACCOUNT_FALLBACK_DATABASE_NAME = "multi_account_database_unencrypted"

/**
 * Qualifier of the passphrase of the multi-account database, which is null when the passphrase
 * cannot be read.
 */
internal const val MULTI_ACCOUNT_DATABASE_PASSPHRASE = "multi_account_database_passphrase"

/**
 * Registered accounts table name
 */
const val TABLE_REGISTERED_ACCOUNT = "registered_account"

private const val DATABASE_VERSION = 1
