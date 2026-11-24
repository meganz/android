package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.entity.call.OutgoingCallsState
import mega.privacy.android.domain.repository.OutgoingCallRepository
import javax.inject.Inject

/**
 * Gets the current state of the outgoing calls.
 *
 * Use it to decide from the call in hand if the call was answered or stopped ringing. The state
 * can lag behind the call update that the caller handles, so a caller must not use it to decide
 * if the call is still waiting for an answer.
 */
class GetOutgoingCallsStateUseCase @Inject constructor(
    private val outgoingCallRepository: OutgoingCallRepository,
) {

    /**
     * Invoke.
     *
     * @return The current state of the outgoing calls.
     */
    operator fun invoke(): OutgoingCallsState =
        outgoingCallRepository.monitorOutgoingCallsState().value
}
