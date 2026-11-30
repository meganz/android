package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import java.text.DateFormatSymbols
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

/**
 * The conventions of a region that Excel applies to numbers and dates: the decimal and grouping
 * separators, the AM and PM markers, and the built-in formats whose code depends on the region
 * (the short date, the long date, the time and the currency formats).
 *
 * The digits stay Latin also for a region that writes other digits, because Excel shows the
 * numbers of a cell with Latin digits.
 */
internal class RegionalFormats(val locale: Locale) {
    private val symbols = DecimalFormatSymbols.getInstance(latinDigits(locale))

    val decimalSeparator: Char = symbols.decimalSeparator
    val groupingSeparator: Char = symbols.groupingSeparator

    /** The code of built-in id 14, the short date of the region with a four-digit year, as Excel shows it. */
    val shortDateCode: String = excelDateCode(localizedPattern(FormatStyle.SHORT, null), fourDigitYear = true) ?: US_SHORT_DATE

    /** The code of `[$-F800]`, the long date of the region. */
    val longDateCode: String = excelDateCode(localizedPattern(FormatStyle.FULL, null), fourDigitYear = true) ?: US_LONG_DATE

    /** The code of `[$-F400]`, the time of the region. */
    val timeCode: String = excelDateCode(localizedPattern(null, FormatStyle.MEDIUM), fourDigitYear = true) ?: US_TIME

    /** The code of built-in id 22, the short date and the time. */
    val dateTimeCode: String = "$shortDateCode h:mm"

    private val currencyCodes: Map<Int, String> = currencyCodes(locale, symbols)

    /** Excel uses the East Asian built-in dates and times of the region of the computer, so the list follows [locale]; all other regions get the Japanese list. */
    private val eastAsianDates: Map<Int, String> = when {
        locale.language == "ko" -> KOREAN_DATES
        locale.language == "zh" && isTraditionalChinese(locale) -> TRADITIONAL_CHINESE_DATES
        locale.language == "zh" -> SIMPLIFIED_CHINESE_DATES
        else -> JAPANESE_DATES
    }

    /** The code of a built-in id that depends on the region, or null when the code of the id does not depend on the region. */
    fun builtinCode(id: Int): String? = when (id) {
        SHORT_DATE_ID -> shortDateCode
        DATE_TIME_ID -> dateTimeCode
        else -> currencyCodes[id] ?: eastAsianDates[id]
    }

    private fun localizedPattern(date: FormatStyle?, time: FormatStyle?): String? = try {
        DateTimeFormatterBuilder.getLocalizedDateTimePattern(date, time, IsoChronology.INSTANCE, locale)
    } catch (e: IllegalArgumentException) {
        null
    }

