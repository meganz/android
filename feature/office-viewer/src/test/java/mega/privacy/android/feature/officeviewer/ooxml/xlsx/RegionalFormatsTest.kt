package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.Locale
import java.util.stream.Stream

/**
 * The regional texts come from the CLDR data of the JVM. Android uses ICU, whose patterns can
 * differ slightly, so these tests cannot detect a difference that occurs only on a device. The expected texts are the
 * ones that Excel shows in the same region.
 */
internal class RegionalFormatsTest {

    @ParameterizedTest(name = "{0}")
    @MethodSource("regions")
    fun `test that format uses the separators and the short date of the region`(tag: String, number: String, shortDate: String) {
        val formatter = NumberFormatter(date1904 = false, locale = Locale.forLanguageTag(tag))

        assertThat(formatter.format(1234.5, 4, null).text).isEqualTo(number)
        assertThat(formatter.format(45000.0, 14, null).text).isEqualTo(shortDate)
    }

    @Test
    fun `test that format keeps the codes of Excel for the United States`() {
        val formatter = NumberFormatter(date1904 = false, locale = Locale.US)

        assertThat(formatter.format(45000.75, 22, null).text).isEqualTo("3/15/2023 18:00")
        assertThat(formatter.format(1234.5, 7, null).text).isEqualTo("$1,234.50 ")
        assertThat(formatter.format(1.5, 0, null).text).isEqualTo("1.5")
    }

    @Test
    fun `test that format shows General and decimals of seconds with the decimal separator of the region`() {
        val formatter = NumberFormatter(date1904 = false, locale = Locale.GERMANY)

        assertThat(formatter.format(1.5, 0, null).text).isEqualTo("1,5")
        assertThat(formatter.format(1.23456789012E11, 0, null).text).isEqualTo("1,23457E+11")
        assertThat(formatter.format(0.5 / 86_400, 164, "ss.00").text).isEqualTo("00,50")
        assertThat(formatter.generalToFit(5715.0464) { it.length <= 7 }).isEqualTo("5715,05")
    }

    @Test
    fun `test that format puts the currency symbol of the region where the region puts it`() {
        val germany = NumberFormatter(date1904 = false, locale = Locale.GERMANY)
        val britain = NumberFormatter(date1904 = false, locale = Locale.UK)

        assertThat(germany.format(1234.5, 7, null).text).isEqualTo("1.234,50 €")
        assertThat(germany.format(-1234.5, 8, null).text).isEqualTo("-1.234,50 €")
        assertThat(germany.format(-1234.5, 8, null).color).isEqualTo(0xFFFF0000.toInt())
        assertThat(britain.format(1234.5, 5, null).text).isEqualTo("£1,235")
    }

    @Test
    fun `test that format uses the month and day names of the region`() {
        val formatter = NumberFormatter(date1904 = false, locale = Locale.FRANCE)

        assertThat(formatter.format(45000.0, 164, "dddd d mmmm yyyy").text).isEqualTo("mercredi 15 mars 2023")
    }

    @Test
    fun `test that format uses the language of a locale id in the code for names`() {
        val formatter = NumberFormatter(date1904 = false, locale = Locale.US)

        assertThat(formatter.format(45000.0, 164, "[$-407]dddd, d. mmmm yyyy").text).isEqualTo("Mittwoch, 15. März 2023")
        assertThat(formatter.format(45000.0, 164, "[$-40C]mmmm").text).isEqualTo("mars")
        // A sublanguage that the table does not have gives the names of its language.
        assertThat(formatter.format(45000.0, 164, "[$-1407]mmmm").text).isEqualTo("März")
        assertThat(formatter.format(1234.5, 164, "[$€-407]#,##0.00").text).isEqualTo("€1,234.50")
    }

    @Test
    fun `test that format shows the system long date and time of the region`() {
        val us = NumberFormatter(date1904 = false, locale = Locale.US)
        val germany = NumberFormatter(date1904 = false, locale = Locale.GERMANY)

        assertThat(us.format(45000.75, 164, "[$-F800]dddd, mmmm dd, yyyy").text).isEqualTo("Wednesday, March 15, 2023")
        assertThat(us.format(45000.75, 164, "[$-x-sysdate]dddd, mmmm dd, yyyy").text).isEqualTo("Wednesday, March 15, 2023")
        assertThat(us.format(45000.75, 164, "[$-F400]h:mm:ss AM/PM").text).isEqualTo("6:00:00 PM")
        assertThat(germany.format(45000.75, 164, "[$-F800]dddd, mmmm dd, yyyy").text).isEqualTo("Mittwoch, 15. März 2023")
        assertThat(germany.format(45000.75, 164, "[$-x-systime]h:mm:ss AM/PM").text).isEqualTo("18:00:00")
    }

