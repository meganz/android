package mega.privacy.android.feature.clouddrive.presentation.favourites.model

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeViewItem

/**
 * UI state for Favourites
 * @property isLoading True if nodes are currently loading
 * @property items List of favourite nodes
 * @property currentViewType The current view type
 * @property sortOptions Sort options to show in the sort bottom sheet
 * @property selectedSortOrder The sort order applied to [items]
 * @property selectedSortConfiguration The sort order as shown in the nodes header
 * @property isOfflineMode True while the device has no connection and Offline Mode is on
 */
data class FavouritesUiState(
    val sortOptions: List<NodeSortOption>,
    val isLoading: Boolean = true,
    val items: List<NodeViewItem<TypedNode>> = emptyList(),
    val currentViewType: ViewType = ViewType.LIST,
    val selectedSortOrder: SortOrder = SortOrder.ORDER_DEFAULT_ASC,
    val selectedSortConfiguration: NodeSortConfiguration = NodeSortConfiguration.default,
    val isOfflineMode: Boolean = false,
) {

    /**
     * True if there are no visible items and not loading
     */
    val isEmpty = items.isEmpty() && !isLoading
}
