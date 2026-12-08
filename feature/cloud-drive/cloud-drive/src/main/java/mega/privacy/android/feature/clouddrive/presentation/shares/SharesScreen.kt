package mega.privacy.android.feature.clouddrive.presentation.shares

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.tabs.MegaCollapsibleTabRow
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.extensions.LaunchedOnceEffect
import mega.android.core.ui.model.TabItems
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.android.core.ui.modifiers.excludingBottomPadding
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.rememberMultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionActionsEffect
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionModeBottomBar
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.core.transfers.widget.TransfersToolbarWidget
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.clouddrive.presentation.clouddrive.view.TopBarWithNoConnectionPrompt
import mega.privacy.android.feature.clouddrive.presentation.shares.incomingshares.IncomingSharesContent
import mega.privacy.android.feature.clouddrive.presentation.shares.incomingshares.IncomingSharesViewModel
import mega.privacy.android.feature.clouddrive.presentation.shares.incomingshares.model.IncomingSharesAction
import mega.privacy.android.feature.clouddrive.presentation.shares.links.LinksContent
import mega.privacy.android.feature.clouddrive.presentation.shares.links.LinksViewModel
import mega.privacy.android.feature.clouddrive.presentation.shares.outgoingshares.OutgoingSharesContent
import mega.privacy.android.feature.clouddrive.presentation.shares.outgoingshares.OutgoingSharesViewModel
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.navigation.contract.state.isMainNavBarRoot
import mega.privacy.android.navigation.destination.SearchNavKey
import mega.privacy.android.navigation.destination.SharesNavKey
import mega.privacy.android.navigation.destination.TransfersNavKey
import mega.privacy.android.navigation.extensions.rememberMegaNavigator
import mega.privacy.android.shared.nodes.components.NodeSelectionModeAppBar
import mega.privacy.android.shared.nodes.components.SortBottomSheet
import mega.privacy.android.shared.nodes.components.SortBottomSheetResult
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.selection.rememberNodeSelection
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SharesScreenEvent


