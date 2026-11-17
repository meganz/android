package mega.privacy.android.feature.chat.files.mapper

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
     * @param content The local file or the streaming URI of the PDF file. Only a local file is
     * passed to the nav key, because the viewer resolves a new streaming URI when it loads the PDF.
     */
    operator fun invoke(message: NodeAttachmentMessage, content: NodeContentUri): PdfViewerNavKey {
        return PdfViewerNavKey(
            nodeHandle = message.fileNode.id.longValue,
            localOrExternalUri = (content as? NodeContentUri.LocalContentUri)?.file?.path,
            nodeSourceType = NodeSourceType.CHAT,
            mimeType = PdfFileTypeInfo.mimeType,
            chatId = message.chatId,
            messageId = message.msgId,
            title = message.fileNode.name,
        )
    }
}
