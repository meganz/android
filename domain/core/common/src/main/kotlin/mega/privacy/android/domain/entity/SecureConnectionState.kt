package mega.privacy.android.domain.entity

/**
 * State of the secure connection to the API.
 */
sealed interface SecureConnectionState {

    /**
     * The connection is verified, or no SSL verification failure occurred since the last
     * verified response or logout.
     */
    data object Verified : SecureConnectionState

    /**
     * An SSL verification failure occurred and the user has not acknowledged it yet.
     */
    data object FailedUnacknowledged : SecureConnectionState

    /**
     * An SSL verification failure occurred and the user has acknowledged it, but the connection
     * is still not verified.
     */
    data object FailedAcknowledged : SecureConnectionState
}
