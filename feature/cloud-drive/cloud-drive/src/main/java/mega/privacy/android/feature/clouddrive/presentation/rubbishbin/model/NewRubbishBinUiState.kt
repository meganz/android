package mega.privacy.android.feature.clouddrive.presentation.rubbishbin.model

import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeViewItem

/**
 * M3 UI State for RubbishBin
 *
 * @property title The title of the current folder
 * @property currentFolderId The current folder ID
 * @property parentFolderId Parent folder ID of the current node
 * @property items List of [NodeViewItem] to display
 * @property currentViewType ViewType The current ViewType used by the UI
 * @property sortConfiguration [mega.privacy.android.shared.nodes.model.NodeSortConfiguration] of current list
 * @property sortOptions The sort options shown in the sort bottom sheet
 * @property sortOrder The sort order applied to [items]
 * @property nodesLoadingState Current state of node loading
 * @property isHiddenNodesEnabled Whether hidden nodes feature is enabled for the account
 * @property messageEvent Event to show a message
 * @property isOfflineMode True while the device has no connection and Offline Mode is on
 */
data class NewRubbishBinUiState(
    val sortOptions: List<NodeSortOption>,
    val title: LocalizedText = LocalizedText.Literal(""),
    val currentFolderId: NodeId = NodeId(-1L),
    val parentFolderId: NodeId? = null,
    val items: List<NodeViewItem<TypedNode>> = emptyList(),
    val currentViewType: ViewType = ViewType.LIST,
    val sortConfiguration: NodeSortConfiguration = NodeSortConfiguration.Companion.default,
    val sortOrder: SortOrder = SortOrder.ORDER_NONE,
    val nodesLoadingState: NodesLoadingState = NodesLoadingState.Loading,
    val isHiddenNodesEnabled: Boolean = false,
    val messageEvent: StateEventWithContent<LocalizedText> = consumed(),
    val isOfflineMode: Boolean = false,
) {
    val isLoading = nodesLoadingState == NodesLoadingState.Loading

    /**
     * Whether current folder is root rubbish bin directory
     */
    val isRootDirectory: Boolean
        get() = currentFolderId.longValue == -1L
}
