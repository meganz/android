package mega.privacy.android.feature.texteditor.components.csv

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class CsvColumnWidthsTest {

    @Test
    fun `test that estimate scales each column by its longest sampled cell`() {
        val document = CsvFixtures.parse("ab,abcdefghijklmnopqrst\nabcdefghij,x\n").document

        val widths = CsvColumnWidths.estimate(document)

        assertThat(widths.toList()).containsExactly(80, 160).inOrder()
    }

    @Test
    fun `test that estimate clamps a short column to the minimum width`() {
        val document = CsvFixtures.parse("a,\n1,\n").document

        assertThat(CsvColumnWidths.estimate(document).toList()).containsExactly(72, 72).inOrder()
    }

    @Test
    fun `test that estimate clamps a long column to the maximum width`() {
        val document = CsvFixtures.parse("x".repeat(500) + "\n").document

        assertThat(CsvColumnWidths.estimate(document).toList()).containsExactly(240)
    }

    @Test
    fun `test that estimate ignores rows beyond the sample`() {
        val document = CsvFixtures.parse("a\nbb\n" + "x".repeat(30) + "\n").document

        assertThat(CsvColumnWidths.estimate(document, sampleRows = 2).toList()).containsExactly(72)
    }

    @Test
    fun `test that estimate returns no widths for an empty document`() {
        val document = CsvFixtures.parse(emptyList()).document

        assertThat(CsvColumnWidths.estimate(document)).isEmpty()
    }
}
