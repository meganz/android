package mega.privacy.android.data.database.migration

import android.database.sqlite.SQLiteException
import androidx.room.migration.AutoMigrationSpec
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.data.database.MegaDatabase
import mega.privacy.android.data.database.spec.AutoMigrationSpec73to74
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class MegaDatabaseMigrationTest {
    private val testDatabaseName = "migration-test"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        MegaDatabase::class.java,
        listOf<AutoMigrationSpec>(AutoMigrationSpec73to74()),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    @Throws(IOException::class)
    fun migrate68To69() {
        helper.createDatabase(testDatabaseName, 68).apply {
            val CREATE_COMPLETED_TRANSFER_TABLE =
                "CREATE TABLE IF NOT EXISTS ${TABLE_COMPLETED_TRANSFERS}(" +
                        "${KEY_ID} INTEGER PRIMARY KEY, " +                      //0
                        "${KEY_TRANSFER_FILENAME} TEXT, " +                      //1
                        "${KEY_TRANSFER_TYPE} TEXT, " +                          //2
                        "${KEY_TRANSFER_STATE} TEXT, " +                         //3
                        "${KEY_TRANSFER_SIZE} TEXT, " +                          //4
                        "${KEY_TRANSFER_HANDLE} TEXT, " +                        //5
                        "${KEY_TRANSFER_PATH} TEXT, " +                          //6
                        "${KEY_TRANSFER_OFFLINE} BOOLEAN, " +                    //7
                        "${KEY_TRANSFER_TIMESTAMP} TEXT, " +                     //8
                        "${KEY_TRANSFER_ERROR} TEXT, " +                         //9
                        "${KEY_TRANSFER_ORIGINAL_PATH} TEXT, " +                 //10
                        "${KEY_TRANSFER_PARENT_HANDLE} TEXT)"                    //11
            execSQL(CREATE_COMPLETED_TRANSFER_TABLE) // refer onCreate LegacyDatabaseMigration
            execSQL(
                """
                INSERT INTO completedtransfers (
                    transferfilename,
                    transfertype,
                    transferstate,
                    transfersize,
                    transferhandle,
                    transferpath,
                    transferoffline,
                    transfertimestamp,
                    transfererror,
                    transferoriginalpath,
                    transferparenthandle
                ) VALUES (
                    'example.txt',
                    'Document',
                    'Completed',
                    '1024 KB',
                    'xyz123',
                    '/documents',
                    'false',
                    '2023-09-25',
                    NULL,
                    '/downloads/example.txt',
                    'parent_xyz'
                );
            """.trimIndent()
            )
            close()
        }

        // Re-open the database with version 2 and provide
        // MIGRATION_1_2 as the migration process.
        val db =
            helper.runMigrationsAndValidate(testDatabaseName, 69, true, *MegaDatabase.MIGRATIONS)
        db.query("SELECT * FROM completedtransfers").use {
            it.moveToFirst()
            assert(it.count == 1)
            assert(it.getString(1) == "example.txt")
            assert(it.getString(2) == "Document")
            assert(it.getString(3) == "Completed")
            assert(it.getString(4) == "1024 KB")
            assert(it.getString(5) == "xyz123")
            assert(it.getString(6) == "/documents")
            assert(it.getString(7) == "false")
            assert(it.getString(8) == "2023-09-25")
            assert(it.getString(9) == null)
            assert(it.getString(10) == "/downloads/example.txt")
            assert(it.getString(11) == "parent_xyz")
        }
    }

    @Test
    @Throws(IOException::class)
    fun migrate69To70() {
        helper.createDatabase(testDatabaseName, 69).apply {
            close()
        }
        val db =
            helper.runMigrationsAndValidate(testDatabaseName, 70, true, *MegaDatabase.MIGRATIONS)
        try {
            db.query("SELECT * FROM megacontacts").use {
                it.moveToFirst()
                assert(it.count == 0)
            }
        } catch (e: Exception) {
            assert(e.message.orEmpty().contains("no such table: megacontacts"))
        }
    }

    @Test
    @Throws(IOException::class)
    fun migrate124To125() {
        helper.createDatabase(testDatabaseName, 124).apply {
            close()
        }

        val db =
            helper.runMigrationsAndValidate(testDatabaseName, 125, true, *MegaDatabase.MIGRATIONS)

        db.query("SELECT * FROM $TABLE_NON_CONTACTS").use {
            assertThat(it.count).isEqualTo(0)
        }
    }

    @Test
    @Throws(IOException::class)
    fun migrate125To126() {
        helper.createDatabase(testDatabaseName, 125).apply {
            // refer onCreate LegacyDatabaseMigration before the table was owned by Room
            execSQL(
                "CREATE TABLE IF NOT EXISTS $TABLE_NON_CONTACTS_LEGACY(" +
                        "$KEY_ID INTEGER PRIMARY KEY, " +
                        "noncontacthandle TEXT, " +
                        "noncontactfullname TEXT, " +
                        "noncontactfirstname TEXT, " +
                        "noncontactlastname TEXT, " +
                        "noncontactemail TEXT)"
            )
            execSQL(
                "INSERT INTO $TABLE_NON_CONTACTS_LEGACY (noncontacthandle, noncontactemail) " +
                        "VALUES ('encrypted_handle', 'encrypted_email')"
            )
            close()
        }

        val db =
            helper.runMigrationsAndValidate(testDatabaseName, 126, true, *MegaDatabase.MIGRATIONS)

        val exception = assertThrows(SQLiteException::class.java) {
            db.query("SELECT * FROM $TABLE_NON_CONTACTS_LEGACY").close()
        }
        assertThat(exception).hasMessageThat().contains("no such table: $TABLE_NON_CONTACTS_LEGACY")
    }

    @Test
    @Throws(IOException::class)
    fun migrate126To127() {
        helper.createDatabase(testDatabaseName, 126).apply {
            execSQL(
                "INSERT INTO $TABLE_OFFLINE (handle, path, name, parentId, type, incoming, " +
                        "incomingHandle, lastModifiedTime) " +
                        "VALUES ('top_level', '/', 'folder', -1, '1', 0, '', 0)"
            )
            execSQL(
                "INSERT INTO $TABLE_OFFLINE (handle, path, name, parentId, type, incoming, " +
                        "incomingHandle, lastModifiedTime) " +
                        "VALUES ('child', '/folder/', 'file', 1, '0', 0, '', 0)"
            )
            close()
        }

        val db =
            helper.runMigrationsAndValidate(testDatabaseName, 127, true, *MegaDatabase.MIGRATIONS)

        db.query("SELECT handle, isOfflineRoot FROM $TABLE_OFFLINE ORDER BY id").use {
            assertThat(it.count).isEqualTo(2)
            it.moveToFirst()
            assertThat(it.getString(0)).isEqualTo("top_level")
            assertThat(it.getInt(1)).isEqualTo(1)
            it.moveToNext()
            assertThat(it.getString(0)).isEqualTo("child")
            assertThat(it.getInt(1)).isEqualTo(0)
        }
    }

    @Test
    @Throws(IOException::class)
    fun migrate127To128() {
        helper.createDatabase(testDatabaseName, 127).apply {
            execSQL(
                "INSERT INTO $TABLE_SYNC_SOLVED_ISSUES (syncId, nodeIds, localPaths, " +
                        "resolutionExplanation) " +
                        "VALUES (7, '[]', '[]', 'Folders merged')"
            )
            close()
        }

        val db =
            helper.runMigrationsAndValidate(testDatabaseName, 128, true, *MegaDatabase.MIGRATIONS)

        db.query("SELECT entityId, solved_at FROM $TABLE_SYNC_SOLVED_ISSUES").use {
            assertThat(it.count).isEqualTo(1)
            it.moveToFirst()
            assertThat(it.getInt(0)).isEqualTo(1)
            assertThat(it.getLong(1)).isEqualTo(0L)
        }

        val solvedAt = 1_700_000_000_000L
        db.execSQL(
            "INSERT INTO $TABLE_SYNC_SOLVED_ISSUES (syncId, nodeIds, localPaths, " +
                    "resolutionExplanation, solved_at) " +
                    "VALUES (8, '[]', '[]', 'Kept the file in MEGA', $solvedAt)"
        )
        db.query("SELECT solved_at FROM $TABLE_SYNC_SOLVED_ISSUES WHERE syncId = 8").use {
            it.moveToFirst()
            assertThat(it.getLong(0)).isEqualTo(solvedAt)
        }
    }

    @Test
    @Throws(IOException::class)
    fun migrate128To129() {
        helper.createDatabase(testDatabaseName, 128).close()

        val db =
            helper.runMigrationsAndValidate(testDatabaseName, 129, true, *MegaDatabase.MIGRATIONS)

        val exception = assertThrows(SQLiteException::class.java) {
            db.query("SELECT * FROM $TABLE_HOME_PINNED_ITEM").close()
        }
        assertThat(exception).hasMessageThat().contains("no such table: $TABLE_HOME_PINNED_ITEM")
    }

    @Test
    @Throws(IOException::class)
    fun migrate129To130() {
        helper.createDatabase(testDatabaseName, 129).use { db ->
            val exception = assertThrows(SQLiteException::class.java) {
                db.query("SELECT * FROM $TABLE_MEDIA_PLAYBACK_SPEED").close()
            }
            assertThat(exception).hasMessageThat()
                .contains("no such table: $TABLE_MEDIA_PLAYBACK_SPEED")
        }

        val db =
            helper.runMigrationsAndValidate(testDatabaseName, 130, true, *MegaDatabase.MIGRATIONS)

        db.execSQL(
            """
            INSERT INTO $TABLE_MEDIA_PLAYBACK_SPEED (mediaHandle, speed, media_type, updated_at)
            VALUES (1, 1.5, 'Audio', 100)
            """
        )
        db.query("SELECT speed, media_type, updated_at FROM $TABLE_MEDIA_PLAYBACK_SPEED").use {
            it.moveToFirst()
            assertThat(it.getFloat(0)).isEqualTo(1.5f)
            assertThat(it.getString(1)).isEqualTo("Audio")
            assertThat(it.getLong(2)).isEqualTo(100L)
        }
    }

    companion object {
        const val TABLE_MEDIA_PLAYBACK_SPEED = "media_playback_speed"
        const val TABLE_SYNC_SOLVED_ISSUES = "syncsolvedissues"
        const val TABLE_HOME_PINNED_ITEM = "home_pinned_item"
        const val TABLE_NON_CONTACTS = "non_contacts"
        const val TABLE_OFFLINE = "offline"
        const val TABLE_NON_CONTACTS_LEGACY = "noncontacts"
        const val TABLE_COMPLETED_TRANSFERS = "completedtransfers"
        const val KEY_TRANSFER_FILENAME = "transferfilename"
        const val KEY_TRANSFER_TYPE = "transfertype"
        const val KEY_TRANSFER_STATE = "transferstate"
        const val KEY_TRANSFER_SIZE = "transfersize"
        const val KEY_TRANSFER_HANDLE = "transferhandle"
        const val KEY_TRANSFER_PATH = "transferpath"
        const val KEY_TRANSFER_OFFLINE = "transferoffline"
        const val KEY_TRANSFER_TIMESTAMP = "transfertimestamp"
        const val KEY_TRANSFER_ERROR = "transfererror"
        const val KEY_TRANSFER_ORIGINAL_PATH = "transferoriginalpath"
        const val KEY_TRANSFER_PARENT_HANDLE = "transferparenthandle"
        const val KEY_ID = "id"
    }
}