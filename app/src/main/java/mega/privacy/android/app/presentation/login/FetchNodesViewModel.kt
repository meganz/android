package mega.privacy.android.app.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import mega.privacy.android.app.appstate.content.navigation.FetchNodeProvider
import mega.privacy.android.app.appstate.global.initialisation.GlobalInitialiser
import mega.privacy.android.app.presentation.extensions.error
import mega.privacy.android.app.presentation.extensions.newError
import mega.privacy.android.app.presentation.login.model.FetchNodesUiState
import mega.privacy.android.app.presentation.login.model.LoginState
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.entity.account.AccountBlockedType
import mega.privacy.android.domain.entity.login.AccountSwitchStatus
import mega.privacy.android.domain.entity.login.FetchNodesUpdate
import mega.privacy.android.domain.entity.login.LoginStatus
import mega.privacy.android.domain.entity.node.root.RefreshEvent
import mega.privacy.android.domain.exception.LoginException
import mega.privacy.android.domain.exception.NetworkUnavailableException
import mega.privacy.android.domain.exception.login.FetchNodesErrorAccess
import mega.privacy.android.domain.exception.login.FetchNodesException
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.LoginMutex
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.account.GetUserDataUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountBlockedUseCase
import mega.privacy.android.domain.usecase.login.IsMegaApiLoggedInUseCase
import mega.privacy.android.domain.usecase.login.FastLoginUseCase
import mega.privacy.android.domain.usecase.login.FetchNodesUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.multiaccount.SwitchAccountUseCase
import mega.privacy.android.domain.usecase.requeststatus.EnableRequestStatusMonitorUseCase
import mega.privacy.android.domain.usecase.requeststatus.MonitorRequestStatusProgressEventUseCase
import mega.privacy.android.domain.usecase.setting.ResetChatSettingsUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.account.accountswitch.PendingAccountSwitch
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber

/**
 *
 * @property state View state as [LoginState]
 */