    companion object {
        /**
         * The AM and PM markers of [locale]. Windows writes "AM" and "PM" in capitals for every
         * English region, where the locale data of some regions (en-GB, en-AU) has "am" and "pm".
         */
        fun amPm(locale: Locale): List<String> =
            DateFormatSymbols.getInstance(locale).amPmStrings.map { if (it == "am" || it == "pm") it.uppercase(Locale.ROOT) else it }

        /** [locale] with Latin digits, so that its separators are the ones that go with Latin digits. */
        fun latinDigits(locale: Locale): Locale = Locale.Builder().setLocale(locale).setUnicodeLocaleKeyword("nu", "latn").build()

        /**
         * The Excel code of a date and time pattern of `java.time`, such as "dd/MM/y" or
         * "h:mm:ss a", or null for a pattern that has no date or time field.
         */
        fun excelDateCode(pattern: String?, fourDigitYear: Boolean): String? {
            pattern ?: return null
            val out = StringBuilder()
            var hasField = false
            var i = 0
            while (i < pattern.length) {
                val c = pattern[i]
                if (c == '\'') {
                    val end = pattern.indexOf('\'', i + 1).let { if (it < 0) pattern.length else it }
                    // Two quotes in a row are one quote character.
                    val text = if (end == i + 1) "'" else pattern.substring(i + 1, end)
                    out.append('"').append(text.replace("\"", "")).append('"')
                    i = end + 1
                    continue
                }
                // Only the Latin letters are fields. Other letters, such as the 年 of a Japanese date, are text.
                if (c !in 'a'..'z' && c !in 'A'..'Z') {
                    // Excel reads a digit or a backslash in a date code as part of the code, so they are escaped.
                    if (c.isDigit() || c == '\\') out.append('\\')
                    out.append(if (c == NARROW_NO_BREAK_SPACE || c == NO_BREAK_SPACE) ' ' else c)
                    i++
                    continue
                }
                var count = 1
                while (i + count < pattern.length && pattern[i + count] == c) count++
                val field = when (c) {
                    'y', 'u' -> if (fourDigitYear || count != 2) "yyyy" else "yy"
                    'M', 'L' -> "m".repeat(count.coerceAtMost(5))
                    'd' -> "d".repeat(count.coerceAtMost(2))
                    'E', 'c', 'e' -> if (count >= 4) "dddd" else "ddd"
                    'h', 'H', 'K', 'k' -> "h".repeat(count.coerceAtMost(2))
                    'm' -> "mm"
                    's' -> "ss"
                    'a', 'b', 'B' -> "AM/PM"
                    else -> ""
                }
                if (field.isNotEmpty()) hasField = true
                out.append(field)
                i += count
            }
            return out.toString().trim().takeIf { hasField }
        }

        /** The locale of a Windows locale id (LCID), as format codes write it in `[$-407]`, or null for an id that is not known. */
        fun ofWindowsId(lcid: Int): Locale? {
            val language = lcid and LANGUAGE_MASK
            WINDOWS_LOCALES[language]?.let { return Locale.forLanguageTag(it) }
            // For a sublanguage that is not in the table, use the locale of its primary language, so that the names of months and days stay in that language.
            val primary = language and PRIMARY_LANGUAGE_MASK
            return WINDOWS_LOCALES.entries.firstOrNull { (it.key and PRIMARY_LANGUAGE_MASK) == primary }
                ?.let { Locale.forLanguageTag(it.value.substringBefore('-')) }
        }

        /**
         * The currency formats of [locale]: the symbol before or after the number, as the currency
         * format of the region puts it. The United States keep the codes of Excel's built-ins.
         */
        private fun currencyCodes(locale: Locale, symbols: DecimalFormatSymbols): Map<Int, String> {
            // A locale without a country, or with a country that has no currency, has the generic sign ¤, which Excel never shows.
            val currency = symbols.currency
            if (locale.country == "US" || currency == null || currency.currencyCode == NO_CURRENCY || symbols.currencySymbol == GENERIC_CURRENCY) return emptyMap()
            val pattern = (NumberFormat.getCurrencyInstance(latinDigits(locale)) as? DecimalFormat)?.toPattern() ?: return emptyMap()
            val symbol = symbols.currencySymbol
            val positive = pattern.substringBefore(';')
            val firstDigit = positive.indexOfFirst { it == '#' || it == '0' }
            if (firstDigit < 0 || !positive.contains('¤')) return emptyMap()
            val before = positive.indexOf('¤') < firstDigit
            val spaced = positive.any { it == ' ' || it == NO_BREAK_SPACE || it == NARROW_NO_BREAK_SPACE }
            val quoted = "\"" + symbol.replace("\"", "") + "\""
            val pre = if (before) quoted + (if (spaced) " " else "") else ""
            val post = if (before) "" else (if (spaced) " " else "") + quoted
            // The negative pattern of the region can put the minus sign between the symbol and the number, as in "€ -1.234,50".
            val negativePattern = pattern.substringAfter(';', "")
            val minusAfterSymbol = before && negativePattern.indexOf('-') > negativePattern.indexOf('¤') && negativePattern.indexOf('¤') >= 0
            fun plain(number: String, color: String) =
                if (minusAfterSymbol) "$pre$number$post;$color$pre-$number$post" else "$pre$number$post;$color-$pre$number$post"
            fun accounting(number: String, zero: String) =
                "_-$pre* $number${post}_-;-$pre* $number${post}_-;_-$pre* \"-\"$zero${post}_-;_-@_-"
            return mapOf(
                5 to plain("#,##0", ""),
                6 to plain("#,##0", "[Red]"),
                7 to plain("#,##0.00", ""),
                8 to plain("#,##0.00", "[Red]"),
                42 to accounting("#,##0", ""),
                44 to accounting("#,##0.00", "??"),
            )
        }

        private fun isTraditionalChinese(locale: Locale): Boolean =
            locale.script == "Hant" || (locale.script.isEmpty() && locale.country in TRADITIONAL_CHINESE_COUNTRIES)

        private const val SHORT_DATE_ID = 14
        private const val DATE_TIME_ID = 22
        private const val US_SHORT_DATE = "m/d/yyyy"
        private const val US_LONG_DATE = "dddd, mmmm d, yyyy"
        private const val US_TIME = "h:mm:ss AM/PM"
        private const val NO_BREAK_SPACE = '\u00A0'
        private const val NARROW_NO_BREAK_SPACE = '\u202F'
        private const val LANGUAGE_MASK = 0xFFFF
        private const val NO_CURRENCY = "XXX"
        private const val GENERIC_CURRENCY = "¤"
        private val TRADITIONAL_CHINESE_COUNTRIES = setOf("TW", "HK", "MO")
        private const val PRIMARY_LANGUAGE_MASK = 0x3FF

        /*
         * The built-in ids that East Asian versions of Excel use for dates and times without a
         * `numFmt` element (ECMA-376 Part 1, 18.8.30). The era formats of Japan and Taiwan are
         * shown with the year of the Gregorian calendar, and 上午/下午 with the AM and PM markers of
         * the locale, which are the same words.
         */
        private val JAPANESE_DATES: Map<Int, String> = run {
            val date = "yyyy/m/d"
            val yearMonthDay = "yyyy\"年\"m\"月\"d\"日\""
            val yearMonth = "yyyy\"年\"m\"月\""
            val monthDay = "m\"月\"d\"日\""
            mapOf(
                27 to date, 28 to yearMonthDay, 29 to yearMonthDay, 30 to "m/d/yy", 31 to yearMonthDay,
                32 to "h\"時\"mm\"分\"", 33 to "h\"時\"mm\"分\"ss\"秒\"", 34 to yearMonth, 35 to monthDay, 36 to date,
                50 to date, 51 to yearMonthDay, 52 to yearMonth, 53 to monthDay, 54 to yearMonthDay,
                55 to yearMonth, 56 to monthDay, 57 to date, 58 to yearMonthDay,
            )
        }

        private val SIMPLIFIED_CHINESE_DATES: Map<Int, String> = run {
            val yearMonth = "yyyy\"年\"m\"月\""
            val monthDay = "m\"月\"d\"日\""
            val time = "AM/PMh\"时\"mm\"分\""
            val timeSeconds = "AM/PMh\"时\"mm\"分\"ss\"秒\""
            mapOf(
                27 to yearMonth, 28 to monthDay, 29 to monthDay, 30 to "m-d-yy", 31 to "yyyy\"年\"m\"月\"d\"日\"",
                32 to "h\"时\"mm\"分\"", 33 to "h\"时\"mm\"分\"ss\"秒\"", 34 to time, 35 to timeSeconds, 36 to yearMonth,
                50 to yearMonth, 51 to monthDay, 52 to yearMonth, 53 to monthDay, 54 to monthDay,
                55 to time, 56 to timeSeconds, 57 to yearMonth, 58 to monthDay,
            )
        }

        private val TRADITIONAL_CHINESE_DATES: Map<Int, String> = run {
            val date = "yyyy/m/d"
            val yearMonthDay = "yyyy\"年\"m\"月\"d\"日\""
            val time = "AM/PMhh\"時\"mm\"分\""
            val timeSeconds = "AM/PMhh\"時\"mm\"分\"ss\"秒\""
            mapOf(
                27 to date, 28 to yearMonthDay, 29 to yearMonthDay, 30 to "m/d/yy", 31 to yearMonthDay,
                32 to "hh\"時\"mm\"分\"", 33 to "hh\"時\"mm\"分\"ss\"秒\"", 34 to time, 35 to timeSeconds, 36 to date,
                50 to date, 51 to yearMonthDay, 52 to time, 53 to timeSeconds, 54 to yearMonthDay,
                55 to time, 56 to timeSeconds, 57 to date, 58 to yearMonthDay,
            )
        }

        private val KOREAN_DATES: Map<Int, String> = run {
            val yearMonthDay = "yyyy\"年\" mm\"月\" dd\"日\""
            val monthDay = "mm-dd"
            val date = "yyyy-mm-dd"
            mapOf(
                27 to yearMonthDay, 28 to monthDay, 29 to monthDay, 30 to "mm-dd-yy", 31 to "yyyy\"년\" mm\"월\" dd\"일\"",
                32 to "h\"시\" mm\"분\"", 33 to "h\"시\" mm\"분\" ss\"초\"", 34 to date, 35 to date, 36 to yearMonthDay,
                50 to yearMonthDay, 51 to monthDay, 52 to date, 53 to date, 54 to monthDay,
                55 to date, 56 to date, 57 to yearMonthDay, 58 to monthDay,
            )
        }

        /** The Windows locale ids that Office writes most often, by their language id. */
        private val WINDOWS_LOCALES: Map<Int, String> = mapOf(
            0x0409 to "en-US", 0x0809 to "en-GB", 0x0C09 to "en-AU", 0x1009 to "en-CA", 0x1409 to "en-NZ", 0x1809 to "en-IE",
            0x4009 to "en-IN", 0x0407 to "de-DE", 0x0807 to "de-CH", 0x0C07 to "de-AT", 0x040C to "fr-FR", 0x080C to "fr-BE",
            0x0C0C to "fr-CA", 0x100C to "fr-CH", 0x0410 to "it-IT", 0x0810 to "it-CH", 0x0C0A to "es-ES", 0x040A to "es-ES",
            0x080A to "es-MX", 0x2C0A to "es-AR", 0x0416 to "pt-BR", 0x0816 to "pt-PT", 0x0413 to "nl-NL", 0x0813 to "nl-BE",
            0x0419 to "ru-RU", 0x0422 to "uk-UA", 0x0415 to "pl-PL", 0x0405 to "cs-CZ", 0x041B to "sk-SK", 0x040E to "hu-HU",
            0x0418 to "ro-RO", 0x0402 to "bg-BG", 0x041A to "hr-HR", 0x0424 to "sl-SI", 0x0408 to "el-GR", 0x041F to "tr-TR",
            0x041D to "sv-SE", 0x0406 to "da-DK", 0x0414 to "nb-NO", 0x040B to "fi-FI", 0x0425 to "et-EE", 0x0426 to "lv-LV",
            0x0427 to "lt-LT", 0x0411 to "ja-JP", 0x0412 to "ko-KR", 0x0804 to "zh-CN", 0x0404 to "zh-TW", 0x0C04 to "zh-HK",
            0x041E to "th-TH", 0x042A to "vi-VN", 0x0421 to "id-ID", 0x043E to "ms-MY", 0x0464 to "fil-PH", 0x0439 to "hi-IN",
            0x0445 to "bn-IN", 0x0401 to "ar-SA", 0x0C01 to "ar-EG", 0x040D to "he-IL", 0x0429 to "fa-IR",
        )
    }
}
