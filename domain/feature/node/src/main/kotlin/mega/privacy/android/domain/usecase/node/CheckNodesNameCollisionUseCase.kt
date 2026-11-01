package mega.privacy.android.domain.usecase.node

import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.NodeNameCollisionsResult
import mega.privacy.android.domain.exception.node.NodeDoesNotExistsException
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import javax.inject.Inject

/**
 * Check general nodes name collision use case (Cloud driver node)
 */
class CheckNodesNameCollisionUseCase @Inject constructor(
    private val isNodeInRubbishBinUseCase: IsNodeInRubbishBinUseCase,
    private val getChildNodeUseCase: GetChildNodeUseCase,
    private val getNodeByHandleUseCase: GetNodeByHandleUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val nodeRepository: NodeRepository,
) {
    /**
     * Invoke
     *
     * @param nodes
     * @param type
     */
    suspend operator fun invoke(
        nodes: Map<Long, Long>,
        type: NodeNameCollisionType,
    ): NodeNameCollisionsResult {
        val noConflictNodes = hashMapOf<Long, Long>()
        val conflictNodes = hashMapOf<Long, NodeNameCollision>()
        nodes.forEach { entry ->
            val (nodeHandle, parentNodeHandle) = entry
            val parent = getParentOrRootNode(parentNodeHandle)
            if (parent == null || parent is FileNode) {
                noConflictNodes[nodeHandle] = parentNodeHandle
            } else {
                val currentNode = getNodeByHandleUseCase(
                    handle = nodeHandle,
                    attemptFromFolderApi = true
                ) ?: throw NodeDoesNotExistsException()
                getChildNodeUseCase(
                    parentNodeId = NodeId(parentNodeHandle),
                    name = currentNode.name
                )?.takeUnless { conflictNode ->
                    // A MOVE of a node to the folder it already lives in is a no-op,
                    // not a real collision (AND-23958); resolving it would delete the
                    // user's file. A COPY to the same folder, by contrast, is a real
                    // collision that must auto-rename into a duplicate (T21388935), so
                    // only skip the collision for MOVE.
                    type == NodeNameCollisionType.MOVE
                            && currentNode.parentId.longValue == parentNodeHandle
                }?.let { conflictNode ->
                    conflictNodes[nodeHandle] = createDefaultNodeNameCollision(
                        currentNode = currentNode,
                        parent = parent,
                        conflictNode = conflictNode,
                        type = type
                    )
                } ?: run {
                    noConflictNodes[nodeHandle] = parentNodeHandle
                }
            }
        }

        return NodeNameCollisionsResult(noConflictNodes, conflictNodes, type)
    }

    private suspend fun getParentOrRootNode(parentHandle: Long) =
        if (parentHandle == nodeRepository.getInvalidHandle()) {
            getRootNodeUseCase()
        } else {
            getNodeByHandleUseCase(handle = parentHandle)
        }?.takeUnless { isNodeInRubbishBinUseCase(NodeId(parentHandle)) }
}
