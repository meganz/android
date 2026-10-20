package mega.privacy.android.domain.usecase.chat

import mega.privacy.android.domain.repository.ChatRepository
import javax.inject.Inject

/**
 * Gets the chat room that is open on screen.
 */
class GetOpenChatIdUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {

    /**
     * Invoke
     *
     * @return The chat ID of the open chat room, or null when no chat room is open.
     */
    operator fun invoke(): Long? = chatRepository.getOpenChatId()
}
