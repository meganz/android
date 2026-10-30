package mega.privacy.android.domain.entity.home

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * A folder or file pinned to the Home screen. Pins are account data, shared by every session.
 *
 * @property nodeId Handle the item was pinned with
 * @property position Position in the order the user chose, starting at 0
 * @property pinnedAt When the item was pinned, in seconds since the epoch
 * @property isAccessible False when the pinned node can no longer be reached, for example after
 * it was deleted or its share was removed
 * @property node Snapshot of the pinned node, null when the SDK has none to report
 */
data class PinnedHomeItem(
    val nodeId: NodeId,
    val position: Int,
    val pinnedAt: Long,
    val isAccessible: Boolean,
    val node: TypedNode?,
) {
    companion object {
        /**
         * The most items an account can pin. The SDK rejects a pin beyond this count with
         * API_ETOOMANY, so the app stops the user before the request.
         */
        const val MAX_ITEMS = 10
    }
}
