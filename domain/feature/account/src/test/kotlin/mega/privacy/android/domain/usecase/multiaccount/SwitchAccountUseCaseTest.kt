package mega.privacy.android.domain.usecase.multiaccount

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.login.AccountSwitchStatus
import mega.privacy.android.domain.entity.login.LoginStatus
import mega.privacy.android.domain.entity.user.UserCredentials
import mega.privacy.android.domain.exception.LoginLoggedOutFromOtherLocation
import mega.privacy.android.domain.exception.NetworkUnavailableException
import mega.privacy.android.domain.repository.MultiAccountRepository
import mega.privacy.android.domain.repository.security.LoginRepository
import mega.privacy.android.domain.usecase.account.ClearUserCredentialsUseCase
import mega.privacy.android.domain.usecase.account.SetUserCredentialsUseCase
import mega.privacy.android.domain.usecase.login.ChatLocalLogoutUseCase
import mega.privacy.android.domain.usecase.login.FastLoginUseCase
import mega.privacy.android.domain.usecase.login.GetAccountCredentialsUseCase
import mega.privacy.android.domain.usecase.login.LocalLogoutAppUseCase
import mega.privacy.android.domain.usecase.logout.LogoutTask
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SwitchAccountUseCaseTest {

    private lateinit var underTest: SwitchAccountUseCase

    private val isConnectedToInternetUseCase = mock<IsConnectedToInternetUseCase>()
    private val multiAccountRepository = mock<MultiAccountRepository>()
    private val switchTask = mock<LogoutTask>()
    private val logoutOnlyTask = mock<LogoutTask>()
    private val chatLocalLogoutUseCase = mock<ChatLocalLogoutUseCase>()
    private val loginRepository = mock<LoginRepository>()
    private val localLogoutAppUseCase = mock<LocalLogoutAppUseCase>()
    private val fastLoginUseCase = mock<FastLoginUseCase>()
    private val getAccountCredentialsUseCase = mock<GetAccountCredentialsUseCase>()
    private val setUserCredentialsUseCase = mock<SetUserCredentialsUseCase>()
    private val clearUserCredentialsUseCase = mock<ClearUserCredentialsUseCase>()

    private val outgoingCredentials = UserCredentials(
        email = "old@example.com",
        session = OUTGOING_SESSION,
        firstName = "Old",
        lastName = "Name",
        myHandle = "111",
    )

    @BeforeEach
    fun setUp() = runTest {
        reset(
            isConnectedToInternetUseCase,
            multiAccountRepository,
            chatLocalLogoutUseCase,
            loginRepository,
            localLogoutAppUseCase,
            fastLoginUseCase,
            getAccountCredentialsUseCase,
            setUserCredentialsUseCase,
            clearUserCredentialsUseCase,
        )
        reset(switchTask, logoutOnlyTask)
        whenever(switchTask.runsOnAccountSwitch).thenReturn(true)
        whenever(logoutOnlyTask.runsOnAccountSwitch).thenReturn(false)
        whenever(isConnectedToInternetUseCase()).thenReturn(true)
        whenever(getAccountCredentialsUseCase()).thenReturn(outgoingCredentials)
        underTest = SwitchAccountUseCase(
            isConnectedToInternetUseCase = isConnectedToInternetUseCase,
            multiAccountRepository = multiAccountRepository,
            logoutTasks = setOf(switchTask, logoutOnlyTask),
            chatLocalLogoutUseCase = chatLocalLogoutUseCase,
            loginRepository = loginRepository,
            localLogoutAppUseCase = localLogoutAppUseCase,
            fastLoginUseCase = fastLoginUseCase,
            getAccountCredentialsUseCase = getAccountCredentialsUseCase,
            setUserCredentialsUseCase = setUserCredentialsUseCase,
            clearUserCredentialsUseCase = clearUserCredentialsUseCase,
        )
    }

    @Test
    fun `test that invoke changes nothing when the device is offline`() = runTest {
        whenever(isConnectedToInternetUseCase()).thenReturn(false)

        assertThrows<NetworkUnavailableException> { underTest(SESSION).toList() }

        verifyNoInteractions(multiAccountRepository, loginRepository, localLogoutAppUseCase)
    }

    @Test
    fun `test that invoke logs out locally and clears the data like a logout before the login`() =
        runTest {
            stubFastLogin(SESSION, succeed = true)

            underTest(SESSION).toList()

            inOrder(
                multiAccountRepository,
                switchTask,
                chatLocalLogoutUseCase,
                loginRepository,
                localLogoutAppUseCase,
                fastLoginUseCase,
            ) {
                verify(multiAccountRepository).registerCurrentAccount()
                verify(switchTask).onPreLogout()
                verify(chatLocalLogoutUseCase).invoke(true)
                verify(loginRepository).localLogout()
                verify(localLogoutAppUseCase).invoke(isAccountSwitch = true)
                verify(switchTask).onLogoutSuccess()
                verify(fastLoginUseCase).invoke(SESSION, false, true)
            }
            verify(loginRepository, never()).logout()
        }

    @Test
    fun `test that invoke skips the logout tasks that do not run on a switch`() = runTest {
        stubFastLogin(SESSION, succeed = true)

        underTest(SESSION).toList()

        verify(logoutOnlyTask, never()).onPreLogout()
        verify(logoutOnlyTask, never()).onLogoutSuccess()
    }

    @Test
    fun `test that invoke registers the incoming account and clears the old name after the login`() =
        runTest {
            stubFastLogin(SESSION, succeed = true)

            val statuses = underTest(SESSION).toList()

            assertThat(statuses).containsExactly(
                AccountSwitchStatus.Login(LoginStatus.LoginStarted),
                AccountSwitchStatus.Login(LoginStatus.LoginSucceed),
            ).inOrder()
            verify(multiAccountRepository, times(2)).registerCurrentAccount()
            verify(setUserCredentialsUseCase)
                .invoke(outgoingCredentials.copy(firstName = null, lastName = null))
            verify(clearUserCredentialsUseCase, never()).invoke()
        }

    @Test
    fun `test that invoke tells the caller and logs in to the outgoing account when the incoming login fails`() =
        runTest {
            stubFastLogin(SESSION, succeed = false)
            stubFastLogin(OUTGOING_SESSION, succeed = true)

            val statuses = underTest(SESSION).toList()

            assertThat(statuses).containsExactly(
                AccountSwitchStatus.ReturningToPreviousAccount,
                AccountSwitchStatus.Login(LoginStatus.LoginStarted),
                AccountSwitchStatus.Login(LoginStatus.LoginSucceed),
            ).inOrder()
            verify(fastLoginUseCase).invoke(OUTGOING_SESSION, false, true)
            verify(clearUserCredentialsUseCase, never()).invoke()
        }

    @Test
    fun `test that invoke forwards the waiting status and does not go back to the outgoing account`() =
        runTest {
            val waiting = LoginStatus.LoginWaiting(error = null)
            whenever(fastLoginUseCase(SESSION, refreshChatUrl = false, disableChatApi = true))
                .thenReturn(flowOf(LoginStatus.LoginStarted, waiting, LoginStatus.LoginSucceed))

            val statuses = underTest(SESSION).toList()

            assertThat(statuses).containsExactly(
                AccountSwitchStatus.Login(LoginStatus.LoginStarted),
                AccountSwitchStatus.Login(waiting),
                AccountSwitchStatus.Login(LoginStatus.LoginSucceed),
            ).inOrder()
            verify(fastLoginUseCase, never()).invoke(OUTGOING_SESSION, false, true)
        }

    @Test
    fun `test that invoke clears the credentials when both logins fail`() = runTest {
        stubFastLogin(SESSION, succeed = false)
        stubFastLogin(OUTGOING_SESSION, succeed = false)

        assertThrows<LoginLoggedOutFromOtherLocation> { underTest(SESSION).toList() }

        verify(clearUserCredentialsUseCase).invoke()
    }

    @Test
    fun `test that invoke changes nothing when cancelled before the logout starts`() = runTest {
        lateinit var job: Job
        whenever(multiAccountRepository.registerCurrentAccount()).thenAnswer { job.cancel() }

        job = launch { underTest(SESSION).collect {} }
        job.join()

        verify(switchTask, never()).onPreLogout()
        verify(loginRepository, never()).localLogout()
        verify(clearUserCredentialsUseCase, never()).invoke()
    }

    @Test
    fun `test that invoke finishes the logout and keeps the credentials when cancelled in onPreLogout`() =
        runTest {
            lateinit var job: Job
            whenever(switchTask.onPreLogout()).thenAnswer { job.cancel() }

            job = launch { underTest(SESSION).collect {} }
            job.join()

            verify(loginRepository).localLogout()
            verify(localLogoutAppUseCase).invoke(isAccountSwitch = true)
            verify(switchTask).onLogoutSuccess()
            verify(switchTask, never()).onLogoutFailed(any())
            verify(clearUserCredentialsUseCase, never()).invoke()
        }

    @Test
    fun `test that invoke finishes the logout and keeps the credentials when cancelled during the logout`() =
        runTest {
            lateinit var job: Job
            whenever(loginRepository.localLogout()).thenAnswer { job.cancel() }

            job = launch { underTest(SESSION).collect {} }
            job.join()

            verify(localLogoutAppUseCase).invoke(isAccountSwitch = true)
            verify(switchTask).onLogoutSuccess()
            verify(switchTask, never()).onLogoutFailed(any())
            verify(clearUserCredentialsUseCase, never()).invoke()
        }

    @Test
    fun `test that invoke undoes the tasks and goes back to the outgoing account when the local logout fails`() =
        runTest {
            whenever(loginRepository.localLogout()).thenThrow(IllegalStateException())
            stubFastLogin(OUTGOING_SESSION, succeed = true)

            val statuses = underTest(SESSION).toList()

            assertThat(statuses).containsExactly(
                AccountSwitchStatus.ReturningToPreviousAccount,
                AccountSwitchStatus.Login(LoginStatus.LoginStarted),
                AccountSwitchStatus.Login(LoginStatus.LoginSucceed),
            ).inOrder()
            verify(switchTask).onLogoutFailed(any())
            verify(switchTask, never()).onLogoutSuccess()
            verify(fastLoginUseCase, never()).invoke(SESSION, false, true)
            verify(clearUserCredentialsUseCase, never()).invoke()
        }

    @Test
    fun `test that invoke clears the credentials when the local logout and the outgoing login fail`() =
        runTest {
            whenever(loginRepository.localLogout()).thenThrow(IllegalStateException())
            stubFastLogin(OUTGOING_SESSION, succeed = false)

            assertThrows<LoginLoggedOutFromOtherLocation> { underTest(SESSION).toList() }

            verify(clearUserCredentialsUseCase).invoke()
            verify(fastLoginUseCase, never()).invoke(SESSION, false, true)
        }

    @Test
    fun `test that invoke continues the switch when a task fails in onPreLogout`() = runTest {
        whenever(switchTask.onPreLogout()).thenThrow(IllegalStateException())
        stubFastLogin(SESSION, succeed = true)

        underTest(SESSION).toList()

        verify(loginRepository).localLogout()
        verify(fastLoginUseCase).invoke(SESSION, false, true)
        verify(clearUserCredentialsUseCase, never()).invoke()
    }

    @Test
    fun `test that invoke continues the switch when the chat logout fails`() = runTest {
        whenever(chatLocalLogoutUseCase(true)).thenThrow(IllegalStateException())
        stubFastLogin(SESSION, succeed = true)

        underTest(SESSION).toList()

        verify(loginRepository).localLogout()
        verify(fastLoginUseCase).invoke(SESSION, false, true)
        verify(clearUserCredentialsUseCase, never()).invoke()
    }

    @Test
    fun `test that invoke clears the credentials without going back when the outgoing session is unknown`() =
        runTest {
            whenever(getAccountCredentialsUseCase()).thenReturn(null)
            stubFastLogin(SESSION, succeed = false)
            val statuses = mutableListOf<AccountSwitchStatus>()

            assertThrows<LoginLoggedOutFromOtherLocation> { underTest(SESSION).toList(statuses) }

            assertThat(statuses).isEmpty()
            verify(fastLoginUseCase, times(1)).invoke(any(), any(), any())
            verify(clearUserCredentialsUseCase).invoke()
        }

    @Test
    fun `test that invoke clears the credentials without going back when the outgoing session is the same`() =
        runTest {
            whenever(getAccountCredentialsUseCase())
                .thenReturn(outgoingCredentials.copy(session = SESSION))
            stubFastLogin(SESSION, succeed = false)
            val statuses = mutableListOf<AccountSwitchStatus>()

            assertThrows<LoginLoggedOutFromOtherLocation> { underTest(SESSION).toList(statuses) }

            assertThat(statuses).isEmpty()
            verify(fastLoginUseCase, times(1)).invoke(any(), any(), any())
            verify(clearUserCredentialsUseCase).invoke()
        }

    private fun stubFastLogin(session: String, succeed: Boolean) {
        whenever(fastLoginUseCase(session, refreshChatUrl = false, disableChatApi = true))
            .thenReturn(
                if (succeed) {
                    flowOf(LoginStatus.LoginStarted, LoginStatus.LoginSucceed)
                } else {
                    flow { throw LoginLoggedOutFromOtherLocation() }
                }
            )
    }

    private companion object {
        const val SESSION = "incoming-session"
        const val OUTGOING_SESSION = "outgoing-session"
    }
}
