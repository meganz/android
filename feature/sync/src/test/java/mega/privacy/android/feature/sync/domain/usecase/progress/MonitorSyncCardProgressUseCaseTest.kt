package mega.privacy.android.feature.sync.domain.usecase.progress

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.StallIssueType
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncStatsSample
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRow
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncStalledIssuesUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorSyncPauseReasonUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorUserPausedSyncIdsUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MonitorSyncCardProgressUseCaseTest {

    private val monitorSyncRunSnapshotUseCase = mock<MonitorSyncRunSnapshotUseCase>()
    private val monitorSyncTransferStoreUseCase = mock<MonitorSyncTransferStoreUseCase>()
    private val monitorSyncTransferSpeedsUseCase = mock<MonitorSyncTransferSpeedsUseCase>()
    private val monitorSyncStalledIssuesUseCase = mock<MonitorSyncStalledIssuesUseCase>()
    private val monitorSyncPauseReasonUseCase = mock<MonitorSyncPauseReasonUseCase>()
    private val monitorUserPausedSyncIdsUseCase = mock<MonitorUserPausedSyncIdsUseCase>()

    private val throttleMillis = MonitorSyncCardProgressUseCase.THROTTLE.inWholeMilliseconds

    @BeforeEach
    fun resetMocks() {
        reset(
            monitorSyncRunSnapshotUseCase,
            monitorSyncTransferStoreUseCase,
            monitorSyncTransferSpeedsUseCase,
            monitorSyncStalledIssuesUseCase,
            monitorSyncPauseReasonUseCase,
            monitorUserPausedSyncIdsUseCase,
        )
    }

    @Test
    fun `test that invoke emits a card progress for every listed sync`() = runTest {
        stubInputs(runSnapshot = listed(running(1, pending = 5), running(2), suspended(3)))

        createUnderTest()().test {
            runCurrent()
            val cards = awaitItem()

            assertThat(cards.keys).containsExactly(1L, 2L, 3L)
            assertThat(cards.getValue(1).status).isEqualTo(SyncCardStatus.Updating)
            assertThat(cards.getValue(2).status).isEqualTo(SyncCardStatus.UpToDate)
            assertThat(cards.getValue(3).status)
                .isEqualTo(SyncCardStatus.Paused(SyncPauseCause.User))
            assertThat(cards.values.map { it.itemsLeft }).containsExactly(5, 0, 0).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke empties the map when the run snapshot returns to not seeded`() =
        runTest {
            val inputs = stubInputs(runSnapshot = listed(running(1)))

            createUnderTest()().test {
                runCurrent()
                assertThat(awaitItem().keys).containsExactly(1L)

                inputs.runSnapshot.value = SyncRunSnapshot.NotSeeded
                advanceTimeBy(throttleMillis)
                runCurrent()

                assertThat(awaitItem()).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke leaves a sync the run snapshot does not list without progress`() =
        runTest {
            stubInputs(
                runSnapshot = listed(running(1)),
                userPausedIds = setOf(99L),
                issues = listOf(issue(99)),
                store = store(
                    activeRow(1, syncId = 99, SyncTransferDirection.Upload, 100),
                    activeRow(2, syncId = null, SyncTransferDirection.Upload, 100),
                ),
            )

            createUnderTest()().test {
                runCurrent()

                assertThat(awaitItem().keys).containsExactly(1L)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke counts only the stalled issues of that sync`() = runTest {
        stubInputs(
            runSnapshot = listed(running(1), running(2), running(3, pending = 2)),
            issues = listOf(issue(1), issue(1), issue(2), issue(-1)),
        )

        createUnderTest()().test {
            runCurrent()
            val cards = awaitItem()

            assertThat(cards.getValue(1).status).isEqualTo(SyncCardStatus.CantSync(2))
            assertThat(cards.getValue(2).status).isEqualTo(SyncCardStatus.CantSync(1))
            assertThat(cards.getValue(3).status).isEqualTo(SyncCardStatus.Updating)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke reports a user pause without a folder pair change`() = runTest {
        val inputs = stubInputs(
            runSnapshot = listed(suspended(1), suspended(2)),
            pauseReason = SyncPauseReason.NoWifi,
        )
        val conditionPause = SyncCardStatus.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi))

        createUnderTest()().test {
            runCurrent()
            val first = awaitItem()
            assertThat(first.getValue(1).status).isEqualTo(conditionPause)
            assertThat(first.getValue(1).pauseAction).isEqualTo(SyncPauseAction.Pause)

            inputs.userPausedIds.value = setOf(1L)
            advanceTimeBy(throttleMillis)
            runCurrent()

            val second = awaitItem()
            assertThat(second.getValue(1).status)
                .isEqualTo(SyncCardStatus.Paused(SyncPauseCause.User))
            assertThat(second.getValue(1).pauseAction).isEqualTo(SyncPauseAction.Resume)
            assertThat(second.getValue(2).status).isEqualTo(conditionPause)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke offers resume only for a sync the user paused`() = runTest {
        stubInputs(runSnapshot = listed(suspended(1), suspended(2)), userPausedIds = setOf(1L))

        createUnderTest()().test {
            runCurrent()
            val cards = awaitItem()

            assertThat(cards.getValue(1).pauseAction).isEqualTo(SyncPauseAction.Resume)
            assertThat(cards.getValue(2).pauseAction).isEqualTo(SyncPauseAction.Pause)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke offers resume on the card of a sync stopped by an error`() = runTest {
        stubInputs(
            runSnapshot = listed(suspended(1, error = SyncError.REMOTE_NODE_MOVED_TO_RUBBISH)),
            userPausedIds = emptySet(),
        )

        createUnderTest()().test {
            runCurrent()
            val card = awaitItem().getValue(1)

            assertThat(card.status).isEqualTo(SyncCardStatus.Error)
            assertThat(card.pauseAction).isEqualTo(SyncPauseAction.Resume)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke offers pause for a user marked sync that is running`() = runTest {
        stubInputs(runSnapshot = listed(running(1, pending = 3)), userPausedIds = setOf(1L))

        createUnderTest()().test {
            runCurrent()
            val card = awaitItem().getValue(1)

            assertThat(card.status).isEqualTo(SyncCardStatus.Updating)
            assertThat(card.pauseAction).isEqualTo(SyncPauseAction.Pause)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke reports a null percent for a paused sync after a restart`() = runTest {
        stubInputs(runSnapshot = listed(suspended(1)))

        createUnderTest()().test {
            runCurrent()
            val card = awaitItem().getValue(1)

            assertThat(card.status).isEqualTo(SyncCardStatus.Paused(SyncPauseCause.User))
            assertThat(card.percent).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke keeps the percent while the sync is paused in the session`() = runTest {
        stubInputs(runSnapshot = listed(suspended(1), fractions = mapOf(1L to 0.425f)))

        createUnderTest()().test {
            runCurrent()
            val card = awaitItem().getValue(1)

            assertThat(card.status).isEqualTo(SyncCardStatus.Paused(SyncPauseCause.User))
            assertThat(card.percent).isEqualTo(42)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke reports a null percent when the sync is paused after its run finished`() =
        runTest {
            stubInputs(runSnapshot = listed(suspended(1), fractions = mapOf(1L to 1f)))

            createUnderTest()().test {
                runCurrent()
                val card = awaitItem().getValue(1)

                assertThat(card.status).isEqualTo(SyncCardStatus.Paused(SyncPauseCause.User))
                assertThat(card.percent).isNull()
                assertThat(card.itemsLeft).isEqualTo(0)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke keeps the capped percent when a full paused run still has interrupted items`() =
        runTest {
            stubInputs(
                runSnapshot = listed(
                    suspended(1),
                    fractions = mapOf(1L to 1f),
                    interrupted = mapOf(1L to 3),
                )
            )

            createUnderTest()().test {
                runCurrent()
                val card = awaitItem().getValue(1)

                assertThat(card.percent).isEqualTo(99)
                assertThat(card.itemsLeft).isEqualTo(3)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke reports the interrupted items as items left while paused`() = runTest {
        stubInputs(
            runSnapshot = listed(
                suspended(1),
                running(2, pending = 4),
                interrupted = mapOf(1L to 7, 2L to 9),
            )
        )

        createUnderTest()().test {
            runCurrent()
            val cards = awaitItem()

            assertThat(cards.getValue(1).itemsLeft).isEqualTo(7)
            assertThat(cards.getValue(2).itemsLeft).isEqualTo(4)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke reports the remaining items as items left while updating`() = runTest {
        stubInputs(
            runSnapshot = listed(
                running(1, pending = 12),
                running(2, pending = 12),
                remaining = mapOf(2L to 5),
            )
        )

        createUnderTest()().test {
            runCurrent()
            val cards = awaitItem()

            assertThat(cards.getValue(1).itemsLeft).isEqualTo(12)
            assertThat(cards.getValue(2).itemsLeft).isEqualTo(5)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke caps the percent at 99 while work remains`() = runTest {
        stubInputs(runSnapshot = listed(running(1, pending = 3), fractions = mapOf(1L to 1.0f)))

        createUnderTest()().test {
            runCurrent()
            val card = awaitItem().getValue(1)

            assertThat(card.status).isEqualTo(SyncCardStatus.Updating)
            assertThat(card.percent).isEqualTo(99)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke floors the card percent instead of rounding it`() = runTest {
        stubInputs(runSnapshot = listed(running(1, pending = 3), fractions = mapOf(1L to 0.429f)))

        createUnderTest()().test {
            runCurrent()

            assertThat(awaitItem().getValue(1).percent).isEqualTo(42)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke keeps a zero percent as zero`() = runTest {
        stubInputs(runSnapshot = listed(running(1, pending = 3), fractions = mapOf(1L to 0.0f)))

        createUnderTest()().test {
            runCurrent()

            assertThat(awaitItem().getValue(1).percent).isEqualTo(0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke reports no percent for a sync that is not updating or paused`() =
        runTest {
            stubInputs(
                runSnapshot = listed(
                    running(1, scanning = true),
                    running(2),
                    running(3, pending = 2),
                    fractions = mapOf(1L to 0.5f, 2L to 1.0f, 3L to 0.5f),
                ),
                issues = listOf(issue(3)),
            )

            createUnderTest()().test {
                runCurrent()
                val cards = awaitItem()

                assertThat(cards.getValue(1).status).isEqualTo(SyncCardStatus.Scanning)
                assertThat(cards.getValue(2).status).isEqualTo(SyncCardStatus.UpToDate)
                assertThat(cards.getValue(3).status).isEqualTo(SyncCardStatus.CantSync(1))
                assertThat(cards.values.map { it.percent }).containsExactly(null, null, null)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke sums only the active rows of that sync into its speeds`() = runTest {
        stubInputs(
            runSnapshot = listed(running(1, pending = 2), running(2, pending = 1), running(3)),
            store = store(
                activeRow(1, syncId = 1, SyncTransferDirection.Upload, 300),
                activeRow(2, syncId = 1, SyncTransferDirection.Upload, 200),
                activeRow(3, syncId = 2, SyncTransferDirection.Upload, 900),
                activeRow(4, syncId = null, SyncTransferDirection.Upload, 700),
                activeRow(5, syncId = null, SyncTransferDirection.Download, 400),
            ),
            appSpeeds = SyncTransferSpeeds(uploadSpeed = 5_000, downloadSpeed = null),
        )

        createUnderTest()().test {
            runCurrent()
            val cards = awaitItem()

            assertThat(cards.getValue(1).uploadSpeed).isEqualTo(500)
            assertThat(cards.getValue(2).uploadSpeed).isEqualTo(900)
            assertThat(cards.getValue(3).uploadSpeed).isNull()
            assertThat(cards.getValue(3).downloadSpeed).isNull()
            assertThat(cards.values.map { it.downloadSpeed }).containsExactly(null, null, null)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke waits for the first pause reason before it emits`() = runTest {
        stubInputs(runSnapshot = listed(running(1)))
        val pauseReason = MutableSharedFlow<SyncPauseReason?>(replay = 1)
        whenever(monitorSyncPauseReasonUseCase()).thenReturn(pauseReason)

        createUnderTest()().test {
            runCurrent()
            expectNoEvents()

            pauseReason.emit(null)
            runCurrent()

            assertThat(awaitItem().keys).containsExactly(1L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke emits without waiting for the stalled issue list`() = runTest {
        stubInputs(runSnapshot = listed(running(1)))
        whenever(monitorSyncStalledIssuesUseCase()).thenReturn(MutableSharedFlow())

        createUnderTest()().test {
            runCurrent()

            assertThat(awaitItem().keys).containsExactly(1L)
            assertThat(testScheduler.currentTime).isEqualTo(0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke emits the latest map at most once per throttle window`() = runTest {
        val inputs = stubInputs(runSnapshot = listed(suspended(1), suspended(2)))

        createUnderTest()().test {
            runCurrent()
            val first = awaitItem()
            assertThat(testScheduler.currentTime).isEqualTo(0)
            assertThat(first.values.map { it.pauseAction })
                .containsExactly(SyncPauseAction.Pause, SyncPauseAction.Pause)

            advanceTimeBy(50)
            inputs.userPausedIds.value = setOf(1L)
            advanceTimeBy(50)
            inputs.userPausedIds.value = setOf(1L, 2L)
            advanceTimeBy(throttleMillis - 100)
            expectNoEvents()

            runCurrent()
            val second = awaitItem()
            assertThat(testScheduler.currentTime).isEqualTo(throttleMillis)
            assertThat(second.values.map { it.pauseAction })
                .containsExactly(SyncPauseAction.Resume, SyncPauseAction.Resume)
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke does not emit an equal map twice`() = runTest {
        val inputs = stubInputs(runSnapshot = listed(running(1)))

        createUnderTest()().test {
            runCurrent()
            awaitItem()

            inputs.store.value = store(
                activeRow(1, syncId = 99, SyncTransferDirection.Upload, 100),
                activeRow(2, syncId = null, SyncTransferDirection.Download, 100),
            )
            advanceTimeBy(throttleMillis)
            runCurrent()

            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that invoke recomputes at the end of the stats cap of a running sync without stats`() =
        runTest {
            advanceTimeBy(1_500)
            stubInputs(runSnapshot = listed(running(1, hasStats = false, since = 1_234)))

            createUnderTest()().test {
                runCurrent()
                assertThat(awaitItem().getValue(1).status).isEqualTo(SyncCardStatus.Scanning)
                assertThat(testScheduler.currentTime).isEqualTo(1_500)

                advanceTimeBy(11_233 - 1_500)
                runCurrent()
                expectNoEvents()

                advanceTimeBy(1)
                runCurrent()
                assertThat(awaitItem().getValue(1).status).isEqualTo(SyncCardStatus.UpToDate)
                assertThat(testScheduler.currentTime).isEqualTo(11_234)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that invoke replaces the scheduled recompute when a new input arrives`() = runTest {
        val inputs = stubInputs(runSnapshot = listed(running(1, hasStats = false, since = 0)))

        createUnderTest()().test {
            runCurrent()
            assertThat(awaitItem().getValue(1).status).isEqualTo(SyncCardStatus.Scanning)

            advanceTimeBy(5_000)
            inputs.runSnapshot.value = listed(running(1, pending = 3))
            runCurrent()
            assertThat(awaitItem().getValue(1).status).isEqualTo(SyncCardStatus.Updating)

            advanceTimeBy(6_000)
            runCurrent()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun TestScope.createUnderTest() = MonitorSyncCardProgressUseCase(
        monitorSyncRunSnapshotUseCase = monitorSyncRunSnapshotUseCase,
        monitorSyncTransferStoreUseCase = monitorSyncTransferStoreUseCase,
        monitorSyncTransferSpeedsUseCase = monitorSyncTransferSpeedsUseCase,
        monitorSyncStalledIssuesUseCase = monitorSyncStalledIssuesUseCase,
        monitorSyncPauseReasonUseCase = monitorSyncPauseReasonUseCase,
        monitorUserPausedSyncIdsUseCase = monitorUserPausedSyncIdsUseCase,
        getSyncCardStatusUseCase = GetSyncCardStatusUseCase(GetSyncProgressPhaseUseCase()),
        getSyncCardSpeedsUseCase = GetSyncCardSpeedsUseCase(),
        getSyncPauseActionUseCase = GetSyncPauseActionUseCase(),
        currentTimeProvider = { testScheduler.currentTime },
        defaultDispatcher = StandardTestDispatcher(testScheduler),
    )

    private fun stubInputs(
        runSnapshot: SyncRunSnapshot,
        store: SyncTransferStoreState = store(),
        appSpeeds: SyncTransferSpeeds =
            SyncTransferSpeeds(uploadSpeed = null, downloadSpeed = null),
        userPausedIds: Set<Long> = emptySet(),
        pauseReason: SyncPauseReason? = null,
        issues: List<StalledIssue> = emptyList(),
    ): Inputs {
        val inputs = Inputs(
            runSnapshot = MutableStateFlow(runSnapshot),
            store = MutableStateFlow(store),
            appSpeeds = MutableStateFlow(appSpeeds),
            userPausedIds = MutableStateFlow(userPausedIds),
            pauseReason = MutableStateFlow(pauseReason),
            issues = MutableStateFlow(issues),
        )
        whenever(monitorSyncRunSnapshotUseCase()).thenReturn(inputs.runSnapshot)
        whenever(monitorSyncTransferStoreUseCase()).thenReturn(inputs.store)
        whenever(monitorSyncTransferSpeedsUseCase()).thenReturn(inputs.appSpeeds)
        whenever(monitorUserPausedSyncIdsUseCase()).thenReturn(inputs.userPausedIds)
        whenever(monitorSyncPauseReasonUseCase()).thenReturn(inputs.pauseReason)
        whenever(monitorSyncStalledIssuesUseCase()).thenReturn(inputs.issues)
        return inputs
    }

    private class Inputs(
        val runSnapshot: MutableStateFlow<SyncRunSnapshot>,
        val store: MutableStateFlow<SyncTransferStoreState>,
        val appSpeeds: MutableStateFlow<SyncTransferSpeeds>,
        val userPausedIds: MutableStateFlow<Set<Long>>,
        val pauseReason: MutableStateFlow<SyncPauseReason?>,
        val issues: MutableStateFlow<List<StalledIssue>>,
    )

    private fun running(
        id: Long,
        pending: Int = 0,
        scanning: Boolean = false,
        since: Long = 0L,
        hasStats: Boolean = true,
    ) = SyncWorkState(
        syncId = id,
        runState = SyncRunState.Running,
        isStorageOverQuota = false,
        stats = if (hasStats) SyncStatsSample(scanning, false, pending, 0) else null,
        runningSinceMillis = since,
    )

    private fun suspended(id: Long, overQuota: Boolean = false, error: SyncError? = null) =
        SyncWorkState(
            syncId = id,
            runState = SyncRunState.Suspended,
            isStorageOverQuota = overQuota,
            stats = null,
            runningSinceMillis = null,
            error = error,
        )

    private fun listed(
        vararg syncs: SyncWorkState,
        fractions: Map<Long, Float> = emptyMap(),
        interrupted: Map<Long, Int> = emptyMap(),
        remaining: Map<Long, Int> = emptyMap(),
    ) = SyncRunSnapshot(
        isSeeded = true,
        syncs = syncs.toList(),
        progress = SyncEpisodeProgress.None,
        perSync = syncs.associate { sync ->
            val pending = sync.stats?.pendingItems ?: 0
            sync.syncId to SyncEpisodeProgress(
                episodeId = 1,
                processedItems = 0,
                pendingItems = pending,
                interruptedItems = interrupted[sync.syncId] ?: 0,
                fraction = fractions[sync.syncId],
                remainingItems = remaining[sync.syncId] ?: pending,
            )
        }.toPersistentMap(),
    )

    private fun activeRow(
        tag: Int,
        syncId: Long?,
        direction: SyncTransferDirection,
        speed: Long,
    ) = SyncTransferRow(
        entry = SyncTransferEntry(
            tag = tag,
            direction = direction,
            state = TransferState.STATE_ACTIVE,
            fileName = "file$tag.jpg",
            totalBytes = 100,
            transferredBytes = 10,
            speed = speed,
            meanSpeed = 0,
            priority = tag.toLong(),
            notificationNumber = tag.toLong(),
            lastError = null,
            isForeignOverQuota = false,
            path = null,
            syncId = syncId,
        ),
        mediaType = SyncMediaType.Image,
        optimisticPause = null,
    )

    private fun store(vararg rows: SyncTransferRow) = SyncTransferStoreState.NotSeeded.copy(
        isSeeded = true,
        active = rows.associateBy { it.entry.tag }.toPersistentMap(),
    )

    private var issueIndex = 0

    private fun issue(syncId: Long) = StalledIssue(
        id = "issue-${issueIndex++}",
        syncId = syncId,
        nodeIds = listOf(NodeId(syncId)),
        localPaths = listOf("/sync$syncId/file.txt"),
        issueType = StallIssueType.UploadIssue,
        conflictName = "conflict",
        nodeNames = listOf("file.txt"),
    )
}
