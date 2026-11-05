package mega.privacy.android.domain.usecase.folderlink

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.folderlink.FetchNodeRequestResult
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.exception.FetchFolderNodesException
import mega.privacy.android.domain.repository.FolderLinkRepository
import mega.privacy.android.domain.usecase.AddNodeType
import org.junit.Assert
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FetchFolderNodesUseCaseTest {
    private lateinit var underTest: FetchFolderNodesUseCase
    private val repository: FolderLinkRepository = mock()
    private val addNodeType: AddNodeType = mock()
    private val getFolderLinkChildrenNodesUseCase: GetFolderLinkChildrenNodesUseCase = mock()
    private val getFolderParentNodeUseCase: GetFolderParentNodeUseCase = mock()
    private val unTypeNode = mock<FolderNode>()
    private val typedFolderNode = mock<TypedFolderNode>()
    private val typedNode = mock<TypedFileNode>()
    private val typedNodeList = mock<List<TypedFolderNode>>()

    @BeforeAll
    fun setUp() {
        underTest =
            FetchFolderNodesUseCase(
                folderLinkRepository = repository,
                addNodeType = addNodeType,
                getFolderLinkChildrenNodesUseCase = getFolderLinkChildrenNodesUseCase,
                getFolderParentNodeUseCase = getFolderParentNodeUseCase
            )
    }

    @BeforeEach
    fun resetMock() {
        reset(
            repository,
            addNodeType,
            getFolderLinkChildrenNodesUseCase,
            getFolderParentNodeUseCase
        )
    }

    @Test
    fun `Test that addNodeType and getChildrenNodes are invoked`() =
        runTest {
            val folderSubHandle = "123"
            val nodeHandle = 1234L
            val result = FetchNodeRequestResult(nodeHandle, false)
            whenever(repository.fetchNodes()).thenReturn(result)
            whenever(repository.getRootNode()).thenReturn(unTypeNode)
            whenever(addNodeType(unTypeNode)).thenReturn(typedFolderNode)
            whenever(
                getFolderLinkChildrenNodesUseCase(
                    any(),
                    anyOrNull()
                )
            ).thenReturn(typedNodeList)

            val folderNodesResult = underTest(folderSubHandle)
            verify(addNodeType, times(1)).invoke(unTypeNode)
            verify(getFolderLinkChildrenNodesUseCase, times(1)).invoke(any(), anyOrNull())
            assertThat(folderNodesResult.currentNodeId).isEqualTo(NodeId(nodeHandle))
        }

    @Test
    fun `test that the children are not read when loadChildren is false`() = runTest {
        val result = FetchNodeRequestResult(1234L, false)
        whenever(repository.fetchNodes()).thenReturn(result)
        whenever(repository.getRootNode()).thenReturn(unTypeNode)
        whenever(addNodeType(unTypeNode)).thenReturn(typedFolderNode)

        val folderNodesResult = underTest(folderSubHandle = null, loadChildren = false)

        verify(getFolderLinkChildrenNodesUseCase, never()).invoke(any(), anyOrNull())
        assertThat(folderNodesResult.childrenNodes).isEmpty()
        assertThat(folderNodesResult.parentNode).isEqualTo(typedFolderNode)
    }

    @Test
    fun `test that currentNodeId is set from the fetched node handle`() = runTest {
        val folderSubHandle = "123"
        val nodeHandle = 1234L
        val result = FetchNodeRequestResult(nodeHandle, false)
        whenever(repository.fetchNodes()).thenReturn(result)
        whenever(repository.getRootNode()).thenReturn(unTypeNode)
        whenever(addNodeType(unTypeNode)).thenReturn(typedFolderNode)
        whenever(getFolderLinkChildrenNodesUseCase(any(), anyOrNull())).thenReturn(typedNodeList)

        val folderNodesResult = underTest(folderSubHandle)

        assertThat(folderNodesResult.currentNodeId).isEqualTo(NodeId(nodeHandle))
    }

    @Test
    fun `Test that on getting flag value as true InvalidDecryptionKey exception is thrown`() =
        runTest {
            val folderSubHandle = "123"
            val nodeHandle = 1234L
            val result = FetchNodeRequestResult(nodeHandle, true)
            whenever(repository.fetchNodes()).thenReturn(result)
            whenever(repository.getRootNode()).thenReturn(unTypeNode)

            Assert.assertThrows(FetchFolderNodesException.InvalidDecryptionKey::class.java) {
                runBlocking { underTest(folderSubHandle) }
            }
        }

    @Test
    fun `Test that on getting root node as null GenericError exception is thrown`() = runTest {
        val folderSubHandle = "123"
        val nodeHandle = 1234L
        val result = FetchNodeRequestResult(nodeHandle, false)
        whenever(repository.fetchNodes()).thenReturn(result)
        whenever(repository.getRootNode()).thenReturn(null)

        Assert.assertThrows(FetchFolderNodesException.GenericError::class.java) {
            runBlocking { underTest(folderSubHandle) }
        }
    }

    @Test
    fun `Test that getFolderLinkNode is invoked on valid rootNode and folderSubHandle`() = runTest {
        val folderSubHandle = "123"
        val nodeHandle = 1234L
        val result = FetchNodeRequestResult(nodeHandle, false)
        whenever(repository.fetchNodes()).thenReturn(result)
        whenever(repository.getRootNode()).thenReturn(unTypeNode)
        whenever(addNodeType(unTypeNode)).thenReturn(typedFolderNode)
        whenever(getFolderLinkChildrenNodesUseCase(any(), anyOrNull())).thenReturn(typedNodeList)

        underTest(folderSubHandle)
        verify(addNodeType, times(1)).invoke(unTypeNode)
        verify(repository).getFolderLinkNode(folderSubHandle)
    }

    @Test
    fun `Test that on root node not able to cast GenericError exception is thrown`() = runTest {
        val folderSubHandle = "123"
        val nodeHandle = 1234L
        val result = FetchNodeRequestResult(nodeHandle, false)
        whenever(repository.fetchNodes()).thenReturn(result)
        whenever(repository.getRootNode()).thenReturn(unTypeNode)
        whenever(addNodeType(unTypeNode)).thenReturn(typedNode)

        Assert.assertThrows(FetchFolderNodesException.GenericError::class.java) {
            runBlocking { underTest(folderSubHandle) }
        }
    }

    @Test
    fun `test that when the folderSubHandle is File, the functions are invoked as expected`() =
        runTest {
            val folderSubHandle = "123"
            val nodeHandle = 1234L
            val result = FetchNodeRequestResult(nodeHandle, false)
            val parentId = NodeId(5678L)
            val typedFileNode = mock<TypedFileNode> {
                on { id }.thenReturn(parentId)
            }
            val testUnTypedNode = mock<FileNode>()
            val testParentNode = mock<TypedFolderNode> {
                on { id }.thenReturn(parentId)
            }

            whenever(repository.fetchNodes()).thenReturn(result)
            whenever(repository.getRootNode()).thenReturn(unTypeNode)
            whenever(addNodeType(unTypeNode)).thenReturn(typedFolderNode)
            whenever(repository.getFolderLinkNode(folderSubHandle)).thenReturn(testUnTypedNode)
            whenever(addNodeType(testUnTypedNode)).thenReturn(typedFileNode)
            whenever(getFolderParentNodeUseCase(parentId)).thenReturn(testParentNode)
            whenever(
                getFolderLinkChildrenNodesUseCase(
                    any(),
                    anyOrNull()
                )
            ).thenReturn(typedNodeList)

            underTest(folderSubHandle)
            verify(addNodeType, times(1)).invoke(unTypeNode)
            verify(addNodeType, times(1)).invoke(testUnTypedNode)
            verify(getFolderLinkChildrenNodesUseCase, times(1)).invoke(any(), anyOrNull())
        }

    @Test
    fun `test that subHandleFileNode is the file and parentNode its parent when the sub-handle is a file`() =
        runTest {
            val folderSubHandle = "123"
            val parentId = NodeId(5678L)
            val fileNode = mock<TypedFileNode> {
                on { id }.thenReturn(NodeId(91L))
            }
            val unTypedFileNode = mock<FileNode>()
            val parentNode = mock<TypedFolderNode> {
                on { id }.thenReturn(parentId)
            }
            whenever(repository.fetchNodes()).thenReturn(FetchNodeRequestResult(1234L, false))
            whenever(repository.getRootNode()).thenReturn(unTypeNode)
            whenever(addNodeType(unTypeNode)).thenReturn(typedFolderNode)
            whenever(repository.getFolderLinkNode(folderSubHandle)).thenReturn(unTypedFileNode)
            whenever(addNodeType(unTypedFileNode)).thenReturn(fileNode)
            whenever(getFolderParentNodeUseCase(NodeId(91L))).thenReturn(parentNode)

            val actual = underTest(folderSubHandle, loadChildren = false)

            assertThat(actual.subHandleFileNode).isEqualTo(fileNode)
            assertThat(actual.parentNode).isEqualTo(parentNode)
        }

    @Test
    fun `test that subHandleFileNode is null when the sub-handle is a folder`() = runTest {
        val folderSubHandle = "123"
        val subFolder = mock<TypedFolderNode> {
            on { id }.thenReturn(NodeId(77L))
        }
        val unTypedFolderNode = mock<FolderNode>()
        whenever(repository.fetchNodes()).thenReturn(FetchNodeRequestResult(1234L, false))
        whenever(repository.getRootNode()).thenReturn(unTypeNode)
        whenever(addNodeType(unTypeNode)).thenReturn(typedFolderNode)
        whenever(repository.getFolderLinkNode(folderSubHandle)).thenReturn(unTypedFolderNode)
        whenever(addNodeType(unTypedFolderNode)).thenReturn(subFolder)

        val actual = underTest(folderSubHandle, loadChildren = false)

        assertThat(actual.subHandleFileNode).isNull()
        assertThat(actual.parentNode).isEqualTo(subFolder)
    }
}