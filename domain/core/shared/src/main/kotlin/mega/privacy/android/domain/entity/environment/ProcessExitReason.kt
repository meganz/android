package mega.privacy.android.domain.entity.environment

/**
 * Reason why the previous app process ended
 */
enum class ProcessExitReason {

    /**
     * The user stopped the app: a force stop, a removal from Recents, or a stopped Android user.
     * Only a force stop cancels the scheduled background work.
     */
    UserForceStop,

    /**
     * Any other recorded reason
     */
    Other,

    /**
     * No reason is recorded, or the Android version cannot report it
     */
    Unknown,
}
