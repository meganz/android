package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.CancellationException
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.logging.Log
import mega.privacy.android.domain.repository.SystemCallRepository
import mega.privacy.android.domain.usecase.chat.HoldChatCallUseCase
import javax.inject.Inject

/**
 * Puts the chat calls on hold while a cellular call is in progress, and continues them when the
 * cellular call ends.
 *
 * Only the calls that are not registered with the system call integration are changed, because
 * the system puts a registered call on hold itself. Without this use case, an unregistered chat
 * call stays active and the user hears the chat call and the cellular call at the same time.
 *
 * When the cellular call ends, only the calls that this use case put on hold continue. A call that
 * the user put on hold stays on hold, and a call that the user continued during the cellular call
 * is not changed. A continued call gets back the microphone state that it had before the hold.
 */
class HoldChatCallsDuringCellularCallUseCase @Inject constructor(
    private val systemCallRepository: SystemCallRepository,
    private val getCallHandleListUseCase: GetCallHandleListUseCase,
    private val getChatCallUseCase: GetChatCallUseCase,
    private val holdChatCallUseCase: HoldChatCallUseCase,
) {

    /**
     * Collects the cellular call state, and puts the calls on hold or continues them, until the
     * caller cancels the coroutine.
     */
    suspend operator fun invoke() {
        var heldChatIds = emptySet<Long>()
        systemCallRepository.monitorIsCellularCallInProgress().collect { isInProgress ->
            heldChatIds = if (isInProgress) {
                holdActiveCalls()
            } else {
                continueCalls(heldChatIds)
                emptySet()
            }
        }
    }

    private suspend fun holdActiveCalls(): Set<Long> =
        getCallHandleListUseCase(ChatCallStatus.InProgress)
            .filterNot { systemCallRepository.isRegistered(it) }
            .filter { chatId -> getChatCallUseCase(chatId)?.isOnHold == false }
            .filter { chatId -> setOnHold(chatId, setOnHold = true) }
            .toSet()

    private suspend fun continueCalls(chatIds: Set<Long>) {
        chatIds.forEach { chatId ->
            val call = getChatCallUseCase(chatId) ?: return@forEach
            if (call.status == ChatCallStatus.InProgress && call.isOnHold) {
                setOnHold(chatId, setOnHold = false)
            }
        }
    }

    private suspend fun setOnHold(chatId: Long, setOnHold: Boolean): Boolean = try {
        holdChatCallUseCase(chatId = chatId, setOnHold = setOnHold)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Failed to set the hold state $setOnHold of the call of chat $chatId", e)
        false
    }
}
