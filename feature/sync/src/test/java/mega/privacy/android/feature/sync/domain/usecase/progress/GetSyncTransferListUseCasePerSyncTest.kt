package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentHashSetOf
import kotlinx.collections.immutable.toPersistentHashMap
import kotlinx.collections.immutable.toPersistentList
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedTransfer
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilterCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferOverflowEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRow
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowContext
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferTally
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetSyncTransferListUseCasePerSyncTest {

    private val isSyncTransferSearchMatchUseCase = IsSyncTransferSearchMatchUseCase()

    private lateinit var underTest: GetSyncTransferListUseCase

    @BeforeAll
    fun setUp() {
        underTest = GetSyncTransferListUseCase(
            getSyncTransferRowStateUseCase = GetSyncTransferRowStateUseCase(),
            getSyncTransferFilterCountsUseCase =
                GetSyncTransferFilterCountsUseCase(isSyncTransferSearchMatchUseCase),
            isSyncTransferSearchMatchUseCase = isSyncTransferSearchMatchUseCase,
        )
    }

    @Test
    fun `test that invoke narrows the active rows to the given sync`() {
        val state = storeState(
            active = listOf(row(1, 1L), row(2, 2L), row(3, 1L), row(4, null)),
        )

        val actual = invokeList(state, SyncTransferFilter.Pending, 1L)

        assertThat(actual.tags).containsExactly(1, 3).inOrder()
        assertThat(actual.totalCount).isEqualTo(2)
    }

    @Test
    fun `test that invoke narrows the completed rows to the given sync`() {
        val state = storeState(
            completed = listOf(
                finished(1, 1L, finishedAt = 3_000),
                finished(2, 2L, finishedAt = 2_000),
                finished(3, 1L, finishedAt = 1_000),
            ),
        )

        val actual = invokeList(state, SyncTransferFilter.Completed, 1L)

        assertThat(actual.tags).containsExactly(1, 3).inOrder()
        assertThat(actual.totalCount).isEqualTo(2)
    }

    @Test
    fun `test that invoke counts only the rows of the given sync in the total`() {
        val state = storeState(
            active = (1..3).map { row(it, 1L) } + (4..8).map { row(it, 2L) },
        )

        val actual = invokeList(state, SyncTransferFilter.Pending, 1L, limit = 2)

        assertThat(actual.items).hasSize(2)
        assertThat(actual.totalCount).isEqualTo(3)
    }

    @Test
    fun `test that invoke fills the window with the rows of the given sync only`() {
        val state = storeState(
            active = (1..3).map { row(it, 2L, priority = it.toLong()) } +
                    (4..6).map { row(it, 1L, priority = it + 6L) },
        )

        val actual = invokeList(state, SyncTransferFilter.Pending, 1L, limit = 2)

        assertThat(actual.tags).containsExactly(4, 5).inOrder()
    }

    @Test
    fun `test that invoke leaves the rows without a sync out of the list of the given sync`() {
        val state = storeState(
            active = listOf(row(1, null), row(2, 1L)),
            completed = listOf(finished(3, null, finishedAt = 1_000)),
        )

        val pending = invokeList(state, SyncTransferFilter.Pending, 1L)
        val completed = invokeList(state, SyncTransferFilter.Completed, 1L)

        assertThat(pending.tags).containsExactly(2)
        assertThat(completed.items).isEmpty()
    }

    @Test
    fun `test that invoke does not count the overflow rows in the list of the given sync`() {
        val state = storeState(
            active = listOf(row(1, 1L)),
            overflow = mapOf(
                98 to overflow(),
                99 to overflow(),
            ),
            counts = SyncTransferCounts.Empty.copy(
                lifetimeUploads = SyncTransferTally(total = 3, pending = 3),
            ),
        )

        val actual = invokeList(state, SyncTransferFilter.Pending, 1L)

        assertThat(actual.totalCount).isEqualTo(1)
        assertThat(actual.counts.pending).isEqualTo(1)
    }

    @Test
    fun `test that invoke narrows the counts to the given sync`() {
        val state = storeState(
            active = listOf(
                row(1, 1L),
                row(2, 1L),
                row(3, 1L, direction = SyncTransferDirection.Download),
            ) + (4..6).map { row(it, 2L) },
            counts = SyncTransferCounts.Empty.copy(
                lifetimeUploads = SyncTransferTally(total = 5, pending = 5),
                lifetimeDownloads = SyncTransferTally(total = 1, pending = 1),
            ),
        )

        val actual = invokeList(state, SyncTransferFilter.Pending, 1L)

        assertThat(actual.counts.pending).isEqualTo(3)
        assertThat(actual.counts.pendingUploads).isEqualTo(2)
        assertThat(actual.counts.pendingDownloads).isEqualTo(1)
    }

    @Test
    fun `test that invoke narrows a search to the given sync`() {
        val state = storeState(
            active = listOf(
                row(1, 1L, fileName = "a1.txt"),
                row(2, 2L, fileName = "a2.txt"),
                row(3, 1L, fileName = "b3.txt"),
            ),
        )

        val actual = invokeList(state, SyncTransferFilter.Search("a"), 1L)

        assertThat(actual.tags).containsExactly(1)
        assertThat(actual.counts.searchUploads).isEqualTo(1)
        assertThat(actual.counts.searchDownloads).isEqualTo(0)
    }

    @Test
    fun `test that invoke returns no rows when the given sync has none`() {
        val state = storeState(
            active = listOf(row(1, 2L), row(2, 2L)),
            counts = SyncTransferCounts.Empty.copy(
                lifetimeUploads = SyncTransferTally(total = 2, pending = 2),
            ),
        )

        val actual = invokeList(state, SyncTransferFilter.Pending, 1L)

        assertThat(actual.items).isEmpty()
        assertThat(actual.totalCount).isEqualTo(0)
        assertThat(actual.isSeeded).isTrue()
        assertThat(actual.counts).isEqualTo(SyncTransferFilterCounts.Empty)
    }

    private fun invokeList(
        state: SyncTransferStoreState,
        filter: SyncTransferFilter,
        syncId: Long?,
        limit: Int = GetSyncTransferListUseCase.VISIBLE_ROW_LIMIT,
    ) = underTest(state, filter, context(), limit, syncId)

    private val SyncTransferList.tags get() = items.map { it.tag }

    private fun entry(
        tag: Int,
        syncId: Long?,
        direction: SyncTransferDirection,
        state: TransferState,
        priority: Long,
        transferred: Long,
        fileName: String,
    ) = SyncTransferEntry(
        tag = tag,
        direction = direction,
        state = state,
        fileName = fileName,
        totalBytes = 100,
        transferredBytes = transferred,
        speed = 0,
        meanSpeed = 0,
        priority = priority,
        notificationNumber = tag.toLong(),
        lastError = null,
        isForeignOverQuota = false,
        path = null,
        syncId = syncId,
    )

    private fun row(
        tag: Int,
        syncId: Long?,
        direction: SyncTransferDirection = SyncTransferDirection.Upload,
        state: TransferState = TransferState.STATE_QUEUED,
        priority: Long = tag.toLong(),
        fileName: String = "f$tag.txt",
        mediaType: SyncMediaType = SyncMediaType.Document,
    ) = SyncTransferRow(
        entry = entry(tag, syncId, direction, state, priority, transferred = 0, fileName),
        mediaType = mediaType,
        optimisticPause = null,
    )

    private fun finished(
        tag: Int,
        syncId: Long?,
        finishedAt: Long,
        direction: SyncTransferDirection = SyncTransferDirection.Upload,
        fileName: String = "f$tag.txt",
        mediaType: SyncMediaType = SyncMediaType.Document,
    ) = SyncCompletedTransfer(
        entry = entry(
            tag = tag,
            syncId = syncId,
            direction = direction,
            state = TransferState.STATE_COMPLETED,
            priority = tag.toLong(),
            transferred = 100,
            fileName = fileName,
        ),
        mediaType = mediaType,
        finishedAtMillis = finishedAt,
        batchId = 0,
    )

    private fun overflow() = SyncTransferOverflowEntry(
        direction = SyncTransferDirection.Upload,
        state = TransferState.STATE_QUEUED,
        mediaType = SyncMediaType.Image,
    )

    private fun storeState(
        active: List<SyncTransferRow> = emptyList(),
        overflow: Map<Int, SyncTransferOverflowEntry> = emptyMap(),
        completed: List<SyncCompletedTransfer> = emptyList(),
        counts: SyncTransferCounts = SyncTransferCounts.Empty,
        isSeeded: Boolean = true,
    ) = SyncTransferStoreState(
        isSeeded = isSeeded,
        active = active.associateBy { it.entry.tag }.toPersistentHashMap(),
        overflow = overflow.toPersistentHashMap(),
        completed = completed.toPersistentList(),
        counts = counts,
        reseedRemoved = persistentHashSetOf(),
    )

    private fun context() = SyncTransferRowContext(
        areTransfersPaused = false,
        isStorageOverQuota = false,
        isTransferOverQuota = false,
    )
}
