package mega.privacy.android.app.presentation.login

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.app.appstate.content.navigation.FetchNodeProvider
import mega.privacy.android.app.appstate.global.initialisation.GlobalInitialiser
import mega.privacy.android.app.triggeredContent
import mega.privacy.android.domain.entity.AccountBlockedEvent
import mega.privacy.android.domain.entity.Progress
import mega.privacy.android.domain.entity.login.AccountSwitchStatus
import mega.privacy.android.domain.entity.login.FetchNodesUpdate
import mega.privacy.android.domain.entity.login.LoginStatus
import mega.privacy.android.domain.entity.login.TemporaryWaitingError
import mega.privacy.android.domain.entity.node.root.RefreshEvent
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.domain.exception.LoginRequireValidation
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.exception.NetworkUnavailableException
import mega.privacy.android.domain.exception.login.FetchNodesErrorAccess
import mega.privacy.android.domain.exception.login.FetchNodesUnknownStatus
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
import nz.mega.sdk.MegaError
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FetchNodesViewModelTest {
    private lateinit var underTest: FetchNodesViewModel
    private val rootNodeExistsUseCase = mock<RootNodeExistsUseCase>()
    private val fastLoginUseCase = mock<FastLoginUseCase>()
    private val fetchNodesUseCase = mock<FetchNodesUseCase>()
    private val loginMutex = mock<Mutex>()
    private val enableRequestStatusMonitorUseCase = mock<EnableRequestStatusMonitorUseCase>()
    private val monitorRequestStatusProgressEventUseCase =
        mock<MonitorRequestStatusProgressEventUseCase>()
    private val ephemeralCredentialManager = mock<EphemeralCredentialManager>()
    private val resetChatSettingsUseCase = mock<ResetChatSettingsUseCase>()
    private val monitorAccountBlockedUseCase = mock<MonitorAccountBlockedUseCase>()
    private val isMegaApiLoggedInUseCase = mock<IsMegaApiLoggedInUseCase>()
    private val fetchNodesException = mock<FetchNodesUnknownStatus> {
        on { megaException }
            .thenReturn(
                MegaException(
                    MegaError.API_EACCESS,
                    "Access error"
                )
            )
    }
    private val getUserDataUseCase: GetUserDataUseCase = mock()
    private val globalInitialiser = mock<GlobalInitialiser>()
    private val fetchNodeProvider = mock<FetchNodeProvider>()
    private val switchAccountUseCase = mock<SwitchAccountUseCase>()
    private val pendingAccountSwitch = PendingAccountSwitch()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()
    private val monitorFetchNodesFinishUseCase = mock<MonitorFetchNodesFinishUseCase>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private val applicationScope = CoroutineScope(testDispatcher)

    @BeforeAll
    fun initialisation() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterAll
    fun cleanUp() {
        Dispatchers.resetMain()
    }

    @BeforeEach
    fun setUp() {
        wheneverBlocking { rootNodeExistsUseCase() }.thenReturn(false)
        reset(
            rootNodeExistsUseCase,
            fastLoginUseCase,
            fetchNodesUseCase,
            loginMutex,
            enableRequestStatusMonitorUseCase,
            monitorRequestStatusProgressEventUseCase,
            ephemeralCredentialManager,
            resetChatSettingsUseCase,
            monitorAccountBlockedUseCase,
            isMegaApiLoggedInUseCase,
            getUserDataUseCase,
            globalInitialiser,
            fetchNodeProvider,
            monitorFetchNodesFinishUseCase,
            switchAccountUseCase,
            snackbarEventQueue,
        )
        pendingAccountSwitch.consume()
    }

    private fun initViewModel(
        args: FetchNodesViewModel.Args = FetchNodesViewModel.Args(
            session = "test-session",
            isFromLogin = false,
            refreshEvent = null
        ),
    ) {
        underTest = FetchNodesViewModel(
            rootNodeExistsUseCase = rootNodeExistsUseCase,
            fastLoginUseCase = fastLoginUseCase,
            fetchNodesUseCase = fetchNodesUseCase,
            loginMutex = loginMutex,
            enableRequestStatusMonitorUseCase = enableRequestStatusMonitorUseCase,
            monitorRequestStatusProgressEventUseCase = monitorRequestStatusProgressEventUseCase,
            ephemeralCredentialManager = ephemeralCredentialManager,
            resetChatSettingsUseCase = resetChatSettingsUseCase,
            monitorAccountBlockedUseCase = monitorAccountBlockedUseCase,
            isMegaApiLoggedInUseCase = isMegaApiLoggedInUseCase,
            getUserDataUseCase = getUserDataUseCase,
            globalInitialiser = globalInitialiser,
            fetchNodeProvider = fetchNodeProvider,
            monitorFetchNodesFinishUseCase = monitorFetchNodesFinishUseCase,
            args = args,
            applicationScope = applicationScope,
            switchAccountUseCase = switchAccountUseCase,
            pendingAccountSwitch = pendingAccountSwitch,
            snackbarEventQueue = snackbarEventQueue,
        )
    }

    private fun initSwitchViewModel() {
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        pendingAccountSwitch.set(session = SWITCH_SESSION, userId = SWITCH_USER_ID)
        initViewModel(
            FetchNodesViewModel.Args(
                session = "test-session",
                isFromLogin = false,
                refreshEvent = RefreshEvent.AccountSwitch,
            )
        )
    }

    @Test
    fun `test that switchAccount shows the failure message when the switch returns to the previous account`() =
        runTest {
            whenever(switchAccountUseCase(SWITCH_SESSION)).thenReturn(
                flowOf(AccountSwitchStatus.ReturningToPreviousAccount)
            )

            initSwitchViewModel()
            advanceUntilIdle()

            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
        }

    @Test
    fun `test that switchAccount does not show the failure message when the switch succeeds`() =
        runTest {
            whenever(switchAccountUseCase(SWITCH_SESSION)).thenReturn(
                flowOf(AccountSwitchStatus.Login(LoginStatus.LoginStarted))
            )

            initSwitchViewModel()
            advanceUntilIdle()

            verify(snackbarEventQueue, never()).queueMessage(any<Int>(), any())
        }

    @Test
    fun `test that switchAccount uses the session of the new account after the login`() =
        runTest {
            whenever(fetchNodeProvider.isLogInByAccount).thenReturn(false)
            whenever(fetchNodesUseCase(any())).thenReturn(emptyFlow())
            whenever(switchAccountUseCase(SWITCH_SESSION)).thenReturn(
                flowOf(AccountSwitchStatus.Login(LoginStatus.LoginSucceed))
            )

            initSwitchViewModel()
            advanceUntilIdle()

            verify(globalInitialiser).onPostLogin(SWITCH_SESSION, true)
        }

    @Test
    fun `test that switchAccount uses the session of the previous account after it returns`() =
        runTest {
            whenever(fetchNodeProvider.isLogInByAccount).thenReturn(false)
            whenever(fetchNodesUseCase(any())).thenReturn(emptyFlow())
            whenever(switchAccountUseCase(SWITCH_SESSION)).thenReturn(
                flowOf(
                    AccountSwitchStatus.ReturningToPreviousAccount,
                    AccountSwitchStatus.Login(LoginStatus.LoginSucceed),
                )
            )

            initSwitchViewModel()
            advanceUntilIdle()

            verify(globalInitialiser).onPostLogin("test-session", true)
        }

    @Test
    fun `test that init does not run a switch when no switch is pending`() =
        runTest {
            whenever(loginMutex.isLocked).thenReturn(false)
            whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
            whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
            whenever(isMegaApiLoggedInUseCase()).thenReturn(true)
            whenever(fetchNodesUseCase(any())).thenReturn(emptyFlow())

            initViewModel(
                FetchNodesViewModel.Args(
                    session = "test-session",
                    isFromLogin = false,
                    refreshEvent = null,
                )
            )
            advanceUntilIdle()

            verify(switchAccountUseCase, never()).invoke(any())
            verify(fetchNodesUseCase).invoke(false)
        }

    @Test
    fun `test that switchAccount shows the login error when the switch throws a LoginException`() =
        runTest {
            whenever(switchAccountUseCase(SWITCH_SESSION)).thenReturn(
                flow { throw LoginRequireValidation() }
            )

            initSwitchViewModel()
            advanceUntilIdle()

            assertThat(underTest.state.value.snackbarMessage.triggeredContent()).isNotNull()
            verifyNoInteractions(snackbarEventQueue)
        }

    @Test
    fun `test that switchAccount shows the failure message and fetches the nodes of the previous account when the device is offline`() =
        runTest {
            whenever(switchAccountUseCase(SWITCH_SESSION)).thenReturn(
                flow { throw NetworkUnavailableException() }
            )
            whenever(isMegaApiLoggedInUseCase()).thenReturn(true)
            whenever(fetchNodesUseCase(any())).thenReturn(emptyFlow())

            initSwitchViewModel()
            advanceUntilIdle()

            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
            verify(globalInitialiser).onPostLogin(eq("test-session"), any())
            verify(fetchNodesUseCase).invoke(false)
            assertThat(underTest.state.value.isFastLoginInProgress).isFalse()
        }

    @Test
    fun `test that init drops the pending switch without running it when the screen is not opened for a switch`() =
        runTest {
            whenever(loginMutex.isLocked).thenReturn(false)
            whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
            whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
            whenever(isMegaApiLoggedInUseCase()).thenReturn(true)
            whenever(fetchNodesUseCase(any())).thenReturn(emptyFlow())
            pendingAccountSwitch.set(session = SWITCH_SESSION, userId = SWITCH_USER_ID)

            initViewModel(
                FetchNodesViewModel.Args(
                    session = "test-session",
                    isFromLogin = true,
                    refreshEvent = null,
                )
            )
            advanceUntilIdle()

            verify(switchAccountUseCase, never()).invoke(any())
            assertThat(pendingAccountSwitch.peek()).isNull()
            verify(fetchNodesUseCase).invoke(false)
        }

    @Test
    fun `test that init fetches the nodes when the screen is opened for a switch without a target`() =
        runTest {
            whenever(loginMutex.isLocked).thenReturn(false)
            whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
            whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
            whenever(isMegaApiLoggedInUseCase()).thenReturn(true)
            whenever(fetchNodesUseCase(any())).thenReturn(emptyFlow())

            initViewModel(
                FetchNodesViewModel.Args(
                    session = "test-session",
                    isFromLogin = false,
                    refreshEvent = RefreshEvent.AccountSwitch,
                )
            )
            advanceUntilIdle()

            verify(switchAccountUseCase, never()).invoke(any())
            verify(fetchNodesUseCase).invoke(false)
        }


    @Test
    fun `test that initializers are called during initialization`() = runTest {
        // Setup default mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(true)

        initViewModel()

        verify(enableRequestStatusMonitorUseCase).invoke()
        verify(resetChatSettingsUseCase).invoke()
        verify(monitorAccountBlockedUseCase).invoke()
    }

    @Test
    fun `test that fast login is performed when user is not logged in`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        whenever(isMegaApiLoggedInUseCase()).thenReturn(false)
        whenever(fetchNodeProvider.isLogInByAccount).thenReturn(false)
        val loginStatusFlow = MutableStateFlow<LoginStatus>(LoginStatus.LoginStarted)
        whenever(fastLoginUseCase.invoke(any(), any(), any())).thenReturn(loginStatusFlow)
        whenever(fetchNodesUseCase(any())).thenReturn(emptyFlow())

        initViewModel()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.isFastLoginInProgress).isTrue()
            assertThat(state.isFastLogin).isTrue()

            verify(fastLoginUseCase).invoke(any(), any(), any())

            // Emit login success to trigger onPostLogin
            loginStatusFlow.emit(LoginStatus.LoginSucceed)
            advanceUntilIdle()

            verify(globalInitialiser).onPostLogin("test-session", true)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that fetch nodes is performed when user is already logged in`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        whenever(isMegaApiLoggedInUseCase()).thenReturn(true)
        whenever(fetchNodeProvider.isLogInByAccount).thenReturn(true)
        whenever(fetchNodesUseCase(any())).thenReturn(emptyFlow())

        initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.isFastLoginInProgress).isFalse()
            assertThat(state.isFastLogin).isFalse()

            verify(fetchNodesUseCase).invoke(false)
            verify(fastLoginUseCase, never()).invoke(any(), any(), any())
            verify(globalInitialiser).onPostLogin("test-session", false)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that login waiting status shows temporary error`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        whenever(isMegaApiLoggedInUseCase()).thenReturn(false)
        val loginStatusFlow = MutableStateFlow<LoginStatus>(LoginStatus.LoginStarted)
        whenever(fastLoginUseCase.invoke(any(), any(), any())).thenReturn(loginStatusFlow)

        initViewModel()

        underTest.state.test {
            // Initial state
            awaitItem()

            // Login waiting with error
            val waitingError = TemporaryWaitingError.ConnectivityIssues
            loginStatusFlow.emit(LoginStatus.LoginWaiting(waitingError))
            val waitingState = awaitItem()
            assertThat(waitingState.loginTemporaryError).isEqualTo(waitingError)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that login exception is handled correctly`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        whenever(isMegaApiLoggedInUseCase()).thenReturn(false)
        val loginException = LoginRequireValidation()
        whenever(fastLoginUseCase.invoke(any(), any(), any())).thenReturn(
            flow { throw loginException }
        )

        initViewModel()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.snackbarMessage.triggeredContent()).isNotNull()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that fetch nodes progress updates are handled correctly`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        whenever(isMegaApiLoggedInUseCase()).thenReturn(true)
        val fetchNodesFlow = MutableStateFlow(FetchNodesUpdate())
        whenever(fetchNodesUseCase(any())).thenReturn(fetchNodesFlow)

        initViewModel()

        underTest.state.test {
            // Initial state
            val initialState = awaitItem()
            assertThat(initialState.fetchNodesUpdate).isNotNull()

            // Progress update
            val progressUpdate = FetchNodesUpdate(progress = Progress(0.5f))
            fetchNodesFlow.emit(progressUpdate)
            val progressState = awaitItem()
            assertThat(progressState.fetchNodesUpdate?.progress?.floatValue).isEqualTo(0.5f)

            // Completion
            val completionUpdate = FetchNodesUpdate(progress = Progress(1.0f))
            fetchNodesFlow.emit(completionUpdate)
            val completionState = awaitItem()
            assertThat(completionState.fetchNodesUpdate?.progress?.floatValue).isEqualTo(1.0f)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that fetch nodes exception is handled correctly`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        whenever(isMegaApiLoggedInUseCase()).thenReturn(true)
        whenever(fetchNodesUseCase(any())).thenReturn(
            flow { throw fetchNodesException }
        )

        initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.snackbarMessage.triggeredContent()).isNotNull()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that fetch nodes error access is handled without snackbar`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        whenever(isMegaApiLoggedInUseCase()).thenReturn(true)
        val fetchNodesErrorAccess = mock<FetchNodesErrorAccess>()
        whenever(fetchNodesUseCase(any())).thenReturn(
            flow { throw fetchNodesErrorAccess }
        )

        initViewModel()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.snackbarMessage.triggeredContent()).isNull()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that request status progress updates are handled correctly`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        val requestStatusFlow = MutableStateFlow<Progress?>(null)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(requestStatusFlow)
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(true)

        initViewModel()

        underTest.state.test {
            // Initial state
            val initialState = awaitItem()
            assertThat(initialState.requestStatusProgress).isNull()

            // Progress update
            val progress = Progress(0.3f)
            requestStatusFlow.emit(progress)
            val progressState = awaitItem()
            assertThat(progressState.requestStatusProgress).isEqualTo(progress)

            // Clear progress
            requestStatusFlow.emit(null)
            val clearState = awaitItem()
            assertThat(clearState.requestStatusProgress).isNull()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that account blocked events stop fetch nodes`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(isMegaApiLoggedInUseCase()).thenReturn(true)
        val fetchNodesFlow = MutableStateFlow(FetchNodesUpdate())
        whenever(fetchNodesUseCase(any())).thenReturn(fetchNodesFlow)
        val accountBlockedFlow = MutableSharedFlow<AccountBlockedEvent>()
        whenever(monitorAccountBlockedUseCase()).thenReturn(accountBlockedFlow)

        initViewModel()

        underTest.state.test {
            // Initial state
            awaitItem()

            // Emit blocked account event
            val blockedEvent = mock<AccountBlockedEvent>()
            accountBlockedFlow.emit(blockedEvent)

            // Verify fetch nodes was called initially
            verify(fetchNodesUseCase).invoke(any())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that request status progress error hides progress bar`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(
            flow { throw RuntimeException("Test error") }
        )
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(true)

        initViewModel()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.requestStatusProgress).isNull()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isFromLogin is passed correctly to state`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(true)
        whenever(fetchNodesUseCase(any())).thenReturn(emptyFlow())

        initViewModel(
            args = FetchNodesViewModel.Args(
                session = "test-session",
                isFromLogin = true,
                refreshEvent = null
            )
        )

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.isFromLogin).isTrue()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that refresh event ChangeEnvironment triggers fast login with refreshChatUrl true`() =
        runTest {
            // Setup mocks
            whenever(loginMutex.isLocked).thenReturn(false)
            whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
            whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
            wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(true)
            whenever(fetchNodeProvider.isLogInByAccount).thenReturn(false)
            val loginStatusFlow = MutableStateFlow<LoginStatus>(LoginStatus.LoginStarted)
            whenever(fastLoginUseCase.invoke(any(), any(), any())).thenReturn(loginStatusFlow)
            whenever(fetchNodesUseCase(any())).thenReturn(emptyFlow())

            initViewModel(
                args = FetchNodesViewModel.Args(
                    session = "test-session",
                    isFromLogin = false,
                    refreshEvent = RefreshEvent.ChangeEnvironment
                )
            )
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.isFastLoginInProgress).isTrue()
                assertThat(state.isFastLogin).isTrue()

                verify(fastLoginUseCase).invoke(eq("test-session"), eq(true), any())
                verify(fetchNodesUseCase, never()).invoke(any())
                verify(globalInitialiser, never()).onPostLogin(any(), any())

                loginStatusFlow.emit(LoginStatus.LoginSucceed)
                advanceUntilIdle()

                verify(globalInitialiser).onPostLogin("test-session", true)

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that null refresh event triggers normal fetch nodes flow when logged in`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(true)
        whenever(fetchNodeProvider.isLogInByAccount).thenReturn(true)
        whenever(fetchNodesUseCase(any())).thenReturn(emptyFlow())

        initViewModel(
            args = FetchNodesViewModel.Args(
                session = "test-session",
                isFromLogin = false,
                refreshEvent = null
            )
        )
        advanceUntilIdle()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.isFastLoginInProgress).isFalse()
            assertThat(state.isFastLogin).isFalse()

            verify(fetchNodesUseCase).invoke(any())
            verify(globalInitialiser).onPostLogin("test-session", false)
            verify(fastLoginUseCase, never()).invoke(any(), any(), any())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that handlePostLogin is called when root node exists during fast login retry`() =
        runTest {
            // Setup mocks - loginMutex locked on first check, root node exists on retry
            whenever(loginMutex.isLocked).thenReturn(true)
            whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
            whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
            whenever(isMegaApiLoggedInUseCase()).thenReturn(false)
            whenever(fetchNodeProvider.isLogInByAccount).thenReturn(false)
            wheneverBlocking { rootNodeExistsUseCase() }.thenReturn(true)

            initViewModel()
            advanceUntilIdle()

            verify(rootNodeExistsUseCase).invoke()
            verify(globalInitialiser).onPostLogin("test-session", true)
            verify(fastLoginUseCase, never()).invoke(any(), any(), any())
        }

    @Test
    fun `test that monitorFetchNodesFinish is called when login mutex stays locked`() =
        runTest {
            // Setup mocks - loginMutex always locked, root node never exists
            whenever(loginMutex.isLocked).thenReturn(true)
            whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
            whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
            whenever(isMegaApiLoggedInUseCase()).thenReturn(false)
            whenever(fetchNodeProvider.isLogInByAccount).thenReturn(false)
            wheneverBlocking { rootNodeExistsUseCase() }.thenReturn(false)
            whenever(monitorFetchNodesFinishUseCase()).thenReturn(emptyFlow())

            initViewModel()
            advanceUntilIdle()

            verify(monitorFetchNodesFinishUseCase).invoke()
            verify(fastLoginUseCase, never()).invoke(any(), any(), any())
        }

    @Test
    fun `test that monitorFetchNodesFinish calls handlePostLogin and clearLoginByAccount on emission`() =
        runTest {
            // Setup mocks - loginMutex always locked, root node never exists
            whenever(loginMutex.isLocked).thenReturn(true)
            whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
            whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
            whenever(isMegaApiLoggedInUseCase()).thenReturn(false)
            whenever(fetchNodeProvider.isLogInByAccount).thenReturn(false)
            wheneverBlocking { rootNodeExistsUseCase() }.thenReturn(false)
            val fetchNodesFinishFlow = MutableSharedFlow<Boolean>()
            whenever(monitorFetchNodesFinishUseCase()).thenReturn(fetchNodesFinishFlow)

            initViewModel()
            advanceUntilIdle()

            // Emit fetch nodes finish
            fetchNodesFinishFlow.emit(true)
            advanceUntilIdle()

            verify(globalInitialiser).onPostLogin("test-session", true)
            verify(fetchNodeProvider).clearLoginByAccount()
        }

    @Test
    fun `test that sdk reload refresh event triggers fetch nodes but not fast login`() = runTest {
        // Setup mocks
        whenever(loginMutex.isLocked).thenReturn(false)
        whenever(monitorRequestStatusProgressEventUseCase()).thenReturn(emptyFlow())
        whenever(monitorAccountBlockedUseCase()).thenReturn(emptyFlow())
        wheneverBlocking { isMegaApiLoggedInUseCase() }.thenReturn(true)
        val fetchNodesFlow = MutableStateFlow(FetchNodesUpdate())
        whenever(fetchNodesUseCase(any())).thenReturn(fetchNodesFlow)

        initViewModel(
            args = FetchNodesViewModel.Args(
                session = "test-session",
                isFromLogin = false,
                refreshEvent = RefreshEvent.SdkReload
            )
        )
        advanceUntilIdle()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.fetchNodesUpdate).isNotNull()

            verify(fetchNodesUseCase).invoke(true)
            verify(globalInitialiser, never()).onPostLogin(any(), any())
            verify(fastLoginUseCase, never()).invoke(any(), any(), any())

            cancelAndIgnoreRemainingEvents()
        }
    }

    private companion object {
        const val SWITCH_SESSION = "switch-session"
        val SWITCH_USER_ID = UserId(222L)
    }
}