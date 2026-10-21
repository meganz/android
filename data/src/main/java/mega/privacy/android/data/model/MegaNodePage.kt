package mega.privacy.android.data.model

import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodePage
import nz.mega.sdk.MegaNode

/**
 * The rows one SDK query returned for a page of nodes, and where the next page starts.
 *
 * @property rows the rows of the page, without the row the query asked for to probe for more
 * @property nextOffset the offset of the row after this page
 * @property hasMore true when the query had rows beyond this page
 */
internal data class MegaNodePage(
    val rows: List<MegaNode>,
    val nextOffset: Int,
    val hasMore: Boolean,
) {
    /**
     * The page the caller returns, with the rows put through [transform].
     */
    suspend fun <T : Node> mapNodes(
        transform: suspend (List<MegaNode>) -> List<T>,
    ): NodePage<T> = NodePage(
        nodes = transform(rows),
        nextOffset = nextOffset,
        hasMore = hasMore,
    )
}
