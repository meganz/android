package mega.privacy.android.feature.sync.ui.progress

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferError
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorLoggedInRootNodeUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorRetryingSyncTransferOverQuotaUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncEngineStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressBlockersUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncTransferListUseCase
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressStatusLine
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressUiState
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import kotlin.time.Duration.Companion.milliseconds

@ExtendWith(CoroutineMainDispatcherExtension::class)
class SyncProgressViewModelBodyTest {

    private lateinit var underTest: SyncProgressViewModel

    private val statusFlow = MutableStateFlow(status(phase = SyncProgressPhase.UpToDate))
    private val blockersFlow = MutableStateFlow(blockers())
    private val pendingFlow = MutableSharedFlow<SyncTransferList>(replay = 1)
    private val completedFlow = MutableSharedFlow<SyncTransferList>(replay = 1)
    private val rootNodeFlow = MutableStateFlow<NodeId?>(NodeId(1L))
    private val engineFlow = MutableStateFlow(engine())
    private val retryingOverQuotaFlow = MutableStateFlow(false)

    private val monitorSyncProgressStatusUseCase = mock<MonitorSyncProgressStatusUseCase> {
        on { invoke() } doReturn statusFlow
    }
    private val monitorSyncProgressBlockersUseCase = mock<MonitorSyncProgressBlockersUseCase> {
        on { invoke() } doReturn blockersFlow
    }
    private val monitorSyncTransferListUseCase = mock<MonitorSyncTransferListUseCase> {
        on { invoke(any(), any()) } doReturn emptyFlow()
        on { invoke(eq(SyncTransferFilter.Pending), any()) } doReturn pendingFlow
        on { invoke(eq(SyncTransferFilter.Completed), any()) } doReturn completedFlow
    }
    private val monitorLoggedInRootNodeUseCase = mock<MonitorLoggedInRootNodeUseCase> {
        on { invoke() } doReturn rootNodeFlow
    }
    private val monitorSyncEngineStatusUseCase = mock<MonitorSyncEngineStatusUseCase> {
        on { invoke() } doReturn engineFlow
    }
    private val monitorRetryingSyncTransferOverQuotaUseCase =
        mock<MonitorRetryingSyncTransferOverQuotaUseCase> {
            on { invoke() } doReturn retryingOverQuotaFlow
        }

    @BeforeEach
    fun setUp() {
        underTest = createSyncProgressViewModel(
            monitorSyncProgressStatusUseCase = monitorSyncProgressStatusUseCase,
            monitorSyncTransferListUseCase = monitorSyncTransferListUseCase,
            monitorSyncProgressBlockersUseCase = monitorSyncProgressBlockersUseCase,
            monitorLoggedInRootNodeUseCase = monitorLoggedInRootNodeUseCase,
            monitorSyncEngineStatusUseCase = monitorSyncEngineStatusUseCase,
            monitorRetryingSyncTransferOverQuotaUseCase = monitorRetryingSyncTransferOverQuotaUseCase,
        )
    }

    @Test
    fun `test that uiState is Loading until the root node is ready`() = runTest {
        rootNodeFlow.value = null
        emitLists(pending = list())

        underTest.uiState.test {
            advanceUntilIdle()
            val loading = expectMostRecentItem()
            assertThat(loading.activeBody).isEqualTo(SyncProgressBody.Loading)
            assertThat(loading.completedBody).isEqualTo(SyncProgressCompletedBody.Loading)

            rootNodeFlow.value = NodeId(1L)
            advanceUntilIdle()

            val ready = expectMostRecentItem()
            assertThat(ready.activeBody).isEqualTo(SyncProgressBody.UpToDate(isAccountFull = false))
            assertThat(ready.completedBody).isEqualTo(SyncProgressCompletedBody.Empty)
        }
    }

