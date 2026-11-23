package mega.privacy.android.feature.clouddrive.presentation.clouddrive.model

import androidx.compose.runtime.Immutable
import de.palm.composestateevents.StateEvent
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.TypedNodeItem

/**
 * Cloud drive ui state
 *
 * @property title
 * @property nodeSourceType
 * @property currentViewType
 * @property isMediaDiscoveryAllowed
 * @property items the nodes to show; empty while loading
 * @property nodesLoadingState
 * @property isCloudDriveRoot
 * @property isOfflineMode whether the app is offline, so content that needs the server cannot load
 */
@Immutable
sealed interface CloudDriveUiState {
    val title: LocalizedText
    val nodeSourceType: NodeSourceType
    val currentViewType: ViewType
    val isMediaDiscoveryAllowed: Boolean
    val items: List<TypedNodeItem<TypedNode>>
    val nodesLoadingState: NodesLoadingState
    val isCloudDriveRoot: Boolean
    val isOfflineMode: Boolean

    /**
     * Returns a copy of this state with [isOfflineMode] applied.
     */
    fun withOfflineMode(isOfflineMode: Boolean): CloudDriveUiState

    /**
     * Loading
     *
     * @property title
     * @property nodeSourceType
     * @property currentViewType
     * @property isCloudDriveRoot
     * @property isOfflineMode
     */
    data class Loading(
        override val title: LocalizedText,
        override val nodeSourceType: NodeSourceType,
        override val currentViewType: ViewType,
        override val isCloudDriveRoot: Boolean = false,
        override val isOfflineMode: Boolean = false,
    ) : CloudDriveUiState {
        override val isMediaDiscoveryAllowed: Boolean = false
        override val items: List<TypedNodeItem<TypedNode>> = emptyList()
        override val nodesLoadingState: NodesLoadingState = NodesLoadingState.Loading

        override fun withOfflineMode(isOfflineMode: Boolean) =
            copy(isOfflineMode = isOfflineMode)
    }

    /**
     * Data
     *
     * @property title
     * @property nodesLoadingState
     * @property currentFolderId
     * @property isCloudDriveRoot
     * @property items
     * @property currentViewType
     * @property navigateBack
     * @property hasMediaItems
     * @property selectedSortOrder
     * @property selectedSortConfiguration
     * @property showContactNotVerifiedBanner
     * @property nodeSourceType
     * @property hasWritePermission
     * @property isNodeInBackups
     * @property inactivityMonths
     * @property purgeTimestamp
     * @property isOfflineMode
     * @property showsImportFromAnotherCloud whether the empty view and the Add menu offer the
     * migration tool
     * @property optionsSheetExpandsPartially whether the options sheet of a node opens partially
     * expanded
     */
    data class Data(
        override val title: LocalizedText,
        override val nodesLoadingState: NodesLoadingState,
        val currentFolderId: NodeId,
        override val isCloudDriveRoot: Boolean,
        override val items: List<TypedNodeItem<TypedNode>>,
        override val currentViewType: ViewType,
        val navigateBack: StateEvent,
        val hasMediaItems: Boolean,
        val selectedSortOrder: SortOrder,
        val selectedSortConfiguration: NodeSortConfiguration,
        val sortOptions: List<NodeSortOption>,
        val showContactNotVerifiedBanner: Boolean,
        override val nodeSourceType: NodeSourceType,
        val hasWritePermission: Boolean,
        val isNodeInBackups: Boolean = false,
        val inactivityMonths: Int? = null,
        val purgeTimestamp: Long? = null,
        override val isOfflineMode: Boolean = false,
        val showsImportFromAnotherCloud: Boolean = false,
        val optionsSheetExpandsPartially: Boolean = true,
    ) : CloudDriveUiState {

        override fun withOfflineMode(isOfflineMode: Boolean) =
            copy(isOfflineMode = isOfflineMode)

        /**
         * Flag to determine if inactivity banner should be shown. It is shown whenever an inactive
         * purge event has been received (regardless of the computed months, which may be 0).
         */
        val showInactivityBanner = inactivityMonths != null

        /**
         * True if upload is allowed in the current folder
         */
        val isUploadAllowed = hasWritePermission
                && nodeSourceType != NodeSourceType.RUBBISH_BIN
                && !isNodeInBackups

        /**
         * True if media discovery is allowed in the current folder based on source, media presence
         */
        override val isMediaDiscoveryAllowed =
            nodeSourceType == NodeSourceType.CLOUD_DRIVE && hasMediaItems && !isCloudDriveRoot
                    && !isNodeInBackups
    }
}
