package mega.privacy.android.feature.chat.room.view.row

import timber.log.Timber

/**
 * Calculates the size in dp at which a giphy shows in the chat room.
 *
 * The sender's client writes the dimensions in the message meta, so they cannot be trusted. A
 * non-positive width or height gives a square, and the height is clamped so that one message
 * cannot become a very large bubble.
 *
 * @param width Width of the giphy from the message meta.
 * @param height Height of the giphy from the message meta.
 * @return The display width and height, in dp.
 */
internal fun calculateGiphyDisplaySize(width: Int, height: Int): Pair<Int, Int> {
    if (width <= 0 || height <= 0) return GIPHY_MAX_WIDTH to GIPHY_MAX_WIDTH

    val displayWidth = minOf(GIPHY_MAX_WIDTH, width)
    val displayHeight = (displayWidth.toLong() * height / width)
        .coerceIn(1L, GIPHY_MAX_HEIGHT.toLong())
        .toInt()
    return displayWidth to displayHeight
}

/**
 * Gets the URL from which the app loads a giphy, for the message row and for the full screen
 * viewer.
 *
 * The sender's client writes the source, so the app accepts only sources on the MEGA Giphy
 * endpoint. A `giphy://` source is rewritten to the endpoint. Every accepted URL starts with
 * [GIPHY_BASE_URL] including its trailing slash, so the scheme is always https and the host is
 * always the MEGA Giphy host.
 *
 * @param src The webp or mp4 source from the message meta.
 * @return The URL on the MEGA Giphy endpoint, or null if [src] does not point to it.
 */
internal fun giphyUrlOrNull(src: String?): String? {
    val url = when {
        src == null -> null
        src.startsWith(GIPHY_SCHEME_PREFIX) ->
            GIPHY_BASE_URL + src.removePrefix(GIPHY_SCHEME_PREFIX)

        src.startsWith(GIPHY_BASE_URL) -> src
        else -> null
    }
    if (url == null && src != null) Timber.w("Rejected a giphy source that is not on the MEGA Giphy endpoint")
    return url
}

private const val GIPHY_MAX_WIDTH = 256

// Giphy sends fixed-height renditions of about 200 px, so real GIFs never reach this cap.
private const val GIPHY_MAX_HEIGHT = 1024
private const val GIPHY_BASE_URL = "https://giphy.mega.nz/"
private const val GIPHY_SCHEME_PREFIX = "giphy://"
