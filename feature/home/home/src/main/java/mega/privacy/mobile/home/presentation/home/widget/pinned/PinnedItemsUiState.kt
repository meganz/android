package mega.privacy.mobile.home.presentation.home.widget.pinned

import androidx.annotation.DrawableRes
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * @property items The pinned items the widget shows, at most [PinnedItemsViewModel.MAX_VISIBLE_ITEMS]
 * @property pinnedNodeIds Every pinned node, passed to the picker so it shows them disabled
 * @property itemsPinnedEvent Fires with the number of items the user just pinned
 */
internal data class PinnedItemsUiState(
    val items: List<PinnedItemUiItem> = emptyList(),
    val pinnedNodeIds: List<NodeId> = emptyList(),
    val isLoading: Boolean = true,
    val itemsPinnedEvent: StateEventWithContent<Int> = consumed(),
)

/**
 * A pinned item that can be shown, i.e. one the SDK still has a node for.
 */
internal data class PinnedItemUiItem(
    val nodeId: NodeId,
    val node: TypedNode,
    @DrawableRes val iconRes: Int,
    val isAccessible: Boolean,
)
