package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.runningFold
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallChanges
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.ChatSession
import mega.privacy.android.domain.entity.call.ChatSessionStatus
import mega.privacy.android.domain.entity.call.ChatSessionUpdatesResult
import mega.privacy.android.domain.logging.Log
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatCallUpdatesUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatSessionUpdatesUseCase
import javax.inject.Inject

/**
 * Monitors the one-to-one calls that ring at the other side and wait for an answer.
 *
 * A call rings out when all of these are true:
 * - The chat is a one-to-one chat, not a group chat or a meeting.
 * - The call is outgoing.
 * - The status is [ChatCallStatus.Joining] or [ChatCallStatus.InProgress].
 * - No session of another user reached [ChatSessionStatus.Progress], because that session means
 *   that the other user answered.
 * - The call did not receive [ChatCallChanges.OutgoingRingingStop], because the SDK sends it when
 *   the other side stops ringing.
 *
 * The result comes only from the call state, so it is the same on every screen. The calls that
 * exist when the collection starts are read first, so that a call that already rings out is
 * included at once.
 */
class MonitorCallRingingOutUseCase @Inject constructor(
    private val monitorChatCallUpdatesUseCase: MonitorChatCallUpdatesUseCase,
    private val monitorChatSessionUpdatesUseCase: MonitorChatSessionUpdatesUseCase,
    private val getCallHandleListUseCase: GetCallHandleListUseCase,
    private val getChatCallUseCase: GetChatCallUseCase,
    private val getChatRoomUseCase: GetChatRoomUseCase,
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
) {

    /**
     * Invoke.
     *
     * @return A flow of the chat ids of the calls that ring out. The flow emits an empty set first,
     * and then each change. A failed update is logged and does not stop the flow, because the
     * next update must still be applied.
     */
    operator fun invoke(): Flow<Set<Long>> =
        merge(
            flow { emit(Update.Calls(getCurrentCalls())) }
                .catch { Log.e("Failed to read the current calls", it) },
            monitorChatCallUpdatesUseCase().map { Update.Calls(listOf(it)) },
            monitorChatSessionUpdatesUseCase().map { Update.Session(it) },
        ).runningFold(RingingOutState()) { state, update ->
            try {
                when (update) {
                    is Update.Calls -> update.calls.fold(state) { current, call ->
                        current.onCall(call)
                    }

                    is Update.Session -> state.onSession(update.result)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Failed to derive the ringing out calls from $update", e)
                state
            }
        }.map { it.ringingOut.keys }.distinctUntilChanged()

    private suspend fun getCurrentCalls(): List<ChatCall> =
        getCallHandleListUseCase(ChatCallStatus.Unknown).mapNotNull { getChatCallUseCase(it) }

    private suspend fun RingingOutState.onCall(call: ChatCall): RingingOutState {
        val chatId = call.chatId
        val callId = call.callId
        return when {
            call.status !in participatingStatuses -> copy(
                ringingOut = ringingOut - chatId,
                stoppedCallIds = stoppedCallIds - callId,
                isOneToOneByChatId = isOneToOneByChatId - chatId,
            )

            !call.isOutgoing -> this

            ChatCallChanges.OutgoingRingingStop in call.changes.orEmpty()
                    || call.sessionByClientId.values.any { isAnsweredBy(it) } -> stop(chatId, callId)

            call.status !in ringingOutStatuses -> copy(ringingOut = ringingOut - chatId)

            callId in stoppedCallIds -> this

            else -> withChatType(chatId).let { next ->
                if (next.isOneToOneByChatId[chatId] == true) {
                    next.copy(ringingOut = next.ringingOut + (chatId to callId))
                } else {
                    next
                }
            }
        }
    }

    private suspend fun RingingOutState.onSession(result: ChatSessionUpdatesResult): RingingOutState {
        val call = result.call ?: return this
        val session = result.session ?: return this
        return if (call.status in participatingStatuses && isAnsweredBy(session)) {
            stop(call.chatId, call.callId)
        } else {
            this
        }
    }

    /**
     * Returns true if [session] belongs to another user and reached [ChatSessionStatus.Progress].
     * A session of the own user comes from another client of the same account, so it does not
     * mean that the call was answered.
     */
    private suspend fun isAnsweredBy(session: ChatSession): Boolean =
        session.status == ChatSessionStatus.Progress && session.peerId != getMyUserHandleUseCase()

    private suspend fun RingingOutState.withChatType(chatId: Long): RingingOutState {
        if (chatId in isOneToOneByChatId) return this
        val chatRoom = getChatRoomUseCase(chatId) ?: return this
        return copy(
            isOneToOneByChatId = isOneToOneByChatId + (chatId to (!chatRoom.isGroup && !chatRoom.isMeeting))
        )
    }

    /**
     * State of one collection of [invoke].
     *
     * @property ringingOut The call id of each call that rings out, by chat id.
     * @property stoppedCallIds The calls that stopped ringing out. A call that stops does not ring
     * out again, even if it reconnects. The key is the call id, because a later call in the same
     * chat must ring out again.
     * @property isOneToOneByChatId True for a one-to-one chat and false for a group chat or a
     * meeting, by chat id, so that the chat room is read only once for each call.
     */
    private data class RingingOutState(
        val ringingOut: Map<Long, Long> = emptyMap(),
        val stoppedCallIds: Set<Long> = emptySet(),
        val isOneToOneByChatId: Map<Long, Boolean> = emptyMap(),
    ) {
        fun stop(chatId: Long, callId: Long) = copy(
            ringingOut = if (ringingOut[chatId] == callId) ringingOut - chatId else ringingOut,
            stoppedCallIds = stoppedCallIds + callId,
        )
    }

    private sealed interface Update {
        data class Calls(val calls: List<ChatCall>) : Update
        data class Session(val result: ChatSessionUpdatesResult) : Update
    }

    companion object {
        private val participatingStatuses = setOf(
            ChatCallStatus.Connecting,
            ChatCallStatus.WaitingRoom,
            ChatCallStatus.Joining,
            ChatCallStatus.InProgress,
        )
        private val ringingOutStatuses = setOf(
            ChatCallStatus.Joining,
            ChatCallStatus.InProgress,
        )
    }
}
