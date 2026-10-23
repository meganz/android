package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.UnknownFileTypeInfo
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRoot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEvent
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEventType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStore
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreInput
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferTally
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferUpdate
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ApplySyncTransferStoreInputUseCaseAttributionTest {
    private lateinit var underTest: ApplySyncTransferStoreInputUseCase

    private val getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>()

    @BeforeAll
    fun setUp() {
        val mergeSyncTransferRowUseCase = MergeSyncTransferRowUseCase()
        underTest = ApplySyncTransferStoreInputUseCase(
            getSyncMediaTypeUseCase = GetSyncMediaTypeUseCase(getFileTypeInfoByNameUseCase),
            placeSyncTransferUseCase = PlaceSyncTransferUseCase(),
            orderSyncTransferSeedUseCase = OrderSyncTransferSeedUseCase(),
            decideSyncTransferEventUseCase = DecideSyncTransferEventUseCase(mergeSyncTransferRowUseCase),
            decideSyncReseedEntryUseCase = DecideSyncReseedEntryUseCase(mergeSyncTransferRowUseCase),
            decideSyncStaleTrackedRowUseCase = DecideSyncStaleTrackedRowUseCase(),
            decideOptimisticPauseUseCase = DecideOptimisticPauseUseCase(),
            planSyncTransferClearUseCase = PlanSyncTransferClearUseCase(),
            settleSyncTransferCompletionsUseCase =
                SettleSyncTransferCompletionsUseCase(ApplySyncTransferCountersUseCase()),
            resolveSyncTransferSyncUseCase = ResolveSyncTransferSyncUseCase(),
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getFileTypeInfoByNameUseCase)
        whenever(getFileTypeInfoByNameUseCase(any(), any()))
            .thenReturn(UnknownFileTypeInfo(mimeType = "application/octet-stream", extension = ""))
    }

    @Test
    fun `test that invoke attributes a row admitted by a start event to the sync whose root holds its path`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            batch(start(entry(1, path = PATH_A))),
        )

        val row = state.active.getValue(1).entry
        assertThat(row.syncId).isEqualTo(11L)
        assertThat(row.path).isNull()
        assertThat(state.counts.lifetimeUploads).isEqualTo(SyncTransferTally(total = 1, pending = 1))
    }

    @Test
    fun `test that invoke attributes the seed rows when the roots arrived before the first seed`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1, path = PATH_A), entry(2, path = PATH_B)),
        )

        assertThat(state.active.getValue(1).entry.syncId).isEqualTo(11L)
        assertThat(state.active.getValue(2).entry.syncId).isEqualTo(22L)
        assertThat(state.syncRoots).containsExactlyElementsIn(AB).inOrder()
    }

    @Test
    fun `test that invoke drops the path of an attributed active row and keeps its location`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1, path = PATH_A).copy(location = "photos")),
        )

        val row = state.active.getValue(1).entry
        assertThat(row.syncId).isEqualTo(11L)
        assertThat(row.path).isNull()
        assertThat(row.location).isEqualTo("photos")
    }

    @Test
    fun `test that invoke keeps the path of a row that no root holds`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(setRoots(*AB), seed(entry(1, path = OTHER)))

        val row = state.active.getValue(1).entry
        assertThat(row.syncId).isNull()
        assertThat(row.path).isEqualTo(OTHER)
    }

    @Test
    fun `test that invoke keeps the path of a row while no roots are known`() {
        val row = seeded(entry(1, path = PATH_A)).active.getValue(1).entry

        assertThat(row.syncId).isNull()
        assertThat(row.path).isEqualTo(PATH_A)
    }

    @Test
    fun `test that invoke keeps a row promoted from overflow unattributed`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1), entry(2)),
            batch(update(entry(2, TransferState.STATE_ACTIVE, n = 2L))),
            trackedLimit = 1,
        )

        assertThat(state.active).containsKey(2)
        assertThat(state.overflow).isEmpty()
        assertThat(state.active.getValue(2).entry.syncId).isNull()
        assertThat(state.active.getValue(2).entry.path).isNull()
    }

    @Test
    fun `test that invoke attributes a row promoted from overflow when the promoting event carries its path`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1), entry(2)),
            batch(update(entry(2, TransferState.STATE_ACTIVE, n = 2L, path = PATH_B))),
            trackedLimit = 1,
        )

        assertThat(state.overflow).isEmpty()
        assertThat(state.active.getValue(2).entry.syncId).isEqualTo(22L)
        assertThat(state.active.getValue(2).entry.path).isNull()
    }

    @Test
    fun `test that invoke keeps the attribution when an update without a path merges into the row`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1, path = PATH_A)),
            batch(update(entry(1, TransferState.STATE_ACTIVE, n = 2L))),
        )

        val row = state.active.getValue(1).entry
        assertThat(row.state).isEqualTo(TransferState.STATE_ACTIVE)
        assertThat(row.syncId).isEqualTo(11L)
        assertThat(row.path).isNull()
    }

    @Test
    fun `test that invoke attributes an unattributed row when a merged update carries its path`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1)),
            batch(update(entry(1, TransferState.STATE_ACTIVE, n = 2L, path = PATH_B))),
        )

        val row = state.active.getValue(1).entry
        assertThat(row.syncId).isEqualTo(22L)
        assertThat(row.path).isNull()
    }

    @Test
    fun `test that invoke attributes a row whose path survived a merge when the roots arrive later`() {
        val merged = seeded(entry(1, path = PATH_A)).applyAll(
            batch(update(entry(1, TransferState.STATE_ACTIVE, n = 2L))),
        )

        val attributed = merged.applyAll(setRoots(*AB))

        assertThat(merged.active.getValue(1).entry.path).isEqualTo(PATH_A)
        assertThat(attributed.active.getValue(1).entry.syncId).isEqualTo(11L)
        assertThat(attributed.active.getValue(1).entry.path).isNull()
    }

    @Test
    fun `test that invoke attributes an unattributed row that a reseed merges with a path`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1, n = 7L)),
            reseed(100L, entry(1, TransferState.STATE_ACTIVE, n = 9L, path = PATH_A)),
        )

        val row = state.active.getValue(1).entry
        assertThat(row.syncId).isEqualTo(11L)
        assertThat(row.path).isNull()
    }

    @Test
    fun `test that invoke keeps the sync of an attributed row that a reseed merges and drops the reseed path`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1, n = 7L, path = PATH_A)),
            reseed(100L, entry(1, TransferState.STATE_ACTIVE, n = 9L, path = PATH_A)),
        )

        val row = state.active.getValue(1).entry
        assertThat(row.syncId).isEqualTo(11L)
        assertThat(row.path).isNull()
        assertThat(row.state).isEqualTo(TransferState.STATE_ACTIVE)
    }

    @Test
    fun `test that invoke attributes a completed row from its finish path and keeps the path`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1)),
            batch(finish(entry(1, TransferState.STATE_COMPLETED, n = 2L, path = PATH_B).copy(location = "photos"))),
        )

        val completed = state.completed.single().entry
        assertThat(completed.syncId).isEqualTo(22L)
        assertThat(completed.path).isEqualTo(PATH_B)
        assertThat(completed.location).isEqualTo("photos")
    }

    @Test
    fun `test that invoke keeps the sync of the stored row when the finish path resolves to another sync`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1, path = PATH_A)),
            batch(finish(entry(1, TransferState.STATE_COMPLETED, n = 2L, path = PATH_B))),
        )

        val completed = state.completed.single().entry
        assertThat(completed.syncId).isEqualTo(11L)
        assertThat(completed.path).isEqualTo(PATH_B)
    }

    @Test
    fun `test that invoke keeps the path of a completed row that no root holds`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1)),
            batch(finish(entry(1, TransferState.STATE_COMPLETED, n = 2L, path = OTHER))),
        )

        val completed = state.completed.single().entry
        assertThat(completed.syncId).isNull()
        assertThat(completed.path).isEqualTo(OTHER)
    }

    @Test
    fun `test that invoke attributes the completion of an overflow row from its finish path`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1), entry(2)),
            batch(finish(entry(2, TransferState.STATE_COMPLETED, n = 2L, path = PATH_A))),
            trackedLimit = 1,
        )

        val completed = state.completed.single().entry
        assertThat(completed.tag).isEqualTo(2)
        assertThat(completed.syncId).isEqualTo(11L)
        assertThat(completed.path).isEqualTo(PATH_A)
    }

    @Test
    fun `test that invoke attributes a row that starts and finishes in one batch from its finish path`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            batch(finish(entry(1, TransferState.STATE_COMPLETED, n = 3L, path = PATH_B), startN = 1L)),
        )

        val completed = state.completed.single().entry
        assertThat(completed.syncId).isEqualTo(22L)
        assertThat(completed.path).isEqualTo(PATH_B)
    }

    @Test
    fun `test that invoke stores the roots on a state that is not seeded yet`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(setRoots(*AB))

        assertThat(state.isSeeded).isFalse()
        assertThat(state.syncRoots).containsExactlyElementsIn(AB).inOrder()
        assertThat(state.active).isEmpty()
        assertThat(state.counts).isEqualTo(SyncTransferStoreState.NotSeeded.counts)
    }

    @Test
    fun `test that invoke attributes the active rows that kept a path when the roots arrive`() {
        val before = seeded(
            entry(1, path = PATH_A),
            entry(2, path = PATH_B),
            entry(3, path = OTHER),
            entry(4),
        )

        val after = before.applyAll(setRoots(*AB))

        assertThat(after.active.getValue(1).entry.syncId).isEqualTo(11L)
        assertThat(after.active.getValue(1).entry.path).isNull()
        assertThat(after.active.getValue(2).entry.syncId).isEqualTo(22L)
        assertThat(after.active.getValue(2).entry.path).isNull()
        assertThat(after.active.getValue(3).entry.syncId).isNull()
        assertThat(after.active.getValue(3).entry.path).isEqualTo(OTHER)
        assertThat(after.active.getValue(4).entry.syncId).isNull()
        assertThat(after.active.getValue(4).entry.path).isNull()
        assertThat(after.counts).isEqualTo(before.counts)
    }

    @Test
    fun `test that invoke attributes the completed rows that wait for a root and keeps their path when the roots arrive`() {
        val before = seeded(entry(1)).applyAll(
            batch(finish(entry(1, TransferState.STATE_COMPLETED, n = 2L, path = PATH_A))),
            now = 1_000L,
        )

        val after = before.applyAll(setRoots(*AB), now = 2_000L)

        val completed = after.completed.single()
        assertThat(before.completed.single().entry.syncId).isNull()
        assertThat(completed.entry.syncId).isEqualTo(11L)
        assertThat(completed.entry.path).isEqualTo(PATH_A)
        assertThat(completed.finishedAtMillis).isEqualTo(before.completed.single().finishedAtMillis)
        assertThat(after.counts).isEqualTo(before.counts)
    }

    @Test
    fun `test that invoke keeps the sync of attributed rows when the roots change afterwards`() {
        val before = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1, path = PATH_A), entry(2, path = PATH_B)),
            batch(finish(entry(2, TransferState.STATE_COMPLETED, n = 2L, path = PATH_A))),
        )
        val newRoot = SyncRoot(33L, ROOT_A)

        val after = before.applyAll(setRoots(newRoot))

        assertThat(after.active.getValue(1).entry.syncId).isEqualTo(11L)
        assertThat(after.completed.single().entry.syncId).isEqualTo(22L)
        assertThat(after.syncRoots).containsExactly(newRoot)
    }

    @Test
    fun `test that invoke keeps the roots when a feed input follows`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(),
            batch(start(entry(5, path = PATH_B))),
        )

        assertThat(state.syncRoots).containsExactlyElementsIn(AB).inOrder()
        assertThat(state.active.getValue(5).entry.syncId).isEqualTo(22L)
    }

    @Test
    fun `test that invoke keeps the roots when the completed rows are cleared`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1)),
            batch(finish(entry(1, TransferState.STATE_COMPLETED, n = 2L, path = PATH_A))),
            SyncTransferStoreInput.ClearAllCompleted,
        )

        assertThat(state.syncRoots).containsExactlyElementsIn(AB).inOrder()
        assertThat(state.completed).isEmpty()
    }

    @Test
    fun `test that invoke returns an equal state when the roots do not change`() {
        val before = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1, path = PATH_A), entry(2)),
            batch(finish(entry(2, TransferState.STATE_COMPLETED, n = 2L, path = PATH_B))),
        )

        val after = before.applyAll(setRoots(*AB))

        assertThat(after).isEqualTo(before)
        assertThat(after.active).isSameInstanceAs(before.active)
        assertThat(after.completed).isSameInstanceAs(before.completed)
        assertThat(after.syncRoots).isSameInstanceAs(before.syncRoots)
    }

    @Test
    fun `test that invoke keeps the same collections when the roots change and no row resolves`() {
        val before = seeded(entry(1, path = OTHER), entry(2)).applyAll(
            batch(finish(entry(2, TransferState.STATE_COMPLETED, n = 2L, path = OTHER))),
        )

        val after = before.applyAll(setRoots(*AB))

        assertThat(after.active).isSameInstanceAs(before.active)
        assertThat(after.completed).isSameInstanceAs(before.completed)
        assertThat(after.syncRoots).containsExactlyElementsIn(AB).inOrder()
    }

    @Test
    fun `test that invoke attributes no row to a root that is blank or only a slash`() {
        val before = seeded(entry(1, path = PATH_A))

        val after = before.applyAll(setRoots(SyncRoot(5L, ""), SyncRoot(6L, "   "), SyncRoot(7L, "/")))

        val row = after.active.getValue(1).entry
        assertThat(row.syncId).isNull()
        assertThat(row.path).isEqualTo(PATH_A)
        assertThat(after.active).isSameInstanceAs(before.active)
    }

    @Test
    fun `test that invoke keeps the handles of the finish entry on a completed row`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1, path = PATH_A)),
            batch(finish(finishEntry(1, n = 2L, path = PATH_A))),
        )

        val completed = state.completed.single().entry
        assertThat(completed.nodeHandle).isEqualTo(NODE)
        assertThat(completed.parentHandle).isEqualTo(PARENT)
        assertThat(completed.path).isEqualTo(PATH_A)
        assertThat(completed.syncId).isEqualTo(11L)
    }

    @Test
    fun `test that invoke keeps the handles of a row that starts and finishes in one batch`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            batch(finish(finishEntry(1, n = 3L, path = PATH_B), startN = 1L)),
        )

        val completed = state.completed.single().entry
        assertThat(completed.nodeHandle).isEqualTo(NODE)
        assertThat(completed.parentHandle).isEqualTo(PARENT)
        assertThat(completed.path).isEqualTo(PATH_B)
        assertThat(completed.syncId).isEqualTo(22L)
    }

    @Test
    fun `test that invoke keeps the handles of the completion of an overflow row`() {
        val seeded = SyncTransferStoreState.NotSeeded.applyAll(
            setRoots(*AB),
            seed(entry(1), entry(2)),
            trackedLimit = 1,
        )
        assertThat(seeded.overflow).containsKey(2)
        assertThat(seeded.active).doesNotContainKey(2)

        val state = seeded.applyAll(
            batch(finish(finishEntry(2, n = 2L, path = PATH_A))),
            trackedLimit = 1,
        )

        val completed = state.completed.single().entry
        assertThat(completed.tag).isEqualTo(2)
        assertThat(completed.nodeHandle).isEqualTo(NODE)
        assertThat(completed.parentHandle).isEqualTo(PARENT)
        assertThat(completed.path).isEqualTo(PATH_A)
        assertThat(completed.syncId).isEqualTo(11L)
    }

    @Test
    fun `test that invoke keeps the handles and the path of a completed row when the roots arrive later`() {
        val before = seeded(entry(1)).applyAll(
            batch(finish(finishEntry(1, n = 2L, path = PATH_A))),
        )

        val after = before.applyAll(setRoots(*AB))

        val waiting = before.completed.single().entry
        assertThat(waiting.syncId).isNull()
        assertThat(waiting.path).isEqualTo(PATH_A)
        val completed = after.completed.single().entry
        assertThat(completed.syncId).isEqualTo(11L)
        assertThat(completed.path).isEqualTo(PATH_A)
        assertThat(completed.nodeHandle).isEqualTo(NODE)
        assertThat(completed.parentHandle).isEqualTo(PARENT)
    }

    private fun SyncTransferStoreState.applyAll(
        vararg inputs: SyncTransferStoreInput,
        now: Long = 0L,
        trackedLimit: Int = SyncTransferStore.TRACKED_ROW_LIMIT,
        completedLimit: Int = SyncTransferStore.COMPLETED_ROW_LIMIT,
    ): SyncTransferStoreState = inputs.fold(this) { current, input ->
        underTest(current, input, now, trackedLimit, completedLimit)
    }

    private fun seeded(vararg entries: SyncTransferEntry): SyncTransferStoreState =
        SyncTransferStoreState.NotSeeded.applyAll(seed(*entries))

    private fun start(entry: SyncTransferEntry, startN: Long? = null): SyncTransferEvent =
        SyncTransferEvent(SyncTransferEventType.Start, entry, startN)

    private fun update(entry: SyncTransferEntry, startN: Long? = null): SyncTransferEvent =
        SyncTransferEvent(SyncTransferEventType.Update, entry, startN)

    // Keeps the entry's own path, so a test controls the finish path.
    private fun finish(entry: SyncTransferEntry, startN: Long? = null): SyncTransferEvent =
        SyncTransferEvent(SyncTransferEventType.Finish, entry, startN)

    private fun batch(vararg events: SyncTransferEvent): SyncTransferStoreInput =
        SyncTransferStoreInput.Feed(SyncTransferUpdate.Batch(events.toList()))

    private fun seed(vararg entries: SyncTransferEntry): SyncTransferStoreInput =
        SyncTransferStoreInput.Feed(SyncTransferUpdate.Seed(entries.toList()))

    private fun reseed(watermark: Long, vararg entries: SyncTransferEntry): SyncTransferStoreInput =
        SyncTransferStoreInput.Feed(SyncTransferUpdate.Reseed(entries.toList(), watermark))

    private fun setRoots(vararg roots: SyncRoot): SyncTransferStoreInput =
        SyncTransferStoreInput.SetSyncRoots(roots.toList())

    private fun entry(
        tag: Int,
        state: TransferState = TransferState.STATE_QUEUED,
        n: Long = 1L,
        path: String? = null,
    ): SyncTransferEntry = SyncTransferEntry(
        tag = tag,
        direction = SyncTransferDirection.Upload,
        state = state,
        fileName = "f$tag.jpg",
        totalBytes = 100L,
        transferredBytes = 0L,
        speed = 0L,
        meanSpeed = 0L,
        priority = tag.toLong(),
        notificationNumber = n,
        lastError = null,
        isForeignOverQuota = false,
        path = path,
    )

    private fun finishEntry(tag: Int, n: Long, path: String): SyncTransferEntry =
        entry(tag, TransferState.STATE_COMPLETED, n = n, path = path)
            .copy(nodeHandle = NODE, parentHandle = PARENT)

    private companion object {
        const val NODE = 1_001L
        const val PARENT = 2_002L
        const val ROOT_A = "/storage/emulated/0/SyncA"
        const val ROOT_B = "/storage/emulated/0/SyncB"
        const val PATH_A = "$ROOT_A/photos/a.jpg"
        const val PATH_B = "$ROOT_B/b.jpg"
        const val OTHER = "/storage/emulated/0/Other/o.jpg"
        val AB = arrayOf(SyncRoot(11L, ROOT_A), SyncRoot(22L, ROOT_B))
    }
}
