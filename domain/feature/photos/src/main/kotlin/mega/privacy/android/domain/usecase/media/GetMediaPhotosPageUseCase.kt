package mega.privacy.android.domain.usecase.media

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.media.MediaTimelineFilter
import mega.privacy.android.domain.entity.photos.PhotosPage
import mega.privacy.android.domain.repository.PhotosRepository
import javax.inject.Inject

/**
 * Use case for getting one page of the photos and videos that match a [MediaTimelineFilter].
 *
 * The SDK selects and sorts the nodes, so the app reads only one page and not every media node of
 * the account.
 */
class GetMediaPhotosPageUseCase @Inject constructor(
    private val photosRepository: PhotosRepository,
) {
    /**
     * Invoke
     *
     * @param filter the [MediaTimelineFilter] that selects the media
     * @param order the [SortOrder] of the photos
     * @param offset the zero-based index of the first node of the page
     * @param pageSize the maximum number of nodes of the page
     * @return the [PhotosPage] that starts at [offset]
     */
    suspend operator fun invoke(
        filter: MediaTimelineFilter,
        order: SortOrder,
        offset: Long,
        pageSize: Int,
    ): PhotosPage = photosRepository.listPhotosByPage(
        filter = filter,
        order = order,
        maxElements = pageSize,
        offset = offset,
    )
}
