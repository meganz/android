package mega.privacy.android.domain.repository

import kotlinx.coroutines.flow.StateFlow
import mega.privacy.android.domain.entity.call.OutgoingCallsState

/**
 * Keeps the state of the outgoing calls for the whole app.
 *
 * The state comes only from the call and session updates. There is one state for the whole app,
 * so that a consumer that starts late gets the same result as a consumer that saw each update.
 */
interface OutgoingCallRepository {

    /**
     * Monitors the state of the outgoing calls.
     *
     * @return The state of the outgoing calls. The value is the latest state, so callers can also
     * read it without a collection.
     */
    fun monitorOutgoingCallsState(): StateFlow<OutgoingCallsState>
}
