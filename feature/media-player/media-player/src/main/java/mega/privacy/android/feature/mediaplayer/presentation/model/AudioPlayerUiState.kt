package mega.privacy.android.feature.mediaplayer.presentation.model

import androidx.compose.runtime.Stable
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.EXTERNAL_FILE_ADAPTER

/**
 * UI state for the revamped audio player.
 */
@Stable
sealed interface AudioPlayerUiState {

    /** Player not yet initialised or connecting to the media service. */
    data object Loading : AudioPlayerUiState

    /**
     * Player is ready and metadata is available.
     *
     * @property isPlaying Whether the player is currently playing.
     * @property currentPosition Current playback position in milliseconds.
     * @property duration Total duration of the current item in milliseconds.
     * @property title Track title from media metadata.
     * @property artist Artist name from media metadata.
     * @property artworkUri Artwork URI string from media metadata. [artwork] is the canonical
     * form of the same image and the one new code reads; this and [thumbnailData] stay for the
     * landscape player, which has no artwork strip and still takes the two images separately.
     * @property repeatMode Current repeat mode.
     * @property shuffleEnabled Whether shuffle mode is enabled.
     * @property isLoading Whether the player is buffering mid-playback, or the service is
     * retrying a track that failed to play. Both are the same thing to the user: the track
     * is not playing yet and nothing is waiting on them.
     * @property currentPlayingHandle Handle of the currently playing node, or `null` if no item is loaded.
     * @property currentPlayingItemName Name of the currently playing item.
     * @property hasPlaylist Whether there is more than one item in the queue.
     * @property hasNext Whether skip-next can advance to another item; drives the next button's enabled state.
     * @property currentAdapterType The adapter type from the launch intent.
     * @property thumbnailData Thumbnail of the playing node, on the same terms as [artworkUri].
     * @property previewData Preview of the playing node. It holds more pixels than
     * [thumbnailData], and the player draws it in the thumbnail's place once it loads.
     * @property nodeSourceType The node source type derived from the adapter type.
     * @property fileLinkUrl Public file-link URL; non-null only for file-link launches.
     * @property localFilePath Local file path; non-null only for zip-file launches, and for a file
     * that another app sent, where it is the path of the copy that the player plays.
     * @property chatId Chat room ID; non-null only for chat launches.
     * @property msgId Message ID; non-null only for chat launches.
     * @property currentPlaybackSpeed Current playback speed multiplier. Defaults to `1f` (normal speed).
     * @property currentMediaItemId Opaque id of the playing item, unique within the queue and
     * present for every item whether or not it is backed by a MEGA node. It identifies the track
     * for the UI, where the node handle is `null` for a chat attachment or a file inside a zip.
     * @property artwork Artwork of the playing track, as the portrait artwork strip draws it.
     * @property previousArtwork Artwork of the track before this one in playback order, which the
     * player shows entering from the start edge while the artwork is swiped. `null` at the head
     * of a queue that does not repeat, where there is no track to swipe to.
     * @property nextArtwork Artwork of the track after this one, on the same terms.
     */
    data class Data(
        val isPlaying: Boolean,
        val currentPosition: Long,
        val duration: Long,
        val title: String?,
        val artist: String?,
        val artworkUri: String?,
        val repeatMode: Int,
        val shuffleEnabled: Boolean,
        val isLoading: Boolean,
        val currentPlayingHandle: Long?,
        val currentPlayingItemName: String?,
        val hasPlaylist: Boolean,
        val hasNext: Boolean,
        val currentAdapterType: Int,
        val thumbnailData: ThumbnailData?,
        val previewData: ThumbnailData?,
        val nodeSourceType: NodeSourceType,
        val fileLinkUrl: String?,
        val localFilePath: String?,
        val chatId: Long?,
        val msgId: Long?,
        val currentPlaybackSpeed: Float,
        val currentMediaItemId: String?,
        val artwork: TrackArtwork?,
        val previousArtwork: TrackArtwork?,
        val nextArtwork: TrackArtwork?,
    ) : AudioPlayerUiState {
        /**
         * Whether the playing file is a file that another app sent. It has no node, so the player
         * offers "Save to MEGA" instead of the node actions.
         */
        val isExternalFile: Boolean
            get() = currentAdapterType == EXTERNAL_FILE_ADAPTER
    }
}