@HiltViewModel(assistedFactory = FetchNodesViewModel.Factory::class)
class FetchNodesViewModel @AssistedInject constructor(
    private val rootNodeExistsUseCase: RootNodeExistsUseCase,
    private val fastLoginUseCase: FastLoginUseCase,
    private val fetchNodesUseCase: FetchNodesUseCase,
    @LoginMutex private val loginMutex: Mutex,
    private val enableRequestStatusMonitorUseCase: EnableRequestStatusMonitorUseCase,
    private val monitorRequestStatusProgressEventUseCase: MonitorRequestStatusProgressEventUseCase,
    private val ephemeralCredentialManager: EphemeralCredentialManager,
    private val resetChatSettingsUseCase: ResetChatSettingsUseCase,
    private val monitorAccountBlockedUseCase: MonitorAccountBlockedUseCase,
    private val isMegaApiLoggedInUseCase: IsMegaApiLoggedInUseCase,
    private val getUserDataUseCase: GetUserDataUseCase,
    private val globalInitialiser: GlobalInitialiser,
    private val fetchNodeProvider: FetchNodeProvider,
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase,
    @Assisted val args: Args,
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val switchAccountUseCase: SwitchAccountUseCase,
    private val pendingAccountSwitch: PendingAccountSwitch,
    private val snackbarEventQueue: SnackbarEventQueue,
) : ViewModel() {

    // Session of the switch target. handlePostLogin() uses it instead of args.session, which
    // belongs to the outgoing account. Cleared when the switch fails.
    @Volatile
    private var switchTargetSession: String? = null

    private val _state = MutableStateFlow(
        FetchNodesUiState(
            isFromLogin = args.isFromLogin,
            isRefreshSession = args.refreshEvent == RefreshEvent.SdkReload,
        )
    )
    val state: StateFlow<FetchNodesUiState> = _state

    private val cleanFetchNodesUpdate by lazy { FetchNodesUpdate() }

    private var performFetchNodesJob: Job? = null

    init {
        enableAndMonitorRequestStatusProgressEvent()
        viewModelScope.launch { resetChatSettingsUseCase() }

        viewModelScope.launch {
            val blockedTypes = setOf(
                AccountBlockedType.TOS_COPYRIGHT,
                AccountBlockedType.TOS_NON_COPYRIGHT,
                AccountBlockedType.VERIFICATION_EMAIL,
                AccountBlockedType.SUBUSER_DISABLED
            )

            monitorAccountBlockedUseCase()
                .filter { it.type in blockedTypes }
                .collectLatest {
                    stopFetchingNodes()
                }
        }
        performFetchNodesOrLogin()
    }

    private fun performFetchNodesOrLogin() = runCatching {
        viewModelScope.launch {
            // consume() makes sure that the switch runs once. A screen that is not opened for the
            // switch, for example after a password login, drops the stale target.
            val switchTarget = pendingAccountSwitch.consume()
                ?.takeIf { args.refreshEvent == RefreshEvent.AccountSwitch }
            if (switchTarget != null) {
                switchAccount(switchTarget)
            } else if (args.refreshEvent == RefreshEvent.ChangeEnvironment) {
                Timber.d("Fast login due to ${args.refreshEvent} event")
                fastLogin(session = args.session, refreshChatUrl = true)
            } else if (args.refreshEvent == RefreshEvent.SdkReload) {
                Timber.d("Refresh event SdkReload - fetch nodes")
                fetchNodes(isRefreshSession = true)
            } else if (isMegaApiLoggedInUseCase()) {
                Timber.d("User is logged in, fetch nodes")
                handlePostLogin()
                fetchNodes(isRefreshSession = false)
            } else {
                // this case mean user logged in and open app again, so we need to fast login
                Timber.d("User is not logged in, fast login")
                fastLogin(session = args.session, refreshChatUrl = false)
            }
        }
    }.onFailure {
        Timber.e(it, "Error performing fetch nodes or login")
    }

    /**
     * Switch to another registered account. The switch runs here, in the new task, so that no
     * screen of the outgoing account uses the chat engine while that account logs out.
     */
    private fun switchAccount(target: PendingAccountSwitch.Target) {
        Timber.d("Account switch to $target")
        switchTargetSession = target.session
        _state.update {
            it.copy(
                fetchNodesUpdate = cleanFetchNodesUpdate,
                isFastLoginInProgress = true,
                isFastLogin = true,
                loginTemporaryError = null,
                requestStatusProgress = null,
                snackbarMessage = consumed(),
            )
        }
        applicationScope.launch {
            runCatching {
                // Not collectLatest, because it cancels onSwitchFailed() when the next status
                // arrives, and the failure message is then not queued.
                switchAccountUseCase(session = target.session)
                    .collect { status ->
                        when (status) {
                            is AccountSwitchStatus.Login ->
                                status.status.checkStatus(isFastLogin = true)

                            AccountSwitchStatus.ReturningToPreviousAccount ->
                                onSwitchFailed()
                        }
                    }
            }.onFailure { exception ->
                Timber.e(exception, "Account switch failed")
                switchTargetSession = null
                when (exception) {
                    // Thrown before the login, so the outgoing account is still logged in.
                    is NetworkUnavailableException -> {
                        _state.update { it.copy(isFastLoginInProgress = false) }
                        onSwitchFailed()
                        performFetchNodesOrLogin()
                    }

                    is LoginException -> exception.loginFailed()
                    // The use case cleared the credentials, so the app shows the login screen.
                    else -> Unit
                }
            }
        }
    }

    private suspend fun onSwitchFailed() {
        switchTargetSession = null
        runCatching {
            snackbarEventQueue.queueMessage(sharedR.string.general_text_error)
        }.onFailure { Timber.e(it, "Failed to show the account switch failure") }
    }

    private fun enableAndMonitorRequestStatusProgressEvent() {
        viewModelScope.launch {
            runCatching {
                enableRequestStatusMonitorUseCase()
                monitorRequestStatusProgressEventUseCase()
                    .catch { throwable ->
                        Timber.e(throwable)
                        // Hide progress bar on error
                        _state.update {
                            it.copy(requestStatusProgress = null)
                        }
                    }.collect { progress ->
                        _state.update {
                            it.copy(requestStatusProgress = progress)
                        }
                    }
            }.logAndSwallowExceptions()
        }
    }

    /**
     * Fast login.
     * Checks whether a login is already in progress.
     * This may be triggered by other workers calling
     * [mega.privacy.android.domain.usecase.login.BackgroundFastLoginUseCase].
     *
     * @param session Session.
     * @param refreshChatUrl Refresh chat url.
     */
    private fun fastLogin(session: String, refreshChatUrl: Boolean) {
        _state.update {
            it.copy(
                fetchNodesUpdate = cleanFetchNodesUpdate,
                isFastLoginInProgress = true,
                isFastLogin = true,
                loginTemporaryError = null,
                requestStatusProgress = null,
                snackbarMessage = consumed()
            )
        }

        applicationScope.launch {
            var retry = 1
            while (loginMutex.isLocked && retry <= 3) {
                Timber.d("Wait for the isLoggingIn lock to be available")
                delay(1000L * retry)
                if (rootNodeExistsUseCase()) {
                    Timber.d("Root node exists")
                    handlePostLogin()
                    return@launch
                }
                retry++
            }
            if (loginMutex.isLocked) {
                Timber.w("Another login is processing, skip fast login")
                monitorFetchNodesFinish()
            } else {
                performFastLogin(session, refreshChatUrl)
            }
        }
    }

    private suspend fun monitorFetchNodesFinish() {
        monitorFetchNodesFinishUseCase()
            .catch { Timber.e(it) }
            .filter { it }
            .take(1)
            .collect {
                handlePostLogin()
                fetchNodeProvider.clearLoginByAccount()
            }
    }

    private fun performFastLogin(session: String, refreshChatUrl: Boolean) =
        viewModelScope.launch {
            runCatching {
                fastLoginUseCase(
                    session,
                    refreshChatUrl,
                    disableChatApi = true
                ).collectLatest { status -> status.checkStatus(isFastLogin = true) }
            }.onFailure { exception ->
                if (exception !is LoginException) return@onFailure
                exception.loginFailed()
            }
        }

    private fun LoginException.loginFailed() =
        _state.update { loginState ->
            //If LoginBlockedAccount will processed at the `onEvent` when receive an EVENT_ACCOUNT_BLOCKED
            //If LoginLoggedOutFromOtherLocation will be handled in the Activity
            val snackbarMessage = triggered(this.newError)
            loginState.copy(
                snackbarMessage = snackbarMessage
            )
        }

    private fun LoginStatus.checkStatus(isFastLogin: Boolean = false) = when (this) {
        LoginStatus.LoginStarted -> {
            Timber.d("Login started")
            _state.update {
                it.copy(loginTemporaryError = null)
            }
        }

        LoginStatus.LoginSucceed -> {
            // If fast login, state already updated.
            Timber.d("Login finished")
            if (isFastLogin) {
                _state.update {
                    it.copy(
                        loginTemporaryError = null,
                        isFastLoginInProgress = false
                    )
                }
            } else {
                ephemeralCredentialManager.setEphemeralCredential(null)
                _state.update {
                    it.copy(
                        fetchNodesUpdate = cleanFetchNodesUpdate,
                    )
                }
            }
            handlePostLogin()
            getUserData()
            fetchNodes()
        }

        LoginStatus.LoginCannotStart -> {
            Timber.d("Login cannot start")
            _state.update {
                it.copy(
                    loginTemporaryError = null,
                )
            }
        }

        is LoginStatus.LoginResumed -> {
            Timber.d("Login resumed")
            _state.update {
                it.copy(loginTemporaryError = null)
            }
        }

        is LoginStatus.LoginWaiting -> {
            Timber.d("Login waiting")
            // Ignore the temporary error if request status event is in progress
            if (!state.value.isRequestStatusInProgress) {
                _state.update {
                    it.copy(loginTemporaryError = this.error)
                }
            } else {
                Unit
            }
        }
    }

    private fun getUserData() {
        applicationScope.launch {
            runCatching {
                getUserDataUseCase()
            }.onFailure { exception ->
                Timber.e(exception, "Error getting user data")
            }
        }
    }

    /**
     * Fetch nodes.
     */
    private fun fetchNodes(isRefreshSession: Boolean = false) {
        viewModelScope.launch {
            if (isRefreshSession) {
                _state.update { it.copy(fetchNodesUpdate = cleanFetchNodesUpdate) }
            }

            Timber.d("fetch nodes started")
            performFetchNodes(isRefreshSession)
        }
    }

    private fun performFetchNodes(isRefreshSession: Boolean) {
        performFetchNodesJob = viewModelScope.launch {
            runCatching {
                fetchNodesUseCase(isRefreshSession).collectLatest { update ->
                    if (update.progress?.floatValue == 1F) {
                        fetchNodeProvider.clearLoginByAccount()
                        Timber.d("fetch nodes finished")
                    } else {
                        Timber.d("fetch nodes update $update")
                    }
                    _state.update { it.copy(fetchNodesUpdate = update) }
                }
            }.onFailure { exception ->
                when (exception) {
                    is CancellationException -> return@launch
                    !is FetchNodesException -> {
                        Timber.e(exception)
                        return@launch
                    }

                    else -> {
                        _state.update { state ->
                            val messageId =
                                exception.takeUnless { exception is FetchNodesErrorAccess }

                            state.copy(
                                snackbarMessage = messageId?.let { triggered(exception.error) }
                                    ?: consumed()
                            )
                        }
                    }
                }
            }
        }
    }

    private fun handlePostLogin() {
        globalInitialiser.onPostLogin(
            session = switchTargetSession ?: args.session,
            isFastLogin = !fetchNodeProvider.isLogInByAccount
        )
    }

    private fun stopFetchingNodes() {
        performFetchNodesJob?.cancel()
    }

    companion object Companion {

        /**
         * Intent action for opening app.
         */
        private const val ACTION_OPEN_APP = "OPEN_APP"
    }

    @AssistedFactory
    interface Factory {
        fun create(navKey: Args): FetchNodesViewModel
    }

    data class Args(
        val session: String,
        val isFromLogin: Boolean = false,
        val refreshEvent: RefreshEvent? = null,
    )
}
