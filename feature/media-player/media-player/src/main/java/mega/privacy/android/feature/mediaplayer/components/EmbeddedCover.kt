package mega.privacy.android.feature.mediaplayer.components

import mega.privacy.android.feature.mediaplayer.data.model.EmbeddedArtwork

/**
 * Cache key for the tag cover. Derived from the bytes rather than the media id: the id is a new
 * UUID every time the queue is rebuilt, and the same track can be given new cover bytes, so an
 * id-based key both misses on a rebuild and serves the previous cover after a replacement.
 */
internal fun EmbeddedArtwork.memoryCacheKey() =
    "audio-tag-cover:${bytes.size}-${bytes.contentHashCode()}"

/**
 * The tag cover to draw over the thumbnail, or `null` to draw none.
 *
 * Held back until the image above the thumbnail has a result, because that image is the same
 * size and replacing it gains nothing. [topLoaded] rather than the bitmap it produced: an image
 * the loader did not decode into a bitmap has still loaded.
 */
internal fun embeddedCoverToDraw(
    embeddedArtwork: EmbeddedArtwork?,
    hasTopImage: Boolean,
    topSettled: Boolean,
    topLoaded: Boolean,
): EmbeddedArtwork? = embeddedArtwork?.takeIf { !hasTopImage || (topSettled && !topLoaded) }
