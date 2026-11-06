package mega.privacy.android.feature.sync.ui.progress.item

import android.util.Log
import app.cash.turbine.Event
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.feature.sync.domain.entity.SolvedIssue
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorLoggedInRootNodeUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncEngineStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncItemTransferListUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressBlockersUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncRunSnapshotUseCase
import mega.privacy.android.feature.sync.domain.usecase.solvedissue.MonitorSyncSolvedIssuesBySyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.GetFolderPairsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncStalledIssuesBySyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorUserPausedSyncIdsUseCase
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssuesBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressUiState
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemTitle
import mega.privacy.android.feature.sync.ui.progress.active
import mega.privacy.android.feature.sync.ui.progress.blockers
import mega.privacy.android.feature.sync.ui.progress.engine
import mega.privacy.android.feature.sync.ui.progress.entry
import mega.privacy.android.feature.sync.ui.progress.finished
import mega.privacy.android.feature.sync.ui.progress.item.SyncItemProgressViewModel.Companion.CLOSE_GRACE
import mega.privacy.android.feature.sync.ui.progress.item.SyncItemProgressViewModel.Companion.ROOT_RETRY_DELAY
import mega.privacy.android.feature.sync.ui.progress.list
import mega.privacy.android.feature.sync.ui.progress.status
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import timber.log.Timber
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class SyncItemProgressViewModelTest {

    private lateinit var underTest: SyncItemProgressViewModel

    private lateinit var statusFlow: MutableStateFlow<SyncProgressStatus>
    private lateinit var engineFlow: MutableStateFlow<SyncEngineState>
    private lateinit var pendingFlow: MutableSharedFlow<SyncTransferList>
    private lateinit var completedFlow: MutableSharedFlow<SyncTransferList>
    private lateinit var runSnapshotFlow: MutableStateFlow<SyncRunSnapshot>
    private lateinit var userPausedIdsFlow: MutableStateFlow<Set<Long>>

    private lateinit var monitorSyncProgressStatusUseCase: MonitorSyncProgressStatusUseCase
    private lateinit var monitorSyncEngineStatusUseCase: MonitorSyncEngineStatusUseCase
    private lateinit var monitorSyncItemTransferListUseCase: MonitorSyncItemTransferListUseCase
    private lateinit var monitorSyncProgressBlockersUseCase: MonitorSyncProgressBlockersUseCase
    private lateinit var monitorLoggedInRootNodeUseCase: MonitorLoggedInRootNodeUseCase
    private lateinit var monitorSyncStalledIssuesBySyncUseCase: MonitorSyncStalledIssuesBySyncUseCase
    private lateinit var monitorSyncSolvedIssuesBySyncUseCase: MonitorSyncSolvedIssuesBySyncUseCase
    private lateinit var getFolderPairsUseCase: GetFolderPairsUseCase

    private val timberTree = RecordingTree()

    @BeforeEach
    fun setUp() {
        Timber.plant(timberTree)
        statusFlow = MutableStateFlow(status(phase = SyncProgressPhase.UpToDate))
        engineFlow = MutableStateFlow(engine())
        pendingFlow = MutableSharedFlow(replay = 1)
        completedFlow = MutableSharedFlow(replay = 1)
        runSnapshotFlow = MutableStateFlow(runSnapshot(syncWorkState(SYNC_ID, SyncRunState.Running)))
        userPausedIdsFlow = MutableStateFlow(emptySet())
        monitorSyncProgressStatusUseCase = mock {
            on { invoke(any()) } doReturn statusFlow
        }
        monitorSyncEngineStatusUseCase = mock {
            on { invoke(any()) } doReturn engineFlow
        }
        monitorSyncItemTransferListUseCase = mock {
            on { invoke(eq(SYNC_ID), eq(SyncTransferFilter.Pending), any()) } doReturn pendingFlow
            on { invoke(eq(SYNC_ID), eq(SyncTransferFilter.Completed), any()) } doReturn completedFlow
        }
        monitorSyncProgressBlockersUseCase = mock {
            on { invoke() } doReturn MutableStateFlow(blockers())
        }
        monitorLoggedInRootNodeUseCase = mock {
            on { invoke() } doReturn MutableStateFlow<NodeId?>(NodeId(1L))
        }
        monitorSyncStalledIssuesBySyncUseCase = mock {
            on { invoke(any()) } doReturn flowOf(emptyList())
        }
        monitorSyncSolvedIssuesBySyncUseCase = mock {
            on { invoke(any()) } doReturn flowOf(emptyList())
        }
        getFolderPairsUseCase = mock {
            onBlocking { invoke() } doReturn listOf(folderPair())
        }
        underTest = createSyncItemProgressViewModel(
            monitorSyncProgressStatusUseCase = monitorSyncProgressStatusUseCase,
            monitorSyncEngineStatusUseCase = monitorSyncEngineStatusUseCase,
            monitorSyncItemTransferListUseCase = monitorSyncItemTransferListUseCase,
            monitorSyncProgressBlockersUseCase = monitorSyncProgressBlockersUseCase,
            monitorLoggedInRootNodeUseCase = monitorLoggedInRootNodeUseCase,
            monitorSyncRunSnapshotUseCase = mock<MonitorSyncRunSnapshotUseCase> {
                on { invoke() } doReturn runSnapshotFlow
            },
            monitorUserPausedSyncIdsUseCase = mock<MonitorUserPausedSyncIdsUseCase> {
                on { invoke() } doReturn userPausedIdsFlow
            },
            monitorSyncStalledIssuesBySyncUseCase = monitorSyncStalledIssuesBySyncUseCase,
            monitorSyncSolvedIssuesBySyncUseCase = monitorSyncSolvedIssuesBySyncUseCase,
            getFolderPairsUseCase = getFolderPairsUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        Timber.uproot(timberTree)
    }

    @Test
    fun `test that uiState is loading before the status of its sync arrives`() = runTest {
        monitorSyncProgressStatusUseCase.stub {
            on { invoke(any()) } doReturn MutableSharedFlow()
        }
        seedLists()

        underTest.uiState.test {
            runCurrent()

            assertThat(expectMostRecentItem()).isEqualTo(SyncItemProgressUiState())
        }
    }

    @Test
    fun `test that uiState requests the status, the engine and the lists of its own sync`() = runTest {
        underTest.uiState.test {
            runCurrent()
            cancelAndIgnoreRemainingEvents()
        }

        verify(monitorSyncProgressStatusUseCase).invoke(SYNC_ID)
        verify(monitorSyncEngineStatusUseCase).invoke(SYNC_ID)
        verify(monitorSyncStalledIssuesBySyncUseCase).invoke(SYNC_ID)
        verify(monitorSyncSolvedIssuesBySyncUseCase).invoke(SYNC_ID)
        verify(monitorSyncItemTransferListUseCase).invoke(eq(SYNC_ID), eq(SyncTransferFilter.Pending), any())
        verify(monitorSyncItemTransferListUseCase).invoke(eq(SYNC_ID), eq(SyncTransferFilter.Completed), any())
        verifyNoMoreInteractions(
            monitorSyncProgressStatusUseCase,
            monitorSyncEngineStatusUseCase,
            monitorSyncItemTransferListUseCase,
            monitorSyncStalledIssuesBySyncUseCase,
            monitorSyncSolvedIssuesBySyncUseCase,
        )
    }

    @Test
    fun `test that uiState shares one subscription to the status of its sync`() = runTest {
        underTest.uiState.test {
            runCurrent()

            assertThat(statusFlow.subscriptionCount.value).isEqualTo(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that uiState shows the name and type of its sync`() = runTest {
        getFolderPairsUseCase.stub {
            onBlocking { invoke() } doReturn listOf(
                folderPair(OTHER_SYNC_ID, "Documents"),
                folderPair(SYNC_ID, "Photos", SyncType.TYPE_BACKUP),
            )
        }

        underTest.uiState.test {
            runCurrent()

            assertThat(expectMostRecentItem().title)
                .isEqualTo(SyncItemTitle("Photos", SyncType.TYPE_BACKUP))
        }
    }

    @Test
    fun `test that uiState has no title when its sync is not among the folder pairs`() = runTest {
        getFolderPairsUseCase.stub {
            onBlocking { invoke() } doReturn listOf(folderPair(OTHER_SYNC_ID, "Documents"))
        }
        seedLists()

        underTest.uiState.test {
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.title).isNull()
            assertThat(state.activeBody).isEqualTo(SyncProgressBody.UpToDate(isAccountFull = false))
        }
    }

    @Test
    fun `test that uiState has no title when reading the folder pairs fails`() = runTest {
        val failure = megaException()
        getFolderPairsUseCase.stub {
            onBlocking { invoke() } doThrow failure
        }
        seedLists()

        underTest.uiState.test {
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.title).isNull()
            assertThat(state.activeBody).isEqualTo(SyncProgressBody.UpToDate(isAccountFull = false))
            assertThat(errorLogs()).containsExactly(failure)
        }
    }

    @Test
    fun `test that uiState shows the pending rows of its sync in the active body`() = runTest {
        statusFlow.value = status(phase = SyncProgressPhase.Transferring, pending = 2)
        engineFlow.value = engine(status = SyncEngineStatus.Busy(SyncEngineWork.Transferring))
        seedLists(pending = list(listOf(active(entry(tag = 5)), active(entry(tag = 2)))))

        underTest.uiState.test {
            runCurrent()

            val body = expectMostRecentItem().activeBody
            assertThat(body).isInstanceOf(SyncProgressBody.Transfers::class.java)
            assertThat(body.rowTags()).containsExactly(5, 2).inOrder()
        }
    }

    @Test
    fun `test that uiState shows the paused body without rows while its sync is paused`() = runTest {
        statusFlow.value = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User), interrupted = 40)
        engineFlow.value = engine(
            status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User)),
        )
        seedLists(pending = list(listOf(active(entry(tag = 3)))))

        underTest.uiState.test {
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.activeBody).isEqualTo(
                SyncProgressBody.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User), filesLeft = 40)
            )
            assertThat(state.inProgressCount).isEqualTo(0)
            assertThat(state.queuedCount).isEqualTo(0)
        }
    }

    @Test
    fun `test that uiState shows preparing when files are pending and no row exists`() = runTest {
        statusFlow.value = status(phase = SyncProgressPhase.Transferring, pending = 5)
        seedLists()

        underTest.uiState.test {
            runCurrent()

            assertThat(expectMostRecentItem().activeBody).isEqualTo(SyncProgressBody.Preparing(filesLeft = 5))
        }
    }

    @Test
    fun `test that uiState counts the files without a row as more waiting from the pending items of its sync`() =
        runTest {
            statusFlow.value = status(pending = 10)
            seedLists(pending = list((1..3).map { active(entry(tag = it)) }))

            underTest.uiState.test {
                runCurrent()

                val items = (expectMostRecentItem().activeBody as SyncProgressBody.Transfers).items
                assertThat(items.last()).isEqualTo(SyncActiveListItem.MoreWaiting(7))
            }
        }

    @Test
    fun `test that uiState shows the completed rows of its sync grouped by day`() = runTest {
        val threeDaysAgo = NOW_MILLIS - 3.days.inWholeMilliseconds
        seedLists(
            completed = list(
                listOf(
                    finished(entry(tag = 1), finishedAtMillis = NOW_MILLIS),
                    finished(entry(tag = 2), finishedAtMillis = threeDaysAgo),
                )
            ),
        )

        underTest.uiState.test {
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.completedBody).isInstanceOf(SyncItemCompletedBody.Days::class.java)
            val groups = state.completedGroups()
            assertThat(groups).hasSize(2)
            assertThat(groups[0]).isEqualTo(SyncCompletedDay.Today to listOf(1))
            assertThat(groups[1].first).isInstanceOf(SyncCompletedDay.Date::class.java)
            assertThat(groups[1].second).containsExactly(2)
        }
    }

    @Test
    fun `test that uiState keeps the completed body loading until the completed list is seeded`() = runTest {
        seedLists(completed = list(listOf(finished(entry(tag = 1))), isSeeded = false))

        underTest.uiState.test {
            runCurrent()

            assertThat(expectMostRecentItem().completedBody).isEqualTo(SyncItemCompletedBody.Loading)
        }
    }

    @Test
    fun `test that uiState lists the issues of its sync in the issues body`() = runTest {
        monitorSyncStalledIssuesBySyncUseCase.stub {
            on { invoke(any()) } doReturn flowOf(listOf(stalledIssue("a", SYNC_ID), stalledIssue("b", SYNC_ID)))
        }
        seedLists()

        underTest.uiState.test {
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.issuesBody).isNotEqualTo(SyncItemIssuesBody.Loading)
            assertThat(state.issuesBody).isNotEqualTo(SyncItemIssuesBody.Empty)
            assertThat(state.issueIds()).containsExactly("a", "b").inOrder()
            assertThat(state.issuesCount).isEqualTo(2)
        }
    }

    @Test
    fun `test that uiState offers resume for a suspended sync that the user paused`() = runTest {
        runSnapshotFlow.value = runSnapshot(
            syncWorkState(OTHER_SYNC_ID, SyncRunState.Running),
            syncWorkState(SYNC_ID, SyncRunState.Suspended),
        )
        userPausedIdsFlow.value = setOf(SYNC_ID)
        statusFlow.value = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User))

        underTest.uiState.test {
            runCurrent()

            assertThat(expectMostRecentItem().pauseAction).isEqualTo(SyncPauseAction.Resume)
        }
    }

    @Test
    fun `test that uiState disables the pause action when its sync is stopped by an error`() = runTest {
        runSnapshotFlow.value = runSnapshot(
            syncWorkState(SYNC_ID, SyncRunState.Suspended, error = SyncError.REMOTE_NODE_MOVED_TO_RUBBISH),
        )
        statusFlow.value = status(phase = SyncProgressPhase.Error(SyncError.REMOTE_NODE_MOVED_TO_RUBBISH))

        underTest.uiState.test {
            runCurrent()
            val state = expectMostRecentItem()

            assertThat(state.isPauseEnabled).isFalse()
            assertThat(state.pauseAction).isEqualTo(SyncPauseAction.Resume)
        }
    }

    @Test
    fun `test that uiState enables the pause action again when the error of its sync clears`() = runTest {
        runSnapshotFlow.value = runSnapshot(
            syncWorkState(SYNC_ID, SyncRunState.Suspended, error = SyncError.LOCAL_PATH_UNAVAILABLE),
        )

        underTest.uiState.test {
            runCurrent()
            assertThat(expectMostRecentItem().isPauseEnabled).isFalse()

            runSnapshotFlow.value = runSnapshot(syncWorkState(SYNC_ID, SyncRunState.Running))
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.isPauseEnabled).isTrue()
            assertThat(state.pauseAction).isEqualTo(SyncPauseAction.Pause)
        }
    }

    @Test
    fun `test that uiState offers pause for a suspended sync that a device condition paused`() = runTest {
        runSnapshotFlow.value = runSnapshot(syncWorkState(SYNC_ID, SyncRunState.Suspended))
        userPausedIdsFlow.value = emptySet()
        statusFlow.value = status(
            phase = SyncProgressPhase.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi)),
        )

        underTest.uiState.test {
            runCurrent()

            assertThat(expectMostRecentItem().pauseAction).isEqualTo(SyncPauseAction.Pause)
        }
    }

    @Test
    fun `test that uiState ignores the user pause of another sync`() = runTest {
        runSnapshotFlow.value = runSnapshot(
            syncWorkState(OTHER_SYNC_ID, SyncRunState.Suspended),
            syncWorkState(SYNC_ID, SyncRunState.Suspended),
        )
        userPausedIdsFlow.value = setOf(OTHER_SYNC_ID)
        statusFlow.value = status(
            phase = SyncProgressPhase.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi)),
        )

        underTest.uiState.test {
            runCurrent()

            val state = expectMostRecentItem()
            assertThat(state.pauseAction).isEqualTo(SyncPauseAction.Pause)
            assertThat(state.banner).isEqualTo(SyncProgressBanner.Paused(SyncPauseReason.NoWifi))
        }
    }

    @Test
    fun `test that uiState shows the user pause when the user paused its sync under a device condition`() =
        runTest {
            val noWifi = SyncPauseCause.Condition(SyncPauseReason.NoWifi)
            runSnapshotFlow.value = runSnapshot(syncWorkState(SYNC_ID, SyncRunState.Suspended))
            userPausedIdsFlow.value = setOf(SYNC_ID)
            statusFlow.value = status(phase = SyncProgressPhase.Paused(noWifi), interrupted = 3)
            engineFlow.value = engine(status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(noWifi)))
            seedLists()

            underTest.uiState.test {
                runCurrent()

                val state = expectMostRecentItem()
                assertThat(state.activeBody).isEqualTo(
                    SyncProgressBody.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User), filesLeft = 3)
                )
                assertThat(state.banner).isEqualTo(SyncProgressBanner.PausedByUser)
            }
        }

    @Test
    fun `test that uiState does not raise the closed event before the grace passes when its sync is not listed`() =
        runTest {
            statusFlow.value = status(phase = SyncProgressPhase.NoSyncs)

            underTest.uiState.test {
                runCurrent()
                advanceTimeBy(CLOSE_GRACE - 1.milliseconds)
                runCurrent()

                assertThat(expectMostRecentItem().closedEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that uiState raises the closed event when its sync stays unlisted for the grace`() = runTest {
        underTest.uiState.test {
            runCurrent()
            statusFlow.value = status(phase = SyncProgressPhase.NoSyncs)
            runCurrent()
            advanceTimeBy(CLOSE_GRACE)
            runCurrent()

            assertThat(expectMostRecentItem().closedEvent).isEqualTo(triggered)
        }
    }

    @Test
    fun `test that uiState does not raise the closed event when its sync is listed again within the grace`() =
        runTest {
            statusFlow.value = status(phase = SyncProgressPhase.NoSyncs)

            underTest.uiState.test {
                runCurrent()
                advanceTimeBy(CLOSE_GRACE - 1.milliseconds)
                statusFlow.value = status(phase = SyncProgressPhase.UpToDate)
                runCurrent()
                advanceTimeBy(CLOSE_GRACE * 2)
                runCurrent()

                assertThat(cancelAndConsumeRemainingStates().map { it.closedEvent }.distinct())
                    .containsExactly(consumed)
                assertThat(underTest.uiState.value.closedEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that uiState stays loading until the root node is ready`() = runTest {
        val rootFlow = MutableStateFlow<NodeId?>(null)
        monitorLoggedInRootNodeUseCase.stub { on { invoke() } doReturn rootFlow }
        seedLists()

        underTest.uiState.test {
            runCurrent()
            val initial = SyncItemProgressUiState()
            val first = expectMostRecentItem()
            assertThat(first.activeBody).isEqualTo(initial.activeBody)
            assertThat(first.completedBody).isEqualTo(initial.completedBody)

            rootFlow.value = NodeId(1L)
            runCurrent()

            assertThat(expectMostRecentItem().activeBody).isEqualTo(SyncProgressBody.UpToDate(false))
        }
    }

    @Test
    fun `test that uiState retries the root node check after a failure`() = runTest {
        var attempts = 0
        monitorLoggedInRootNodeUseCase.stub {
            on { invoke() } doReturn flow {
                if (attempts++ == 0) throw RuntimeException("no root")
                emit(NodeId(1L))
            }
        }
        seedLists()

        underTest.uiState.test {
            runCurrent()
            advanceTimeBy(ROOT_RETRY_DELAY + 137.milliseconds)
            runCurrent()

            assertThat(expectMostRecentItem().activeBody).isEqualTo(SyncProgressBody.UpToDate(false))
        }
    }

    @Test
    fun `test that uiState keeps its last value when an upstream flow fails`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val failure = RuntimeException("upstream failure")
        monitorSyncProgressBlockersUseCase.stub {
            on { invoke() } doReturn flow {
                emit(blockers())
                gate.await()
                throw failure
            }
        }
        seedLists()

        underTest.uiState.test {
            advanceUntilIdle()
            val before = expectMostRecentItem()
            assertThat(before.activeBody).isEqualTo(SyncProgressBody.UpToDate(false))

            gate.complete(Unit)
            advanceUntilIdle()

            assertThat(underTest.uiState.value).isEqualTo(before)
            expectNoEvents()
            assertThat(errorLogs()).hasSize(1)
            assertThat(errorLogs().single().holds(failure)).isTrue()
        }
    }

    @Test
    fun `test that handleAction open settings raises the open settings event when an upstream flow has failed`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            monitorSyncProgressBlockersUseCase.stub {
                on { invoke() } doReturn flow {
                    emit(blockers())
                    gate.await()
                    throw RuntimeException("upstream failure")
                }
            }
            seedLists()

            underTest.uiState.test {
                advanceUntilIdle()
                gate.complete(Unit)
                advanceUntilIdle()

                underTest.handleAction(SyncItemProgressAction.OpenSettings)
                runCurrent()

                assertThat(expectMostRecentItem().openSettingsEvent).isEqualTo(triggered(SYNC_ID))
            }
        }

    @Test
    fun `test that uiState stays loading when the status of its sync fails`() = runTest {
        val failure = RuntimeException("status failure")
        monitorSyncProgressStatusUseCase.stub {
            on { invoke(any()) } doReturn flow<SyncProgressStatus> { throw failure }
        }
        seedLists()

        underTest.uiState.test {
            runCurrent()

            assertThat(expectMostRecentItem()).isEqualTo(SyncItemProgressUiState())
            assertThat(errorLogs()).hasSize(1)
            assertThat(errorLogs().single().holds(failure)).isTrue()
        }
    }

    @Test
    fun `test that uiState keeps the issues body loading until the issues of its sync arrive`() = runTest {
        val issuesFlow = MutableSharedFlow<List<StalledIssue>>()
        monitorSyncStalledIssuesBySyncUseCase.stub { on { invoke(any()) } doReturn issuesFlow }
        seedLists()

        underTest.uiState.test {
            runCurrent()
            val state = expectMostRecentItem()
            assertThat(state.activeBody).isEqualTo(SyncProgressBody.UpToDate(false))
            assertThat(state.issuesBody).isEqualTo(SyncItemIssuesBody.Loading)
            assertThat(state.issuesCount).isEqualTo(0)

            issuesFlow.emit(emptyList())
            runCurrent()

            assertThat(expectMostRecentItem().issuesBody).isEqualTo(SyncItemIssuesBody.Empty)
        }
    }

    @Test
    fun `test that uiState lists the solved issues of its sync in the resolved section of the issues body`() =
        runTest {
            monitorSyncSolvedIssuesBySyncUseCase.stub {
                on { invoke(any()) } doReturn flowOf(listOf(solvedIssue(1, SYNC_ID), solvedIssue(2, SYNC_ID)))
            }
            monitorSyncStalledIssuesBySyncUseCase.stub {
                on { invoke(any()) } doReturn flowOf(listOf(stalledIssue("a", SYNC_ID)))
            }
            seedLists()

            underTest.uiState.test {
                runCurrent()

                val state = expectMostRecentItem()
                assertThat(state.solvedIds()).containsExactly(1, 2).inOrder()
                assertThat(state.issueIds()).containsExactly("a")
                assertThat(state.issuesCount).isEqualTo(1)
            }
        }

    @Test
    fun `test that uiState keeps the issues body loading until the solved issues of its sync arrive`() =
        runTest {
            val solvedFlow = MutableSharedFlow<List<SolvedIssue>>()
            monitorSyncSolvedIssuesBySyncUseCase.stub { on { invoke(any()) } doReturn solvedFlow }
            seedLists()

            underTest.uiState.test {
                runCurrent()
                val state = expectMostRecentItem()
                assertThat(state.activeBody).isEqualTo(SyncProgressBody.UpToDate(false))
                assertThat(state.issuesBody).isEqualTo(SyncItemIssuesBody.Loading)

                solvedFlow.emit(emptyList())
                runCurrent()

                assertThat(expectMostRecentItem().issuesBody).isEqualTo(SyncItemIssuesBody.Empty)
            }
        }

    private suspend fun seedLists(pending: SyncTransferList = list(), completed: SyncTransferList = list()) {
        pendingFlow.emit(pending)
        completedFlow.emit(completed)
    }

    private fun errorLogs(): List<Throwable?> =
        timberTree.logs.filter { it.priority == Log.ERROR }.map { it.throwable }

    // flowOn recovers the stack trace into a copy of the failure, which keeps the original as its cause.
    private fun Throwable?.holds(failure: Throwable): Boolean =
        generateSequence(this) { it.cause }.any { it === failure }

    private suspend fun ReceiveTurbine<SyncItemProgressUiState>.cancelAndConsumeRemainingStates(): List<SyncItemProgressUiState> =
        cancelAndConsumeRemainingEvents()
            .filterIsInstance<Event.Item<SyncItemProgressUiState>>()
            .map { it.value }

    private fun SyncProgressBody.rowTags(): List<Int> = (this as SyncProgressBody.Transfers).items
        .filterIsInstance<SyncActiveListItem.Row>()
        .map { it.model.tag }

    private fun SyncItemProgressUiState.completedGroups(): List<Pair<SyncCompletedDay, List<Int>>> =
        (completedBody as SyncItemCompletedBody.Days).days.map { day -> day.day to day.items.map { it.tag } }

    private fun SyncItemProgressUiState.issueIds(): List<String> =
        (issuesBody as SyncItemIssuesBody.Issues).needsAttention.map { it.id }

    private fun SyncItemProgressUiState.solvedIds(): List<Int?> =
        (issuesBody as SyncItemIssuesBody.Issues).resolved.map { it.id }

    private fun megaException() = MegaException(errorCode = -9, errorString = "Not found")
}
