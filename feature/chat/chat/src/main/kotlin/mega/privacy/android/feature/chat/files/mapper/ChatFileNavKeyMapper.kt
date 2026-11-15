package mega.privacy.android.feature.chat.files.mapper

import androidx.navigation3.runtime.NavKey
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.navigation.destination.LegacyChatImageViewerNavKey
import mega.privacy.android.navigation.destination.LegacyMediaPlayerNavKey
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.android.navigation.destination.LegacyZipBrowserNavKey
import mega.privacy.android.navigation.destination.ZipBrowserNavKey
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import javax.inject.Inject

/**
 * Maps the content of a file in a chat message to the destination of the viewer that opens it.
 */
class ChatFileNavKeyMapper @Inject constructor(
    private val chatPdfViewerNavKeyMapper: ChatPdfViewerNavKeyMapper,
) {

    /**
     * @param message The message with the file.
     * @param content The content of the file.
     * @param isZipBrowserRevampEnabled Whether a zip file opens in the revamped zip browser
     * instead of the legacy one.
     * @return The viewer destination, or null if no viewer in the app can open the content. The
     * caller then shows the file options.
     */
    operator fun invoke(
        message: NodeAttachmentMessage,
        content: FileNodeContent,
        isZipBrowserRevampEnabled: Boolean,
    ): NavKey? =
        when (content) {
            is FileNodeContent.Pdf -> chatPdfViewerNavKeyMapper(message, content.uri)

            FileNodeContent.TextContent -> LegacyTextEditorNavKey(
                chatId = message.chatId,
                messageId = message.msgId,
            )

            is FileNodeContent.AudioOrVideo -> LegacyMediaPlayerNavKey(
                nodeHandle = message.fileNode.id.longValue,
                nodeContentUri = content.uri,
                nodeSourceType = NodeSourceTypeInt.CHAT_ADAPTER,
                fileName = message.fileNode.name,
                // The player has no folder to build a queue from, because a chat file has no
                // parent folder.
                parentHandle = INVALID_HANDLE,
                fileHandle = message.fileNode.id.longValue,
                fileTypeInfo = message.fileNode.type,
                isMediaQueueAvailable = false,
                chatId = message.chatId,
                msgId = message.msgId,
            )

            is FileNodeContent.LocalZipFile -> if (isZipBrowserRevampEnabled) {
                ZipBrowserNavKey(
                    zipFilePath = content.localFile.absolutePath,
                    archiveName = content.localFile.name,
                )
            } else {
                LegacyZipBrowserNavKey(zipFilePath = content.localFile.absolutePath)
            }

            is FileNodeContent.ImageForChat -> LegacyChatImageViewerNavKey(
                chatId = message.chatId,
                nodeHandle = message.fileNode.id.longValue,
                messageIds = content.allAttachmentMessageIds,
            )

            FileNodeContent.ImageForNode,
            is FileNodeContent.UrlContent,
            is FileNodeContent.RemoteZipFile,
            is FileNodeContent.Other,
                -> null
        }
}

private const val INVALID_HANDLE = -1L
