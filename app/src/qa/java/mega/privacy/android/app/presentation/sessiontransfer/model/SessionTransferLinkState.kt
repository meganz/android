package mega.privacy.android.app.presentation.sessiontransfer.model

/**
 * State of the session transfer link on the session transfer test screen
 */
internal sealed interface SessionTransferLinkState {

    /**
     * The user did not request a link yet
     */
    data object Idle : SessionTransferLinkState

    /**
     * The SDK is creating the link
     */
    data object Loading : SessionTransferLinkState

    /**
     * The link is ready
     *
     * @property link Session transfer link. It contains the session and the master key, so it must
     * never be logged.
     */
    data class Ready(val link: String) : SessionTransferLinkState {
        override fun toString() = "Ready(link=<redacted>)"
    }

    /**
     * The SDK could not create the link
     */
    data object Failed : SessionTransferLinkState
}
