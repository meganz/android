package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toPersistentHashMap
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedTransfer
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRow
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStore
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.repository.SyncTransferStoreRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ClearSyncCompletedTransfersOfSyncUseCaseTest {

    private val syncTransferStoreRepository = mock<SyncTransferStoreRepository>()

    private lateinit var underTest: ClearSyncCompletedTransfersOfSyncUseCase

    @BeforeAll
    fun setUp() {
        underTest = ClearSyncCompletedTransfersOfSyncUseCase(
            syncTransferStoreRepository = syncTransferStoreRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(syncTransferStoreRepository)
    }

    @Test
    fun `test that invoke clears the completed rows of the sync in one call`() = runTest {
        stubStore(
            storeState(
                completed = listOf(
                    completed(3, SYNC_ID),
                    completed(2, SYNC_ID),
                    completed(1, SYNC_ID),
                ),
            )
        )

        underTest(SYNC_ID)

        verify(syncTransferStoreRepository).clearCompleted(setOf(1, 2, 3))
    }

    @Test
    fun `test that invoke leaves the completed rows of other syncs in the store`() = runTest {
        stubStore(
            storeState(
                completed = listOf(
                    completed(3, OTHER_SYNC_ID),
                    completed(2, SYNC_ID),
                    completed(1, OTHER_SYNC_ID),
                ),
            )
        )

        underTest(SYNC_ID)

        verify(syncTransferStoreRepository).clearCompleted(setOf(2))
        verify(syncTransferStoreRepository, never()).clearAllCompleted()
    }

    @Test
    fun `test that invoke leaves the completed rows that belong to no sync in the store`() =
        runTest {
            stubStore(
                storeState(
                    completed = listOf(
                        completed(3, syncId = null),
                        completed(2, SYNC_ID),
                    ),
                )
            )

            underTest(SYNC_ID)

            verify(syncTransferStoreRepository).clearCompleted(setOf(2))
        }

    @Test
    fun `test that invoke does nothing when the sync has no completed row`() = runTest {
        stubStore(
            storeState(
                completed = listOf(
                    completed(2, OTHER_SYNC_ID),
                    completed(1, syncId = null),
                ),
            )
        )

        underTest(SYNC_ID)

        verify(syncTransferStoreRepository, never()).clearCompleted(any())
    }

    @Test
    fun `test that invoke clears every completed row of the sync when the ring is full`() =
        runTest {
            val tags = SyncTransferStore.COMPLETED_ROW_LIMIT downTo 1
            stubStore(
                storeState(
                    completed = tags.map {
                        completed(it, if (it % 5 == 0) OTHER_SYNC_ID else SYNC_ID)
                    },
                )
            )

            underTest(SYNC_ID)

            val captor = argumentCaptor<Set<Int>>()
            verify(syncTransferStoreRepository).clearCompleted(captor.capture())
            assertThat(captor.firstValue).hasSize(400)
            assertThat(captor.firstValue).containsExactlyElementsIn(tags.filter { it % 5 != 0 })
        }

    @Test
    fun `test that invoke never clears an active row of the sync`() = runTest {
        stubStore(
            storeState(
                active = listOf(active(9, SYNC_ID)),
                completed = listOf(completed(1, SYNC_ID)),
            )
        )

        underTest(SYNC_ID)

        val captor = argumentCaptor<Set<Int>>()
        verify(syncTransferStoreRepository).clearCompleted(captor.capture())
        assertThat(captor.firstValue).containsExactly(1)
        assertThat(captor.firstValue).doesNotContain(9)
    }

    @Test
    fun `test that invoke asks for no clear while the store is not seeded`() = runTest {
        stubStore(SyncTransferStoreState.NotSeeded)

        underTest(SYNC_ID)

        verify(syncTransferStoreRepository, never()).clearCompleted(any())
    }

    private fun stubStore(state: SyncTransferStoreState) {
        whenever(syncTransferStoreRepository.monitorSyncTransferStore()).thenReturn(flowOf(state))
    }

    private fun storeState(
        completed: List<SyncCompletedTransfer>,
        active: List<SyncTransferRow> = emptyList(),
    ) = SyncTransferStoreState.NotSeeded.copy(
        isSeeded = true,
        completed = completed.toPersistentList(),
        active = active.associateBy { it.entry.tag }.toPersistentHashMap(),
    )

    private fun entry(tag: Int, state: TransferState, syncId: Long?) = SyncTransferEntry(
        tag = tag,
        direction = SyncTransferDirection.Download,
        state = state,
        fileName = "file$tag.jpg",
        totalBytes = 100,
        transferredBytes = 10,
        speed = 0,
        meanSpeed = 0,
        priority = tag.toLong(),
        notificationNumber = tag.toLong(),
        lastError = null,
        isForeignOverQuota = false,
        path = null,
        syncId = syncId,
    )

    private fun completed(tag: Int, syncId: Long?) = SyncCompletedTransfer(
        entry = entry(tag, TransferState.STATE_COMPLETED, syncId),
        mediaType = SyncMediaType.Image,
        finishedAtMillis = tag.toLong(),
        batchId = 0,
    )

    private fun active(tag: Int, syncId: Long?) = SyncTransferRow(
        entry = entry(tag, TransferState.STATE_ACTIVE, syncId),
        mediaType = SyncMediaType.Image,
        optimisticPause = null,
    )

    private companion object {
        const val SYNC_ID = 7L
        const val OTHER_SYNC_ID = 8L
    }
}
