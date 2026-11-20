package mega.privacy.android.data.database.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.database.entity.multiaccount.RegisteredAccountEntity
import mega.privacy.android.data.database.multiaccount.MultiAccountDatabase
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RegisteredAccountDaoTest {
    private lateinit var underTest: RegisteredAccountDao
    private lateinit var db: MultiAccountDatabase

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MultiAccountDatabase::class.java).build()
        underTest = db.registeredAccountDao()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun `test that getAll returns an empty list when nothing is stored`() = runTest {
        assertThat(underTest.getAll()).isEmpty()
    }

    @Test
    fun `test that upsert inserts the account`() = runTest {
        val entity = createEntity()

        underTest.upsert(entity)

        assertThat(underTest.getByUserHandle(1L)).isEqualTo(entity)
    }

    @Test
    fun `test that upsert replaces the stored account`() = runTest {
        underTest.upsert(createEntity(session = "old-session"))

        underTest.upsert(createEntity(session = "new-session"))

        assertThat(underTest.getAll()).containsExactly(createEntity(session = "new-session"))
    }

    @Test
    fun `test that getByUserHandle returns null when the account is not registered`() = runTest {
        underTest.upsert(createEntity(userHandle = 1L))

        assertThat(underTest.getByUserHandle(2L)).isNull()
    }

    @Test
    fun `test that deleteByUserHandle removes only that account`() = runTest {
        underTest.upsert(createEntity(userHandle = 1L))
        underTest.upsert(createEntity(userHandle = 2L))

        underTest.deleteByUserHandle(1L)

        assertThat(underTest.getAll()).containsExactly(createEntity(userHandle = 2L))
    }

    @Test
    fun `test that update receives the stored account and stores the result`() = runTest {
        val stored = createEntity(fullName = "Old Name")
        underTest.upsert(stored)
        var received: RegisteredAccountEntity? = null

        underTest.update(1L) {
            received = it
            it?.copy(fullName = "New Name")
        }

        assertThat(received).isEqualTo(stored)
        assertThat(underTest.getByUserHandle(1L)?.fullName).isEqualTo("New Name")
    }

    @Test
    fun `test that update receives null when the account is not registered`() = runTest {
        var received: RegisteredAccountEntity? = createEntity()

        underTest.update(1L) {
            received = it
            createEntity()
        }

        assertThat(received).isNull()
        assertThat(underTest.getByUserHandle(1L)).isEqualTo(createEntity())
    }

    @Test
    fun `test that update leaves the table unchanged when transform returns null`() = runTest {
        underTest.upsert(createEntity())

        underTest.update(1L) { null }

        assertThat(underTest.getAll()).containsExactly(createEntity())
    }

    private fun createEntity(
        userHandle: Long = 1L,
        session: String = "session",
        fullName: String? = "First Last",
    ) = RegisteredAccountEntity(
        userHandle = userHandle,
        email = "user$userHandle@example.com",
        session = session,
        fullName = fullName,
        accountType = "PRO_I",
        lastLoginTime = 100L,
    )
}
