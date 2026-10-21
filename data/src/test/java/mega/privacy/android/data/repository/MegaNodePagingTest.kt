package mega.privacy.android.data.repository

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.data.mapper.search.MegaSearchPageMapper
import mega.privacy.android.domain.entity.node.PageRequest
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaSearchPage
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class MegaNodePagingTest {

    private val megaSearchPage: MegaSearchPage = mock()
    private val megaSearchPageMapper: MegaSearchPageMapper = mock {
        on { invoke(any(), any()) } doReturn megaSearchPage
    }

    private val underTest = MegaNodePaging(megaSearchPageMapper)

    @Test
    fun `test that requestFor asks for one row more than the page holds`() {
        val actual = underTest.requestFor(PageRequest(offset = 40, limit = 20))

        verify(megaSearchPageMapper).invoke(offset = 40L, limit = 21L)
        assertThat(actual).isEqualTo(megaSearchPage)
    }

    @Test
    fun `test that pageOf leaves the extra row out of the page`() {
        val fetched = sdkNodes(3)

        val actual = underTest.pageOf(PageRequest(offset = 0, limit = 2), fetched)

        assertThat(actual.rows).containsExactly(fetched[0], fetched[1]).inOrder()
    }

    @Test
    fun `test that pageOf reports more rows when the sdk returns the extra row`() {
        val actual = underTest.pageOf(PageRequest(offset = 10, limit = 2), sdkNodes(3))

        assertThat(actual.hasMore).isTrue()
        assertThat(actual.nextOffset).isEqualTo(12)
    }

    @Test
    fun `test that pageOf reports no more rows when the sdk returns fewer than it asked for`() {
        val actual = underTest.pageOf(PageRequest(offset = 0, limit = 2), sdkNodes(2))

        assertThat(actual.hasMore).isFalse()
        assertThat(actual.nextOffset).isEqualTo(2)
    }

    @Test
    fun `test that pageOf counts the rows the sdk returned when the page falls short`() {
        val actual = underTest.pageOf(PageRequest(offset = 30, limit = 10), sdkNodes(4))

        assertThat(actual.rows).hasSize(4)
        assertThat(actual.nextOffset).isEqualTo(34)
        assertThat(actual.hasMore).isFalse()
    }

    @Test
    fun `test that pageOf returns an empty last page when the offset is past the last row`() {
        val actual = underTest.pageOf(PageRequest(offset = 50, limit = 10), emptyList())

        assertThat(actual.rows).isEmpty()
        assertThat(actual.nextOffset).isEqualTo(50)
        assertThat(actual.hasMore).isFalse()
    }

    private fun sdkNodes(count: Int): List<MegaNode> = (0 until count).map { mock<MegaNode>() }
}
