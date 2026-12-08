package mega.privacy.android.feature.clouddrive.presentation.search

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.android.core.ui.modifiers.calculateSafeBottomPadding
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.nodecomponents.action.HandleNodeAction3
import mega.privacy.android.core.nodecomponents.action.MultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.core.nodecomponents.action.rememberMultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionActionsEffect
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionModeBottomBar
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.clouddrive.presentation.search.model.SearchFilterType
import mega.privacy.android.shared.search.presentation.model.SearchShellState
import mega.privacy.android.feature.clouddrive.presentation.search.model.SearchUiAction
import mega.privacy.android.feature.clouddrive.presentation.search.model.filterOptionsFor
import mega.privacy.android.feature.clouddrive.presentation.search.model.SearchUiState
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.state.LocalMiniAudioPlayer
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.FolderLinkNavKey
import mega.privacy.android.navigation.extensions.rememberMegaNavigator
import mega.privacy.android.shared.nodes.components.NodeSelectionModeAppBar
import mega.privacy.android.shared.nodes.components.NodesView
import mega.privacy.android.shared.nodes.components.NodesViewSkeleton
import mega.privacy.android.shared.nodes.components.ScrollToHideNodeHeaderItem
import mega.privacy.android.shared.nodes.components.SortBottomSheet
import mega.privacy.android.shared.nodes.components.SortBottomSheetResult
import mega.privacy.android.shared.nodes.components.rememberDynamicSpanCount
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.selection.rememberNodeSelection
import mega.privacy.android.shared.nodes.selection.rememberPagedNodeSelection
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.search.presentation.SearchShellScaffold
import mega.privacy.android.shared.search.presentation.model.SearchEmptyContent
import mega.privacy.mobile.analytics.event.SearchDateAddedDropdownChipPressedEvent
import mega.privacy.mobile.analytics.event.SearchFileTypeDropdownChipPressedEvent
import mega.privacy.mobile.analytics.event.SearchLastModifiedDropdownChipPressedEvent
import mega.privacy.mobile.analytics.event.SearchTagChipPressedEvent
import mega.privacy.mobile.analytics.event.SearchTagFilterRemovedEvent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
    nodeOptionsActionViewModel: NodeOptionsActionViewModel,
    uiState: SearchUiState,
    shellState: SearchShellState,
    onAction: (SearchUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nodeActionState by nodeOptionsActionViewModel.uiState.collectAsStateWithLifecycle()
    val megaNavigator = rememberMegaNavigator()
    val selectionModeActionHandler = rememberMultiNodeActionHandler(
        navigationHandler = navigationHandler,
        viewModel = nodeOptionsActionViewModel,
        megaNavigator = megaNavigator,
    )
    // A paged search selects the loaded rows only, and prunes the selection after a re-read
    val selection = if (uiState.isPaged) {
        rememberPagedNodeSelection(
            items = uiState.items,
            reconcileVersion = uiState.reconcileVersion,
        )
    } else {
        rememberNodeSelection(
            items = uiState.items,
            loadingState = uiState.nodesLoadingState,
        )
    }
    NodeSelectionActionsEffect(
        selection = selection,
        nodeSourceType = uiState.nodeSourceType,
        uiState = nodeActionState,
        onIntent = nodeOptionsActionViewModel::processIntent,
    )
    BackHandler(enabled = selection.isInSelectionMode) {
        selection.deselectAll()
    }
    val isListView = uiState.currentViewType == ViewType.LIST
    val spanCount = rememberDynamicSpanCount(isListView = isListView)
    val snackbarHostState = LocalSnackBarHostState.current
    val sortBottomSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var showSortBottomSheet by rememberSaveable { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val localKeyboardController = LocalSoftwareKeyboardController.current
    var openedFileNode: TypedFileNode? by remember { mutableStateOf(null) }

    SearchShellScaffold(
        modifier = modifier,
        state = shellState,
        landingContent = SearchEmptyContent(
            title = LocalizedText.StringRes(sharedR.string.search_landing_title),
            description = LocalizedText.StringRes(sharedR.string.search_landing_subtitle),
            image = IconPackR.drawable.ic_search_02,
        ),
        emptyContent = SearchEmptyContent(
            title = LocalizedText.StringRes(sharedR.string.photos_search_empty_state_title),
            description = LocalizedText.StringRes(sharedR.string.photos_search_empty_state_description),
            image = IconPackR.drawable.ic_search_02,
        ),
        onSearchTextChange = { onAction(SearchUiAction.UpdateSearchText(it)) },
        onBack = navigationHandler::back,
        onRecentSearchSelected = { onAction(SearchUiAction.SelectRecentSearch(it)) },
        onClearRecentSearches = { onAction(SearchUiAction.ClearRecentSearches) },
        onTagSelected = {
            Analytics.tracker.trackEvent(SearchTagChipPressedEvent)
            selection.deselectAll()
            onAction(SearchUiAction.SelectTag(it))
        },
        onTagFilterCleared = {
            Analytics.tracker.trackEvent(SearchTagFilterRemovedEvent)
            selection.deselectAll()
            onAction(SearchUiAction.ClearTagFilter)
        },
        filterOptionsProvider = uiState::filterOptionsFor,
        onFilterChipClicked = { filterId -> trackFilterChipPressed(filterId) },
        onFilterOptionSelected = { filterId, optionId ->
            selection.deselectAll()
            onAction(SearchUiAction.SelectFilterOption(filterId, optionId))
        },
        topBarOverride = if (selection.isInSelectionMode) {
            { NodeSelectionModeAppBar(selection = selection) }
        } else null,
        bottomBar = {
            @SuppressLint("ComposeViewModelForwarding")
            SearchBottomBar(
                isInSelectionMode = selection.isInSelectionMode,
                availableActions = nodeActionState.availableActions,
                visibleActions = nodeActionState.visibleActions,
                multiNodeActionHandler = selectionModeActionHandler,
                selectedNodes = selection.selectedNodes,
                isSelecting = selection.isSelecting,
            )
        },
        loadingContent = {
            NodesViewSkeleton(
                isListView = isListView,
                spanCount = spanCount,
            )
        },
    ) { contentPadding ->
        ScrollToHideNodeHeaderItem(
            onSortOrderClick = { showSortBottomSheet = true },
            onChangeViewTypeClick = {
                onAction(SearchUiAction.ChangeViewTypeClicked)
            },
            sortConfiguration = uiState.selectedSortConfiguration,
            isListView = isListView,
        )

        NodesView(
            modifier = Modifier.fillMaxWidth(),
            listContentPadding = PaddingValues(
                bottom = contentPadding.calculateSafeBottomPadding()
            ),
            spanCount = spanCount,
            items = uiState.items,
            highlightText = uiState.searchedQuery,
            isNextPageLoading = uiState.isNextPageLoading,
            onRetryLoadMore = if (uiState.isNextPageFailed) {
                { onAction(SearchUiAction.RetryLoadClicked) }
            } else {
                null
            },
            onMenuClicked = { node ->
                localKeyboardController?.hide()
                navigationHandler.navigate(
                    NodeOptionsBottomSheetNavKey(
                        nodeHandle = node.id.longValue,
                        nodeSourceType = uiState.nodeSourceType
                    )
                )
            },
            onItemClicked = { node ->
                localKeyboardController?.hide()
                if (selection.isInSelectionMode) {
                    selection.toggle(node.id)
                } else if (node is TypedFileNode) {
                    openedFileNode = node
                } else if (node is TypedFolderNode) {
                    if (uiState.searchesPublicNodes) {
                        navigationHandler.navigate(
                            FolderLinkNavKey(
                                uriString = uiState.folderLinkUrl,
                                entryFolderHandle = node.id.longValue,
                            )
                        )
                    } else {
                        navigationHandler.navigate(
                            CloudDriveNavKey(
                                nodeHandle = node.id.longValue,
                                nodeName = node.name,
                                nodeSourceType = uiState.nodeSourceType
                            )
                        )
                    }
                }
            },
            onLongClicked = { selection.toggle(it.id) },
            sortConfiguration = uiState.selectedSortConfiguration,
            isListView = isListView,
            showSortOrder = false,
            showChangeViewType = false,
            nodeSelectionState = selection.state,
            onVisibleRangeChanged = if (uiState.isPaged) {
                { onAction(SearchUiAction.VisibleRangeChanged(it)) }
            } else {
                null
            },
        )
    }

    EventEffect(
        event = uiState.navigateBack,
        onConsumed = { onAction(SearchUiAction.NavigateBackEventConsumed) }
    ) {
        navigationHandler.back()
    }

    openedFileNode?.let { fileNode ->
        val isAudio = fileNode.type is AudioFileTypeInfo
        // A folder link resolves none of the handles below through the logged-in api, and the
        // audio player reads the rubbish bin source to pick the node options of a deleted file.
        val queuesSearchResults = isAudio &&
                !uiState.searchesPublicNodes &&
                uiState.nodeSourceType != NodeSourceType.RUBBISH_BIN
        HandleNodeAction3(
            typedFileNode = fileNode,
            snackBarHostState = snackbarHostState,
            coroutineScope = coroutineScope,
            onActionHandled = { openedFileNode = null },
            nodeSourceData = when {
                uiState.searchesPublicNodes ->
                    NodeSourceData.FolderLink(url = uiState.folderLinkUrl)
                queuesSearchResults -> NodeSourceData.Search(uiState.visibleAudioNodeIds)
                else -> NodeSourceData.Default(uiState.nodeSourceType)
            },
            onDownloadEvent = onTransfer,
            sortOrder = uiState.selectedSortOrder,
            isMediaQueueAvailable = !isAudio || queuesSearchResults,
            imageNodeIds = uiState.visibleMediaNodeIds,
            onNavigate = navigationHandler::navigate,
        )
    }

    if (showSortBottomSheet) {
        SortBottomSheet(
            title = stringResource(sharedR.string.action_sort_by_header),
            options = uiState.sortOptions,
            sheetState = sortBottomSheetState,
            selectedSort = SortBottomSheetResult(
                sortOptionItem = uiState.selectedSortConfiguration.sortOption,
                sortDirection = uiState.selectedSortConfiguration.sortDirection
            ),
            onSortOptionSelected = { result ->
                result?.let {
                    onAction(
                        SearchUiAction.SetSortOrder(
                            NodeSortConfiguration(
                                sortOption = it.sortOptionItem,
                                sortDirection = it.sortDirection
                            )
                        )
                    )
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
 * Bottom bar of the search screen: the mini audio player, above the selection mode actions.
 *
 * Takes no modifier and sets no width on purpose. The bar must measure 0x0 while both children
 * are absent, or the scaffold stops insetting the content by the navigation bar.
 */
@Composable
internal fun SearchBottomBar(
    isInSelectionMode: Boolean,
    availableActions: List<MenuActionWithIcon>,
    visibleActions: List<MenuActionWithIcon>,
    multiNodeActionHandler: MultiNodeActionHandler,
    selectedNodes: List<TypedNode>,
    isSelecting: Boolean,
) {
    Column {
        if (!isInSelectionMode) {
            // Nothing else sits below the bar here, so it reserves the navigation bar.
            LocalMiniAudioPlayer.current(Modifier.fillMaxWidth(), true)
        }
        NodeSelectionModeBottomBar(
            availableActions = availableActions,
            visibleActions = visibleActions,
            visible = visibleActions.isNotEmpty() && isInSelectionMode,
            multiNodeActionHandler = multiNodeActionHandler,
            selectedNodes = selectedNodes,
            isSelecting = isSelecting,
        )
    }
}

internal fun trackFilterChipPressed(filterId: String) {
    val event = when (runCatching { SearchFilterType.valueOf(filterId) }.getOrNull()) {
        SearchFilterType.TYPE -> SearchFileTypeDropdownChipPressedEvent
        SearchFilterType.LAST_MODIFIED -> SearchLastModifiedDropdownChipPressedEvent
        SearchFilterType.DATE_ADDED -> SearchDateAddedDropdownChipPressedEvent
        null -> return
    }
    Analytics.tracker.trackEvent(event)
}
