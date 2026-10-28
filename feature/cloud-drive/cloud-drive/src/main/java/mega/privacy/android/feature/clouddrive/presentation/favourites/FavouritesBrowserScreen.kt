package mega.privacy.android.feature.clouddrive.presentation.favourites

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.text.SpannableText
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
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.FolderBrowserViewModel
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.view.FolderBrowserContent
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.navigation.contract.state.ReportSelectionMode
import mega.privacy.android.navigation.contract.state.isMainNavBarRoot
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.FavouritesNavKey
import mega.privacy.android.navigation.destination.SearchNavKey
import mega.privacy.android.navigation.destination.TransfersNavKey
import mega.privacy.android.navigation.extensions.rememberMegaNavigator
import mega.privacy.android.shared.nodes.components.NodeSelectionModeAppBar
import mega.privacy.android.shared.nodes.selection.rememberPagedNodeSelection
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.BackButtonPressedEvent
import mega.privacy.mobile.analytics.event.FavouritesScreenEvent

/**
 * The paged Favourites: the Favourites scaffold around the paged folder content, which lists the
 * favourites of the whole account page by page. Replaces [FavouritesScreen] behind
 * [mega.privacy.android.domain.featuretoggle.ApiFeatures.CategoryBrowsePagination].
 *
 * @param viewModel the folder browser of the favourites category
 */
@SuppressLint("ComposeModifierMissing")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FavouritesBrowserScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
    nodeOptionsActionViewModel: NodeOptionsActionViewModel,
    viewModel: FolderBrowserViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val nodeActionState by nodeOptionsActionViewModel.uiState.collectAsStateWithLifecycle()
    val megaNavigator = rememberMegaNavigator()
    val multiNodeActionHandler = rememberMultiNodeActionHandler(
        viewModel = nodeOptionsActionViewModel,
        navigationHandler = navigationHandler,
        megaNavigator = megaNavigator,
    )

    val selection = rememberPagedNodeSelection(
        items = uiState.items,
        reconcileVersion = uiState.reconcileVersion,
    )
    ReportSelectionMode(isInSelectionMode = selection.isInSelectionMode)
    NodeSelectionActionsEffect(
        selection = selection,
        nodeSourceType = NodeSourceType.FAVOURITES,
        uiState = nodeActionState,
        onIntent = nodeOptionsActionViewModel::processIntent,
    )

    BackHandler(enabled = selection.isInSelectionMode) {
        selection.deselectAll()
    }

    LaunchedOnceEffect {
        Analytics.tracker.trackEvent(FavouritesScreenEvent)
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
        topBar = {
            TopBarWithNoConnectionPrompt(isOfflineMode = uiState.isOfflineMode) {
                if (selection.isInSelectionMode) {
                    NodeSelectionModeAppBar(
                        modifier = Modifier.testTag(FAVOURITES_BROWSER_SELECTION_MODE_APP_BAR_TAG),
                        selection = selection,
                        total = uiState.total,
                    )
                } else {
                    MegaTopAppBar(
                        modifier = Modifier.testTag(FAVOURITES_BROWSER_MAIN_APP_BAR_TAG),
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
                        actions = if (uiState.items.isNotEmpty()) {
                            listOf(
                                MenuActionWithClick(CommonMenuAction.Search) {
                                    navigationHandler.navigate(
                                        SearchNavKey(
                                            parentHandle = -1L,
                                            nodeSourceType = NodeSourceType.FAVOURITES,
                                        )
                                    )
                                }
                            )
                        } else {
                            emptyList()
                        },
                    )
                }
            }
        },
        bottomBar = {
            @SuppressLint("ComposeViewModelForwarding")
            NodeSelectionModeBottomBar(
                modifier = Modifier.testTag(FAVOURITES_BROWSER_SELECTION_MODE_BOTTOM_BAR_TAG),
                availableActions = nodeActionState.availableActions,
                visibleActions = nodeActionState.visibleActions,
                visible = nodeActionState.visibleActions.isNotEmpty() && selection.isInSelectionMode,
                multiNodeActionHandler = multiNodeActionHandler,
                isSelecting = selection.isSelecting,
                selectedNodes = selection.selectedNodes,
            )
        },
    ) { innerPadding ->
        FolderBrowserContent(
            isTabContent = false,
            navigationHandler = navigationHandler,
            uiState = uiState,
            showUploadOptionsBottomSheet = false,
            onToggleShowUploadOptionsBottomSheet = {},
            contentPadding = innerPadding,
            onAction = viewModel::processAction,
            onNavigateBack = navigationHandler::back,
            onTransfer = onTransfer,
            onSortNodes = viewModel::setCloudSortOrder,
            selection = selection,
            // A favourite folder is a Cloud Drive folder; opened with the favourites source the
            // browser would list the favourites inside it instead of its children
            navigateToFolder = { folder, _ ->
                navigationHandler.navigate(
                    CloudDriveNavKey(
                        nodeHandle = folder.id.longValue,
                        nodeName = folder.name,
                    )
                )
            },
            emptyContent = { modifier ->
                EmptyStateView(
                    modifier = modifier.testTag(FAVOURITES_BROWSER_EMPTY_VIEW_TAG),
                    imagePainter = painterResource(iconPackR.drawable.ic_hearts_glass),
                    title = stringResource(sharedR.string.homepage_favourites_empty_hint),
                    description = SpannableText(
                        stringResource(sharedR.string.favourites_empty_screen_description)
                    ),
                )
            },
        )
    }
}

internal const val FAVOURITES_BROWSER_MAIN_APP_BAR_TAG = "favourites_browser_screen:main_app_bar"
internal const val FAVOURITES_BROWSER_SELECTION_MODE_APP_BAR_TAG =
    "favourites_browser_screen:selection_mode_app_bar"
internal const val FAVOURITES_BROWSER_SELECTION_MODE_BOTTOM_BAR_TAG =
    "favourites_browser_screen:selection_mode_bottom_bar"
internal const val FAVOURITES_BROWSER_EMPTY_VIEW_TAG = "favourites_browser_screen:empty_view"
