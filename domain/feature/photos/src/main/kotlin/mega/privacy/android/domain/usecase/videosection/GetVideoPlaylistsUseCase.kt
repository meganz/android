package mega.privacy.android.domain.usecase.videosection

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.videosection.SystemVideoPlaylist
import mega.privacy.android.domain.entity.videosection.UserVideoPlaylist
import mega.privacy.android.domain.entity.videosection.VideoPlaylist
import mega.privacy.android.domain.repository.VideoSectionRepository
import mega.privacy.android.domain.usecase.sortorder.GetSortOrderByNodeSourceTypeUseCase
import javax.inject.Inject

private val byTitle = compareBy(playlistTitleComparator, UserVideoPlaylist::title)

/**
 * The use case for getting all video playlists.
 */
class GetVideoPlaylistsUseCase @Inject constructor(
    private val getSortOrderByNodeSourceTypeUseCase: GetSortOrderByNodeSourceTypeUseCase,
    private val videoSectionRepository: VideoSectionRepository,
) {

    /**
     * Get all video playlists.
     */
    suspend operator fun invoke(): List<VideoPlaylist> = getVideoPlaylistsByOrder()

    private suspend fun getVideoPlaylistsByOrder(): List<VideoPlaylist> {
        val order = getSortOrderByNodeSourceTypeUseCase(NodeSourceType.VIDEO_PLAYLISTS)
        return videoSectionRepository.getVideoPlaylists(order).let { list ->
            if (list.isNotEmpty()) {
                orderVideoPlaylists(list, order)
            } else {
                list
            }
        }
    }

    private fun orderVideoPlaylists(
        playlists: List<VideoPlaylist>,
        order: SortOrder,
    ): List<VideoPlaylist> {
        val systemVideoPlaylist = playlists.filterIsInstance<SystemVideoPlaylist>()
        val userVideoPlaylist = when (order) {
            SortOrder.ORDER_DEFAULT_DESC -> {
                playlists.filterIsInstance<UserVideoPlaylist>().sortedWith(byTitle.reversed())
            }

            SortOrder.ORDER_CREATION_ASC -> {
                playlists.filterIsInstance<UserVideoPlaylist>()
                    .sortedWith(byTitle)
                    .sortedBy { it.creationTime }
            }

            SortOrder.ORDER_CREATION_DESC -> {
                playlists.filterIsInstance<UserVideoPlaylist>()
                    .sortedWith(byTitle)
                    .sortedByDescending { it.creationTime }
            }

            SortOrder.ORDER_MODIFICATION_ASC -> {
                playlists.filterIsInstance<UserVideoPlaylist>()
                    .sortedWith(byTitle)
                    .sortedBy { it.modificationTime }
            }

            SortOrder.ORDER_MODIFICATION_DESC -> {
                playlists.filterIsInstance<UserVideoPlaylist>()
                    .sortedWith(byTitle)
                    .sortedByDescending { it.modificationTime }
            }

            // The tab shows Name ascending for every order that playlists cannot sort by,
            // so the list must use the same order.
            else -> playlists.filterIsInstance<UserVideoPlaylist>().sortedWith(byTitle)
        }
        return systemVideoPlaylist + userVideoPlaylist
    }
}