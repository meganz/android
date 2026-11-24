package mega.privacy.android.domain.entity.call

/**
 * The state of the outgoing calls.
 *
 * A call id stays in [answeredCallIds] and [ringingStoppedCallIds] until the call ends, so that a
 * call that reconnects does not wait for an answer again.
 *
 * @property unansweredCalls The outgoing calls that wait for the first answer.
 * @property answeredCallIds The ids of the outgoing calls that another user answered.
 * @property ringingStoppedCallIds The ids of the outgoing calls that stopped ringing at the other
 * side.
 */
data class OutgoingCallsState(
    val unansweredCalls: Set<UnansweredOutgoingCall> = emptySet(),
    val answeredCallIds: Set<Long> = emptySet(),
    val ringingStoppedCallIds: Set<Long> = emptySet(),
) {

    /**
     * Returns true if another user answered the call or the call stopped ringing at the other
     * side.
     *
     * @param callId The call id.
     */
    fun isAnsweredOrRingingStopped(callId: Long): Boolean =
        callId in answeredCallIds || callId in ringingStoppedCallIds
}
