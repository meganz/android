package mega.privacy.android.core.nodecomponents.sheet.options.loader

import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.node.chat.GetChatFileUseCase
import javax.inject.Inject

/**
 * Loads the node of a chat attachment.
 *
 * The node is loaded by its id first, because the current user can own the attached node. When
 * the id lookup returns null, the node is loaded from the chat message with
 * [NodeOptionsNodeRequest.chatId] and [NodeOptionsNodeRequest.msgId]. That node belongs to another
 * user, so [NodeOptionsNode.isOwnedByAnotherUser] is true.
 */
class ChatNodeOptionsNodeLoader @Inject constructor(
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val getChatFileUseCase: GetChatFileUseCase,
) : NodeOptionsNodeLoader {

    override val supportedSourceTypes = setOf(NodeSourceType.CHAT)

    override suspend fun load(request: NodeOptionsNodeRequest): NodeOptionsNode? =
        runCatching {
            getNodeByIdUseCase(request.nodeId)
                ?.let { NodeOptionsNode(node = it, isOwnedByAnotherUser = false) }
                ?: loadChatFile(request)
                    ?.let { NodeOptionsNode(node = it, isOwnedByAnotherUser = true) }
        }.getOrNull()

    private suspend fun loadChatFile(request: NodeOptionsNodeRequest) =
        if (request.chatId != null && request.msgId != null) {
            getChatFileUseCase(request.chatId, request.msgId)
        } else {
            null
        }
}
