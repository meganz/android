package mega.privacy.android.feature.mediaplayer.videoplayer.data.mapper

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import mega.privacy.android.domain.entity.node.TypedVideoNode
import javax.inject.Inject

/**
 * Maps a video node, or the raw fields of one, to the [MediaItem] the player takes.
 *
 * The node handle is the media id by default, unlike the audio mapper's random UUID and lookup store. Two
 * things fall out of that: the facade can read the handle straight back off a transition, and the
 * id for a given video is the same every time it is built, so a queue that arrives after playback
 * has started extends the timeline rather than replacing it.
 *
 * The file name goes in `displayTitle` rather than `title` for the reason the audio mapper gives:
 * fields set here win over anything read out of the container, so using `title` would hide the
 * real one for good.
 */
class VideoNodeToMediaItemMapper @Inject constructor() {

    operator fun invoke(node: TypedVideoNode, uri: Uri): MediaItem {
        val item = invoke(handle = node.id.longValue, uri = uri, displayName = node.name)
        return item.buildUpon()
            .setMediaMetadata(
                item.mediaMetadata.buildUpon()
                    // The SDK answers -1 for a node with no duration, which Media3 rejects.
                    .setDurationMs(node.duration.inWholeMilliseconds.takeIf { it > 0 })
                    .build()
            )
            .build()
    }

    /**
     * @param mediaId the media id. The default is [handle]. A caller must give a different id
     * when different videos share a handle, because the player keeps the current item when the
     * media id does not change.
     */
    operator fun invoke(
        handle: Long,
        uri: Uri,
        displayName: String? = null,
        mediaId: String = handle.toString(),
    ): MediaItem =
        MediaItem.Builder()
            .setUri(uri)
            .setMediaId(mediaId)
            .apply {
                if (displayName != null) {
                    setMediaMetadata(MediaMetadata.Builder().setDisplayTitle(displayName).build())
                }
            }
            .build()
}
