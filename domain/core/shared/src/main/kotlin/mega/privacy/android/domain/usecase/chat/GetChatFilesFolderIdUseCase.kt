package mega.privacy.android.domain.usecase.chat

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.ChatRepository
import javax.inject.Inject

/**
 * Use case for getting the node ID of "My chat files" folder from the user attribute.
 * Returns null if the folder is not set, or if the attribute cannot be fetched.
 */
class GetChatFilesFolderIdUseCase @Inject constructor(private val chatRepository: ChatRepository) {
    /**
     * Invoke
     *
     * @return [NodeId] of "My chat files" folder, or null if not set.
     */
    suspend operator fun invoke(): NodeId? = chatRepository.getChatFilesFolderId()
}
