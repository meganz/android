package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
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
internal class ApplySyncTransferStoreInputUseCaseCompletionsTest {
    private lateinit var underTest: ApplySyncTransferStoreInputUseCase

    private val getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>()

    private val rootA = SyncRoot(7L, "/sync/a")
    private val rootB = SyncRoot(8L, "/sync/b")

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
        whenever(getFileTypeInfoByNameUseCase(any(), any())).thenReturn(
            StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg")
        )
    }

    @Test
    fun `test that invoke counts the completion of a tracked row for the sync that holds its path`() {
        val state = rooted(rootA).applyAll(
            seed(entry(1), entry(2)),
            batch(finish(1, n = 3L, path = "/sync/a/f1.jpg")),
        )

        assertThat(state.completions).containsExactly(7L, 1L)
        assertThat(state.completed.single { it.entry.tag == 1 }.entry.syncId).isEqualTo(7L)
        assertThat(state.active.keys).containsExactly(2)
    }

    @Test
    fun `test that invoke counts the completion of a row that starts and finishes in one batch for its sync`() {
        val state = rooted(rootA).applyAll(
            seed(entry(1)),
            batch(finish(2, n = 4L, path = "/sync/a/f2.jpg", startN = 3L)),
        )

        assertThat(state.completions).containsExactly(7L, 1L)
        assertThat(state.completed.map { it.entry.tag }).containsExactly(2)
    }

    @Test
    fun `test that invoke counts the completion of an overflow row for the sync that holds its path`() {
        val parked = rooted(rootA).applyAll(seed(entry(1), entry(2)), trackedLimit = 1)
        assertThat(parked.overflow.keys).containsExactly(2)

        val state = parked.applyAll(batch(finish(2, n = 3L, path = "/sync/a/f2.jpg")), trackedLimit = 1)

        assertThat(state.overflow).isEmpty()
        assertThat(state.completions).containsExactly(7L, 1L)
    }

    @Test
    fun `test that invoke counts a completion for the sync of the stored row when the finish path matches no root`() {
        val seeded = rooted(rootA).applyAll(seed(entry(1, path = "/sync/a/f1.jpg")))
        assertThat(seeded.active.getValue(1).entry.syncId).isEqualTo(7L)

        val state = seeded.applyAll(batch(finish(1, n = 2L, path = "/elsewhere/f1.jpg")))

        assertThat(state.completions).containsExactly(7L, 1L)
    }

    @Test
    fun `test that invoke counts the completions of two syncs separately`() {
        val first = rooted(rootA, rootB).applyAll(
            seed(entry(1), entry(2), entry(3), entry(4)),
            batch(
                finish(1, n = 5L, path = "/sync/a/f1.jpg"),
                finish(2, n = 6L, path = "/sync/b/f2.jpg"),
                finish(3, n = 7L, path = "/sync/a/f3.jpg"),
            ),
        )
        assertThat(first.completions).containsExactly(7L, 2L, 8L, 1L)

        val second = first.applyAll(batch(finish(4, n = 8L, path = "/sync/b/f4.jpg")))

        assertThat(second.completions).containsExactly(7L, 2L, 8L, 2L)
    }

    @Test
    fun `test that invoke does not count a completion that no root attributes`() {
        val state = rooted(rootA).applyAll(
            seed(entry(1)),
            batch(finish(1, n = 2L, path = "/other/f1.jpg")),
        )

        assertThat(state.completions).isEmpty()
        assertThat(state.completed.single().entry.syncId).isNull()
    }

    @Test
    fun `test that invoke does not count a completed row that the roots attribute afterwards`() {
        val state = SyncTransferStoreState.NotSeeded.applyAll(
            seed(entry(1)),
            batch(finish(1, n = 2L, path = "/sync/a/f1.jpg")),
            setRoots(rootA),
        )

        assertThat(state.completed.single().entry.syncId).isEqualTo(7L)
        assertThat(state.completions).isEmpty()
    }

    @Test
    fun `test that invoke does not count a transfer that is completing, failed or cancelled`() {
        val events = mapOf(
            TransferState.STATE_COMPLETING to
                update(entry(1, TransferState.STATE_COMPLETING, n = 2L, path = "/sync/a/f1.jpg")),
            TransferState.STATE_FAILED to
                finish(1, n = 2L, path = "/sync/a/f1.jpg", state = TransferState.STATE_FAILED),
            TransferState.STATE_CANCELLED to
                finish(1, n = 2L, path = "/sync/a/f1.jpg", state = TransferState.STATE_CANCELLED),
        )

        events.forEach { (state, event) ->
            val folded = rooted(rootA).applyAll(seed(entry(1)), batch(event))

            assertWithMessage(state.name).that(folded.completions).isEmpty()
        }
    }

    @Test
    fun `test that invoke keeps the completions when completed rows are cleared`() {
        val finished = rooted(rootA).applyAll(
            seed(entry(1), entry(2), entry(3)),
            batch(
                finish(1, n = 4L, path = "/sync/a/f1.jpg"),
                finish(2, n = 5L, path = "/sync/a/f2.jpg"),
            ),
        )
        assertThat(finished.completions).containsExactly(7L, 2L)

        val clearedByTag = finished.applyAll(SyncTransferStoreInput.ClearCompleted(setOf(1)))
        assertThat(clearedByTag.completions).containsExactly(7L, 2L)

        val clearedAll = clearedByTag.applyAll(SyncTransferStoreInput.ClearAllCompleted)
        assertThat(clearedAll.completions).containsExactly(7L, 2L)
        assertThat(clearedAll.completed).isEmpty()
    }

    @Test
    fun `test that invoke keeps the completions on a reseed`() {
        val finished = rooted(rootA).applyAll(
            seed(entry(1), entry(2)),
            batch(finish(1, n = 3L, path = "/sync/a/f1.jpg")),
        )
        assertThat(finished.completions).containsExactly(7L, 1L)
        assertThat(finished.completed.map { it.entry.tag }).containsExactly(1)

        val reseeded = finished.applyAll(reseed(5L))
        assertThat(reseeded.completions).containsExactly(7L, 1L)
        assertThat(reseeded.completed.map { it.entry.tag }).containsExactly(1)

        val seededAgain = reseeded.applyAll(seed(entry(3, n = 6L)))
        assertThat(seededAgain.completions).containsExactly(7L, 1L)
        assertThat(seededAgain.completed.map { it.entry.tag }).containsExactly(1)
    }

    @Test
    fun `test that invoke keeps the completions when a later input finishes nothing`() {
        val finished = rooted(rootA).applyAll(
            seed(entry(1), entry(2), entry(3)),
            batch(finish(1, n = 4L, path = "/sync/a/f1.jpg")),
        )
        assertThat(finished.completions).containsExactly(7L, 1L)

        val updated = finished.applyAll(batch(update(entry(2, TransferState.STATE_ACTIVE, n = 5L))))
        assertThat(updated.completions).isSameInstanceAs(finished.completions)

        val paused = updated.applyAll(setPause(true, 3))
        assertThat(paused.completions).isSameInstanceAs(finished.completions)

        val rerooted = paused.applyAll(setRoots(rootA, rootB))
        assertThat(rerooted.completions).isSameInstanceAs(finished.completions)
    }

    private fun SyncTransferStoreState.applyAll(
        vararg inputs: SyncTransferStoreInput,
        now: Long = 0L,
        trackedLimit: Int = SyncTransferStore.TRACKED_ROW_LIMIT,
        completedLimit: Int = SyncTransferStore.COMPLETED_ROW_LIMIT,
    ): SyncTransferStoreState = inputs.fold(this) { current, input ->
        underTest(current, input, now, trackedLimit, completedLimit)
    }

    private fun rooted(vararg roots: SyncRoot): SyncTransferStoreState =
        SyncTransferStoreState.NotSeeded.applyAll(setRoots(*roots))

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

    private fun seed(vararg entries: SyncTransferEntry): SyncTransferStoreInput =
        SyncTransferStoreInput.Feed(SyncTransferUpdate.Seed(entries.toList()))

    private fun update(entry: SyncTransferEntry, startN: Long? = null): SyncTransferEvent =
        SyncTransferEvent(SyncTransferEventType.Update, entry, startN)

    private fun finish(
        tag: Int,
        n: Long,
        path: String,
        state: TransferState = TransferState.STATE_COMPLETED,
        startN: Long? = null,
    ): SyncTransferEvent = SyncTransferEvent(
        SyncTransferEventType.Finish,
        entry(tag, state, n, path).copy(transferredBytes = 100L),
        startN,
    )

    private fun batch(vararg events: SyncTransferEvent): SyncTransferStoreInput =
        SyncTransferStoreInput.Feed(SyncTransferUpdate.Batch(events.toList()))

    private fun reseed(watermark: Long, vararg entries: SyncTransferEntry): SyncTransferStoreInput =
        SyncTransferStoreInput.Feed(SyncTransferUpdate.Reseed(entries.toList(), watermark))

    private fun setPause(isPaused: Boolean, vararg tags: Int): SyncTransferStoreInput =
        SyncTransferStoreInput.SetOptimisticPause(tags.toSet(), isPaused)

    private fun setRoots(vararg roots: SyncRoot): SyncTransferStoreInput =
        SyncTransferStoreInput.SetSyncRoots(roots.toList())
}
