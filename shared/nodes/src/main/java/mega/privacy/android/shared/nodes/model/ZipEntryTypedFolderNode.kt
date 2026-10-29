package mega.privacy.android.shared.nodes.model

import mega.privacy.android.domain.entity.node.NodeId

/**
 * A folder inside an archive, presented as a node so the Cloud Drive list components can render and
 * select it. See [ZipEntryTypedFileNode] for why the id is the entry index.
 *
 * Children come from the in-memory archive index, so [fetchChildren] is never called.
 *
 * @property entryPath the path of the folder inside the archive
 * @property archivePath absolute path of the archive holding this folder
 */
data class ZipEntryTypedFolderNode(
    val entryPath: String,
    val archivePath: String,
    override val id: NodeId,
    override val name: String,
    override val childFolderCount: Int,
    override val childFileCount: Int,
) : LocalTypedFolderNode {
    override val creationTime: Long get() = 0L
}
