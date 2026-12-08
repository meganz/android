package mega.privacy.android.feature.zipbrowser.presentation.browser.view

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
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
import mega.android.core.ui.modifiers.calculateSafeBottomPadding
import mega.android.core.ui.modifiers.excludingBottomPadding
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserAction
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserListState
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFolderNode
import mega.privacy.android.shared.nodes.components.NodeSkeletons
import mega.privacy.android.shared.nodes.components.NodesView
import mega.privacy.android.shared.nodes.components.NodesViewSkeleton
import mega.privacy.android.shared.nodes.components.ScrollToHideNodeHeaderItem
import mega.privacy.android.shared.nodes.components.SortBottomSheet
import mega.privacy.android.shared.nodes.components.SortBottomSheetResult
import mega.privacy.android.shared.nodes.components.rememberDynamicSpanCount
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.selection.NodeSelection
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The listing of one archive folder, built on the same components the Cloud Drive list uses so the
 * rows, the sort control and the view switch behave identically.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ZipBrowserContent(
    listState: ZipBrowserListState,
    selection: NodeSelection<TypedNode>,
    onAction: (ZipBrowserAction) -> Unit,
    onOpenFolder: (ZipEntryTypedFolderNode) -> Unit,
    onOpenFile: (ZipEntryTypedFileNode) -> Unit,
    onEntryMenuClicked: (TypedNode) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val isListView = (listState as? ZipBrowserListState.Data)?.currentViewType != ViewType.GRID
    val spanCount = rememberDynamicSpanCount(isListView = isListView)
    val sortSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var showSortSheet by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.padding(contentPadding.excludingBottomPadding())) {
        when (listState) {
            is ZipBrowserListState.Loading -> NodesViewSkeleton(
                modifier = Modifier.testTag(ZIP_BROWSER_SKELETON_TAG),
                isListView = isListView,
                spanCount = spanCount,
                delay = NodeSkeletons.defaultDelay,
            )

            is ZipBrowserListState.Error -> ZipBrowserErrorView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(ZIP_BROWSER_ERROR_TAG),
                cause = listState.cause,
                archiveName = listState.archiveName,
                onRetry = { onAction(ZipBrowserAction.Retry) },
            )

            is ZipBrowserListState.Data -> if (listState.items.isEmpty()) {
                ZipBrowserEmptyView(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(ZIP_BROWSER_EMPTY_TAG),
                )
            } else {
                ZipEntryCountHeader(
                    modifier = Modifier.testTag(ZIP_BROWSER_ITEM_COUNT_TAG),
                    count = listState.itemCount,
                )

                ScrollToHideNodeHeaderItem(
                    onSortOrderClick = { showSortSheet = true },
                    onChangeViewTypeClick = {
                        onAction(
                            ZipBrowserAction.ChangeViewType(
                                if (isListView) ViewType.GRID else ViewType.LIST
                            )
                        )
                    },
                    sortConfiguration = listState.sortConfiguration,
                    isListView = isListView,
                )

                NodesView(
                    modifier = Modifier.fillMaxWidth(),
                    listContentPadding = PaddingValues(
                        bottom = contentPadding.calculateSafeBottomPadding()
                    ),
                    listState = rememberLazyListState(),
                    gridState = rememberLazyGridState(),
                    spanCount = spanCount,
                    items = listState.items,
                    onMenuClicked = onEntryMenuClicked,
                    onItemClicked = { node ->
                        if (selection.isInSelectionMode) {
                            selection.toggle(node.id)
                        } else {
                            when (node) {
                                is ZipEntryTypedFolderNode -> onOpenFolder(node)
                                is ZipEntryTypedFileNode -> onOpenFile(node)
                            }
                        }
                    },
                    onLongClicked = { selection.toggle(it.id) },
                    sortConfiguration = listState.sortConfiguration,
                    isListView = isListView,
                    showSortOrder = false,
                    showChangeViewType = false,
                    showLinkIcon = false,
                    nodeSelectionState = selection.state,
                )

                if (showSortSheet) {
                    SortBottomSheet(
                        title = stringResource(sharedR.string.action_sort_by_header),
                        options = SORT_OPTIONS,
                        sheetState = sortSheetState,
                        selectedSort = SortBottomSheetResult(
                            sortOptionItem = listState.sortConfiguration.sortOption,
                            sortDirection = listState.sortConfiguration.sortDirection,
                        ),
                        onSortOptionSelected = { result ->
                            result?.let {
                                onAction(
                                    ZipBrowserAction.SortChanged(
                                        NodeSortConfiguration(
                                            sortOption = it.sortOptionItem,
                                            sortDirection = it.sortDirection,
                                        )
                                    )
                                )
                                showSortSheet = false
                            }
                        },
                        onDismissRequest = { showSortSheet = false },
                    )
                }
            }
        }
    }
}

/**
 * An archive records only a name, a size and a modified time per entry, so the sort offers just the
 * three orders those support.
 */
private val SORT_OPTIONS = listOf(NodeSortOption.Name, NodeSortOption.Size, NodeSortOption.Modified)

internal const val ZIP_BROWSER_SKELETON_TAG = "zip_browser_content:skeleton"
internal const val ZIP_BROWSER_ERROR_TAG = "zip_browser_content:error"
internal const val ZIP_BROWSER_EMPTY_TAG = "zip_browser_content:empty"
internal const val ZIP_BROWSER_ITEM_COUNT_TAG = "zip_browser_content:item_count"
