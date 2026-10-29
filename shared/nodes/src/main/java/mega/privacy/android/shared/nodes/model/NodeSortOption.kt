package mega.privacy.android.shared.nodes.model

import androidx.annotation.StringRes
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.shared.resources.R as sharedR

enum class NodeSortOption(
    @StringRes override val displayName: Int,
    override val testTag: String = "$displayName",
    override val defaultSortDirection: SortDirection,
) : SortOptionItem {
    Name(sharedR.string.action_sort_by_name, defaultSortDirection = SortDirection.Ascending),

    Favourite(
        sharedR.string.action_sort_by_favorite,
        defaultSortDirection = SortDirection.Ascending
    ),

    Label(sharedR.string.action_sort_by_label, defaultSortDirection = SortDirection.Ascending),

    Created(
        sharedR.string.search_dropdown_chip_filter_type_date_added,
        defaultSortDirection = SortDirection.Descending,
    ),

    Modified(
        sharedR.string.search_dropdown_chip_filter_type_last_modified,
        defaultSortDirection = SortDirection.Descending,
    ),

    LastAccessed(
        sharedR.string.node_sort_option_last_accessed_label,
        defaultSortDirection = SortDirection.Descending,
    ),

    Size(sharedR.string.action_sort_by_size, defaultSortDirection = SortDirection.Descending),

    ShareCreated(
        sharedR.string.action_sort_by_share_created,
        defaultSortDirection = SortDirection.Descending,
    ),
    LinkCreated(
        sharedR.string.action_sort_by_link_created,
        defaultSortDirection = SortDirection.Descending,
    ),

    /**
     * The order the user arranged the items in, for example by dragging pinned Home items.
     */
    Custom(
        sharedR.string.node_sort_option_custom_order_label,
        defaultSortDirection = SortDirection.Ascending,
    );
}

data class NodeSortConfiguration(
    val sortOption: NodeSortOption,
    val sortDirection: SortDirection,
) {
    companion object {
        val default = NodeSortConfiguration(NodeSortOption.Name, SortDirection.Ascending)
    }
}
