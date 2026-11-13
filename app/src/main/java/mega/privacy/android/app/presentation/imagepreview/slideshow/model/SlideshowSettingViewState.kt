package mega.privacy.android.app.presentation.imagepreview.slideshow.model

import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.entity.slideshow.SlideshowSpeed

/**
 * Slideshow Setting ViewState
 *
 * @property order Slideshow play order
 * @property speed Slideshow speed
 * @property repeat Loop play
 * @property videos Whether the slideshow also plays videos
 * @property videoSound Whether slideshow videos play with sound
 * @property isVideoPlaybackFeatureEnabled Whether the videos setting is offered to the user
 */
data class SlideshowSettingViewState(
    val order: SlideshowOrder? = null,
    val speed: SlideshowSpeed? = null,
    val repeat: Boolean = false,
    val videos: Boolean = false,
    val videoSound: Boolean = true,
    val isVideoPlaybackFeatureEnabled: Boolean = false,
)