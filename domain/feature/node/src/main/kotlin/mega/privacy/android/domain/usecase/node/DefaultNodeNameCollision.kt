package mega.privacy.android.domain.usecase.node

import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.UnTypedNode

/**
 * Creates the [NodeNameCollision.Default] for [currentNode] when [conflictNode] in [parent] has
 * the same name.
 */
internal fun createDefaultNodeNameCollision(
    currentNode: UnTypedNode,
    parent: Node,
    conflictNode: UnTypedNode,
    type: NodeNameCollisionType,
) = NodeNameCollision.Default(
    collisionHandle = conflictNode.id.longValue,
    nodeHandle = currentNode.id.longValue,
    parentHandle = parent.id.longValue,
    name = currentNode.name,
    size = (currentNode as? FileNode)?.size ?: 0,
    childFolderCount = (parent as? FolderNode)?.childFolderCount ?: 0,
    childFileCount = (parent as? FolderNode)?.childFileCount ?: 0,
    lastModified = if (currentNode is FileNode) currentNode.modificationTime else currentNode.creationTime,
    isFile = currentNode is FileNode,
    type = type,
)
