package mega.privacy.android.data.repository

import mega.privacy.android.data.mapper.search.MegaSearchPageMapper
import mega.privacy.android.data.model.MegaNodePage
import mega.privacy.android.domain.entity.node.PageRequest
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaSearchPage
import javax.inject.Inject

/**
 * The offset paging of SDK node queries.
 *
 * A query asks for one row more than the page holds, because the SDK cannot count a filtered
 * query, and [pageOf] reads that extra row back as the answer to whether more rows follow. The
 * two halves must agree, so they live together.
 */
internal class MegaNodePaging @Inject constructor(
    private val megaSearchPageMapper: MegaSearchPageMapper,
) {
    /**
     * The SDK page a query must ask for to fill [page].
     */
    fun requestFor(page: PageRequest): MegaSearchPage = megaSearchPageMapper(
        offset = page.offset.toLong(),
        limit = page.limit.toLong() + 1,
    )

    /**
     * The rows of [page] among the [fetched] rows, and where the next page starts.
     *
     * The next offset counts the rows the SDK returned, not the rows a caller keeps, so that a
     * node that cannot be mapped does not shift the following page.
     */
    fun pageOf(page: PageRequest, fetched: List<MegaNode>): MegaNodePage {
        val rows = fetched.take(page.limit)
        return MegaNodePage(
            rows = rows,
            nextOffset = page.offset + rows.size,
            hasMore = fetched.size > page.limit,
        )
    }
}
