package mega.privacy.android.data.mapper

import mega.privacy.android.data.database.entity.MediaPlaybackSpeedEntity
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackSpeed
import javax.inject.Inject

/**
 * Mapper for converting to MediaPlaybackSpeedEntity
 */
class MediaPlaybackSpeedEntityMapper @Inject constructor() {

    /**
     * @param speed the domain playback speed to map
     * @param updatedAt epoch millis to stamp the row with, supplied by the caller so the
     * mapping stays a pure function of its inputs
     */
    operator fun invoke(speed: MediaPlaybackSpeed, updatedAt: Long) = MediaPlaybackSpeedEntity(
        mediaHandle = speed.mediaHandle,
        speed = speed.speed,
        mediaType = speed.mediaType,
        updatedAt = updatedAt,
    )
}
