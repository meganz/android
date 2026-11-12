package mega.privacy.android.navigation.contract.externalcontent

import android.net.Uri
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.navigation.contract.NavOptions

/**
 * Opens content that another app sends with [android.content.Intent.ACTION_VIEW], for example a
 * local file that the user opens with MEGA from a file explorer.
 *
 * Feature modules implement this interface and contribute it with `@IntoSet`. A MEGA link is not
 * external content. [mega.privacy.android.navigation.contract.deeplinks.DeepLinkHandler] opens
 * MEGA links.
 *
 * The destinations that a handler returns must open without a session, because the user can open
 * a local file while logged out.
 */
interface ExternalContentHandler {

    /**
     * Priority of this handler. Lower values are tried first.
     */
    val priority: Int get() = 10

    /**
     * Options for the navigation to the destinations of [getNavKeys], or null for none.
     */
    val navOptions: NavOptions? get() = null

    /**
     * @param mimeType the normalized MIME type of the content, for example "application/pdf"
     * @return true if this handler can show content of [mimeType]
     */
    fun canHandle(mimeType: String): Boolean

    /**
     * Get the destinations that show the content.
     *
     * @param uri the uri of the content
     * @param mimeType the normalized MIME type of the content
     * @return the destinations to open, or null if this handler cannot open [uri]
     */
    suspend fun getNavKeys(uri: Uri, mimeType: String): List<NavKey>?
}
