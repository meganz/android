package mega.privacy.android.domain.entity.mediaplayer

/**
 * The playback speed a media item was last played at.
 *
 * Kept apart from [MediaPlaybackInfo]: a position is cleared when the item plays to its end,
 * while the speed must survive that so a replay starts at the speed the user picked.
 *
 * @property mediaHandle The unique identifier for the media item.
 * @property speed The playback speed, where 1.0 is the normal speed.
 * @property mediaType The type of media (e.g., audio, video).
 */
data class MediaPlaybackSpeed(
    val mediaHandle: Long,
    val speed: Float,
    val mediaType: MediaType,
) {
    companion object {
        /**
         * The speed a media item plays at when it has no stored speed.
         */
        const val DEFAULT_SPEED = 1f
    }
}
