package mega.privacy.android.domain.usecase.backup

import mega.privacy.android.domain.entity.backup.BackupInfoType
import mega.privacy.android.domain.entity.node.FolderUsageResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeRelationship
import mega.privacy.android.domain.usecase.node.DetermineNodeRelationshipUseCase
import javax.inject.Inject

/**
 * Checks if a cloud folder is the root of, inside, or a parent of a Sync or Backup folder of
 * this device. Syncs and backups of other devices are not checked.
 */
class GetSyncOrBackupFolderUsageUseCase @Inject constructor(
    private val getBackupInfoUseCase: GetBackupInfoUseCase,
    private val getDeviceIdUseCase: GetDeviceIdUseCase,
    private val determineNodeRelationshipUseCase: DetermineNodeRelationshipUseCase,
) {

    /**
     * @param nodeId The cloud folder to check
     * @return The first [FolderUsageResult] found, or [FolderUsageResult.NotUsed]
     */
    suspend operator fun invoke(nodeId: NodeId): FolderUsageResult {
        val currentDeviceId = getDeviceIdUseCase() ?: return FolderUsageResult.NotUsed
        val backups = getBackupInfoUseCase().filter {
            it.deviceId == currentDeviceId && it.type in syncOrBackupTypes
        }
        for (backup in backups) {
            when (determineNodeRelationshipUseCase(nodeId, backup.rootHandle)) {
                NodeRelationship.ExactMatch ->
                    return FolderUsageResult.UsedBySyncOrBackup(backup.name)

                NodeRelationship.TargetIsAncestor ->
                    return FolderUsageResult.UsedBySyncOrBackupChild(backup.name)

                NodeRelationship.TargetIsDescendant ->
                    return FolderUsageResult.UsedBySyncOrBackupParent(backup.name)

                else -> Unit
            }
        }
        return FolderUsageResult.NotUsed
    }
}

private val syncOrBackupTypes = setOf(
    BackupInfoType.TWO_WAY_SYNC,
    BackupInfoType.BACKUP_UPLOAD,
    BackupInfoType.UP_SYNC,
    BackupInfoType.DOWN_SYNC,
)
