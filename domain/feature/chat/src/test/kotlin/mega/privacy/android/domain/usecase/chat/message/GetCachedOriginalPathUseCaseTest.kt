package mega.privacy.android.domain.usecase.chat.message

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.chat.ChatImageFile
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.chat.ChatMessageRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetCachedOriginalPathUseCaseTest {
    private lateinit var underTest: GetCachedOriginalPathUseCase

    private val chatMessageRepository = mock<ChatMessageRepository>()

    private val nodeId = NodeId(1L)
    private val chatFile = mock<ChatImageFile> {
        on { id } doReturn nodeId
    }

    @BeforeAll
    fun setup() {
        underTest = GetCachedOriginalPathUseCase(
            chatMessageRepository,
        )
    }

    @BeforeEach
    fun resetMocks() = reset(
        chatMessageRepository,
    )

    @Test
    fun `test that invoke returns the cached original path when the message is mine`() {
        val expected = UriPath("content://local/image.jpg")
        whenever(chatMessageRepository.getCachedOriginalPathForNode(nodeId)).thenReturn(expected)

        val actual = underTest(createMessage(isMine = true))

        assertThat(actual).isEqualTo(expected)
        verify(chatMessageRepository).getCachedOriginalPathForNode(nodeId)
    }

    @Test
    fun `test that invoke returns null when the message is not mine`() {
        whenever(chatMessageRepository.getCachedOriginalPathForNode(any()))
            .thenReturn(UriPath("content://local/image.jpg"))

        val actual = underTest(createMessage(isMine = false))

        assertThat(actual).isNull()
        verifyNoInteractions(chatMessageRepository)
    }

    private fun createMessage(isMine: Boolean) = mock<NodeAttachmentMessage> {
        on { this.isMine } doReturn isMine
        on { fileNode } doReturn chatFile
    }
}
