package mega.privacy.android.data.mapper.node

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.FolderTypeData
import mega.privacy.android.domain.entity.Offline
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import nz.mega.sdk.MegaNode
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class TypedNodeMapperTest {

    private val nodeMapper: NodeMapper = mock()
    private val folderTypeMapper: FolderTypeMapper = mock()

    private val underTest = TypedNodeMapper(
        nodeMapper = nodeMapper,
        folderTypeMapper = folderTypeMapper,
    )

    @Test
    fun `test that invoke maps every node of the list`() = runTest {
        val first = sdkNode(1L)
        val second = sdkNode(2L)
        val firstNode = mock<TypedFileNode>()
        val secondNode = mock<TypedFileNode>()
        stubNodeMapper(first, firstNode)
        stubNodeMapper(second, secondNode)

        val actual = underTest(listOf(first, second), folderTypeData = null)

        assertThat(actual).containsExactly(firstNode, secondNode).inOrder()
    }

    @Test
    fun `test that invoke leaves out a node that cannot be mapped`() = runTest {
        val mappable = sdkNode(1L)
        val unmappable = sdkNode(2L)
        val mappedNode = mock<TypedFileNode>()
        stubNodeMapper(mappable, mappedNode)
        stubNodeMapper(unmappable, null)

        val actual = underTest(listOf(mappable, unmappable), folderTypeData = null)

        assertThat(actual).containsExactly(mappedNode)
    }

    @Test
    fun `test that invoke passes the offline state of each node`() = runTest {
        val megaNode = sdkNode(7L)
        val offline = mock<Offline>()
        stubNodeMapper(megaNode, mock<TypedFileNode>())

        underTest(
            megaNodes = listOf(megaNode),
            folderTypeData = null,
            offlineItems = mapOf("7" to offline),
        )

        verify(nodeMapper).invoke(
            megaNode = megaNode,
            fromFolderLink = false,
            requireSerializedData = false,
            offline = offline,
            syncedNodeIds = null,
        )
    }

    @Test
    fun `test that invoke tells the node mapper when the nodes come from a folder link`() =
        runTest {
            val megaNode = sdkNode(7L)
            stubNodeMapper(megaNode, mock<TypedFileNode>())

            underTest(listOf(megaNode), folderTypeData = null, fromFolderLink = true)

            verify(nodeMapper).invoke(
                megaNode = megaNode,
                fromFolderLink = true,
                requireSerializedData = false,
                offline = null,
                syncedNodeIds = null,
            )
        }

    @Test
    fun `test that invoke passes the synced node ids of the folder type data`() = runTest {
        val megaNode = sdkNode(7L)
        val syncedNodeIds = setOf(NodeId(11L))
        val folderTypeData = mock<FolderTypeData> {
            on { this.syncedNodeIds } doReturn syncedNodeIds
        }
        stubNodeMapper(megaNode, mock<TypedFileNode>())

        underTest(listOf(megaNode), folderTypeData = folderTypeData)

        verify(nodeMapper).invoke(
            megaNode = megaNode,
            fromFolderLink = false,
            requireSerializedData = false,
            offline = null,
            syncedNodeIds = syncedNodeIds,
        )
    }

    @Test
    fun `test that invoke tells the node mapper to leave sensitive children out of the counts when asked`() =
        runTest {
            val megaNode = sdkNode(7L)
            stubNodeMapper(megaNode, mock<TypedFileNode>())

            underTest(listOf(megaNode), folderTypeData = null, excludeSensitives = true)

            verify(nodeMapper).invoke(
                megaNode = megaNode,
                fromFolderLink = false,
                requireSerializedData = false,
                offline = null,
                syncedNodeIds = null,
                excludeSensitives = true,
            )
        }

    private suspend fun stubNodeMapper(megaNode: MegaNode, result: TypedFileNode?) {
        whenever(
            nodeMapper(eq(megaNode), any(), any(), anyOrNull(), anyOrNull(), any())
        ).thenReturn(result)
    }

    private fun sdkNode(handle: Long): MegaNode = mock { on { this.handle } doReturn handle }
}
