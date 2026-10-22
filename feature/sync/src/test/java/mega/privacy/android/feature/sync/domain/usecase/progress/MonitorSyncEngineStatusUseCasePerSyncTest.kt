package mega.privacy.android.feature.sync.domain.usecase.progress

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toPersistentHashMap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineSignals
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncStatsSample
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRow
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferTally
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.spy
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MonitorSyncEngineStatusUseCasePerSyncTest {

    private val monitorSyncRunSnapshotUseCase = mock<MonitorSyncRunSnapshotUseCase>()
    private val monitorSyncProgressStatusUseCase = mock<MonitorSyncProgressStatusUseCase>()
    private val monitorSyncProgressBlockersUseCase = mock<MonitorSyncProgressBlockersUseCase>()
    private val monitorSyncEngineSignalsUseCase = mock<MonitorSyncEngineSignalsUseCase>()
    private val monitorSyncTransferStoreUseCase = mock<MonitorSyncTransferStoreUseCase>()

    private val throttleMillis = MonitorSyncEngineStatusUseCase.THROTTLE.inWholeMilliseconds

    @BeforeEach
    fun resetMocks() {
        reset(
            monitorSyncRunSnapshotUseCase,
            monitorSyncProgressStatusUseCase,
            monitorSyncProgressBlockersUseCase,
            monitorSyncEngineSignalsUseCase,
            monitorSyncTransferStoreUseCase,
        )
    }

    @Test
    fun `test that invoke does not report scanning of another sync when a sync id is given`() =
        runTest {
            stubInputs(runSnapshot = runSnapshot(running(1), running(2, scanning = true)))

            createUnderTest()(1L).test {
                runCurrent()
                val state = awaitItem()
                assertThat(state.status).isEqualTo(SyncEngineStatus.UpToDate(isAccountFull = false))
                assertThat(state.busyWork).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke reports scanning when the given sync scans`() = runTest {
        stubInputs(runSnapshot = runSnapshot(running(1, scanning = true), running(2)))

        createUnderTest()(1L).test {
            runCurrent()
            assertThat(awaitItem().status)
                .isEqualTo(SyncEngineStatus.Busy(SyncEngineWork.Scanning))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke does not subscribe to the engine signals when a sync id is given`() =
        runTest {
            stubInputs(
                runSnapshot = runSnapshot(running(1)),
                signals = SyncEngineSignals(isWaiting = true, isSyncStalled = true),
            )

            createUnderTest()(1L).test {
                runCurrent()
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }
            verify(monitorSyncEngineSignalsUseCase, never()).invoke()
        }

    @Test
    fun `test that invoke reports no waiting and no issues when a sync id is given`() = runTest {
        stubInputs(
            runSnapshot = runSnapshot(running(1)),
            blockers = blockers(stalledIssueCount = 4),
            signals = SyncEngineSignals(isWaiting = true, isSyncStalled = true),
        )

        createUnderTest()(1L).test {
            runCurrent()
            val state = awaitItem()
            assertThat(state.status).isEqualTo(SyncEngineStatus.UpToDate(isAccountFull = false))
            assertThat(state.busyWork).isNull()
            assertThat(state.issueCount).isEqualTo(0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke ignores the pending transfers of another sync when a sync id is given`() =
        runTest {
            stubInputs(
                runSnapshot = runSnapshot(running(1), running(2, pendingUploads = 2)),
                store = store(activeRow(10, 2), activeRow(11, 2), activeRow(12, null)),
            )

            createUnderTest()(1L).test {
                runCurrent()
                assertThat(awaitItem().status)
                    .isEqualTo(SyncEngineStatus.UpToDate(isAccountFull = false))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke reports Transferring when the given sync has pending transfers`() =
        runTest {
            stubInputs(store = store(activeRow(10, 1), activeRow(11, 1), activeRow(12, 2)))

            createUnderTest()(1L).test {
                runCurrent()
                assertThat(awaitItem().status)
                    .isEqualTo(SyncEngineStatus.Busy(SyncEngineWork.Transferring))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke reports NoSyncs without busy work when the given sync is not listed`() =
        runTest {
            stubInputs(
                runSnapshot = runSnapshot(running(2, scanning = true)),
                status = status(SyncProgressPhase.NoSyncs),
            )

            createUnderTest()(1L).test {
                runCurrent()
                val state = awaitItem()
                assertThat(state.status).isEqualTo(SyncEngineStatus.NoSyncs)
                assertThat(state.busyWork).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke combines the status of the given sync with the engine chain`() =
        runTest {
            stubInputs(
                runSnapshot = runSnapshot(suspended(1), running(2)),
                status = status(SyncProgressPhase.Paused(SyncPauseCause.User)),
            )

            createUnderTest()(1L).test {
                runCurrent()
                assertThat(awaitItem().status).isEqualTo(
                    SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User))
                )
                cancelAndIgnoreRemainingEvents()
            }
            verify(monitorSyncProgressStatusUseCase).invoke(1L)
        }

    @Test
    fun `test that invoke reports Offline from the app-wide blockers when a sync id is given`() =
        runTest {
            stubInputs(blockers = blockers(isOffline = true))

            createUnderTest()(1L).test {
                runCurrent()
                assertThat(awaitItem().status).isEqualTo(SyncEngineStatus.Offline)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke reports the work of every sync when the sync id is null`() = runTest {
        stubInputs(
            syncId = null,
            runSnapshot = runSnapshot(running(1), running(2, scanning = true)),
        )

        createUnderTest()().test {
            runCurrent()
            assertThat(awaitItem().status)
                .isEqualTo(SyncEngineStatus.Busy(SyncEngineWork.Scanning))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke does not recalculate for the given sync when only another sync changes`() =
        runTest {
            val getSyncEngineStateUseCase = spy(GetSyncEngineStateUseCase())
            val inputs = stubInputs(runSnapshot = runSnapshot(running(1), running(2)))

            createUnderTest(getSyncEngineStateUseCase)(1L).test {
                runCurrent()
                awaitItem()
                clearInvocations(getSyncEngineStateUseCase)

                inputs.runSnapshot.value = runSnapshot(running(1), running(2, pendingUploads = 5))
                advanceTimeBy(throttleMillis)
                runCurrent()

                verify(getSyncEngineStateUseCase, never()).invoke(any())
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    private fun TestScope.createUnderTest(
        getSyncEngineStateUseCase: GetSyncEngineStateUseCase = GetSyncEngineStateUseCase(),
    ) = MonitorSyncEngineStatusUseCase(
        monitorSyncRunSnapshotUseCase = monitorSyncRunSnapshotUseCase,
        monitorSyncProgressStatusUseCase = monitorSyncProgressStatusUseCase,
        monitorSyncProgressBlockersUseCase = monitorSyncProgressBlockersUseCase,
        monitorSyncEngineSignalsUseCase = monitorSyncEngineSignalsUseCase,
        monitorSyncTransferStoreUseCase = monitorSyncTransferStoreUseCase,
        getSyncEngineStateUseCase = getSyncEngineStateUseCase,
        currentTimeProvider = { testScheduler.currentTime },
        defaultDispatcher = StandardTestDispatcher(testScheduler),
    )

    private fun stubInputs(
        syncId: Long? = 1L,
        runSnapshot: SyncRunSnapshot = runSnapshot(running(1)),
        status: SyncProgressStatus = status(),
        blockers: SyncProgressBlockers = blockers(),
        signals: SyncEngineSignals = SyncEngineSignals.NotWaiting,
        store: SyncTransferStoreState = store(),
    ): Inputs {
        val inputs = Inputs(
            runSnapshot = MutableStateFlow(runSnapshot),
            status = MutableStateFlow(status),
            blockers = MutableStateFlow(blockers),
            signals = MutableSharedFlow<SyncEngineSignals>(replay = 1).apply { tryEmit(signals) },
            store = MutableStateFlow(store),
        )
        whenever(monitorSyncRunSnapshotUseCase()).thenReturn(inputs.runSnapshot)
        whenever(monitorSyncProgressStatusUseCase(syncId)).thenReturn(inputs.status)
        whenever(monitorSyncProgressBlockersUseCase()).thenReturn(inputs.blockers)
        whenever(monitorSyncEngineSignalsUseCase()).thenReturn(inputs.signals)
        whenever(monitorSyncTransferStoreUseCase()).thenReturn(inputs.store)
        return inputs
    }

    private class Inputs(
        val runSnapshot: MutableStateFlow<SyncRunSnapshot>,
        val status: MutableStateFlow<SyncProgressStatus>,
        val blockers: MutableStateFlow<SyncProgressBlockers>,
        val signals: MutableSharedFlow<SyncEngineSignals>,
        val store: MutableStateFlow<SyncTransferStoreState>,
    )

    private fun runSnapshot(vararg syncs: SyncWorkState) = SyncRunSnapshot(
        isSeeded = true,
        syncs = syncs.toList(),
        progress = SyncEpisodeProgress.None,
    )

    private fun status(phase: SyncProgressPhase = SyncProgressPhase.UpToDate) =
        SyncProgressStatus(isSeeded = true, phase = phase, progress = SyncEpisodeProgress.None)

    private fun blockers(isOffline: Boolean = false, stalledIssueCount: Int = 0) =
        SyncProgressBlockers(
            isOffline = isOffline,
            isStorageOverQuota = false,
            isTransferOverQuota = false,
            areTransfersPaused = false,
            stalledIssueCount = stalledIssueCount,
        )

    private fun store(vararg rows: SyncTransferRow) = SyncTransferStoreState.NotSeeded.copy(
        isSeeded = true,
        active = rows.associateBy { it.entry.tag }.toPersistentHashMap(),
        counts = SyncTransferCounts.Empty.copy(
            lifetimeUploads = SyncTransferTally(total = rows.size, pending = rows.size),
        ),
    )

    private fun activeRow(tag: Int, syncId: Long?) =
        SyncTransferRow(entry(tag, syncId), SyncMediaType.Image, null)

    private fun entry(tag: Int, syncId: Long?) = SyncTransferEntry(
        tag = tag,
        direction = SyncTransferDirection.Upload,
        state = TransferState.STATE_QUEUED,
        fileName = "f$tag.jpg",
        totalBytes = 100,
        transferredBytes = 0,
        speed = 0,
        meanSpeed = 0,
        priority = tag.toLong(),
        notificationNumber = tag.toLong(),
        lastError = null,
        isForeignOverQuota = false,
        path = null,
        syncId = syncId,
    )

    private fun running(id: Long, scanning: Boolean = false, pendingUploads: Int = 0) =
        SyncWorkState(
            syncId = id,
            runState = SyncRunState.Running,
            isStorageOverQuota = false,
            stats = SyncStatsSample(scanning, false, pendingUploads, 0),
            runningSinceMillis = 0L,
        )

    private fun suspended(id: Long) = SyncWorkState(
        syncId = id,
        runState = SyncRunState.Suspended,
        isStorageOverQuota = false,
        stats = null,
        runningSinceMillis = null,
    )
}
