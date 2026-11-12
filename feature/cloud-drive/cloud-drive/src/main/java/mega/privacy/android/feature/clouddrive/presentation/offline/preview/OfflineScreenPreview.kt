package mega.privacy.android.feature.clouddrive.presentation.offline.preview

import androidx.compose.runtime.Composable
import de.palm.composestateevents.consumed
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.feature.clouddrive.presentation.offline.OfflineScreen
import mega.privacy.android.feature.clouddrive.presentation.offline.model.OfflineNodeUiItem
import mega.privacy.android.feature.clouddrive.presentation.offline.model.OfflineUiState
import mega.privacy.android.navigation.contract.queue.snackbar.rememberSnackBarQueue
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption

@CombinedThemePreviews
@Composable
private fun PreviewOfflineScreenList() {
    AndroidThemeForPreviews {
        OfflineScreen(
            uiState = OfflineUiState(
                sortOptions = listOf(NodeSortOption.Name, NodeSortOption.Size, NodeSortOption.Modified),
                isLoadingCurrentFolder = false,
                isLoadingChildFolders = false,
                offlineNodes = listOf(
                    getNodeUiItem(1),
                    getNodeUiItem(2),
                    getNodeUiItem(3),
                    getNodeUiItem(4),
                    getNodeUiItem(5)
                ),
                selectedNodeHandles = listOf(),
                nodeId = -1,
                title = "Offline",
                currentViewType = ViewType.LIST,
                isOnline = true,
                searchQuery = null,
                showOfflineWarning = true,
                path = null,
                highlightedFiles = emptySet(),
                openFolderInPageEvent = consumed(),
                openOfflineNodeEvent = consumed(),
                selectedSortOrder = SortOrder.ORDER_DEFAULT_ASC,
                selectedSortConfiguration = NodeSortConfiguration.default,
                removeNodesSuccessEvent = consumed(),
            ),
            snackbarEventQueue = rememberSnackBarQueue(),
            selectAll = {},
            deselectAll = {},
            onItemClicked = {},
            onItemLongClicked = {},
            onBack = {},
            onNavigateToFolder = { _, _ -> },
            onNavigateToTransfers = {},
            onSearch = {},
            onOpenFile = {},
            onOpenWithFile = {},
            onDismissOfflineWarning = {},
            shareOfflineFiles = {},
            saveOfflineFilesToDevice = {},
            removeOfflineNodes = {},
            openFileInformation = {},
            onChangeViewType = {},
            onSortNodes = {}
        )
    }
}

@CombinedThemePreviews
@Composable
private fun PreviewOfflineScreenGrid() {
    AndroidThemeForPreviews {
        OfflineScreen(
            uiState = OfflineUiState(
                sortOptions = listOf(NodeSortOption.Name, NodeSortOption.Size, NodeSortOption.Modified),
                isLoadingCurrentFolder = false,
                isLoadingChildFolders = false,
                offlineNodes = listOf(
                    getNodeUiItem(1),
                    getNodeUiItem(2),
                    getNodeUiItem(3),
                    getNodeUiItem(4),
                    getNodeUiItem(5),
                    getNodeUiItem(6),
                    getNodeUiItem(7),
                    getNodeUiItem(8),
                    getNodeUiItem(9),
                ),
                selectedNodeHandles = listOf(),
                nodeId = -1,
                title = "Offline",
                currentViewType = ViewType.GRID,
                isOnline = true,
                searchQuery = null,
                showOfflineWarning = true,
                path = null,
                highlightedFiles = emptySet(),
                openFolderInPageEvent = consumed(),
                openOfflineNodeEvent = consumed(),
                selectedSortOrder = SortOrder.ORDER_DEFAULT_ASC,
                selectedSortConfiguration = NodeSortConfiguration.default,
                removeNodesSuccessEvent = consumed(),
            ),
            selectAll = {},
            deselectAll = {},
            onItemClicked = {},
            onItemLongClicked = {},
            onBack = {},
            onNavigateToFolder = { _, _ -> },
            onNavigateToTransfers = {},
            onOpenFile = {},
            onOpenWithFile = {},
            onDismissOfflineWarning = {},
            onSearch = {},
            shareOfflineFiles = {},
            saveOfflineFilesToDevice = {},
            removeOfflineNodes = {},
            openFileInformation = {},
            onChangeViewType = {},
            onSortNodes = {}
        )
    }
}

