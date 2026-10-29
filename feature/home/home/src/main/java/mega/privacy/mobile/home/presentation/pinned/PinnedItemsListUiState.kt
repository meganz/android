package mega.privacy.mobile.home.presentation.pinned

import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.mobile.home.presentation.home.widget.pinned.PinnedItemUiItem

/**
 * UI state of the screen that lists every pinned Home item.
 *
 * @property items The pinned items in the order of [sortConfiguration]
 * @property sortConfiguration The active sort option and direction
 * @property sortOptions The sort options the sort sheet offers
 * @property currentViewType Whether the items are shown as a list or a grid
 * @property isLoading True until the first read of the pinned items completes
 */
internal data class PinnedItemsListUiState(
    val items: List<PinnedItemUiItem> = emptyList(),
    val sortConfiguration: NodeSortConfiguration = NodeSortConfiguration(
        sortOption = NodeSortOption.Custom,
        sortDirection = SortDirection.Ascending,
    ),
    val sortOptions: List<NodeSortOption> = listOf(
        NodeSortOption.Custom,
        NodeSortOption.Name,
        NodeSortOption.Created,
    ),
    val currentViewType: ViewType = ViewType.LIST,
    val isLoading: Boolean = true,
)
