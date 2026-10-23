package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncStatsSample
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRow
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkStatesUpdate
import mega.privacy.android.feature.sync.domain.repository.SyncProgressRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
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
internal class RunSyncRunSnapshotUseCaseCompletionsTest {
    private lateinit var underTest: RunSyncRunSnapshotUseCase

    private val syncProgressRepository = mock<SyncProgressRepository>()
    private val monitorSyncTransferStoreUseCase = mock<MonitorSyncTransferStoreUseCase>()
    private val getSyncTransferStoreProgressUseCase = spy(GetSyncTransferStoreProgressUseCase())
    private val applySyncTransferCompletionsUseCase = spy(ApplySyncTransferCompletionsUseCase())

    private val published = mutableListOf<Published>()
    private lateinit var workStates: Channel<SyncWorkStatesUpdate>
    private lateinit var store: MutableStateFlow<SyncTransferStoreState>
    private lateinit var job: Job
    private var now = 0L
    private var clock: () -> Long = { now }

    @BeforeAll
    fun setUp() {
        underTest = RunSyncRunSnapshotUseCase(
            syncProgressRepository = syncProgressRepository,
            advanceSyncProgressEpisodeUseCase = AdvanceSyncProgressEpisodeUseCase(),
            monitorSyncTransferStoreUseCase = monitorSyncTransferStoreUseCase,
            getSyncTransferStoreProgressUseCase = getSyncTransferStoreProgressUseCase,
            applySyncTransferCompletionsUseCase = applySyncTransferCompletionsUseCase,
            currentTimeProvider = { clock() },
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            syncProgressRepository,
            monitorSyncTransferStoreUseCase,
            getSyncTransferStoreProgressUseCase,
            applySyncTransferCompletionsUseCase,
        )
        published.clear()
        now = 0L
        clock = { now }
        workStates = Channel(Channel.UNLIMITED)
        store = MutableStateFlow(SyncTransferStoreState.NotSeeded)
        syncProgressRepository.stub {
            onBlocking { publishSyncRunSnapshot(any(), any()) } doAnswer { invocation ->
                published += Published(invocation.getArgument(0), invocation.getArgument(1))
                Unit
            }
        }
        whenever(syncProgressRepository.monitorSyncWorkStates())
            .thenReturn(workStates.receiveAsFlow())
        whenever(monitorSyncTransferStoreUseCase()).thenReturn(store)
    }

