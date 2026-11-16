package mega.privacy.android.domain.usecase.imagepreview

import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.usecase.favourites.GetOfflineFileUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByNodeIdUseCase
import javax.inject.Inject

/**
 * Get the [ImageResult] of the offline file of a node, so that an image saved for offline can be
 * shown without a connection.
 */
class GetOfflineImageResultUseCase @Inject constructor(
    private val getOfflineNodeInformationByNodeIdUseCase: GetOfflineNodeInformationByNodeIdUseCase,
    private val getOfflineFileUseCase: GetOfflineFileUseCase,
    private val fileSystemRepository: FileSystemRepository,
    private val getImageFromFileUseCase: GetImageFromFileUseCase,
) {
    /**
     * Invoke
     *
     * @param nodeId Id of the node
     * @return the [ImageResult] of the offline file, or null when the node has no offline
     * information or the offline file does not exist on the device
     */
    suspend operator fun invoke(nodeId: NodeId): ImageResult? {
        val offlineInformation = getOfflineNodeInformationByNodeIdUseCase(nodeId) ?: return null
        val file = getOfflineFileUseCase(offlineInformation)
        if (!fileSystemRepository.doesFileExist(file.path)) return null
        return getImageFromFileUseCase(file)
    }
}
