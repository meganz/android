package mega.privacy.android.feature.sync.domain.usecase.sync

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.NodeSync
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.RemoteFolder
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.usecase.sync.option.IsSyncPausedByTheUserUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetSyncByRootNodeUseCaseImplTest {

    private lateinit var underTest: GetSyncByRootNodeUseCaseImpl

    private val getFolderPairsUseCase = mock<GetFolderPairsUseCase>()
    private val isSyncPausedByTheUserUseCase = mock<IsSyncPausedByTheUserUseCase>()

    private val rootNodeId = NodeId(100L)

    @BeforeAll
    fun setUp() {
        underTest = GetSyncByRootNodeUseCaseImpl(
            getFolderPairsUseCase = getFolderPairsUseCase,
            isSyncPausedByTheUserUseCase = isSyncPausedByTheUserUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getFolderPairsUseCase, isSyncPausedByTheUserUseCase)
    }

    @Test
    fun `test that invoke returns null when no sync is rooted at the node`() = runTest {
        whenever(getFolderPairsUseCase()).thenReturn(listOf(folderPair(id = 1L, root = NodeId(7L))))

        assertThat(underTest(rootNodeId)).isNull()
        verifyNoInteractions(isSyncPausedByTheUserUseCase)
    }

    @Test
    fun `test that invoke returns the sync rooted at the node with its user pause`() = runTest {
        whenever(getFolderPairsUseCase()).thenReturn(
            listOf(
                folderPair(id = 1L, root = NodeId(7L)),
                folderPair(id = 2L, root = rootNodeId, type = SyncType.TYPE_BACKUP),
            )
        )
        whenever(isSyncPausedByTheUserUseCase(2L)).thenReturn(true)

        assertThat(underTest(rootNodeId)).isEqualTo(
            NodeSync(
                syncId = 2L,
                type = SyncType.TYPE_BACKUP,
                isPausedByUser = true,
                canPause = true,
            )
        )
    }

    @Test
    fun `test that invoke returns a sync that cannot pause when the sync has an error`() = runTest {
        whenever(getFolderPairsUseCase()).thenReturn(
            listOf(folderPair(id = 2L, root = rootNodeId, error = SyncError.UNKNOWN_ERROR))
        )
        whenever(isSyncPausedByTheUserUseCase(2L)).thenReturn(false)

        assertThat(underTest(rootNodeId)?.canPause).isFalse()
    }

    @Test
    fun `test that invoke returns a sync that can pause when the error is no sync error`() = runTest {
        whenever(getFolderPairsUseCase()).thenReturn(
            listOf(folderPair(id = 2L, root = rootNodeId, error = SyncError.NO_SYNC_ERROR))
        )
        whenever(isSyncPausedByTheUserUseCase(2L)).thenReturn(false)

        assertThat(underTest(rootNodeId)?.canPause).isTrue()
    }

    private fun folderPair(
        id: Long,
        root: NodeId,
        type: SyncType = SyncType.TYPE_TWOWAY,
        error: SyncError? = null,
    ) = FolderPair(
        id = id,
        syncType = type,
        pairName = "pair",
        localFolderPath = "path",
        remoteFolder = RemoteFolder(root, "folder"),
        syncStatus = SyncStatus.SYNCED,
        syncError = error,
    )
}
