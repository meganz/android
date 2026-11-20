package mega.privacy.android.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.RegisteredAccountsGateway
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.account.RegisteredAccount
import mega.privacy.android.domain.entity.user.UserId
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MultiAccountRepositoryImplTest {

    private lateinit var underTest: MultiAccountRepositoryImpl

    private val registeredAccountsGateway = FakeRegisteredAccountsGateway()
    private val megaApiGateway = mock<MegaApiGateway>()
    private val deviceGateway = mock<DeviceGateway>()

    private val account = RegisteredAccount(
        userId = UserId(111L),
        email = "user@example.com",
        session = "session",
        fullName = "First Last",
        accountType = AccountType.FREE,
        lastLoginTime = 100L,
    )

    @BeforeEach
    fun setUp() {
        reset(megaApiGateway, deviceGateway)
        registeredAccountsGateway.accounts = emptyList()
        whenever(deviceGateway.getCurrentTimeInMillis()).thenReturn(NOW)
        underTest = MultiAccountRepositoryImpl(
            registeredAccountsGateway = registeredAccountsGateway,
            megaApiGateway = megaApiGateway,
            deviceGateway = deviceGateway,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @Test
    fun `test that registerCurrentAccount registers a new account without a name`() = runTest {
        stubSignedIn(handle = 111L, email = "user@example.com", session = "live-session")

        underTest.registerCurrentAccount()

        assertThat(registeredAccountsGateway.accounts).containsExactly(
            account.copy(
                session = "live-session",
                fullName = null,
                accountType = null,
                lastLoginTime = NOW,
            )
        )
    }

    @Test
    fun `test that registerCurrentAccount keeps the name and type of a registered account`() =
        runTest {
            registeredAccountsGateway.accounts = listOf(account)
            stubSignedIn(handle = 111L, email = "new@example.com", session = "live-session")

            underTest.registerCurrentAccount()

            assertThat(registeredAccountsGateway.accounts).containsExactly(
                account.copy(
                    email = "new@example.com",
                    session = "live-session",
                    lastLoginTime = NOW,
                )
            )
        }

    @Test
    fun `test that registerCurrentAccount registers nothing when the SDK is not signed in`() =
        runTest {
            whenever(megaApiGateway.myUserHandle).thenReturn(-1L)

            underTest.registerCurrentAccount()

            assertThat(registeredAccountsGateway.accounts).isEmpty()
        }

    @Test
    fun `test that registerCurrentAccount registers nothing when the email is blank`() = runTest {
        stubSignedIn(handle = 111L, email = " ", session = "live-session")

        underTest.registerCurrentAccount()

        assertThat(registeredAccountsGateway.accounts).isEmpty()
    }

    @Test
    fun `test that registerCurrentAccount registers nothing when the session is blank`() = runTest {
        stubSignedIn(handle = 111L, email = "user@example.com", session = "")

        underTest.registerCurrentAccount()

        assertThat(registeredAccountsGateway.accounts).isEmpty()
    }

    @Test
    fun `test that getAccount returns the account with the handle`() = runTest {
        val other = account.copy(userId = UserId(222L))
        registeredAccountsGateway.accounts = listOf(account, other)

        assertThat(underTest.getAccount(UserId(222L))).isEqualTo(other)
        assertThat(underTest.getAccount(UserId(999L))).isNull()
    }

    @Test
    fun `test that removeAccount removes only the account with the handle`() = runTest {
        val other = account.copy(userId = UserId(222L))
        registeredAccountsGateway.accounts = listOf(account, other)

        underTest.removeAccount(UserId(111L))

        assertThat(registeredAccountsGateway.accounts).containsExactly(other)
    }

    @Test
    fun `test that saveAccountType updates only the account with the handle`() = runTest {
        val other = account.copy(userId = UserId(222L))
        registeredAccountsGateway.accounts = listOf(account, other)

        underTest.saveAccountType(UserId(111L), AccountType.PRO_I)

        assertThat(registeredAccountsGateway.accounts)
            .containsExactly(account.copy(accountType = AccountType.PRO_I), other)
    }

    @Test
    fun `test that saveAccountFullName updates only the account with the handle`() = runTest {
        val other = account.copy(userId = UserId(222L))
        registeredAccountsGateway.accounts = listOf(account, other)

        underTest.saveAccountFullName(UserId(111L), "New Name")

        assertThat(registeredAccountsGateway.accounts)
            .containsExactly(account.copy(fullName = "New Name"), other)
    }

    @Test
    fun `test that saveAccountFullName stores a blank name as unknown`() = runTest {
        registeredAccountsGateway.accounts = listOf(account)

        underTest.saveAccountFullName(UserId(111L), " ")

        assertThat(registeredAccountsGateway.accounts.single().fullName).isNull()
    }

    @Test
    fun `test that saveAccountFullName does nothing when the account is not registered`() =
        runTest {
            underTest.saveAccountFullName(UserId(111L), "New Name")

            assertThat(registeredAccountsGateway.accounts).isEmpty()
        }

    private fun stubSignedIn(handle: Long, email: String, session: String) {
        whenever(megaApiGateway.myUserHandle).thenReturn(handle)
        whenever(megaApiGateway.accountEmail).thenReturn(email)
        whenever(megaApiGateway.dumpSession).thenReturn(session)
    }

    private class FakeRegisteredAccountsGateway : RegisteredAccountsGateway {
        var accounts: List<RegisteredAccount> = emptyList()

        override suspend fun getAccounts() = accounts

        override suspend fun getAccount(userId: UserId) =
            accounts.firstOrNull { it.userId == userId }

        override suspend fun updateAccount(
            userId: UserId,
            transform: (RegisteredAccount?) -> RegisteredAccount?,
        ) {
            val updated = transform(getAccount(userId)) ?: return
            accounts = accounts.filterNot { it.userId == userId } + updated
        }

        override suspend fun removeAccount(userId: UserId) {
            accounts = accounts.filterNot { it.userId == userId }
        }
    }

    private companion object {
        const val NOW = 500L
    }
}
