package mega.privacy.android.app.presentation.imagepreview.slideshow.video

import mega.privacy.android.domain.entity.node.NodeId

/**
 * Playback state of the slideshow's video player.
 *
 * @property currentNodeId the video the player currently has in front, null when it holds none
 * @property isPlaying true while the player is playing the video
 * @property isBuffering true while the player is loading before it can continue
 * @property isFirstFrameRendered true once the current video has drawn a frame to the attached
 * surface, so a poster shown over it can be removed without exposing a black frame
 * @property aspectRatio width divided by height of the current video, null until the player
 * knows its size
 * @property endedNodeId the video that played to its end, until it is replayed or replaced
 * @property failedNodeIds videos that could not be resolved or played
 * @property isPausedBySystem true when the player paused itself because another app took audio
 * focus or the audio output was disconnected, until playback is started again
 */
data class SlideshowVideoPlaybackState(
    val currentNodeId: NodeId? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isFirstFrameRendered: Boolean = false,
    val aspectRatio: Float? = null,
    val endedNodeId: NodeId? = null,
    val failedNodeIds: Set<NodeId> = emptySet(),
    val isPausedBySystem: Boolean = false,
)
