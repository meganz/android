package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import kotlin.math.abs
import kotlin.random.Random

/** Plain examples of each kind of format code. `NumberFormatOracleTest` checks the full grid against Apache POI. */
internal class NumberFormatterTest {

    private val formatter = NumberFormatter(date1904 = false)

    @Test
    fun `test that format shows a value as Excel does for each kind of code`() {
        val cases = listOf(
            Triple(1234.5, "#,##0.00", "1,234.50"),
            Triple(-1234.5, "#,##0.00;[Red](#,##0.00)", "(1,234.50)"),
            Triple(0.256, "0.0%", "25.6%"),
            Triple(45000.0, "m/d/yyyy", "3/15/2023"),
            Triple(45000.75, "yyyy-mm-dd hh:mm", "2023-03-15 18:00"),
            Triple(1234567.0, "\"$\"#,##0", "$1,234,567"),
            Triple(0.5, "h:mm AM/PM", "12:00 PM"),
            Triple(12345.678, "0.00E+00", "1.23E+04"),
            Triple(3.0, "00000", "00003"),
            Triple(1.0 / 3, "General", "0.333333333"),
            Triple(1234.0, "#,##0,\"K\"", "1K"),
            Triple(45000.0, "dddd, mmmm d, yyyy", "Wednesday, March 15, 2023"),
            Triple(1.5, "[h]:mm:ss", "36:00:00"),
            Triple(486076.5449999999, "0.00", "486076.55"),
            Triple(5.25, "# ?/?", "5 1/4"),
            Triple(123456.0, "00-00-00", "12-34-56"),
        )

        assertThat(cases.map { (value, code, _) -> formatter.format(value, 164, code).text }).isEqualTo(cases.map { it.third })
    }

    @Test
    fun `test that format uses the built in code of a format id`() {
        val cases = listOf(Triple(1234.5, 0, "1234.5"), Triple(1234.5, 1, "1235"), Triple(1234.5, 2, "1234.50"), Triple(1234.5, 4, "1,234.50"), Triple(0.256, 9, "26%"), Triple(0.256, 10, "25.60%"), Triple(45000.0, 14, "3/15/2023"))

        assertThat(cases.map { (value, id, _) -> formatter.format(value, id, null).text }).isEqualTo(cases.map { it.third })
    }

    @Test
    fun `test that format gives the colour of the section it used`() {
        assertThat(formatter.format(-1.0, 164, "0;[Red]-0").color).isEqualTo(0xFFFF0000.toInt())
        assertThat(formatter.format(1.0, 164, "0;[Red]-0").color).isNull()
    }

    @Test
    fun `test that format uses General for an empty code`() {
        assertThat(formatter.format(1.5, 164, "").text).isEqualTo("1.5")
    }

    @Test
    @Timeout(10)
    fun `test that format is fast enough for the cells of a large sheet`() {
        // 480,000 values take about 0.5 s on a development machine. The 10 s timeout fails the test only for a slowdown of an order of magnitude or more.
        val codes = listOf("General", "yyyy-mm-dd", "\"$\"#,##0.00;[Red]-\"$\"#,##0.00", "0.0%;[Red]-0.0%", "# ????/????")
        for (code in codes) {
            for (i in 0 until 120_000) {
                val value = if (code.startsWith("yyyy")) 44000.0 + i % 900 else if (code.contains('%')) (i % 2000 - 1000) / 1000.0 else (i % 50000) * 1.37 - 9000
                formatter.format(value, 164, code)
            }
        }
    }

    @Test
    fun `test that a format code longer than Excel takes is shown as General`() {
        val formatter = NumberFormatter(false)

        assertThat(formatter.format(1234.5, 200, "0".repeat(256)).text).isEqualTo("1234.5")
        assertThat(formatter.format(1234.5, 201, "0".repeat(253) + ".0").text).isEqualTo("0".repeat(249) + "1234.5")
    }

    @Test
    fun `test that generalToFit drops decimals until the number fits its column`() {
        assertThat(NumberFormatter.generalToFit(5715.0464) { it.length <= 7 }).isEqualTo("5715.05")
        assertThat(NumberFormatter.generalToFit(5715.0464) { it.length <= 4 }).isEqualTo("5715")
        assertThat(NumberFormatter.generalToFit(5.0 / 3) { it.length <= 6 }).isEqualTo("1.6667")
    }

    @Test
    fun `test that generalToFit uses scientific notation when the whole part or a small value does not fit`() {
        assertThat(NumberFormatter.generalToFit(1_234_567_890.0) { it.length <= 7 }).isEqualTo("1.2E+09")
        assertThat(NumberFormatter.generalToFit(0.0000123) { it.length <= 7 }).isEqualTo("1.2E-05")
    }

    @Test
    fun `test that generalToFit returns null when no text fits`() {
        assertThat(NumberFormatter.generalToFit(1_234_567_890.0) { it.length <= 3 }).isNull()
    }

