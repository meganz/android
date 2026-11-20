package mega.privacy.android.data.di

import android.content.Context
import android.provider.Settings
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.google.crypto.tink.StreamingAead
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.data.cryptography.FileStreamingAeadFactory
import mega.privacy.android.data.database.LegacyDatabaseMigration
import mega.privacy.android.data.database.MegaDatabase
import mega.privacy.android.data.database.MegaDatabaseConstant
import mega.privacy.android.data.database.SQLCipherManager
import mega.privacy.android.data.database.chat.CHAT_DATABASE_NAME
import mega.privacy.android.data.database.chat.ChatDatabase
import mega.privacy.android.data.database.dao.ActiveTransferGroupDao
import mega.privacy.android.data.database.dao.BackupDao
import mega.privacy.android.data.database.dao.CameraUploadsRecordDao
import mega.privacy.android.data.database.dao.ChatPendingChangesDao
import mega.privacy.android.data.database.dao.CompletedTransferDao
import mega.privacy.android.data.database.dao.ContactDao
import mega.privacy.android.data.database.dao.FolderPreferenceDao
import mega.privacy.android.data.database.dao.HomeWidgetConfigurationDao
import mega.privacy.android.data.database.dao.LastPageViewedInPdfDao
import mega.privacy.android.data.database.dao.MediaPlaybackInfoDao
import mega.privacy.android.data.database.dao.MediaPlaybackSpeedDao
import mega.privacy.android.data.database.dao.NonContactDao
import mega.privacy.android.data.database.dao.OfflineDao
import mega.privacy.android.data.database.dao.PendingTransferDao
import mega.privacy.android.data.database.dao.RecentSearchDao
import mega.privacy.android.data.database.dao.RecentlyUsedDao
import mega.privacy.android.data.database.dao.RecentlyUsedTypeDao
import mega.privacy.android.data.database.dao.RecentlyViewedLinkDao
import mega.privacy.android.data.database.dao.RegisteredAccountDao
import mega.privacy.android.data.database.dao.SyncShownNotificationDao
import mega.privacy.android.data.database.dao.SyncSolvedIssuesDao
import mega.privacy.android.data.database.dao.TextEditorScrollDao
import mega.privacy.android.data.database.dao.TypedMessageDao
import mega.privacy.android.data.database.dao.UserPausedSyncsDao
import mega.privacy.android.data.database.dao.VideoRecentlyWatchedDao
import mega.privacy.android.data.database.multiaccount.MULTI_ACCOUNT_DATABASE_NAME
import mega.privacy.android.data.database.multiaccount.MULTI_ACCOUNT_DATABASE_PASSPHRASE
import mega.privacy.android.data.database.multiaccount.MultiAccountDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import timber.log.Timber
import java.io.File
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object RoomDatabaseModule {

    @Provides
    @Singleton
    @Named("database_passphrase")
    fun provideDatabasePassphrase(
        sqlCipherManager: SQLCipherManager,
    ): ByteArray? {
        return try {
            sqlCipherManager.getPassphrase()
        } catch (e: Exception) {
            Timber.e(e, "Failed to migrate database to secure database")
            null
        }
    }

    @Provides
    @Singleton
    internal fun provideMegaDatabase(
        @ApplicationContext applicationContext: Context,
        legacyDatabaseMigration: LegacyDatabaseMigration,
        sqlCipherManager: SQLCipherManager,
        @Named("database_passphrase") passphrase: ByteArray?,
    ): MegaDatabase {
        return try {
            if (passphrase == null) throw NullPointerException("Passphrase is null")
            sqlCipherManager.migrateToSecureDatabase(MegaDatabaseConstant.DATABASE_NAME, passphrase)
            MegaDatabase.init(
                applicationContext,
                SupportOpenHelperFactory(passphrase, null, false),
                legacyDatabaseMigration
            )
        } catch (e: Exception) {
            sqlCipherManager.destructSecureDatabase(MegaDatabaseConstant.DATABASE_NAME)
            MegaDatabase.init(
                applicationContext,
                FrameworkSQLiteOpenHelperFactory(),
                legacyDatabaseMigration
            )
        }
    }

    @Provides
    @Singleton
    internal fun provideChatDatabase(
        @ApplicationContext applicationContext: Context,
        @Named("database_passphrase") passphrase: ByteArray?,
        sqlCipherManager: SQLCipherManager,
    ): ChatDatabase {
        return try {
            if (passphrase == null) throw NullPointerException("Passphrase is null")
            sqlCipherManager.migrateToSecureDatabase(CHAT_DATABASE_NAME, passphrase)
            ChatDatabase.init(
                applicationContext,
                SupportOpenHelperFactory(passphrase, null, false),
            )
        } catch (e: Exception) {
            sqlCipherManager.destructSecureDatabase(CHAT_DATABASE_NAME)
            ChatDatabase.init(
                applicationContext,
                FrameworkSQLiteOpenHelperFactory(),
            )
        }
    }

    /**
     * Reuses the passphrase of the other databases, because a second call to
     * [SQLCipherManager.getPassphrase] on a fresh install could generate and store a different one.
     */
    @Provides
    @Singleton
    @Named(MULTI_ACCOUNT_DATABASE_PASSPHRASE)
    internal fun provideMultiAccountDatabasePassphrase(
        @Named("database_passphrase") passphrase: ByteArray?,
        sqlCipherManager: SQLCipherManager,
    ): ByteArray? = passphrase.takeUnless { sqlCipherManager.isPassphraseUnreadable() }

    /**
     * Unlike the other databases, the encrypted file is kept when the passphrase cannot be read,
     * because it holds the only copy of the sessions of the other accounts. When the passphrase can
     * be read but the file cannot be opened, the file is reset like MegaDatabase.
     */
    @Provides
    @Singleton
    internal fun provideMultiAccountDatabase(
        @ApplicationContext applicationContext: Context,
        @Named(MULTI_ACCOUNT_DATABASE_PASSPHRASE) passphrase: ByteArray?,
        sqlCipherManager: SQLCipherManager,
    ): MultiAccountDatabase {
        if (passphrase == null) {
            Timber.w("No passphrase, the multi-account database uses its unencrypted fallback")
            return MultiAccountDatabase.initFallback(applicationContext)
        }
        return try {
            sqlCipherManager.migrateToSecureDatabase(MULTI_ACCOUNT_DATABASE_NAME, passphrase)
            MultiAccountDatabase.init(
                applicationContext,
                SupportOpenHelperFactory(passphrase, null, false),
            )
        } catch (e: Exception) {
            // The passphrase can be read, so the file itself is damaged. The fallback is not used
            // here, because the merger would merge it into itself and delete it.
            Timber.e(e, "Failed to open the multi-account database, it is reset")
            sqlCipherManager.destructSecureDatabase(MULTI_ACCOUNT_DATABASE_NAME)
            MultiAccountDatabase.init(
                applicationContext,
                FrameworkSQLiteOpenHelperFactory(),
            )
        }
    }

    @Provides
    @Singleton
    internal fun provideRegisteredAccountDao(database: MultiAccountDatabase): RegisteredAccountDao =
        database.registeredAccountDao()

    @Provides
    @Singleton
    internal fun provideSupportSQLiteOpenHelper(database: MegaDatabase): SupportSQLiteOpenHelper =
        database.openHelper

    @Provides
    @Singleton
    internal fun provideContactDao(database: MegaDatabase): ContactDao = database.contactDao()

    @Provides
    @Singleton
    internal fun provideNonContactDao(database: MegaDatabase): NonContactDao =
        database.nonContactDao()

    @Provides
    @Singleton
    internal fun provideCompletedTransferDao(database: MegaDatabase): CompletedTransferDao =
        database.completedTransferDao()

    @Provides
    @Singleton
    internal fun provideActiveTransferGroupDao(database: MegaDatabase): ActiveTransferGroupDao =
        database.activeTransferGroupsDao()

    @Provides
    @Singleton
    internal fun provideBackupDao(database: MegaDatabase): BackupDao =
        database.backupDao()

    @Provides
    @Singleton
    internal fun provideCameraUploadsRecordDao(database: MegaDatabase): CameraUploadsRecordDao =
        database.cameraUploadsRecordDao()

    @Provides
    @Singleton
    internal fun provideChatPendingChangesDao(database: MegaDatabase): ChatPendingChangesDao =
        database.chatPendingChangesDao()

    @Provides
    @Singleton
    @Named("aes_key")
    internal fun provideAesKey(): ByteArray {
        val key = Settings.Secure.ANDROID_ID + "fkvn8 w4y*(NC\$G*(G($*GR*(#)*huio4h389\$G"
        return key.toByteArray().copyOfRange(0, 32)
    }

    @Provides
    @Singleton
    internal fun providePassphraseFile(
        @ApplicationContext context: Context,
    ): File = File(context.filesDir, MegaDatabaseConstant.PASSPHRASE_FILE_NAME)

    @Provides
    @Singleton
    internal fun provideFileStreamingAead(
        factory: FileStreamingAeadFactory,
    ): StreamingAead? = factory()

    @Provides
    @Singleton
    internal fun provideOfflineDao(database: MegaDatabase): OfflineDao =
        database.offlineDao()

    @Provides
    @Singleton
    internal fun provideSyncSolvedIssuesDao(database: MegaDatabase): SyncSolvedIssuesDao =
        database.syncSolvedIssuesDao()

    @Provides
    @Singleton
    internal fun provideUserPausedSyncDao(database: MegaDatabase): UserPausedSyncsDao =
        database.userPausedSyncDao()

    @Provides
    @Singleton
    internal fun provideSyncShownNotificationDao(database: MegaDatabase): SyncShownNotificationDao =
        database.syncShownNotificationDao()

    @Provides
    @Singleton
    internal fun provideTypedMessageRequestDao(chatDatabase: ChatDatabase): TypedMessageDao =
        chatDatabase.typedMessageDao()

    @Provides
    @Singleton
    internal fun provideVideoRecentlyWatchedDao(database: MegaDatabase): VideoRecentlyWatchedDao =
        database.videoRecentlyWatchedDao()

    @Provides
    @Singleton
    internal fun providePendingTransferDao(database: MegaDatabase): PendingTransferDao =
        database.pendingTransferDao()

    @Provides
    @Singleton
    internal fun provideLastPageViewedInPdfDao(database: MegaDatabase): LastPageViewedInPdfDao =
        database.lastPageViewedInPdfDao()

    @Provides
    @Singleton
    internal fun provideMediaPlaybackInfoDao(database: MegaDatabase): MediaPlaybackInfoDao =
        database.mediaPlaybackInfoDao()

    @Provides
    @Singleton
    internal fun provideMediaPlaybackSpeedDao(database: MegaDatabase): MediaPlaybackSpeedDao =
        database.mediaPlaybackSpeedDao()

    @Provides
    fun provideHomeWidgetConfigurationDao(database: MegaDatabase): HomeWidgetConfigurationDao =
        database.homeWidgetConfigurationDao()

    @Provides
    @Singleton
    internal fun provideRecentSearchDao(database: MegaDatabase): RecentSearchDao =
        database.recentSearchDao()

    @Provides
    @Singleton
    internal fun provideRecentlyUsedDao(database: MegaDatabase): RecentlyUsedDao =
        database.recentlyUsedDao()

    @Provides
    @Singleton
    internal fun provideRecentlyUsedTypeDao(database: MegaDatabase): RecentlyUsedTypeDao =
        database.recentlyUsedTypeDao()

    @Provides
    @Singleton
    internal fun provideTextEditorScrollDao(database: MegaDatabase): TextEditorScrollDao =
        database.textEditorScrollDao()

    @Provides
    @Singleton
    internal fun provideFolderPreferenceDao(database: MegaDatabase): FolderPreferenceDao =
        database.folderPreferenceDao()

    @Provides
    @Singleton
    internal fun provideRecentlyViewedLinkDao(database: MegaDatabase): RecentlyViewedLinkDao =
        database.recentlyViewedLinkDao()
}
