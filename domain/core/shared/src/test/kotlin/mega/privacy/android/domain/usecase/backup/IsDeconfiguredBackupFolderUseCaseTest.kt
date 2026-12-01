package mega.privacy.android.domain.usecase.backup

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.sync.NodeSync
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.repository.BackupRepository
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.sync.GetSyncByRootNodeUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullAndEmptySource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IsDeconfiguredBackupFolderUseCaseTest {

    private lateinit var underTest: IsDeconfiguredBackupFolderUseCase

    private val nodeRepository = mock<NodeRepository>()
    private val backupRepository = mock<BackupRepository>()
    private val getSyncByRootNodeUseCase = mock<GetSyncByRootNodeUseCase>()

    private val folderId = NodeId(1L)
    private val deviceFolderId = NodeId(2L)
    private val myBackupsFolderId = NodeId(3L)

    @BeforeAll
    fun setUp() {
        underTest = IsDeconfiguredBackupFolderUseCase(
            nodeRepository = nodeRepository,
            backupRepository = backupRepository,
            getSyncByRootNodeUseCase = getSyncByRootNodeUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(nodeRepository, backupRepository, getSyncByRootNodeUseCase)
    }

    @Test
    fun `test that invoke returns true when no backup uses the folder of a device`() = runTest {
        stubBackupFolder()
        whenever(backupRepository.getBackupRootNodeIds()).thenReturn(listOf(NodeId(99L)))

        assertThat(underTest(folder())).isTrue()
    }

    @Test
    fun `test that invoke returns true when the account has no backups`() = runTest {
        stubBackupFolder()
        whenever(backupRepository.getBackupRootNodeIds()).thenReturn(emptyList())

        assertThat(underTest(folder())).isTrue()
    }

    @Test
    fun `test that invoke returns false when a backup of any device uses the folder`() = runTest {
        stubBackupFolder()
        whenever(backupRepository.getBackupRootNodeIds()).thenReturn(
            listOf(NodeId(99L), folderId)
        )

        assertThat(underTest(folder())).isFalse()
    }

    @Test
    fun `test that invoke does not read anything when the node is a file`() = runTest {
        assertThat(underTest(mock<TypedFileNode>())).isFalse()
        verifyNoInteractions(nodeRepository, backupRepository, getSyncByRootNodeUseCase)
    }

    @Test
    fun `test that invoke does not read anything when a sync of this device uses the folder`() =
        runTest {
            assertThat(underTest(folder(isSynced = true))).isFalse()
            verifyNoInteractions(nodeRepository, backupRepository, getSyncByRootNodeUseCase)
        }

    @Test
    fun `test that invoke returns false when the parent of the folder is not found`() = runTest {
        stubBackupFolder()
        whenever(nodeRepository.getNodeById(deviceFolderId)).thenReturn(null)

        assertThat(underTest(folder())).isFalse()
        verifyNoInteractions(backupRepository)
    }

    @Test
    fun `test that invoke returns false when the parent of the folder is a file`() = runTest {
        stubBackupFolder()
        whenever(nodeRepository.getNodeById(deviceFolderId)).thenReturn(mock<FileNode>())

        assertThat(underTest(folder())).isFalse()
        verifyNoInteractions(backupRepository)
    }

    @ParameterizedTest(name = "device id \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = [" "])
    fun `test that invoke returns false when the parent of the folder has no device id`(
        deviceId: String?,
    ) = runTest {
        stubBackupFolder(deviceId = deviceId)

        assertThat(underTest(folder())).isFalse()
        verifyNoInteractions(backupRepository)
    }

    @Test
    fun `test that invoke returns false when the parent of the folder is not in My backups`() =
        runTest {
            stubBackupFolder(deviceFolderParentId = NodeId(42L))

            assertThat(underTest(folder())).isFalse()
            verifyNoInteractions(backupRepository)
        }

    @Test
    fun `test that invoke returns false when the folder is My backups`() = runTest {
        stubBackupFolder()
        val myBackups = mock<TypedFolderNode> {
            on { id } doReturn myBackupsFolderId
            on { parentId } doReturn NodeId(50L)
            on { isSynced } doReturn false
        }
        whenever(nodeRepository.getNodeById(NodeId(50L))).thenReturn(null)

        assertThat(underTest(myBackups)).isFalse()
    }

    @Test
    fun `test that invoke returns false when a sync of this device is rooted at the folder`() =
        runTest {
            stubBackupFolder()
            whenever(getSyncByRootNodeUseCase(folderId)).thenReturn(
                NodeSync(
                    syncId = 7L,
                    type = SyncType.TYPE_BACKUP,
                    isPausedByUser = true,
                    canPause = true,
                )
            )

            assertThat(underTest(folder())).isFalse()
            verifyNoInteractions(backupRepository)
        }

    @Test
    fun `test that invoke throws when reading the parent of the folder fails`() = runTest {
        stubBackupFolder()
        whenever(nodeRepository.getNodeById(deviceFolderId)).thenThrow(IllegalStateException())

        assertThrows<IllegalStateException> { underTest(folder()) }
    }

    @Test
    fun `test that invoke throws when reading the My backups folder fails`() = runTest {
        stubBackupFolder()
        whenever(nodeRepository.getBackupFolderId()).thenThrow(IllegalStateException())

        assertThrows<IllegalStateException> { underTest(folder()) }
        verifyNoInteractions(backupRepository)
    }

    @Test
    fun `test that invoke throws when reading the syncs of this device fails`() = runTest {
        stubBackupFolder()
        whenever(getSyncByRootNodeUseCase(any())).thenThrow(IllegalStateException())

        assertThrows<IllegalStateException> { underTest(folder()) }
        verifyNoInteractions(backupRepository)
    }

    @Test
    fun `test that invoke throws when reading the backups fails`() = runTest {
        stubBackupFolder()
        whenever(backupRepository.getBackupRootNodeIds()).thenThrow(IllegalStateException())

        assertThrows<IllegalStateException> { underTest(folder()) }
    }

    private suspend fun stubBackupFolder(
        deviceId: String? = "device",
        deviceFolderParentId: NodeId = myBackupsFolderId,
    ) {
        val deviceFolder = mock<FolderNode> {
            on { id } doReturn deviceFolderId
            on { parentId } doReturn deviceFolderParentId
            on { device } doReturn deviceId
        }
        whenever(nodeRepository.getNodeById(deviceFolderId)).thenReturn(deviceFolder)
        whenever(nodeRepository.getBackupFolderId()).thenReturn(myBackupsFolderId)
        whenever(getSyncByRootNodeUseCase(any())).thenReturn(null)
    }

    private fun folder(isSynced: Boolean = false) = mock<TypedFolderNode> {
        on { id } doReturn folderId
        on { parentId } doReturn deviceFolderId
        on { this.isSynced } doReturn isSynced
    }
}
