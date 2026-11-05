package mega.privacy.android.domain.entity.folderlink

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * Class representing result of fetch node use case
 *
 * @property rootNode
 * @property parentNode
 * @property childrenNodes
 * @property subHandleFileNode the file that the link's sub-handle points to, or null when the
 * link has no sub-handle or the sub-handle points to a folder. [parentNode] is then its parent.
 */
data class FetchFolderNodesResult(
    var currentNodeId: NodeId? = null,
    var rootNode: TypedFolderNode? = null,
    var parentNode: TypedFolderNode? = null,
    var childrenNodes: List<TypedNode> = listOf(),
    var subHandleFileNode: TypedFileNode? = null,
)