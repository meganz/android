package mega.privacy.android.domain.usecase.node

import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import javax.inject.Inject

/**
 * Use case to get the id of the folder that contains a node.
 *
 * An old version of a file has the newer version as its parent, so the parent of a node is not
 * always a folder. A public link can stay on an old version, so nodes from the links list can be
 * old versions.
 */
class GetParentFolderIdUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
) {
    /**
     * Invoke
     *
     * @param node the node
     * @return the id of the first ancestor that is not a file, or the parent id of [node] as it is
     * when that parent is not a file
     */
    suspend operator fun invoke(node: Node): NodeId? {
        var parentId: NodeId? = node.parentId
        while (parentId != null && parentId.longValue != -1L &&
            nodeRepository.getNodeById(parentId) is FileNode
        ) {
            parentId = nodeRepository.getParentNodeId(parentId)
        }
        return parentId
    }
}
