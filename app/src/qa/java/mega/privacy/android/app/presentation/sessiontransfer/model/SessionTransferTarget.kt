package mega.privacy.android.app.presentation.sessiontransfer.model

import java.net.URI

/**
 * Web page that a session transfer link opens
 *
 * @property path Path that the SDK puts in the session transfer link, for example "mtool"
 * @property origin Scheme and host that replace the host of the SDK link, for example
 * "https://test.developers.mega.co.nz". If null, the link keeps the host from the SDK.
 */
internal data class SessionTransferTarget(
    val path: String,
    val origin: String?,
) {

    /**
     * Replaces the scheme and host of the session transfer link that the SDK created with [origin],
     * and keeps the fragment of the link
     *
     * @param sessionTransferUrl Link from the SDK, for example "https://mega.app/#sitetransfer!..."
     * @return The link with [origin], or [sessionTransferUrl] if [origin] is null or the link has
     * no fragment
     */
    fun retarget(sessionTransferUrl: String): String {
        val fragmentStart = sessionTransferUrl.indexOf('#')
        if (origin == null || fragmentStart < 0) return sessionTransferUrl
        return "$origin/${sessionTransferUrl.substring(fragmentStart)}"
    }

    companion object {

        /**
         * Parses the text that the user typed
         *
         * A web link, for example "https://test.developers.mega.co.nz/d", gives its fragment or
         * path to the SDK and keeps its host. A link without a scheme, for example
         * "test.developers.mega.co.nz/d", uses https. Any other text is a path on the SDK host.
         */
        fun parse(input: String): SessionTransferTarget {
            val text = input.trim()
            val uri = parseWebUri(text) ?: parseWebUri("https://$text")?.takeIf { looksLikeHost(text) }
                ?: return SessionTransferTarget(path = text.trimStart('/', '#'), origin = null)
            val path = uri.rawFragment?.takeIf { it.isNotEmpty() }
                ?: uri.rawPath.orEmpty().trim('/')
            val scheme = uri.scheme.lowercase()
            return SessionTransferTarget(path = path, origin = "$scheme://${uri.rawAuthority}")
        }

        private fun parseWebUri(text: String): URI? = runCatching { URI(text) }.getOrNull()
            ?.takeIf { it.scheme?.lowercase() in WEB_SCHEMES && !it.host.isNullOrEmpty() }

        // A path such as "mtool" or "fm/account" has no dot in its first segment, but a host has.
        private fun looksLikeHost(text: String) = text.substringBefore('/').contains('.')

        private val WEB_SCHEMES = setOf("http", "https")
    }
}
