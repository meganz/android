package mega.privacy.android.feature.photos.mapper

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.core.formatter.mapper.DurationInSecondsTextMapper
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedVideoNode
import mega.privacy.android.domain.entity.videosection.FavouritesVideoPlaylist
import mega.privacy.android.domain.entity.videosection.SystemVideoPlaylist
import mega.privacy.android.domain.entity.videosection.UserVideoPlaylist
import mega.privacy.android.domain.entity.videosection.VideoPlaylist
import mega.privacy.android.feature.photos.presentation.playlists.model.VideoPlaylistUiEntity
import mega.privacy.android.shared.resources.R as SharedR
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * The mapper class to convert the VideoPlaylist to VideoPlaylistUIEntity
 */
class VideoPlaylistUiEntityMapper @Inject constructor(
    private val durationInSecondsTextMapper: DurationInSecondsTextMapper,
    @ApplicationContext private val context: Context,
) {

    /**
     * Convert to VideoPlaylist to VideoPlaylistUIEntity
     *
     * @param videoPlaylist The video playlist
     * @param showHiddenItems If false, the mapper removes the hidden videos and the videos in hidden
     * folders before it calculates the thumbnails, the number of videos and the total duration.
     */
    operator fun invoke(videoPlaylist: VideoPlaylist, showHiddenItems: Boolean): VideoPlaylistUiEntity {
        val videos = videoPlaylist.videos?.let { videos ->
            if (showHiddenItems) {
                videos
            } else {
                videos.filterNot { it.isMarkedSensitive || it.isSensitiveInherited }
            }
        }
        val thumbnailVideos = getThumbnailVideos(videos.orEmpty())
        return VideoPlaylistUiEntity(
            id = if (videoPlaylist is UserVideoPlaylist) videoPlaylist.id else NodeId(-1),
            title = when (videoPlaylist) {
                is UserVideoPlaylist -> videoPlaylist.title
                is FavouritesVideoPlaylist -> context.getString(SharedR.string.video_section_title_favourite_playlist)
                else -> ""
            },
            cover = if (videoPlaylist is UserVideoPlaylist) videoPlaylist.cover else null,
            creationTime = if (videoPlaylist is UserVideoPlaylist) videoPlaylist.creationTime else 0,
            modificationTime = if (videoPlaylist is UserVideoPlaylist) videoPlaylist.modificationTime else 0,
            thumbnailList = videos?.let {
                if (it.isEmpty()) {
                    null
                } else {
                    thumbnailVideos.map { videoNode -> videoNode.id }
                }
            },
            sensitiveThumbnailIndices = thumbnailVideos
                .withIndex()
                .filter { it.value.isMarkedSensitive || it.value.isSensitiveInherited }
                .mapTo(mutableSetOf()) { it.index },
            numberOfVideos = videos?.size ?: 0,
            totalDuration = getTotalDuration(videos),
            isSystemVideoPlayer = videoPlaylist is SystemVideoPlaylist
        )
    }

    private fun getTotalDuration(videos: List<TypedVideoNode>?): String {
        return if (videos.isNullOrEmpty()) {
            ""
        } else {
            val durationSeconds = videos.sumOf { it.duration.inWholeSeconds }.seconds
            durationInSecondsTextMapper(durationSeconds)
        }
    }


    private fun getThumbnailVideos(videos: List<TypedVideoNode>) =
        videos.filter {
            it.hasThumbnail
        }.take(
            if (videos.size > MAX_THUMBNAIL_COUNT) {
                MAX_THUMBNAIL_COUNT
            } else {
                videos.size
            }
        )

    companion object {
        private const val MAX_THUMBNAIL_COUNT = 4
    }
}
