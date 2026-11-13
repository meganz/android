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
    private val stopIncomingCallAlertUseCase: StopIncomingCallAlertUseCase,
) {

    /**
     * Invoke.
     *
     * When the user already participates in the call of the chat, the current call is returned
     * and the call is not answered again.
     *
     * The incoming call alert of the chat stops when the user participates in the call, so that
     * the ringtone does not continue until the call status changes. The alert continues when the
     * answer fails, because the call still rings.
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
            ?.let {
                stopIncomingCallAlertUseCase(chatId)
                return it
            }

        val chatCallRequest = callRepository.answerChatCall(chatId, video, audio)
        stopIncomingCallAlertUseCase(chatId)
        return callRepository.getChatCall(chatCallRequest.chatHandle)
    }

    private val notParticipatingStatuses = setOf(
        ChatCallStatus.UserNoPresent,
        ChatCallStatus.TerminatingUserParticipation,
        ChatCallStatus.Destroyed,
    )
}
