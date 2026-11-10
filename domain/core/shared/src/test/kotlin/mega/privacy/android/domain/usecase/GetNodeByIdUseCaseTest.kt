package mega.privacy.android.domain.usecase

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class GetNodeByIdUseCaseTest {
    lateinit var underTest: GetNodeByIdUseCase
    private val nodeRepository = mock<NodeRepository>()
    private val addNodeType = mock<AddNodeType>()

    private val unTypeNode = mock<FolderNode>()

    @Before
    fun setUp() {
        underTest = GetNodeByIdUseCase(nodeRepository, addNodeType)
    }

    @Test
    fun `test that the AddNodeType has been invoked`() =
        runTest {
            val id = NodeId(1L)
            whenever(nodeRepository.getNodeById(id)).thenReturn(unTypeNode)

            underTest(id)

            verify(addNodeType, times(1)).invoke(unTypeNode)
        }

    @Test
    fun `test that invoke keeps sensitive children in the folder counts by default`() = runTest {
        val id = NodeId(1L)

        underTest(id)

        verify(nodeRepository).getNodeById(nodeId = id, excludeSensitives = false)
    }

    @Test
    fun `test that invoke asks the repository to leave sensitive children out of the folder counts when asked`() =
        runTest {
            val id = NodeId(1L)

            underTest(id, excludeSensitives = true)

            verify(nodeRepository).getNodeById(nodeId = id, excludeSensitives = true)
        }
}