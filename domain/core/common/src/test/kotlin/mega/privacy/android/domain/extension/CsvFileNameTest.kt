package mega.privacy.android.domain.extension

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class CsvFileNameTest {

    @Test
    fun `test that isCsvFileName returns true for csv extension`() {
        assertThat(isCsvFileName("report.csv")).isTrue()
    }

    @Test
    fun `test that isCsvFileName returns true for tsv extension`() {
        assertThat(isCsvFileName("report.tsv")).isTrue()
    }

    @Test
    fun `test that isCsvFileName is case insensitive`() {
        assertThat(isCsvFileName("REPORT.CSV")).isTrue()
        assertThat(isCsvFileName("a.Tsv")).isTrue()
    }

    @Test
    fun `test that isCsvFileName returns false for non csv files`() {
        assertThat(isCsvFileName("notes.txt")).isFalse()
        assertThat(isCsvFileName("data.csv.bak")).isFalse()
        assertThat(isCsvFileName("noextension")).isFalse()
        assertThat(isCsvFileName("")).isFalse()
        assertThat(isCsvFileName("csv")).isFalse()
    }
}
