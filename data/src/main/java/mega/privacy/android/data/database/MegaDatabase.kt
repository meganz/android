package mega.privacy.android.data.database

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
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
import mega.privacy.android.data.database.dao.SyncShownNotificationDao
import mega.privacy.android.data.database.dao.SyncSolvedIssuesDao
import mega.privacy.android.data.database.dao.TextEditorScrollDao
import mega.privacy.android.data.database.dao.UserPausedSyncsDao
import mega.privacy.android.data.database.dao.VideoRecentlyWatchedDao
import mega.privacy.android.data.database.entity.ActiveTransferActionGroupEntity
import mega.privacy.android.data.database.entity.BackupEntity
import mega.privacy.android.data.database.entity.CameraUploadsRecordEntity
import mega.privacy.android.data.database.entity.ChatPendingChangesEntity
import mega.privacy.android.data.database.entity.CompletedTransferEntity
import mega.privacy.android.data.database.entity.CompletedTransferEntityLegacy
import mega.privacy.android.data.database.entity.ContactEntity
import mega.privacy.android.data.database.entity.FolderPreferenceEntity
import mega.privacy.android.data.database.entity.HomeWidgetConfigurationEntity
import mega.privacy.android.data.database.entity.LastPageViewedInPdfEntity
import mega.privacy.android.data.database.entity.MediaPlaybackInfoEntity
import mega.privacy.android.data.database.entity.MediaPlaybackSpeedEntity
import mega.privacy.android.data.database.entity.NonContactEntity
import mega.privacy.android.data.database.entity.OfflineEntity
import mega.privacy.android.data.database.entity.PendingTransferEntity
import mega.privacy.android.data.database.entity.RecentSearchEntity
import mega.privacy.android.data.database.entity.RecentlyUsedEntity
import mega.privacy.android.data.database.entity.RecentlyUsedTypeEntity
import mega.privacy.android.data.database.entity.RecentlyViewedLinkEntity
import mega.privacy.android.data.database.entity.SyncShownNotificationEntity
import mega.privacy.android.data.database.entity.SyncSolvedIssueEntity
import mega.privacy.android.data.database.entity.TextEditorScrollEntity
import mega.privacy.android.data.database.entity.UserPausedSyncEntity
import mega.privacy.android.data.database.entity.VideoRecentlyWatchedEntity
import mega.privacy.android.data.database.spec.AutoMigrationDeleteActiveTransfersSpec
import mega.privacy.android.data.database.spec.AutoMigrationSpec100to101
import mega.privacy.android.data.database.spec.AutoMigrationSpec102to103
import mega.privacy.android.data.database.spec.AutoMigrationSpec118to119
import mega.privacy.android.data.database.spec.AutoMigrationSpec126to127
import mega.privacy.android.data.database.spec.AutoMigrationSpec128to129
import mega.privacy.android.data.database.spec.AutoMigrationSpec73to74
import mega.privacy.android.data.database.spec.AutoMigrationSpec81to82
import mega.privacy.android.data.database.spec.AutoMigrationSpec95to96
import timber.log.Timber

