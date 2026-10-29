package mega.privacy.mobile.home.presentation.pinned.mapper

import mega.privacy.android.domain.entity.home.PinnedHomeItemsSortField
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import javax.inject.Inject

/**
 * Maps between the UI [NodeSortOption] / [NodeSortConfiguration] and the persisted
 * [PinnedHomeItemsSortField] / [SortDirection] of the pinned items list.
 */
internal class PinnedItemsSortMapper @Inject constructor() {

    operator fun invoke(sortOption: NodeSortOption): PinnedHomeItemsSortField =
        when (sortOption) {
            NodeSortOption.Name -> PinnedHomeItemsSortField.Name
            NodeSortOption.Created -> PinnedHomeItemsSortField.DateAdded
            else -> PinnedHomeItemsSortField.Custom
        }

    operator fun invoke(
        sortField: PinnedHomeItemsSortField,
        sortDirection: SortDirection,
    ): NodeSortConfiguration = NodeSortConfiguration(
        sortOption = when (sortField) {
            PinnedHomeItemsSortField.Custom -> NodeSortOption.Custom
            PinnedHomeItemsSortField.Name -> NodeSortOption.Name
            PinnedHomeItemsSortField.DateAdded -> NodeSortOption.Created
        },
        sortDirection = sortDirection,
    )
}