    @Test
    fun `test that uiState stays Loading while the logged-in root node is null`() = runTest {
        rootNodeFlow.value = null
        emitLists(pending = list())

        underTest.uiState.test {
            advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.activeBody).isEqualTo(SyncProgressBody.Loading)
            assertThat(state.completedBody).isEqualTo(SyncProgressCompletedBody.Loading)
        }
    }

    @Test
    fun `test that uiState stays Loading while the root node check fails`() = runTest {
        monitorLoggedInRootNodeUseCase.stub {
            on { invoke() } doReturn flow { throw RuntimeException("no root") }
        }
        emitLists(pending = list())

        underTest.uiState.test {
            runCurrent()
            assertThat(expectMostRecentItem().activeBody).isEqualTo(SyncProgressBody.Loading)

            statusFlow.value = status(phase = SyncProgressPhase.Transferring, pending = 7)
            advanceTimeBy(SyncProgressViewModel.ROOT_RETRY_DELAY * 2 + 313.milliseconds)
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.filesLeft).isEqualTo(7)
            assertThat(state.activeBody).isEqualTo(SyncProgressBody.Loading)
        }
    }

    @Test
    fun `test that uiState leaves Loading after the retry finds the root node`() = runTest {
        var attempts = 0
        monitorLoggedInRootNodeUseCase.stub {
            on { invoke() } doReturn flow {
                if (attempts++ == 0) throw RuntimeException("no root")
                emit(NodeId(1L))
            }
        }
        emitLists(pending = list())

        underTest.uiState.test {
            runCurrent()
            assertThat(expectMostRecentItem().activeBody).isEqualTo(SyncProgressBody.Loading)

            advanceTimeBy(SyncProgressViewModel.ROOT_RETRY_DELAY + 137.milliseconds)
            runCurrent()

            assertThat(expectMostRecentItem().activeBody)
                .isEqualTo(SyncProgressBody.UpToDate(isAccountFull = false))
        }
    }

    @Test
    fun `test that uiState shows the status before the root monitor emits`() = runTest {
        monitorLoggedInRootNodeUseCase.stub {
            on { invoke() } doReturn MutableSharedFlow<NodeId?>()
        }
        emitLists(pending = list())

        underTest.uiState.test {
            runCurrent()
            statusFlow.value = status(phase = SyncProgressPhase.Transferring, pending = 7)
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.filesLeft).isEqualTo(7)
            assertThat(state.activeBody).isEqualTo(SyncProgressBody.Loading)
        }
    }

    @Test
    fun `test that uiState returns to Loading on logout`() = runTest {
        emitLists(pending = list())

        underTest.uiState.test {
            advanceUntilIdle()
            assertThat(expectMostRecentItem().activeBody)
                .isEqualTo(SyncProgressBody.UpToDate(isAccountFull = false))

            rootNodeFlow.value = null
            advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.activeBody).isEqualTo(SyncProgressBody.Loading)
            assertThat(state.completedBody).isEqualTo(SyncProgressCompletedBody.Loading)
        }
    }

    @Test
    fun `test that uiState exposes the engine status`() = runTest {
        engineFlow.value = engine(
            status = SyncEngineStatus.Busy(SyncEngineWork.Scanning),
            busyWork = SyncEngineWork.Scanning,
        )
        emitLists(pending = list())

        assertThat(latestState().engineStatus)
            .isEqualTo(SyncEngineStatus.Busy(SyncEngineWork.Scanning))
    }

    @Test
    fun `test that uiState shows the rows before the engine status arrives`() = runTest {
        monitorSyncEngineStatusUseCase.stub {
            on { invoke() } doReturn MutableSharedFlow<SyncEngineState>()
        }
        emitLists(pending = list(listOf(active(entry(tag = 1)))))

        assertThat(latestState().activeBody).isInstanceOf(SyncProgressBody.Transfers::class.java)
    }

    @Test
    fun `test that uiState shows NoSyncs over stale rows`() = runTest {
        statusFlow.value = status(phase = SyncProgressPhase.NoSyncs)
        emitLists(pending = list(listOf(active(entry(tag = 1)))))

        assertThat(latestState().activeBody).isEqualTo(SyncProgressBody.NoSyncs)
    }

    @Test
    fun `test that uiState shows Busy waiting when the engine waits and no row exists`() = runTest {
        engineFlow.value = engine(
            status = SyncEngineStatus.Busy(SyncEngineWork.Waiting),
            busyWork = SyncEngineWork.Waiting,
        )
        emitLists(pending = list())

        assertThat(latestState().activeBody).isEqualTo(SyncProgressBody.Busy(SyncEngineWork.Waiting))
    }

    @Test
    fun `test that uiState shows Paused by the user once Pause all has cancelled the rows`() =
        runTest {
            val pausedByUser = SyncEnginePauseCause.Syncs(SyncPauseCause.User)
            statusFlow.value = status(phase = SyncProgressPhase.Transferring, pending = 2)
            engineFlow.value = engine(
                status = SyncEngineStatus.Busy(SyncEngineWork.Transferring),
                busyWork = SyncEngineWork.Transferring,
            )
            emitLists(pending = list(listOf(active(entry(tag = 1)), active(entry(tag = 2)))))

            underTest.uiState.test {
                advanceUntilIdle()
                assertThat(expectMostRecentItem().activeBody)
                    .isInstanceOf(SyncProgressBody.Transfers::class.java)

                statusFlow.value = status(
                    phase = SyncProgressPhase.Paused(SyncPauseCause.User),
                    interrupted = 40,
                )
                engineFlow.value = engine(status = SyncEngineStatus.Paused(pausedByUser))
                pendingFlow.emit(list())
                advanceUntilIdle()

                val state = expectMostRecentItem()
                assertThat(state.activeBody).isEqualTo(SyncProgressBody.Paused(pausedByUser, 40))
                assertThat(state.filesLeft).isEqualTo(40)
            }
        }

    @Test
    fun `test that uiState is not loading after the seed when no stats event ever arrives`() =
        runTest {
            emitLists(pending = list())

            assertThat(latestState().activeBody)
                .isEqualTo(SyncProgressBody.UpToDate(isAccountFull = false))
        }

    @Test
    fun `test that uiState exposes the primary banner and the issues banner`() = runTest {
        blockersFlow.value = blockers(isOffline = true)
        engineFlow.value = engine(status = SyncEngineStatus.Offline, issueCount = 2)
        emitLists(pending = list())

        val state = latestState()

        assertThat(state.banner).isEqualTo(SyncProgressBanner.Offline)
        assertThat(state.showIssuesBanner).isTrue()
    }

    @Test
    fun `test that uiState shows Preparing as the status line in the download tail`() = runTest {
        statusFlow.value = status(phase = SyncProgressPhase.Transferring, pending = 1_000)
        engineFlow.value = engine(status = SyncEngineStatus.UpToDate(false))
        emitLists(
            pending = list(listOf(active(entry(tag = 1, direction = SyncTransferDirection.Download))))
        )

        val state = latestState()

        assertThat(state.statusLine).isEqualTo(SyncProgressStatusLine.Preparing(1_000))
        assertThat(state.engineStatus).isEqualTo(SyncEngineStatus.UpToDate(false))
    }

    @Test
    fun `test that uiState takes the row quota banner from the shown pending list`() = runTest {
        val retrying = entry(
            tag = 1,
            direction = SyncTransferDirection.Download,
            state = TransferState.STATE_RETRYING,
            lastError = SyncTransferError(code = -17, value = 1),
        )
        emitLists(pending = list(listOf(active(retrying))))

        assertThat(latestState().banner).isEqualTo(SyncProgressBanner.TransferOverQuota)
    }

    @Test
    fun `test that uiState shows the transfer over quota banner when a retrying row outside the window is over quota`() =
        runTest {
            retryingOverQuotaFlow.value = true
            emitLists(pending = list())

            assertThat(latestState().banner).isEqualTo(SyncProgressBanner.TransferOverQuota)
        }

    private suspend fun emitLists(pending: SyncTransferList) {
        pendingFlow.emit(pending)
        completedFlow.emit(list())
    }

    private suspend fun TestScope.latestState(): SyncProgressUiState {
        var state: SyncProgressUiState? = null
        underTest.uiState.test {
            advanceUntilIdle()
            state = expectMostRecentItem()
            cancelAndIgnoreRemainingEvents()
        }
        return checkNotNull(state)
    }
}
