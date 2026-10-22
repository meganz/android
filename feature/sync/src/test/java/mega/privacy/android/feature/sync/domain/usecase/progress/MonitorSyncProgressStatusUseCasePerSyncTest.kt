package mega.privacy.android.feature.sync.domain.usecase.progress

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncStatsSample
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorSyncPauseReasonUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.spy
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MonitorSyncProgressStatusUseCasePerSyncTest {

    companion object {
        @JvmField
        @RegisterExtension
        val extension = CoroutineMainDispatcherExtension(StandardTestDispatcher())
    }

    private val scheduler get() = extension.testDispatcher.scheduler

    private lateinit var underTest: MonitorSyncProgressStatusUseCase

    private val monitorSyncRunSnapshotUseCase = mock<MonitorSyncRunSnapshotUseCase>()
    private val monitorSyncPauseReasonUseCase = mock<MonitorSyncPauseReasonUseCase>()
    private val advanceSyncProgressTimelineUseCase =
        spy(AdvanceSyncProgressTimelineUseCase(GetSyncProgressPhaseUseCase()))

    @BeforeAll
    fun setUp() {
        underTest = MonitorSyncProgressStatusUseCase(
            monitorSyncRunSnapshotUseCase = monitorSyncRunSnapshotUseCase,
            monitorSyncPauseReasonUseCase = monitorSyncPauseReasonUseCase,
            advanceSyncProgressTimelineUseCase = advanceSyncProgressTimelineUseCase,
            resolveSyncProgressStatusUseCase =
                ResolveSyncProgressStatusUseCase(GetSyncProgressPhaseUseCase()),
            currentTimeProvider = { scheduler.currentTime },
            defaultDispatcher = extension.testDispatcher,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorSyncRunSnapshotUseCase, monitorSyncPauseReasonUseCase)
        clearInvocations(advanceSyncProgressTimelineUseCase)
    }

    @Test
    fun `test that invoke emits Checking for the given sync while another sync transfers`() =
        runTest {
            stub(MutableStateFlow(three()))

            underTest(1L).test {
                runCurrent()
                val status = awaitItem()
                assertThat(status.phase).isEqualTo(SyncProgressPhase.Checking)
                assertThat(status.progress.pendingItems).isEqualTo(0)
            }
        }

    @Test
    fun `test that invoke emits Transferring with the progress of the given sync`() = runTest {
        stub(MutableStateFlow(three()))

        underTest(2L).test {
            runCurrent()
            val status = awaitItem()
            assertThat(status.phase).isEqualTo(SyncProgressPhase.Transferring)
            assertThat(status.progress).isEqualTo(progress(pending = 5))
        }
    }

    @Test
    fun `test that invoke emits the status of every sync when the sync id is null`() = runTest {
        stub(MutableStateFlow(three()))

        underTest(null).test {
            runCurrent()
            val status = awaitItem()
            assertThat(status.phase).isEqualTo(SyncProgressPhase.Transferring)
            assertThat(status.progress.pendingItems).isEqualTo(9)
        }
    }

    @Test
    fun `test that invoke does not advance the timeline for the given sync when only another sync changes`() =
        runTest {
            val runSnapshotFlow = MutableStateFlow(three())
            stub(runSnapshotFlow)

            underTest(1L).test {
                runCurrent()
                awaitItem()
                clearInvocations(advanceSyncProgressTimelineUseCase)

                runSnapshotFlow.value = listed(
                    running(1, scanning = true),
                    running(2, pending = 5),
                    running(3, pending = 3),
                    progress = progress(pending = 8),
                    perSync = mapOf(
                        1L to progress(),
                        2L to progress(pending = 5),
                        3L to progress(pending = 3),
                    ),
                )
                runCurrent()

                expectNoEvents()
                verify(advanceSyncProgressTimelineUseCase, never()).invoke(anyOrNull(), any(), any())
            }
        }

    @Test
    fun `test that invoke emits NoSyncs when the given sync is not listed`() = runTest {
        val t0 = testScheduler.currentTime
        stub(
            MutableStateFlow(
                listed(
                    running(2, pending = 5),
                    progress = progress(pending = 5),
                    perSync = mapOf(2L to progress(pending = 5)),
                )
            )
        )

        underTest(1L).test {
            runCurrent()
            assertThat(awaitItem().phase).isEqualTo(SyncProgressPhase.NoSyncs)
            assertThat(testScheduler.currentTime - t0).isEqualTo(0)
        }
    }

    @Test
    fun `test that invoke emits a not seeded status for the given sync before the run snapshot is seeded`() =
        runTest {
            stub(MutableStateFlow(SyncRunSnapshot.NotSeeded))

            underTest(1L).test {
                runCurrent()
                assertThat(awaitItem()).isEqualTo(
                    SyncProgressStatus(
                        isSeeded = false,
                        phase = SyncProgressPhase.UpToDate,
                        progress = SyncEpisodeProgress.None,
                    )
                )
            }
        }

    @Test
    fun `test that invoke emits Paused when the given sync is suspended while another sync runs`() =
        runTest {
            stub(MutableStateFlow(suspendedBesideRunning()))

            underTest(1L).test {
                runCurrent()
                assertThat(awaitItem().phase)
                    .isEqualTo(SyncProgressPhase.Paused(SyncPauseCause.User))
            }
        }

    @Test
    fun `test that invoke reports the interrupted items of the given sync as files left while it is paused`() =
        runTest {
            stub(MutableStateFlow(suspendedBesideRunning()))

            underTest(1L).test {
                runCurrent()
                assertThat(awaitItem().filesLeft).isEqualTo(8)
            }
        }

    @Test
    fun `test that invoke emits Completed from the processed items of the given sync`() = runTest {
        val t0 = testScheduler.currentTime
        val runSnapshotFlow = MutableStateFlow(
            listed(
                running(1, pending = 3),
                running(2),
                progress = progress(pending = 3),
                perSync = mapOf(1L to progress(pending = 3), 2L to progress()),
            )
        )
        stub(runSnapshotFlow)

        underTest(1L).test {
            runCurrent()
            assertThat(awaitItem().phase).isEqualTo(SyncProgressPhase.Transferring)

            advanceTimeBy(10_000)
            runSnapshotFlow.value = listed(
                running(1),
                running(2),
                progress = progress(),
                perSync = mapOf(1L to progress(processed = 3), 2L to progress()),
            )
            runCurrent()
            advanceTimeBy(1_999)
            expectNoEvents()

            advanceTimeBy(1)
            runCurrent()
            val status = awaitItem()
            assertThat(status.phase).isEqualTo(SyncProgressPhase.Completed)
            assertThat(status.progress.processedItems).isEqualTo(3)
            assertThat(testScheduler.currentTime - t0).isEqualTo(12_000)
        }
    }

    @Test
    fun `test that invoke emits UpToDate without Completed when the given sync processed nothing`() =
        runTest {
            val runSnapshotFlow = MutableStateFlow(
                listed(
                    running(1, pending = 3),
                    running(2, scanning = true),
                    progress = progress(pending = 3),
                    perSync = mapOf(1L to progress(pending = 3), 2L to progress()),
                )
            )
            stub(runSnapshotFlow)

            underTest(2L).test {
                runCurrent()
                assertThat(awaitItem().phase).isEqualTo(SyncProgressPhase.Checking)

                advanceTimeBy(10_000)
                runSnapshotFlow.value = listed(
                    running(1),
                    running(2),
                    progress = progress(processed = 3),
                    perSync = mapOf(1L to progress(processed = 3), 2L to progress()),
                )
                runCurrent()
                advanceTimeBy(1_999)
                expectNoEvents()

                advanceTimeBy(1)
                runCurrent()
                assertThat(awaitItem().phase).isEqualTo(SyncProgressPhase.UpToDate)
            }
        }

    private fun stub(
        runSnapshot: Flow<SyncRunSnapshot>,
        reason: Flow<SyncPauseReason?> = MutableStateFlow(null),
    ) {
        whenever(monitorSyncRunSnapshotUseCase()).thenReturn(runSnapshot)
        whenever(monitorSyncPauseReasonUseCase()).thenReturn(reason)
    }

    private fun three() = listed(
        running(1, scanning = true),
        running(2, pending = 5),
        running(3, pending = 4),
        progress = progress(pending = 9),
        perSync = mapOf(
            1L to progress(),
            2L to progress(pending = 5),
            3L to progress(pending = 4),
        ),
    )

    private fun suspendedBesideRunning() = listed(
        inState(1, SyncRunState.Suspended),
        running(2, pending = 5),
        progress = progress(pending = 5),
        perSync = mapOf(1L to progress(interrupted = 8), 2L to progress(pending = 5)),
    )

    private fun listed(
        vararg syncs: SyncWorkState,
        progress: SyncEpisodeProgress,
        perSync: Map<Long, SyncEpisodeProgress>,
    ) = SyncRunSnapshot(
        isSeeded = true,
        syncs = syncs.toList(),
        progress = progress,
        perSync = perSync.toPersistentMap(),
    )

    private fun progress(processed: Int = 0, pending: Int = 0, interrupted: Int = 0) =
        SyncEpisodeProgress(0, processed, pending, interrupted, fraction = null)

    private fun running(id: Long, pending: Int = 0, scanning: Boolean = false) = SyncWorkState(
        syncId = id,
        runState = SyncRunState.Running,
        isStorageOverQuota = false,
        stats = SyncStatsSample(
            isScanning = scanning,
            isSyncing = false,
            pendingUploads = pending,
            pendingDownloads = 0,
        ),
        runningSinceMillis = null,
    )

    private fun inState(id: Long, state: SyncRunState) = SyncWorkState(
        syncId = id,
        runState = state,
        isStorageOverQuota = false,
        stats = null,
        runningSinceMillis = null,
    )
}
