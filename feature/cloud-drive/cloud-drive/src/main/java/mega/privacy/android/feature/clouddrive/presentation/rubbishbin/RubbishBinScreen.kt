package mega.privacy.android.feature.clouddrive.presentation.rubbishbin

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.android.core.ui.modifiers.applyScrollToHideBehavior
import mega.android.core.ui.modifiers.calculateSafeBottomPadding
import mega.android.core.ui.modifiers.excludingBottomPadding
import mega.privacy.android.core.nodecomponents.action.HandleNodeAction3
import mega.privacy.android.core.nodecomponents.action.MultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.core.nodecomponents.action.rememberMultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionActionsEffect
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionModeBottomBar
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.clouddrive.presentation.clouddrive.view.TopBarWithNoConnectionPrompt
import mega.privacy.android.feature.clouddrive.presentation.rubbishbin.model.NewRubbishBinUiState
import mega.privacy.android.feature.clouddrive.presentation.rubbishbin.model.RubbishBinAction
import mega.privacy.android.feature.clouddrive.presentation.rubbishbin.view.ClearRubbishBinDialog
import mega.privacy.android.feature.clouddrive.presentation.rubbishbin.view.RubbishBinAppBarAction
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.state.isMainNavBarRoot
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.RubbishBinNavKey
import mega.privacy.android.navigation.destination.SearchNavKey
import mega.privacy.android.navigation.extensions.rememberMegaNavigator
import mega.privacy.android.shared.account.overquota.OverQuotaStatusViewModel
import mega.privacy.android.shared.account.overquota.model.OverQuotaIssue
import mega.privacy.android.shared.account.overquota.view.OverQuotaErrorBanner
import mega.privacy.android.shared.account.overquota.view.OverQuotaWarningBanner
import mega.privacy.android.shared.nodes.components.NodeSelectionModeAppBar
import mega.privacy.android.shared.nodes.components.NodeSkeletons
import mega.privacy.android.shared.nodes.components.NodesView
import mega.privacy.android.shared.nodes.components.NodesViewSkeleton
import mega.privacy.android.shared.nodes.components.ScrollToHideNodeHeaderItem
import mega.privacy.android.shared.nodes.components.SortBottomSheet
import mega.privacy.android.shared.nodes.components.SortBottomSheetResult
import mega.privacy.android.shared.nodes.components.rememberDynamicSpanCount
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.selection.rememberNodeSelection
import mega.privacy.android.shared.resources.R as sharedR

