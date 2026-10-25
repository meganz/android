package mega.privacy.android.feature.mediaplayer.presentation.model

import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData

/**
 * The images a track can be drawn from. The card draws [thumbnailData] underneath and
 * [artworkUri], or [previewData] when there is none, over it.
 *
 * A track with none of them is still drawn, as the audio placeholder icon, so that the artwork
 * strip has a card for every track in reach of a swipe.
 *
 * @property artworkUri Artwork embedded in the file's metadata, or `null` when it has none.
 * @property thumbnailData Thumbnail of the MEGA node, or `null` when the track is not backed by
 * one, as for a chat attachment or a file inside a zip. It holds 200x200 pixels, which the card
 * draws far larger, so it is shown only until [previewData] arrives.
 * @property previewData Preview of the MEGA node, on the same terms as [thumbnailData]. It holds
 * more pixels than the thumbnail, so the card draws it in place of the thumbnail once it loads.
 * The screens the player is opened from do not cache it, so it usually has to be fetched.
 */
data class TrackArtwork(
    val artworkUri: String?,
    val thumbnailData: ThumbnailData?,
    val previewData: ThumbnailData?,
)
