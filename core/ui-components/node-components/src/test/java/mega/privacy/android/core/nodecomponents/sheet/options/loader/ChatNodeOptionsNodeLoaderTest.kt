package mega.privacy.android.core.nodecomponents.sheet.options.loader

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.node.chat.GetChatFileUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatNodeOptionsNodeLoaderTest {

    private lateinit var underTest: ChatNodeOptionsNodeLoader

    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val getChatFileUseCase = mock<GetChatFileUseCase>()

    private val nodeId = NodeId(1L)
    private val chatId = 100L
    private val msgId = 200L

    @BeforeAll
    fun setUp() {
        underTest = ChatNodeOptionsNodeLoader(
            getNodeByIdUseCase = getNodeByIdUseCase,
            getChatFileUseCase = getChatFileUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getNodeByIdUseCase, getChatFileUseCase)
    }

    @Test
    fun `test that supportedSourceTypes returns chat`() {
        assertThat(underTest.supportedSourceTypes).containsExactly(NodeSourceType.CHAT)
    }

    @Test
    fun `test that load returns a node owned by the current user when getNodeByIdUseCase finds it`() =
        runTest {
            val node = mock<TypedFileNode>()
            whenever(getNodeByIdUseCase(nodeId)).thenReturn(node)

            assertThat(underTest.load(request(chatId, msgId)))
                .isEqualTo(NodeOptionsNode(node = node, isOwnedByAnotherUser = false))
            verifyNoInteractions(getChatFileUseCase)
        }

    @Test
    fun `test that load returns a node owned by another user when only getChatFileUseCase finds it`() =
        runTest {
            val chatFile = mock<ChatDefaultFile>()
            whenever(getNodeByIdUseCase(nodeId)).thenReturn(null)
            whenever(getChatFileUseCase(chatId, msgId)).thenReturn(chatFile)

            assertThat(underTest.load(request(chatId, msgId)))
                .isEqualTo(NodeOptionsNode(node = chatFile, isOwnedByAnotherUser = true))
        }

    @Test
    fun `test that load returns null when getChatFileUseCase returns null`() = runTest {
        whenever(getNodeByIdUseCase(nodeId)).thenReturn(null)
        whenever(getChatFileUseCase(chatId, msgId)).thenReturn(null)

        assertThat(underTest.load(request(chatId, msgId))).isNull()
    }

    @Test
    fun `test that load returns null without the chat file lookup when chatId is null`() =
        runTest {
            whenever(getNodeByIdUseCase(nodeId)).thenReturn(null)

            assertThat(underTest.load(request(chatId = null, msgId = msgId))).isNull()
            verifyNoInteractions(getChatFileUseCase)
        }

    @Test
    fun `test that load returns null without the chat file lookup when msgId is null`() =
        runTest {
            whenever(getNodeByIdUseCase(nodeId)).thenReturn(null)

            assertThat(underTest.load(request(chatId = chatId, msgId = null))).isNull()
            verifyNoInteractions(getChatFileUseCase)
        }

    @Test
    fun `test that load returns null without the chat file lookup when getNodeByIdUseCase throws`() =
        runTest {
            whenever(getNodeByIdUseCase(nodeId)).thenThrow(RuntimeException())

            assertThat(underTest.load(request(chatId, msgId))).isNull()
            verifyNoInteractions(getChatFileUseCase)
        }

    @Test
    fun `test that load returns null when getChatFileUseCase throws`() = runTest {
        whenever(getNodeByIdUseCase(nodeId)).thenReturn(null)
        whenever(getChatFileUseCase(any(), any(), any())).thenThrow(RuntimeException())

        assertThat(underTest.load(request(chatId, msgId))).isNull()
    }

    private fun request(chatId: Long?, msgId: Long?) = NodeOptionsNodeRequest(
        nodeId = nodeId,
        chatId = chatId,
        msgId = msgId,
        publicLinkUrl = null,
        localFilePath = null,
        serializedData = null,
    )
}
