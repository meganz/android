package mega.privacy.android.feature.sync.domain.usecase.sync

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.RemoteFolder
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncRunSnapshotUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.IsSyncPausedByTheUserUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorShouldSyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.SetUserPausedSyncUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ResumeSyncByUserUseCaseTest {

    private lateinit var underTest: ResumeSyncByUserUseCase

    private val monitorSyncRunSnapshotUseCase = mock<MonitorSyncRunSnapshotUseCase>()
    private val getFolderPairsUseCase = mock<GetFolderPairsUseCase>()
    private val isSyncPausedByTheUserUseCase = mock<IsSyncPausedByTheUserUseCase>()
    private val setUserPausedSyncUseCase = mock<SetUserPausedSyncUseCase>()
    private val resumeSyncUseCase = mock<ResumeSyncUseCase>()
    private val monitorShouldSyncUseCase = mock<MonitorShouldSyncUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = ResumeSyncByUserUseCase(
            monitorSyncRunSnapshotUseCase = monitorSyncRunSnapshotUseCase,
            getFolderPairsUseCase = getFolderPairsUseCase,
            isSyncPausedByTheUserUseCase = isSyncPausedByTheUserUseCase,
            setUserPausedSyncUseCase = setUserPausedSyncUseCase,
            resumeSyncUseCase = resumeSyncUseCase,
            monitorShouldSyncUseCase = monitorShouldSyncUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            monitorSyncRunSnapshotUseCase,
            getFolderPairsUseCase,
            isSyncPausedByTheUserUseCase,
            setUserPausedSyncUseCase,
            resumeSyncUseCase,
            monitorShouldSyncUseCase,
        )
        whenever(monitorShouldSyncUseCase()).thenReturn(flowOf(true))
        stubSnapshot(SyncRunSnapshot.NotSeeded)
    }

    @Test
    fun `test that invoke reads one sync from the run snapshot when it is seeded`() = runTest {
        stubSnapshot(seededSnapshot(syncWorkState(1, SyncRunState.Suspended)))
        whenever(isSyncPausedByTheUserUseCase(1)).thenReturn(true)

        val result = underTest(1)

        assertThat(result).isTrue()
        verify(setUserPausedSyncUseCase).invoke(1, false)
        verify(resumeSyncUseCase).invoke(1)
        verifyNoInteractions(getFolderPairsUseCase)
    }

    @ParameterizedTest
    @EnumSource(SyncRunState::class, names = ["Suspended"], mode = EnumSource.Mode.EXCLUDE)
    fun `test that invoke clears the mark without resuming one sync that the run snapshot lists as not suspended`(
        runState: SyncRunState,
    ) = runTest {
        stubSnapshot(seededSnapshot(syncWorkState(1, runState)))
        whenever(isSyncPausedByTheUserUseCase(1)).thenReturn(true)

        val result = underTest(1)

        assertThat(result).isTrue()
        verify(setUserPausedSyncUseCase).invoke(1, false)
        verify(resumeSyncUseCase, never()).invoke(any())
        verifyNoInteractions(getFolderPairsUseCase)
    }

    @Test
    fun `test that invoke clears the mark without resuming one sync that has an error in the run snapshot`() =
        runTest {
            stubSnapshot(seededSnapshot(syncWorkState(1, SyncRunState.Suspended, error = SyncError.UNKNOWN_ERROR)))
            whenever(isSyncPausedByTheUserUseCase(1)).thenReturn(true)

            val result = underTest(1)

            assertThat(result).isTrue()
            verify(setUserPausedSyncUseCase).invoke(1, false)
            verify(resumeSyncUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke reads the folder pairs when the run snapshot does not list the sync`() =
        runTest {
            stubSnapshot(seededSnapshot(syncWorkState(2, SyncRunState.Suspended)))
            stubSyncs(pausedSync(1), markedIds = setOf(1))

            val result = underTest(1)

            assertThat(result).isTrue()
            verify(getFolderPairsUseCase).invoke()
            verify(resumeSyncUseCase).invoke(1)
        }

    @Test
    fun `test that invoke clears the mark of one sync and resumes it when syncing is allowed`() =
        runTest {
            stubSyncs(pausedSync(1), markedIds = setOf(1))

            val result = underTest(1)

            assertThat(result).isTrue()
            verify(setUserPausedSyncUseCase).invoke(1, false)
            verify(resumeSyncUseCase).invoke(1)
        }

    @Test
    fun `test that invoke clears the mark of one sync without resuming it while a condition holds it back`() =
        runTest {
            whenever(monitorShouldSyncUseCase()).thenReturn(flowOf(false))
            stubSyncs(pausedSync(1), markedIds = setOf(1))

            val result = underTest(1)

            assertThat(result).isTrue()
            verify(setUserPausedSyncUseCase).invoke(1, false)
            verify(resumeSyncUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke clears the mark of one sync before calling the sdk resume`() = runTest {
        stubSyncs(pausedSync(1), markedIds = setOf(1))

        underTest(1)

        inOrder(setUserPausedSyncUseCase, resumeSyncUseCase) {
            verify(setUserPausedSyncUseCase).invoke(1, false)
            verify(resumeSyncUseCase).invoke(1)
        }
    }

    @Test
    fun `test that invoke returns false and does not resume one sync when its mark could not be cleared`() =
        runTest {
            stubSyncs(pausedSync(1), markedIds = setOf(1))
            whenever(setUserPausedSyncUseCase(1, false)).thenThrow(RuntimeException())

            val result = underTest(1)

            assertThat(result).isFalse()
            verify(resumeSyncUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke returns true and keeps the cleared mark when the sdk resume fails`() =
        runTest {
            stubSyncs(pausedSync(1), markedIds = setOf(1))
            whenever(resumeSyncUseCase(1)).thenThrow(RuntimeException())

            val result = underTest(1)

            assertThat(result).isTrue()
            verify(setUserPausedSyncUseCase).invoke(1, false)
        }

    @Test
    fun `test that invoke clears the mark of one sync with an sdk error without resuming it`() =
        runTest {
            stubSyncs(pausedSync(1, error = SyncError.STORAGE_OVERQUOTA), markedIds = setOf(1))

            val result = underTest(1)

            assertThat(result).isTrue()
            verify(setUserPausedSyncUseCase).invoke(1, false)
            verify(resumeSyncUseCase, never()).invoke(any())
        }

    @ParameterizedTest
    @EnumSource(SyncStatus::class, names = ["SYNCING", "SYNCED"])
    fun `test that invoke clears a stale mark of one active sync without resuming it`(
        status: SyncStatus,
    ) = runTest {
        stubSyncs(folderPair(1, status = status), markedIds = setOf(1))

        val result = underTest(1)

        assertThat(result).isTrue()
        verify(setUserPausedSyncUseCase).invoke(1, false)
        verify(resumeSyncUseCase, never()).invoke(any())
    }

    @Test
    fun `test that invoke clears the mark of one sync with error status without resuming it`() =
        runTest {
            stubSyncs(folderPair(1, status = SyncStatus.ERROR, error = null), markedIds = setOf(1))

            val result = underTest(1)

            assertThat(result).isTrue()
            verify(setUserPausedSyncUseCase).invoke(1, false)
            verify(resumeSyncUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke does nothing for one suspended sync that the user did not pause`() =
        runTest {
            stubSyncs(pausedSync(1), markedIds = emptySet())

            val result = underTest(1)

            assertThat(result).isFalse()
            verifyNoInteractions(
                setUserPausedSyncUseCase,
                resumeSyncUseCase,
                getFolderPairsUseCase,
            )
            verify(monitorShouldSyncUseCase, never()).invoke()
        }

    @Test
    fun `test that invoke does not clear or resume a marked sync that is not listed`() =
        runTest {
            stubSyncs(pausedSync(2), markedIds = emptySet())
            whenever(isSyncPausedByTheUserUseCase(1)).thenReturn(true)

            val result = underTest(1)

            assertThat(result).isFalse()
            verifyNoInteractions(setUserPausedSyncUseCase, resumeSyncUseCase)
        }

    @Test
    fun `test that invoke does not clear or resume anything when the sync read returns an empty list`() =
        runTest {
            stubSyncs(markedIds = emptySet())
            whenever(isSyncPausedByTheUserUseCase(1)).thenReturn(true)

            val result = underTest(1)

            assertThat(result).isFalse()
            verifyNoInteractions(setUserPausedSyncUseCase, resumeSyncUseCase)
        }

    @Test
    fun `test that invoke leaves the other marked syncs marked and suspended`() = runTest {
        stubSyncs(
            pausedSync(1),
            pausedSync(2, error = SyncError.NO_SYNC_ERROR),
            markedIds = setOf(1, 2),
        )

        val result = underTest(2)

        assertThat(result).isTrue()
        verify(setUserPausedSyncUseCase).invoke(2, false)
        verify(resumeSyncUseCase).invoke(2)
        verifyNoMoreInteractions(setUserPausedSyncUseCase, resumeSyncUseCase)
    }

    @Test
    fun `test that invoke writes nothing and rethrows when the mark read fails`() = runTest {
        whenever(isSyncPausedByTheUserUseCase(1)).thenThrow(RuntimeException())

        assertThrows<RuntimeException> { underTest(1) }

        verifyNoInteractions(setUserPausedSyncUseCase, resumeSyncUseCase)
    }

    @Test
    fun `test that invoke writes nothing and rethrows when the condition read of the sync fails`() =
        runTest {
            stubSyncs(pausedSync(1), markedIds = setOf(1))
            whenever(monitorShouldSyncUseCase()).thenReturn(flow { throw RuntimeException() })

            assertThrows<RuntimeException> { underTest(1) }

            verifyNoInteractions(setUserPausedSyncUseCase, resumeSyncUseCase)
        }

    @Test
    fun `test that invoke finishes the sdk resume after the caller is cancelled during the clear`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            stubSyncs(pausedSync(1), markedIds = setOf(1))
            wheneverBlocking { setUserPausedSyncUseCase(1, false) }
                .doSuspendableAnswer { gate.await() }

            val job = launch { underTest(1) }
            runCurrent()
            job.cancel()
            gate.complete(Unit)
            job.join()

            verify(resumeSyncUseCase).invoke(1)
        }

    @Test
    fun `test that invoke rethrows a cancellation from the clear and skips the sdk resume`() =
        runTest {
            stubSyncs(pausedSync(1), markedIds = setOf(1))
            whenever(setUserPausedSyncUseCase(1, false)).thenThrow(CancellationException())

            assertThrows<CancellationException> { underTest(1) }

            verify(resumeSyncUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke clears the mark of a backup sync and resumes it`() = runTest {
        stubSyncs(
            folderPair(
                1,
                status = SyncStatus.PAUSED,
                error = SyncError.NO_SYNC_ERROR,
                type = SyncType.TYPE_BACKUP,
            ),
            markedIds = setOf(1),
        )

        val result = underTest(1)

        assertThat(result).isTrue()
        verify(setUserPausedSyncUseCase).invoke(1, false)
        verify(resumeSyncUseCase).invoke(1)
    }

    private fun stubSnapshot(snapshot: SyncRunSnapshot) {
        whenever(monitorSyncRunSnapshotUseCase()).thenReturn(MutableStateFlow(snapshot))
    }

    private fun seededSnapshot(vararg syncs: SyncWorkState) = SyncRunSnapshot(
        isSeeded = true,
        syncs = syncs.toList(),
        progress = SyncEpisodeProgress.None,
    )

    private fun syncWorkState(
        id: Long,
        runState: SyncRunState,
        error: SyncError? = null,
    ) = SyncWorkState(
        syncId = id,
        runState = runState,
        isStorageOverQuota = false,
        stats = null,
        runningSinceMillis = null,
        error = error,
    )

    private suspend fun stubSyncs(vararg syncs: FolderPair, markedIds: Set<Long>) {
        whenever(getFolderPairsUseCase()).thenReturn(syncs.toList())
        syncs.forEach {
            whenever(isSyncPausedByTheUserUseCase(it.id)).thenReturn(it.id in markedIds)
        }
    }

    private fun pausedSync(id: Long, error: SyncError? = null) =
        folderPair(id, status = SyncStatus.PAUSED, error = error)

    private fun folderPair(
        id: Long,
        status: SyncStatus = SyncStatus.SYNCING,
        error: SyncError? = null,
        type: SyncType = SyncType.TYPE_TWOWAY,
    ) = FolderPair(
        id,
        type,
        "name$id",
        "localPath$id",
        RemoteFolder(NodeId(id), "remotePath$id"),
        status,
        error,
    )
}
