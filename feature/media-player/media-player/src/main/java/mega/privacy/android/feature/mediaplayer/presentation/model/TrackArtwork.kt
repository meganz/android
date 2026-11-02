package mega.privacy.android.feature.mediaplayer.presentation.model

import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.feature.mediaplayer.data.model.EmbeddedArtwork

/**
 * The images a track can be drawn from. The card draws [thumbnailData] underneath and
 * [artworkUri], or [previewData] when there is none, over it. [embeddedArtwork] takes that
 * place only once the preview has failed or there is none to fetch.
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
 * @property embeddedArtwork Cover art from the track's own tags, or `null` when the track has
 * none. It holds the same 400x400 the preview does, so it is drawn only when the preview is not
 * going to arrive. `null` for a track that is not the playing one, which has no tags read yet.
 */
data class TrackArtwork(
    val artworkUri: String?,
    val thumbnailData: ThumbnailData?,
    val previewData: ThumbnailData?,
    val embeddedArtwork: EmbeddedArtwork?,
)
