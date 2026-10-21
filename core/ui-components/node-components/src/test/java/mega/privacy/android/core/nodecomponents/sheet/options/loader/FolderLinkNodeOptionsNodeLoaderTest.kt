package mega.privacy.android.core.nodecomponents.sheet.options.loader

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFolder
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeFromSerializedDataUseCase
import mega.privacy.android.domain.usecase.node.GetPublicNodeByIdUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FolderLinkNodeOptionsNodeLoaderTest {

    private lateinit var underTest: FolderLinkNodeOptionsNodeLoader

    private val getPublicNodeByIdUseCase = mock<GetPublicNodeByIdUseCase>()
    private val getPublicNodeFromSerializedDataUseCase =
        mock<GetPublicNodeFromSerializedDataUseCase>()

    private val nodeId = NodeId(1L)
    private val serializedData = "serializedData"

    @BeforeAll
    fun setUp() {
        underTest = FolderLinkNodeOptionsNodeLoader(
            getPublicNodeByIdUseCase = getPublicNodeByIdUseCase,
            getPublicNodeFromSerializedDataUseCase = getPublicNodeFromSerializedDataUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getPublicNodeByIdUseCase, getPublicNodeFromSerializedDataUseCase)
    }

    @Test
    fun `test that supportedSourceTypes returns folder link`() {
        assertThat(underTest.supportedSourceTypes).containsExactly(NodeSourceType.FOLDER_LINK)
    }

    @Test
    fun `test that load returns the node when getPublicNodeByIdUseCase finds it`() = runTest {
        val node = mock<TypedFolderNode>()
        whenever(getPublicNodeByIdUseCase(nodeId)).thenReturn(node)

        assertThat(underTest.load(request(serializedData)))
            .isEqualTo(NodeOptionsNode(node = node, isOwnedByAnotherUser = false))
        verifyNoInteractions(getPublicNodeFromSerializedDataUseCase)
    }

    @Test
    fun `test that load returns the serialized node when getPublicNodeByIdUseCase returns null`() =
        runTest {
            val node = mock<PublicLinkFolder>()
            whenever(getPublicNodeByIdUseCase(nodeId)).thenReturn(null)
            whenever(getPublicNodeFromSerializedDataUseCase(serializedData)).thenReturn(node)

            assertThat(underTest.load(request(serializedData)))
                .isEqualTo(NodeOptionsNode(node = node, isOwnedByAnotherUser = false))
        }

    @Test
    fun `test that load returns null when no node is found and serializedData is null`() =
        runTest {
            whenever(getPublicNodeByIdUseCase(nodeId)).thenReturn(null)

            assertThat(underTest.load(request(serializedData = null))).isNull()
            verifyNoInteractions(getPublicNodeFromSerializedDataUseCase)
        }

    @Test
    fun `test that load returns null when getPublicNodeFromSerializedDataUseCase returns null`() =
        runTest {
            whenever(getPublicNodeByIdUseCase(nodeId)).thenReturn(null)
            whenever(getPublicNodeFromSerializedDataUseCase(serializedData)).thenReturn(null)

            assertThat(underTest.load(request(serializedData))).isNull()
        }

    @Test
    fun `test that load returns null without the serialized fallback when getPublicNodeByIdUseCase throws`() =
        runTest {
            whenever(getPublicNodeByIdUseCase(nodeId)).thenThrow(RuntimeException())

            assertThat(underTest.load(request(serializedData))).isNull()
            verifyNoInteractions(getPublicNodeFromSerializedDataUseCase)
        }

    @Test
    fun `test that load returns null when getPublicNodeFromSerializedDataUseCase throws`() =
        runTest {
            whenever(getPublicNodeByIdUseCase(nodeId)).thenReturn(null)
            whenever(getPublicNodeFromSerializedDataUseCase(serializedData))
                .thenThrow(RuntimeException())

            assertThat(underTest.load(request(serializedData))).isNull()
        }

    private fun request(serializedData: String?) = NodeOptionsNodeRequest(
        nodeId = nodeId,
        chatId = null,
        msgId = null,
        publicLinkUrl = null,
        localFilePath = null,
        serializedData = serializedData,
    )
}
