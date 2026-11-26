package mega.privacy.android.domain.usecase.node

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetParentFolderIdUseCaseTest {
    private val nodeRepository = mock<NodeRepository>()
    private val underTest = GetParentFolderIdUseCase(nodeRepository)

    @BeforeEach
    fun resetMocks() {
        reset(nodeRepository)
    }

    @Test
    fun `test that invoke returns the parent id when the parent is a folder`() = runTest {
        val folderId = NodeId(100L)
        val node = mock<Node> { on { parentId }.thenReturn(folderId) }
        val folder = mock<FolderNode>()
        whenever(nodeRepository.getNodeById(folderId)).thenReturn(folder)

        assertThat(underTest(node)).isEqualTo(folderId)
    }

    @Test
    fun `test that invoke returns the folder above the newer versions when the node is an old version`() =
        runTest {
            val newestVersionId = NodeId(200L)
            val newerVersionId = NodeId(300L)
            val folderId = NodeId(100L)
            val node = mock<Node> { on { parentId }.thenReturn(newerVersionId) }
            val newerVersion = mock<FileNode>()
            val newestVersion = mock<FileNode>()
            val folder = mock<FolderNode>()
            whenever(nodeRepository.getNodeById(newerVersionId)).thenReturn(newerVersion)
            whenever(nodeRepository.getParentNodeId(newerVersionId)).thenReturn(newestVersionId)
            whenever(nodeRepository.getNodeById(newestVersionId)).thenReturn(newestVersion)
            whenever(nodeRepository.getParentNodeId(newestVersionId)).thenReturn(folderId)
            whenever(nodeRepository.getNodeById(folderId)).thenReturn(folder)

            assertThat(underTest(node)).isEqualTo(folderId)
        }

    @Test
    fun `test that invoke returns the invalid parent id when the node has no parent`() = runTest {
        val node = mock<Node> { on { parentId }.thenReturn(NodeId(-1L)) }

        assertThat(underTest(node)).isEqualTo(NodeId(-1L))
    }
}
