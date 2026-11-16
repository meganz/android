package mega.privacy.android.feature.cloudexplorer.presentation.nodesexplorer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import mega.android.core.ui.components.tabs.TabsScope
import mega.android.core.ui.model.TabItems
import mega.privacy.android.domain.entity.cloudexplorer.ExplorerMode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.cloudexplorer.presentation.explorer.CLOUD_TAB_INDEX
import mega.privacy.android.feature.cloudexplorer.presentation.explorer.CLOUD_TAB_TAG
import mega.privacy.android.feature.cloudexplorer.presentation.explorer.ExplorerViewModel
import mega.privacy.android.feature.cloudexplorer.presentation.explorer.extensions.requiredShareAccess
import mega.privacy.android.feature.cloudexplorer.presentation.explorer.navigateToFolder
import mega.privacy.android.feature.cloudexplorer.presentation.explorer.navigateToFolder
import mega.privacy.android.feature.cloudexplorer.presentation.search.NodesExplorerSearchContent
import mega.privacy.android.navigation.destination.ExplorerNavKey
import mega.privacy.android.shared.nodes.selection.NodeSelectionState
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The cloud-drive explorer tab. Owns its [NodesExplorerViewModel] (like the other source tabs) and
 * lifts the data the host [ExplorerScreen] needs through callbacks instead of exposing the state.
 */
@Composable
internal fun TabsScope.CloudExplorerTab(
    explorerMode: ExplorerMode,
    startNavKey: ExplorerNavKey,
    nodeExplorerId: NodeId,
    nodeSourceType: NodeSourceType,
    shareUris: List<UriPath>?,
    showSearch: Boolean,
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    protectedUserTap: (() -> Unit) -> Unit,
    onNavigate: (NavKey) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToRoot: () -> Unit,
    selectionState: NodeSelectionState,
    isFileSelectionEnabled: Boolean,
    disabledNodeIds: Set<NodeId>,
    videosOnly: Boolean,
    imagesOnly: Boolean = false,
    restrictedNodeIds: Set<NodeId> = emptySet(),
    onRestrictedNodeClick: (NodeId) -> Unit = {},
    allowsFolderSelection: Boolean = false,
    maxSelectableCount: Int? = null,
) {
    val viewModel =
        hiltViewModel<NodesExplorerViewModel, NodesExplorerViewModel.Factory> { factory ->
            factory.create(
                NodeExplorerSharedViewModel.Args(
                    nodeId = nodeExplorerId,
                    nodeSourceType = nodeSourceType,
                    requiredShareAccess = explorerMode.requiredShareAccess,
                )
            )
        }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isShareAccessLost by viewModel.isShareAccessLost.collectAsStateWithLifecycle()
    val signal = remember(
        uiState, isFileSelectionEnabled, disabledNodeIds, videosOnly, imagesOnly,
        allowsFolderSelection,
    ) {
        uiState.toTabSignal(
            disabledNodeIds = disabledNodeIds,
            videosOnly = videosOnly,
            imagesOnly = imagesOnly,
            isFileSelectionEnabled = isFileSelectionEnabled,
            allowsFolderSelection = allowsFolderSelection,
        )
    }
    val explorerViewModel = hiltViewModel<ExplorerViewModel>()

    LaunchedEffect(signal) { explorerViewModel.onTabSignal(CLOUD_TAB_INDEX, signal) }
    LaunchedEffect(isShareAccessLost) { if (isShareAccessLost) onNavigateToRoot() }

    addTextTabWithScrollableContent(
        tabItem = TabItems(
            title = stringResource(sharedR.string.general_section_cloud_drive),
            testTag = CLOUD_TAB_TAG,
        ),
    ) { isActive, modifier ->
        if (showSearch) {
            NodesExplorerSearchContent(
                query = searchQuery,
                onQueryChanged = onSearchQueryChanged,
                nodeSelectionState = selectionState,
                isFileSelectionEnabled = isFileSelectionEnabled,
                videosOnly = videosOnly,
                imagesOnly = imagesOnly,
                disabledNodeIds = disabledNodeIds,
                onFolderClick = navigateToFolder(
                    nodeSourceType = nodeSourceType,
                    explorerMode = explorerMode,
                    startNavKey = startNavKey,
                    shareUris = shareUris,
                    disabledNodeIds = disabledNodeIds.toList(),
                    maxSelectableCount = maxSelectableCount,
                    protectedUserTap = protectedUserTap,
                    onNavigate = onNavigate,
                ),
                recentSearchesEnabled = isActive,
                modifier = modifier,
                restrictedNodeIds = restrictedNodeIds,
                onRestrictedNodeClick = onRestrictedNodeClick,
            )
        } else {
            NodesExplorerScreenContent(
                uiState = uiState,
                onNavigateBack = { protectedUserTap { onNavigateBack() } },
                consumeNavigateBack = viewModel::onNavigateBackEventConsumed,
                onFolderClick = navigateToFolder(
                    nodeSourceType = nodeSourceType,
                    explorerMode = explorerMode,
                    startNavKey = startNavKey,
                    shareUris = shareUris,
                    disabledNodeIds = disabledNodeIds.toList(),
                    maxSelectableCount = maxSelectableCount,
                    protectedUserTap = protectedUserTap,
                    onNavigate = onNavigate,
                ),
                onRefreshNodes = viewModel::refreshNodes,
                selectionState = selectionState,
                isSelectionModeEnabled = isFileSelectionEnabled,
                disabledNodeIds = disabledNodeIds,
                videosOnly = videosOnly,
                imagesOnly = imagesOnly,
                restrictedNodeIds = restrictedNodeIds,
                onRestrictedNodeClick = onRestrictedNodeClick,
                allowsFolderSelection = allowsFolderSelection,
                modifier = modifier,
            )
        }
    }
}
