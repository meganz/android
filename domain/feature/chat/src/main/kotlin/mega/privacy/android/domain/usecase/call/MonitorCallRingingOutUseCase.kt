package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import mega.privacy.android.domain.entity.call.ChatCallStatus
import javax.inject.Inject

/**
 * Monitors the one-to-one calls that ring at the other side and wait for an answer.
 *
 * A call rings out when [MonitorUnansweredOutgoingCallsUseCase] reports it, the chat is a
 * one-to-one chat, and the status is [ChatCallStatus.Joining] or [ChatCallStatus.InProgress].
 */
class MonitorCallRingingOutUseCase @Inject constructor(
    private val monitorUnansweredOutgoingCallsUseCase: MonitorUnansweredOutgoingCallsUseCase,
) {

    /**
     * Invoke.
     *
     * @return A flow of the chat ids of the calls that ring out. The flow emits only when the
     * set changes.
     */
    operator fun invoke(): Flow<Set<Long>> =
        monitorUnansweredOutgoingCallsUseCase().map { calls ->
            calls.filter { it.isOneToOne && it.status in ringingOutStatuses }
                .mapTo(mutableSetOf()) { it.chatId }
        }.distinctUntilChanged()

    companion object {
        private val ringingOutStatuses = setOf(
            ChatCallStatus.Joining,
            ChatCallStatus.InProgress,
        )
    }
}
