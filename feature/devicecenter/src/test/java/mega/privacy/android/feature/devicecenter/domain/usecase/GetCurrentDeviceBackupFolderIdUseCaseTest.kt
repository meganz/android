package mega.privacy.android.feature.devicecenter.domain.usecase

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.backup.GetDeviceIdUseCase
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
internal class GetCurrentDeviceBackupFolderIdUseCaseTest {

    private lateinit var underTest: GetCurrentDeviceBackupFolderIdUseCase

    private val nodeRepository = mock<NodeRepository>()
    private val getDeviceIdUseCase = mock<GetDeviceIdUseCase>()

    private val myBackupsFolderId = NodeId(1L)

    @BeforeAll
    fun setUp() {
        underTest = GetCurrentDeviceBackupFolderIdUseCase(
            nodeRepository = nodeRepository,
            getDeviceIdUseCase = getDeviceIdUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(nodeRepository, getDeviceIdUseCase)
    }

    @Test
    fun `test that invoke returns the folder id when a backups child has the current device id`() =
        runTest {
            val otherDeviceFolder = folder(id = 2L, deviceId = "other")
            val currentDeviceFolder = folder(id = 3L, deviceId = CURRENT_DEVICE_ID)
            stubBackupsChildren(listOf(otherDeviceFolder, currentDeviceFolder))

            assertThat(underTest()).isEqualTo(NodeId(3L))
        }

    @Test
    fun `test that invoke returns null when no backups child has the current device id`() =
        runTest {
            stubBackupsChildren(listOf(folder(id = 2L, deviceId = "other"), folder(4L, null)))

            assertThat(underTest()).isNull()
        }

    @Test
    fun `test that invoke ignores file children`() = runTest {
        stubBackupsChildren(listOf(mock<FileNode>()))

        assertThat(underTest()).isNull()
    }

    @Test
    fun `test that invoke returns null when the my backups folder is not set`() = runTest {
        whenever(getDeviceIdUseCase()).thenReturn(CURRENT_DEVICE_ID)
        whenever(nodeRepository.getBackupFolderId()).thenThrow(RuntimeException())

        assertThat(underTest()).isNull()
    }

    @Test
    fun `test that invoke returns null without reading children when the device id is null`() =
        runTest {
            whenever(getDeviceIdUseCase()).thenReturn(null)

            assertThat(underTest()).isNull()
            verify(nodeRepository, never()).getNodeChildren(any(), anyOrNull())
        }

    private suspend fun stubBackupsChildren(children: List<UnTypedNode>) {
        whenever(getDeviceIdUseCase()).thenReturn(CURRENT_DEVICE_ID)
        whenever(nodeRepository.getBackupFolderId()).thenReturn(myBackupsFolderId)
        whenever(nodeRepository.getNodeChildren(myBackupsFolderId, null)).thenReturn(children)
    }

    private fun folder(id: Long, deviceId: String?) = mock<FolderNode> {
        on { this.id }.thenReturn(NodeId(id))
        on { device }.thenReturn(deviceId)
    }

    companion object {
        private const val CURRENT_DEVICE_ID = "current-device"
    }
}
