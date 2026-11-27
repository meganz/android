package mega.privacy.android.domain.entity.slideshow

/**
 * The slideshow options that the `autoplay` parameter of a link gives. They replace the slideshow
 * settings of the user for the slideshow that the link starts.
 *
 * @property speed how long an image stays on screen
 * @property order the order of the slides
 * @property isRepeat whether the slideshow starts again after the last slide
 * @property isVideoIncluded whether the slideshow plays videos
 * @property isAutoStart whether the slideshow plays when it opens. When false, it opens paused
 * and plays when the user taps the play button.
 * @property isRandomStart whether the first slide is a random item
 * @property startHandle the Base64 handle of the node to show first, or null when the link gives none
 */
data class SlideshowAutoplayOptions(
    val speed: SlideshowSpeed = SlideshowSpeed.Normal,
    val order: SlideshowOrder = SlideshowOrder.Oldest,
    val isRepeat: Boolean = true,
    val isVideoIncluded: Boolean = false,
    val isAutoStart: Boolean = false,
    val isRandomStart: Boolean = false,
    val startHandle: String? = null,
)
