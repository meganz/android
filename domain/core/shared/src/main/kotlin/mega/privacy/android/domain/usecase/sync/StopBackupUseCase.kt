package mega.privacy.android.domain.usecase.sync

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.StopBackupFolderAction
import mega.privacy.android.domain.entity.sync.StopBackupResult

/**
 * Moves or permanently deletes the remote folder of a backup, then stops the backup.
 */
interface StopBackupUseCase {

    /**
     * @param syncId The id of the backup, or null for a backup folder that no sync uses any more.
     * @param rootNodeId The remote root folder of the backup.
     * @param folderAction What to do with [rootNodeId].
     * @throws Throwable when [syncId] is null and the move or the delete fails, because nothing was stopped.
     */
    suspend operator fun invoke(
        syncId: Long?,
        rootNodeId: NodeId,
        folderAction: StopBackupFolderAction,
    ): StopBackupResult
}
