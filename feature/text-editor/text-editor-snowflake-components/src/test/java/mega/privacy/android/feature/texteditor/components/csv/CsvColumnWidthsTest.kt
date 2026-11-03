package mega.privacy.android.feature.texteditor.components.csv

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class CsvColumnWidthsTest {

    private fun document(vararg lines: String): GridDocument =
        CsvDocumentState(CsvFixtures.parse(lines.toList()))

    @Test
    fun `test that measurementCandidates keeps the longest distinct cells per column longest first`() {
        val document = document("h1,h2", "a,bb", "ccc,dd", "ee,ffff", "a,g", "hhhh,bb")

        val candidates = CsvColumnWidths.measurementCandidates(document)

        assertThat(candidates[0]).containsExactly("hhhh", "ccc", "ee").inOrder()
        assertThat(candidates[1]).containsExactly("ffff", "bb", "dd").inOrder()
    }

    @Test
    fun `test that measurementCandidates skips the header row and empty cells`() {
        val document = document("a_very_long_header,b", ",x", "1,")

        val candidates = CsvColumnWidths.measurementCandidates(document)

        assertThat(candidates[0]).containsExactly("1")
        assertThat(candidates[1]).containsExactly("x")
    }

    @Test
    fun `test that measurementCandidates ignores rows beyond the sample`() {
        val document = document("h", "a", "bb", "x".repeat(30))

        val candidates = CsvColumnWidths.measurementCandidates(document, sampleRows = 3)

        assertThat(candidates[0]).containsExactly("bb", "a").inOrder()
    }

    @Test
    fun `test that measurementCandidates returns an empty list per column for a header only file`() {
        val document = document("a,b,c")

        val candidates = CsvColumnWidths.measurementCandidates(document)

        assertThat(candidates).hasSize(3)
        assertThat(candidates.flatten()).isEmpty()
    }

    @Test
    fun `test that measurementCandidates returns no columns for an empty document`() {
        val document = CsvDocumentState(CsvFixtures.parse(emptyList()))

        assertThat(CsvColumnWidths.measurementCandidates(document)).isEmpty()
    }
}
