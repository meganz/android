package mega.privacy.android.shared.nodes.model

import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry

/**
 * A file inside an archive, presented as a node so the Cloud Drive list components can render and
 * select it without knowing anything about archives.
 *
 * The node id is the entry's [ZipArchiveEntry.index], which is unique in one archive. A hash of
 * the entry path can collide ("Aa" and "BB" have the same hash code), and a collision makes the
 * list open the wrong file.
 *
 * @property entryPath the path of the entry inside the archive
 * @property archivePath absolute path of the archive holding this entry
 * @property isNestedArchive whether this entry is itself an archive, which opens as another level
 * of the browser rather than in a viewer
 */
data class ZipEntryTypedFileNode(
    val entryPath: String,
    val archivePath: String,
    val isNestedArchive: Boolean,
    override val id: NodeId,
    override val name: String,
    override val size: Long,
    override val modificationTime: Long,
    override val type: FileTypeInfo,
) : LocalTypedFileNode {
    override val creationTime: Long get() = modificationTime
}
