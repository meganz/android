package mega.privacy.mobile.home.presentation.pinned

import androidx.annotation.DrawableRes
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * UI state of the screen that lists every pinned Home item.
 *
 * @property items The pinned items in the order the user arranged them
 * @property pinnedNodeIds Every pinned node, including the ones without a node to show; they
 * count towards the pin limit and the picker shows them disabled
 * @property isLoading True until the first read of the pinned items completes
 * @property isEditMode True while the user reorders and unpins items
 * @property itemsPinnedEvent Fires with the number of items the user just pinned
 * @property itemUnpinnedEvent Fires with what the user just unpinned, so the snackbar can offer
 * to undo it
 * @property reorderFailedEvent Fires when the new order could not be stored; the list falls back
 * to the stored order
 */
internal data class PinnedItemsListUiState(
    val items: List<PinnedItemsListItem> = emptyList(),
    val pinnedNodeIds: List<NodeId> = emptyList(),
    val isLoading: Boolean = true,
    val isEditMode: Boolean = false,
    val itemsPinnedEvent: StateEventWithContent<Int> = consumed(),
    val itemUnpinnedEvent: StateEventWithContent<UnpinnedItem> = consumed(),
    val reorderFailedEvent: StateEvent = consumed,
) {
    /**
     * True when the account cannot pin more items, so "Add pin" must say so instead of opening
     * the picker.
     */
    val isPinLimitReached: Boolean
        get() = pinnedNodeIds.size >= PinnedHomeItem.MAX_ITEMS
}

/**
 * A row of the pinned items list.
 *
 * @property location Where the item is: its parent folder, or the section root it sits in
 * @property isAccessible False when the account can no longer reach the node; the row is dimmed
 * and cannot be opened, but it stays listed so the user can unpin it
 */
internal data class PinnedItemsListItem(
    val nodeId: NodeId,
    val node: TypedNode,
    @DrawableRes val iconRes: Int,
    val location: LocalizedText,
    val isAccessible: Boolean,
)

/**
 * An item the user unpinned, with everything an undo needs to put it back where it was.
 *
 * @property nodeId The unpinned node
 * @property previousOrder Every pinned node id as it was before the unpin
 */
internal data class UnpinnedItem(
    val nodeId: NodeId,
    val previousOrder: List<NodeId>,
)
