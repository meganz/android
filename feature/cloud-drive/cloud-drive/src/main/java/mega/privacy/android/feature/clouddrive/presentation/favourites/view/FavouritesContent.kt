package mega.privacy.android.feature.clouddrive.presentation.favourites.view

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.text.SpannableText
import mega.android.core.ui.modifiers.calculateSafeBottomPadding
import mega.android.core.ui.modifiers.excludingBottomPadding
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.nodecomponents.action.HandleNodeAction3
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.clouddrive.presentation.favourites.model.FavouritesAction
import mega.privacy.android.feature.clouddrive.presentation.favourites.model.FavouritesAction.ChangeViewTypeClicked
import mega.privacy.android.feature.clouddrive.presentation.favourites.model.FavouritesUiState
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.shared.nodes.components.NodeSkeletons
import mega.privacy.android.shared.nodes.components.NodesView
import mega.privacy.android.shared.nodes.components.NodesViewSkeleton
import mega.privacy.android.shared.nodes.components.ScrollToHideNodeHeaderItem
import mega.privacy.android.shared.nodes.components.SortBottomSheet
import mega.privacy.android.shared.nodes.components.SortBottomSheetResult
import mega.privacy.android.shared.nodes.components.rememberDynamicSpanCount
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.selection.NodeSelection
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.ViewModeButtonPressedEvent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FavouritesContent(
    navigationHandler: NavigationHandler,
    uiState: FavouritesUiState,
    onAction: (FavouritesAction) -> Unit,
    onTransfer: (TransferTriggerEvent) -> Unit,
    onSortNodes: (NodeSortConfiguration) -> Unit,
    showNodeOptionsBottomSheet: (NodeOptionsBottomSheetNavKey) -> Unit,
    selection: NodeSelection<TypedNode>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp, 0.dp),
    listState: LazyListState = rememberLazyListState(),
    gridState: LazyGridState = rememberLazyGridState(),
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = LocalSnackBarHostState.current
    val isListView = uiState.currentViewType == ViewType.LIST
    val spanCount = rememberDynamicSpanCount(isListView = isListView)
    val sortBottomSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var showSortBottomSheet by rememberSaveable { mutableStateOf(false) }
    var selectedFile: TypedFileNode? by remember { mutableStateOf(null) }

    Column(
        modifier = modifier
            .padding(contentPadding.excludingBottomPadding())
    ) {
        when {
            uiState.isLoading -> {
                NodesViewSkeleton(
                    isListView = isListView,
                    spanCount = spanCount,
                    delay = NodeSkeletons.defaultDelay,
                )
            }

            uiState.isEmpty -> {
                EmptyStateView(
                    imagePainter = painterResource(id = iconPackR.drawable.ic_hearts_glass),
                    title = stringResource(id = sharedR.string.homepage_favourites_empty_hint),
                    description = SpannableText(stringResource(sharedR.string.favourites_empty_screen_description)),
                )
            }

            else -> {
                ScrollToHideNodeHeaderItem(
                    onSortOrderClick = { showSortBottomSheet = true },
                    onChangeViewTypeClick = {
                        Analytics.tracker.trackEvent(ViewModeButtonPressedEvent)
                        onAction(ChangeViewTypeClicked)
                    },
                    sortConfiguration = uiState.selectedSortConfiguration,
                    isListView = isListView,
                )

                NodesView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    listContentPadding = PaddingValues(
                        bottom = contentPadding.calculateSafeBottomPadding(),
                    ),
                    listState = listState,
                    gridState = gridState,
                    spanCount = spanCount,
                    items = uiState.items,
                    isNextPageLoading = false,
                    onMenuClicked = {
                        showNodeOptionsBottomSheet(
                            NodeOptionsBottomSheetNavKey(
                                nodeHandle = it.id.longValue,
                                nodeSourceType = NodeSourceType.FAVOURITES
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
                                    nodeName = node.name
                                )
                            )
                        }
                    },
                    onLongClicked = { selection.toggle(it.id) },
                    sortConfiguration = uiState.selectedSortConfiguration,
                    isListView = isListView,
                    showSortOrder = false,
                    showChangeViewType = false,
                    nodeSelectionState = selection.state,
                )
            }
        }

        selectedFile?.let { fileNode ->
            HandleNodeAction3(
                typedFileNode = fileNode,
                snackBarHostState = snackbarHostState,
                onNavigate = navigationHandler::navigate,
                coroutineScope = coroutineScope,
                onActionHandled = { selectedFile = null },
                nodeSourceData = NodeSourceData.Default(NodeSourceType.FAVOURITES),
                onDownloadEvent = onTransfer,
                sortOrder = uiState.selectedSortOrder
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
                        onSortNodes(
                            NodeSortConfiguration(
                                sortOption = it.sortOptionItem,
                                sortDirection = it.sortDirection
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
}
