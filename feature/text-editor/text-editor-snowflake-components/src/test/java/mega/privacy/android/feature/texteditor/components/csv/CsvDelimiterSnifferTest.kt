package mega.privacy.android.feature.texteditor.components.csv

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class CsvDelimiterSnifferTest {

    @Test
    fun `test that sniff returns comma for a comma separated file`() {
        assertThat(CsvDelimiterSniffer.sniff(listOf("a,b,c", "1,2,3"))).isEqualTo(',')
    }

    @Test
    fun `test that sniff returns semicolon when it splits the lines consistently`() {
        val lines = listOf("name;amount", "Müller;1,5", "Dupont;2,25", "Rossi;3")

        assertThat(CsvDelimiterSniffer.sniff(lines)).isEqualTo(';')
    }

    @Test
    fun `test that sniff returns tab for a tab separated file`() {
        assertThat(CsvDelimiterSniffer.sniff(listOf("a\tb", "1\t2"))).isEqualTo('\t')
    }

    @Test
    fun `test that sniff returns pipe for a pipe separated file`() {
        assertThat(CsvDelimiterSniffer.sniff(listOf("a|b|c", "1|2|3"))).isEqualTo('|')
    }

    @Test
    fun `test that sniff ignores delimiters inside quotes`() {
        val lines = listOf("a;b", "\"1,2,3\";4", "\"5,6\";7")

        assertThat(CsvDelimiterSniffer.sniff(lines)).isEqualTo(';')
    }

    @Test
    fun `test that sniff prefers comma when two candidates are equally consistent`() {
        assertThat(CsvDelimiterSniffer.sniff(listOf("a;b,c", "1;2,3"))).isEqualTo(',')
    }

    @Test
    fun `test that sniff prefers the candidate with more fields when equally consistent`() {
        assertThat(CsvDelimiterSniffer.sniff(listOf("a;b;c,d", "1;2;3,4"))).isEqualTo(';')
    }

    @Test
    fun `test that sniff returns comma for a one column file`() {
        assertThat(CsvDelimiterSniffer.sniff(listOf("alpha", "beta"))).isEqualTo(',')
    }

    @Test
    fun `test that sniff ignores blank lines and lines beyond the sample`() {
        val lines = listOf("", "a;b", "  ", "1;2") + List(60) { "x,y,z" }

        assertThat(CsvDelimiterSniffer.sniff(lines, maxLines = 2)).isEqualTo(';')
    }

    @Test
    fun `test that sniff returns comma for no lines`() {
        assertThat(CsvDelimiterSniffer.sniff(emptyList())).isEqualTo(',')
    }
}
