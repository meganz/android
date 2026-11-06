package mega.privacy.android.feature.sync.domain.usecase.sync

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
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
internal class PauseSyncByUserUseCaseTest {

    private lateinit var underTest: PauseSyncByUserUseCase

    private val monitorSyncRunSnapshotUseCase = mock<MonitorSyncRunSnapshotUseCase>()
    private val getFolderPairsUseCase = mock<GetFolderPairsUseCase>()
    private val setUserPausedSyncUseCase = mock<SetUserPausedSyncUseCase>()
    private val pauseSyncUseCase = mock<PauseSyncUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = PauseSyncByUserUseCase(
            monitorSyncRunSnapshotUseCase = monitorSyncRunSnapshotUseCase,
            getFolderPairsUseCase = getFolderPairsUseCase,
            setUserPausedSyncUseCase = setUserPausedSyncUseCase,
            pauseSyncUseCase = pauseSyncUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            monitorSyncRunSnapshotUseCase,
            getFolderPairsUseCase,
            setUserPausedSyncUseCase,
            pauseSyncUseCase,
        )
        stubSnapshot(SyncRunSnapshot.NotSeeded)
    }

    @ParameterizedTest
    @EnumSource(SyncRunState::class, names = ["Pending", "Loading", "Running"])
    fun `test that invoke reads one sync from the run snapshot when it is seeded`(
        runState: SyncRunState,
    ) = runTest {
        stubSnapshot(seededSnapshot(syncWorkState(1, runState)))

        val result = underTest(1)

        assertThat(result).isTrue()
        verify(setUserPausedSyncUseCase).invoke(1, true)
        verify(pauseSyncUseCase).invoke(1)
        verifyNoInteractions(getFolderPairsUseCase)
    }

    @Test
    fun `test that invoke marks one sync without pausing it when the run snapshot lists it as suspended`() =
        runTest {
            stubSnapshot(seededSnapshot(syncWorkState(1, SyncRunState.Suspended)))

            val result = underTest(1)

            assertThat(result).isTrue()
            verify(setUserPausedSyncUseCase).invoke(1, true)
            verify(pauseSyncUseCase, never()).invoke(any())
            verifyNoInteractions(getFolderPairsUseCase)
        }

    @Test
    fun `test that invoke does not pause one sync that has an error in the run snapshot`() =
        runTest {
            stubSnapshot(seededSnapshot(syncWorkState(1, error = SyncError.UNKNOWN_ERROR)))
            stubSyncs(folderPair(1))

            val result = underTest(1)

            assertThat(result).isFalse()
            verifyNoInteractions(getFolderPairsUseCase, setUserPausedSyncUseCase, pauseSyncUseCase)
        }

    @Test
    fun `test that invoke reads the folder pairs when the run snapshot does not list the sync`() =
        runTest {
            stubSnapshot(seededSnapshot(syncWorkState(2)))
            stubSyncs(folderPair(1))

            val result = underTest(1)

            assertThat(result).isTrue()
            verify(getFolderPairsUseCase).invoke()
            verify(setUserPausedSyncUseCase).invoke(1, true)
            verify(pauseSyncUseCase).invoke(1)
        }

    @ParameterizedTest
    @EnumSource(SyncStatus::class, names = ["SYNCING", "SYNCED"])
    fun `test that invoke marks one sync as paused by the user and pauses it when it is active`(
        status: SyncStatus,
    ) = runTest {
        stubSyncs(folderPair(1, status = status))

        val result = underTest(1)

        assertThat(result).isTrue()
        verify(setUserPausedSyncUseCase).invoke(1, true)
        verify(pauseSyncUseCase).invoke(1)
    }

    @Test
    fun `test that invoke marks one sync as paused by the user without pausing it when it is suspended`() =
        runTest {
            stubSyncs(folderPair(1, status = SyncStatus.PAUSED))

            val result = underTest(1)

            assertThat(result).isTrue()
            verify(setUserPausedSyncUseCase).invoke(1, true)
            verify(pauseSyncUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke writes the pause mark of one sync before calling the sdk pause`() =
        runTest {
            stubSyncs(folderPair(1))

            underTest(1)

            inOrder(setUserPausedSyncUseCase, pauseSyncUseCase) {
                verify(setUserPausedSyncUseCase).invoke(1, true)
                verify(pauseSyncUseCase).invoke(1)
            }
        }

    @Test
    fun `test that invoke does not mark or pause one sync that has an sdk error`() = runTest {
        stubSyncs(folderPair(1, error = SyncError.LOCAL_PATH_UNAVAILABLE))

        val result = underTest(1)

        assertThat(result).isFalse()
        verifyNoInteractions(setUserPausedSyncUseCase, pauseSyncUseCase)
    }

    @Test
    fun `test that invoke treats a null error and a NO_SYNC_ERROR error of one sync as no error`() =
        runTest {
            stubSyncs(
                folderPair(1, error = null),
                folderPair(2, error = SyncError.NO_SYNC_ERROR),
            )

            assertThat(underTest(1)).isTrue()
            assertThat(underTest(2)).isTrue()

            verify(setUserPausedSyncUseCase).invoke(1, true)
            verify(pauseSyncUseCase).invoke(1)
            verify(setUserPausedSyncUseCase).invoke(2, true)
            verify(pauseSyncUseCase).invoke(2)
        }

    @Test
    fun `test that invoke does not mark or pause a sync that is not listed`() = runTest {
        stubSyncs(folderPair(2), folderPair(3))

        val result = underTest(1)

        assertThat(result).isFalse()
        verifyNoInteractions(setUserPausedSyncUseCase, pauseSyncUseCase)
    }

    @Test
    fun `test that invoke does not mark or pause anything when the sync read returns an empty list`() =
        runTest {
            stubSyncs()

            val result = underTest(1)

            assertThat(result).isFalse()
            verifyNoInteractions(setUserPausedSyncUseCase, pauseSyncUseCase)
        }

    @Test
    fun `test that invoke leaves the other listed syncs unmarked and running`() = runTest {
        stubSyncs(folderPair(1), folderPair(2))

        val result = underTest(2)

        assertThat(result).isTrue()
        verify(setUserPausedSyncUseCase).invoke(2, true)
        verify(pauseSyncUseCase).invoke(2)
        verifyNoMoreInteractions(setUserPausedSyncUseCase, pauseSyncUseCase)
    }

    @Test
    fun `test that invoke returns true and still pauses the sync in the sdk when the mark write fails`() =
        runTest {
            stubSyncs(folderPair(1))
            whenever(setUserPausedSyncUseCase(1, true)).thenThrow(RuntimeException())

            val result = underTest(1)

            assertThat(result).isTrue()
            verify(pauseSyncUseCase).invoke(1)
        }

    @Test
    fun `test that invoke returns true and keeps the mark when the sdk pause fails`() = runTest {
        stubSyncs(folderPair(1))
        whenever(pauseSyncUseCase(1)).thenThrow(RuntimeException())

        val result = underTest(1)

        assertThat(result).isTrue()
        verify(setUserPausedSyncUseCase).invoke(1, true)
    }

    @Test
    fun `test that invoke returns false when the mark write and the sdk pause both fail`() =
        runTest {
            stubSyncs(folderPair(1))
            whenever(setUserPausedSyncUseCase(1, true)).thenThrow(RuntimeException())
            whenever(pauseSyncUseCase(1)).thenThrow(RuntimeException())

            val result = underTest(1)

            assertThat(result).isFalse()
        }

    @Test
    fun `test that invoke finishes the sdk pause after the caller is cancelled during the mark write`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            stubSyncs(folderPair(1))
            wheneverBlocking { setUserPausedSyncUseCase(1, true) }
                .doSuspendableAnswer { gate.await() }

            val job = launch { underTest(1) }
            runCurrent()
            job.cancel()
            gate.complete(Unit)
            job.join()

            verify(pauseSyncUseCase).invoke(1)
        }

    @Test
    fun `test that invoke rethrows a cancellation from the mark write and skips the sdk pause`() =
        runTest {
            stubSyncs(folderPair(1))
            whenever(setUserPausedSyncUseCase(1, true)).thenThrow(CancellationException())

            assertThrows<CancellationException> { underTest(1) }

            verify(pauseSyncUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke marks and pauses a backup sync`() = runTest {
        stubSyncs(folderPair(1, type = SyncType.TYPE_BACKUP))

        val result = underTest(1)

        assertThat(result).isTrue()
        verify(setUserPausedSyncUseCase).invoke(1, true)
        verify(pauseSyncUseCase).invoke(1)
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
        runState: SyncRunState = SyncRunState.Running,
        error: SyncError? = null,
    ) = SyncWorkState(
        syncId = id,
        runState = runState,
        isStorageOverQuota = false,
        stats = null,
        runningSinceMillis = null,
        error = error,
    )

    private suspend fun stubSyncs(vararg syncs: FolderPair) {
        whenever(getFolderPairsUseCase()).thenReturn(syncs.toList())
    }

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
