package mega.privacy.android.domain.usecase.media

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.photos.PhotosPage
import mega.privacy.android.domain.repository.PhotosRepository
import javax.inject.Inject

/**
 * Use case for searching one page of the photos and videos whose name, description or tags
 * contain a query.
 *
 * The SDK matches the query, so the app does not read every media node of the account.
 */
class SearchMediaPhotosPageUseCase @Inject constructor(
    private val photosRepository: PhotosRepository,
) {
    /**
     * Invoke
     *
     * @param query the text to search for
     * @param excludeSensitive true to exclude sensitive nodes and nodes in sensitive folders
     * @param order the [SortOrder] of the photos
     * @param offset the zero-based index of the first node of the page
     * @param pageSize the maximum number of nodes of the page
     * @return the [PhotosPage] that starts at [offset]
     */
    suspend operator fun invoke(
        query: String,
        excludeSensitive: Boolean,
        order: SortOrder,
        offset: Long,
        pageSize: Int,
    ): PhotosPage = photosRepository.searchPhotosByPage(
        query = query,
        excludeSensitive = excludeSensitive,
        order = order,
        maxElements = pageSize,
        offset = offset,
    )
}
