package mega.privacy.mobile.home.presentation.home.widget.pinned

import androidx.annotation.DrawableRes
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * @property items The pins the account can open, at most [PinnedItemsViewModel.MAX_VISIBLE_ITEMS];
 * a pin the account can no longer reach shows only on the Pinned items page, where it can be
 * unpinned
 * @property pinnedNodeIds Every pinned node, including the ones the widget does not show; passed
 * to the picker so it shows them disabled, and it keeps the page reachable to unpin them
 * @property itemsPinnedEvent Fires with the number of items the user just pinned
 */
internal data class PinnedItemsUiState(
    val items: List<PinnedItemUiItem> = emptyList(),
    val pinnedNodeIds: List<NodeId> = emptyList(),
    val isLoading: Boolean = true,
    val itemsPinnedEvent: StateEventWithContent<Int> = consumed(),
)

/**
 * A row of the widget.
 */
internal data class PinnedItemUiItem(
    val nodeId: NodeId,
    val node: TypedNode,
    @DrawableRes val iconRes: Int,
)
