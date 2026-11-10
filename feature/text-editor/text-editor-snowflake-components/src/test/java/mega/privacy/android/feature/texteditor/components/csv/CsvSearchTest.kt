package mega.privacy.android.feature.texteditor.components.csv

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class CsvSearchTest {

    private fun documentOf(vararg lines: String): CsvDocument =
        CsvFixtures.parse(lines.toList()).document

    @Test
    fun `test that find returns the matching cells in reading order ignoring case`() {
        val document = documentOf("Name,City", "anna,Paris", "Bob,Annecy")

        val result = CsvSearch.find(document, "AN")

        assertThat(result.matches)
            .containsExactly(CellRef(1, 0), CellRef(2, 1))
            .inOrder()
        assertThat(result.isTruncated).isFalse()
    }

    @Test
    fun `test that find searches the header row`() {
        val document = documentOf("Name,City", "x,y")

        assertThat(CsvSearch.find(document, "city").matches).containsExactly(CellRef(0, 1))
    }

    @Test
    fun `test that find returns no matches for a query shorter than the minimum length`() {
        val document = documentOf("a,b", "a,a")

        assertThat(CsvSearch.find(document, "a")).isEqualTo(CsvSearchResult.Empty)
    }

    @Test
    fun `test that find matches the cell value and not the quotes of the source`() {
        val document = documentOf("text", "\"say \"\"hi\"\"\"")

        assertThat(CsvSearch.find(document, "y \"h").matches).containsExactly(CellRef(1, 0))
        assertThat(CsvSearch.find(document, "\"\"").matches).isEmpty()
    }

    @Test
    fun `test that find matches a query with the delimiter inside a quoted cell`() {
        val document = documentOf("a,b", "\"1,2\",3")

        assertThat(CsvSearch.find(document, "1,2").matches).containsExactly(CellRef(1, 0))
        assertThat(CsvSearch.find(document, "2,3").matches).isEmpty()
    }

    @Test
    fun `test that find matches a query with a line break inside a multi-line cell`() {
        val document = documentOf("a,b", "\"one", "two\",x")

        assertThat(CsvSearch.find(document, "e\ntw").matches).containsExactly(CellRef(1, 0))
    }

    @Test
    fun `test that find searches edited rows`() {
        val document = documentOf("a,b", "1,2").withCell(1, 1, "found")

        assertThat(CsvSearch.find(document, "fou").matches).containsExactly(CellRef(1, 1))
    }

    @Test
    fun `test that find stops at the limit and marks the result as truncated`() {
        val document = documentOf("xx,xx", "xx,xx")

        val result = CsvSearch.find(document, "xx", limit = 3)

        assertThat(result.matches)
            .containsExactly(CellRef(0, 0), CellRef(0, 1), CellRef(1, 0))
            .inOrder()
        assertThat(result.isTruncated).isTrue()
    }

    @Test
    fun `test that find is not truncated when the matches equal the limit`() {
        val document = documentOf("xx,xx")

        assertThat(CsvSearch.find(document, "xx", limit = 2).isTruncated).isFalse()
    }

    @Test
    fun `test that find calls ensureActive once per row`() {
        val document = documentOf("a,b", "1,2", "3,4")
        var calls = 0

        CsvSearch.find(document, "zz", ensureActive = { calls++ })

        assertThat(calls).isEqualTo(3)
    }
}
