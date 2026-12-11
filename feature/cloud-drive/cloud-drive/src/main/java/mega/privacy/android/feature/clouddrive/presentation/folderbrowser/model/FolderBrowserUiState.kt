package mega.privacy.android.feature.clouddrive.presentation.folderbrowser.model

import androidx.compose.runtime.Immutable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.TypedNodeItem
import mega.privacy.android.shared.nodes.paging.PagedLoadState
import mega.privacy.android.shared.nodes.paging.PagedNodes

/**
 * State of the folder browser screen
 *
 * @property title
 * @property nodeSourceType
 * @property sortOptions the sort options offered inside the folder
 * @property isRoot whether the source is opened at its root, whatever the source
 * @property allowsUpload whether the source lets the user add content to a folder they can write to
 * @property offersMediaDiscovery whether a folder of the source can open in Media Discovery
 * @property optionsSheetExpandsPartially whether the options sheet of a node opens partially
 * expanded
 * @property currentFolderId the resolved folder; null until the root has been resolved
 * @property currentViewType
 * @property paged what the pager has loaded so far
 * @property hasMediaItems whether the folder contains an image or video
 * @property total the folder's child count for the app bar; null until it is known
 * @property selectedSortOrder
 * @property selectedSortConfiguration
 * @property showContactNotVerifiedBanner
 * @property hasWritePermission
 * @property isNodeInBackups
 * @property navigateBack
 * @property isOfflineMode whether the app is offline, so content that needs the server cannot load
 * @property showsImportFromAnotherCloud whether the empty view and the Add menu offer the migration
 * tool
 * @property areNodesUnavailableOffline whether the app is offline and the SDK is not logged in, so
 * the nodes cannot load
 */
@Immutable
data class FolderBrowserUiState(
    val title: LocalizedText,
    val nodeSourceType: NodeSourceType,
    val sortOptions: List<NodeSortOption>,
    val isRoot: Boolean,
    val allowsUpload: Boolean,
    val offersMediaDiscovery: Boolean,
    val optionsSheetExpandsPartially: Boolean,
    val currentFolderId: NodeId? = null,
    val currentViewType: ViewType = ViewType.LIST,
    val paged: PagedNodes<TypedNode> = PagedNodes(),
    val hasMediaItems: Boolean = false,
    val total: Int? = null,
    val selectedSortOrder: SortOrder = SortOrder.ORDER_DEFAULT_ASC,
    val selectedSortConfiguration: NodeSortConfiguration = NodeSortConfiguration.default,
    val showContactNotVerifiedBanner: Boolean = false,
    val hasWritePermission: Boolean = false,
    val isNodeInBackups: Boolean = false,
    val navigateBack: StateEvent = consumed,
    val isOfflineMode: Boolean = false,
    val showsImportFromAnotherCloud: Boolean = false,
    val areNodesUnavailableOffline: Boolean = false,
) {
    val items: List<TypedNodeItem<TypedNode>>
        get() = paged.items


    val hasMore: Boolean
        get() = paged.hasMore

    val reconcileVersion: Int
        get() = paged.reconcileVersion

    /**
     * True until the first page has landed. Pages cannot be fetched without a connection, so while
     * offline the folder settles on its empty layout instead of a skeleton that never resolves.
     */
    val isLoading: Boolean
        get() = paged.loadState == PagedLoadState.FirstPage && !isOfflineMode

    val isFirstPageLoading: Boolean
        get() = paged.loadState == PagedLoadState.FirstPage

    /**
     * True while a further page is being appended, for the shimmer below the list
     */
    val isNextPageLoading: Boolean
        get() = paged.loadState == PagedLoadState.LoadingMore

    /**
     * True when the folder's first page failed, so the list is empty for a reason
     */
    val isLoadFailed: Boolean
        get() = paged.loadState == PagedLoadState.FirstPageFailed

    /**
     * True when a further page failed, so the loaded rows stay and the list stopped growing
     */
    val isNextPageFailed: Boolean
        get() = paged.loadState == PagedLoadState.PageFailed

    val isUploadAllowed: Boolean
        get() = hasWritePermission && allowsUpload && !isNodeInBackups

    val isMediaDiscoveryAllowed: Boolean
        get() = offersMediaDiscovery && hasMediaItems && !isRoot && !isNodeInBackups
}
