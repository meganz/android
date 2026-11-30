package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import com.google.common.truth.Truth.assertWithMessage
import org.apache.poi.ss.usermodel.BuiltinFormats
import org.apache.poi.ss.usermodel.DataFormatter
import org.junit.jupiter.api.Test
import java.util.Locale
import kotlin.math.abs

/**
 * Compares [NumberFormatter] with Apache POI's `DataFormatter` over a grid of format codes and
 * values. POI is an independent implementation of Excel's rules, so a difference is either a
 * defect here or a defect in POI.
 *
 * A difference is accepted in two ways, and each needs a reason:
 * - a rule in [knownDifference], for a rule of Excel that POI does not follow for any code;
 * - a code in [POI_DIFFERS], for a code that POI gets wrong. Those codes are covered by
 *   `test that format gives the expected text where POI differs`, so they are still checked.
 *
 * The expected texts of that test, and the rules, state what Excel shows as far as the author
 * knows. They were not all checked in Excel.
 */
internal class NumberFormatOracleTest {

    private val ours = NumberFormatter(date1904 = false, locale = Locale.US)
    private val poi = DataFormatter(Locale.US)

    @Test
    fun `test that format matches POI for every code and value`() {
        val unexpected = ArrayList<String>()
        for (code in CODES) for (value in VALUES) {
            val expected = runCatching { poi.formatRawCellContents(value, 164, code, false) }.getOrElse { "POI ERROR ${it.javaClass.simpleName}" }
            val actual = ours.format(value, 164, code).text
            if (expected == actual || POI_DIFFERS.containsKey(code) || knownDifference(code, value, actual, expected) != null) continue
            unexpected.add("$code | $value | ours '$actual' | POI '$expected'")
        }

        assertWithMessage("differences from POI that no rule accepts").that(unexpected).isEmpty()
    }

    @Test
    fun `test that format matches POI for every built-in format id`() {
        val unexpected = ArrayList<String>()
        for (id in BUILTIN_IDS) for (value in VALUES) {
            val code = BuiltinFormats.getBuiltinFormat(id) ?: continue
            val expected = poi.formatRawCellContents(value, id, code, false)
            val actual = ours.format(value, id, null).text
            if (expected == actual || id in BUILTIN_DIFFERS || POI_DIFFERS.containsKey(code) || knownDifference(code, value, actual, expected) != null) continue
            unexpected.add("id $id ($code) | $value | ours '$actual' | POI '$expected'")
        }

        assertWithMessage("differences from POI on built-in formats").that(unexpected).isEmpty()
    }

    @Test
    fun `test that format gives the expected text where POI differs`() {
        val wrong = EXPECTED.mapNotNull { (code, value, expected) ->
            val actual = ours.format(value, 164, code).text
            if (actual == expected) null else "$code | $value | ours '$actual' | expected '$expected'"
        }
        assertWithMessage("texts that differ from Excel").that(wrong).isEmpty()
        val wrongBuiltin = EXPECTED_BUILTIN.mapNotNull { (id, value, expected) ->
            val actual = ours.format(value, id, null).text
            if (actual == expected) null else "id $id | $value | ours '$actual' | expected '$expected'"
        }
        assertWithMessage("built-in texts that differ from Excel").that(wrongBuiltin).isEmpty()
        assertWithMessage("codes in POI_DIFFERS with no expected text").that(POI_DIFFERS.keys - EXPECTED.map { it.first }.toSet()).isEmpty()
    }

    /** The reason why a difference from POI is accepted for any format code, or null. */
    private fun knownDifference(code: String, value: Double, actual: String, expected: String): String? {
        val bare = code.replace(Regex("\"[^\"]*\"|\\[[^\\]]*\\]"), "")
        val isTime = bare.any { it in "hsHS" } || code.contains('[')
        return when {
            actual == "########" -> "Excel fills the cell with # for a date before day 0 or after the year 9999; POI formats it"
            (code.contains('_') || code.contains('?')) && actual.replace(" ", "") == expected.replace(" ", "") -> "POI leaves out the space of '_x' and '?'"
            actual == "-$expected" && value < 0 -> "Excel keeps the minus sign of a negative number that rounds to zero"
            isTime && code.contains('[') && abs(value) >= 1000 && ELAPSED_TEXT.matches(actual) -> "POI loses precision on long elapsed times"
            isTime && ours.format(value - HALF_SECOND, 164, code).text == expected -> "Excel rounds a time to the shown second; POI cuts it"
            isTime && code.contains(".0") && ours.format(value - HALF_SECOND / 10, 164, code).text.dropLast(1) == expected.dropLast(2) ->
                "POI shows two digits for one decimal of a second"
            else -> null
        }
    }

