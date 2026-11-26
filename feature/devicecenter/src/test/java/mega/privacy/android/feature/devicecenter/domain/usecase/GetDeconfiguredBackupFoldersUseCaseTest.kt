package mega.privacy.android.feature.devicecenter.domain.usecase

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.backup.BackupInfo
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.feature.devicecenter.domain.entity.DeviceFolderNode
import mega.privacy.android.feature.devicecenter.domain.usecase.mapper.DeconfiguredBackupFolderNodeMapper
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetDeconfiguredBackupFoldersUseCaseTest {

    private lateinit var underTest: GetDeconfiguredBackupFoldersUseCase

    private val getCurrentDeviceBackupFolderIdUseCase =
        mock<GetCurrentDeviceBackupFolderIdUseCase>()
    private val nodeRepository = mock<NodeRepository>()
    private val deconfiguredBackupFolderNodeMapper = mock<DeconfiguredBackupFolderNodeMapper>()

    private val deviceFolderId = NodeId(10L)

    @BeforeAll
    fun setUp() {
        underTest = GetDeconfiguredBackupFoldersUseCase(
            getCurrentDeviceBackupFolderIdUseCase = getCurrentDeviceBackupFolderIdUseCase,
            nodeRepository = nodeRepository,
            deconfiguredBackupFolderNodeMapper = deconfiguredBackupFolderNodeMapper,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getCurrentDeviceBackupFolderIdUseCase, nodeRepository, deconfiguredBackupFolderNodeMapper)
    }

    @Test
    fun `test that invoke returns only the folders when no backup has them as root`() = runTest {
        val configuredFolder = folder(11L)
        val deconfiguredFolder = folder(12L)
        val deconfiguredDeviceFolderNode = mock<DeviceFolderNode>()
        whenever(getCurrentDeviceBackupFolderIdUseCase()).thenReturn(deviceFolderId)
        whenever(nodeRepository.getNodeChildren(deviceFolderId, null))
            .thenReturn(listOf(configuredFolder, deconfiguredFolder))
        whenever(deconfiguredBackupFolderNodeMapper(deconfiguredFolder))
            .thenReturn(deconfiguredDeviceFolderNode)

        val actual = underTest(listOf(backupInfo(rootHandle = 11L)))

        assertThat(actual).containsExactly(deconfiguredDeviceFolderNode)
    }

    @Test
    fun `test that invoke ignores file children of the device folder`() = runTest {
        whenever(getCurrentDeviceBackupFolderIdUseCase()).thenReturn(deviceFolderId)
        whenever(nodeRepository.getNodeChildren(deviceFolderId, null))
            .thenReturn(listOf(mock<FileNode>()))

        assertThat(underTest(emptyList())).isEmpty()
    }

    @Test
    fun `test that invoke returns an empty list without reading children when the device has no folder`() =
        runTest {
            whenever(getCurrentDeviceBackupFolderIdUseCase()).thenReturn(null)

            assertThat(underTest(emptyList())).isEmpty()
            verify(nodeRepository, never()).getNodeChildren(any(), anyOrNull())
        }

    @Test
    fun `test that invoke returns an empty list when the device folder lookup fails`() = runTest {
        whenever(getCurrentDeviceBackupFolderIdUseCase()).thenThrow(RuntimeException())

        assertThat(underTest(emptyList())).isEmpty()
    }

    @Test
    fun `test that invoke returns an empty list when reading the children fails`() = runTest {
        whenever(getCurrentDeviceBackupFolderIdUseCase()).thenReturn(deviceFolderId)
        whenever(nodeRepository.getNodeChildren(deviceFolderId, null))
            .thenThrow(RuntimeException())

        assertThat(underTest(emptyList())).isEmpty()
    }

    private fun folder(id: Long) = mock<FolderNode> {
        on { this.id }.thenReturn(NodeId(id))
    }

    private fun backupInfo(rootHandle: Long) = mock<BackupInfo> {
        on { this.rootHandle }.thenReturn(NodeId(rootHandle))
    }
}
