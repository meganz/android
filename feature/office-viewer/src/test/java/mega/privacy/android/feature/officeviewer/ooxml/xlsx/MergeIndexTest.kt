package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

internal class MergeIndexTest {

    @Test
    fun `test that mergeOf finds the merge of every cell of a merge and no merge outside it`() {
        val merges = listOf(CellRange(1, 1, 2, 3), CellRange(1, 5, 1, 6))
        val index = MergeIndex(merges)

        assertThat(index.mergeOf(1, 1)).isEqualTo(merges[0])
        assertThat(index.mergeOf(2, 3)).isEqualTo(merges[0])
        assertThat(index.mergeOf(1, 6)).isEqualTo(merges[1])
        assertThat(index.mergeOf(1, 4)).isNull()
        assertThat(index.mergeOf(0, 1)).isNull()
        assertThat(index.mergeOf(3, 1)).isNull()
    }

    @Test
    fun `test that mergeOf finds a merge that spans many rows`() {
        val column = CellRange(0, 2, 1_048_575, 2)
        val index = MergeIndex(listOf(column))

        assertThat(index.mergeOf(1_000_000, 2)).isEqualTo(column)
        assertThat(index.mergeOf(1_000_000, 3)).isNull()
    }

    @Test
    fun `test that merges leaves out the merges that do not fit in the index`() {
        val tall = (0 until 2_500).map { CellRange(0, it, 1_000, it) }
        val index = MergeIndex(tall)

        assertThat(index.merges).hasSize(2_000)
        assertThat(index.mergeOf(500, 1_999)).isEqualTo(tall[1_999])
        assertThat(index.mergeOf(500, 2_000)).isNull()
    }

    @Test
    fun `test that mergeOf finds the merges of a row with many merges`() {
        val merges = (0 until 5_000).map { CellRange(0, it * 2, 0, it * 2 + 1) }
        val index = MergeIndex(merges)

        assertThat(index.mergeOf(0, 7_777)).isEqualTo(CellRange(0, 7_776, 0, 7_777))
        assertThat(index.mergeOf(0, 10_000)).isNull()
    }
}