/**
 * Shares screen containing incoming shares, outgoing shares and links tabs
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SharesScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
    nodeOptionsActionViewModel: NodeOptionsActionViewModel =
        hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
            creationCallback = { it.create(null) }
        ),
    incomingSharesViewModel: IncomingSharesViewModel = hiltViewModel(),
    outgoingSharesViewModel: OutgoingSharesViewModel = hiltViewModel(),
    linksViewModel: LinksViewModel = hiltViewModel(),
) {
    val megaNavigator = rememberMegaNavigator()
    var selectedTab by rememberSaveable { mutableStateOf(SharesTab.IncomingShares) }
    val nodeActionState by nodeOptionsActionViewModel.uiState.collectAsStateWithLifecycle()
    val selectionModeActionHandler = rememberMultiNodeActionHandler(
        navigationHandler = navigationHandler,
        viewModel = nodeOptionsActionViewModel,
        megaNavigator = megaNavigator
    )
    val incomingSharesUiState by incomingSharesViewModel.uiState.collectAsStateWithLifecycle()
    val outgoingSharesUiState by outgoingSharesViewModel.uiState.collectAsStateWithLifecycle()
    val linksUiState by linksViewModel.uiState.collectAsStateWithLifecycle()
    val incomingSelection = rememberNodeSelection(items = incomingSharesUiState.items)
    val outgoingSelection = rememberNodeSelection(items = outgoingSharesUiState.items)
    val linksSelection = rememberNodeSelection(items = linksUiState.items)

    // Sort modal
    val sortBottomSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var showSortBottomSheet by rememberSaveable { mutableStateOf(false) }

    val (isInSelectionMode, selectedItemsCount) = when (selectedTab) {
        SharesTab.IncomingShares -> incomingSelection.isInSelectionMode to incomingSelection.selectedCount
        SharesTab.OutgoingShares -> outgoingSelection.isInSelectionMode to outgoingSelection.selectedCount
        SharesTab.Links -> linksSelection.isInSelectionMode to linksSelection.selectedCount
    }

    val activeSelection = when (selectedTab) {
        SharesTab.IncomingShares -> incomingSelection
        SharesTab.OutgoingShares -> outgoingSelection
        SharesTab.Links -> linksSelection
    }

    val isAllItemsSelected = when (selectedTab) {
        SharesTab.IncomingShares -> incomingSelection.isAllSelected
        SharesTab.OutgoingShares -> outgoingSelection.isAllSelected
        SharesTab.Links -> linksSelection.isAllSelected
    }

    fun deselectAllItems() {
        when (selectedTab) {
            SharesTab.IncomingShares -> incomingSelection.deselectAll()
            SharesTab.OutgoingShares -> outgoingSelection.deselectAll()
            SharesTab.Links -> linksSelection.deselectAll()
        }
    }

    fun selectAllItems() {
        when (selectedTab) {
            SharesTab.IncomingShares -> incomingSelection.selectAll()
            SharesTab.OutgoingShares -> outgoingSelection.selectAll()
            SharesTab.Links -> linksSelection.selectAll()
        }
    }

    fun getSelectedNodes() = if (isInSelectionMode) {
        when (selectedTab) {
            SharesTab.IncomingShares -> incomingSelection.selectedNodes
            SharesTab.OutgoingShares -> outgoingSelection.selectedNodes
            SharesTab.Links -> linksSelection.selectedNodes
        }
    } else {
        emptyList()
    }

    BackHandler(enabled = isInSelectionMode) {
        deselectAllItems()
    }

    LaunchedOnceEffect {
        Analytics.tracker.trackEvent(SharesScreenEvent)
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
        topBar = {
            TopBarWithNoConnectionPrompt(isOfflineMode = incomingSharesUiState.isOfflineMode) {
                if (isInSelectionMode) {
                    NodeSelectionModeAppBar(
                        modifier = Modifier.testTag(SHARES_SELECTION_MODE_APP_BAR_TAG),
                        count = selectedItemsCount,
                        isAllSelected = isAllItemsSelected,
                        isSelecting = false,
                        onSelectAllClicked = {
                            selectAllItems()
                        },
                        onCancelSelectionClicked = {
                            deselectAllItems()
                        }
                    )
                } else {
                    MegaTopAppBar(
                        modifier = Modifier.testTag(SHARES_MAIN_APP_BAR_TAG),
                        navigationType = if (isMainNavBarRoot(SharesNavKey::class)) {
                            AppBarNavigationType.None
                        } else {
                            AppBarNavigationType.Back {
                                navigationHandler.back()
                            }
                        },
                        title = stringResource(sharedR.string.video_section_videos_location_option_shared_items),
                        trailingIcons = {
                            TransfersToolbarWidget {
                                navigationHandler.navigate(TransfersNavKey())
                            }
                        },
                        actions = buildList {
                            add(
                                MenuActionWithClick(CommonMenuAction.Search) {
                                    navigationHandler.navigate(
                                        SearchNavKey(
                                            parentHandle = -1L,
                                            nodeSourceType = selectedTab.toNodeSourceType()
                                        )
                                    )
                                }
                            )
                        },
                    )
                }
            }
        },
        bottomBar = {
            @SuppressLint("ComposeViewModelForwarding")
            NodeSelectionModeBottomBar(
                modifier = Modifier.testTag(SHARES_SELECTION_MODE_BOTTOM_BAR_TAG),
                availableActions = nodeActionState.availableActions,
                visibleActions = nodeActionState.visibleActions,
                visible = nodeActionState.visibleActions.isNotEmpty() && isInSelectionMode,
                multiNodeActionHandler = selectionModeActionHandler,
                selectedNodes = getSelectedNodes(),
                isSelecting = false,
            )
        },
    ) { paddingValues ->
        MegaCollapsibleTabRow(
            modifier = Modifier
                .fillMaxSize()
                .testTag(SHARES_TAB_ROW_TAG),
            contentPadding = paddingValues.excludingBottomPadding(),
            beyondViewportPageCount = 1,
            hideTabs = isInSelectionMode,
            pagerScrollEnabled = !isInSelectionMode,
            cells = {
                addTextTabWithScrollableContent(
                    tabItem = TabItems(
                        title = stringResource(sharedR.string.shares_screen_incoming_shares_tab_title),
                        testTag = SHARES_INCOMING_TAB_TAG
                    ),
                ) { isActive, modifier ->
                    IncomingSharesContent(
                        modifier = modifier,
                        uiState = incomingSharesUiState,
                        navigationHandler = navigationHandler,
                        onAction = incomingSharesViewModel::processAction,
                        onShowNodeOptions = { nodeId ->
                            navigationHandler.navigate(
                                NodeOptionsBottomSheetNavKey(
                                    nodeHandle = nodeId.longValue,
                                    nodeSourceType = NodeSourceType.INCOMING_SHARES,
                                    partiallyExpand = false
                                )
                            )
                        },
                        onSortOrderClick = { showSortBottomSheet = true },
                        selection = incomingSelection,
                        isActive = isActive,
                        contentPadding = PaddingValues(
                            bottom = paddingValues.calculateBottomPadding()
                        ),
                    )
                }
                addTextTabWithScrollableContent(
                    tabItem = TabItems(
                        title = stringResource(sharedR.string.shares_screen_outgoing_shares_tab_title),
                        testTag = SHARES_OUTGOING_TAB_TAG
                    ),
                ) { isActive, modifier ->
                    OutgoingSharesContent(
                        modifier = modifier,
                        uiState = outgoingSharesUiState,
                        navigationHandler = navigationHandler,
                        onAction = outgoingSharesViewModel::processAction,
                        onShowNodeOptions = { nodeId ->
                            navigationHandler.navigate(
                                NodeOptionsBottomSheetNavKey(
                                    nodeHandle = nodeId.longValue,
                                    nodeSourceType = NodeSourceType.OUTGOING_SHARES
                                )
                            )
                        },
                        onSortOrderClick = { showSortBottomSheet = true },
                        selection = outgoingSelection,
                        isActive = isActive,
                        contentPadding = PaddingValues(
                            bottom = paddingValues.calculateBottomPadding()
                        ),
                    )
                }
                addTextTabWithScrollableContent(
                    tabItem = TabItems(
                        title = stringResource(sharedR.string.shares_screen_links_shares_tab_title),
                        testTag = SHARES_LINKS_TAB_TAG
                    ),
                ) { isActive, modifier ->
                    LinksContent(
                        modifier = modifier,
                        uiState = linksUiState,
                        navigationHandler = navigationHandler,
                        onAction = linksViewModel::processAction,
                        onShowNodeOptions = { nodeId ->
                            navigationHandler.navigate(
                                NodeOptionsBottomSheetNavKey(
                                    nodeHandle = nodeId.longValue,
                                    nodeSourceType = NodeSourceType.LINKS
                                )
                            )
                        },
                        onSortOrderClick = { showSortBottomSheet = true },
                        selection = linksSelection,
                        isActive = isActive,
                        onTransfer = onTransfer,
                        contentPadding = PaddingValues(
                            bottom = paddingValues.calculateBottomPadding()
                        ),
                    )
                }
            },
            initialSelectedIndex = SharesTab.IncomingShares.ordinal,
            onTabSelected = {
                selectedTab = SharesTab.fromOrdinal(it)
                true
            }
        )
    }

    NodeSelectionActionsEffect(
        selection = activeSelection,
        nodeSourceType = selectedTab.toNodeSourceType(),
        uiState = nodeActionState,
        onIntent = nodeOptionsActionViewModel::processIntent,
    )

    if (showSortBottomSheet) {
        val selectedSortConfiguration = when (selectedTab) {
            SharesTab.IncomingShares -> incomingSharesUiState.selectedSortConfiguration
            SharesTab.OutgoingShares -> outgoingSharesUiState.selectedSortConfiguration
            SharesTab.Links -> linksUiState.selectedSortConfiguration
        }
        val sortOptions = when (selectedTab) {
            SharesTab.IncomingShares -> incomingSharesUiState.sortOptions
            SharesTab.OutgoingShares -> outgoingSharesUiState.sortOptions
            SharesTab.Links -> linksUiState.sortOptions
        }

        SortBottomSheet(
            title = stringResource(sharedR.string.action_sort_by_header),
            options = sortOptions,
            sheetState = sortBottomSheetState,
            selectedSort = SortBottomSheetResult(
                sortOptionItem = selectedSortConfiguration.sortOption,
                sortDirection = selectedSortConfiguration.sortDirection
            ),
            onSortOptionSelected = { result ->
                result?.let {
                    val sortConfig = NodeSortConfiguration(
                        sortOption = it.sortOptionItem,
                        sortDirection = it.sortDirection
                    )
                    when (selectedTab) {
                        SharesTab.IncomingShares -> incomingSharesViewModel.setSortOrder(sortConfig)
                        SharesTab.OutgoingShares -> outgoingSharesViewModel.setSortOrder(sortConfig)
                        SharesTab.Links -> linksViewModel.setSortOrder(sortConfig)
                    }
                    showSortBottomSheet = false
                }
            },
            onDismissRequest = {
                showSortBottomSheet = false
            }
        )
    }
}

/**
 * Enum representing the different tabs in the Shares screen
 */
