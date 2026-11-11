package mega.privacy.android.data.mapper

import mega.privacy.android.data.database.entity.MediaPlaybackSpeedEntity
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackSpeed
import javax.inject.Inject

/**
 * Mapper for converting to MediaPlaybackSpeed
 */
class MediaPlaybackSpeedMapper @Inject constructor() {

    operator fun invoke(entity: MediaPlaybackSpeedEntity) = MediaPlaybackSpeed(
        mediaHandle = entity.mediaHandle,
        speed = entity.speed,
        mediaType = entity.mediaType,
    )
}
