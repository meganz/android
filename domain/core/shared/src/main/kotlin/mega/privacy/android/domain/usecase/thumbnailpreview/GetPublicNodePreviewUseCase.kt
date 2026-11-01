package mega.privacy.android.domain.usecase.thumbnailpreview

import kotlinx.coroutines.CancellationException
import mega.privacy.android.domain.repository.thumbnailpreview.ThumbnailPreviewRepository
import java.io.File
import javax.inject.Inject

/**
 * The use case implementation class to get public node preview
 * @param thumbnailPreviewRepository [ThumbnailPreviewRepository]
 */
class GetPublicNodePreviewUseCase @Inject constructor(
    private val thumbnailPreviewRepository: ThumbnailPreviewRepository,
) {
    /**
     * get preview from local if exist, from server otherwise
     * @return File
     */
    suspend operator fun invoke(nodeId: Long, allowThrow: Boolean = false): File? {
        runCatching {
            thumbnailPreviewRepository.getPublicNodePreviewFromLocal(nodeId)
                ?: run {
                    // The download reports success rather than the file, which is read back after it.
                    if (thumbnailPreviewRepository.downloadPublicNodePreview(nodeId)) {
                        thumbnailPreviewRepository.getPublicNodePreviewFromLocal(nodeId)
                    } else {
                        null
                    }
                }
        }.fold(
            onSuccess = { return it },
            onFailure = {
                // runCatching also catches cancellation, which the Coil fetcher relies on when
                // an image leaves the screen.
                if (it is CancellationException || allowThrow) throw it
                return null
            }
        )
    }
}
