package mega.privacy.android.domain.usecase.media

import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeUpdate

/**
 * Returns the changes in this [NodeUpdate] that can change a media query result.
 *
 * Folder changes are narrowed to those that take a whole media subtree in or out of scope,
 * because the descendants are not necessarily reported individually. A non-media file only
 * matters when renamed, since changing the extension can move it across the media boundary.
 */
internal fun NodeUpdate.mediaScopeChanges(): Set<NodeChanges> =
    changes.flatMap { (node, nodeChanges) ->
        when {
            node !is FileNode -> nodeChanges.filter { it in SUBTREE_SCOPE_CHANGES }
            node.isMediaNode() -> nodeChanges
            else -> nodeChanges.filter { it == NodeChanges.Name }
        }
    }.toSet()

private fun FileNode.isMediaNode(): Boolean =
    type is ImageFileTypeInfo || type is VideoFileTypeInfo

// Only these folder changes move the whole subtree in or out of a media query result. A `Name` or
// `Timestamp` change on a folder does not change which media the query returns.
private val SUBTREE_SCOPE_CHANGES = setOf(
    NodeChanges.New,
    NodeChanges.Remove,
    NodeChanges.Parent,
    NodeChanges.Sensitive,
)
