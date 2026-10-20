package mega.privacy.android.domain.usecase.chat

import mega.privacy.android.domain.repository.ChatRepository
import javax.inject.Inject

/**
 * Sets the chat room that is open on screen, so that new messages in it do not show a
 * notification.
 */
class SetOpenChatIdUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
) {

    /**
     * Invoke
     *
     * @param chatId The chat ID of the open chat room, or null when no chat room is open.
     */
    operator fun invoke(chatId: Long?) = chatRepository.setOpenChatId(chatId)
}
