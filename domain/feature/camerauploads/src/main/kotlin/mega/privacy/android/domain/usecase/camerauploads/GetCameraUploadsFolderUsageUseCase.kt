package mega.privacy.android.domain.usecase.camerauploads

import mega.privacy.android.domain.entity.node.FolderUsageResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeRelationship
import mega.privacy.android.domain.usecase.node.DetermineNodeRelationshipUseCase
import javax.inject.Inject

/**
 * Checks if a cloud folder is, is inside, or is a parent of the Camera Uploads or Media Uploads
 * folder of this device. A disabled Camera Uploads or Media Uploads folder is not checked.
 */
class GetCameraUploadsFolderUsageUseCase @Inject constructor(
    private val isCameraUploadsEnabledUseCase: IsCameraUploadsEnabledUseCase,
    private val getPrimarySyncHandleUseCase: GetPrimarySyncHandleUseCase,
    private val isMediaUploadsEnabledUseCase: IsMediaUploadsEnabledUseCase,
    private val getSecondarySyncHandleUseCase: GetSecondarySyncHandleUseCase,
    private val determineNodeRelationshipUseCase: DetermineNodeRelationshipUseCase,
) {

    /**
     * @param nodeId The cloud folder to check
     * @return The [FolderUsageResult] for Camera Uploads first, then for Media Uploads, or
     * [FolderUsageResult.NotUsed]
     */
    suspend operator fun invoke(nodeId: NodeId): FolderUsageResult {
        if (isCameraUploadsEnabledUseCase()) {
            val primaryHandle = getPrimarySyncHandleUseCase()
            if (primaryHandle != INVALID_HANDLE) {
                when (determineNodeRelationshipUseCase(nodeId, NodeId(primaryHandle))) {
                    NodeRelationship.ExactMatch -> return FolderUsageResult.UsedByCameraUpload
                    NodeRelationship.TargetIsAncestor -> return FolderUsageResult.UsedByCameraUploadChild
                    NodeRelationship.TargetIsDescendant -> return FolderUsageResult.UsedByCameraUploadParent
                    else -> Unit
                }
            }
        }
        if (isMediaUploadsEnabledUseCase()) {
            val secondaryHandle = getSecondarySyncHandleUseCase()
            if (secondaryHandle != INVALID_HANDLE) {
                when (determineNodeRelationshipUseCase(nodeId, NodeId(secondaryHandle))) {
                    NodeRelationship.ExactMatch -> return FolderUsageResult.UsedByMediaUpload
                    NodeRelationship.TargetIsAncestor -> return FolderUsageResult.UsedByMediaUploadChild
                    NodeRelationship.TargetIsDescendant -> return FolderUsageResult.UsedByMediaUploadParent
                    else -> Unit
                }
            }
        }
        return FolderUsageResult.NotUsed
    }
}

private const val INVALID_HANDLE = -1L