@Database(
    entities = [
        ContactEntity::class,
        NonContactEntity::class,
        CompletedTransferEntity::class,
        CompletedTransferEntityLegacy::class,
        ActiveTransferActionGroupEntity::class,
        BackupEntity::class,
        OfflineEntity::class,
        SyncSolvedIssueEntity::class,
        UserPausedSyncEntity::class,
        CameraUploadsRecordEntity::class,
        ChatPendingChangesEntity::class,
        VideoRecentlyWatchedEntity::class,
        PendingTransferEntity::class,
        SyncShownNotificationEntity::class,
        LastPageViewedInPdfEntity::class,
        MediaPlaybackInfoEntity::class,
        MediaPlaybackSpeedEntity::class,
        HomeWidgetConfigurationEntity::class,
        RecentSearchEntity::class,
        RecentlyUsedTypeEntity::class,
        RecentlyUsedEntity::class,
        RecentlyViewedLinkEntity::class,
        TextEditorScrollEntity::class,
        FolderPreferenceEntity::class,
    ],
    version = MegaDatabaseConstant.DATABASE_VERSION,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(69, 70),
        AutoMigration(72, 73),
        AutoMigration(73, 74, spec = AutoMigrationSpec73to74::class),
        AutoMigration(78, 79),
        AutoMigration(79, 80),
        AutoMigration(80, 81),
        AutoMigration(81, 82, spec = AutoMigrationSpec81to82::class),
        AutoMigration(82, 83),
        AutoMigration(83, 84),
        AutoMigration(84, 85),
        AutoMigration(86, 87),
        AutoMigration(87, 88),
        AutoMigration(88, 89),
        AutoMigration(89, 90),
        AutoMigration(90, 91),
        AutoMigration(91, 92),
        AutoMigration(92, 93),
        AutoMigration(93, 94),
        AutoMigration(94, 95),
        AutoMigration(95, 96, spec = AutoMigrationSpec95to96::class),
        AutoMigration(96, 97),
        AutoMigration(97, 98),
        AutoMigration(98, 99),
        AutoMigration(99, 100),
        AutoMigration(100, 101, spec = AutoMigrationSpec100to101::class),
        AutoMigration(101, 102),
        AutoMigration(102, 103, spec = AutoMigrationSpec102to103::class),
        AutoMigration(103, 104),
        AutoMigration(104, 105),
        AutoMigration(105, 106),
        AutoMigration(106, 107),
        AutoMigration(108, 109),
        AutoMigration(109, 110),
        AutoMigration(112, 113),
        AutoMigration(113, 114),
        AutoMigration(114, 115),
        AutoMigration(115, 116),
        AutoMigration(116, 117),
        AutoMigration(117, 118, spec = AutoMigrationDeleteActiveTransfersSpec::class),
        AutoMigration(118, 119, spec = AutoMigrationSpec118to119::class),
        AutoMigration(121, 122),
        AutoMigration(122, 123),
        AutoMigration(123, 124),
        AutoMigration(126, 127, spec = AutoMigrationSpec126to127::class),
        AutoMigration(127, 128),
        AutoMigration(128, 129, spec = AutoMigrationSpec128to129::class),
        AutoMigration(129, 130),
    ],
)
internal abstract class MegaDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao

    abstract fun nonContactDao(): NonContactDao

    abstract fun completedTransferDao(): CompletedTransferDao


    abstract fun activeTransferGroupsDao(): ActiveTransferGroupDao

    abstract fun backupDao(): BackupDao

    abstract fun offlineDao(): OfflineDao

    abstract fun syncSolvedIssuesDao(): SyncSolvedIssuesDao

    abstract fun userPausedSyncDao(): UserPausedSyncsDao

    abstract fun syncShownNotificationDao(): SyncShownNotificationDao

    abstract fun cameraUploadsRecordDao(): CameraUploadsRecordDao

    abstract fun chatPendingChangesDao(): ChatPendingChangesDao

    abstract fun videoRecentlyWatchedDao(): VideoRecentlyWatchedDao

    abstract fun pendingTransferDao(): PendingTransferDao

    abstract fun lastPageViewedInPdfDao(): LastPageViewedInPdfDao

    abstract fun mediaPlaybackInfoDao(): MediaPlaybackInfoDao

    abstract fun mediaPlaybackSpeedDao(): MediaPlaybackSpeedDao

    abstract fun homeWidgetConfigurationDao(): HomeWidgetConfigurationDao

    abstract fun recentSearchDao(): RecentSearchDao

    abstract fun recentlyUsedDao(): RecentlyUsedDao

    abstract fun recentlyUsedTypeDao(): RecentlyUsedTypeDao

    abstract fun recentlyViewedLinkDao(): RecentlyViewedLinkDao

    abstract fun textEditorScrollDao(): TextEditorScrollDao

    abstract fun folderPreferenceDao(): FolderPreferenceDao

    companion object {

        /**
         * Init MegaDatabase
         *
         * @param context Context
         * @param factory SupportSQLiteOpenHelper.Factory
         * @param legacyDatabaseMigration LegacyDatabaseMigration
         */
        fun init(
            context: Context,
            factory: SupportSQLiteOpenHelper.Factory,
            legacyDatabaseMigration: LegacyDatabaseMigration,
        ): MegaDatabase = Room.databaseBuilder(
            context,
            MegaDatabase::class.java, MegaDatabaseConstant.DATABASE_NAME
        ).fallbackToDestructiveMigrationFrom(
            dropAllTables = true,
            startVersions = (1..66).toList()
                .toIntArray() // allow destructive migration for version 1 to 66
        ).addMigrations(*MIGRATIONS)
            .addCallback(SeedRecentlyUsedTypeCallback)
            .openHelperFactory(
                MegaOpenHelperFactor(
                    factory,
                    legacyDatabaseMigration
                )
            )
            .fallbackToDestructiveMigrationOnDowngrade(true)
            .build()

        /**
         * Seeds the recently_used_type lookup table on fresh install.
         * AutoMigrationSpec118to119 only runs on upgrade; this callback
         * ensures the seed data exists when the DB is created from scratch.
         */
        private object SeedRecentlyUsedTypeCallback : RoomDatabase.Callback() {
            override fun onCreate(connection: SupportSQLiteDatabase) {
                super.onCreate(connection)
                MegaDatabaseConstant.SEED_RECENTLY_USED_TYPE_SQL.forEach {
                    connection.execSQL(it)
                }
            }
        }

        private val MIGRATION_67_68 = object : Migration(67, 68) {
            override fun migrate(database: SupportSQLiteDatabase) {
            }
        }
        private val MIGRATION_68_69 = object : Migration(68, 69) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Migrate column completedtransfers.transferoffline from BOOLEAN to TEXT type
                database.beginTransaction()
                try {
                    database.execSQL("ALTER TABLE completedtransfers RENAME TO completedtransfers_old")
                    database.execSQL("CREATE TABLE IF NOT EXISTS `completedtransfers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT, `transferfilename` TEXT, `transfertype` TEXT, `transferstate` TEXT, `transfersize` TEXT, `transferhandle` TEXT, `transferpath` TEXT, `transferoffline` TEXT, `transfertimestamp` TEXT, `transfererror` TEXT, `transferoriginalpath` TEXT, `transferparenthandle` TEXT)")
                    database.execSQL("INSERT INTO completedtransfers(id, transferfilename, transfertype, transferstate, transfersize, transferhandle, transferpath, transferoffline, transfertimestamp, transfererror, transferoriginalpath, transferparenthandle) SELECT id, transferfilename, transfertype, transferstate, transfersize, transferhandle, transferpath, transferoffline, transfertimestamp, transfererror, transferoriginalpath, transferparenthandle FROM completedtransfers_old")
                    database.execSQL("DROP TABLE completedtransfers_old")
                    database.setTransactionSuccessful()
                } finally {
                    database.endTransaction()
                }
            }
        }
        private val MIGRATION_70_71 = object : Migration(70, 71) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("DROP TABLE IF EXISTS megacontacts")
            }
        }

        private val MIGRATION_71_72 = object : Migration(71, 72) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Migrate column syncrecords.sync_copyonly and sync_secondary from BOOLEAN to TEXT type
                database.beginTransaction()
                try {
                    database.execSQL("ALTER TABLE syncrecords RENAME TO syncrecords_old")
                    database.execSQL("CREATE TABLE IF NOT EXISTS `syncrecords` (`id` INTEGER PRIMARY KEY AUTOINCREMENT, `sync_filepath_origin` TEXT, `sync_filepath_new` TEXT, `sync_fingerprint_origin` TEXT, `sync_fingerprint_new` TEXT, `sync_timestamp` TEXT, `sync_filename` TEXT, `sync_longitude` TEXT, `sync_latitude` TEXT, `sync_state` INTEGER, `sync_type` INTEGER, `sync_handle` TEXT, `sync_copyonly` TEXT, `sync_secondary` TEXT)")
                    database.execSQL("INSERT INTO syncrecords(id, sync_filepath_origin, sync_filepath_new, sync_fingerprint_origin, sync_fingerprint_new, sync_timestamp, sync_state, sync_filename, sync_handle, sync_copyonly, sync_secondary, sync_type, sync_latitude, sync_longitude) SELECT id, sync_filepath_origin, sync_filepath_new, sync_fingerprint_origin, sync_fingerprint_new, sync_timestamp, sync_state, sync_filename, sync_handle, sync_copyonly, sync_secondary, sync_type, sync_latitude, sync_longitude FROM syncrecords_old")
                    database.execSQL("DROP TABLE syncrecords_old")
                    database.setTransactionSuccessful()
                } finally {
                    database.endTransaction()
                }
            }
        }

        private val MIGRATION_74_75 = object : Migration(74, 75) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Migrate Type and Rename column backups.delete_empty_subolders and backups.exclude_subolders and backups.outdated from BOOLEAN to TEXT type
                database.beginTransaction()
                try {
                    database.execSQL("ALTER TABLE backups RENAME TO backups_old")
                    database.execSQL("CREATE TABLE IF NOT EXISTS `backups` (`id` INTEGER PRIMARY KEY AUTOINCREMENT, `backup_id` TEXT NOT NULL, `backup_type` INTEGER NOT NULL, `target_node` TEXT NOT NULL, `local_folder` TEXT NOT NULL, `backup_name` TEXT NOT NULL, `state` INTEGER NOT NULL, `sub_state` INTEGER NOT NULL, `extra_data` TEXT NOT NULL, `start_timestamp` TEXT NOT NULL, `last_sync_timestamp` TEXT NOT NULL, `target_folder_path` TEXT NOT NULL, `exclude_subFolders` TEXT NOT NULL, `delete_empty_subFolders` TEXT NOT NULL, `outdated` TEXT NOT NULL)")
                    database.execSQL("INSERT INTO backups(id, backup_id, backup_type, target_node, local_folder, backup_name, state, sub_state, extra_data, start_timestamp, last_sync_timestamp, target_folder_path, exclude_subFolders, delete_empty_subFolders, outdated) SELECT id, backup_id, backup_type, target_node, local_folder, backup_name, state, sub_state, extra_data, start_timestamp, last_sync_timestamp, target_folder_path, exclude_subolders, delete_empty_subolders, outdated FROM backups_old")
                    database.execSQL("DROP TABLE backups_old")
                    database.setTransactionSuccessful()
                } finally {
                    database.endTransaction()
                }
            }
        }

        private val MIGRATION_75_76 = object : Migration(75, 76) {
            override fun migrate(database: SupportSQLiteDatabase) {
            }
        }

        private val MIGRATION_76_77 = object : Migration(76, 77) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Migrate Type and Rename column backups.delete_empty_subolders and backups.exclude_subolders and backups.outdated from BOOLEAN to TEXT type
                try {
                    database.execSQL("ALTER TABLE offline RENAME TO offline_old")
                    database.execSQL("CREATE TABLE IF NOT EXISTS offline (`id` INTEGER PRIMARY KEY AUTOINCREMENT, `handle` TEXT, `path` TEXT, `name` TEXT, `parentId` INTEGER, `type` TEXT, `incoming` INTEGER, `incomingHandle` TEXT, `lastModifiedTime` INTEGER)")
                    database.execSQL("INSERT INTO offline (id, handle, path, name, parentId, type, incoming, incomingHandle) SELECT id, handle, path, name, parentId, type, incoming, incomingHandle FROM offline_old")
                    database.execSQL("DROP TABLE offline_old")
                } catch (e: Exception) {
                    Timber.e(e)
                    database.execSQL("DROP TABLE IF EXISTS offline")
                    database.execSQL("CREATE TABLE IF NOT EXISTS offline (`id` INTEGER PRIMARY KEY AUTOINCREMENT, `handle` TEXT, `path` TEXT, `name` TEXT, `parentId` INTEGER, `type` TEXT, `incoming` INTEGER, `incomingHandle` TEXT, `lastModifiedTime` INTEGER)")
                }
            }
        }

        private val MIGRATION_77_78 = object : Migration(77, 78) {
            override fun migrate(database: SupportSQLiteDatabase) {
                //Hotfix for lastModifiedTime missing column in offline table issue
                //Certain users where missing the lastModifiedTime column in the offline table because of a bug in the migration from 76 to 77
                //This migration will add the missing column for those users. And for existing users it will throw an error that can be ignored
                //Since there are changes in offline table in room, some fields are INTEGER in legacy database, but TEXT in room database
                //For that we added the alter table and related queries below
                try {
                    database.execSQL("ALTER TABLE offline ADD COLUMN lastModifiedTime INTEGER")
                    database.execSQL("ALTER TABLE offline RENAME TO offline_old")
                    database.execSQL("CREATE TABLE IF NOT EXISTS offline (`id` INTEGER PRIMARY KEY AUTOINCREMENT, `handle` TEXT, `path` TEXT, `name` TEXT, `parentId` INTEGER, `type` TEXT, `incoming` INTEGER, `incomingHandle` TEXT, `lastModifiedTime` INTEGER)")
                    database.execSQL("INSERT INTO offline (id, handle, path, name, parentId, type, incoming, incomingHandle) SELECT id, handle, path, name, parentId, type, incoming, incomingHandle FROM offline_old")
                    database.execSQL("DROP TABLE offline_old")
                } catch (e: Exception) {
                    Timber.e(e)
                }
            }
        }

        private val MIGRATION_85_86 = object : Migration(85, 86) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.beginTransaction()
                try {
                    database.execSQL("DROP TABLE IF EXISTS camerauploadsrecords")
                    database.execSQL("CREATE TABLE IF NOT EXISTS camerauploadsrecords (`media_id` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, `folder_type` TEXT NOT NULL, `file_name` TEXT NOT NULL, `file_path` TEXT NOT NULL, `file_type` TEXT NOT NULL, `upload_status` TEXT NOT NULL, `original_fingerprint` TEXT NOT NULL, `generated_fingerprint` TEXT, `temp_file_path` TEXT NOT NULL, PRIMARY KEY(`media_id`, `timestamp`, `folder_type`))")
                    database.setTransactionSuccessful()
                } finally {
                    database.endTransaction()
                }
            }
        }

        private val MIGRATION_107_108 = object : Migration(107, 108) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_${MegaDatabaseConstant.TABLE_COMPLETED_TRANSFERS}_transferstate_transfertimestamp " +
                            "ON ${MegaDatabaseConstant.TABLE_COMPLETED_TRANSFERS} (transferstate, transfertimestamp)"
                )
            }
        }

        private val MIGRATION_110_111 = object : Migration(110, 111) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Update ActiveTransferEntity indices
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_${MegaDatabaseConstant.TABLE_ACTIVE_TRANSFERS_LEGACY}_uniqueId " +
                            "ON ${MegaDatabaseConstant.TABLE_ACTIVE_TRANSFERS_LEGACY} (uniqueId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_${MegaDatabaseConstant.TABLE_ACTIVE_TRANSFERS_LEGACY}_tag " +
                            "ON ${MegaDatabaseConstant.TABLE_ACTIVE_TRANSFERS_LEGACY} (tag)"
                )

                // Update CompletedTransferEntity indices - drop composite index and create separate indices
                db.execSQL("DROP INDEX IF EXISTS index_${MegaDatabaseConstant.TABLE_COMPLETED_TRANSFERS}_transferstate_transfertimestamp")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_${MegaDatabaseConstant.TABLE_COMPLETED_TRANSFERS}_transferstate " +
                            "ON ${MegaDatabaseConstant.TABLE_COMPLETED_TRANSFERS} (transferstate)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_${MegaDatabaseConstant.TABLE_COMPLETED_TRANSFERS}_transfertimestamp " +
                            "ON ${MegaDatabaseConstant.TABLE_COMPLETED_TRANSFERS} (transfertimestamp)"
                )

                // Update PendingTransferEntity indices - drop composite index and create separate indices
                db.execSQL("DROP INDEX IF EXISTS index_${MegaDatabaseConstant.TABLE_PENDING_TRANSFER}_state_transferUniqueId_transferType")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_${MegaDatabaseConstant.TABLE_PENDING_TRANSFER}_transferUniqueId " +
                            "ON ${MegaDatabaseConstant.TABLE_PENDING_TRANSFER} (transferUniqueId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_${MegaDatabaseConstant.TABLE_PENDING_TRANSFER}_state " +
                            "ON ${MegaDatabaseConstant.TABLE_PENDING_TRANSFER} (state)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_${MegaDatabaseConstant.TABLE_PENDING_TRANSFER}_transferType_state " +
                            "ON ${MegaDatabaseConstant.TABLE_PENDING_TRANSFER} (transferType, state)"
                )
            }
        }

        private val MIGRATION_111_112 = object : Migration(111, 112) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Add composite index for CompletedTransferEntity to optimize queries that filter by transferstate and order by transfertimestamp
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_${MegaDatabaseConstant.TABLE_COMPLETED_TRANSFERS}_transferstate_transfertimestamp " +
                            "ON ${MegaDatabaseConstant.TABLE_COMPLETED_TRANSFERS} (transferstate, transfertimestamp)"
                )
            }
        }

        private val MIGRATION_119_120 = object : Migration(119, 120) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Remove duplicate offline entries keeping the one with the highest id (most recent)
                db.execSQL(
                    "DELETE FROM ${MegaDatabaseConstant.TABLE_OFFLINE} WHERE id NOT IN (" +
                            "SELECT MAX(id) FROM ${MegaDatabaseConstant.TABLE_OFFLINE} GROUP BY handle, path" +
                            ")"
                )
                // Add unique index on (handle, path) to prevent future duplicates
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_${MegaDatabaseConstant.TABLE_OFFLINE}_handle_path " +
                            "ON ${MegaDatabaseConstant.TABLE_OFFLINE} (handle, path)"
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `${MegaDatabaseConstant.TABLE_RECENTLY_VIEWED_LINK}` (" +
                            "`node_handle` INTEGER NOT NULL, " +
                            "`link_url` TEXT NOT NULL, " +
                            "PRIMARY KEY(`node_handle`), " +
                            "FOREIGN KEY(`node_handle`) REFERENCES `${MegaDatabaseConstant.TABLE_RECENTLY_USED}`(`node_handle`) " +
                            "ON UPDATE NO ACTION ON DELETE CASCADE" +
                            ")"
                )
            }
        }

        private val MIGRATION_120_121 = object : Migration(120, 121) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Decouple Recently Viewed Links from Recently Used (CWLO) by creating a same table
                // suffixed with _new
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `${MegaDatabaseConstant.TABLE_RECENTLY_VIEWED_LINK}_new` (" +
                            "`node_handle` INTEGER NOT NULL, " +
                            "`type_id` INTEGER NOT NULL, " +
                            "`node_name` TEXT NOT NULL, " +
                            "`link_url` TEXT NOT NULL, " +
                            "`last_accessed_timestamp` INTEGER NOT NULL, " +
                            "PRIMARY KEY(`node_handle`)" +
                            ")"
                )
                db.execSQL(
                    "INSERT INTO `${MegaDatabaseConstant.TABLE_RECENTLY_VIEWED_LINK}_new` " +
                            "(`node_handle`, `type_id`, `node_name`, `link_url`, `last_accessed_timestamp`) " +
                            "SELECT rvl.`node_handle`, " +
                            "CASE ru.`type_id` WHEN 5 THEN 1 WHEN 6 THEN 2 ELSE 1 END, " +
                            "COALESCE(ru.`file_name`, ''), " +
                            "rvl.`link_url`, " +
                            "COALESCE(ru.`last_accessed_timestamp`, 0) " +
                            "FROM `${MegaDatabaseConstant.TABLE_RECENTLY_VIEWED_LINK}` rvl " +
                            "LEFT JOIN `${MegaDatabaseConstant.TABLE_RECENTLY_USED}` ru " +
                            "ON rvl.`node_handle` = ru.`node_handle`"
                )
                db.execSQL("DROP TABLE `${MegaDatabaseConstant.TABLE_RECENTLY_VIEWED_LINK}`")
                // Rename it to the same name after dropping the old table
                db.execSQL(
                    "ALTER TABLE `${MegaDatabaseConstant.TABLE_RECENTLY_VIEWED_LINK}_new` " +
                            "RENAME TO `${MegaDatabaseConstant.TABLE_RECENTLY_VIEWED_LINK}`"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recently_viewed_link_last_accessed` " +
                            "ON `${MegaDatabaseConstant.TABLE_RECENTLY_VIEWED_LINK}` (`last_accessed_timestamp`)"
                )
                // Viewed links are no longer mirrored in recently_used; drop the
                // FileLink/FolderLink rows so the "Continue Where You Left Off"
                // feature doesn't surface them anymore.
                db.execSQL(
                    "DELETE FROM `${MegaDatabaseConstant.TABLE_RECENTLY_USED}` " +
                            "WHERE `type_id` IN (5, 6)"
                )
            }
        }

        private val MIGRATION_124_125 = object : Migration(124, 125) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `${MegaDatabaseConstant.TABLE_NON_CONTACTS}` (" +
                            "`handle` INTEGER NOT NULL, " +
                            "`full_name` TEXT, " +
                            "`first_name` TEXT, " +
                            "`last_name` TEXT, " +
                            "`email` TEXT, " +
                            "PRIMARY KEY(`handle`)" +
                            ")"
                )
            }
        }

        private val MIGRATION_125_126 = object : Migration(125, 126) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // The legacy table only cached names and emails the SDK re-fetches on demand,
                // so its rows are dropped instead of being decrypted into the new one.
                db.execSQL("DROP TABLE IF EXISTS `${MegaDatabaseConstant.TABLE_NON_CONTACTS_LEGACY}`")
            }
        }

        val MIGRATIONS = arrayOf(
            MIGRATION_67_68,
            MIGRATION_68_69,
            MIGRATION_70_71,
            MIGRATION_71_72,
            MIGRATION_74_75,
            MIGRATION_75_76,
            MIGRATION_76_77,
            MIGRATION_77_78,
            MIGRATION_85_86,
            MIGRATION_107_108,
            MIGRATION_110_111,
            MIGRATION_111_112,
            MIGRATION_119_120,
            MIGRATION_120_121,
            MIGRATION_124_125,
            MIGRATION_125_126,
        )
    }
}