    private companion object {
        const val HALF_SECOND = 0.5 / 86_400
        val ELAPSED_TEXT = Regex("^-?\\d+(:\\d\\d)*(\\.\\d+)?$")

        val VALUES = listOf(
            0.0, 1.0, -1.0, 0.5, -0.5, 0.004, 0.005, 0.015, 1.5, 2.5, 9.995, 12.0, 123.456, -123.456, 999.5, 1000.0, 1234.5678,
            -1234.5678, 12345.6789, 999999.0, 1000000.0, 1234567.891, -98765432.1, 1.0E9, 1.23456789012E11, 0.000012345, 1.0E-10,
            36526.0, 45000.0, 45000.75, 45291.999988, 59.0, 60.0, 61.0, 0.25, 0.999988426,
        )
        val CODES = listOf(
            "General", "0", "0.0", "0.00", "0.000", "#", "#.#", "#.##", "#,##0", "#,##0.00", "#,###", "0,0", "#,##0.0#", "??0.0?",
            "000", "00000", "000.000", "0%", "0.0%", "0.00%", "#%", "0.00E+00", "0.0E+0", "##0.0E+0", "0E+00", "0.00E-00",
            "#,##0;(#,##0)", "#,##0.00;[Red](#,##0.00)", "0.00;-0.00;\"zero\"", "0;-0;;@", "[>100]0.0;[<0]\"neg\";0.000",
            "[Red]0.00", "[Blue]#,##0;[Red]-#,##0", "\"$\"#,##0", "\"$\"#,##0.00", "$#,##0.00", "#,##0.00\" EUR\"", "[$€-407]#,##0.00",
            "[$$-409]#,##0.00", "#,##0,", "#,##0,,", "0.0,", "#,##0,\"K\"", "0.0,,\"M\"", "\\(0\\)", "0\" units\"", "\"No. \"0",
            "_(* #,##0_);_(* (#,##0);_(* \"-\"_);_(@_)", "_($* #,##0.00_);_($* (#,##0.00);_($* \"-\"??_);_(@_)", "0_);(0)", "# ?/?", "# ??/??",
            "# ?/8", "?/?", "m/d/yyyy", "d-mmm-yy", "d-mmm", "mmm-yy", "yyyy-mm-dd", "dd/mm/yyyy", "mm/dd/yy", "dddd, mmmm d, yyyy",
            "ddd d mmm yyyy", "mmmm yyyy", "mmmmm", "yy", "yyyy", "d", "dd", "h:mm", "hh:mm", "h:mm:ss", "hh:mm:ss", "h:mm AM/PM",
            "h:mm:ss AM/PM", "hh:mm A/P", "m/d/yyyy h:mm", "yyyy-mm-dd hh:mm:ss", "yyyy-mm-dd\"T\"hh:mm:ss", "[h]:mm", "[h]:mm:ss",
            "[mm]:ss", "[ss]", "mm:ss", "mm:ss.0", "h:mm:ss.00", "ss.000", "@", "0.00;@", "[$-409]d-mmm-yy", "[$-F800]dddd, mmmm dd, yyyy",
            "[$-409]h:mm AM/PM", "0.0##", "#.0", ".00", "0.", "#,#", "0 \"x\" 0", "00-00-00", "(000) 000-0000", "0.00 %",
            "# ?/10", "# ??/100", "# ?/20", "#,##0 ?/?", "General;[Red]-General", "General\" kg\"", "\"x\"General",
            "[>=1000]0.0,\"K\";0", "[>=1000000]0.0,,\"M\";[>=1000]0.0,\"K\";0", "[s]", "[m]", "[hh]", "[s].00",
        )
        val BUILTIN_IDS = (0..22).toList() + (37..49).toList()

        /** Built-in format ids that POI formats differently from Excel, with the reason. */
        val BUILTIN_DIFFERS = mapOf(
            14 to "Excel shows the short date of the system with a four-digit year; POI has m/d/yy",
            22 to "Excel shows the short date of the system with a four-digit year; POI has m/d/yy",
            41 to "POI leaves out the padding of the accounting format",
            42 to "POI shows the fill character of the accounting format",
            43 to "POI shows the fill character and a 0 for ??",
            44 to "POI shows the fill character and a 0 for ??",
        )

        /** Format codes that POI formats differently from Excel, with what POI does. */
        val POI_DIFFERS = mapOf(
            "#" to "POI shows 0 where # shows no digit",
            "#.#" to "POI shows 0 where # shows no digit, and drops a point with no decimals after it",
            "#.##" to "POI shows 0 where # shows no digit, and drops a point with no decimals after it",
            "#,###" to "POI shows 0 where # shows no digit",
            "#%" to "POI shows 0 where # shows no digit",
            "#,#" to "POI puts a separator after every digit",
            "0,0" to "POI shows the grouping comma as text",
            "??0.0?" to "POI shows ? as text",
            "##0.0E+0" to "POI drops the decimals of engineering notation",
            "0;-0;;@" to "POI shows 0.0 for an empty zero section",
            "0.0," to "POI rounds before it divides by 1,000",
            "#,##0,\"K\"" to "POI ignores the scaling comma before text",
            "0.0,,\"M\"" to "POI ignores the scaling commas before text",
            "\"No. \"0" to "POI moves text that stands before the digits",
            "0 \"x\" 0" to "POI moves text that stands between the digits",
            "00-00-00" to "POI moves text that stands between the digits",
            "(000) 000-0000" to "POI moves text that stands between the digits",
            "_(* #,##0_);_(* (#,##0);_(* \"-\"_);_(@_)" to "POI leaves out the padding of the accounting format",
            "_($* #,##0.00_);_($* (#,##0.00);_($* \"-\"??_);_(@_)" to "POI shows the fill character and a 0 for ??",
            "hh:mm A/P" to "POI shows AM and PM for A/P",
            "yyyy-mm-dd\"T\"hh:mm:ss" to "POI keeps the quotes of text in a date",
            "0.00;@" to "POI uses the text section for a negative number",
            "@" to "POI writes a large number as 1.23457E11 without the plus sign",
            "# ?/?" to "POI picks a fraction that is further from the value",
            "# ??/??" to "POI and this project pick different two-digit fractions",
            "?/?" to "POI shows a whole number without its denominator",
            "#,##0 ?/?" to "POI does not group the whole number of a fraction, and picks a fraction that is further from the value",
            "General;[Red]-General" to "POI's DataFormatter does not apply General in a code with more than one section",
            "General\" kg\"" to "POI's DataFormatter does not apply General in a section with other text",
            "\"x\"General" to "POI's DataFormatter does not apply General in a section with other text",
            "[s].00" to "POI shows an elapsed time with decimals as text",
            "[$-F800]dddd, mmmm dd, yyyy" to "POI applies the code, where Excel shows the long date of the system",
        )

        /** What Excel shows for the codes of [POI_DIFFERS], as code, value and text. */
        val EXPECTED = listOf(
            Triple("#", 0.0, ""), Triple("#", 12.0, "12"), Triple("#", 0.004, ""),
            Triple("#.#", 0.5, ".5"), Triple("#.#", 1.0, "1."), Triple("#.#", 0.0, "."), Triple("#.#", 123.456, "123.5"),
            Triple("#.##", 0.005, ".01"), Triple("#.##", 1234.5678, "1234.57"),
            Triple("#,###", 0.0, ""), Triple("#,###", 1234567.891, "1,234,568"),
            Triple("#%", 0.0, "%"), Triple("#%", 0.25, "25%"),
            Triple("#,#", 12.0, "12"), Triple("#,#", 1234.5678, "1,235"),
            Triple("0,0", 1.0, "01"), Triple("0,0", 1234.5678, "1,235"),
            Triple("??0.0?", 1.0, "  1.0 "), Triple("??0.0?", 123.456, "123.46"), Triple("??0.0?", 12.0, " 12.0 "),
            Triple("##0.0E+0", 0.5, "500.0E-3"), Triple("##0.0E+0", 1234.5678, "1.2E+3"), Triple("##0.0E+0", 12345.6789, "12.3E+3"),
            Triple("0;-0;;@", 0.0, ""), Triple("0;-0;;@", -1.0, "-1"), Triple("0;-0;;@", 12.0, "12"),
            Triple("0.0,", 36526.0, "36.5"), Triple("0.0,", 59.0, "0.1"),
            Triple("#,##0,\"K\"", 1234567.891, "1,235K"), Triple("#,##0,\"K\"", 0.0, "0K"),
            Triple("0.0,,\"M\"", 1234567.891, "1.2M"),
            Triple("\"No. \"0", 12.0, "No. 12"), Triple("\"No. \"0", -1.0, "-No. 1"),
            Triple("0 \"x\" 0", 12.0, "1 x 2"), Triple("0 \"x\" 0", 123.456, "12 x 3"),
            Triple("00-00-00", 123456.0, "12-34-56"), Triple("00-00-00", 1.0, "00-00-01"),
            Triple("(000) 000-0000", 5551234567.0, "(555) 123-4567"),
            Triple("_(* #,##0_);_(* (#,##0);_(* \"-\"_);_(@_)", 1234.5678, " 1,235 "), Triple("_(* #,##0_);_(* (#,##0);_(* \"-\"_);_(@_)", -12.0, " (12)"),
            Triple("_(* #,##0_);_(* (#,##0);_(* \"-\"_);_(@_)", 0.0, " - "),
            Triple("_($* #,##0.00_);_($* (#,##0.00);_($* \"-\"??_);_(@_)", 1234.5678, " $1,234.57 "),
            Triple("_($* #,##0.00_);_($* (#,##0.00);_($* \"-\"??_);_(@_)", 0.0, " $-   "),
            Triple("hh:mm A/P", 0.75, "06:00 P"), Triple("hh:mm A/P", 0.25, "06:00 A"),
            Triple("yyyy-mm-dd\"T\"hh:mm:ss", 45000.75, "2023-03-15T18:00:00"),
            Triple("0.00;@", 12.0, "12.00"), Triple("0.00;@", -1.0, "-1.00"),
            Triple("@", 12.0, "12"), Triple("@", 0.5, "0.5"), Triple("@", 1.23456789012E11, "1.23457E+11"),
            Triple("# ?/?", 0.5, "1/2"), Triple("# ?/?", 1.5, "1 1/2"), Triple("# ?/?", 12.0, "12"), Triple("# ?/?", 123.456, "123 4/9"),
            Triple("# ??/??", 0.25, "1/4"), Triple("# ??/??", 2.5, "2 1/2"),
            Triple("?/?", 0.5, "1/2"), Triple("?/?", 1.5, "3/2"), Triple("?/?", 12.0, "12/1"),
            Triple("#,##0 ?/?", 1234.5, "1,234 1/2"), Triple("#,##0 ?/?", 100.0, "100"), Triple("#,##0 ?/?", 123.456, "123 4/9"),
            Triple("General;[Red]-General", -1.5, "-1.5"), Triple("General;[Red]-General", 1.5, "1.5"),
            Triple("General\" kg\"", 1.5, "1.5 kg"), Triple("General\" kg\"", -1.5, "-1.5 kg"),
            Triple("\"x\"General", 1.5, "x1.5"),
            Triple("[s].00", 1.0, "86400.00"), Triple("[s].00", 0.5, "43200.00"),
            Triple("[$-F800]dddd, mmmm dd, yyyy", 45000.0, "Wednesday, March 15, 2023"),
        )

        /** What Excel shows for the built-in ids of [BUILTIN_DIFFERS], as id, value and text. */
        val EXPECTED_BUILTIN = listOf(
            Triple(14, 45000.0, "3/15/2023"), Triple(22, 45000.75, "3/15/2023 18:00"),
            Triple(41, 1234.5678, " 1,235 "), Triple(41, -12.0, " (12)"), Triple(41, 0.0, " - "),
            Triple(42, 1234.5678, " $1,235 "), Triple(42, -12.0, " $(12)"),
            Triple(43, 1234.5678, " 1,234.57 "), Triple(43, 0.0, " -   "),
            Triple(44, 1234.5678, " $1,234.57 "), Triple(44, -1234.5678, " $(1,234.57)"),
        )
    }
}
