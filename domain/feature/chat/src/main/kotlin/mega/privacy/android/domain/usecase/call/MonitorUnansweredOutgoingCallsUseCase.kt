package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import mega.privacy.android.domain.entity.call.UnansweredOutgoingCall
import mega.privacy.android.domain.repository.OutgoingCallRepository
import javax.inject.Inject

/**
 * Monitors the outgoing calls that wait for the first answer.
 *
 * The result comes from one state for the whole app, so it is the same on every screen, also on a
 * screen that starts after an answer or after the ringing stopped.
 */
class MonitorUnansweredOutgoingCallsUseCase @Inject constructor(
    private val outgoingCallRepository: OutgoingCallRepository,
) {

    /**
     * Invoke.
     *
     * @return A flow of the calls that wait for an answer. The flow emits the current set first,
     * and then each change.
     */
    operator fun invoke(): Flow<Set<UnansweredOutgoingCall>> =
        outgoingCallRepository.monitorOutgoingCallsState()
            .map { it.unansweredCalls }
            .distinctUntilChanged()
}
