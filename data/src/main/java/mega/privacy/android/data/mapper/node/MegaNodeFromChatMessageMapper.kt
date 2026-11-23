package mega.privacy.android.data.mapper.node

import kotlinx.coroutines.yield
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.api.MegaChatApiGateway
import nz.mega.sdk.MegaNode
import nz.mega.sdk.ownedCopy
import javax.inject.Inject

/**
 * Mapper to get MegaNode from chat message IDs.
 * This centralizes the logic for fetching chat nodes, ensuring consistency and proper lifecycle management.
 * The returned MegaNode is a copy that owns its native memory, because the node in the chat message
 * is released when the chat message is released.
 */
internal class MegaNodeFromChatMessageMapper @Inject constructor(
    private val megaChatApiGateway: MegaChatApiGateway,
    private val megaApiGateway: MegaApiGateway,
) {
    /**
     * Get MegaNode from chat message IDs
     *
     * @param chatId Chat room ID
     * @param messageId Message ID
     * @param messageIndex Index of the node in message attachments (default is 0)
     * @return a copy of the MegaNode from the chat message, or null if not found.
     *         The copy stays valid after the chat message is released.
     */
    suspend operator fun invoke(
        chatId: Long,
        messageId: Long,
        messageIndex: Int = 0,
    ): MegaNode? {
        return (megaChatApiGateway.getMessage(chatId, messageId)
            ?: megaChatApiGateway.getMessageFromNodeHistory(chatId, messageId))
            ?.let { messageChat ->
                val node = messageChat.megaNodeList?.get(messageIndex)?.ownedCopy()
                    ?: return@let null
                yield()
                val chat = megaChatApiGateway.getChatRoom(chatId)
                yield()

                if (chat?.isPreview == true) {
                    megaApiGateway.authorizeChatNode(node, chat.authorizationToken)
                } else {
                    node
                }
            }
    }
}

