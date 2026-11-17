package mega.privacy.android.feature.chat.files.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import org.junit.jupiter.api.Test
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
                localOrExternalUri = "/cache/document.pdf",
                nodeSourceType = NodeSourceType.CHAT,
                mimeType = PdfFileTypeInfo.mimeType,
                chatId = CHAT_ID,
                messageId = MESSAGE_ID,
                title = "document.pdf",
            )
        )
    }

    @Test
    fun `test that invoke leaves localOrExternalUri null when the content is remote`() {
        val content = NodeContentUri.RemoteContentUri("http://127.0.0.1/file", true)

        val actual = underTest(message, content)

        assertThat(actual.localOrExternalUri).isNull()
        assertThat(actual.nodeSourceType).isEqualTo(NodeSourceType.CHAT)
    }

    private companion object {
        const val NODE_HANDLE = 1L
        const val CHAT_ID = 2L
        const val MESSAGE_ID = 3L
    }
}
