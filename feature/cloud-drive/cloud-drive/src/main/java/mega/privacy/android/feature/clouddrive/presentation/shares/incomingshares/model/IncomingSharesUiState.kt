package mega.privacy.android.feature.clouddrive.presentation.shares.incomingshares.model

import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeViewItem

/**
 * UI state for Incoming Shares
 *
 * @property isLoading True while the first page of nodes is still being loaded
 * @property currentFolderId The current folder id being displayed
 * @property items List of nodes in the current folder
 * @property currentViewType The current view type of the Cloud Drive
 * @property navigateBack Event to navigate back
 * @property hasMediaItems True if there are media(image, video) items in the current folder
 * @property selectedSortOrder The sort order applied to [items]
 * @property selectedSortConfiguration The sort order as shown in the nodes header
 * @property sortOptions The sort options that the sort bottom sheet shows
 * @property isOfflineMode True while the device has no connection and Offline Mode is on
 */
data class IncomingSharesUiState(
    val isLoading: Boolean = true,
    val currentFolderId: NodeId = NodeId(-1L),
    val items: List<NodeViewItem<TypedNode>> = emptyList(),
    val currentViewType: ViewType = ViewType.LIST,
    val navigateBack: StateEvent = consumed,
    val hasMediaItems: Boolean = false,
    val selectedSortOrder: SortOrder = SortOrder.ORDER_DEFAULT_ASC,
    val selectedSortConfiguration: NodeSortConfiguration = NodeSortConfiguration.default,
    val sortOptions: List<NodeSortOption>,
    val isOfflineMode: Boolean = false,
) {

    /**
     * True if there are no visible items and not loading
     */
    val isEmpty = items.isEmpty() && !isLoading
}
