package mega.privacy.android.feature.sync.domain.usecase.sync

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.sync.ResumeSyncByNodeUseCase
import javax.inject.Inject

/**
 * Implementation of [ResumeSyncByNodeUseCase] that delegates to [ResumeSyncByUserUseCase].
 */
internal class ResumeSyncByNodeUseCaseImpl @Inject constructor(
    private val getFolderPairsUseCase: GetFolderPairsUseCase,
    private val resumeSyncByUserUseCase: ResumeSyncByUserUseCase,
) : ResumeSyncByNodeUseCase {

    override suspend fun invoke(nodeId: NodeId): Boolean {
        val syncId = getFolderPairsUseCase().firstOrNull { it.remoteFolder.id == nodeId }?.id
            ?: return false
        return resumeSyncByUserUseCase(syncId)
    }
}
