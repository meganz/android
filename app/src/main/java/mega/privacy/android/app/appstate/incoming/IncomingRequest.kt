package mega.privacy.android.app.appstate.incoming

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * A request that another app or another screen sends to [mega.privacy.android.app.appstate.MegaActivity].
 */
sealed interface IncomingRequest : Parcelable {

    /**
     * A MEGA link, which the deep link handlers open.
     *
     * @property url the link
     */
    @Parcelize
    data class MegaLink(val url: String) : IncomingRequest

    /**
     * Content that another app sends to open, for example a local file.
     *
     * The MIME type is kept with the uri because a content uri often has no file extension, so the
     * uri alone cannot identify the content after a configuration change or process death.
     *
     * @property uri the uri of the content
     * @property mimeType the MIME type that the sender declares, if any
     */
    @Parcelize
    data class ExternalContent(val uri: String, val mimeType: String?) : IncomingRequest
}
