package mega.privacy.android.feature.clouddrive.presentation.favourites

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.extensions.LaunchedOnceEffect
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.rememberMultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionActionsEffect
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionModeBottomBar
import mega.privacy.android.core.transfers.widget.TransfersToolbarWidget
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.clouddrive.presentation.clouddrive.view.TopBarWithNoConnectionPrompt
import mega.privacy.android.feature.clouddrive.presentation.favourites.view.FavouritesContent
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.navigation.contract.state.ReportSelectionMode
import mega.privacy.android.navigation.contract.state.isMainNavBarRoot
import mega.privacy.android.navigation.destination.FavouritesNavKey
import mega.privacy.android.navigation.destination.SearchNavKey
import mega.privacy.android.navigation.destination.TransfersNavKey
import mega.privacy.android.navigation.extensions.rememberMegaNavigator
import mega.privacy.android.shared.nodes.components.NodeSelectionModeAppBar
import mega.privacy.android.shared.nodes.selection.rememberNodeSelection
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.BackButtonPressedEvent
import mega.privacy.mobile.analytics.event.FavouritesScreenEvent

/**
 * Favourites Screen, used to display all favourite nodes
 *
 * @param onBack Callback to be invoked when the back button is pressed
 * @param onTransfer Callback to handle transfer events
 * @param viewModel ViewModel for managing the state of the Favourites screen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavouritesScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
    viewModel: FavouritesViewModel = hiltViewModel(),
    nodeOptionsActionViewModel: NodeOptionsActionViewModel = hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
        creationCallback = { it.create(NodeSourceType.FAVOURITES) }
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val megaNavigator = rememberMegaNavigator()
    val nodeOptionsActionUiState by nodeOptionsActionViewModel.uiState.collectAsStateWithLifecycle()
    val selectionModeActionHandler = rememberMultiNodeActionHandler(
        navigationHandler = navigationHandler,
        viewModel = nodeOptionsActionViewModel,
        megaNavigator = megaNavigator,
    )

    val selection = rememberNodeSelection(items = uiState.items)
    ReportSelectionMode(isInSelectionMode = selection.isInSelectionMode)
    NodeSelectionActionsEffect(
        selection = selection,
        nodeSourceType = NodeSourceType.FAVOURITES,
        uiState = nodeOptionsActionUiState,
        onIntent = nodeOptionsActionViewModel::processIntent,
    )

    BackHandler(enabled = selection.isInSelectionMode) {
        selection.deselectAll()
    }

    LaunchedOnceEffect {
        Analytics.tracker.trackEvent(FavouritesScreenEvent)
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        topBar = {
            TopBarWithNoConnectionPrompt(isOfflineMode = uiState.isOfflineMode) {
                if (selection.isInSelectionMode) {
                    NodeSelectionModeAppBar(selection = selection)
                } else {
                    MegaTopAppBar(
                        title = stringResource(sharedR.string.video_section_title_favourite_playlist),
                        navigationType = if (isMainNavBarRoot(FavouritesNavKey::class)) {
                            AppBarNavigationType.None
                        } else {
                            AppBarNavigationType.Back {
                                Analytics.tracker.trackEvent(BackButtonPressedEvent)
                                navigationHandler.back()
                            }
                        },
                        trailingIcons = {
                            TransfersToolbarWidget {
                                navigationHandler.navigate(TransfersNavKey())
                            }
                        },
                        actions = buildList {
                            if (!uiState.isEmpty) {
                                add(
                                    MenuActionWithClick(CommonMenuAction.Search) {
                                        navigationHandler.navigate(
                                            SearchNavKey(
                                                parentHandle = -1L,
                                                nodeSourceType = NodeSourceType.FAVOURITES
                                            )
                                        )
                                    })
                            }
                        }
                    )
                }
            }
        },
        bottomBar = {
            @SuppressLint("ComposeViewModelForwarding")
            NodeSelectionModeBottomBar(
                availableActions = nodeOptionsActionUiState.availableActions,
                visibleActions = nodeOptionsActionUiState.visibleActions,
                visible = nodeOptionsActionUiState.visibleActions.isNotEmpty() && selection.isInSelectionMode,
                multiNodeActionHandler = selectionModeActionHandler,
                selectedNodes = selection.selectedNodes,
                isSelecting = selection.isSelecting,
            )
        },
        content = { innerPadding ->
            FavouritesContent(
                navigationHandler = navigationHandler,
                uiState = uiState,
                contentPadding = innerPadding,
                onAction = viewModel::processAction,
                onTransfer = onTransfer,
                onSortNodes = viewModel::setCloudSortOrder,
                showNodeOptionsBottomSheet = navigationHandler::navigate,
                selection = selection,
            )
        }
    )
}
