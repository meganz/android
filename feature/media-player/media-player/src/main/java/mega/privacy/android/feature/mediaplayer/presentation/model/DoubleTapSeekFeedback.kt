package mega.privacy.android.feature.mediaplayer.presentation.model

/**
 * How far the current run of double taps has moved the position, and in which direction.
 *
 * @property forward Whether the run is moving towards the end of the track.
 * @property seconds How far the run has moved the position so far, always positive.
 */
data class DoubleTapSeekFeedback(
    val forward: Boolean,
    val seconds: Int,
)
