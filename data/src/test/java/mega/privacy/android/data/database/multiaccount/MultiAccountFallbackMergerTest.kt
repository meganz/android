package mega.privacy.android.data.database.multiaccount

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.database.dao.RegisteredAccountDao
import mega.privacy.android.data.database.entity.multiaccount.RegisteredAccountEntity
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MultiAccountFallbackMergerTest {
    private lateinit var context: Context
    private lateinit var db: MultiAccountDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MultiAccountDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(MULTI_ACCOUNT_FALLBACK_DATABASE_NAME)
    }

    @Test
    fun `test that mergeOnce adds the accounts of the fallback and deletes it`() = runTest {
        writeFallback(createEntity(userHandle = 1L), createEntity(userHandle = 2L))

        createMerger().mergeOnce()

        assertThat(db.registeredAccountDao().getAll().map { it.userHandle })
            .containsExactly(1L, 2L)
        assertThat(fallbackExists()).isFalse()
    }

    @Test
    fun `test that mergeOnce keeps the account with the later login`() = runTest {
        db.registeredAccountDao().upsert(createEntity(session = "stored", lastLoginTime = 200L))
        db.registeredAccountDao().upsert(
            createEntity(userHandle = 2L, session = "stored", lastLoginTime = 100L)
        )
        writeFallback(
            createEntity(session = "fallback", lastLoginTime = 100L),
            createEntity(userHandle = 2L, session = "fallback", lastLoginTime = 200L),
        )

        createMerger().mergeOnce()

        assertThat(db.registeredAccountDao().getByUserHandle(1L)?.session).isEqualTo("stored")
        assertThat(db.registeredAccountDao().getByUserHandle(2L)?.session).isEqualTo("fallback")
    }

    @Test
    fun `test that mergeOnce keeps the stored name and type when the fallback has none`() = runTest {
        db.registeredAccountDao().upsert(
            createEntity(
                session = "stored",
                fullName = "Alice",
                accountType = "PRO_I",
                lastLoginTime = 100L,
            )
        )
        writeFallback(createEntity(session = "fallback", lastLoginTime = 200L))

        createMerger().mergeOnce()

        assertThat(db.registeredAccountDao().getByUserHandle(1L)).isEqualTo(
            createEntity(
                session = "fallback",
                fullName = "Alice",
                accountType = "PRO_I",
                lastLoginTime = 200L,
            )
        )
    }

    @Test
    fun `test that mergeOnce keeps the fallback when the merge fails`() = runTest {
        writeFallback(createEntity())
        val failingDao = mock<RegisteredAccountDao> {
            onBlocking { update(any(), any()) } doThrow RuntimeException("Write failed")
        }

        MultiAccountFallbackMerger(context, byteArrayOf(1), failingDao).mergeOnce()

        assertThat(fallbackExists()).isTrue()
    }

    @Test
    fun `test that mergeOnce merges only once in a process`() = runTest {
        val underTest = createMerger()
        writeFallback(createEntity(userHandle = 1L))
        underTest.mergeOnce()
        writeFallback(createEntity(userHandle = 2L))

        underTest.mergeOnce()

        assertThat(db.registeredAccountDao().getAll().map { it.userHandle }).containsExactly(1L)
        assertThat(fallbackExists()).isTrue()
    }

    @Test
    fun `test that mergeOnce keeps the fallback when it is the open database`() = runTest {
        writeFallback(createEntity())

        createMerger(passphrase = null).mergeOnce()

        assertThat(db.registeredAccountDao().getAll()).isEmpty()
        assertThat(fallbackExists()).isTrue()
    }

    @Test
    fun `test that mergeOnce does nothing when there is no fallback`() = runTest {
        db.registeredAccountDao().upsert(createEntity())

        createMerger().mergeOnce()

        assertThat(db.registeredAccountDao().getAll()).containsExactly(createEntity())
    }

    private fun createMerger(passphrase: ByteArray? = byteArrayOf(1)) =
        MultiAccountFallbackMerger(context, passphrase, db.registeredAccountDao())

    private suspend fun writeFallback(vararg entities: RegisteredAccountEntity) {
        val fallback = MultiAccountDatabase.initFallback(context)
        entities.forEach { fallback.registeredAccountDao().upsert(it) }
        fallback.close()
    }

    private fun fallbackExists() =
        context.getDatabasePath(MULTI_ACCOUNT_FALLBACK_DATABASE_NAME).exists()

    private fun createEntity(
        userHandle: Long = 1L,
        session: String = "session",
        fullName: String? = null,
        accountType: String? = null,
        lastLoginTime: Long = 100L,
    ) = RegisteredAccountEntity(
        userHandle = userHandle,
        email = "user$userHandle@example.com",
        session = session,
        fullName = fullName,
        accountType = accountType,
        lastLoginTime = lastLoginTime,
    )
}
