package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentHashMap
import kotlinx.collections.immutable.toPersistentList
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedTransfer
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRow
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

private const val SYNC_A = 1L
private const val SYNC_B = 2L

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetSyncTransferStoreProgressUseCaseTest {
    private lateinit var underTest: GetSyncTransferStoreProgressUseCase

    @BeforeAll
    fun setUp() {
        underTest = GetSyncTransferStoreProgressUseCase()
    }

    @Test
    fun `test that invoke counts the pending rows of each sync`() {
        val state = storeOf(
            rows = listOf(
                row(1, SYNC_A),
                row(2, SYNC_A),
                row(3, SYNC_A),
                row(4, SYNC_B),
                row(5, SYNC_B),
            ),
        )

        val result = underTest(state)

        assertThat(result.keys).containsExactly(SYNC_A, SYNC_B)
        assertThat(result[SYNC_A]).isEqualTo(SyncTransferStoreProgress(0L, 3))
        assertThat(result[SYNC_B]).isEqualTo(SyncTransferStoreProgress(0L, 2))
    }

    @Test
    fun `test that invoke gives the completions of each sync`() {
        val state = storeOf(completions = mapOf(SYNC_A to 5L, SYNC_B to 9L))

        val result = underTest(state)

        assertThat(result[SYNC_A]).isEqualTo(SyncTransferStoreProgress(5L, 0))
        assertThat(result[SYNC_B]).isEqualTo(SyncTransferStoreProgress(9L, 0))
    }

    @Test
    fun `test that invoke leaves out the rows that have no sync`() {
        val state = storeOf(rows = listOf(row(1, null), row(2, null), row(3, SYNC_A)))

        val result = underTest(state)

        assertThat(result.keys).containsExactly(SYNC_A)
        assertThat(result[SYNC_A]).isEqualTo(SyncTransferStoreProgress(0L, 1))
    }

    @Test
    fun `test that invoke gives a reading to a sync that only has completions`() {
        val state = storeOf(completions = mapOf(SYNC_A to 4L))

        assertThat(underTest(state)).containsExactly(SYNC_A, SyncTransferStoreProgress(4L, 0))
    }

    @Test
    fun `test that invoke gives a reading to a sync that only has pending rows`() {
        val state = storeOf(rows = listOf(row(1, SYNC_A), row(2, SYNC_A)))

        assertThat(underTest(state)).containsExactly(SYNC_A, SyncTransferStoreProgress(0L, 2))
    }

    @Test
    fun `test that invoke counts a completing row as a pending row of its sync`() {
        val state = storeOf(
            rows = listOf(
                row(1, SYNC_A, TransferState.STATE_COMPLETING),
                row(2, SYNC_A, TransferState.STATE_ACTIVE),
            ),
        )

        assertThat(underTest(state)[SYNC_A]).isEqualTo(SyncTransferStoreProgress(0L, 2))
    }

    @Test
    fun `test that invoke takes the completions from the counter and not from the completed list`() {
        val completedOnly = storeOf(
            completed = listOf(completed(1, SYNC_A), completed(2, SYNC_A), completed(3, SYNC_A)),
        )
        val counterOnly = storeOf(completions = mapOf(SYNC_A to 7L))

        assertThat(underTest(completedOnly)).isEmpty()
        assertThat(underTest(counterOnly)).containsExactly(SYNC_A, SyncTransferStoreProgress(7L, 0))
    }

    @Test
    fun `test that invoke gives no reading for a store that is not seeded`() {
        assertThat(underTest(SyncTransferStoreState.NotSeeded)).isEmpty()
    }

    private fun entry(tag: Int, syncId: Long?, state: TransferState) = SyncTransferEntry(
        tag,
        SyncTransferDirection.Download,
        state,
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
    )

    private fun row(
        tag: Int,
        syncId: Long?,
        state: TransferState = TransferState.STATE_ACTIVE,
    ) = SyncTransferRow(
        entry = entry(tag, syncId, state),
        mediaType = SyncMediaType.Image,
        optimisticPause = null,
    )

    private fun completed(tag: Int, syncId: Long?) = SyncCompletedTransfer(
        entry = entry(tag, syncId, TransferState.STATE_COMPLETED),
        mediaType = SyncMediaType.Image,
        finishedAtMillis = 0L,
        batchId = 0L,
    )

    private fun storeOf(
        rows: List<SyncTransferRow> = emptyList(),
        completed: List<SyncCompletedTransfer> = emptyList(),
        completions: Map<Long, Long> = emptyMap(),
        isSeeded: Boolean = true,
    ) = SyncTransferStoreState(
        isSeeded = isSeeded,
        active = rows.associateBy { it.entry.tag }.toPersistentHashMap(),
        overflow = persistentMapOf(),
        completed = completed.toPersistentList(),
        counts = SyncTransferCounts.Empty,
        reseedRemoved = persistentSetOf(),
        completions = completions.toPersistentHashMap(),
    )
}
