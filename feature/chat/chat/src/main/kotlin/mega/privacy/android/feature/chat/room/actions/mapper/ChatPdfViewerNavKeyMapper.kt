package mega.privacy.android.feature.chat.room.actions.mapper

import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import javax.inject.Inject

/**
 * Maps a PDF file of a chat message to the [PdfViewerNavKey] that opens it.
 */
class ChatPdfViewerNavKeyMapper @Inject constructor() {

    /**
     * @param message The message with the PDF file.
     * @param content The local file or the streaming link of the PDF file.
     */
    operator fun invoke(message: NodeAttachmentMessage, content: NodeContentUri): PdfViewerNavKey {
        val (contentUri, isLocalContent, shouldStopHttpServer) = when (content) {
            is NodeContentUri.LocalContentUri -> Triple(content.file.path, true, false)
            is NodeContentUri.RemoteContentUri ->
                Triple(content.url, false, content.shouldStopHttpSever)
        }
        return PdfViewerNavKey(
            nodeHandle = message.fileNode.id.longValue,
            contentUri = contentUri,
            isLocalContent = isLocalContent,
            shouldStopHttpServer = shouldStopHttpServer,
            nodeSourceType = NodeSourceType.CHAT,
            mimeType = PdfFileTypeInfo.mimeType,
            chatId = message.chatId,
            messageId = message.msgId,
            title = message.fileNode.name,
        )
    }
}
