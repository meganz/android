package mega.privacy.android.shared.nodes.model

import mega.privacy.android.domain.entity.NodeLabel
import mega.privacy.android.domain.entity.node.ExportedData
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeId

/**
 * A node that has no MEGA cloud node behind it, for example an entry inside a zip archive.
 *
 * The cloud-only properties have fixed values, because no SDK node supplies them. An
 * implementation must still supply its own creation time, because the correct value is
 * different for each kind of local node.
 */
interface LocalNode : Node {
    override val parentId: NodeId get() = NodeId(-1L)
    override val base64Id: String get() = ""
    override val restoreId: NodeId? get() = null
    override val label: Int get() = 0
    override val nodeLabel: NodeLabel? get() = null
    override val isFavourite: Boolean get() = false
    override val isMarkedSensitive: Boolean get() = false
    override val isSensitiveInherited: Boolean get() = false
    override val exportedData: ExportedData? get() = null
    override val isTakenDown: Boolean get() = false
    override val isIncomingShare: Boolean get() = false
    override val isNodeKeyDecrypted: Boolean get() = true
    override val serializedData: String? get() = null
    override val isAvailableOffline: Boolean get() = false
    override val versionCount: Int get() = 0
    override val description: String? get() = null
    override val tags: List<String>? get() = null
}
