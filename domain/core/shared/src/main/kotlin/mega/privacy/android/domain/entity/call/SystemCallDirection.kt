package mega.privacy.android.domain.entity.call

/**
 * Direction of a call that is registered with the system call integration.
 */
enum class SystemCallDirection {
    /**
     * Another user calls the local user. The system shows the call as ringing until it is answered.
     */
    Incoming,

    /**
     * The local user starts the call or joins a call that is already in progress.
     */
    Outgoing,
}
