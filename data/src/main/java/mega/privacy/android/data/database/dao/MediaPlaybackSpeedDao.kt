package mega.privacy.android.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import mega.privacy.android.data.database.MegaDatabaseConstant
import mega.privacy.android.data.database.entity.MediaPlaybackSpeedEntity
import mega.privacy.android.domain.entity.mediaplayer.MediaType

@Dao
internal interface MediaPlaybackSpeedDao {
    @Query("SELECT * FROM ${MegaDatabaseConstant.TABLE_MEDIA_PLAYBACK_SPEED} WHERE mediaHandle = :handle")
    suspend fun getMediaPlaybackSpeed(handle: Long): MediaPlaybackSpeedEntity?

    @Query("DELETE FROM ${MegaDatabaseConstant.TABLE_MEDIA_PLAYBACK_SPEED} WHERE mediaHandle = :handle")
    suspend fun removeMediaPlaybackSpeed(handle: Long)

    @Query("DELETE FROM ${MegaDatabaseConstant.TABLE_MEDIA_PLAYBACK_SPEED}")
    suspend fun clearAllMediaPlaybackSpeeds()

    /**
     * Delete the speeds of one media type beyond the max limit, keeping the most recently written.
     *
     * The limit counts each media type on its own, so a long run of audio speeds cannot evict a
     * video one. `mediaHandle` breaks ties so the surviving set stays defined when rows share a
     * timestamp.
     */
    @Query(
        """
        DELETE FROM ${MegaDatabaseConstant.TABLE_MEDIA_PLAYBACK_SPEED}
        WHERE media_type = :mediaType AND mediaHandle NOT IN (
            SELECT mediaHandle FROM ${MegaDatabaseConstant.TABLE_MEDIA_PLAYBACK_SPEED}
            WHERE media_type = :mediaType
            ORDER BY updated_at DESC, mediaHandle DESC
            LIMIT :maxItems
        )
        """
    )
    suspend fun deleteExcessItems(mediaType: MediaType, maxItems: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateMediaPlaybackSpeed(entity: MediaPlaybackSpeedEntity)

    /**
     * Insert or update a playback speed and prune excess speeds of the same media type.
     *
     * Replacing an existing row cannot push the table over the limit, so pruning only runs when
     * this write adds a row.
     */
    @Transaction
    suspend fun insertAndPrune(
        entity: MediaPlaybackSpeedEntity,
        maxItems: Int = MAX_STORED_PLAYBACK_SPEEDS,
    ) {
        val isNewRow = getMediaPlaybackSpeed(entity.mediaHandle) == null
        insertOrUpdateMediaPlaybackSpeed(entity)
        if (isNewRow) deleteExcessItems(entity.mediaType, maxItems)
    }

    companion object {
        /**
         * Maximum number of playback speeds to retain per media type. A row is only written when
         * the user sets a speed other than the default, so reaching this takes that many items
         * deliberately given a speed.
         */
        const val MAX_STORED_PLAYBACK_SPEEDS = 1000
    }
}
