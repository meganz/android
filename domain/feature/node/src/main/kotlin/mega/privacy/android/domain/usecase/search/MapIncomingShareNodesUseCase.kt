package mega.privacy.android.domain.usecase.search

import mega.privacy.android.domain.entity.ShareData
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.shares.MapNodeToShareUseCase
import javax.inject.Inject

/**
 * Re-wraps the root incoming shares of a result list as share nodes carrying the sharer and the
 * access level, so that they read like the browse list. Inner results stay plain, because they
 * keep their folder content subtitle.
 *
 * @property nodeRepository
 * @property mapNodeToShareUseCase
 */
class MapIncomingShareNodesUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
    private val mapNodeToShareUseCase: MapNodeToShareUseCase,
) {
    /**
     * Invoke
     *
     * @param nodes the results to re-wrap
     * @param invalidNodeHandle the handle a node has when it has no parent in the account
     */
    suspend operator fun invoke(
        nodes: List<TypedNode>,
        invalidNodeHandle: NodeId,
    ): List<TypedNode> = nodes.map { node ->
        if (node.parentId != invalidNodeHandle) return@map node

        val access = nodeRepository.getNodeAccessPermission(node.id) ?: return@map node
        val shareData = ShareData(
            user = nodeRepository.getIncomingShareParentUserEmail(node.id),
            nodeHandle = node.id.longValue,
            access = access,
            timeStamp = 0L,
            isPending = false,
            isVerified = false,
            count = 0,
        )

        runCatching { mapNodeToShareUseCase(node, shareData) }.getOrDefault(node)
    }
}
