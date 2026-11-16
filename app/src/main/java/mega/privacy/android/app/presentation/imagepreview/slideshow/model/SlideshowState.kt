package mega.privacy.android.app.presentation.imagepreview.slideshow.model

import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.app.presentation.imagepreview.slideshow.video.SlideshowVideoPlaybackState
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.entity.slideshow.SlideshowSpeed

/**
 * Slideshow ViewState
 *
 * @property isInitialized
 * @property imageNodes Slideshow imageNodes
 * @property currentImageNode Current imageNode
 * @property currentImageNodeIndex Current imageNode index
 * @property order Slideshow play order
 * @property speed Slideshow speed
 * @property repeat Loop play
 * @property isPlaying play or pause
 * @property includeVideos Whether [imageNodes] can contain videos as well as images
 * @property isVideoSoundEnabled Whether the video slides play with sound
 * @property video Playback state of the video slides
 * @property advanceToPage Triggered with the page the slideshow should move to next
 */
data class SlideshowState(
    val isInitialized: Boolean = false,
    val imageNodes: List<ImageNode> = emptyList(),
    val currentImageNode: ImageNode? = null,
    val currentImageNodeIndex: Int = 0,
    val order: SlideshowOrder? = null,
    val speed: SlideshowSpeed? = null,
    val repeat: Boolean = false,
    val isPlaying: Boolean = false,
    val isSecureSlideshowTutorialShown: Boolean? = null,
    val includeVideos: Boolean = false,
    val isVideoSoundEnabled: Boolean = true,
    val video: SlideshowVideoPlaybackState = SlideshowVideoPlaybackState(),
    val advanceToPage: StateEventWithContent<Int> = consumed(),
)

internal data class ImageResultStatus(
    val progress: Int,
    val isFullyLoaded: Boolean,
    val imagePath: String?,
    val errorImagePath: String?,
)
