package mega.privacy.android.navigation.destination

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Opens the giphy of a chat message full screen.
 *
 * @property src The webp source of the giphy from the message meta, or its URL on the MEGA Giphy
 * endpoint. The sender's client writes the source, so the destination shows only a source on the
 * MEGA Giphy endpoint.
 * @property title Title of the giphy, as written by the sender's client.
 */
@Serializable
data class GiphyViewerNavKey(
    val src: String,
    val title: String? = null,
) : NavKey {
    override fun toString() = "GiphyViewerNavKey(hasTitle=${title != null})"
}
