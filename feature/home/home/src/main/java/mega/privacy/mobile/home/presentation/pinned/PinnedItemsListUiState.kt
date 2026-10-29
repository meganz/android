package mega.privacy.mobile.home.presentation.pinned

import androidx.annotation.DrawableRes
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * UI state of the screen that lists every pinned Home item.
 *
 * @property items The pinned items in the order the user arranged them
 * @property isLoading True until the first read of the pinned items completes
 */
internal data class PinnedItemsListUiState(
    val items: List<PinnedItemsListItem> = emptyList(),
    val isLoading: Boolean = true,
)

/**
 * A row of the pinned items list.
 *
 * @property location Where the item is: its parent folder, or the section root it sits in
 * @property isAccessible False when the account can no longer reach the node; the row is dimmed
 * and cannot be opened, but it stays listed so the user can unpin it
 */
internal data class PinnedItemsListItem(
    val nodeId: NodeId,
    val node: TypedNode,
    @DrawableRes val iconRes: Int,
    val location: LocalizedText,
    val isAccessible: Boolean,
)
