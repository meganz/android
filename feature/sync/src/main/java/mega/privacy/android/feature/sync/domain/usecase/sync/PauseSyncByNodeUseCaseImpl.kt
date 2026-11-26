package mega.privacy.android.feature.sync.domain.usecase.sync

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.sync.PauseSyncByNodeUseCase
import javax.inject.Inject

/**
 * Implementation of [PauseSyncByNodeUseCase] that delegates to [PauseSyncByUserUseCase].
 */
internal class PauseSyncByNodeUseCaseImpl @Inject constructor(
    private val getFolderPairsUseCase: GetFolderPairsUseCase,
    private val pauseSyncByUserUseCase: PauseSyncByUserUseCase,
) : PauseSyncByNodeUseCase {

    override suspend fun invoke(nodeId: NodeId): Boolean {
        val syncId = getFolderPairsUseCase().firstOrNull { it.remoteFolder.id == nodeId }?.id
            ?: return false
        return pauseSyncByUserUseCase(syncId)
    }
}
