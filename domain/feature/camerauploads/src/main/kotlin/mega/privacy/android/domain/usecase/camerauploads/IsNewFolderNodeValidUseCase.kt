package mega.privacy.android.domain.usecase.camerauploads

import mega.privacy.android.domain.repository.CameraUploadsRepository
import mega.privacy.android.domain.repository.NodeRepository
import javax.inject.Inject

/**
 * Use Case that checks whether the new Cloud Drive Folder Node selected by Camera Uploads is valid
 * or not
 *
 * @property cameraUploadsRepository Repository containing all Camera Uploads related operations
 * @property nodeRepository Repository containing all Node related operations
 */
class IsNewFolderNodeValidUseCase @Inject constructor(
    private val cameraUploadsRepository: CameraUploadsRepository,
    private val nodeRepository: NodeRepository,
) {

    /**
     * Invocation function
     *
     * The Cloud Drive root is not valid because Camera Uploads compares file names with every
     * node in the target folder. The root also contains the Sync folders and other user files,
     * so more uploads get a new name and are stored as duplicates.
     *
     * @param nodeHandle The Node Handle of newly selected Cloud Drive Folder Node, which can be null
     * @return true if the Node Handle is valid
     */
    suspend operator fun invoke(nodeHandle: Long?) =
        nodeHandle != null
                && nodeHandle != cameraUploadsRepository.getInvalidHandle()
                && nodeHandle != nodeRepository.getRootNodeId()?.longValue
}
