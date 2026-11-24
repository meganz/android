package mega.privacy.android.domain.usecase.transfers.chatuploads

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.exception.ResourceAlreadyExistsMegaException
import mega.privacy.android.domain.repository.ChatRepository
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.node.CreateFolderNodeUseCase
import mega.privacy.android.domain.usecase.node.GetChildNodeUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInCloudDriveUseCase
import javax.inject.Inject
import kotlin.Exception

/**
 * Get the current chats files folder id if already set or set and return default folder.
 */
class GetOrCreateMyChatsFilesFolderIdUseCase @Inject constructor(
    private val createFolderNodeUseCase: CreateFolderNodeUseCase,
    private val chatRepository: ChatRepository,
    private val isNodeInCloudDriveUseCase: IsNodeInCloudDriveUseCase,
    private val getChildNodeUseCase: GetChildNodeUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
) {

    /**
     * Invoke
     */
    suspend operator fun invoke(): NodeId {
        val nodeId = chatRepository.getMyChatsFilesFolderId()
        // The folder must be in the Cloud Drive of the current account. A folder that is deleted,
        // in the Rubbish Bin or shared by another account is not a valid upload target.
        return if (nodeId == null || !isNodeInCloudDriveUseCase(nodeId.longValue)) {
            val defaultChatFolderName = chatRepository.getDefaultChatFolderName()
            val chatFolderNodeId = runCatching {
                createFolderNodeUseCase(defaultChatFolderName).longValue
            }.getOrElse { throwable ->
                if (throwable is ResourceAlreadyExistsMegaException) {
                    getExistedFolderHandle(defaultChatFolderName) ?: throw throwable
                } else {
                    throw throwable
                }
            }
            val handle =
                chatRepository.setMyChatFilesFolder(chatFolderNodeId)
                    ?: throw Exception("Failed to set chat upload folder")
            NodeId(handle)
        } else {
            nodeId
        }
    }

    private suspend fun getExistedFolderHandle(
        defaultChatFolderName: String,
    ) = getRootNodeUseCase()?.let { rootNode ->
        getChildNodeUseCase(rootNode.id, defaultChatFolderName)
    }?.id?.longValue
}
