package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentHashSetOf
import kotlinx.collections.immutable.persistentMapOf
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
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferOverflowEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRow
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferTally
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetSyncTransferFilterCountsUseCasePerSyncTest {

    private lateinit var underTest: GetSyncTransferFilterCountsUseCase

    @BeforeAll
    fun setUp() {
        underTest = GetSyncTransferFilterCountsUseCase(IsSyncTransferSearchMatchUseCase())
    }

    @Test
    fun `test that invoke recomputes the pending counts by direction from the rows of the given sync`() {
        val state = storeState(
            active = listOf(
                row(1, 1L),
                row(2, 1L),
                row(3, 1L, direction = SyncTransferDirection.Download),
                row(7, null),
            ) + (4..6).map { row(it, 2L) },
            counts = SyncTransferCounts.Empty.copy(
                lifetimeUploads = SyncTransferTally(total = 5, pending = 5),
                lifetimeDownloads = SyncTransferTally(total = 1, pending = 1),
            ),
        )

        val actual = underTest(state, SyncTransferFilter.Pending, 1L)

        assertThat(actual.pending).isEqualTo(3)
        assertThat(actual.pendingUploads).isEqualTo(2)
        assertThat(actual.pendingDownloads).isEqualTo(1)
    }

    @Test
    fun `test that invoke recomputes the completed count from the completed rows of the given sync`() {
        val state = storeState(
            completed = listOf(
                finished(1, 1L),
                finished(2, 1L),
                finished(3, 2L),
                finished(4, null),
            ),
            counts = SyncTransferCounts.Empty.copy(
                lifetimeUploads = SyncTransferTally(total = 4, pending = 0),
            ),
        )

        val actual = underTest(state, SyncTransferFilter.Completed, 1L)

        assertThat(actual.completed).isEqualTo(2)
    }

    @Test
    fun `test that invoke recomputes the media counts from the rows of the given sync`() {
        val state = storeState(
            active = listOf(
                row(1, 1L, mediaType = SyncMediaType.Image),
                row(2, 1L, mediaType = SyncMediaType.Image),
                row(3, 2L, mediaType = SyncMediaType.Document),
            ),
            completed = listOf(
                finished(4, 1L, mediaType = SyncMediaType.Image),
                finished(5, 1L, mediaType = SyncMediaType.Video),
                finished(6, 2L, mediaType = SyncMediaType.Document),
            ),
            counts = SyncTransferCounts.Empty.copy(
                byMediaType = persistentMapOf(
                    SyncMediaType.Image to 9,
                    SyncMediaType.Video to 9,
                    SyncMediaType.Document to 9,
                ),
            ),
        )

        val actual = underTest(state, SyncTransferFilter.Pending, 1L)

        assertThat(actual.byMediaType)
            .isEqualTo(mapOf(SyncMediaType.Image to 3, SyncMediaType.Video to 1))
    }

    @Test
    fun `test that invoke counts the search matches only in the rows of the given sync`() {
        val state = storeState(
            active = listOf(
                row(1, 1L, fileName = "a1.txt"),
                row(2, 1L, fileName = "a2.txt", direction = SyncTransferDirection.Download),
                row(3, 2L, fileName = "a3.txt"),
            ),
            completed = listOf(
                finished(4, 1L, fileName = "a4.txt"),
                finished(5, 2L, fileName = "a5.txt", direction = SyncTransferDirection.Download),
            ),
        )

        val actual = underTest(state, SyncTransferFilter.Search("a"), 1L)

        assertThat(actual.searchUploads).isEqualTo(2)
        assertThat(actual.searchDownloads).isEqualTo(1)
    }

    @Test
    fun `test that invoke reads the store counters when the sync id is null`() {
        val state = storeState(
            active = listOf(row(1, 1L), row(2, 2L)),
            completed = listOf(finished(3, 1L)),
            counts = SyncTransferCounts.Empty.copy(
                lifetimeUploads = SyncTransferTally(total = 9, pending = 7),
            ),
        )

        val actual = underTest(state, SyncTransferFilter.Pending, syncId = null)

        assertThat(actual.pending).isEqualTo(7)
        assertThat(actual.completed).isEqualTo(2)
    }

    @Test
    fun `test that invoke returns empty counts when the given sync has no rows`() {
        val state = storeState(
            active = listOf(row(1, 2L), row(2, 2L)),
            completed = listOf(finished(3, 2L)),
            counts = SyncTransferCounts.Empty.copy(
                lifetimeUploads = SyncTransferTally(total = 3, pending = 2),
                byMediaType = persistentMapOf(SyncMediaType.Document to 3),
            ),
        )

        val actual = underTest(state, SyncTransferFilter.Pending, 1L)

        assertThat(actual).isEqualTo(SyncTransferFilterCounts.Empty)
    }

    @Test
    fun `test that invoke ignores the overflow rows when a sync id is given`() {
        val state = storeState(
            active = listOf(row(1, 1L, mediaType = SyncMediaType.Image)),
            overflow = mapOf(98 to overflow(), 99 to overflow()),
            counts = SyncTransferCounts.Empty.copy(
                lifetimeUploads = SyncTransferTally(total = 3, pending = 3),
                byMediaType = persistentMapOf(SyncMediaType.Image to 3),
            ),
        )

        val actual = underTest(state, SyncTransferFilter.Pending, 1L)

        assertThat(actual.pending).isEqualTo(1)
        assertThat(actual.pendingUploads).isEqualTo(1)
        assertThat(actual.byMediaType).isEqualTo(mapOf(SyncMediaType.Image to 1))
    }

    private fun entry(
        tag: Int,
        syncId: Long?,
        direction: SyncTransferDirection,
        state: TransferState,
        fileName: String,
    ) = SyncTransferEntry(
        tag = tag,
        direction = direction,
        state = state,
        fileName = fileName,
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

    private fun row(
        tag: Int,
        syncId: Long?,
        direction: SyncTransferDirection = SyncTransferDirection.Upload,
        fileName: String = "f$tag.txt",
        mediaType: SyncMediaType = SyncMediaType.Document,
    ) = SyncTransferRow(
        entry = entry(tag, syncId, direction, TransferState.STATE_QUEUED, fileName),
        mediaType = mediaType,
        optimisticPause = null,
    )

    private fun finished(
        tag: Int,
        syncId: Long?,
        direction: SyncTransferDirection = SyncTransferDirection.Upload,
        fileName: String = "f$tag.txt",
        mediaType: SyncMediaType = SyncMediaType.Document,
    ) = SyncCompletedTransfer(
        entry = entry(tag, syncId, direction, TransferState.STATE_COMPLETED, fileName),
        mediaType = mediaType,
        finishedAtMillis = tag * 1_000L,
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
    ) = SyncTransferStoreState(
        isSeeded = true,
        active = active.associateBy { it.entry.tag }.toPersistentHashMap(),
        overflow = overflow.toPersistentHashMap(),
        completed = completed.toPersistentList(),
        counts = counts,
        reseedRemoved = persistentHashSetOf(),
    )
}
