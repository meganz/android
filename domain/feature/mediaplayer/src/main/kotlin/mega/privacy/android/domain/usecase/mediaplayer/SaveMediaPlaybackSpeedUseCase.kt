package mega.privacy.android.domain.usecase.mediaplayer

import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackInfo
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackSpeed
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.repository.MediaPlayerRepository
import javax.inject.Inject
import kotlin.math.abs

/**
 * Use case to store the playback speed a media item is playing at.
 *
 * Only a speed other than [MediaPlaybackSpeed.DEFAULT_SPEED] is stored, and returning an item to
 * the default speed drops its stored speed, so an item the user never changed costs no storage.
 */
class SaveMediaPlaybackSpeedUseCase @Inject constructor(
    private val mediaPlayerRepository: MediaPlayerRepository,
) {

    /**
     * Invoke
     *
     * @param mediaHandle the media handle
     * @param speed the speed the item is now playing at
     * @param mediaType the type of the media item
     */
    suspend operator fun invoke(mediaHandle: Long, speed: Float, mediaType: MediaType) {
        if (mediaHandle == MediaPlaybackInfo.INVALID_MEDIA_HANDLE) return
        if (abs(speed - MediaPlaybackSpeed.DEFAULT_SPEED) < SPEED_TOLERANCE) {
            mediaPlayerRepository.deleteMediaPlaybackSpeed(mediaHandle)
        } else {
            mediaPlayerRepository.insertOrUpdateMediaPlaybackSpeed(
                MediaPlaybackSpeed(
                    mediaHandle = mediaHandle,
                    speed = speed,
                    mediaType = mediaType,
                )
            )
        }
    }

    companion object {
        /**
         * Half of the 0.05 step the speed ruler moves in, so every value the user can pick is
         * either the default speed or further than this from it.
         */
        private const val SPEED_TOLERANCE = 0.025f
    }
}
