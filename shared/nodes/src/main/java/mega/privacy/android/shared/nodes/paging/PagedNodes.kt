package mega.privacy.android.shared.nodes.paging

import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.shared.nodes.model.TypedNodeItem

/**
 * What a [NodeListPager] has loaded so far
 *
 * @property items the loaded prefix of the list, in the query's order
 * @property loadState see [PagedLoadState]
 * @property hasMore whether rows exist beyond [items]; true until the first page has answered
 * @property reconcileVersion bumped each time [items] was replaced by a completed re-read, so a
 * selection prunes its ids on it instead of on every append
 */
data class PagedNodes<T : TypedNode>(
    val items: List<TypedNodeItem<T>> = emptyList(),
    val loadState: PagedLoadState = PagedLoadState.FirstPage,
    val hasMore: Boolean = true,
    val reconcileVersion: Int = 0,
)
