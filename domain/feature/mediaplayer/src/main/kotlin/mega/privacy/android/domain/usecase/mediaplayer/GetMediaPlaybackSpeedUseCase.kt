package mega.privacy.android.domain.usecase.mediaplayer

import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackSpeed
import mega.privacy.android.domain.repository.MediaPlayerRepository
import javax.inject.Inject

/**
 * Use case to get the playback speed a media item must play at.
 */
class GetMediaPlaybackSpeedUseCase @Inject constructor(
    private val mediaPlayerRepository: MediaPlayerRepository,
) {

    /**
     * Invoke
     *
     * Returns a speed for every item, because the speed belongs to the player and not to the
     * item: an item with no stored speed must be played at [MediaPlaybackSpeed.DEFAULT_SPEED] to
     * undo the speed of the item played before it.
     *
     * @param mediaHandle the media handle
     * @return the stored speed, or [MediaPlaybackSpeed.DEFAULT_SPEED] when the item has none
     */
    suspend operator fun invoke(mediaHandle: Long): Float =
        mediaPlayerRepository.getMediaPlaybackSpeed(mediaHandle)?.speed
            ?: MediaPlaybackSpeed.DEFAULT_SPEED
}