    @Test
    fun `test that invoke folds the completions of the store into the progress of the sync they belong to`() =
        runTest {
            var clockReads = 0
            seed(storeOf(rows = mapOf(SYNC_A to 10, SYNC_B to 20)))
            clock = { clockReads++; now }
            startRunning()
            update(0L, running(SYNC_A, 10), running(SYNC_B, 20))
            update(1_000L, running(SYNC_A, 10), running(SYNC_B, 20))
            store(
                storeOf(
                    rows = mapOf(SYNC_A to 6, SYNC_B to 20),
                    completions = mapOf(SYNC_A to 4L, SYNC_B to 0L),
                )
            )

            assertThat(published).hasSize(3)
            assertThat(clockReads).isEqualTo(2)
            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(4, 10, 6, 0.4f))
            assertThat(figureOf(SYNC_B)).isEqualTo(Figure(0, 20, 20, 0.0f))
        }

    @Test
    fun `test that invoke folds the completions of two syncs into the progress of each`() = runTest {
        seed(storeOf(rows = mapOf(SYNC_A to 10, SYNC_B to 20)))
        startRunning()
        update(0L, running(SYNC_A, 10), running(SYNC_B, 20))
        update(1_000L, running(SYNC_A, 10), running(SYNC_B, 20))
        store(
            storeOf(
                rows = mapOf(SYNC_A to 6, SYNC_B to 13),
                completions = mapOf(SYNC_A to 4L, SYNC_B to 7L),
            )
        )

        assertThat(published).hasSize(3)
        assertThat(figureOf(SYNC_A)).isEqualTo(Figure(4, 10, 6, 0.4f))
        assertThat(figureOf(SYNC_B)).isEqualTo(Figure(7, 20, 13, 0.35f))
    }

    @Test
    fun `test that invoke leaves the aggregate progress equal to the stats only fold when the store completes a transfer`() =
        runTest {
            val oracle = AdvanceSyncProgressEpisodeUseCase()
            val syncs = listOf(running(SYNC_A, 10), running(SYNC_B, 20))
            val first = oracle(SyncProgressEpisode.Initial, syncs, 0L)
            val second = oracle(first, syncs, 1_000L)
            seed(storeOf(rows = mapOf(SYNC_A to 10, SYNC_B to 20)))
            startRunning()
            update(0L, running(SYNC_A, 10), running(SYNC_B, 20))
            update(1_000L, running(SYNC_A, 10), running(SYNC_B, 20))
            store(
                storeOf(
                    rows = mapOf(SYNC_A to 6, SYNC_B to 20),
                    completions = mapOf(SYNC_A to 4L, SYNC_B to 0L),
                )
            )

            assertThat(published.map { it.snapshot.progress })
                .containsExactly(first.toProgress(), second.toProgress(), second.toProgress())
                .inOrder()
        }

    @Test
    fun `test that invoke publishes nothing for a store reading before the first work states update`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 3), completions = mapOf(SYNC_A to 2L)))
            startRunning()

            assertThat(published).isEmpty()

            update(0L, running(SYNC_A, 10))

            assertThat(published).hasSize(1)
        }

    @Test
    fun `test that invoke counts no completion that finished before the sync was listed`() = runTest {
        seed(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 4L)))
        startRunning()
        update(0L, running(SYNC_A, 10))
        update(1_000L, running(SYNC_A, 10))

        assertThat(figureOf(SYNC_A)).isEqualTo(Figure(0, 10, 10, 0.0f))

        store(storeOf(rows = mapOf(SYNC_A to 5), completions = mapOf(SYNC_A to 5L)))

        assertThat(figureOf(SYNC_A)).isEqualTo(Figure(1, 10, 9, 0.1f))
    }

    @Test
    fun `test that invoke counts the first completion of a sync that had no store entry when it was listed`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_C to 2), completions = mapOf(SYNC_C to 0L)))
            startRunning()
            update(0L, running(SYNC_A, 10))
            update(1_000L, running(SYNC_A, 10))
            store(
                storeOf(
                    rows = mapOf(SYNC_A to 6, SYNC_C to 2),
                    completions = mapOf(SYNC_A to 4L, SYNC_C to 0L),
                )
            )

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(4, 10, 6, 0.4f))
        }

    @Test
    fun `test that invoke publishes nothing when a store reading changes no progress`() = runTest {
        val folded = storeOf(
            rows = mapOf(SYNC_A to 6, SYNC_B to 20),
            completions = mapOf(SYNC_A to 4L, SYNC_B to 0L),
        )
        seed(storeOf(rows = mapOf(SYNC_A to 10, SYNC_B to 20)))
        startRunning()
        update(0L, running(SYNC_A, 10), running(SYNC_B, 20))
        update(1_000L, running(SYNC_A, 10), running(SYNC_B, 20))
        store(folded)

        assertThat(published).hasSize(3)

        store(folded.copy(reseedRemoved = persistentSetOf(99)))

        assertThat(published).hasSize(3)
    }

    @Test
    fun `test that invoke does not count a completion twice when the stats report it after the store`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10)))
            startRunning()
            update(0L, running(SYNC_A, 10))
            update(1_000L, running(SYNC_A, 10))
            store(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 4L)))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(4, 10, 6, 0.4f))

            update(3_000L, running(SYNC_A, 6))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(4, 6, 6, 0.4f))
        }

    @Test
    fun `test that invoke does not count a completion twice when the store reports it after the stats`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10)))
            startRunning()
            update(0L, running(SYNC_A, 10))
            update(1_000L, running(SYNC_A, 10))
            update(3_000L, running(SYNC_A, 6))

            assertThat(figureOf(SYNC_A).processed).isEqualTo(4)

            store(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 4L)))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(4, 6, 6, 0.4f))
        }

    @Test
    fun `test that invoke keeps the progress of a sync whose stats are frozen while another sync reports stats`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10)))
            startRunning()
            update(0L, running(SYNC_A, 10), running(SYNC_B, 20))
            update(1_000L, running(SYNC_A, 10), running(SYNC_B, 20))
            store(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 4L)))
            update(3_000L, running(SYNC_A, 10), running(SYNC_B, 15))
            update(4_000L, running(SYNC_A, 10), running(SYNC_B, 10))
            update(5_000L, running(SYNC_A, 10), running(SYNC_B, 5))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(4, 10, 6, 0.4f))
            assertThat(figureOf(SYNC_B)).isEqualTo(Figure(15, 5, 5, 0.75f))

            store(storeOf(rows = mapOf(SYNC_A to 3), completions = mapOf(SYNC_A to 7L)))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(7, 10, 3, 0.7f))
            assertThat(figureOf(SYNC_B)).isEqualTo(Figure(15, 5, 5, 0.75f))
        }

    @Test
    fun `test that invoke fills the fraction of a sync from the store while its stats stay frozen`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10)))
            startRunning()
            update(0L, running(SYNC_A, 10))
            update(1_000L, running(SYNC_A, 10))
            store(storeOf(rows = mapOf(SYNC_A to 0), completions = mapOf(SYNC_A to 10L)))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(10, 10, 0, 1.0f))

            update(20_000L, running(SYNC_A, 0))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(10, 0, 0, 1.0f))
            assertThat(lastOf(SYNC_A)?.episodeId).isEqualTo(0L)
        }

    @Test
    fun `test that invoke counts only the completions after a new episode began`() = runTest {
        val grace = AdvanceSyncProgressEpisodeUseCase.EPISODE_IDLE_GRACE.inWholeMilliseconds
        seed(storeOf(rows = mapOf(SYNC_A to 10)))
        startRunning()
        update(0L, running(SYNC_A, 10))
        update(500L, running(SYNC_A, 10))
        store(storeOf(rows = mapOf(SYNC_A to 0), completions = mapOf(SYNC_A to 10L)))
        update(1_000L, running(SYNC_A, 0, scanning = true))
        update(1_000L + grace, running(SYNC_A, 3))

        assertThat(lastOf(SYNC_A)?.episodeId).isEqualTo(1L)
        assertThat(figureOf(SYNC_A)).isEqualTo(Figure(0, 3, 3, null))

        update(2_000L + grace, running(SYNC_A, 3))
        store(storeOf(rows = mapOf(SYNC_A to 2), completions = mapOf(SYNC_A to 11L)))

        assertThat(figureOf(SYNC_A)).isEqualTo(Figure(1, 3, 2, 1f / 3))
        assertThat(lastOf(SYNC_A)?.episodeId).isEqualTo(1L)
    }

    @Test
    fun `test that invoke counts no completion of a sync that was removed and listed again`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10)))
            startRunning()
            update(0L, running(SYNC_A, 10))
            update(1_000L, running(SYNC_A, 10))
            store(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 4L)))
            update(3_000L)

            assertThat(published.last().snapshot.perSync).isEmpty()
            val publishedWithNoSync = published.size

            store(storeOf(rows = mapOf(SYNC_A to 4), completions = mapOf(SYNC_A to 6L)))

            assertThat(published).hasSize(publishedWithNoSync)

            update(4_000L, running(SYNC_A, 4))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(0, 4, 4, null))

            store(storeOf(rows = mapOf(SYNC_A to 3), completions = mapOf(SYNC_A to 7L)))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(1, 4, 3, null))
        }

    @Test
    fun `test that invoke restarts the count of every sync when the generation changes`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10, SYNC_B to 20)))
            startRunning()
            update(0L, running(SYNC_A, 10), running(SYNC_B, 20))
            update(1_000L, running(SYNC_A, 10), running(SYNC_B, 20))
            store(
                storeOf(
                    rows = mapOf(SYNC_A to 6, SYNC_B to 20),
                    completions = mapOf(SYNC_A to 4L, SYNC_B to 0L),
                )
            )
            update(2_000L, running(SYNC_A, 6), running(SYNC_B, 20), generation = 1L)

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(0, 6, 6, null))
            assertThat(figureOf(SYNC_B)).isEqualTo(Figure(0, 20, 20, null))

            store(
                storeOf(
                    rows = mapOf(SYNC_A to 5, SYNC_B to 20),
                    completions = mapOf(SYNC_A to 5L, SYNC_B to 0L),
                )
            )

            assertThat(figureOf(SYNC_A).processed).isEqualTo(1)
            assertThat(published.map { it.generation })
                .containsExactly(0L, 0L, 0L, 1L, 1L)
                .inOrder()
        }

    @Test
    fun `test that invoke publishes nothing for a store reading when the first update of a new generation fails`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10)))
            startRunning()
            update(0L, running(SYNC_A, 10))
            update(1_000L, running(SYNC_A, 10))
            store(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 4L)))

            assertThat(published).hasSize(3)

            clock = { throw IllegalStateException("clock") }
            update(2_000L, running(SYNC_A, 6), generation = 1L)
            store(storeOf(rows = mapOf(SYNC_A to 5), completions = mapOf(SYNC_A to 5L)))

            assertThat(published).hasSize(3)
        }

    @Test
    fun `test that invoke counts nothing for a new episode when its first reading could not be applied`() =
        runTest {
            val grace = AdvanceSyncProgressEpisodeUseCase.EPISODE_IDLE_GRACE.inWholeMilliseconds
            seed(storeOf(rows = mapOf(SYNC_A to 10)))
            startRunning()
            update(0L, running(SYNC_A, 10))
            update(500L, running(SYNC_A, 10))
            store(storeOf(rows = mapOf(SYNC_A to 0), completions = mapOf(SYNC_A to 10L)))
            update(1_000L, running(SYNC_A, 0, scanning = true))
            var failed = false
            onApply { _, _, _ ->
                if (!failed) {
                    failed = true
                    throw IllegalStateException("apply")
                }
            }
            update(1_000L + grace, running(SYNC_A, 3))

            assertThat(failed).isTrue()
            assertThat(lastOf(SYNC_A)?.episodeId).isEqualTo(1L)

            store(storeOf(rows = mapOf(SYNC_A to 2), completions = mapOf(SYNC_A to 11L)))

            assertThat(figureOf(SYNC_A).processed).isEqualTo(0)
            assertThat(lastOf(SYNC_A)?.episodeId).isEqualTo(1L)
        }

    @Test
    fun `test that invoke counts from the next reading when the store was not seeded in between`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10)))
            startRunning()
            update(0L, running(SYNC_A, 10))
            update(1_000L, running(SYNC_A, 10))
            store(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 4L)))

            assertThat(figureOf(SYNC_A).processed).isEqualTo(4)
            assertThat(published).hasSize(3)

            store(SyncTransferStoreState.NotSeeded)

            assertThat(published).hasSize(3)

            store(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 6L)))

            assertThat(figureOf(SYNC_A).processed).isEqualTo(4)
            assertThat(published).hasSize(3)

            store(storeOf(rows = mapOf(SYNC_A to 5), completions = mapOf(SYNC_A to 7L)))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(5, 10, 5, 0.5f))
        }

    @Test
    fun `test that invoke skips a store input whose reading throws and keeps the episodes`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10)))
            startRunning()
            update(0L, running(SYNC_A, 10))
            update(1_000L, running(SYNC_A, 10))
            onReading { state ->
                if (state.completions[SYNC_A] == 4L) throw IllegalStateException("reading")
            }
            store(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 4L)))

            assertThat(published).hasSize(2)
            assertThat(figureOf(SYNC_A).processed).isEqualTo(0)

            store(storeOf(rows = mapOf(SYNC_A to 5), completions = mapOf(SYNC_A to 5L)))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(5, 10, 5, 0.5f))
        }

    @Test
    fun `test that invoke keeps the episode of a sync whose reading could not be applied and folds the other syncs`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10, SYNC_B to 20)))
            startRunning()
            update(0L, running(SYNC_A, 10), running(SYNC_B, 20))
            update(1_000L, running(SYNC_A, 10), running(SYNC_B, 20))
            var failed = false
            onApply { episode, _, _ ->
                if (!failed && episode.counters.keys == setOf(SYNC_A)) {
                    failed = true
                    throw IllegalStateException("apply")
                }
            }
            store(
                storeOf(
                    rows = mapOf(SYNC_A to 6, SYNC_B to 13),
                    completions = mapOf(SYNC_A to 4L, SYNC_B to 7L),
                )
            )

            assertThat(figureOf(SYNC_A).processed).isEqualTo(0)
            assertThat(figureOf(SYNC_B).processed).isEqualTo(7)

            store(
                storeOf(
                    rows = mapOf(SYNC_A to 6, SYNC_B to 12),
                    completions = mapOf(SYNC_A to 4L, SYNC_B to 8L),
                )
            )

            assertThat(figureOf(SYNC_A).processed).isEqualTo(4)
            assertThat(figureOf(SYNC_B).processed).isEqualTo(8)
        }

    @Test
    fun `test that invoke rethrows a cancellation from the application of a store reading`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10)))
            startRunning()
            update(0L, running(SYNC_A, 10))
            update(1_000L, running(SYNC_A, 10))
            onApply { _, _, _ -> throw CancellationException("cancelled") }
            store(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 4L)))
            reset(applySyncTransferCompletionsUseCase)
            store(storeOf(rows = mapOf(SYNC_A to 5), completions = mapOf(SYNC_A to 5L)))

            assertThat(published).hasSize(2)
            assertThat(figureOf(SYNC_A).processed).isEqualTo(0)
        }

    @Test
    fun `test that invoke stops reading the store when it is cancelled`() = runTest {
        seed(storeOf(rows = mapOf(SYNC_A to 10)))
        startRunning()
        update(0L, running(SYNC_A, 10))
        job.cancel()
        runCurrent()
        store(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 4L)))

        assertThat(job.isCompleted).isTrue()
        assertThat(published).hasSize(1)
    }

    @Test
    fun `test that invoke ends when the work states flow ends although the store flow never does`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 10)))
            workStates.trySend(SyncWorkStatesUpdate(0L, listOf(running(SYNC_A, 10))))
            workStates.close()

            underTest()

            assertThat(published).hasSize(1)
        }

    @Test
    fun `test that invoke anchors a sync at its own counters when the store is seeded after the first update`() =
        runTest {
            startRunning()
            update(0L, running(SYNC_A, 10))
            update(1_000L, running(SYNC_A, 6))

            val statsOnly = Figure(4, 6, 6, 0.4f)
            assertThat(figureOf(SYNC_A)).isEqualTo(statsOnly)

            store(storeOf(rows = mapOf(SYNC_A to 6), completions = mapOf(SYNC_A to 7L)))
            store(storeOf(rows = mapOf(SYNC_A to 4), completions = mapOf(SYNC_A to 10L)))

            assertThat(published).hasSize(2)
            assertThat(figureOf(SYNC_A)).isEqualTo(statsOnly)

            store(storeOf(rows = mapOf(SYNC_A to 2), completions = mapOf(SYNC_A to 12L)))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(5, 6, 5, 0.5f))
            assertThat(published).hasSize(3)
        }

    @Test
    fun `test that invoke gives the stats only progress to a sync when the store holds nothing for it`() =
        runTest {
            val steps = listOf(
                0L to running(SYNC_A, 10),
                1_000L to running(SYNC_A, 10),
                2_000L to running(SYNC_A, 6),
                3_000L to suspended(SYNC_A),
                4_000L to running(SYNC_A, 6),
                5_000L to running(SYNC_A, 6),
                6_000L to running(SYNC_A, 2),
                7_000L to running(SYNC_A, 0),
            )
            val oracle = AdvanceSyncProgressEpisodeUseCase()
            var episode = SyncProgressEpisode.Initial
            val expected = steps.map { (time, sync) ->
                episode = oracle(episode, listOf(sync), time)
                episode.toProgress()
            }
            seed(storeOf())
            startRunning()
            steps.forEach { (time, sync) -> update(time, sync) }

            assertThat(published).hasSize(steps.size)
            val actuals = published.map { it.snapshot.perSync[SYNC_A] }
            actuals.zip(expected).forEach { (actual, oracleProgress) ->
                assertThat(actual?.episodeId).isEqualTo(oracleProgress.episodeId)
                assertThat(actual?.processedItems).isEqualTo(oracleProgress.processedItems)
                assertThat(actual?.pendingItems).isEqualTo(oracleProgress.pendingItems)
                assertThat(actual?.interruptedItems).isEqualTo(oracleProgress.interruptedItems)
                assertThat(actual?.remainingItems).isEqualTo(oracleProgress.remainingItems)
                assertThat(actual?.fraction).isEqualTo(oracleProgress.fraction)
            }
        }

    @Test
    fun `test that invoke keeps the ring of a frozen download within ten points of the finished count when the store reports each second`() =
        runTest {
            seed(storeOf(rows = mapOf(SYNC_A to 1_000)))
            startRunning()
            update(71_800L, running(SYNC_A, 750), running(SYNC_B, 5))
            update(75_000L, running(SYNC_A, 1_000), running(SYNC_B, 5))
            var previousFraction = 0f
            for (time in 76_000L..260_000L step 1_000L) {
                val counted = finishedBy(time - STORE_LAG)
                store(
                    storeOf(
                        rows = mapOf(SYNC_A to 1_000 - counted),
                        completions = mapOf(SYNC_A to counted.toLong()),
                    )
                )
                if (time % 10_000L == 0L) {
                    update(time, running(SYNC_A, 1_000), running(SYNC_B, 5))
                }
                val percent = (lastOf(SYNC_A)?.fraction ?: 0f) * 100
                val finishedPercent = finishedBy(time) / 10.0
                assertThat(percent.toDouble()).isAtMost(finishedPercent + 0.01)
                assertThat(percent.toDouble()).isAtLeast(finishedPercent - 10.0)
                assertThat(percent).isAtLeast(previousFraction * 100)
                previousFraction = lastOf(SYNC_A)?.fraction ?: 0f
            }

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(1_000, 1_000, 0, 1.0f))

            update(518_000L, running(SYNC_A, 2), running(SYNC_B, 5))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(1_000, 2, 2, 1.0f))

            update(519_000L, running(SYNC_A, 2, scanning = true), running(SYNC_B, 5))
            update(532_500L, running(SYNC_A, 0, scanning = true), running(SYNC_B, 5))

            assertThat(figureOf(SYNC_A)).isEqualTo(Figure(1_000, 0, 0, 1.0f))
        }

    private fun finishedBy(timeMillis: Long): Int =
        (0 until 1_000).count { k -> FIRST_FINISH + k * FINISH_SPAN / 999 <= timeMillis }

    private fun TestScope.startRunning() {
        job = backgroundScope.launch { underTest() }
        runCurrent()
    }

    private fun TestScope.update(
        timeMillis: Long,
        vararg syncs: SyncWorkState,
        generation: Long = 0L,
    ) {
        now = timeMillis
        workStates.trySend(SyncWorkStatesUpdate(generation, syncs.toList()))
        runCurrent()
    }

    private fun seed(state: SyncTransferStoreState) {
        store.value = state
    }

    private fun TestScope.store(state: SyncTransferStoreState) {
        store.value = state
        runCurrent()
    }

    private fun onReading(block: (SyncTransferStoreState) -> Unit) {
        doAnswer { invocation ->
            block(invocation.getArgument(0))
            invocation.callRealMethod()
        }.whenever(getSyncTransferStoreProgressUseCase).invoke(any())
    }

    private fun onApply(
        block: (SyncProgressEpisode, SyncTransferStoreProgress, Long?) -> Unit,
    ) {
        doAnswer { invocation ->
            block(invocation.getArgument(0), invocation.getArgument(1), invocation.getArgument(2))
            invocation.callRealMethod()
        }.whenever(applySyncTransferCompletionsUseCase).invoke(any(), any(), anyOrNull())
    }

    private fun lastOf(syncId: Long): SyncEpisodeProgress? =
        published.last().snapshot.perSync[syncId]

    private fun figureOf(syncId: Long): Figure {
        val progress = requireNotNull(lastOf(syncId))
        return Figure(
            processed = progress.processedItems,
            pending = progress.pendingItems,
            remaining = progress.remainingItems,
            fraction = progress.fraction,
        )
    }

    private fun running(syncId: Long, pending: Int, scanning: Boolean = false) = SyncWorkState(
        syncId = syncId,
        runState = SyncRunState.Running,
        isStorageOverQuota = false,
        stats = SyncStatsSample(
            isScanning = scanning,
            isSyncing = pending > 0,
            pendingUploads = 0,
            pendingDownloads = pending,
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

    private fun storeOf(
        rows: Map<Long, Int> = emptyMap(),
        completions: Map<Long, Long> = emptyMap(),
        isSeeded: Boolean = true,
    ) = SyncTransferStoreState(
        isSeeded = isSeeded,
        active = rows.flatMap { (syncId, count) ->
            (0 until count).map { index -> row((syncId * 1_000 + index).toInt(), syncId) }
        }.associateBy { it.entry.tag }.toPersistentHashMap(),
        overflow = persistentMapOf(),
        completed = persistentListOf(),
        counts = SyncTransferCounts.Empty,
        reseedRemoved = persistentSetOf(),
        completions = completions.toPersistentHashMap(),
    )

    private fun row(tag: Int, syncId: Long) = SyncTransferRow(
        entry = SyncTransferEntry(
            tag,
            SyncTransferDirection.Download,
            TransferState.STATE_ACTIVE,
            "f$tag.jpg",
            100,
            10,
            0,
            0,
            tag.toLong(),
            tag.toLong(),
            null,
            false,
            path = null,
            syncId = syncId,
        ),
        mediaType = SyncMediaType.Image,
        optimisticPause = null,
    )

    private data class Figure(
        val processed: Int,
        val pending: Int,
        val remaining: Int,
        val fraction: Float?,
    )

    private data class Published(val snapshot: SyncRunSnapshot, val generation: Long)

    private companion object {
        const val FIRST_FINISH = 75_947L
        const val FINISH_SPAN = 177_327L
        const val STORE_LAG = 3_000L
    }
}
