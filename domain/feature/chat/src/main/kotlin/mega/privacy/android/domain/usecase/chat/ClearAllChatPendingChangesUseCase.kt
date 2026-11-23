package mega.privacy.android.domain.usecase.chat

import mega.privacy.android.domain.repository.ChatRepository
import javax.inject.Inject

/**
 * Use case to clear the pending changes, such as the draft message, of all chats
 */
class ClearAllChatPendingChangesUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {
    /**
     * Invoke
     */
    suspend operator fun invoke() = chatRepository.clearAllChatPendingChanges()
}