private enum class SharesTab {
    IncomingShares,
    OutgoingShares,
    Links;

    /**
     * Converts the tab to its corresponding NodeSourceType
     */
    fun toNodeSourceType(): NodeSourceType = when (this) {
        IncomingShares -> NodeSourceType.INCOMING_SHARES
        OutgoingShares -> NodeSourceType.OUTGOING_SHARES
        Links -> NodeSourceType.LINKS
    }

    companion object {
        /**
         * Gets the SharesTab from by its ordinal value
         */
        fun fromOrdinal(ordinal: Int) = entries.getOrNull(ordinal) ?: IncomingShares
    }
}

internal const val SHARES_MAIN_APP_BAR_TAG = "shares_screen:main_app_bar"
internal const val SHARES_SELECTION_MODE_APP_BAR_TAG = "shares_screen:selection_mode_app_bar"
internal const val SHARES_SELECTION_MODE_BOTTOM_BAR_TAG =
    "shares_screen:selection_mode_bottom_bar"
internal const val SHARES_TAB_ROW_TAG = "shares_screen:tab_row"
internal const val SHARES_INCOMING_TAB_TAG = "shares_screen:incoming_tab"
internal const val SHARES_OUTGOING_TAB_TAG = "shares_screen:outgoing_tab"
internal const val SHARES_LINKS_TAB_TAG = "shares_screen:links_tab"
