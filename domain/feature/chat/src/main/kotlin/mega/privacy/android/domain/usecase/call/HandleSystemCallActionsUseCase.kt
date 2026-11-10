package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.CancellationException
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.SystemCallAction
import mega.privacy.android.domain.entity.call.SystemCallDisconnectReason
import mega.privacy.android.domain.logging.Log
import mega.privacy.android.domain.repository.SystemCallRepository
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.chat.HoldChatCallUseCase
import mega.privacy.android.domain.usecase.meeting.EnableOrDisableAudioUseCase
import mega.privacy.android.domain.usecase.meeting.SetPendingToHangUpCallUseCase
import javax.inject.Inject

/**
 * Applies the requests that the system sends for the calls that are registered with the system
 * call integration, for example from a Bluetooth headset or a wearable device.
 */
class HandleSystemCallActionsUseCase @Inject constructor(
    private val systemCallRepository: SystemCallRepository,
    private val getChatCallUseCase: GetChatCallUseCase,
    private val getChatRoomUseCase: GetChatRoomUseCase,
    private val answerChatCallUseCase: AnswerChatCallUseCase,
    private val hangChatCallByChatIdUseCase: HangChatCallByChatIdUseCase,
    private val setPendingToHangUpCallUseCase: SetPendingToHangUpCallUseCase,
    private val setIgnoredCallUseCase: SetIgnoredCallUseCase,
    private val ignoreIncomingCallAlertUseCase: IgnoreIncomingCallAlertUseCase,
    private val holdChatCallUseCase: HoldChatCallUseCase,
    private val enableOrDisableAudioUseCase: EnableOrDisableAudioUseCase,
) {

    /**
     * Collects [SystemCallRepository.monitorActions] until the caller cancels the coroutine. A
     * failed action is logged and does not stop the collection, because the next action must
     * still be applied.
     */
    suspend operator fun invoke() {
        systemCallRepository.monitorActions().collect { action ->
            try {
                apply(action)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Failed to apply the system call action $action", e)
            }
        }
    }

    private suspend fun apply(action: SystemCallAction) {
        val chatId = action.chatId
        when (action) {
            is SystemCallAction.Answer -> answerChatCallUseCase(
                chatId = chatId,
                video = action.isVideo,
                audio = getChatRoomUseCase(chatId)?.isMeeting != true,
            )

            is SystemCallAction.Disconnect -> disconnect(chatId)
            is SystemCallAction.SetActive -> holdChatCallUseCase(chatId = chatId, setOnHold = false)
            is SystemCallAction.SetInactive -> holdChatCallUseCase(chatId = chatId, setOnHold = true)
            is SystemCallAction.Mute -> enableOrDisableAudioUseCase(
                chatId = chatId,
                enable = !action.isMuted,
            )
        }
    }

    private suspend fun disconnect(chatId: Long) {
        val call = getChatCallUseCase(chatId)
        when {
            call == null -> {
                // The SDK does not know the call yet, so the consumer of the pending marker
                // declines it when it arrives: it ignores a group call and hangs up other calls.
                setPendingToHangUpCallUseCase(chatId = chatId, add = true)
                ignoreIncomingCallAlertUseCase(chatId)
                systemCallRepository.disconnect(chatId, SystemCallDisconnectReason.Rejected)
            }

            call.status == ChatCallStatus.UserNoPresent
                    && getChatRoomUseCase(chatId)?.isGroup == true -> {
                // A hang-up before the local user joins rejects a group call for all participants,
                // so this device only ignores the call.
                setIgnoredCallUseCase(chatId)
                ignoreIncomingCallAlertUseCase(chatId)
                systemCallRepository.disconnect(chatId, SystemCallDisconnectReason.Rejected)
            }

            else -> hangChatCallByChatIdUseCase(chatId)
        }
    }
}