@CombinedThemePreviews
@Composable
private fun PreviewEmptyOfflineScreen() {
    AndroidThemeForPreviews {
        OfflineScreen(
            uiState = OfflineUiState(
                sortOptions = listOf(NodeSortOption.Name, NodeSortOption.Size, NodeSortOption.Modified),
                isLoadingCurrentFolder = false,
                isLoadingChildFolders = false,
                offlineNodes = listOf(),
                selectedNodeHandles = listOf(),
                nodeId = -1,
                title = "Offline",
                currentViewType = ViewType.LIST,
                isOnline = true,
                searchQuery = null,
                showOfflineWarning = true,
                path = null,
                highlightedFiles = emptySet(),
                openFolderInPageEvent = consumed(),
                openOfflineNodeEvent = consumed(),
                selectedSortOrder = SortOrder.ORDER_DEFAULT_ASC,
                selectedSortConfiguration = NodeSortConfiguration.default,
                removeNodesSuccessEvent = consumed(),
            ),
            selectAll = {},
            deselectAll = {},
            onItemClicked = {},
            onItemLongClicked = {},
            onBack = {},
            onNavigateToFolder = { _, _ -> },
            onOpenWithFile = {},
            onNavigateToTransfers = {},
            onOpenFile = {},
            onDismissOfflineWarning = {},
            onSearch = {},
            shareOfflineFiles = {},
            saveOfflineFilesToDevice = {},
            removeOfflineNodes = {},
            openFileInformation = {},
            onChangeViewType = {},
            onSortNodes = {}
        )
    }
}

@CombinedThemePreviews
@Composable
private fun PreviewLoadingOfflineScreen() {
    AndroidThemeForPreviews {
        OfflineScreen(
            uiState = OfflineUiState(
                sortOptions = listOf(NodeSortOption.Name, NodeSortOption.Size, NodeSortOption.Modified),
                isLoadingCurrentFolder = true,
                isLoadingChildFolders = false,
                offlineNodes = listOf(),
                selectedNodeHandles = listOf(),
                nodeId = -1,
                title = "Offline",
                currentViewType = ViewType.LIST,
                isOnline = true,
                searchQuery = null,
                showOfflineWarning = true,
                path = null,
                highlightedFiles = emptySet(),
                openFolderInPageEvent = consumed(),
                openOfflineNodeEvent = consumed(),
                selectedSortOrder = SortOrder.ORDER_DEFAULT_ASC,
                selectedSortConfiguration = NodeSortConfiguration.default,
                removeNodesSuccessEvent = consumed(),
            ),
            selectAll = {},
            deselectAll = {},
            onItemClicked = {},
            onItemLongClicked = {},
            onBack = {},
            onNavigateToFolder = { _, _ -> },
            onOpenWithFile = {},
            onNavigateToTransfers = {},
            onOpenFile = {},
            onDismissOfflineWarning = {},
            onSearch = {},
            shareOfflineFiles = {},
            saveOfflineFilesToDevice = {},
            removeOfflineNodes = {},
            openFileInformation = {},
            onChangeViewType = {},
            onSortNodes = {}
        )
    }
}

private fun getNodeUiItem(id: Int) =
    OfflineNodeUiItem(
        offlineFileInformation = OfflineFileInformation(
            nodeInfo = OtherOfflineNodeInformation(
                id = id,
                path = "/Document-$id.pdf",
                parentId = 1,
                handle = "$id",
                name = "Document-$id.pdf",
                isFolder = false,
                lastModifiedTime = 0L
            ),
            totalSize = 1024L,
            absolutePath = "/offline/Document.pdf"
        ),
        isSelected = false,
        isHighlighted = false
    )
