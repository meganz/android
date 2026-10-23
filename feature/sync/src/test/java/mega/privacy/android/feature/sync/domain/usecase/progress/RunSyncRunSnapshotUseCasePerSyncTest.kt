package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncStatsSample
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkStatesUpdate
import mega.privacy.android.feature.sync.domain.repository.SyncProgressRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.spy
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever

private const val SYNC_A = 1L
private const val SYNC_B = 2L
private const val SYNC_C = 3L

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class RunSyncRunSnapshotUseCasePerSyncTest {
    private lateinit var underTest: RunSyncRunSnapshotUseCase

    private val syncProgressRepository = mock<SyncProgressRepository>()
    private val advanceSyncProgressEpisodeUseCase = spy(AdvanceSyncProgressEpisodeUseCase())

    private val monitorSyncTransferStoreUseCase = mock<MonitorSyncTransferStoreUseCase>()

    private val published = mutableListOf<Published>()
    private var now = 0L
    private var clock: () -> Long = { now }

    private val interruptionHoldMillis =
        AdvanceSyncProgressEpisodeUseCase.INTERRUPTION_HOLD.inWholeMilliseconds

    @BeforeAll
    fun setUp() {
        underTest = RunSyncRunSnapshotUseCase(
            syncProgressRepository = syncProgressRepository,
            advanceSyncProgressEpisodeUseCase = advanceSyncProgressEpisodeUseCase,
            monitorSyncTransferStoreUseCase = monitorSyncTransferStoreUseCase,
            getSyncTransferStoreProgressUseCase = GetSyncTransferStoreProgressUseCase(),
            applySyncTransferCompletionsUseCase = ApplySyncTransferCompletionsUseCase(),
            currentTimeProvider = { clock() },
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(syncProgressRepository, advanceSyncProgressEpisodeUseCase)
        reset(monitorSyncTransferStoreUseCase)
        whenever(monitorSyncTransferStoreUseCase()).thenReturn(emptyFlow())
        published.clear()
        now = 0L
        clock = { now }
        syncProgressRepository.stub {
            onBlocking { publishSyncRunSnapshot(any(), any()) } doAnswer { invocation ->
                published += Published(invocation.getArgument(0), invocation.getArgument(1))
                Unit
            }
        }
    }

    @Test
    fun `test that invoke publishes a progress for every listed sync`() = runTest {
        stubTimedUpdates(at(0L, running(SYNC_A, 10), suspended(SYNC_B), runningWithoutStats(SYNC_C)))

        underTest()

        val perSync = published.single().snapshot.perSync
        assertThat(perSync.keys).containsExactly(SYNC_A, SYNC_B, SYNC_C)
        assertThat(perSync[SYNC_A]).isEqualTo(progress(pending = 10))
        assertThat(perSync[SYNC_B]).isEqualTo(SyncEpisodeProgress.None)
        assertThat(perSync[SYNC_C]).isEqualTo(SyncEpisodeProgress.None)
    }

    @Test
    fun `test that invoke keeps the percent of each sync independent`() = runTest {
        stubTimedUpdates(
            at(0L, running(SYNC_A, 10), running(SYNC_B, 20)),
            at(1_000L, running(SYNC_A, 5), running(SYNC_B, 20)),
        )

        underTest()

        val snapshot = published.last().snapshot
        assertThat(snapshot.perSync[SYNC_A])
            .isEqualTo(progress(processed = 5, pending = 5, fraction = 0.5f))
        assertThat(snapshot.perSync[SYNC_B]).isEqualTo(progress(pending = 20, fraction = 0.0f))
        assertThat(snapshot.progress.fraction).isEqualTo(5f / 30)
    }

    @Test
    fun `test that invoke starts a new episode for one sync only when files join its full episode`() =
        runTest {
            stubTimedUpdates(
                at(0L, running(SYNC_A, 10), running(SYNC_B, 20)),
                at(500L, running(SYNC_A, 10), running(SYNC_B, 20)),
                at(1_000L, running(SYNC_A, 0, scanning = true), running(SYNC_B, 20)),
                at(7_000L, running(SYNC_A, 5), running(SYNC_B, 20)),
            )

            underTest()

            assertThat(published[2].snapshot.perSync[SYNC_A])
                .isEqualTo(progress(processed = 10, fraction = 1.0f))
            val snapshot = published.last().snapshot
            assertThat(snapshot.perSync[SYNC_A]).isEqualTo(progress(episodeId = 1L, pending = 5))
            assertThat(snapshot.perSync[SYNC_B]).isEqualTo(progress(pending = 20, fraction = 0.0f))
            assertThat(snapshot.progress.episodeId).isEqualTo(0L)
        }

    @Test
    fun `test that invoke holds the percent of a paused sync while another sync keeps moving`() =
        runTest {
            stubTimedUpdates(
                at(0L, running(SYNC_A, 10), running(SYNC_B, 20)),
                at(1_000L, running(SYNC_A, 6), running(SYNC_B, 20)),
                at(2_000L, suspended(SYNC_A), running(SYNC_B, 10)),
            )

            underTest()

            val snapshot = published.last().snapshot
            assertThat(snapshot.perSync[SYNC_A])
                .isEqualTo(progress(processed = 4, interrupted = 6, fraction = 0.4f))
            assertThat(snapshot.perSync[SYNC_B])
                .isEqualTo(progress(processed = 10, pending = 10, fraction = 0.5f))
        }

    @Test
    fun `test that invoke reads no interrupted items for a sync paused longer than the interruption hold while its percent stays held`() =
        runTest {
            stubTimedUpdates(
                at(0L, running(SYNC_A, 10)),
                at(1_000L, running(SYNC_A, 6)),
                at(2_000L, suspended(SYNC_A)),
                at(2_000L + interruptionHoldMillis, suspended(SYNC_A)),
            )

            underTest()

            assertThat(published[2].snapshot.perSync[SYNC_A])
                .isEqualTo(progress(processed = 4, interrupted = 6, fraction = 0.4f))
            assertThat(published[3].snapshot.perSync[SYNC_A])
                .isEqualTo(progress(processed = 4, fraction = 0.4f))
        }

    @Test
    fun `test that invoke drops the progress of a removed sync and starts a fresh episode when the same id returns`() =
        runTest {
            stubTimedUpdates(
                at(0L, running(SYNC_A, 10), running(SYNC_B, 20)),
                at(1_000L, running(SYNC_A, 5), running(SYNC_B, 20)),
                at(2_000L, running(SYNC_B, 20)),
                at(3_000L, running(SYNC_A, 8), running(SYNC_B, 20)),
            )

            underTest()

            assertThat(published[1].snapshot.perSync[SYNC_A])
                .isEqualTo(progress(processed = 5, pending = 5, fraction = 0.5f))
            assertThat(published[2].snapshot.perSync.keys).containsExactly(SYNC_B)
            assertThat(published[3].snapshot.perSync.keys).containsExactly(SYNC_A, SYNC_B)
            assertThat(published[3].snapshot.perSync[SYNC_A]).isEqualTo(progress(pending = 8))
        }

    @Test
    fun `test that invoke resets the progress of every sync when the generation changes`() =
        runTest {
            stubTimedUpdates(
                at(0L, running(SYNC_A, 10), running(SYNC_B, 20)),
                at(1_000L, running(SYNC_A, 5), running(SYNC_B, 20)),
                at(2_000L, running(SYNC_A, 5), running(SYNC_B, 20), generation = 1L),
            )

            underTest()

            assertThat(published[1].snapshot.perSync[SYNC_A])
                .isEqualTo(progress(processed = 5, pending = 5, fraction = 0.5f))
            val snapshot = published.last().snapshot
            assertThat(snapshot.perSync[SYNC_A]).isEqualTo(progress(pending = 5))
            assertThat(snapshot.perSync[SYNC_B]).isEqualTo(progress(pending = 20))
            assertThat(published.map { it.generation }).containsExactly(0L, 0L, 1L).inOrder()
        }

    @Test
    fun `test that invoke leaves the aggregate progress equal to a fold of all syncs together`() =
        runTest {
            val steps = arrayOf(
                at(0L, running(SYNC_A, 10), running(SYNC_B, 20)),
                at(1_000L, running(SYNC_A, 6), running(SYNC_B, 20)),
                at(2_000L, suspended(SYNC_A), running(SYNC_B, 12, scanning = true)),
                at(9_000L, running(SYNC_A, 4), running(SYNC_B, 0)),
            )
            stubTimedUpdates(*steps)
            val oracle = AdvanceSyncProgressEpisodeUseCase()
            var episode = SyncProgressEpisode.Initial
            val expected = steps.map { (timeMillis, update) ->
                episode = oracle(episode, update.syncs, timeMillis)
                episode.toProgress()
            }

            underTest()

            assertThat(published.map { it.snapshot.progress }).containsExactlyElementsIn(expected)
                .inOrder()
            val last = published.last().snapshot
            assertThat(last.perSync[SYNC_B]).isNotEqualTo(last.progress)
        }

    @Test
    fun `test that invoke keeps the previous episode of a sync whose advance failed`() = runTest {
        onAdvance { syncs, nowMillis ->
            if (syncs.singleOrNull()?.syncId == SYNC_B && nowMillis == 1_000L) {
                throw IllegalStateException("advance failed")
            }
        }
        stubTimedUpdates(
            at(0L, running(SYNC_A, 10), running(SYNC_B, 20)),
            at(1_000L, running(SYNC_A, 5), running(SYNC_B, 20)),
            at(2_000L, running(SYNC_A, 5), running(SYNC_B, 10)),
        )

        underTest()

        assertThat(published).hasSize(3)
        assertThat(published[1].snapshot.perSync[SYNC_B]).isEqualTo(progress(pending = 20))
        assertThat(published[1].snapshot.perSync[SYNC_A])
            .isEqualTo(progress(processed = 5, pending = 5, fraction = 0.5f))
        assertThat(published[2].snapshot.perSync[SYNC_B])
            .isEqualTo(progress(processed = 10, pending = 10, fraction = 0.5f))
    }

    @Test
    fun `test that invoke publishes an empty progress for a sync whose first advance failed`() =
        runTest {
            onAdvance { syncs, nowMillis ->
                if (syncs.singleOrNull()?.syncId == SYNC_B && nowMillis == 0L) {
                    throw IllegalStateException("advance failed")
                }
            }
            stubTimedUpdates(
                at(0L, running(SYNC_A, 10), running(SYNC_B, 20)),
                at(1_000L, running(SYNC_A, 5), running(SYNC_B, 20)),
            )

            underTest()

            val first = published[0].snapshot.perSync
            assertThat(first.keys).containsExactly(SYNC_A, SYNC_B)
            assertThat(first[SYNC_B]).isEqualTo(SyncEpisodeProgress.None)
            assertThat(first[SYNC_A]).isEqualTo(progress(pending = 10))
            assertThat(published[1].snapshot.perSync[SYNC_B]).isEqualTo(progress(pending = 20))
        }

    @Test
    fun `test that invoke publishes nothing and moves no sync episode when the aggregate advance fails`() =
        runTest {
            onAdvance { syncs, nowMillis ->
                if (syncs.size == 2 && nowMillis == 1_000L) {
                    throw IllegalStateException("advance failed")
                }
            }
            stubTimedUpdates(
                at(0L, running(SYNC_A, 10), running(SYNC_B, 20)),
                at(1_000L, running(SYNC_A, 5), running(SYNC_B, 20)),
                at(2_000L, running(SYNC_A, 8), running(SYNC_B, 20)),
            )

            underTest()

            assertThat(published).hasSize(2)
            val snapshot = published.last().snapshot
            assertThat(snapshot.perSync[SYNC_A])
                .isEqualTo(progress(processed = 2, pending = 8, fraction = 0.2f))
            assertThat(snapshot.perSync[SYNC_B]).isEqualTo(progress(pending = 20, fraction = 0.0f))
        }

    @Test
    fun `test that invoke rethrows a cancellation from the advance of one sync`() = runTest {
        onAdvance { syncs, _ ->
            if (syncs.singleOrNull()?.syncId == SYNC_B) throw CancellationException("cancelled")
        }
        stubTimedUpdates(at(0L, running(SYNC_A, 10), running(SYNC_B, 20)))

        val actual = runCatching { underTest() }.exceptionOrNull()

        assertThat(actual).isInstanceOf(CancellationException::class.java)
        assertThat(published).isEmpty()
    }

    @Test
    fun `test that invoke reads the clock once per update and gives that time to every advance`() =
        runTest {
            var clockReads = 0
            clock = {
                clockReads++
                now
            }
            val times = mutableListOf<Long>()
            onAdvance { _, nowMillis -> times += nowMillis }
            stubTimedUpdates(at(5_000L, running(SYNC_A, 10), running(SYNC_B, 20)))

            underTest()

            assertThat(clockReads).isEqualTo(1)
            assertThat(times).containsExactly(5_000L, 5_000L, 5_000L)
        }

    private fun stubTimedUpdates(vararg steps: Pair<Long, SyncWorkStatesUpdate>) {
        whenever(syncProgressRepository.monitorSyncWorkStates()).thenReturn(
            flow {
                steps.forEach { (timeMillis, update) ->
                    now = timeMillis
                    emit(update)
                }
            }
        )
    }

    private fun at(timeMillis: Long, vararg syncs: SyncWorkState, generation: Long = 0L) =
        timeMillis to SyncWorkStatesUpdate(generation, syncs.toList())

    private fun onAdvance(block: (syncs: List<SyncWorkState>, nowMillis: Long) -> Unit) {
        doAnswer { invocation ->
            block(invocation.getArgument<List<SyncWorkState>>(1), invocation.getArgument<Long>(2))
            invocation.callRealMethod()
        }.whenever(advanceSyncProgressEpisodeUseCase).invoke(any(), any(), any())
    }

    private fun running(syncId: Long, pending: Int, scanning: Boolean = false) = SyncWorkState(
        syncId = syncId,
        runState = SyncRunState.Running,
        isStorageOverQuota = false,
        stats = SyncStatsSample(
            isScanning = scanning,
            isSyncing = pending > 0,
            pendingUploads = pending,
            pendingDownloads = 0,
        ),
        runningSinceMillis = 0L,
    )

    private fun suspended(syncId: Long) = SyncWorkState(
        syncId = syncId,
        runState = SyncRunState.Suspended,
        isStorageOverQuota = false,
        stats = null,
        runningSinceMillis = null,
    )

    private fun runningWithoutStats(syncId: Long) = SyncWorkState(
        syncId = syncId,
        runState = SyncRunState.Running,
        isStorageOverQuota = false,
        stats = null,
        runningSinceMillis = 0L,
    )

    private fun progress(
        episodeId: Long = 0L,
        processed: Int = 0,
        pending: Int = 0,
        interrupted: Int = 0,
        fraction: Float? = null,
    ) = SyncEpisodeProgress(
        episodeId = episodeId,
        processedItems = processed,
        pendingItems = pending,
        interruptedItems = interrupted,
        fraction = fraction,
    )

    private data class Published(val snapshot: SyncRunSnapshot, val generation: Long)
}
