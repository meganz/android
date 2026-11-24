package mega.privacy.android.domain.entity.backgroundwork

/**
 * The network constraint of a background work request.
 */
enum class BackgroundWorkNetworkConstraint {
    /**
     * The work runs only on an unmetered network.
     */
    Unmetered,

    /**
     * The work runs on any connected network.
     */
    Connected,

    /**
     * The work has no network constraint.
     */
    None,
}
