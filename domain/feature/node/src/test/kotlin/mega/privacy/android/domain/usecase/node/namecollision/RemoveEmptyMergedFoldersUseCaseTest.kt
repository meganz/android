package mega.privacy.android.domain.usecase.node.namecollision

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.filenode.MoveNodeToRubbishBinUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class RemoveEmptyMergedFoldersUseCaseTest {
    private lateinit var underTest: RemoveEmptyMergedFoldersUseCase

    private val nodeRepository = mock<NodeRepository>()
    private val moveNodeToRubbishBinUseCase = mock<MoveNodeToRubbishBinUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = RemoveEmptyMergedFoldersUseCase(
            nodeRepository = nodeRepository,
            moveNodeToRubbishBinUseCase = moveNodeToRubbishBinUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(nodeRepository, moveNodeToRubbishBinUseCase)
    }

    @Test
    fun `test that invoke moves a merged folder to the rubbish bin when it has no children`() =
        runTest {
            stubFolder(100L)

            underTest(listOf(NodeId(100L)))

            verify(moveNodeToRubbishBinUseCase).invoke(NodeId(100L))
            verifyNoMoreInteractions(moveNodeToRubbishBinUseCase)
        }

    @Test
    fun `test that invoke moves only the top-most folder when every merged folder is empty`() =
        runTest {
            stubFolder(100L, folder(101L))
            stubFolder(101L, folder(102L))
            stubFolder(102L)

            underTest(listOf(NodeId(101L), NodeId(100L), NodeId(102L)))

            verify(moveNodeToRubbishBinUseCase).invoke(NodeId(100L))
            verifyNoMoreInteractions(moveNodeToRubbishBinUseCase)
        }

    @Test
    fun `test that invoke moves a folder that only contains empty folders that were not merged`() =
        runTest {
            stubFolder(100L, folder(200L))
            stubFolder(200L, folder(201L))
            stubFolder(201L)

            underTest(listOf(NodeId(100L)))

            verify(moveNodeToRubbishBinUseCase).invoke(NodeId(100L))
            verifyNoMoreInteractions(moveNodeToRubbishBinUseCase)
        }

    @Test
    fun `test that invoke keeps a folder and its ancestors when a file is deep inside`() =
        runTest {
            stubFolder(100L, folder(101L))
            stubFolder(101L, folder(102L))
            stubFolder(102L, file(103L))

            underTest(listOf(NodeId(100L), NodeId(101L), NodeId(102L)))

            verifyNoInteractions(moveNodeToRubbishBinUseCase)
        }

    @Test
    fun `test that invoke moves a nested empty folder when its parent keeps a file`() = runTest {
        stubFolder(100L, folder(101L), file(103L))
        stubFolder(101L)

        underTest(listOf(NodeId(100L), NodeId(101L)))

        verify(moveNodeToRubbishBinUseCase).invoke(NodeId(101L))
        verifyNoMoreInteractions(moveNodeToRubbishBinUseCase)
    }

    @Test
    fun `test that invoke ignores a merged folder when it no longer exists`() = runTest {
        whenever(nodeRepository.getNodeById(NodeId(100L))).thenReturn(null)
        stubFolder(200L)

        underTest(listOf(NodeId(100L), NodeId(200L)))

        verify(moveNodeToRubbishBinUseCase).invoke(NodeId(200L))
        verifyNoMoreInteractions(moveNodeToRubbishBinUseCase)
    }

    @Test
    fun `test that invoke ignores a merged node when it is not a folder`() = runTest {
        val file = file(100L)
        whenever(nodeRepository.getNodeById(NodeId(100L))).thenReturn(file)

        underTest(listOf(NodeId(100L)))

        verifyNoInteractions(moveNodeToRubbishBinUseCase)
    }

    @Test
    fun `test that invoke moves the other folders when moving one folder fails`() = runTest {
        stubFolder(100L)
        stubFolder(200L)
        whenever(moveNodeToRubbishBinUseCase(NodeId(100L)))
            .thenAnswer { throw RuntimeException() }

        underTest(listOf(NodeId(100L), NodeId(200L)))

        verify(moveNodeToRubbishBinUseCase).invoke(NodeId(200L))
    }

    @Test
    fun `test that invoke checks the other folders when reading one folder fails`() = runTest {
        whenever(nodeRepository.getNodeById(NodeId(100L))).thenAnswer { throw RuntimeException() }
        stubFolder(200L)

        underTest(listOf(NodeId(100L), NodeId(200L)))

        verify(moveNodeToRubbishBinUseCase).invoke(NodeId(200L))
        verifyNoMoreInteractions(moveNodeToRubbishBinUseCase)
    }

    @Test
    fun `test that invoke does nothing when the list is empty`() = runTest {
        underTest(emptyList())

        verifyNoInteractions(nodeRepository, moveNodeToRubbishBinUseCase)
    }

    private suspend fun stubFolder(handle: Long, vararg children: UnTypedNode) {
        val folder = folder(handle)
        whenever(nodeRepository.getNodeById(NodeId(handle))).thenReturn(folder)
        whenever(nodeRepository.getNodeChildren(NodeId(handle))).thenReturn(children.toList())
    }

    private fun folder(handle: Long) = mock<FolderNode> {
        on { id } doReturn NodeId(handle)
    }

    private fun file(handle: Long) = mock<FileNode> {
        on { id } doReturn NodeId(handle)
    }
}
