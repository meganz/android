package mega.privacy.android.domain.usecase.logout

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.user.UserCredentials
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.repository.AccountRepository
import mega.privacy.android.domain.repository.MultiAccountRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RemoveRegisteredAccountLogoutTaskTest {

    private lateinit var underTest: RemoveRegisteredAccountLogoutTask

    private val accountRepository = mock<AccountRepository>()
    private val multiAccountRepository = mock<MultiAccountRepository>()

    @BeforeEach
    fun setUp() = runTest {
        reset(accountRepository, multiAccountRepository)
        whenever(accountRepository.getAccountCredentials()).thenReturn(credentials(HANDLE))
        underTest = RemoveRegisteredAccountLogoutTask(
            accountRepository = accountRepository,
            multiAccountRepository = multiAccountRepository,
        )
    }

    @Test
    fun `test that onLogoutSuccess removes the account that logs out`() = runTest {
        underTest.onPreLogout()

        underTest.onLogoutSuccess()

        verify(multiAccountRepository).removeAccount(UserId(HANDLE.toLong()))
    }

    @Test
    fun `test that onLogoutSuccess keeps the accounts when the logout failed`() = runTest {
        underTest.onPreLogout()
        underTest.onLogoutFailed(RuntimeException())

        underTest.onLogoutSuccess()

        verify(multiAccountRepository, never()).removeAccount(any())
    }

    @Test
    fun `test that onLogoutSuccess keeps the accounts when the handle was not known before the logout`() =
        runTest {
            whenever(accountRepository.getAccountCredentials()).thenReturn(null)
            underTest.onPreLogout()

            underTest.onLogoutSuccess()

            verify(multiAccountRepository, never()).removeAccount(any())
        }

    @Test
    fun `test that onPreLogout does not throw and keeps the accounts when the credentials cannot be read`() =
        runTest {
            whenever(accountRepository.getAccountCredentials()).thenThrow(IllegalStateException())

            underTest.onPreLogout()
            underTest.onLogoutSuccess()

            verify(multiAccountRepository, never()).removeAccount(any())
        }

    private fun credentials(handle: String?) = UserCredentials(
        email = "user@example.com",
        session = "session",
        firstName = null,
        lastName = null,
        myHandle = handle,
    )

    private companion object {
        const val HANDLE = "111"
    }
}
