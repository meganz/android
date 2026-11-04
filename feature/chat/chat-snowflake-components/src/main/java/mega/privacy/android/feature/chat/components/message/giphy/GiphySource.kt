package mega.privacy.android.feature.chat.components.message.giphy

import android.net.Uri
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import timber.log.Timber

/**
 * Calculates the size at which a giphy is shown in the chat.
 *
 * The dimensions come from the sender's message meta and cannot be trusted, so non-positive
 * values fall back to a square and the height is capped.
 *
 * @param width Width of the giphy in pixels, as sent in the message meta.
 * @param height Height of the giphy in pixels, as sent in the message meta.
 * @return The display size.
 */
fun giphyDisplaySize(width: Int, height: Int): DpSize {
    if (width <= 0 || height <= 0) return DpSize(GIPHY_MAX_WIDTH.dp, GIPHY_MAX_WIDTH.dp)

    val displayWidth = minOf(GIPHY_MAX_WIDTH, width)
    val displayHeight = (displayWidth.toLong() * height / width)
        .coerceIn(1L, GIPHY_MAX_HEIGHT.toLong())
        .toInt()
    return DpSize(displayWidth.dp, displayHeight.dp)
}

/**
 * Gets the URL from which a giphy source is loaded, replacing the giphy scheme with the MEGA Giphy
 * endpoint.
 *
 * The source comes from the sender's message meta and cannot be trusted, so only sources served by
 * the MEGA Giphy endpoint are accepted.
 *
 * @param src Source of the giphy, for example its webp source.
 * @return The URL on the MEGA Giphy endpoint, or null if the source does not point to it.
 */
fun giphyUrl(src: String?): String? {
    if (src == null) return null
    val url = when {
        src.startsWith(GIPHY_URL) -> BASE_URL + src.removePrefix(GIPHY_URL)
        src.startsWith(BASE_URL) -> src
        else -> null
    }
    val uri = url?.let { Uri.parse(it) }
        ?.takeIf { it.scheme == GIPHY_SCHEME && it.host == GIPHY_HOST }
    if (uri == null) Timber.w("Rejected giphy src: $src")
    return uri?.toString()
}

private const val GIPHY_MAX_WIDTH = 256

// Limits the height in dp so that a height from the sender cannot make one message very tall.
// Giphy renditions are about 200 pixels high, so a real giphy never reaches this limit.
private const val GIPHY_MAX_HEIGHT = 1024
private const val BASE_URL = "https://giphy.mega.nz/"
private const val GIPHY_URL = "giphy://"
private const val GIPHY_SCHEME = "https"
private const val GIPHY_HOST = "giphy.mega.nz"
