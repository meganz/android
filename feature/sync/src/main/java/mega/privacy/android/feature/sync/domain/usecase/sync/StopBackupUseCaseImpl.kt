package mega.privacy.android.feature.sync.domain.usecase.sync

import kotlinx.coroutines.CancellationException
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.StopBackupFolderAction
import mega.privacy.android.domain.entity.sync.StopBackupResult
import mega.privacy.android.domain.exception.ResourceAlreadyExistsMegaException
import mega.privacy.android.domain.usecase.node.MoveDeconfiguredBackupNodesUseCase
import mega.privacy.android.domain.usecase.node.RemoveDeconfiguredBackupNodesUseCase
import mega.privacy.android.domain.usecase.sync.StopBackupUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * Implementation of [StopBackupUseCase]. If the move or the delete fails, the backup is still stopped,
 * because the user asked to stop it. There are two exceptions: if the destination has a folder with
 * the same name, nothing changes; if `syncId` is null, the error is thrown.
 */
internal class StopBackupUseCaseImpl @Inject constructor(
    private val moveDeconfiguredBackupNodesUseCase: MoveDeconfiguredBackupNodesUseCase,
    private val removeDeconfiguredBackupNodesUseCase: RemoveDeconfiguredBackupNodesUseCase,
    private val removeFolderPairUseCase: RemoveFolderPairUseCase,
) : StopBackupUseCase {

    override suspend fun invoke(
        syncId: Long?,
        rootNodeId: NodeId,
        folderAction: StopBackupFolderAction,
    ): StopBackupResult = runCatching {
        when (folderAction) {
            is StopBackupFolderAction.MoveTo -> moveDeconfiguredBackupNodesUseCase(
                deconfiguredBackupRoot = rootNodeId,
                backupDestination = folderAction.destination,
            )

            StopBackupFolderAction.Delete ->
                removeDeconfiguredBackupNodesUseCase(deconfiguredBackupRoot = rootNodeId)
        }
        syncId?.let { removeFolderPairUseCase(it) }
        when (folderAction) {
            is StopBackupFolderAction.MoveTo -> StopBackupResult.Moved
            StopBackupFolderAction.Delete -> StopBackupResult.Deleted
        }
    }.getOrElse { error ->
        when {
            error is CancellationException -> throw error
            error is ResourceAlreadyExistsMegaException -> StopBackupResult.DestinationHasSameName
            syncId == null -> throw error
            else -> {
                Timber.e(error)
                removeFolderPairUseCase(syncId)
                StopBackupResult.Stopped
            }
        }
    }
}
