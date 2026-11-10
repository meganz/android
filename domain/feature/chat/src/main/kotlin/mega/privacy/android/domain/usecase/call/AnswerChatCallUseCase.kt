package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.repository.CallRepository
import javax.inject.Inject

/**
 * Use case to answer chat call
 */
class AnswerChatCallUseCase @Inject constructor(
    private val callRepository: CallRepository,
) {

    /**
     * Invoke.
     *
     * When the user already participates in the call of the chat, the current call is returned
     * and the call is not answered again.
     *
     * @param chatId  The chat id.
     * @param video True for audio-video call, false for audio call
     * @param audio True for answering a call with audio (mute disabled)
     * @return [ChatCall]
     */
    suspend operator fun invoke(chatId: Long, video: Boolean, audio: Boolean): ChatCall? {
        if (chatId == -1L) error("Invalid Chat Id")

        callRepository.getChatCall(chatId)
            ?.takeIf { it.status !in notParticipatingStatuses }
            ?.let { return it }

        val chatCallRequest = callRepository.answerChatCall(chatId, video, audio)
        return callRepository.getChatCall(chatCallRequest.chatHandle)
    }

    private val notParticipatingStatuses = setOf(
        ChatCallStatus.UserNoPresent,
        ChatCallStatus.TerminatingUserParticipation,
        ChatCallStatus.Destroyed,
    )
}
