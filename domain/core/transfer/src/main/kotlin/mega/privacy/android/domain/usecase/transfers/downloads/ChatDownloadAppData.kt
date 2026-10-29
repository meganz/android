package mega.privacy.android.domain.usecase.transfers.downloads

import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.chat.ChatFile
import mega.privacy.android.domain.entity.transfer.TransferAppData

/**
 * Adds [TransferAppData.ChatDownload] to [appData] when [node] is a [ChatFile].
 *
 * A chat file is not in the user's node tree, so the chat message in the app data is the only way
 * to get the node again when the download finishes, for example to save it as available offline.
 *
 * @return [appData] with the chat message of [node], or [appData] if [node] is not a [ChatFile].
 */
internal fun appDataWithChatDownload(
    node: TypedNode,
    appData: List<TransferAppData>?,
): List<TransferAppData>? = if (node is ChatFile) {
    (appData ?: emptyList()) + TransferAppData.ChatDownload(
        node.chatId,
        node.messageId,
        node.messageIndex
    )
} else appData
