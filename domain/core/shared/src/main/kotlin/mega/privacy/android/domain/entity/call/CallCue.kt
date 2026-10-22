package mega.privacy.android.domain.entity.call

/**
 * A short sound that tells the user about an event in a call. A cue plays one time.
 */
enum class CallCue {
    /**
     * The participation of the user in the call ended.
     */
    CallEnded,

    /**
     * Another participant joined the call.
     */
    ParticipantJoined,

    /**
     * Another participant left the call.
     */
    ParticipantLeft,

    /**
     * The call lost the connection and tries to connect again.
     */
    Reconnecting,

    /**
     * A user entered the waiting room of the call.
     */
    WaitingRoomUserEntered,
}
