package mega.privacy.mobile.home.presentation.home.widget.pinned

import androidx.annotation.DrawableRes
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.mobile.home.presentation.pinned.UnpinnedItem

/**
 * @property items The pinned items the widget shows, at most [PinnedItemsViewModel.MAX_VISIBLE_ITEMS]
 * @property pinnedNodeIds Every pinned node, passed to the picker so it shows them disabled
 * @property itemsPinnedEvent Fires with the number of items the user just pinned
 * @property itemUnpinnedEvent Fires with what the user just unpinned, so the snackbar can offer
 * to undo it
 */
internal data class PinnedItemsUiState(
    val items: List<PinnedItemUiItem> = emptyList(),
    val pinnedNodeIds: List<NodeId> = emptyList(),
    val isLoading: Boolean = true,
    val itemsPinnedEvent: StateEventWithContent<Int> = consumed(),
    val itemUnpinnedEvent: StateEventWithContent<UnpinnedItem> = consumed(),
)

/**
 * A row of the widget.
 *
 * @property node The pinned node, or null when the account can no longer reach it because it was
 * deleted, moved to the Rubbish bin or is no longer shared; the row then reads "Unavailable item"
 */
internal data class PinnedItemUiItem(
    val nodeId: NodeId,
    val node: TypedNode?,
    @DrawableRes val iconRes: Int,
) {
    /**
     * False when the row cannot be opened; it is dimmed and a tap on it offers to unpin it.
     */
    val isAccessible: Boolean
        get() = node != null
}
