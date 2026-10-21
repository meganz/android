package mega.privacy.android.feature.mediaplayer.presentation.model

import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData

/**
 * The two images a track can be drawn from, in the order the player tries them.
 *
 * A track with neither is still drawn, as the audio placeholder icon, so that the artwork strip
 * has a card for every track in reach of a swipe.
 *
 * @property artworkUri Artwork embedded in the file's metadata, or `null` when it has none.
 * @property thumbnailData Thumbnail of the MEGA node, or `null` when the track is not backed by
 * one, as for a chat attachment or a file inside a zip.
 */
data class TrackArtwork(
    val artworkUri: String?,
    val thumbnailData: ThumbnailData?,
)
