package mega.privacy.android.domain.entity.call

/**
 * Reason that a call registered with the system call integration ends. The system shows the
 * reason to the user, for example in the call log.
 */
enum class SystemCallDisconnectReason {
    /**
     * The local user ended the call.
     */
    Local,

    /**
     * Another participant or a moderator ended the call.
     */
    Remote,

    /**
     * The local user rejected or ignored the incoming call.
     */
    Rejected,

    /**
     * The incoming call stopped ringing before the local user answered it.
     */
    Missed,

    /**
     * Another client of the local user answered the incoming call.
     */
    AnsweredElsewhere,

    /**
     * The call ended because of an error.
     */
    Error,
}
