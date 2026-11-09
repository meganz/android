package mega.privacy.android.domain.usecase.media

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.SvgFileTypeInfo
import mega.privacy.android.domain.entity.media.SystemAlbum
import mega.privacy.android.domain.entity.photos.PhotosPage
import mega.privacy.android.domain.repository.PhotosRepository
import javax.inject.Inject

/**
 * Use case for getting one page of the photos of a system album, such as GIFs, RAW or Favourites.
 *
 * The SDK selects the album's nodes with [SystemAlbum.mediaTimelineFilter], so the app does not
 * read every media node of the account. SVG files are not album photos, so the page does not
 * contain them, but [PhotosPage.nodeCount] still counts them for the offset of the next page.
 */
class GetSystemAlbumPhotosPageUseCase @Inject constructor(
    private val photosRepository: PhotosRepository,
) {
    /**
     * Invoke
     *
     * @param systemAlbum the [SystemAlbum] whose photos to get
     * @param order the [SortOrder] of the photos
     * @param offset the zero-based index of the first node of the page
     * @param pageSize the maximum number of nodes of the page
     * @return the [PhotosPage] that starts at [offset]
     */
    suspend operator fun invoke(
        systemAlbum: SystemAlbum,
        order: SortOrder,
        offset: Long,
        pageSize: Int,
    ): PhotosPage {
        val page = photosRepository.listPhotosByPage(
            filter = systemAlbum.mediaTimelineFilter,
            order = order,
            maxElements = pageSize,
            offset = offset,
        )
        return page.copy(photos = page.photos.filterNot { it.fileTypeInfo is SvgFileTypeInfo })
    }
}
