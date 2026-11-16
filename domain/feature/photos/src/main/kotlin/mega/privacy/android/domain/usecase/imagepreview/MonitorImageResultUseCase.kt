package mega.privacy.android.domain.usecase.imagepreview

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.usecase.node.AddImageTypeUseCase
import kotlin.coroutines.cancellation.CancellationException
import javax.inject.Inject

/**
 * Monitor the [ImageResult] of a cloud node. When the node is available offline, the offline file
 * is used, so that the image shows without a connection and is not downloaded again.
 */
class MonitorImageResultUseCase @Inject constructor(
    private val getOfflineImageResultUseCase: GetOfflineImageResultUseCase,
    private val addImageTypeUseCase: AddImageTypeUseCase,
    private val getImageUseCase: GetImageUseCase,
) {
    /**
     * Invoke
     *
     * @param imageNode     The node to show
     * @param skipThumbnail Passed to [GetImageUseCase] when the image is downloaded
     * @return the [ImageResult] of the offline file, or the results of the download when the node
     * has no offline file that can be read
     */
    operator fun invoke(
        imageNode: ImageNode,
        skipThumbnail: Boolean = false,
    ): Flow<ImageResult> = flow {
        val offlineImageResult = if (imageNode.isAvailableOffline) {
            getOfflineImageResultOrNull(imageNode)
        } else {
            null
        }
        if (offlineImageResult != null) {
            emit(offlineImageResult)
        } else {
            emitAll(
                getImageUseCase(
                    node = addImageTypeUseCase(imageNode),
                    fullSize = true,
                    highPriority = true,
                    skipThumbnail = skipThumbnail,
                    resetDownloads = {},
                )
            )
        }
    }

    /**
     * A failure to read the offline file must not stop the image from showing, because the image
     * can still be downloaded.
     */
    private suspend fun getOfflineImageResultOrNull(imageNode: ImageNode): ImageResult? =
        try {
            getOfflineImageResultUseCase(imageNode.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
}