    @Test
    fun `test that format shows the East Asian built-in dates as dates`() {
        val formatter = NumberFormatter(date1904 = false, locale = Locale.JAPAN)

        assertThat(formatter.format(45000.0, 31, null).text).isEqualTo("2023年3月15日")
        assertThat(formatter.format(45000.0, 57, null).text).isEqualTo("2023/3/15")
        assertThat(formatter.format(0.75, 32, null).text).isEqualTo("18時00分")
    }

    @Test
    fun `test that format uses the currency codes of Excel for a locale without a currency`() {
        for (locale in listOf(Locale.forLanguageTag("es-419"), Locale.forLanguageTag("en"))) {
            assertThat(NumberFormatter(date1904 = false, locale = locale).format(1234.5, 7, null).text).isEqualTo("$1,234.50 ")
        }
    }

    @Test
    fun `test that format puts the minus sign of a negative amount where the region puts it`() {
        val australia = NumberFormatter(date1904 = false, locale = Locale.forLanguageTag("en-AU"))
        val netherlands = NumberFormatter(date1904 = false, locale = Locale.forLanguageTag("nl-NL"))

        assertThat(australia.format(-1234.5, 7, null).text).isEqualTo("-$1,234.50")
        assertThat(netherlands.format(-1234.5, 7, null).text).isEqualTo("€ -1.234,50")
    }

    @Test
    fun `test that format shows AM and PM in capitals for an English region`() {
        val formatter = NumberFormatter(date1904 = false, locale = Locale.UK)

        assertThat(formatter.format(0.75, 18, null).text).isEqualTo("6:00 PM")
    }

    @Test
    fun `test that format shows A and P for the A and P code in every region`() {
        val formatter = NumberFormatter(date1904 = false, locale = Locale.JAPAN)

        assertThat(formatter.format(0.75, 164, "h:mm A/P").text).isEqualTo("6:00 P")
        assertThat(formatter.format(0.25, 164, "h:mm A/P").text).isEqualTo("6:00 A")
    }

    @Test
    fun `test that format uses the East Asian built-in dates and times of the region`() {
        assertThat(NumberFormatter(date1904 = false, locale = Locale.CHINA).format(0.75, 55, null).text).isEqualTo("下午6时00分")
        assertThat(NumberFormatter(date1904 = false, locale = Locale.TAIWAN).format(0.75, 34, null).text).isEqualTo("下午06時00分")
        assertThat(NumberFormatter(date1904 = false, locale = Locale.KOREA).format(0.75, 32, null).text).isEqualTo("18시 00분")
        assertThat(NumberFormatter(date1904 = false, locale = Locale.KOREA).format(45000.0, 34, null).text).isEqualTo("2023-03-15")
    }

    @Test
    fun `test that format uses Latin digits for a region that writes other digits`() {
        val formatter = NumberFormatter(date1904 = false, locale = Locale.forLanguageTag("ar-EG"))

        assertThat(formatter.format(1234.5, 4, null).text).isEqualTo("1,234.50")
    }

    @Test
    fun `test that excelDateCode turns a pattern of java time into an Excel code`() {
        assertThat(RegionalFormats.excelDateCode("dd/MM/y", fourDigitYear = true)).isEqualTo("dd/mm/yyyy")
        assertThat(RegionalFormats.excelDateCode("EEEE, MMMM d, y", fourDigitYear = true)).isEqualTo("dddd, mmmm d, yyyy")
        assertThat(RegionalFormats.excelDateCode("h:mm:ss a", fourDigitYear = true)).isEqualTo("h:mm:ss AM/PM")
        assertThat(RegionalFormats.excelDateCode("d 'de' MMMM 'de' y", fourDigitYear = true)).isEqualTo("d \"de\" mmmm \"de\" yyyy")
        assertThat(RegionalFormats.excelDateCode("y年M月d日", fourDigitYear = true)).isEqualTo("yyyy年m月d日")
        assertThat(RegionalFormats.excelDateCode("'text'", fourDigitYear = true)).isNull()
    }

    @Test
    fun `test that ofWindowsId gives the locale of a Windows locale id`() {
        assertThat(RegionalFormats.ofWindowsId(0x0407)).isEqualTo(Locale.forLanguageTag("de-DE"))
        assertThat(RegionalFormats.ofWindowsId(0x0411)).isEqualTo(Locale.forLanguageTag("ja-JP"))
        assertThat(RegionalFormats.ofWindowsId(0x1010409)).isEqualTo(Locale.forLanguageTag("en-US"))
        assertThat(RegionalFormats.ofWindowsId(0xF800)).isNull()
    }

    private companion object {
        @JvmStatic
        fun regions(): Stream<Arguments> = Stream.of(
            Arguments.of("en-US", "1,234.50", "3/15/2023"),
            Arguments.of("en-GB", "1,234.50", "15/03/2023"),
            Arguments.of("de-DE", "1.234,50", "15.03.2023"),
            Arguments.of("ja-JP", "1,234.50", "2023/03/15"),
            Arguments.of("it-IT", "1.234,50", "15/03/2023"),
        )
    }
}
