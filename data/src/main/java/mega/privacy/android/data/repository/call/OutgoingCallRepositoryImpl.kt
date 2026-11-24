package mega.privacy.android.data.repository.call

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallChanges
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.ChatSession
import mega.privacy.android.domain.entity.call.ChatSessionStatus
import mega.privacy.android.domain.entity.call.ChatSessionUpdatesResult
import mega.privacy.android.domain.entity.call.OutgoingCallsState
import mega.privacy.android.domain.entity.call.UnansweredOutgoingCall
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.repository.CallRepository
import mega.privacy.android.domain.repository.ChatRepository
import mega.privacy.android.domain.repository.OutgoingCallRepository
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [OutgoingCallRepository] implementation that derives the state from the call and session
 * updates.
 *
 * A call waits for an answer when all of these are true:
 * - The call is outgoing.
 * - The status is [ChatCallStatus.Connecting], [ChatCallStatus.WaitingRoom],
 *   [ChatCallStatus.Joining] or [ChatCallStatus.InProgress].
 * - No session of another user reached [ChatSessionStatus.Progress], because that session means
 *   that another user answered.
 * - The call did not receive [ChatCallChanges.OutgoingRingingStop], because the SDK sends it when
 *   the other side stops ringing.
 * - The chat room of the call exists, because the result tells if the chat is a one-to-one chat.
 *
 * One collection runs in the application scope from the creation of this singleton, so that all
 * consumers share the same history. The calls that exist when the collection starts are read
 * first, so that a call that already waits for an answer is included at once.
 */
@Singleton
internal class OutgoingCallRepositoryImpl @Inject constructor(
    private val callRepository: CallRepository,
    private val chatRepository: ChatRepository,
    @ApplicationScope applicationScope: CoroutineScope,
) : OutgoingCallRepository {

    private val outgoingCallsState: StateFlow<OutgoingCallsState> =
        merge(
            flow { emit(Update.Calls(getCurrentCalls())) }
                .catch { Timber.e(it, "Failed to read the current calls") },
            callRepository.monitorChatCallUpdates().map { Update.Calls(listOf(it)) },
            callRepository.monitorChatSessionUpdates().map { Update.Session(it) },
        ).runningFold(FoldState()) { state, update ->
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
                Timber.e(e, "Failed to derive the outgoing calls state from $update")
                state
            }
        }.map { it.toOutgoingCallsState() }
            .catch { Timber.e(it, "Failed to monitor the outgoing calls") }
            .stateIn(applicationScope, SharingStarted.Eagerly, OutgoingCallsState())

    override fun monitorOutgoingCallsState(): StateFlow<OutgoingCallsState> = outgoingCallsState

    private suspend fun getCurrentCalls(): List<ChatCall> =
        callRepository.getCallChatIdList(ChatCallStatus.Unknown)
            .mapNotNull { callRepository.getChatCall(it) }

    private suspend fun FoldState.onCall(call: ChatCall): FoldState {
        val chatId = call.chatId
        val callId = call.callId
        val status = call.status
        return when {
            status == null || status !in participatingStatuses -> copy(
                unanswered = unanswered - chatId,
                answeredCallIds = answeredCallIds - callId,
                ringingStoppedCallIds = ringingStoppedCallIds - callId,
                isOneToOneByChatId = isOneToOneByChatId - chatId,
            )

            !call.isOutgoing -> this

            else -> {
                val isAnswered = call.sessionByClientId.values.any { isAnsweredBy(it) }
                val isRingingStopped = ChatCallChanges.OutgoingRingingStop in call.changes.orEmpty()
                when {
                    isAnswered || isRingingStopped -> stopWaiting(
                        chatId = chatId,
                        callId = callId,
                        isAnswered = isAnswered,
                        isRingingStopped = isRingingStopped,
                    )

                    callId in answeredCallIds || callId in ringingStoppedCallIds -> this

                    else -> withChatType(chatId).let { next ->
                        val isOneToOne = next.isOneToOneByChatId[chatId] ?: return@let next
                        next.copy(
                            unanswered = next.unanswered + (chatId to UnansweredOutgoingCall(
                                chatId = chatId,
                                callId = callId,
                                status = status,
                                isOneToOne = isOneToOne,
                            ))
                        )
                    }
                }
            }
        }
    }

    private suspend fun FoldState.onSession(result: ChatSessionUpdatesResult): FoldState {
        val call = result.call ?: return this
        val session = result.session ?: return this
        return if (call.isOutgoing && call.status in participatingStatuses && isAnsweredBy(session)) {
            stopWaiting(
                chatId = call.chatId,
                callId = call.callId,
                isAnswered = true,
                isRingingStopped = false,
            )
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
        session.status == ChatSessionStatus.Progress && session.peerId != chatRepository.getMyUserHandle()

    private suspend fun FoldState.withChatType(chatId: Long): FoldState {
        if (chatId in isOneToOneByChatId) return this
        val chatRoom = chatRepository.getChatRoom(chatId) ?: return this
        return copy(
            isOneToOneByChatId = isOneToOneByChatId + (chatId to (!chatRoom.isGroup && !chatRoom.isMeeting))
        )
    }

    /**
     * State of the collection.
     *
     * @property unanswered Each call that waits for an answer, by chat id.
     * @property answeredCallIds The calls that another user answered. The key is the call id,
     * because a later call in the same chat must wait for an answer again.
     * @property ringingStoppedCallIds The calls that stopped ringing at the other side.
     * @property isOneToOneByChatId True for a one-to-one chat and false for a group chat or a
     * meeting, by chat id, so that the chat room is read only once for each call.
     */
    private data class FoldState(
        val unanswered: Map<Long, UnansweredOutgoingCall> = emptyMap(),
        val answeredCallIds: Set<Long> = emptySet(),
        val ringingStoppedCallIds: Set<Long> = emptySet(),
        val isOneToOneByChatId: Map<Long, Boolean> = emptyMap(),
    ) {
        fun stopWaiting(
            chatId: Long,
            callId: Long,
            isAnswered: Boolean,
            isRingingStopped: Boolean,
        ) = copy(
            unanswered = if (unanswered[chatId]?.callId == callId) unanswered - chatId else unanswered,
            answeredCallIds = if (isAnswered) answeredCallIds + callId else answeredCallIds,
            ringingStoppedCallIds = if (isRingingStopped) {
                ringingStoppedCallIds + callId
            } else {
                ringingStoppedCallIds
            },
        )

        fun toOutgoingCallsState() = OutgoingCallsState(
            unansweredCalls = unanswered.values.toSet(),
            answeredCallIds = answeredCallIds,
            ringingStoppedCallIds = ringingStoppedCallIds,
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
    }
}
