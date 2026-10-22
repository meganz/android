package mega.privacy.android.feature.sync.domain.usecase.progress

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentHashMapOf
import kotlinx.collections.immutable.persistentHashSetOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentHashMap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.domain.usecase.transfers.paused.MonitorPausedTransfersUseCase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferError
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferListItem
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRow
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MonitorSyncItemTransferListUseCaseTest {

    companion object {
        @JvmField
        @RegisterExtension
        val extension = CoroutineMainDispatcherExtension(UnconfinedTestDispatcher())
    }

    private val monitorSyncTransferStoreUseCase = mock<MonitorSyncTransferStoreUseCase>()
    private val monitorPausedTransfersUseCase = mock<MonitorPausedTransfersUseCase>()
    private val monitorSyncProgressBlockersUseCase = mock<MonitorSyncProgressBlockersUseCase>()

    private lateinit var underTest: MonitorSyncItemTransferListUseCase

    @BeforeAll
    fun setUp() {
        underTest = MonitorSyncItemTransferListUseCase(
            monitorSyncTransferStoreUseCase = monitorSyncTransferStoreUseCase,
            monitorPausedTransfersUseCase = monitorPausedTransfersUseCase,
            monitorSyncProgressBlockersUseCase = monitorSyncProgressBlockersUseCase,
            getSyncTransferListUseCase = GetSyncTransferListUseCase(
                getSyncTransferRowStateUseCase = GetSyncTransferRowStateUseCase(),
                getSyncTransferFilterCountsUseCase =
                    GetSyncTransferFilterCountsUseCase(IsSyncTransferSearchMatchUseCase()),
                isSyncTransferSearchMatchUseCase = IsSyncTransferSearchMatchUseCase(),
            ),
            defaultDispatcher = extension.testDispatcher,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            monitorSyncTransferStoreUseCase,
            monitorPausedTransfersUseCase,
            monitorSyncProgressBlockersUseCase,
        )
    }

    @Test
    fun `test that invoke emits only the rows of the given sync`() = runTest {
        stubInputs(store = MutableStateFlow(storeState(listOf(row(1, 1L), row(2, 2L), row(3, 1L)))))

        underTest(1L, SyncTransferFilter.Pending).test {
            runCurrent()
            val actual = awaitItem()

            assertThat(actual.tags).containsExactly(1, 3).inOrder()
            assertThat(actual.totalCount).isEqualTo(2)
        }
    }

    @Test
    fun `test that invoke emits again only when a row of the given sync changes`() = runTest {
        val store = MutableStateFlow(storeState(listOf(row(1, 1L), row(2, 2L))))
        stubInputs(store = store)

        underTest(1L, SyncTransferFilter.Pending).test {
            runCurrent()
            assertThat(awaitItem().tags).containsExactly(1)

            store.value = storeState(listOf(row(1, 1L), row(2, 2L), row(3, 2L)))
            runCurrent()
            expectNoEvents()

            store.value = storeState(listOf(row(1, 1L), row(2, 2L), row(3, 2L), row(4, 1L)))

            assertThat(awaitItem().tags).containsExactly(1, 4).inOrder()
        }
    }

    @Test
    fun `test that invoke caps the rows of the given sync at the limit`() = runTest {
        val rows = (1..600).map { row(it, 1L) } + (601..650).map { row(it, 2L) }
        stubInputs(store = MutableStateFlow(storeState(rows)))

        underTest(1L, SyncTransferFilter.Pending).test {
            runCurrent()
            val actual = awaitItem()
            assertThat(actual.items).hasSize(500)
            assertThat(actual.totalCount).isEqualTo(600)
        }
        underTest(1L, SyncTransferFilter.Pending, limit = Int.MAX_VALUE).test {
            runCurrent()
            assertThat(awaitItem().items).hasSize(600)
        }
    }

    @Test
    fun `test that invoke re-projects the rows of the given sync when the paused flag changes`() =
        runTest {
            val paused = MutableStateFlow(false)
            stubInputs(store = MutableStateFlow(storeState(listOf(row(1, 1L)))), paused = paused)

            underTest(1L, SyncTransferFilter.Pending).test {
                runCurrent()
                assertThat(awaitItem().firstStatus).isEqualTo(SyncTransferStatus.Queued)

                paused.value = true

                assertThat(awaitItem().firstStatus).isEqualTo(SyncTransferStatus.PausedInQueue)
            }
        }

    @Test
    fun `test that invoke re-projects the rows of the given sync when the storage quota blocker changes`() =
        runTest {
            val blockers = MutableStateFlow(blockers())
            val overQuota = SyncTransferError(code = SYNC_TRANSFER_OVER_QUOTA_ERROR_CODE, value = 0)
            stubInputs(
                store = MutableStateFlow(storeState(listOf(row(1, 1L, lastError = overQuota)))),
                blockers = blockers,
            )

            underTest(1L, SyncTransferFilter.Pending).test {
                runCurrent()
                assertThat(awaitItem().firstStatus).isEqualTo(SyncTransferStatus.Queued)

                blockers.value = blockers(isStorageOverQuota = true)

                assertThat(awaitItem().firstStatus)
                    .isEqualTo(SyncTransferStatus.OutOfStorageSpace)
            }
        }

    private fun stubInputs(
        store: Flow<SyncTransferStoreState>,
        paused: MutableStateFlow<Boolean> = MutableStateFlow(false),
        blockers: MutableStateFlow<SyncProgressBlockers> = MutableStateFlow(blockers()),
    ) {
        whenever(monitorSyncTransferStoreUseCase()).thenReturn(store)
        whenever(monitorPausedTransfersUseCase()).thenReturn(paused)
        whenever(monitorSyncProgressBlockersUseCase()).thenReturn(blockers)
    }

    private val SyncTransferList.tags get() = items.map { it.tag }

    private val SyncTransferList.firstStatus
        get() = (items.first() as SyncTransferListItem.Active).status

    private fun blockers(isStorageOverQuota: Boolean = false) = SyncProgressBlockers(
        isOffline = false,
        isStorageOverQuota = isStorageOverQuota,
        isTransferOverQuota = false,
        areTransfersPaused = false,
        stalledIssueCount = 0,
    )

    private fun row(
        tag: Int,
        syncId: Long?,
        state: TransferState = TransferState.STATE_QUEUED,
        lastError: SyncTransferError? = null,
    ) = SyncTransferRow(
        entry = SyncTransferEntry(
            tag = tag,
            direction = SyncTransferDirection.Upload,
            state = state,
            fileName = "f$tag.txt",
            totalBytes = 100,
            transferredBytes = 0,
            speed = 0,
            meanSpeed = 0,
            priority = tag.toLong(),
            notificationNumber = tag.toLong(),
            lastError = lastError,
            isForeignOverQuota = false,
            path = null,
            syncId = syncId,
        ),
        mediaType = SyncMediaType.Document,
        optimisticPause = null,
    )

    private fun storeState(active: List<SyncTransferRow>) = SyncTransferStoreState(
        isSeeded = true,
        active = active.associateBy { it.entry.tag }.toPersistentHashMap(),
        overflow = persistentHashMapOf(),
        completed = persistentListOf(),
        counts = SyncTransferCounts.Empty,
        reseedRemoved = persistentHashSetOf(),
    )
}
