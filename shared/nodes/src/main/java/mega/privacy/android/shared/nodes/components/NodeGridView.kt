package mega.privacy.android.shared.nodes.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.scrollbar.fastscroll.FastScrollLazyVerticalGrid
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.TypedNodeItem
import mega.privacy.android.shared.nodes.selection.NodeSelectionState

/**
 * Composable for showing a grid of [TypedNodeItem] with optional header for sort and view type
 *
 * @param items List of [TypedNodeItem]
 * @param nodeSelectionState selection state, read per item so a selection change only recomposes visible items
 * @param onMenuClicked three dots click
 * @param hasMenu whether an item shows the three dots
 * @param onItemClicked on item click
 * @param onLongClicked on long item click
 * @param onEnterMediaDiscoveryClick on enter media discovery click
 * @param sortConfiguration the sort order of the list
 * @param onSortOrderClick on sort order click
 * @param onChangeViewTypeClick on change view type click
 * @param showSortOrder whether to show change sort order button
 * @param gridState the state of the grid
 * @param showMediaDiscoveryButton whether to show media discovery button
 * @param modifier
 * @param highlightText the text to highlight in the grid items
 * @param spanCount the span count of the grid
 * @param showChangeViewType whether to show change view type button
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun <T : TypedNode> NodeGridView(
    items: List<TypedNodeItem<T>>,
    nodeSelectionState: NodeSelectionState,
    onMenuClicked: (T) -> Unit,
    onItemClicked: (T) -> Unit,
    onLongClicked: (T) -> Unit,
    onEnterMediaDiscoveryClick: () -> Unit,
    sortConfiguration: NodeSortConfiguration,
    onSortOrderClick: () -> Unit,
    onChangeViewTypeClick: () -> Unit,
    showSortOrder: Boolean,
    gridState: LazyGridState,
    showMediaDiscoveryButton: Boolean,
    modifier: Modifier = Modifier,
    isNextPageLoading: Boolean = false,
    onRetryLoadMore: (() -> Unit)? = null,
    highlightText: String = "",
    spanCount: Int = 2,
    showChangeViewType: Boolean = true,
    inSelectionMode: Boolean = false,
    listContentPadding: PaddingValues = PaddingValues(0.dp),
    hasMenu: (T) -> Boolean = { true },
) {
    FastScrollLazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(spanCount),
        totalItems = items.size,
        modifier = modifier
            .padding(horizontal = DSTokens.spacings.s3)
            .semantics { testTagsAsResourceId = true },
        horizontalArrangement = Arrangement.spacedBy(DSTokens.spacings.s3),
        verticalArrangement = Arrangement.spacedBy(DSTokens.spacings.s3),
        contentPadding = listContentPadding
    ) {
        if (showSortOrder || showChangeViewType) {
            item(
                key = "header",
                span = { GridItemSpan(currentLineSpan = spanCount) }
            ) {
                NodeHeaderItem(
                    onSortOrderClick = onSortOrderClick,
                    onChangeViewTypeClick = onChangeViewTypeClick,
                    onEnterMediaDiscoveryClick = onEnterMediaDiscoveryClick,
                    sortConfiguration = sortConfiguration,
                    isListView = false,
                    showSortOrder = showSortOrder,
                    showChangeViewType = showChangeViewType,
                    showMediaDiscoveryButton = showMediaDiscoveryButton,
                )
            }
        }
        items(
            count = items.size,
            key = {
                items[it].id.longValue
            },
        ) {
            val nodeUiItem = items[it]
            NodeGridViewItem(
                name = nodeUiItem.title.text,
                iconRes = nodeUiItem.iconRes,
                thumbnailData = nodeUiItem.thumbnailData,
                isTakenDown = nodeUiItem.isTakenDown,
                modifier = Modifier,
                duration = nodeUiItem.duration,
                isSelected = nodeSelectionState.selectedNodeIds.contains(nodeUiItem.id),
                isInSelectionMode = inSelectionMode,
                isFolderNode = nodeUiItem.isFolderNode,
                isVideoNode = nodeUiItem.isVideoNode,
                highlightText = highlightText,
                onClick = { onItemClicked(nodeUiItem.node) },
                onLongClick = { onLongClicked(nodeUiItem.node) },
                onMenuClick = if (hasMenu(nodeUiItem.node)) {
                    { onMenuClicked(nodeUiItem.node) }
                } else {
                    null
                },
                isSensitive = nodeUiItem.isSensitive,
                showBlurEffect = nodeUiItem.showBlurEffect,
                isHighlighted = nodeUiItem.isHighlighted,
                showLink = nodeUiItem.showLink,
                showFavourite = nodeUiItem.showFavourite,
                label = nodeUiItem.nodeLabel,
            )
        }

        if (isNextPageLoading) {
            items(count = 4, key = { "loading_$it" }) {
                NodeGridViewItemSkeleton()
            }
        }
        onRetryLoadMore?.let { onRetry ->
            item(key = "load_more_error", span = { GridItemSpan(maxLineSpan) }) {
                NodeListLoadMoreError(onRetry = onRetry)
            }
        }
    }
}