/**
 * M3 Compose Screen for Rubbish Bin.
 * Uses the new NodeViews implementation from core.nodecomponents
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RubbishBinScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
    uiState: NewRubbishBinUiState,
    onAction: (RubbishBinAction) -> Unit,
    nodeOptionsActionViewModel: NodeOptionsActionViewModel =
        hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
            creationCallback = { it.create(NodeSourceType.RUBBISH_BIN) }
        ),
    overQuotaStatusViewModel: OverQuotaStatusViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val megaNavigator = rememberMegaNavigator()
    val onBackPressedDispatcher =
        LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val overQuotaUiState by overQuotaStatusViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackBarHostState.current
    val coroutineScope = rememberCoroutineScope()
    val multiNodeActionHandler: MultiNodeActionHandler = rememberMultiNodeActionHandler(
        viewModel = nodeOptionsActionViewModel,
        navigationHandler = navigationHandler
    )
    val nodeActionState by nodeOptionsActionViewModel.uiState.collectAsStateWithLifecycle()

    var showClearRubbishBinDialog by rememberSaveable { mutableStateOf(false) }
    val sortBottomSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var showSortBottomSheet by rememberSaveable { mutableStateOf(false) }
    var selectedFile: TypedFileNode? by remember { mutableStateOf(null) }

    val spanCount = rememberDynamicSpanCount(
        isListView = uiState.currentViewType == ViewType.LIST
    )

    val selection = rememberNodeSelection(
        items = uiState.items,
        loadingState = uiState.nodesLoadingState,
    )
    NodeSelectionActionsEffect(
        selection = selection,
        nodeSourceType = NodeSourceType.RUBBISH_BIN,
        uiState = nodeActionState,
        onIntent = nodeOptionsActionViewModel::processIntent,
    )

    BackHandler(enabled = selection.isInSelectionMode) {
        selection.deselectAll()
    }

    EventEffect(
        event = uiState.messageEvent,
        onConsumed = { onAction(RubbishBinAction.MessageShown) }
    ) { message ->
        coroutineScope.launch {
            snackbarHostState?.showSnackbar(message.get(context))
        }
    }

    val isRootDirectory = uiState.parentFolderId == null

    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true }
            .navigationBarsPadding(),
        topBar = {
            TopBarWithNoConnectionPrompt(isOfflineMode = uiState.isOfflineMode) {
                if (selection.isInSelectionMode) {
                    NodeSelectionModeAppBar(
                        selection = selection,
                        modifier = Modifier.testTag(RUBBISH_BIN_SELECTION_MODE_APP_BAR_TAG),
                    )
                } else {
                    MegaTopAppBar(
                        modifier = Modifier.testTag(RUBBISH_BIN_MAIN_APP_BAR_TAG),
                        navigationType = if (isRootDirectory && isMainNavBarRoot(RubbishBinNavKey::class)) {
                            AppBarNavigationType.None
                        } else {
                            AppBarNavigationType.Back(
                                onNavigationIconClicked = {
                                    onBackPressedDispatcher?.onBackPressed()
                                }
                            )
                        },
                        title = uiState.title.text,
                        maxActionsToShow = if (isRootDirectory) 1 else 2,
                        actions = if (uiState.items.isNotEmpty()) {
                            buildList {
                                add(MenuActionWithClick(RubbishBinAppBarAction.Search) {
                                    val searchNavKey = SearchNavKey(
                                        parentHandle = uiState.currentFolderId.longValue,
                                        nodeSourceType = NodeSourceType.RUBBISH_BIN
                                    )
                                    navigationHandler.navigate(searchNavKey)
                                })
                                if (isRootDirectory) {
                                    // Emptying the rubbish bin needs the server, so the action
                                    // is not offered without a connection.
                                    if (!uiState.isOfflineMode) {
                                        add(
                                            MenuActionWithClick(RubbishBinAppBarAction.Empty) {
                                                showClearRubbishBinDialog = true
                                            },
                                        )
                                    }
                                } else {
                                    add(
                                        MenuActionWithClick(RubbishBinAppBarAction.More) {
                                            navigationHandler.navigate(
                                                NodeOptionsBottomSheetNavKey(
                                                    nodeHandle = uiState.currentFolderId.longValue,
                                                    nodeSourceType = NodeSourceType.RUBBISH_BIN,
                                                    partiallyExpand = false
                                                )
                                            )
                                        },
                                    )
                                }
                            }
                        } else emptyList(),
                    )
                }
            }
        },
        bottomBar = {
            @SuppressLint("ComposeViewModelForwarding")
            NodeSelectionModeBottomBar(
                modifier = Modifier.testTag(RUBBISH_BIN_SELECTION_MODE_BOTTOM_BAR_TAG),
                availableActions = nodeActionState.availableActions,
                visibleActions = nodeActionState.visibleActions,
                visible = nodeActionState.visibleActions.isNotEmpty() && selection.isInSelectionMode,
                multiNodeActionHandler = multiNodeActionHandler,
                isSelecting = selection.isSelecting,
                selectedNodes = selection.selectedNodes,
            )
        },
    ) { innerPadding ->
        val showOverQuotaWarning =
            overQuotaUiState.overQuotaStatus.severity is OverQuotaIssue.Severity.Warning && overQuotaUiState.shouldShowWarning
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.excludingBottomPadding())
        ) {
            OverQuotaErrorBanner(
                overQuotaStatus = overQuotaUiState.overQuotaStatus,
                onUpgradeClicked = {
                    megaNavigator.openUpgradeAccount(context)
                },
            )
            when {
                // The rubbish bin folder cannot be resolved without a connection, so the screen
                // settles on its empty layout instead of a skeleton that never resolves.
                uiState.items.isEmpty() && (uiState.isOfflineMode
                        || uiState.nodesLoadingState == NodesLoadingState.FullyLoaded) -> {
                    EmptyStateView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(NODES_EMPTY_VIEW_VISIBLE),
                        imagePainter = painterResource(
                            if (isRootDirectory) {
                                iconPackR.drawable.ic_empty_trash_glass
                            } else {
                                iconPackR.drawable.ic_empty_folder_glass
                            }
                        ),
                        title = stringResource(
                            if (isRootDirectory) {
                                sharedR.string.annotated_empty_rubbish_bin_menu
                            } else {
                                sharedR.string.annotated_empty_folder
                            }
                        )
                    )
                }

                uiState.isLoading -> {
                    NodesViewSkeleton(
                        isListView = uiState.currentViewType == ViewType.LIST,
                        spanCount = spanCount,
                        delay = NodeSkeletons.defaultDelay,
                    )
                }

                else -> {
                    if (showOverQuotaWarning) {
                        OverQuotaWarningBanner(
                            overQuotaUiState.overQuotaStatus,
                            onDismissed = { overQuotaStatusViewModel.dismissWarning() },
                            onUpgradeClicked = { megaNavigator.openUpgradeAccount(context) },
                            modifier = Modifier.applyScrollToHideBehavior(),
                        )
                    }

                    ScrollToHideNodeHeaderItem(
                        onSortOrderClick = { showSortBottomSheet = true },
                        onChangeViewTypeClick = { onAction(RubbishBinAction.ChangeViewTypeClicked) },
                        sortConfiguration = uiState.sortConfiguration,
                        isListView = uiState.currentViewType == ViewType.LIST,
                    )

                    NodesView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        items = uiState.items,
                        listContentPadding = PaddingValues(
                            bottom = innerPadding.calculateSafeBottomPadding()
                        ),
                        onMenuClicked = { node ->
                            navigationHandler.navigate(
                                NodeOptionsBottomSheetNavKey(
                                    nodeHandle = node.id.longValue,
                                    nodeSourceType = NodeSourceType.RUBBISH_BIN,
                                    partiallyExpand = false
                                )
                            )
                        },
                        onItemClicked = { node ->
                            if (selection.isInSelectionMode) {
                                selection.toggle(node.id)
                            } else if (node is TypedFileNode) {
                                selectedFile = node
                            } else if (node is TypedFolderNode) {
                                navigationHandler.navigate(
                                    CloudDriveNavKey(
                                        nodeHandle = node.id.longValue,
                                        nodeSourceType = NodeSourceType.RUBBISH_BIN
                                    )
                                )
                            }
                        },
                        onLongClicked = { selection.toggle(it.id) },
                        sortConfiguration = uiState.sortConfiguration,
                        isListView = uiState.currentViewType == ViewType.LIST,
                        showSortOrder = false,
                        showChangeViewType = false,
                        spanCount = spanCount,
                        nodeSelectionState = selection.state,
                    )
                }
            }
        }
    }

    selectedFile?.let { fileNode ->
        HandleNodeAction3(
            typedFileNode = fileNode,
            nodeSourceData = NodeSourceData.Default(NodeSourceType.RUBBISH_BIN),
            sortOrder = uiState.sortOrder,
            snackBarHostState = snackbarHostState,
            onActionHandled = { selectedFile = null },
            onDownloadEvent = onTransfer,
            coroutineScope = coroutineScope,
            onNavigate = navigationHandler::navigate,
        )
    }

    // Show clear rubbish bin confirmation dialog
    if (showClearRubbishBinDialog) {
        ClearRubbishBinDialog(
            onDismiss = { showClearRubbishBinDialog = false },
            onClearRubbishBin = { onAction(RubbishBinAction.ClearRubbishBinClicked) }
        )
    }

    // Show sort bottom sheet
    if (showSortBottomSheet) {
        SortBottomSheet(
            title = stringResource(sharedR.string.action_sort_by_header),
            options = uiState.sortOptions,
            sheetState = sortBottomSheetState,
            selectedSort = SortBottomSheetResult(
                sortOptionItem = uiState.sortConfiguration.sortOption,
                sortDirection = uiState.sortConfiguration.sortDirection
            ),
            onDismissRequest = {
                showSortBottomSheet = false
            },
            onSortOptionSelected = { result ->
                result?.let {
                    onAction(
                        RubbishBinAction.SetSortOrder(
                            NodeSortConfiguration(
                                sortOption = it.sortOptionItem,
                                sortDirection = it.sortDirection
                            )
                        )
                    )
                    showSortBottomSheet = false
                }
            },
        )
    }
}

/**
 * Test tag for empty view in nodes screen
 */
const val NODES_EMPTY_VIEW_VISIBLE = "rubbish_bin_screen:empty_view"

internal const val RUBBISH_BIN_MAIN_APP_BAR_TAG = "rubbish_bin_screen:main_app_bar"
internal const val RUBBISH_BIN_SELECTION_MODE_APP_BAR_TAG =
    "rubbish_bin_screen:selection_mode_app_bar"
internal const val RUBBISH_BIN_SELECTION_MODE_BOTTOM_BAR_TAG =
    "rubbish_bin_screen:selection_mode_bottom_bar"
