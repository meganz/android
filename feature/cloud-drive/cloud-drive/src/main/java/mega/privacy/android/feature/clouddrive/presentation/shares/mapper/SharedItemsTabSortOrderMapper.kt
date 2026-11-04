package mega.privacy.android.feature.clouddrive.presentation.shares.mapper

import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.model.NodeSortOption
import javax.inject.Inject

/**
 * Maps the saved Shared Items sort order to the sort order that a Shared Items tab shows.
 *
 * The Incoming shares, Outgoing shares and Links tabs share one saved sort order, but each tab
 * offers different sort options. A tab that does not offer the saved sort order shows the nodes
 * by name, ascending. The saved sort order does not change, so that the other tabs keep it.
 */
class SharedItemsTabSortOrderMapper @Inject constructor(
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper,
) {

    /**
     * @param savedSortOrder the saved Shared Items sort order
     * @param sortOptions the sort options that the tab offers
     * @return [savedSortOrder] when the tab offers it, otherwise [SortOrder.ORDER_DEFAULT_ASC]
     */
    operator fun invoke(savedSortOrder: SortOrder, sortOptions: List<NodeSortOption>): SortOrder =
        if (nodeSortConfigurationUiMapper(savedSortOrder).sortOption in sortOptions) {
            savedSortOrder
        } else {
            SortOrder.ORDER_DEFAULT_ASC
        }
}
