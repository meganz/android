package mega.privacy.android.domain.usecase.multiaccount

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.entity.login.AccountSwitchStatus
import mega.privacy.android.domain.entity.login.LoginStatus
import mega.privacy.android.domain.exception.NetworkUnavailableException
import mega.privacy.android.domain.logging.Log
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
import javax.inject.Inject

/**
 * Switches to another registered account. The local data of the outgoing account is cleared like
 * on a logout, but its session stays valid, so that the user can switch back without a password.
 */
class SwitchAccountUseCase @Inject constructor(
    private val isConnectedToInternetUseCase: IsConnectedToInternetUseCase,
    private val multiAccountRepository: MultiAccountRepository,
    private val logoutTasks: Set<@JvmSuppressWildcards LogoutTask>,
    private val chatLocalLogoutUseCase: ChatLocalLogoutUseCase,
    private val loginRepository: LoginRepository,
    private val localLogoutAppUseCase: LocalLogoutAppUseCase,
    private val fastLoginUseCase: FastLoginUseCase,
    private val getAccountCredentialsUseCase: GetAccountCredentialsUseCase,
    private val setUserCredentialsUseCase: SetUserCredentialsUseCase,
    private val clearUserCredentialsUseCase: ClearUserCredentialsUseCase,
) {

    /**
     * Invoke.
     *
     * The stored credentials stay those of the outgoing account until the fast login stores the
     * incoming one, so that the app does not show the login screen during the switch. The login
     * waits until the SDK finishes it. When the local logout fails, or the SDK returns an error for
     * the incoming account, [AccountSwitchStatus.ReturningToPreviousAccount] is emitted and the app
     * logs in to the outgoing account again. When that also fails, the credentials are cleared and
     * the app shows the login screen.
     *
     * Collect the returned flow in the application scope. If the collection is cancelled after the
     * local logout, no account is signed in until the app logs in again with the stored
     * credentials.
     *
     * @param session Session of the account to switch to.
     * @return Flow of [AccountSwitchStatus], with the statuses of the fast login.
     * @throws NetworkUnavailableException When the device is offline. Nothing is changed then.
     */
    operator fun invoke(session: String): Flow<AccountSwitchStatus> = flow {
        // The login of the incoming account needs the network, so a switch never starts offline.
        if (!isConnectedToInternetUseCase()) throw NetworkUnavailableException()

        val outgoingSession = runCatching { getAccountCredentialsUseCase()?.session }
            .onFailure { Log.e("Failed to read the session of the outgoing account", it) }
            .getOrNull()
        // Register the outgoing account while the SDK is still signed in to it, so that its latest
        // session is stored.
        runCatching { multiAccountRepository.registerCurrentAccount() }
            .onFailure { Log.e("Failed to register the outgoing account", it) }

        val tasks = logoutTasks.filter { it.runsOnAccountSwitch }
        // Nothing is logged out yet, so a cancelled switch stops here without a change.
        currentCoroutineContext().ensureActive()
        // Once the logout starts, it must finish, so that the local data is never cleared halfway.
        val logoutError = withContext(NonCancellable) { logOutOutgoingAccount(tasks) }
        if (logoutError != null) {
            Log.e("Local logout failed, back to the outgoing account", logoutError)
            emitAll(returnToOutgoingAccount(outgoingSession, session, logoutError))
            return@flow
        }

        emitAll(
            fastLogin(session).catch { error ->
                Log.e("Login to the incoming account failed, back to the outgoing account", error)
                emitAll(returnToOutgoingAccount(outgoingSession, session, error))
            }
        )
    }

    /**
     * Runs the logout of the outgoing account with its tasks.
     *
     * @return The error of the local logout, or null when it succeeded.
     */
    private suspend fun logOutOutgoingAccount(tasks: List<LogoutTask>): Throwable? {
        // Some tasks need the outgoing account, for example to remove its server backups.
        tasks.forEach { task ->
            runCatching { task.onPreLogout() }
                .onFailure { Log.e("${task::class.simpleName} failed before a switch", it) }
        }
        val error = runCatching {
            // Chat must log out first, otherwise its logout callback logs out the app again.
            runCatching { chatLocalLogoutUseCase(disableChatApi = true) }
                .onFailure { Log.e("Chat local logout failed before an account switch", it) }
            loginRepository.localLogout()
            localLogoutAppUseCase(isAccountSwitch = true)
        }.exceptionOrNull()
        if (error != null) {
            notifyLogoutFailed(tasks, error)
            return error
        }
        tasks.forEach { task ->
            runCatching { task.onLogoutSuccess() }
                .onFailure { Log.e("${task::class.simpleName} failed on an account switch", it) }
        }
        return null
    }

    // The session of the outgoing account is still valid, so the user goes back to it.
    private fun returnToOutgoingAccount(
        outgoingSession: String?,
        incomingSession: String,
        error: Throwable,
    ): Flow<AccountSwitchStatus> = flow {
        if (outgoingSession.isNullOrBlank() || outgoingSession == incomingSession) {
            abandonSwitch(error)
        }
        emit(AccountSwitchStatus.ReturningToPreviousAccount)
        emitAll(fastLogin(outgoingSession).catch { abandonSwitch(it) })
    }

    // No timeout, like the login at app start: the SDK retries without network and reports it with
    // LoginStatus.LoginWaiting, so only an error from the SDK makes the switch go back.
    private fun fastLogin(session: String) = fastLoginUseCase(
        session = session,
        refreshChatUrl = false,
        disableChatApi = true,
    ).onEach { status ->
        if (status == LoginStatus.LoginSucceed) onAccountSignedIn()
    }.map<LoginStatus, AccountSwitchStatus> { AccountSwitchStatus.Login(it) }

    private suspend fun onAccountSignedIn() {
        runCatching { multiAccountRepository.registerCurrentAccount() }
            .onFailure { Log.e("Failed to register the signed-in account", it) }
        runCatching {
            getAccountCredentialsUseCase()?.let {
                // The fast login does not store the name, and the app reads it from the SDK only
                // when the stored name is empty, so the outgoing account's name is removed here.
                setUserCredentialsUseCase(it.copy(firstName = null, lastName = null))
            }
        }.onFailure { Log.e("Failed to update the credentials after an account switch", it) }
    }

    // Like a failed logout, each task gets onLogoutFailed, so that it can undo onPreLogout, for
    // example restore the backups.
    private suspend fun notifyLogoutFailed(tasks: List<LogoutTask>, error: Throwable) {
        tasks.forEach { task ->
            runCatching { task.onLogoutFailed(error) }
                .onFailure { Log.e("${task::class.simpleName} failed after a failed switch", it) }
        }
    }

    private suspend fun abandonSwitch(error: Throwable): Nothing {
        Log.e("Account switch failed, the current account is cleared", error)
        runCatching { clearUserCredentialsUseCase() }
        throw error
    }
}
