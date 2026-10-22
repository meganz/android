package mega.privacy.android.domain.entity.call

/**
 * A call progress tone. A tone plays in a loop until it is stopped.
 *
 * The entries are in the order of priority, from the lowest to the highest. When more than one
 * tone is started, only the tone with the highest priority plays.
 */
enum class CallTone {
    /**
     * The tone that the caller hears while the other side of a one-to-one call rings.
     */
    Ringback,

    /**
     * The tone that tells the user about an incoming call while the user is already in a call. It
     * replaces the ringtone, so that the ringtone does not interrupt the conversation.
     */
    CallWaiting,
}
