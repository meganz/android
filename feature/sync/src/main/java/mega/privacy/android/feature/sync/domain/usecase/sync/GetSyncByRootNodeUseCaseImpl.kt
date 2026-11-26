package mega.privacy.android.feature.sync.domain.usecase.sync

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.NodeSync
import mega.privacy.android.domain.usecase.sync.GetSyncByRootNodeUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.IsSyncPausedByTheUserUseCase
import javax.inject.Inject

/**
 * Implementation of [GetSyncByRootNodeUseCase] that reads the folder pairs of this device.
 */
internal class GetSyncByRootNodeUseCaseImpl @Inject constructor(
    private val getFolderPairsUseCase: GetFolderPairsUseCase,
    private val isSyncPausedByTheUserUseCase: IsSyncPausedByTheUserUseCase,
) : GetSyncByRootNodeUseCase {

    override suspend fun invoke(nodeId: NodeId): NodeSync? =
        getFolderPairsUseCase().firstOrNull { it.remoteFolder.id == nodeId }?.let { pair ->
            NodeSync(
                syncId = pair.id,
                type = pair.syncType,
                isPausedByUser = isSyncPausedByTheUserUseCase(pair.id),
                canPause = !pair.hasError,
            )
        }
}
