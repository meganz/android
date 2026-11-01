package mega.privacy.android.domain.entity.node.namecollision

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollision

/**
 * Plan to merge a source folder into a destination folder with the same name. The source folder
 * itself is not copied or moved. Only the nodes in [transfers] and the resolved [collisions] are
 * copied or moved.
 *
 * @property transfers Nodes in the source tree that have no node with the same name in the
 * destination tree, so they can be copied or moved without a prompt.
 * @property collisions Name collisions in the source tree that the user must resolve, because a
 * file matches a file, or a file and a folder have the same name.
 * @property mergedSourceFolders The source folder and every nested source folder that is merged
 * into a destination folder with the same name. After a move, these folders can stay empty.
 */
data class FolderMergePlan(
    val transfers: List<FolderMergeTransfer>,
    val collisions: List<NodeNameCollision.Default>,
    val mergedSourceFolders: List<NodeId>,
)

/**
 * Node to copy or move as part of a [FolderMergePlan].
 *
 * @property nodeId The node to copy or move.
 * @property destinationParentId The destination folder to copy or move the node into.
 */
data class FolderMergeTransfer(
    val nodeId: NodeId,
    val destinationParentId: NodeId,
)
