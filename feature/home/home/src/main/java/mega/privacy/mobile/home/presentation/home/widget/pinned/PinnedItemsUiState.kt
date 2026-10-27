package mega.privacy.mobile.home.presentation.home.widget.pinned

import androidx.annotation.DrawableRes
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode

internal data class PinnedItemsUiState(
    val items: List<PinnedItemUiItem> = emptyList(),
    val isLoading: Boolean = true,
)

/**
 * A pinned item that can be shown, i.e. one the SDK still has a node for.
 */
internal data class PinnedItemUiItem(
    val nodeId: NodeId,
    val node: TypedNode,
    @DrawableRes val iconRes: Int,
    val isAccessible: Boolean,
)
