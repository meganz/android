package mega.privacy.android.domain.usecase.filenode

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import javax.inject.Inject

/**
 * Restores a previous version of a file as its current version
 */
class RestoreNodeVersionUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
) {
    /**
     * @param nodeVersionToRestore [NodeId] of the version to restore
     */
    suspend operator fun invoke(nodeVersionToRestore: NodeId) =
        nodeRepository.restoreNodeVersion(nodeVersionToRestore)
}
