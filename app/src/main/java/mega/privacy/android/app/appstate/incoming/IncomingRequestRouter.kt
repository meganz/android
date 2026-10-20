package mega.privacy.android.app.appstate.incoming

import android.content.Intent
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import mega.privacy.android.app.appstate.MegaActivity
import mega.privacy.android.app.extensions.isHttpScheme
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.file.GetExternalContentMimeTypeUseCase
import mega.privacy.android.domain.usecase.file.IsUriInAppPrivateStorageUseCase
import mega.privacy.android.domain.usecase.link.GetDecodedUrlRegexPatternTypeUseCase
import mega.privacy.android.navigation.ACTION_PENDING_DEEP_LINK
import mega.privacy.android.navigation.contract.externalcontent.ExternalContentHandler
import timber.log.Timber
import javax.inject.Inject

/**
 * Decides whether an incoming [Intent] is a MEGA link or external content, and finds the
 * destinations that open it.
 *
 * [IncomingRequestRouter] is the only class that reads the raw intent for
 * [Intent.ACTION_VIEW], [MegaActivity.ACTION_DEEP_LINKS] and the pending deep link actions.
 */
class IncomingRequestRouter @Inject constructor(
    private val externalContentHandlers: List<@JvmSuppressWildcards ExternalContentHandler>,
    private val getDecodedUrlRegexPatternTypeUseCase: GetDecodedUrlRegexPatternTypeUseCase,
    private val getExternalContentMimeTypeUseCase: GetExternalContentMimeTypeUseCase,
    private val isUriInAppPrivateStorageUseCase: IsUriInAppPrivateStorageUseCase,
) {

    /**
     * Read the [IncomingRequest] from [intent] without I/O.
     *
     * @return the request, or null if [intent] is not an incoming link or content
     */
    fun fromIntent(intent: Intent): IncomingRequest? {
        // An ACTION_VIEW intent without data is not external content, because the document
        // provider sends such an intent to MegaActivity only to show the login screen.
        val uri = intent.data ?: return null
        return when (intent.action) {
            MegaActivity.ACTION_DEEP_LINKS -> IncomingRequest.MegaLink(uri.toString())

            ACTION_PENDING_DEEP_LINK, Constants.ACTION_JOIN_OPEN_CHAT_LINK ->
                if (intent.type == null && uri.isHttpScheme() && isDeepLink(uri.toString())) {
                    IncomingRequest.MegaLink(uri.toString())
                } else {
                    IncomingRequest.ExternalContent(uri.toString(), intent.type)
                }

            Intent.ACTION_VIEW ->
                if (uri.isHttpScheme() && isMegaLink(uri.toString())) {
                    IncomingRequest.MegaLink(uri.toString())
                } else {
                    IncomingRequest.ExternalContent(uri.toString(), intent.type)
                }

            else -> null
        }
    }

    /**
     * Resolve [request] to the destinations that open it.
     */
    suspend fun resolve(request: IncomingRequest): IncomingRequestResult = when (request) {
        is IncomingRequest.MegaLink -> IncomingRequestResult.MegaLink(request.url)
        is IncomingRequest.ExternalContent -> runCatching { resolveExternalContent(request) }
            .getOrElse { error ->
                // The content comes from another app, so its provider can fail in any way. A
                // failure must not crash MegaActivity.
                when (error) {
                    is CancellationException -> throw error
                    is SecurityException -> {
                        Timber.w(error, "External content: access denied")
                        IncomingRequestResult.Rejected(RejectReason.AccessDenied)
                    }

                    else -> {
                        Timber.e(error, "External content: cannot resolve")
                        IncomingRequestResult.Rejected(RejectReason.UnsupportedType)
                    }
                }
            }
    }

    private suspend fun resolveExternalContent(
        request: IncomingRequest.ExternalContent,
    ): IncomingRequestResult {
        val uri = request.uri.toUri()
        if (uri.scheme !in setOf("content", "file", "http", "https")) {
            return IncomingRequestResult.Rejected(RejectReason.InvalidUri)
        }
        val uriPath = UriPath(request.uri)
        if (isUriInAppPrivateStorageUseCase(uriPath)) {
            Timber.w("External content: rejected uri that resolves into app private storage")
            return IncomingRequestResult.Rejected(RejectReason.PrivateStorage)
        }
        val mimeType = getExternalContentMimeTypeUseCase(uriPath, request.mimeType)
            ?: return IncomingRequestResult.Rejected(RejectReason.UnsupportedType)
        return externalContentHandlers
            .filter { it.canHandle(mimeType) }
            .firstNotNullOfOrNull { it.getNavKeys(uri, mimeType) }
            ?.let { IncomingRequestResult.ExternalContent(it) }
            ?: IncomingRequestResult.Rejected(RejectReason.UnsupportedType)
    }

    private fun isMegaLink(url: String) =
        getDecodedUrlRegexPatternTypeUseCase(url)
            .let { it != null && it != RegexPatternType.RESTRICTED && it != RegexPatternType.WHITELISTED_URL }

    // A pending link to a whitelisted URL also goes to the deep link handlers, because
    // WebViewDeepLinkHandler opens it.
    private fun isDeepLink(url: String) =
        getDecodedUrlRegexPatternTypeUseCase(url)
            .let { it != null && it != RegexPatternType.RESTRICTED }
}
