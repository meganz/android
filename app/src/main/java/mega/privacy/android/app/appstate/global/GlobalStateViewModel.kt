package mega.privacy.android.app.appstate.global

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import mega.privacy.android.app.appstate.global.mapper.BlockedStateMapper
import mega.privacy.android.app.appstate.global.model.BlockedState
import mega.privacy.android.app.appstate.global.model.GlobalState
import mega.privacy.android.app.appstate.global.model.RootNodeState
import mega.privacy.android.core.coroutine.logTypeName
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.domain.entity.node.root.RefreshEvent
import mega.privacy.android.domain.usecase.MonitorThemeModeUseCase
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.account.HandleBlockedStateSessionUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountBlockedUseCase
import mega.privacy.android.domain.usecase.account.MonitorUserCredentialsUseCase
import mega.privacy.android.domain.usecase.login.BackgroundFastLoginUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.core.coroutine.logFlow
import mega.privacy.android.shared.account.accountswitch.PendingAccountSwitch
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GlobalStateViewModel @Inject constructor(
    private val monitorThemeModeUseCase: MonitorThemeModeUseCase,
    private val monitorUserCredentialsUseCase: MonitorUserCredentialsUseCase,
    private val monitorAccountBlockedUseCase: MonitorAccountBlockedUseCase,
    private val blockedStateMapper: BlockedStateMapper,
    private val handleBlockedStateSessionUseCase: HandleBlockedStateSessionUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase,
    private val rootNodeExistsUseCase: RootNodeExistsUseCase,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val backgroundFastLoginUseCase: BackgroundFastLoginUseCase,
    private val pendingAccountSwitch: PendingAccountSwitch,
) : ViewModel() {
    private val refreshSessionFlow = MutableSharedFlow<RefreshEvent>()
    private var reportedSwitchTarget: PendingAccountSwitch.Target? = null

    /**
     * Shared lazily rather than while subscribed: this is the navigation authority and must stay
     * current while MegaActivity is stopped behind a legacy Activity, otherwise it resumes with a
     * stale logged-in value after [rootNodeExistsFlow] has already reacted to the logout.
     */
    val state: StateFlow<GlobalState> by lazy {
        getStateValues().catch {
            Timber.e(it, "Error while building auth state")
        }.distinctUntilChanged()
            .logFlow("AuthState") { it.logTypeName() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Lazily,
                initialValue = GlobalState.Loading(ThemeMode.System)
            )
    }

    private fun getStateValues(): Flow<GlobalState> = combine(
        monitorBlockedState(),
        monitorThemeModeUseCase().catch {
            Timber.e(it, "Error monitoring theme mode")
            emit(ThemeMode.System)
        },
        monitorConnectivityUseCase().catch {
            Timber.e(it)
            emit(false)
        },
    ) { blockedState, themeMode, isConnected ->
        if (blockedState is BlockedState.NotBlocked && blockedState.session != null) {
            GlobalState.LoggedIn(
                themeMode = themeMode,
                session = blockedState.session,
                isConnected = isConnected
            )
        } else {
            GlobalState.RequireLogin(
                themeMode = themeMode,
                accountBlockedState = blockedState,
                isConnected = isConnected
            )
        }
    }

    val rootNodeExistsFlow: StateFlow<RootNodeState> by lazy {
        merge(
            monitorFetchNodesFinishUseCase()
                .map { RootNodeState(it) }
                .onStart { emit(initialRootNodeState()) }
                .catch { Timber.e(it, "Error monitoring fetch nodes finish") },
            getPostLoginSessionFlow()
                .catch { Timber.e(it, "Error monitoring post login session") }
                .emitFalseOnLogout(),
            refreshSessionFlow.map {
                RootNodeState(false, it)
            }
        ).catch { Timber.e(it, "Error monitoring fetch nodes finish") }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Lazily,
                initialValue = reportPendingSwitchOrNull() ?: RootNodeState(false)
            )
    }

    private suspend fun doesRootNodeExist(): Boolean =
        runCatching { rootNodeExistsUseCase() }.onFailure { Timber.e(it) }.getOrDefault(false)

    // Reports no root node with RefreshEvent.AccountSwitch, so that the fetch nodes screen runs the
    // switch. Keeps the target for onCleared(), and to keep reporting it after consume().
    private fun reportPendingSwitchOrNull(): RootNodeState? =
        (reportedSwitchTarget ?: pendingAccountSwitch.peek())?.let {
            reportedSwitchTarget = it
            RootNodeState(exists = false, refreshEvent = RefreshEvent.AccountSwitch)
        }

    private suspend fun initialRootNodeState(): RootNodeState =
        reportPendingSwitchOrNull() ?: RootNodeState(doesRootNodeExist())

    private fun getPostLoginSessionFlow(): Flow<String?> = sessionFlow.dropWhile { it != null }

    private fun Flow<String?>.emitFalseOnLogout() = this.filter { it == null }
        .map { RootNodeState(false) }


    private fun monitorBlockedState() =
        combine(
            sessionFlow,
            monitorAccountBlockedUseCase(),
        ) { session, blockedState ->
            val result = blockedStateMapper(blockedState, session)
            handleBlockedStateSessionUseCase(blockedState)
            result
        }

    /**
     * Queue a message to be displayed in the snackbar
     */
    fun queueMessage(message: String) {
        viewModelScope.launch {
            snackbarEventQueue.queueMessage(message)
        }
    }

    fun refreshSession(event: RefreshEvent) {
        viewModelScope.launch {
            refreshSessionFlow.emit(event)
        }
    }

    private val sessionFlow: SharedFlow<String?> by lazy {
        monitorUserCredentialsUseCase()
            .catch { Timber.e(it, "Error monitoring user credentials") }
            .map { it?.session }
            .distinctUntilChanged()
            .shareIn(
                scope = viewModelScope,
                started = SharingStarted.Lazily,
                replay = 1,
            )
    }

    // The target belongs to the task that was restarted for it. If this activity ends before the
    // switch runs, a later activity must not run it without a new user action.
    override fun onCleared() {
        reportedSwitchTarget?.let(pendingAccountSwitch::discard)
        super.onCleared()
    }

    /**
     * Perform fast login in background
     */
    fun backgroundFastLogin() {
        viewModelScope.launch {
            runCatching {
                backgroundFastLoginUseCase()
            }.onSuccess {
                snackbarEventQueue.queueMessage(sharedR.string.login_connected_to_server)
            }
        }
    }
}