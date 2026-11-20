package mega.privacy.android.data.di

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.data.database.SQLCipherManager
import mega.privacy.android.data.database.multiaccount.MULTI_ACCOUNT_DATABASE_NAME
import mega.privacy.android.data.database.multiaccount.MULTI_ACCOUNT_FALLBACK_DATABASE_NAME
import mega.privacy.android.data.database.multiaccount.MultiAccountDatabase
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RoomDatabaseModuleTest {
    private lateinit var context: Context
    private lateinit var sqlCipherManager: SQLCipherManager
    private var database: MultiAccountDatabase? = null

    private val passphrase = ByteArray(32) { 1 }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        sqlCipherManager = mock()
    }

    @After
    fun tearDown() {
        database?.close()
    }

    @Test
    fun `test that provideMultiAccountDatabasePassphrase returns null when the passphrase file is unreadable`() {
        whenever(sqlCipherManager.isPassphraseUnreadable()).thenReturn(true)

        val actual =
            RoomDatabaseModule.provideMultiAccountDatabasePassphrase(passphrase, sqlCipherManager)

        assertThat(actual).isNull()
    }

    @Test
    fun `test that provideMultiAccountDatabasePassphrase returns the passphrase of the other databases when it is readable`() {
        whenever(sqlCipherManager.isPassphraseUnreadable()).thenReturn(false)

        val actual =
            RoomDatabaseModule.provideMultiAccountDatabasePassphrase(passphrase, sqlCipherManager)

        assertThat(actual).isSameInstanceAs(passphrase)
    }

    @Test
    fun `test that provideMultiAccountDatabasePassphrase returns null when the other databases have no passphrase`() {
        whenever(sqlCipherManager.isPassphraseUnreadable()).thenReturn(false)

        val actual =
            RoomDatabaseModule.provideMultiAccountDatabasePassphrase(null, sqlCipherManager)

        assertThat(actual).isNull()
    }

    @Test
    fun `test that provideMultiAccountDatabase opens the fallback and deletes nothing when there is no passphrase`() {
        database = RoomDatabaseModule.provideMultiAccountDatabase(context, null, sqlCipherManager)

        assertThat(database?.openHelper?.databaseName)
            .isEqualTo(MULTI_ACCOUNT_FALLBACK_DATABASE_NAME)
        verify(sqlCipherManager, never()).migrateToSecureDatabase(any(), any())
        verify(sqlCipherManager, never()).destructSecureDatabase(any())
    }

    @Test
    fun `test that provideMultiAccountDatabase opens and keeps the encrypted database when there is a passphrase`() {
        database =
            RoomDatabaseModule.provideMultiAccountDatabase(context, passphrase, sqlCipherManager)

        assertThat(database?.openHelper?.databaseName).isEqualTo(MULTI_ACCOUNT_DATABASE_NAME)
        verify(sqlCipherManager).migrateToSecureDatabase(MULTI_ACCOUNT_DATABASE_NAME, passphrase)
        verify(sqlCipherManager, never()).destructSecureDatabase(any())
    }

    @Test
    fun `test that provideMultiAccountDatabase resets the encrypted database when it cannot be opened with the passphrase`() {
        doThrow(IllegalStateException("File is not a database"))
            .whenever(sqlCipherManager).migrateToSecureDatabase(any(), any())

        database =
            RoomDatabaseModule.provideMultiAccountDatabase(context, passphrase, sqlCipherManager)

        assertThat(database?.openHelper?.databaseName).isEqualTo(MULTI_ACCOUNT_DATABASE_NAME)
        verify(sqlCipherManager).destructSecureDatabase(MULTI_ACCOUNT_DATABASE_NAME)
    }
}
