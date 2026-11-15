package mega.privacy.android.domain.usecase.filenode

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import javax.inject.Inject

/**
 * Deletes one previous version of a file
 */
class DeleteNodeVersionUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
) {
    /**
     * @param nodeVersionToDelete [NodeId] of the version to delete
     */
    suspend operator fun invoke(nodeVersionToDelete: NodeId) =
        nodeRepository.deleteNodeVersionByHandle(nodeVersionToDelete)
}
