package mega.privacy.android.domain.usecase.chat

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.ChatRepository
import javax.inject.Inject

/**
 * Use case for getting the node ID of the "My chat files" folder without an SDK request.
 *
 * For callers that cannot suspend, such as legacy list adapters. The value is available after
 * [GetChatFilesFolderIdUseCase] or [GetMyChatsFilesFolderIdUseCase] has fetched it once.
 */
class GetCachedChatFilesFolderIdUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    /**
     * Invoke
     *
     * @return [NodeId] of the "My chat files" folder, or null if it is not set or not fetched yet.
     */
    operator fun invoke(): NodeId? = chatRepository.getCachedChatFilesFolderId()
}
