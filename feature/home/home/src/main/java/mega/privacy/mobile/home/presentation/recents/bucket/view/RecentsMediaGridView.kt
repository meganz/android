package mega.privacy.mobile.home.presentation.recents.bucket.view

import MediaGridViewItem
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.scrollbar.fastscroll.FastScrollLazyVerticalGrid
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.shared.nodes.model.TypedNodeItem
import mega.privacy.android.shared.nodes.selection.NodeSelectionState

/**
 * Grid view for recent action media bucket
 */
@Composable
fun <T : TypedNode> RecentsMediaGridView(
    nodeItems: List<TypedNodeItem<T>>,
    nodeSelectionState: NodeSelectionState,
    onItemClicked: (TypedNodeItem<T>) -> Unit,
    onLongClick: (TypedNodeItem<T>) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val configuration = LocalConfiguration.current
    val isInLandscapeMode = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    FastScrollLazyVerticalGrid(
        modifier = modifier,
        state = rememberLazyGridState(),
        totalItems = nodeItems.size,
        columns = GridCells.Fixed(if (isInLandscapeMode) 6 else 3),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
        contentPadding = contentPadding
    ) {
        items(nodeItems) { uiItem ->
            MediaGridViewItem(
                thumbnailData = uiItem.thumbnailData,
                defaultImage = uiItem.iconRes,
                duration = uiItem.duration,
                isSelected = nodeSelectionState.selectedNodeIds.contains(uiItem.id),
                showFavourite = uiItem.showFavourite,
                isSensitive = uiItem.isSensitive,
                showBlurEffect = uiItem.showBlurEffect,
                onClick = { onItemClicked(uiItem) },
                onLongClick = { onLongClick(uiItem) },
            )
        }
    }
}