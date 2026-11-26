package mega.privacy.android.feature.officeviewer.ooxml.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

internal class NumberFormatTest {

    @Test
    fun `test that format writes roman numerals`() {
        val expected = mapOf(1 to "I", 4 to "IV", 9 to "IX", 14 to "XIV", 40 to "XL", 90 to "XC", 400 to "CD", 1994 to "MCMXCIV", 3999 to "MMMCMXCIX")

        assertThat(expected.keys.associateWith { NumberFormat.format(it, "upperRoman") }).isEqualTo(expected)
        assertThat(NumberFormat.format(14, "lowerRoman")).isEqualTo("xiv")
    }

    @Test
    fun `test that format repeats the letter after Z`() {
        val expected = mapOf(1 to "A", 26 to "Z", 27 to "AA", 28 to "BB", 52 to "ZZ", 53 to "AAA")

        assertThat(expected.keys.associateWith { NumberFormat.format(it, "upperLetter") }).isEqualTo(expected)
        assertThat(NumberFormat.format(28, "lowerLetter")).isEqualTo("bb")
    }

    @Test
    fun `test that format pads decimalZero to two digits`() {
        assertThat(listOf(1, 9, 10, 100).map { NumberFormat.format(it, "decimalZero") }).isEqualTo(listOf("01", "09", "10", "100"))
    }

    @Test
    fun `test that format accepts the DrawingML names of the kinds`() {
        assertThat(listOf("arabic", "romanUc", "romanLc", "alphaUc", "alphaLc").map { NumberFormat.format(3, it) }).isEqualTo(listOf("3", "III", "iii", "C", "c"))
    }

    @Test
    fun `test that format falls back to decimal for a kind it does not know`() {
        assertThat(NumberFormat.format(7, "chineseCounting")).isEqualTo("7")
    }

    @Test
    fun `test that bulletChar maps the private use characters of symbol fonts to Unicode`() {
        assertThat(NumberFormat.bulletChar("", "Symbol")).isEqualTo("•")
        assertThat(NumberFormat.bulletChar("", "Wingdings")).isEqualTo("▪")
        assertThat(NumberFormat.bulletChar("", "Wingdings")).isEqualTo("✓")
        assertThat(NumberFormat.bulletChar("", "Wingdings 2")).isEqualTo("•")
    }

    @Test
    fun `test that bulletChar keeps a character that every font has`() {
        assertThat(NumberFormat.bulletChar("-", "Arial")).isEqualTo("-")
        assertThat(NumberFormat.bulletChar("o", "Arial")).isEqualTo("o")
        assertThat(NumberFormat.bulletChar("", "Symbol")).isEmpty()
    }

    @Test
    fun `test that format writes a number in digits when its roman or letter form would be too long`() {
        assertThat(NumberFormat.format(3999, "upperRoman")).isEqualTo("MMMCMXCIX")
        assertThat(NumberFormat.format(4000, "upperRoman")).isEqualTo("4000")
        assertThat(NumberFormat.format(Int.MAX_VALUE, "lowerRoman")).isEqualTo(Int.MAX_VALUE.toString())
        assertThat(NumberFormat.format(780, "upperLetter")).isEqualTo("Z".repeat(30))
        assertThat(NumberFormat.format(781, "upperLetter")).isEqualTo("781")
        assertThat(NumberFormat.format(Int.MAX_VALUE, "lowerLetter")).isEqualTo(Int.MAX_VALUE.toString())
    }

    @Test
    fun `test that format writes zero and negative numbers in digits`() {
        assertThat(NumberFormat.format(0, "upperRoman")).isEqualTo("0")
        assertThat(NumberFormat.format(-3, "upperLetter")).isEqualTo("-3")
        assertThat(NumberFormat.format(-5, "decimalZero")).isEqualTo("-5")
    }
}
