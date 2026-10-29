package mega.privacy.android.shared.nodes.model

import mega.privacy.android.domain.entity.FolderType
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.UnTypedNode

/**
 * A [LocalNode] folder. It is never shared, synced or in the rubbish bin.
 */
interface LocalTypedFolderNode : TypedFolderNode, LocalNode {
    override val type: FolderType get() = FolderType.Default
    override val isInRubbishBin: Boolean get() = false
    override val isShared: Boolean get() = false
    override val isPendingShare: Boolean get() = false
    override val isSynced: Boolean get() = false
    override val device: String? get() = null
    override val isS4Container: Boolean get() = false

    /**
     * The caller lists the children of a local folder from its own source, so this returns
     * nothing.
     */
    override val fetchChildren: suspend (SortOrder) -> List<UnTypedNode> get() = { emptyList() }
}
