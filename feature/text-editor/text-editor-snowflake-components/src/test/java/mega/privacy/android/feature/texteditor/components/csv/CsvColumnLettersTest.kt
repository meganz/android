package mega.privacy.android.feature.texteditor.components.csv

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class CsvColumnLettersTest {

    @ParameterizedTest(name = "column {0} is {1}")
    @CsvSource("0, A", "25, Z", "26, AA", "27, AB", "51, AZ", "52, BA", "701, ZZ", "702, AAA")
    fun `test that columnLetters names columns as a spreadsheet does`(
        index: Int,
        expected: String,
    ) {
        assertThat(columnLetters(index)).isEqualTo(expected)
    }
}
