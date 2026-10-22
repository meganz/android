package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRoot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncStatsSample
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.repository.SyncTransferStoreRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ForwardSyncRootsToStoreUseCaseTest {

    private lateinit var underTest: ForwardSyncRootsToStoreUseCase

    private val monitorSyncRunSnapshotUseCase = mock<MonitorSyncRunSnapshotUseCase>()
    private val syncTransferStoreRepository = mock<SyncTransferStoreRepository>()

    private val runSnapshot = MutableStateFlow(SyncRunSnapshot.NotSeeded)

    @BeforeAll
    fun setUp() {
        underTest = ForwardSyncRootsToStoreUseCase(
            monitorSyncRunSnapshotUseCase = monitorSyncRunSnapshotUseCase,
            syncTransferStoreRepository = syncTransferStoreRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorSyncRunSnapshotUseCase, syncTransferStoreRepository)
        runSnapshot.value = SyncRunSnapshot.NotSeeded
        whenever(monitorSyncRunSnapshotUseCase()).thenReturn(runSnapshot)
    }

    @Test
    fun `test that invoke forwards the roots of the seeded run snapshot`() = runTest {
        runSnapshot.value = seeded(
            sync(1L, PLAIN_ROOT),
            sync(2L, DOCUMENT_ROOT),
            sync(3L, NESTED_ROOT),
        )

        startForwarding()

        verify(syncTransferStoreRepository, times(1)).setSyncRoots(
            listOf(
                SyncRoot(1L, PLAIN_ROOT),
                SyncRoot(2L, DOCUMENT_ROOT),
                SyncRoot(3L, NESTED_ROOT),
            )
        )
    }

    @Test
    fun `test that invoke forwards nothing while the run snapshot is not seeded`() = runTest {
        startForwarding()

        verifyNoInteractions(syncTransferStoreRepository)

        runSnapshot.value = seeded(sync(1L, PLAIN_ROOT))
        runCurrent()

        verify(syncTransferStoreRepository, times(1)).setSyncRoots(any())
        verify(syncTransferStoreRepository).setSyncRoots(listOf(SyncRoot(1L, PLAIN_ROOT)))
    }

    @Test
    fun `test that invoke does not forward equal roots again when only the stats change`() =
        runTest {
            runSnapshot.value = seeded(sync(1L, PLAIN_ROOT))
            startForwarding()

            runSnapshot.value = seeded(
                sync(1L, PLAIN_ROOT, stats = SyncStatsSample(false, true, 2, 0))
            )
            runCurrent()
            runSnapshot.value = seeded(
                sync(1L, PLAIN_ROOT, stats = SyncStatsSample(false, true, 1, 0))
            )
            runCurrent()

            verify(syncTransferStoreRepository, times(1)).setSyncRoots(any())
        }

    @Test
    fun `test that invoke forwards the roots again when the local root of a sync changes`() =
        runTest {
            runSnapshot.value = seeded(sync(1L, PLAIN_ROOT))
            startForwarding()

            runSnapshot.value = seeded(sync(1L, TREE_ROOT))
            runCurrent()

            val order = inOrder(syncTransferStoreRepository)
            order.verify(syncTransferStoreRepository).setSyncRoots(listOf(SyncRoot(1L, PLAIN_ROOT)))
            order.verify(syncTransferStoreRepository).setSyncRoots(listOf(SyncRoot(1L, TREE_ROOT)))
        }

    @Test
    fun `test that invoke forwards the roots again when a sync is removed`() = runTest {
        runSnapshot.value = seeded(sync(1L, PLAIN_ROOT), sync(2L, DOCUMENT_ROOT))
        startForwarding()

        runSnapshot.value = seeded(sync(1L, PLAIN_ROOT))
        runCurrent()
        runSnapshot.value = seeded()
        runCurrent()

        val order = inOrder(syncTransferStoreRepository)
        order.verify(syncTransferStoreRepository).setSyncRoots(
            listOf(SyncRoot(1L, PLAIN_ROOT), SyncRoot(2L, DOCUMENT_ROOT))
        )
        order.verify(syncTransferStoreRepository).setSyncRoots(listOf(SyncRoot(1L, PLAIN_ROOT)))
        order.verify(syncTransferStoreRepository).setSyncRoots(emptyList())
    }

    @Test
    fun `test that invoke forwards the roots again when a sync joins after the first seed`() =
        runTest {
            runSnapshot.value = seeded()
            startForwarding()

            runSnapshot.value = seeded(sync(2L, DOCUMENT_ROOT))
            runCurrent()

            verify(syncTransferStoreRepository).setSyncRoots(listOf(SyncRoot(2L, DOCUMENT_ROOT)))
        }

    @Test
    fun `test that invoke skips a sync without a local root`() = runTest {
        runSnapshot.value = seeded(sync(1L, null), sync(2L, PLAIN_ROOT))

        startForwarding()

        verify(syncTransferStoreRepository, times(1)).setSyncRoots(any())
        verify(syncTransferStoreRepository).setSyncRoots(listOf(SyncRoot(2L, PLAIN_ROOT)))
    }

    @Test
    fun `test that invoke skips a sync with a blank local root`() = runTest {
        runSnapshot.value = seeded(sync(1L, "   "), sync(2L, PLAIN_ROOT))

        startForwarding()

        verify(syncTransferStoreRepository, times(1)).setSyncRoots(any())
        verify(syncTransferStoreRepository).setSyncRoots(listOf(SyncRoot(2L, PLAIN_ROOT)))
    }

    @Test
    fun `test that invoke forwards the root of a sync that is not running`() = runTest {
        runSnapshot.value = seeded(
            sync(1L, PLAIN_ROOT, runState = SyncRunState.Suspended),
            sync(2L, DOCUMENT_ROOT, runState = SyncRunState.Disabled),
            sync(3L, TREE_ROOT, runState = SyncRunState.Pending),
        )

        startForwarding()

        verify(syncTransferStoreRepository, times(1)).setSyncRoots(
            listOf(
                SyncRoot(1L, PLAIN_ROOT),
                SyncRoot(2L, DOCUMENT_ROOT),
                SyncRoot(3L, TREE_ROOT),
            )
        )
    }

    @Test
    fun `test that invoke keeps forwarding after a forward fails`() = runTest {
        wheneverBlocking { syncTransferStoreRepository.setSyncRoots(any()) }
            .thenThrow(RuntimeException("boom"))
            .thenReturn(Unit)
        runSnapshot.value = seeded(sync(1L, PLAIN_ROOT))
        val job = startForwarding()

        runSnapshot.value = seeded(sync(1L, PLAIN_ROOT), sync(2L, DOCUMENT_ROOT))
        runCurrent()

        verify(syncTransferStoreRepository).setSyncRoots(
            listOf(SyncRoot(1L, PLAIN_ROOT), SyncRoot(2L, DOCUMENT_ROOT))
        )
        assertThat(job.isActive).isTrue()
    }

    @Test
    fun `test that invoke stops forwarding when a forward is cancelled`() = runTest {
        wheneverBlocking { syncTransferStoreRepository.setSyncRoots(any()) }
            .thenThrow(CancellationException("cancelled"))
        runSnapshot.value = seeded(sync(1L, PLAIN_ROOT))
        val job = startForwarding()

        runSnapshot.value = seeded(sync(1L, PLAIN_ROOT), sync(2L, DOCUMENT_ROOT))
        runCurrent()

        assertThat(job.isCancelled).isTrue()
        verify(syncTransferStoreRepository, times(1)).setSyncRoots(any())
    }

    private fun TestScope.startForwarding(): Job {
        val job = backgroundScope.launch { underTest() }
        runCurrent()
        return job
    }

    private fun sync(
        syncId: Long,
        localRoot: String?,
        runState: SyncRunState = SyncRunState.Running,
        stats: SyncStatsSample? = null,
    ) = SyncWorkState(
        syncId = syncId,
        runState = runState,
        isStorageOverQuota = false,
        stats = stats,
        runningSinceMillis = null,
        localRoot = localRoot,
    )

    private fun seeded(vararg syncs: SyncWorkState) = SyncRunSnapshot(
        isSeeded = true,
        syncs = syncs.toList(),
        progress = SyncEpisodeProgress.None,
    )

    private companion object {
        const val PLAIN_ROOT = "/storage/emulated/0/Documents/Sync"
        const val NESTED_ROOT = "$PLAIN_ROOT/Photos"
        const val DOCUMENT_ROOT =
            "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic"
        const val TREE_ROOT = "content://com.android.externalstorage.documents/tree/primary%3APictures"
    }
}
