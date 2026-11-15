package mega.privacy.android.feature.chat.files.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.navigation.destination.LegacyChatImageViewerNavKey
import mega.privacy.android.navigation.destination.LegacyMediaPlayerNavKey
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.android.navigation.destination.LegacyZipBrowserNavKey
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import mega.privacy.android.navigation.destination.ZipBrowserNavKey
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.io.File
import kotlin.time.Duration.Companion.seconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatFileNavKeyMapperTest {

    private val pdfNavKey = mock<PdfViewerNavKey>()
    private val remoteContent = NodeContentUri.RemoteContentUri("http://127.0.0.1/file", false)
    private val chatPdfViewerNavKeyMapper = mock<ChatPdfViewerNavKeyMapper> {
        on { invoke(any(), any()) } doReturn pdfNavKey
    }
    private val underTest = ChatFileNavKeyMapper(chatPdfViewerNavKeyMapper)

    private val videoType = VideoFileTypeInfo(
        mimeType = "video/mp4",
        extension = "mp4",
        duration = 10.seconds,
    )
    private val message = mock<NodeAttachmentMessage> {
        val file = mock<ChatDefaultFile> {
            on { id } doReturn NodeId(NODE_HANDLE)
            on { name } doReturn "video.mp4"
            on { type } doReturn videoType
        }
        on { fileNode } doReturn file
        on { chatId } doReturn CHAT_ID
        on { msgId } doReturn MESSAGE_ID
    }

    @Test
    fun `test that invoke opens a PDF through the chat PDF viewer mapper`() {
        assertThat(
            underTest(
                message = message,
                content = FileNodeContent.Pdf(remoteContent),
                isZipBrowserRevampEnabled = false,
            )
        ).isEqualTo(pdfNavKey)
    }

    @Test
    fun `test that invoke opens a text file in the text editor of the chat message`() {
        assertThat(
            underTest(message, FileNodeContent.TextContent, isZipBrowserRevampEnabled = false)
        ).isEqualTo(
            LegacyTextEditorNavKey(chatId = CHAT_ID, messageId = MESSAGE_ID)
        )
    }

    @Test
    fun `test that invoke plays an audio or video file without a play queue`() {
        assertThat(
            underTest(
                message = message,
                content = FileNodeContent.AudioOrVideo(remoteContent),
                isZipBrowserRevampEnabled = false,
            )
        ).isEqualTo(
            LegacyMediaPlayerNavKey(
                nodeHandle = NODE_HANDLE,
                nodeContentUri = remoteContent,
                nodeSourceType = NodeSourceTypeInt.CHAT_ADAPTER,
                fileName = "video.mp4",
                parentHandle = -1L,
                fileHandle = NODE_HANDLE,
                fileTypeInfo = videoType,
                isMediaQueueAvailable = false,
                chatId = CHAT_ID,
                msgId = MESSAGE_ID,
            )
        )
    }

    @Test
    fun `test that invoke opens a local zip file in the legacy zip browser when the revamp is off`() {
        val zip = File("/cache/archive.zip")

        assertThat(
            underTest(message, FileNodeContent.LocalZipFile(zip), isZipBrowserRevampEnabled = false)
        ).isEqualTo(
            LegacyZipBrowserNavKey(zipFilePath = zip.absolutePath)
        )
    }

    @Test
    fun `test that invoke opens a local zip file in the revamped zip browser when the revamp is on`() {
        val zip = File("/cache/archive.zip")

        assertThat(
            underTest(message, FileNodeContent.LocalZipFile(zip), isZipBrowserRevampEnabled = true)
        ).isEqualTo(ZipBrowserNavKey(zipFilePath = zip.absolutePath, archiveName = "archive.zip"))
    }

    @Test
    fun `test that invoke opens an image in the image viewer of the chat on the tapped image`() {
        val messageIds = listOf(MESSAGE_ID, MESSAGE_ID + 1)

        assertThat(
            underTest(
                message = message,
                content = FileNodeContent.ImageForChat(messageIds),
                isZipBrowserRevampEnabled = false,
            )
        ).isEqualTo(
            LegacyChatImageViewerNavKey(
                chatId = CHAT_ID,
                nodeHandle = NODE_HANDLE,
                messageIds = messageIds,
            )
        )
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("contentWithoutViewer")
    fun `test that invoke returns null when no viewer opens the content`(
        content: FileNodeContent,
    ) {
        assertThat(underTest(message, content, isZipBrowserRevampEnabled = false)).isNull()
    }

    private fun contentWithoutViewer() = listOf(
        Arguments.of(FileNodeContent.ImageForNode),
        Arguments.of(FileNodeContent.UrlContent(remoteContent, null)),
        Arguments.of(
            FileNodeContent.RemoteZipFile(archivePath = "/archive.zip", archiveName = "archive.zip")
        ),
        Arguments.of(FileNodeContent.Other(null)),
    )

    private companion object {
        const val NODE_HANDLE = 10L
        const val CHAT_ID = 20L
        const val MESSAGE_ID = 30L
    }
}
