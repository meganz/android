package mega.privacy.android.domain.repository

import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId

/**
 * Repository for the items pinned to the Home screen, stored by the SDK as an account attribute.
 */
interface PinnedItemsRepository {

    /**
     * Get the pinned items, in the order the user chose.
     */
    suspend fun getPinnedItems(): List<PinnedHomeItem>

    /**
     * Pin a node. Pinning a node that is already pinned does nothing.
     */
    suspend fun pinNode(nodeId: NodeId)

    /**
     * Unpin a node. Unpinning a node that is not pinned does nothing.
     */
    suspend fun unpinNode(nodeId: NodeId)

    /**
     * Replace the whole set of pinned items with [nodeIds], in that order. Nodes left out are
     * unpinned.
     */
    suspend fun setPinnedItems(nodeIds: List<NodeId>)
}
