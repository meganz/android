package mega.privacy.android.domain.usecase.search

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.shares.ShareFolderNode
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.shares.MapNodeToShareUseCase
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class MapIncomingShareNodesUseCaseTest {

    private val nodeRepository: NodeRepository = mock()
    private val mapNodeToShareUseCase: MapNodeToShareUseCase = mock()

    private val underTest = MapIncomingShareNodesUseCase(
        nodeRepository = nodeRepository,
        mapNodeToShareUseCase = mapNodeToShareUseCase,
    )

    @Test
    fun `test that invoke wraps a root incoming share with its sharer and access`() = runTest {
        val rootNode = rootShare()
        val shareNode = mock<ShareFolderNode>()
        whenever(nodeRepository.getNodeAccessPermission(nodeId))
            .thenReturn(AccessPermission.READ)
        whenever(nodeRepository.getIncomingShareParentUserEmail(nodeId))
            .thenReturn("sharer@mega.co.nz")
        whenever(mapNodeToShareUseCase(eq(rootNode), anyOrNull())).thenReturn(shareNode)

        val actual = underTest(listOf(rootNode), invalidNodeHandle)

        verify(mapNodeToShareUseCase).invoke(
            eq(rootNode),
            argThat { share ->
                share?.user == "sharer@mega.co.nz" &&
                        share.access == AccessPermission.READ &&
                        share.nodeHandle == nodeId.longValue
            },
        )
        assertThat(actual).containsExactly(shareNode)
    }

    @Test
    fun `test that invoke leaves a node that has a parent in the account`() = runTest {
        val innerNode = mock<TypedFolderNode> {
            on { id }.thenReturn(nodeId)
            on { parentId }.thenReturn(NodeId(99L))
        }

        val actual = underTest(listOf(innerNode), invalidNodeHandle)

        verify(nodeRepository, never()).getNodeAccessPermission(any())
        verify(mapNodeToShareUseCase, never()).invoke(any(), anyOrNull())
        assertThat(actual).containsExactly(innerNode)
    }

    @Test
    fun `test that invoke leaves a root incoming share that grants no access`() = runTest {
        val rootNode = rootShare()
        whenever(nodeRepository.getNodeAccessPermission(nodeId)).thenReturn(null)

        val actual = underTest(listOf(rootNode), invalidNodeHandle)

        verify(mapNodeToShareUseCase, never()).invoke(any(), anyOrNull())
        assertThat(actual).containsExactly(rootNode)
    }

    @Test
    fun `test that invoke leaves a root incoming share when the share mapping fails`() = runTest {
        val rootNode = rootShare()
        whenever(nodeRepository.getNodeAccessPermission(nodeId))
            .thenReturn(AccessPermission.READ)
        whenever(nodeRepository.getIncomingShareParentUserEmail(nodeId)).thenReturn(null)
        whenever(mapNodeToShareUseCase(eq(rootNode), anyOrNull()))
            .thenThrow(IllegalStateException("No share for the node"))

        val actual = underTest(listOf(rootNode), invalidNodeHandle)

        assertThat(actual).containsExactly(rootNode)
    }

    private fun rootShare() = mock<TypedFolderNode> {
        on { id }.thenReturn(nodeId)
        on { parentId }.thenReturn(invalidNodeHandle)
    }

    private companion object {
        val invalidNodeHandle = NodeId(-1L)
        val nodeId = NodeId(123L)
    }
}
