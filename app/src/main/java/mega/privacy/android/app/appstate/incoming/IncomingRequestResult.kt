package mega.privacy.android.app.appstate.incoming

import androidx.navigation3.runtime.NavKey
import mega.privacy.android.navigation.contract.NavOptions

/**
 * Result of resolving an [IncomingRequest].
 */
sealed interface IncomingRequestResult {

    /**
     * The request is a MEGA link.
     *
     * @property url the link
     */
    data class MegaLink(val url: String) : IncomingRequestResult

    /**
     * The request is external content, and [navKeys] show it.
     *
     * @property navOptions the options of the navigation to [navKeys], or null for none
     */
    data class ExternalContent(
        val navKeys: List<NavKey>,
        val navOptions: NavOptions? = null,
    ) : IncomingRequestResult

    /**
     * The request is external content that must not or cannot be opened.
     */
    data class Rejected(val reason: RejectReason) : IncomingRequestResult
}

/**
 * Reason why external content is rejected.
 */
enum class RejectReason {
    /** The uri is missing or uses an unsupported scheme. */
    InvalidUri,

    /**
     * No handler can show the content, or its MIME type is unknown.
     */
    UnsupportedType,

    /**
     * The uri resolves into the app private storage.
     */
    PrivateStorage,

    /**
     * The content provider denies access to the uri.
     */
    AccessDenied,
}
