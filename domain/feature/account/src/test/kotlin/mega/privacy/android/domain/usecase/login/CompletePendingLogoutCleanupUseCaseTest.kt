package mega.privacy.android.domain.usecase.login

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.user.UserCredentials
import mega.privacy.android.domain.repository.AccountRepository
import mega.privacy.android.domain.repository.security.LoginRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CompletePendingLogoutCleanupUseCaseTest {

    private lateinit var underTest: CompletePendingLogoutCleanupUseCase

    private val loginRepository = mock<LoginRepository>()
    private val accountRepository = mock<AccountRepository>()
    private val localLogoutAppUseCase = mock<LocalLogoutAppUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = CompletePendingLogoutCleanupUseCase(
            loginRepository = loginRepository,
            accountRepository = accountRepository,
            localLogoutAppUseCase = localLogoutAppUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(loginRepository, accountRepository, localLogoutAppUseCase)
    }

    @Test
    fun `test that invoke runs the logout clean-up when a clean-up is pending and no account is signed in`() =
        runTest {
            whenever(loginRepository.isLogoutCleanupPending()).thenReturn(true)
            whenever(accountRepository.getAccountCredentials()).thenReturn(null)

            underTest()

            verify(localLogoutAppUseCase).invoke()
        }

    @Test
    fun `test that invoke does not run the logout clean-up when no clean-up is pending`() =
        runTest {
            whenever(loginRepository.isLogoutCleanupPending()).thenReturn(false)

            underTest()

            verifyNoInteractions(localLogoutAppUseCase)
        }

    @Test
    fun `test that invoke does not run the logout clean-up when credentials are stored`() =
        runTest {
            whenever(loginRepository.isLogoutCleanupPending()).thenReturn(true)
            whenever(accountRepository.getAccountCredentials()).thenReturn(mock<UserCredentials>())

            underTest()

            verifyNoInteractions(localLogoutAppUseCase)
        }
}