    @Test
    fun `test that format marks General results only`() {
        assertThat(formatter.format(1.5, 0, null).isGeneral).isTrue()
        assertThat(formatter.format(1.5, 2, null).isGeneral).isFalse()
    }

    @Test
    fun `test that closestFraction gives the fraction that a search of every denominator gives`() {
        val random = Random(7)
        for (maxDen in listOf(9L, 99L, 999L, 9_999L)) {
            repeat(2_000) {
                val x = random.nextDouble()
                val (numerator, denominator) = NumberFormatter.closestFraction(x, maxDen).let { it[0] to it[1] }
                val (bestNumerator, bestDenominator) = everyDenominator(x, maxDen)

                assertWithMessage("$x with denominators up to $maxDen")
                    .that(abs(x - numerator.toDouble() / denominator))
                    .isWithin(1e-12).of(abs(x - bestNumerator.toDouble() / bestDenominator))
                assertWithMessage("$x with denominators up to $maxDen").that(denominator).isAtMost(maxDen)
            }
        }
        assertThat(NumberFormatter.closestFraction(0.5, 99).toList()).containsExactly(1L, 2L).inOrder()
        assertThat(NumberFormatter.closestFraction(0.0, 99).toList()).containsExactly(0L, 1L).inOrder()
        assertThat(NumberFormatter.closestFraction(0.999999, 9).toList()).containsExactly(1L, 1L).inOrder()
    }

    @Test
    fun `test that format does not fail for extreme values and codes`() {
        assertThat(formatter.format(1e300, 164, "[h]:mm:ss").text).endsWith(":00:00")
        assertThat(formatter.format(1e300, 164, "yyyy-mm-dd").text).isEqualTo("########")
        assertThat(formatter.format(1e308, 164, "0.00E+00").text).isEqualTo("1.00E+308")
        assertThat(formatter.format(1.5, 164, "%".repeat(200) + "0").text).isNotEmpty()
        assertThat(formatter.format(1.5, 164, "0." + "0".repeat(250)).text).hasLength(252)
    }

    @Test
    fun `test that format keeps working after more codes than it keeps`() {
        for (i in 0 until 3_000) formatter.format(i.toDouble(), 164, "0\"$i\"")

        assertThat(formatter.format(7.0, 164, "0\"x\"").text).isEqualTo("7x")
    }

    @Test
    fun `test that format uses a written denominator that has a 0 in it`() {
        assertThat(formatter.format(0.35, 164, "# ?/10").text).isEqualTo("4/10")
        assertThat(formatter.format(0.333, 164, "# ??/100").text).isEqualTo("33/100")
        assertThat(formatter.format(2.5, 164, "# ?/20").text).isEqualTo("2 10/20")
    }

    @Test
    fun `test that format keeps the sign of a value that a condition selects`() {
        assertThat(formatter.format(-5000.0, 164, "[>=1000]0.0,\"K\";0").text).isEqualTo("-5000")
        assertThat(formatter.format(5000.0, 164, "[>=1000]0.0,\"K\";0").text).isEqualTo("5.0K")
        assertThat(formatter.format(-5.0, 164, "[<0]\"neg\";0").text).isEqualTo("neg")
    }

    @Test
    fun `test that format shows General inside a section with other text`() {
        assertThat(formatter.format(1.5, 164, "General\" kg\"").text).isEqualTo("1.5 kg")
        assertThat(formatter.format(-1.5, 164, "General;[Red]-General").text).isEqualTo("-1.5")
        assertThat(formatter.format(-1.5, 164, "General;[Red]-General").color).isEqualTo(0xFFFF0000.toInt())
    }

    @Test
    fun `test that format groups the whole number of a fraction and shows a large value without a fraction`() {
        assertThat(formatter.format(1234.5, 164, "#,##0 ?/?").text).isEqualTo("1,234 1/2")
        assertThat(formatter.format(1e20, 164, "# ?/?").text).isEqualTo("100000000000000000000")
    }

    @Test
    fun `test that format shows an elapsed time whose code has only the elapsed unit`() {
        assertThat(formatter.format(1.0, 164, "[s]").text).isEqualTo("86400")
        assertThat(formatter.format(0.5, 164, "[hh]").text).isEqualTo("12")
        assertThat(formatter.format(1.0, 164, "[m]").text).isEqualTo("1440")
    }

    private fun everyDenominator(x: Double, maxDen: Long): Pair<Long, Long> {
        var numerator = Math.round(x)
        var denominator = 1L
        var best = abs(x - numerator)
        for (d in 2..maxDen) {
            val n = Math.round(x * d)
            val error = abs(x - n.toDouble() / d)
            if (error < best - 1e-12) {
                best = error
                numerator = n
                denominator = d
            }
        }
        return numerator to denominator
    }
}
