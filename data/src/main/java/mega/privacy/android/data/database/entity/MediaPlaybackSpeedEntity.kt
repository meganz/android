package mega.privacy.android.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import mega.privacy.android.data.database.MegaDatabaseConstant
import mega.privacy.android.domain.entity.mediaplayer.MediaType

/**
 * Entity representing the playback speed a media item was last played at.
 *
 * @property mediaHandle The unique identifier for the media item.
 * @property speed The playback speed, where 1.0 is the normal speed.
 * @property mediaType The type of media (e.g., audio, video).
 * @property updatedAt Epoch millis of the last write, used to decide which row is dropped when
 * the table reaches its per-type limit.
 */
@Entity(tableName = MegaDatabaseConstant.TABLE_MEDIA_PLAYBACK_SPEED)
data class MediaPlaybackSpeedEntity(
    @PrimaryKey
    val mediaHandle: Long,
    val speed: Float,
    @ColumnInfo(name = "media_type")
    val mediaType: MediaType,
    @ColumnInfo(name = "updated_at", defaultValue = "0")
    val updatedAt: Long = 0L,
)
