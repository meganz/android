package mega.privacy.android.data.facade

import android.content.Context
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.database.dao.RegisteredAccountDao
import mega.privacy.android.data.database.entity.multiaccount.RegisteredAccountEntity
import mega.privacy.android.data.database.multiaccount.MULTI_ACCOUNT_DATABASE_NAME
import mega.privacy.android.data.database.multiaccount.MULTI_ACCOUNT_FALLBACK_DATABASE_NAME
import mega.privacy.android.data.database.multiaccount.MultiAccountFallbackMerger
import mega.privacy.android.data.mapper.multiaccount.RegisteredAccountEntityMapper
import mega.privacy.android.data.mapper.multiaccount.RegisteredAccountModelMapper
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.account.RegisteredAccount
import mega.privacy.android.domain.entity.user.UserId
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RegisteredAccountsFacadeTest {

    @TempDir
    lateinit var databaseDir: File

    private val context = mock<Context>()
    private val registeredAccountDao = mock<RegisteredAccountDao>()
    private val multiAccountFallbackMerger = mock<MultiAccountFallbackMerger>()
    private val underTest = RegisteredAccountsFacade(
        context = context,
        registeredAccountDao = { registeredAccountDao },
        multiAccountFallbackMerger = { multiAccountFallbackMerger },
        registeredAccountModelMapper = RegisteredAccountModelMapper(),
        registeredAccountEntityMapper = RegisteredAccountEntityMapper(),
    )

    @BeforeEach
    fun resetMocks() {
        reset(context, registeredAccountDao, multiAccountFallbackMerger)
        databaseDir.listFiles()?.forEach { it.delete() }
        whenever(context.getDatabasePath(any())).thenAnswer {
            File(databaseDir, it.getArgument<String>(0))
        }
    }

    @Test
    fun `test that getAccounts merges the fallback database before it reads`() = runTest {
        whenever(registeredAccountDao.getAll()).thenReturn(emptyList())

        underTest.getAccounts()

        inOrder(multiAccountFallbackMerger, registeredAccountDao) {
            verify(multiAccountFallbackMerger).mergeOnce()
            verify(registeredAccountDao).getAll()
        }
    }

    @Test
    fun `test that getAccounts maps the stored accounts`() = runTest {
        whenever(registeredAccountDao.getAll()).thenReturn(listOf(entity))

        assertThat(underTest.getAccounts()).containsExactly(account)
    }

    @Test
    fun `test that getAccount returns null when the account is not registered`() = runTest {
        whenever(registeredAccountDao.getByUserHandle(111L)).thenReturn(null)

        assertThat(underTest.getAccount(UserId(111L))).isNull()
    }

    @Test
    fun `test that updateAccount passes the stored account and stores the mapped result`() =
        runTest {
            var stored: RegisteredAccountEntity? = null
            whenever(registeredAccountDao.update(eq(111L), any())).thenAnswer {
                val transform =
                    it.getArgument<(RegisteredAccountEntity?) -> RegisteredAccountEntity?>(1)
                stored = transform(entity)
                Unit
            }
            var received: RegisteredAccount? = null

            underTest.updateAccount(UserId(111L)) {
                received = it
                it?.copy(fullName = "New Name")
            }

            assertThat(received).isEqualTo(account)
            assertThat(stored).isEqualTo(entity.copy(fullName = "New Name"))
        }

    @Test
    fun `test that updateAccount stores nothing when transform returns null`() = runTest {
        var stored: RegisteredAccountEntity? = entity
        whenever(registeredAccountDao.update(eq(111L), any())).thenAnswer {
            val transform =
                it.getArgument<(RegisteredAccountEntity?) -> RegisteredAccountEntity?>(1)
            stored = transform(null)
            Unit
        }

        underTest.updateAccount(UserId(111L)) { null }

        assertThat(stored).isNull()
    }

    @Test
    fun `test that removeAccount deletes the account when the database exists`() = runTest {
        File(databaseDir, MULTI_ACCOUNT_DATABASE_NAME).createNewFile()

        underTest.removeAccount(UserId(111L))

        verify(registeredAccountDao).deleteByUserHandle(111L)
        verifyNoMoreInteractions(registeredAccountDao)
    }

    @Test
    fun `test that removeAccount deletes the account when only the fallback database exists`() =
        runTest {
            File(databaseDir, MULTI_ACCOUNT_FALLBACK_DATABASE_NAME).createNewFile()

            underTest.removeAccount(UserId(111L))

            verify(registeredAccountDao).deleteByUserHandle(111L)
        }

    @Test
    fun `test that removeAccount does not open the database when no database exists`() = runTest {
        underTest.removeAccount(UserId(111L))

        verifyNoInteractions(registeredAccountDao, multiAccountFallbackMerger)
    }

    private val entity = RegisteredAccountEntity(
        userHandle = 111L,
        email = "user@example.com",
        session = "session",
        fullName = "First Last",
        accountType = AccountType.PRO_I.name,
        lastLoginTime = 100L,
    )

    private val account = RegisteredAccount(
        userId = UserId(111L),
        email = "user@example.com",
        session = "session",
        fullName = "First Last",
        accountType = AccountType.PRO_I,
        lastLoginTime = 100L,
    )
}
