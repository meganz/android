package mega.privacy.android.core.nodecomponents.sheet.options.loader

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CloudNodeOptionsNodeLoaderTest {

    private lateinit var underTest: CloudNodeOptionsNodeLoader

    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()

    private val sources = setOf(NodeSourceType.CLOUD_DRIVE, NodeSourceType.RUBBISH_BIN)
    private val nodeId = NodeId(1L)
    private val request = NodeOptionsNodeRequest(
        nodeId = nodeId,
        chatId = null,
        msgId = null,
        publicLinkUrl = null,
        localFilePath = null,
        serializedData = null,
    )

    @BeforeAll
    fun setUp() {
        underTest = CloudNodeOptionsNodeLoader(
            supportedSourceTypes = sources,
            getNodeByIdUseCase = getNodeByIdUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getNodeByIdUseCase)
    }

    @Test
    fun `test that supportedSourceTypes returns the injected sources`() {
        assertThat(underTest.supportedSourceTypes).isEqualTo(sources)
    }

    @Test
    fun `test that load returns the node when getNodeByIdUseCase finds it`() = runTest {
        val node = mock<TypedFileNode>()
        whenever(getNodeByIdUseCase(nodeId)).thenReturn(node)

        assertThat(underTest.load(request))
            .isEqualTo(NodeOptionsNode(node = node, isOwnedByAnotherUser = false))
    }

    @Test
    fun `test that load asks for the node with the sensitivity flag of the request`() = runTest {
        whenever(getNodeByIdUseCase(nodeId, true)).thenReturn(mock<TypedFileNode>())

        underTest.load(request.copy(excludeSensitives = true))

        verify(getNodeByIdUseCase).invoke(id = nodeId, excludeSensitives = true)
    }

    @Test
    fun `test that load returns null when getNodeByIdUseCase returns null`() = runTest {
        whenever(getNodeByIdUseCase(nodeId)).thenReturn(null)

        assertThat(underTest.load(request)).isNull()
    }

    @Test
    fun `test that load returns null when getNodeByIdUseCase throws`() = runTest {
        whenever(getNodeByIdUseCase(nodeId)).thenThrow(RuntimeException())

        assertThat(underTest.load(request)).isNull()
    }
}
