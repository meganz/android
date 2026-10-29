package mega.privacy.android.app.presentation.videoplayer.model

import androidx.annotation.DrawableRes
import mega.privacy.android.app.utils.Constants.INVALID_VALUE
import mega.privacy.android.feature.mediaplayer.presentation.model.MediaQueueItemType
import mega.privacy.android.icon.pack.R as iconPackR


/**
 * The entity for the video player feature.
 * This entity serves as a unified structure for representing video data from various sources,
 * standardizing diverse data types for consistent handling in the video player.
 *
 * @property icon the icon of play list item
 * @property nodeHandle node handle
 * @property nodeName node name
 * @property type item type
 * @property size size of the node
 * @property duration the duration of media item
 * @property isSensitive whether the item is marked as sensitive
 * @property isSelected whether the item is selected
 * @property playerIndex the item's index in the media player, as passed to the seek APIs. The
 * queue is displayed in playback order, which is the same as this index order until shuffle
 * reorders playback, so an index taken from the displayed position must not be given to the
 * player. It is [INVALID_VALUE] when the player holds no item for this node, which leaves the
 * row visible but not seekable, and is the default so that a list that was never numbered is
 * not seekable either.
 */
data class VideoPlayerItem(
    @DrawableRes val icon: Int = iconPackR.drawable.ic_video_medium_solid,
    val nodeHandle: Long,
    val nodeName: String,
    val type: MediaQueueItemType,
    val size: Long,
    val duration: String,
    val isSensitive: Boolean? = null,
    val isSelected: Boolean = false,
    val playerIndex: Int = INVALID_VALUE,
)
