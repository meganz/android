package mega.privacy.android.core.nodecomponents.sheet.options.loader

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFile
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.domain.usecase.node.publiclink.MapTypedNodeToPublicLinkUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullAndEmptySource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FileLinkNodeOptionsNodeLoaderTest {

    private lateinit var underTest: FileLinkNodeOptionsNodeLoader

    private val getPublicNodeUseCase = mock<GetPublicNodeUseCase>()
    private val mapTypedNodeToPublicLinkUseCase = mock<MapTypedNodeToPublicLinkUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()

    private val nodeId = NodeId(1L)
    private val url = "https://mega.nz/file/abc#key"

    @BeforeAll
    fun setUp() {
        underTest = FileLinkNodeOptionsNodeLoader(
            getPublicNodeUseCase = getPublicNodeUseCase,
            mapTypedNodeToPublicLinkUseCase = mapTypedNodeToPublicLinkUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getPublicNodeUseCase, mapTypedNodeToPublicLinkUseCase, getNodeByIdUseCase)
    }

    @Test
    fun `test that supportedSourceTypes returns file link`() {
        assertThat(underTest.supportedSourceTypes).containsExactly(NodeSourceType.FILE_LINK)
    }

    @Test
    fun `test that load returns the public link node when publicLinkUrl is set`() = runTest {
        val publicNode = mock<TypedFileNode>()
        val publicLinkNode = mock<PublicLinkFile>()
        whenever(getPublicNodeUseCase(url)).thenReturn(publicNode)
        whenever(mapTypedNodeToPublicLinkUseCase(publicNode)).thenReturn(publicLinkNode)

        assertThat(underTest.load(request(publicLinkUrl = url)))
            .isEqualTo(NodeOptionsNode(node = publicLinkNode, isOwnedByAnotherUser = false))
        verifyNoInteractions(getNodeByIdUseCase)
    }

    @Test
    fun `test that load returns null when getPublicNodeUseCase throws`() = runTest {
        whenever(getPublicNodeUseCase(url)).thenThrow(RuntimeException())

        assertThat(underTest.load(request(publicLinkUrl = url))).isNull()
        verifyNoInteractions(getNodeByIdUseCase)
    }

    @ParameterizedTest(name = "publicLinkUrl: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = [" "])
    fun `test that load returns the node by id when publicLinkUrl is null or blank`(
        publicLinkUrl: String?,
    ) = runTest {
        val node = mock<TypedFileNode>()
        whenever(getNodeByIdUseCase(nodeId)).thenReturn(node)

        assertThat(underTest.load(request(publicLinkUrl = publicLinkUrl)))
            .isEqualTo(NodeOptionsNode(node = node, isOwnedByAnotherUser = false))
        verifyNoInteractions(getPublicNodeUseCase)
    }

    @Test
    fun `test that load returns null when getNodeByIdUseCase returns null`() = runTest {
        whenever(getNodeByIdUseCase(nodeId)).thenReturn(null)

        assertThat(underTest.load(request(publicLinkUrl = null))).isNull()
    }

    @Test
    fun `test that load returns null when getNodeByIdUseCase throws`() = runTest {
        whenever(getNodeByIdUseCase(any(), any())).thenThrow(RuntimeException())

        assertThat(underTest.load(request(publicLinkUrl = null))).isNull()
    }

    private fun request(publicLinkUrl: String?) = NodeOptionsNodeRequest(
        nodeId = nodeId,
        chatId = null,
        msgId = null,
        publicLinkUrl = publicLinkUrl,
        localFilePath = null,
        serializedData = null,
    )
}
