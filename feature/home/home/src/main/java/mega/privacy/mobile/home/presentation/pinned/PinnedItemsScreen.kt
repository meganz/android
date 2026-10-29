package mega.privacy.mobile.home.presentation.pinned

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.GenericListItem
import mega.android.core.ui.components.surface.BoxSurface
import mega.android.core.ui.components.surface.ColumnSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.components.NodeHeaderItem
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.SortBottomSheet
import mega.privacy.android.shared.nodes.components.SortBottomSheetResult
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType
import mega.privacy.android.shared.nodes.components.previewdata.previewTypedFolderNode
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.home.presentation.home.widget.pinned.PinnedItemUiItem
import mega.privacy.mobile.home.presentation.home.widget.viewedlinks.view.ViewedLinkGridLoadingItem
import mega.privacy.mobile.home.presentation.home.widget.viewedlinks.view.ViewedLinkListLoadingItem

/**
 * Lists every file and folder pinned to Home, as a list or a grid, in the sort order the user
 * chose. The drag handle is shown in list mode under Custom order only, because that is the only
 * order the user can rearrange.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PinnedItemsScreen(
    uiState: PinnedItemsListUiState,
    onItemClicked: (PinnedItemUiItem) -> Unit,
    onSortOptionSelected: (NodeSortConfiguration) -> Unit,
    onChangeViewTypeClick: () -> Unit,
    onBack: () -> Unit,
) {
    val sortSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    val isListView = uiState.currentViewType == ViewType.LIST

    MegaScaffoldWithTopAppBarScrollBehavior(
        topBar = {
            MegaTopAppBar(
                title = stringResource(sharedR.string.home_widget_pinned_section_header),
                navigationType = AppBarNavigationType.Back(onBack),
            )
        },
    ) { paddingValues ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
        if (isListView) {
            PinnedItemsList(
                uiState = uiState,
                onSortOrderClick = { showSortSheet = true },
                onChangeViewTypeClick = onChangeViewTypeClick,
                onItemClicked = onItemClicked,
                modifier = modifier,
            )
        } else {
            PinnedItemsGrid(
                uiState = uiState,
                onSortOrderClick = { showSortSheet = true },
                onChangeViewTypeClick = onChangeViewTypeClick,
                onItemClicked = onItemClicked,
                modifier = modifier,
            )
        }
    }

    if (showSortSheet) {
        SortBottomSheet(
            title = stringResource(sharedR.string.action_sort_by_header),
            options = uiState.sortOptions,
            sheetState = sortSheetState,
            selectedSort = SortBottomSheetResult(
                sortOptionItem = uiState.sortConfiguration.sortOption,
                sortDirection = uiState.sortConfiguration.sortDirection,
            ),
            onDismissRequest = { showSortSheet = false },
            onSortOptionSelected = { result ->
                if (result != null) {
                    onSortOptionSelected(
                        NodeSortConfiguration(
                            sortOption = result.sortOptionItem,
                            sortDirection = result.sortDirection,
                        )
                    )
                }
                showSortSheet = false
            },
        )
    }
}

@Composable
private fun PinnedItemsList(
    uiState: PinnedItemsListUiState,
    onSortOrderClick: () -> Unit,
    onChangeViewTypeClick: () -> Unit,
    onItemClicked: (PinnedItemUiItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showDragHandle = uiState.sortConfiguration.sortOption == NodeSortOption.Custom
    LazyColumn(modifier = modifier) {
        item(key = SORT_HEADER_KEY) {
            NodeHeaderItem(
                onSortOrderClick = onSortOrderClick,
                onChangeViewTypeClick = onChangeViewTypeClick,
                sortConfiguration = uiState.sortConfiguration,
                isListView = true,
                showSortOrder = true,
                showChangeViewType = true,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (uiState.isLoading) {
            items(count = LOADING_PLACEHOLDER_COUNT) { ViewedLinkListLoadingItem() }
        } else {
            items(items = uiState.items, key = { it.nodeId.longValue }) { item ->
                PinnedItemRow(
                    item = item,
                    showDragHandle = showDragHandle,
                    onClick = { onItemClicked(item) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun PinnedItemsGrid(
    uiState: PinnedItemsListUiState,
    onSortOrderClick: () -> Unit,
    onChangeViewTypeClick: () -> Unit,
    onItemClicked: (PinnedItemUiItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = SORT_HEADER_KEY, span = { GridItemSpan(maxLineSpan) }) {
            NodeHeaderItem(
                onSortOrderClick = onSortOrderClick,
                onChangeViewTypeClick = onChangeViewTypeClick,
                sortConfiguration = uiState.sortConfiguration,
                isListView = false,
                showSortOrder = true,
                showChangeViewType = true,
            )
        }
        if (uiState.isLoading) {
            items(count = LOADING_PLACEHOLDER_COUNT) { ViewedLinkGridLoadingItem() }
        } else {
            items(items = uiState.items, key = { it.nodeId.longValue }) { item ->
                PinnedItemGridItem(item = item, onClick = { onItemClicked(item) })
            }
        }
    }
}

@Composable
private fun PinnedItemRow(
    item: PinnedItemUiItem,
    showDragHandle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GenericListItem(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (item.isAccessible) 1f else DISABLED_ALPHA)
            .testTag(PINNED_ITEMS_LIST_ITEM_TEST_TAG),
        leadingElement = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (showDragHandle) {
                    MegaIcon(
                        imageVector = IconPack.Small.Thin.Outline.QueueLine,
                        contentDescription = null,
                        tint = IconColor.Secondary,
                        modifier = Modifier
                            .size(16.dp)
                            .testTag(PINNED_ITEMS_DRAG_HANDLE_TEST_TAG),
                    )
                }
                NodeThumbnailView(
                    modifier = Modifier.size(32.dp),
                    layoutType = ThumbnailLayoutType.List,
                    data = item.thumbnailData(),
                    defaultImage = item.iconRes,
                    contentDescription = null,
                )
            }
        },
        title = {
            MegaText(
                text = item.node.name,
                overflow = TextOverflow.MiddleEllipsis,
                maxLines = 1,
                style = AppTheme.typography.bodyLarge,
            )
        },
        subtitle = {},
        onClickListener = { if (item.isAccessible) onClick() },
    )
}

@Composable
private fun PinnedItemGridItem(
    item: PinnedItemUiItem,
    onClick: () -> Unit,
) {
    ColumnSurface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isAccessible) 1f else DISABLED_ALPHA)
            .testTag(PINNED_ITEMS_GRID_ITEM_TEST_TAG)
            .clickable(enabled = item.isAccessible, onClick = onClick),
        surfaceColor = SurfaceColor.PageBackground,
    ) {
        BoxSurface(
            surfaceColor = SurfaceColor.Surface1,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(5f / 4f)
                .clip(RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            NodeThumbnailView(
                modifier = Modifier.align(Alignment.Center),
                layoutType = ThumbnailLayoutType.Grid,
                data = item.thumbnailData(),
                defaultImage = item.iconRes,
                contentDescription = item.node.name,
                contentScale = ContentScale.Crop,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .defaultMinSize(minHeight = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MegaText(
                text = item.node.name,
                textColor = TextColor.Primary,
                style = AppTheme.typography.bodySmall,
                overflow = TextOverflow.MiddleEllipsis,
                maxLines = 2,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// Folders have no thumbnail, so only files ask the SDK for one.
private fun PinnedItemUiItem.thumbnailData() =
    if (node is TypedFileNode) ThumbnailRequest(nodeId) else null

private const val DISABLED_ALPHA = 0.38f
private const val LOADING_PLACEHOLDER_COUNT = 6
private const val SORT_HEADER_KEY = "pinned_items:sort_header"

internal const val PINNED_ITEMS_LIST_ITEM_TEST_TAG = "pinned_items:list_item"
internal const val PINNED_ITEMS_GRID_ITEM_TEST_TAG = "pinned_items:grid_item"
internal const val PINNED_ITEMS_DRAG_HANDLE_TEST_TAG = "pinned_items:drag_handle"

@CombinedThemePreviews
@Composable
private fun PinnedItemsScreenPreview() {
    AndroidThemeForPreviews {
        PinnedItemsScreen(
            uiState = PinnedItemsListUiState(
                items = listOf(
                    PinnedItemUiItem(
                        nodeId = NodeId(1L),
                        node = previewTypedFolderNode(id = 1L, name = "Clients"),
                        iconRes = IconPackR.drawable.ic_folder_medium_solid,
                        isAccessible = true,
                    ),
                    PinnedItemUiItem(
                        nodeId = NodeId(2L),
                        node = previewTypedFolderNode(id = 2L, name = "Billing Invoices"),
                        iconRes = IconPackR.drawable.ic_folder_medium_solid,
                        isAccessible = true,
                    ),
                ),
                sortConfiguration = NodeSortConfiguration(
                    sortOption = NodeSortOption.Custom,
                    sortDirection = SortDirection.Ascending,
                ),
                isLoading = false,
            ),
            onItemClicked = {},
            onSortOptionSelected = {},
            onChangeViewTypeClick = {},
            onBack = {},
        )
    }
}
