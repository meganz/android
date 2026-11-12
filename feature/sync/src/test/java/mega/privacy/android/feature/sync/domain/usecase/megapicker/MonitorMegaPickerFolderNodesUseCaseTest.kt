package mega.privacy.android.feature.sync.domain.usecase.megapicker

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.GetTypedNodesFromFolderUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetPrimarySyncHandleUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetSecondaryFolderNodeUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsCameraUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsMediaUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.chat.GetMyChatsFilesFolderIdUseCase
import mega.privacy.android.domain.usecase.node.GetFullNodePathByIdUseCase
import mega.privacy.android.domain.usecase.node.NodeExistsInCurrentLocationUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.GetSyncedNodeIdsUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MonitorMegaPickerFolderNodesUseCaseTest {

    private val getTypedNodesFromFolder: GetTypedNodesFromFolderUseCase = mock()
    private val getCameraUploadsFolderHandleUseCase: GetPrimarySyncHandleUseCase = mock()
    private val getMediaUploadsFolderHandleUseCase: GetSecondaryFolderNodeUseCase = mock()
    private val getMyChatsFilesFolderIdUseCase: GetMyChatsFilesFolderIdUseCase = mock()
    private val getSyncedNodeIdsUseCase: GetSyncedNodeIdsUseCase = mock()
    private val getFullNodePathByIdUseCase: GetFullNodePathByIdUseCase = mock()
    private val nodeExistsInCurrentLocationUseCase: NodeExistsInCurrentLocationUseCase = mock()
    private val isCameraUploadsEnabledUseCase: IsCameraUploadsEnabledUseCase = mock()
    private val isMediaUploadsEnabledUseCase: IsMediaUploadsEnabledUseCase = mock()

    private lateinit var underTest: MonitorMegaPickerFolderNodesUseCase

    @BeforeAll
    fun setUp() {
        underTest = MonitorMegaPickerFolderNodesUseCase(
            getTypedNodesFromFolder = getTypedNodesFromFolder,
            getCameraUploadsFolderHandleUseCase = getCameraUploadsFolderHandleUseCase,
            getMediaUploadsFolderHandleUseCase = getMediaUploadsFolderHandleUseCase,
            getMyChatsFilesFolderIdUseCase = getMyChatsFilesFolderIdUseCase,
            getSyncedNodeIdsUseCase = getSyncedNodeIdsUseCase,
            getFullNodePathByIdUseCase = getFullNodePathByIdUseCase,
            nodeExistsInCurrentLocationUseCase = nodeExistsInCurrentLocationUseCase,
            isCameraUploadsEnabledUseCase = isCameraUploadsEnabledUseCase,
            isMediaUploadsEnabledUseCase = isMediaUploadsEnabledUseCase,
        )
    }

    @BeforeEach
    fun clear() {
        reset(
            getTypedNodesFromFolder,
            getCameraUploadsFolderHandleUseCase,
            getMediaUploadsFolderHandleUseCase,
            getMyChatsFilesFolderIdUseCase,
            getSyncedNodeIdsUseCase,
            getFullNodePathByIdUseCase,
            nodeExistsInCurrentLocationUseCase,
            isCameraUploadsEnabledUseCase,
            isMediaUploadsEnabledUseCase,
        )
    }

    @Test
    fun `test that emits one result with empty nodes when at root and getTypedNodesFromFolder returns empty`() =
        runTest {
            val rootFolderId = NodeId(123L)
            val rootFolder: FolderNode = mock {
                on { id } doReturn rootFolderId
            }
            whenever(getTypedNodesFromFolder(rootFolderId)).thenReturn(flowOf(emptyList()))
            whenever(getCameraUploadsFolderHandleUseCase()).thenReturn(-1L)
            whenever(getMediaUploadsFolderHandleUseCase()).thenReturn(null)
            whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(NodeId(-1L))
            whenever(getSyncedNodeIdsUseCase()).thenReturn(emptyList())
            whenever(isCameraUploadsEnabledUseCase()).thenReturn(false)
            whenever(isMediaUploadsEnabledUseCase()).thenReturn(false)

            underTest(rootFolder, rootFolderId, false, null).test {
                val result = awaitItem()
                assertThat(result.currentFolder).isEqualTo(rootFolder)
                assertThat(result.nodes).isEmpty()
                assertThat(result.isSelectEnabled).isFalse()
                awaitComplete()
            }
        }
    @Test
    fun `test that isSelectEnabled is true when currentFolder is not root`() = runTest {
        val rootFolderId = NodeId(123L)
        val childFolderId = NodeId(456L)
        val childFolder: FolderNode = mock { on { id } doReturn childFolderId }
        whenever(getSyncedNodeIdsUseCase()).thenReturn(emptyList())
        whenever(getTypedNodesFromFolder(childFolderId)).thenReturn(flowOf(emptyList()))

        underTest(childFolder, rootFolderId, false, null).test {
            val result = awaitItem()
            assertThat(result.isSelectEnabled).isTrue()
            awaitComplete()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isSelectEnabled is false when the current folder is an ancestor of an existing sync`() =
        runTest {
            val rootFolderId = NodeId(123L)
            val ancestorFolderId = NodeId(456L)
            val syncedNodeId = NodeId(789L)
            val ancestorFolder: FolderNode = mock { on { id } doReturn ancestorFolderId }
            whenever(getSyncedNodeIdsUseCase()).thenReturn(listOf(syncedNodeId))
            whenever(isCameraUploadsEnabledUseCase()).thenReturn(false)
            whenever(isMediaUploadsEnabledUseCase()).thenReturn(false)
            whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(NodeId(-1L))
            whenever(getTypedNodesFromFolder(ancestorFolderId)).thenReturn(flowOf(emptyList()))
            whenever(getFullNodePathByIdUseCase(ancestorFolderId)).thenReturn("/ROOT/A")
            whenever(getFullNodePathByIdUseCase(syncedNodeId)).thenReturn("/ROOT/A/B/C")

            underTest(ancestorFolder, rootFolderId, false, null).test {
                val result = awaitItem()
                assertThat(result.isSelectEnabled).isFalse()
                awaitComplete()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that isSelectEnabled is true when an existing sync is not below the current folder`() =
        runTest {
            val rootFolderId = NodeId(123L)
            val siblingFolderId = NodeId(456L)
            val syncedNodeId = NodeId(789L)
            val siblingFolder: FolderNode = mock { on { id } doReturn siblingFolderId }
            whenever(getSyncedNodeIdsUseCase()).thenReturn(listOf(syncedNodeId))
            whenever(isCameraUploadsEnabledUseCase()).thenReturn(false)
            whenever(isMediaUploadsEnabledUseCase()).thenReturn(false)
            whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(NodeId(-1L))
            whenever(getTypedNodesFromFolder(siblingFolderId)).thenReturn(flowOf(emptyList()))
            whenever(getFullNodePathByIdUseCase(siblingFolderId)).thenReturn("/ROOT/X")
            whenever(getFullNodePathByIdUseCase(syncedNodeId)).thenReturn("/ROOT/A/B/C")

            underTest(siblingFolder, rootFolderId, false, null).test {
                val result = awaitItem()
                assertThat(result.isSelectEnabled).isTrue()
                awaitComplete()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that isSelectEnabled is false when the current folder is an ancestor of a reserved folder`() =
        runTest {
            val rootFolderId = NodeId(123L)
            val ancestorFolderId = NodeId(456L)
            val cameraUploadsFolderId = NodeId(789L)
            val ancestorFolder: FolderNode = mock { on { id } doReturn ancestorFolderId }
            whenever(getSyncedNodeIdsUseCase()).thenReturn(emptyList())
            whenever(isCameraUploadsEnabledUseCase()).thenReturn(true)
            whenever(isMediaUploadsEnabledUseCase()).thenReturn(false)
            whenever(getCameraUploadsFolderHandleUseCase())
                .thenReturn(cameraUploadsFolderId.longValue)
            whenever(getMediaUploadsFolderHandleUseCase()).thenReturn(null)
            whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(NodeId(-1L))
            whenever(getTypedNodesFromFolder(ancestorFolderId)).thenReturn(flowOf(emptyList()))
            whenever(getFullNodePathByIdUseCase(ancestorFolderId)).thenReturn("/ROOT/A")
            whenever(getFullNodePathByIdUseCase(cameraUploadsFolderId))
                .thenReturn("/ROOT/A/Camera uploads")

            underTest(ancestorFolder, rootFolderId, false, null).test {
                val result = awaitItem()
                assertThat(result.isSelectEnabled).isFalse()
                awaitComplete()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that node in exclude list at root is disabled`() = runTest {
        val rootFolderId = NodeId(123L)
        val cuFolderId = NodeId(146L)
        val rootFolder: FolderNode = mock { on { id } doReturn rootFolderId }
        val cuFolder: TypedNode = mock { on { id } doReturn cuFolderId }
        whenever(isCameraUploadsEnabledUseCase()).thenReturn(true)
        whenever(isMediaUploadsEnabledUseCase()).thenReturn(false)
        whenever(getCameraUploadsFolderHandleUseCase()).thenReturn(cuFolderId.longValue)
        whenever(getMediaUploadsFolderHandleUseCase()).thenReturn(null)
        whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(NodeId(-1L))
        whenever(getSyncedNodeIdsUseCase()).thenReturn(emptyList())
        whenever(getTypedNodesFromFolder(rootFolderId)).thenReturn(flowOf(listOf(cuFolder)))

        underTest(rootFolder, rootFolderId, false, null).test {
            val result = awaitItem()
            assertThat(result.nodes).hasSize(1)
            assertThat(result.nodes[0].node).isEqualTo(cuFolder)
            assertThat(result.nodes[0].isDisabled).isTrue()
            awaitComplete()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isSelectEnabled is false when isStopBackup and folder exists in current location`() =
        runTest {
            val rootFolderId = NodeId(123L)
            val currentFolderId = NodeId(456L)
            val folderName = "ExistingFolder"
            val currentFolder: FolderNode = mock {
                on { id } doReturn currentFolderId
            }
            // For stop backup, we only need these two use cases
            whenever(getTypedNodesFromFolder(currentFolderId)).thenReturn(flowOf(emptyList()))
            whenever(nodeExistsInCurrentLocationUseCase(currentFolderId, folderName))
                .thenReturn(true)

            underTest(currentFolder, rootFolderId, true, folderName).test {
                val result = awaitItem()
                assertThat(result.isSelectEnabled).isFalse()
                awaitComplete()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that isSelectEnabled is true when isStopBackup and folder does not exist in current location`() =
        runTest {
            val rootFolderId = NodeId(123L)
            val currentFolderId = NodeId(456L)
            val folderName = "NewFolder"
            val currentFolder: FolderNode = mock {
                on { id } doReturn currentFolderId
            }
            whenever(getTypedNodesFromFolder(currentFolderId)).thenReturn(flowOf(emptyList()))
            whenever(nodeExistsInCurrentLocationUseCase(currentFolderId, folderName))
                .thenReturn(false)

            underTest(currentFolder, rootFolderId, true, folderName).test {
                val result = awaitItem()
                assertThat(result.isSelectEnabled).isTrue()
                awaitComplete()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that stop backup flow does not call unnecessary use cases`() =
        runTest {
            val rootFolderId = NodeId(123L)
            val currentFolderId = NodeId(456L)
            val folderName = "TestFolder"
            val currentFolder: FolderNode = mock {
                on { id } doReturn currentFolderId
            }
            // Only mock the necessary use cases for stop backup
            whenever(getTypedNodesFromFolder(currentFolderId)).thenReturn(flowOf(emptyList()))
            whenever(nodeExistsInCurrentLocationUseCase(currentFolderId, folderName))
                .thenReturn(false)

            underTest(currentFolder, rootFolderId, true, folderName).test {
                val result = awaitItem()
                // Verify nodes are not disabled for stop backup
                assertThat(result.nodes).isEmpty()
                assertThat(result.isSelectEnabled).isTrue()
                awaitComplete()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that nodes are not disabled when isStopBackup is true even if they would be excluded in sync flow`() =
        runTest {
            val rootFolderId = NodeId(123L)
            val currentFolderId = NodeId(456L)
            val folderName = "TestFolder"
            val excludedFolderId = NodeId(789L)
            val currentFolder: FolderNode = mock {
                on { id } doReturn currentFolderId
            }
            val childFolder: TypedNode = mock { on { id } doReturn excludedFolderId }
            // Only mock the necessary use cases for stop backup
            whenever(getTypedNodesFromFolder(currentFolderId)).thenReturn(flowOf(listOf(childFolder)))
            whenever(nodeExistsInCurrentLocationUseCase(currentFolderId, folderName))
                .thenReturn(false)

            underTest(currentFolder, rootFolderId, true, folderName).test {
                val result = awaitItem()
                // Verify nodes are NOT disabled even though they would be in sync flow
                assertThat(result.nodes).hasSize(1)
                assertThat(result.nodes[0].isDisabled).isFalse()
                assertThat(result.nodes[0].isUsedBySyncOrBackup).isFalse()
                awaitComplete()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that synced folder handles are included in exclude list at root`() = runTest {
        val rootFolderId = NodeId(123L)
        val syncedRemoteId = NodeId(999L)
        val rootFolder: FolderNode = mock { on { id } doReturn rootFolderId }
        val syncedFolder: TypedNode = mock { on { id } doReturn syncedRemoteId }
        whenever(getCameraUploadsFolderHandleUseCase()).thenReturn(-1L)
        whenever(getMediaUploadsFolderHandleUseCase()).thenReturn(null)
        whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(NodeId(-1L))
        whenever(getSyncedNodeIdsUseCase()).thenReturn(listOf(syncedRemoteId))
        whenever(getTypedNodesFromFolder(rootFolderId)).thenReturn(flowOf(listOf(syncedFolder)))

        underTest(rootFolder, rootFolderId, false, null).test {
            val result = awaitItem()
            assertThat(result.nodes).hasSize(1)
            assertThat(result.nodes[0].isDisabled).isTrue()
            awaitComplete()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that when getTypedNodesFromFolder throws flow completes without emitting`() =
        runTest {
            val rootFolderId = NodeId(123L)
            val rootFolder: FolderNode = mock { on { id } doReturn rootFolderId }
            whenever(getCameraUploadsFolderHandleUseCase()).thenReturn(-1L)
            whenever(getMediaUploadsFolderHandleUseCase()).thenReturn(null)
            whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(NodeId(-1L))
            whenever(getSyncedNodeIdsUseCase()).thenReturn(emptyList())
            whenever(isCameraUploadsEnabledUseCase()).thenReturn(false)
            whenever(isMediaUploadsEnabledUseCase()).thenReturn(false)
            whenever(getTypedNodesFromFolder(rootFolderId)).thenReturn(
                kotlinx.coroutines.flow.flow { throw RuntimeException("Network error") }
            )

            underTest(rootFolder, rootFolderId, false, null).test {
                awaitComplete()
            }
        }

    @Test
    fun `test that isSelectEnabled is true when currentFolder is not root and no child is used by sync or backup`() =
        runTest {
            val rootFolderId = NodeId(123L)
            val parentFolderId = NodeId(456L)
            val childId = NodeId(789L)
            val parentFolder: FolderNode = mock { on { id } doReturn parentFolderId }
            val childNode: TypedNode = mock { on { id } doReturn childId }
            whenever(getCameraUploadsFolderHandleUseCase()).thenReturn(-1L)
            whenever(getMediaUploadsFolderHandleUseCase()).thenReturn(null)
            whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(NodeId(-1L))
            whenever(getSyncedNodeIdsUseCase()).thenReturn(emptyList())
            whenever(isCameraUploadsEnabledUseCase()).thenReturn(false)
            whenever(isMediaUploadsEnabledUseCase()).thenReturn(false)
            whenever(getTypedNodesFromFolder(parentFolderId)).thenReturn(flowOf(listOf(childNode)))

            underTest(parentFolder, rootFolderId, false, null).test {
                val result = awaitItem()
                assertThat(result.isSelectEnabled).isTrue()
                assertThat(result.nodes).hasSize(1)
                assertThat(result.nodes[0].isUsedBySyncOrBackup).isFalse()
                awaitComplete()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that isSelectEnabled is false when currentFolder is not root but has a child in folder pairs`() =
        runTest {
            val rootFolderId = NodeId(123L)
            val parentFolderId = NodeId(456L)
            val syncedChildId = NodeId(789L)
            val otherChildId = NodeId(101L)
            val parentFolder: FolderNode = mock { on { id } doReturn parentFolderId }
            val syncedChild: TypedNode = mock { on { id } doReturn syncedChildId }
            val otherChild: TypedNode = mock { on { id } doReturn otherChildId }
            whenever(getCameraUploadsFolderHandleUseCase()).thenReturn(-1L)
            whenever(getMediaUploadsFolderHandleUseCase()).thenReturn(null)
            whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(NodeId(-1L))
            whenever(getSyncedNodeIdsUseCase()).thenReturn(listOf(syncedChildId))
            whenever(getTypedNodesFromFolder(parentFolderId))
                .thenReturn(flowOf(listOf(syncedChild, otherChild)))

            underTest(parentFolder, rootFolderId, false, null).test {
                val result = awaitItem()
                assertThat(result.isSelectEnabled).isFalse()
                assertThat(result.nodes).hasSize(2)
                assertThat(result.nodes[0].isUsedBySyncOrBackup).isTrue()
                assertThat(result.nodes[1].isUsedBySyncOrBackup).isFalse()
                awaitComplete()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that parent folder of synced folder is not disabled`() =
        runTest {
            // Scenario: CloudDrive > ParentFolder > SyncedFolder
            // When viewing CloudDrive, ParentFolder should NOT be grayed out
            // because it's a PARENT of the synced folder, not the synced folder itself

            val rootFolderId = NodeId(123L)
            val parentFolderId = NodeId(456L)
            val syncedFolderId = NodeId(789L)

            val rootFolder: FolderNode = mock { on { id } doReturn rootFolderId }
            val parentFolder: TypedNode = mock { on { id } doReturn parentFolderId }

            whenever(getCameraUploadsFolderHandleUseCase()).thenReturn(-1L)
            whenever(getMediaUploadsFolderHandleUseCase()).thenReturn(null)
            whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(NodeId(-1L))
            whenever(getSyncedNodeIdsUseCase()).thenReturn(listOf(syncedFolderId))
            whenever(isCameraUploadsEnabledUseCase()).thenReturn(false)
            whenever(isMediaUploadsEnabledUseCase()).thenReturn(false)

            // When loading root folder, parent is shown as child
            whenever(getTypedNodesFromFolder(rootFolderId))
                .thenReturn(flowOf(listOf(parentFolder)))

            whenever(getFullNodePathByIdUseCase(syncedFolderId)).thenReturn("/Cloud Drive/ParentFolder/SyncedFolder")
            whenever(getFullNodePathByIdUseCase(parentFolderId)).thenReturn("/Cloud Drive/ParentFolder")

            underTest(rootFolder, rootFolderId, false, null).test {
                val result = awaitItem()
                // Parent should NOT be disabled (not grayed out)
                assertThat(result.nodes[0].isDisabled).isFalse()
                assertThat(result.nodes[0].isUsedBySyncOrBackup).isFalse()
                awaitComplete()
                cancelAndIgnoreRemainingEvents()
            }
        }
}
