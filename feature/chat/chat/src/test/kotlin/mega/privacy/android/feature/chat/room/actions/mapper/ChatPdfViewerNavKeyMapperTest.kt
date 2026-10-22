package mega.privacy.android.feature.chat.room.actions.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.io.File

class ChatPdfViewerNavKeyMapperTest {

    private val underTest = ChatPdfViewerNavKeyMapper()

    private val message = mock<NodeAttachmentMessage> {
        val file = mock<ChatDefaultFile> {
            on { id } doReturn NodeId(NODE_HANDLE)
            on { name } doReturn "document.pdf"
        }
        on { fileNode } doReturn file
        on { chatId } doReturn CHAT_ID
        on { msgId } doReturn MESSAGE_ID
    }

    @Test
    fun `test that invoke opens the local file when the content is local`() {
        val content = NodeContentUri.LocalContentUri(File("/cache/document.pdf"))

        assertThat(underTest(message, content)).isEqualTo(
            PdfViewerNavKey(
                nodeHandle = NODE_HANDLE,
                contentUri = "/cache/document.pdf",
                isLocalContent = true,
                shouldStopHttpServer = false,
                nodeSourceType = NodeSourceType.CHAT,
                mimeType = PdfFileTypeInfo.mimeType,
                chatId = CHAT_ID,
                messageId = MESSAGE_ID,
                title = "document.pdf",
            )
        )
    }

    @ParameterizedTest(name = "should stop the server {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke streams the file when the content is remote`(shouldStop: Boolean) {
        val content = NodeContentUri.RemoteContentUri("http://127.0.0.1/file", shouldStop)

        val actual = underTest(message, content)

        assertThat(actual.contentUri).isEqualTo("http://127.0.0.1/file")
        assertThat(actual.isLocalContent).isFalse()
        assertThat(actual.shouldStopHttpServer).isEqualTo(shouldStop)
        assertThat(actual.nodeSourceType).isEqualTo(NodeSourceType.CHAT)
    }

    private companion object {
        const val NODE_HANDLE = 1L
        const val CHAT_ID = 2L
        const val MESSAGE_ID = 3L
    }
}
