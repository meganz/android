package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import mega.privacy.android.feature.officeviewer.ooxml.toFiniteDoubleOrNull
import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10

/**
 * Result of formatting: the text and the colour that a section with a colour such as `[Red]` sets, if any.
 * [isGeneral] is true for a number in the General format, which Excel shortens to fit its column
 * (see [NumberFormatter.generalToFit]) where other formats show ####.
 */
internal data class Formatted(val text: String, val color: Int? = null, val isGeneral: Boolean = false)

/**
 * Excel number formats for display: built-in ids, custom codes with sections, conditions,
 * colours, literals, thousands, decimals, percent, scientific, dates and times. A code it does
 * not understand falls back to General.
 *
 * An instance keeps the codes it has parsed in maps that are not synchronized, so it must be used
 * on one thread only. Each thread gets its own from [XlsxWorkbook.newFormatter].
 */
internal class NumberFormatter(private val date1904: Boolean, private val locale: Locale = Locale.US) {

    /**
     * The conventions of [locale]. Excel shows the separators, the built-in dates and currencies,
     * and the names of months and days of the region of the computer, not the region that wrote the file.
     */
    private val region = RegionalFormats(locale)

    fun format(value: Double, numFmtId: Int, code: String?): Formatted {
        // Excel takes a format code of at most 255 characters. A longer one in a file is not a format that Excel wrote.
        val fmt = code?.takeIf { it.length <= MAX_CODE_CHARS } ?: region.builtinCode(numFmtId) ?: BUILTIN[numFmtId] ?: "General"
        return try {
            formatCode(value, fmt)
        } catch (e: Exception) {
            // A code that this formatter cannot apply shows the value in General, as the KDoc of the class says.
            Formatted(general(value))
        }
    }

    /**
     * One section of a format code, parsed once: its text without colour and condition.
     * [nameLocale] is the locale of a locale id in the section (`[$-407]`), which sets the language
     * of the names of months and days and of the AM and PM markers.
     */
    private class Section(val text: String, val color: Int?, val condition: MatchResult?, val kind: Int, val names: Locale) {
        val isText = text.replace(QUOTED, "").contains('@')

        /** The AM and PM markers of [names], found once for the section and not for each cell. */
        val amPm: List<String> by lazy(LazyThreadSafetyMode.NONE) { RegionalFormats.amPm(names) }
    }

    /** Parsed sections by format code. Parsing uses regular expressions, which are slow on Android. */
    private val parsed = HashMap<String, List<Section>>()

    private fun sectionsOf(code: String): List<Section> = parsed.boundedGetOrPut(code) {
        splitSections(code).map { raw ->
            // A system long date or system time code is replaced by the format of the region, so the rest of the section is not used.
            val text = when (SYSTEM_FORMAT.find(raw)?.groupValues?.get(1)?.lowercase()) {
                "f800", "x-sysdate" -> region.longDateCode
                "f400", "x-systime" -> region.timeCode
                else -> raw.replace(COLOR, "").replace(CONDITION, "")
            }
            Section(
                text = text,
                color = COLOR.find(raw)?.groupValues?.get(1)?.let { COLORS[it.lowercase()] },
                condition = CONDITION.find(raw),
                kind = if (text.equals("General", ignoreCase = true)) KIND_GENERAL else if (isDate(text)) KIND_DATE else KIND_NUMBER,
                names = LOCALE_ID.find(raw)?.groupValues?.get(1)?.toIntOrNull(16)?.let(RegionalFormats::ofWindowsId) ?: locale,
            )
        }
    }

    private fun formatCode(value: Double, code: String): Formatted {
        if (code.isEmpty() || code.equals("General", ignoreCase = true)) return Formatted(general(value), isGeneral = true)
        // A section with "@" is for text. It is the last one, and numbers never use it.
        val sections = sectionsOf(code).filterNot { it.isText }.ifEmpty { return Formatted(general(value)) }
        var section = sections[0]
        var v = value
        var negativeHandled = false
        if (sections.any { it.condition != null }) {
            val picked = sections.firstOrNull { s -> s.condition?.let { matches(value, it) } ?: false }
                ?: sections.firstOrNull { it.condition == null } ?: sections[0]
            // Excel removes the minus sign only for the implicit negative section. A section that a
            // condition selects shows the value with its sign, unless its own text puts a sign there.
            section = picked
        } else if (value < 0 && sections.size >= 2) {
            section = sections[1]; v = -value; negativeHandled = true
        } else if (value == 0.0 && sections.size >= 3) {
            section = sections[2]
        }
        val text = when (section.kind) {
            KIND_GENERAL -> general(v)
            KIND_DATE -> date(v, section)
            else -> number(v, section.text, negativeHandled)
        }
        return Formatted(text, section.color, isGeneral = section.kind == KIND_GENERAL && !negativeHandled)
    }

    private fun matches(value: Double, m: MatchResult): Boolean {
        val op = m.groupValues[1]
        val n = m.groupValues[2].toFiniteDoubleOrNull() ?: return false
        return when (op) {
            ">" -> value > n; ">=" -> value >= n; "<" -> value < n; "<=" -> value <= n
            "=" -> value == n; "<>" -> value != n; else -> false
        }
    }

    /** Excel's General format in a default-width cell: up to about 11 characters, with the decimal separator of the region. */
    fun general(value: Double): String = localized(usGeneral(value))

    /** As [NumberFormatter.Companion.generalToFit], with the decimal separator of the region. */
    fun generalToFit(value: Double, fits: (String) -> Boolean): String? =
        Companion.generalToFit(value) { fits(localized(it)) }?.let(::localized)

    private fun localized(text: String): String =
        if (region.decimalSeparator == '.') text else text.replace('.', region.decimalSeparator)

    private fun usGeneral(value: Double): String {
        if (value == 0.0) return "0"
        if (value.isNaN() || value.isInfinite()) return "#NUM!"
        val a = abs(value)
        if (a >= 1e11 || a < 1e-9) {
            val s = String.format(Locale.US, "%.5E", value)
            val mant = s.substringBefore('E').trimEnd('0').trimEnd('.')
            val exp = s.substringAfter('E').toInt()
            return "${mant}E${if (exp < 0) "-" else "+"}${String.format(Locale.US, "%02d", abs(exp))}"
        }
        // Whole numbers, the common case, need no decimal arithmetic.
        if (a < 1e11 && value == Math.rint(value)) return value.toLong().toString()
        val intDigits = if (a < 1) 1 else floor(log10(a)).toInt() + 1
        val decimals = (10 - intDigits).coerceIn(0, 10)
        val bd = BigDecimal(value).setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString()
    }

    /** One piece of a number section. */
    private sealed class Tok {
        class Lit(val text: String) : Tok()
        class Digit(val c: Char) : Tok()
        class Exp(val plus: Boolean) : Tok()
        object Point : Tok()
        object Comma : Tok()
        object Slash : Tok()
        object At : Tok()
        object Percent : Tok()
    }

    private val decimalSeparator = region.decimalSeparator
    private val groupingSeparator = region.groupingSeparator

    /** Parsed tokens by section text. The map is not synchronized, because a formatter instance must be used on one thread only. */
    private val numberTokens = HashMap<String, List<Tok>>()

    private fun tokensOf(section: String): List<Tok> = numberTokens.boundedGetOrPut(section) {
        val toks = ArrayList<Tok>()
        var i = 0
        while (i < section.length) {
            val c = section[i]
            when {
                c == '"' -> {
                    val end = section.indexOf('"', i + 1).let { if (it < 0) section.length else it }
                    toks.add(Tok.Lit(section.substring(i + 1, end))); i = end + 1; continue
                }
                c == '\\' && i + 1 < section.length -> { toks.add(Tok.Lit(section[i + 1].toString())); i += 2; continue }
                // "_x" leaves a space as wide as x. "*x" fills the cell with x, which has no fixed length.
                c == '_' && i + 1 < section.length -> { toks.add(Tok.Lit(" ")); i += 2; continue }
                c == '*' && i + 1 < section.length -> { i += 2; continue }
                c == '[' -> {
                    val end = section.indexOf(']', i).let { if (it < 0) section.length - 1 else it }
                    val inner = section.substring(i + 1, end)
                    if (inner.startsWith("$")) toks.add(Tok.Lit(inner.removePrefix("$").substringBefore('-')))
                    i = end + 1; continue
                }
                c == '@' -> toks.add(Tok.At)
                // "General" with other text, such as General" kg", shows the value in General there.
                section.regionMatches(i, "General", 0, GENERAL.length, ignoreCase = true) -> {
                    toks.add(Tok.At)
                    i += GENERAL.length
                    continue
                }
                c == '0' || c == '#' || c == '?' -> toks.add(Tok.Digit(c))
                c == '.' -> toks.add(Tok.Point)
                c == ',' -> toks.add(Tok.Comma)
                c == '/' -> toks.add(Tok.Slash)
                c == '%' -> toks.add(Tok.Percent)
                (c == 'E' || c == 'e') && i + 1 < section.length && section[i + 1] in "+-" -> {
                    toks.add(Tok.Exp(section[i + 1] == '+')); i += 2; continue
                }
                else -> toks.add(Tok.Lit(c.toString()))
            }
            i++
        }
        toks
    }

    private fun literal(tok: Tok, value: Double): String = when (tok) {
        is Tok.Lit -> tok.text
        is Tok.Digit -> ""
        is Tok.Exp -> if (tok.plus) "E+" else "E-"
        Tok.Point -> "."
        Tok.Comma -> ","
        Tok.Slash -> "/"
        Tok.Percent -> "%"
        Tok.At -> general(value)
    }

    private fun number(value: Double, section: String, signHandled: Boolean): String {
        val toks = tokensOf(section)
        if (toks.none { it is Tok.Digit }) return toks.joinToString("") { literal(it, value) }
        if (value.isNaN() || value.isInfinite()) return general(value)
        val sign = if (value < 0 && !signHandled) "-" else ""
        // Excel keeps 15 significant decimal digits and rounds those, so that 9.995 with two
        // decimals gives 10.00 and a calculated 486076.5449999999 gives 486076.55. The binary
        // doubles are a little below these decimal values, so rounding the doubles directly gives
        // 9.99 and 486076.54.
        val magnitude = BigDecimal(abs(value).toString()).round(EXCEL_PRECISION).movePointRight(2 * toks.count { it === Tok.Percent })

        val slash = toks.indexOfFirst { it === Tok.Slash }
        if (slash > 0 && toks[slash - 1] is Tok.Digit && slash + 1 < toks.size) {
            fraction(magnitude.toDouble(), toks, slash)?.let { return sign + it }
        }
        val exp = toks.indexOfFirst { it is Tok.Exp }
        if (exp > 0) return sign + scientific(magnitude, toks, exp, value)
        return sign + place(magnitude, toks, value, scale = true)
    }

    /**
     * Puts the digits of [magnitude] into the digit places of [toks]: `0` always shows a digit,
     * `#` shows only digits that matter, and `?` shows a space in place of a digit that does not.
     * Text between the places stays where it is, so "000-00" shows 12345 as "123-45".
     *
     * @param scale true to divide by 1,000 for each comma that follows the last digit place
     */
    private fun place(magnitude: BigDecimal, toks: List<Tok>, value: Double, scale: Boolean): String {
        val point = toks.indexOfFirst { it === Tok.Point }.let { if (it < 0) toks.size else it }
        val firstInt = (0 until point).firstOrNull { toks[it] is Tok.Digit } ?: -1
        val lastInt = (0 until point).lastOrNull { toks[it] is Tok.Digit } ?: -1
        val lastDigit = toks.indexOfLast { it is Tok.Digit }
        fun scales(i: Int) = toks[i] === Tok.Comma && ((i < point && i > lastInt && lastInt >= 0) || i > lastDigit)
        val grouping = (firstInt + 1 until lastInt).any { toks[it] === Tok.Comma }
        val decimals = (point until toks.size).count { toks[it] is Tok.Digit }
        var scaled = magnitude
        if (scale) scaled = scaled.movePointLeft(3 * toks.indices.count { scales(it) })
        val plain = scaled.setScale(decimals, RoundingMode.HALF_UP).toPlainString()
        val whole = plain.substringBefore('.').trimStart('0')
        val frac = plain.substringAfter('.', "")

        // The whole part is filled from the right, because the leftmost place takes all the remaining digits.
        val left = ArrayList<String>()
        var pos = whole.length - 1
        var emitted = 0
        fun digit(c: Char) {
            left.add(if (grouping && emitted > 0 && emitted % 3 == 0) "$c$groupingSeparator" else c.toString())
            emitted++
        }
        if (firstInt < 0) while (pos >= 0) digit(whole[pos--])
        for (i in point - 1 downTo 0) {
            val tok = toks[i]
            when {
                tok is Tok.Digit -> when {
                    i == firstInt && pos >= 0 -> while (pos >= 0) digit(whole[pos--])
                    pos >= 0 -> digit(whole[pos--])
                    tok.c == '0' -> digit('0')
                    tok.c == '?' -> left.add(" ")
                }
                tok === Tok.Comma && (scales(i) || (i in firstInt..lastInt)) -> Unit
                else -> left.add(literal(tok, value))
            }
        }
        val out = StringBuilder()
        for (i in left.indices.reversed()) out.append(left[i])
        var next = 0
        for (i in point until toks.size) {
            val tok = toks[i]
            when {
                tok is Tok.Digit -> {
                    val c = frac.getOrElse(next) { '0' }
                    val matters = (next until frac.length).any { frac[it] != '0' }
                    next++
                    when {
                        tok.c == '0' || matters -> out.append(c)
                        tok.c == '?' -> out.append(' ')
                    }
                }
                tok === Tok.Comma && scales(i) -> Unit
                tok === Tok.Point && i == point -> out.append(decimalSeparator)
                else -> out.append(literal(tok, value))
            }
        }
        return out.toString()
    }

    /**
     * Scientific notation. With more than one digit place before the point ("##0.0E+0") the
     * exponent moves in steps of that many, which gives engineering notation.
     */
    private fun scientific(magnitude: BigDecimal, toks: List<Tok>, expIndex: Int, value: Double): String {
        val mantissa = toks.subList(0, expIndex)
        val point = mantissa.indexOfFirst { it === Tok.Point }.let { if (it < 0) mantissa.size else it }
        val step = (0 until point).count { mantissa[it] is Tok.Digit }.coerceAtLeast(1)
        val decimals = (point until mantissa.size).count { mantissa[it] is Tok.Digit }
        var exponent = 0
        var shown = magnitude
        if (magnitude.signum() != 0) {
            exponent = Math.floorDiv(magnitude.precision() - magnitude.scale() - 1, step) * step
            shown = magnitude.movePointLeft(exponent)
            // Rounding can carry into a new digit: 9.995 with two decimals becomes 10.00.
            if (shown.setScale(decimals, RoundingMode.HALF_UP) >= BigDecimal.TEN.pow(step)) {
                exponent += step
                shown = magnitude.movePointLeft(exponent)
            }
        }
        val out = StringBuilder(place(shown, mantissa, value, scale = false))
        val plus = (toks[expIndex] as Tok.Exp).plus
        out.append('E').append(if (exponent < 0) "-" else if (plus) "+" else "")
        val places = (expIndex + 1 until toks.size).count { toks[it] is Tok.Digit }.coerceAtLeast(1)
        out.append(abs(exponent).toString().padStart(places, '0'))
        for (i in expIndex + 1 until toks.size) if (toks[i] !is Tok.Digit) out.append(literal(toks[i], value))
        return out.toString()
    }

    /**
     * A fraction such as "# ?/?" (3 1/2) or "# ?/8" (3 4/8). The digit places after the slash set
     * the largest denominator, and digits written there set a fixed denominator. Null when the section is not a fraction.
     */
    private fun fraction(magnitude: Double, toks: List<Tok>, slash: Int): String? {
        // A double of 1e15 or more has no fraction digits left, and its whole part does not fit in a Long.
        if (magnitude >= MAX_FRACTION_VALUE) return BigDecimal(magnitude).setScale(0, RoundingMode.HALF_UP).toPlainString()
        var numStart = slash
        while (numStart > 0 && toks[numStart - 1] is Tok.Digit) numStart--
        var denEnd = slash + 1
        val fixed = StringBuilder()
        while (denEnd < toks.size) {
            val tok = toks[denEnd]
            // A fixed denominator starts with a digit from 1 to 9, which the tokenizer reads as a `Tok.Lit`. A 0 after that
            // digit is a `Tok.Digit`, but it is part of the fixed denominator, as in "?/10".
            val writtenZero = tok is Tok.Digit && tok.c == '0' && fixed.isNotEmpty()
            when {
                writtenZero -> {
                    fixed.append('0')
                    denEnd++
                }

                tok is Tok.Digit -> denEnd++
                tok is Tok.Lit && tok.text.isNotEmpty() && tok.text.all { it.isDigit() } -> {
                    fixed.append(tok.text)
                    denEnd++
                }

                else -> break
            }
        }
        val denPlaces = denEnd - slash - 1
        if (denPlaces == 0) return null
        val wholePlaces = (0 until numStart).filter { toks[it] is Tok.Digit }
        // A comma between the whole number places groups the thousands, as in "#,##0 ?/?".
        val grouping = wholePlaces.isNotEmpty() && (wholePlaces.first() + 1 until wholePlaces.last()).any { toks[it] === Tok.Comma }
        var whole = if (wholePlaces.isEmpty()) 0L else floor(magnitude).toLong()
        val part = magnitude - whole
        var numerator: Long
        var denominator: Long
        val fixedDen = fixed.toString().toLongOrNull()?.takeIf { it > 0 && fixed.length == denPlaces }
        if (fixedDen != null) {
            denominator = fixedDen
            numerator = Math.round(part * denominator)
        } else {
            val maxDen = Math.pow(10.0, denPlaces.coerceAtMost(MAX_DENOMINATOR_DIGITS).toDouble()).toLong() - 1
            val closest = closestFraction(part, maxDen)
            numerator = closest[0]
            denominator = closest[1]
        }
        if (wholePlaces.isNotEmpty() && numerator == denominator) { whole++; numerator = 0 }
        val out = StringBuilder()
        var wholeShown = false
        for (i in 0 until numStart) {
            val tok = toks[i]
            when {
                tok is Tok.Digit -> if (!wholeShown) {
                    wholeShown = true
                    if (whole != 0L || wholePlaces.all { (toks[it] as Tok.Digit).c == '0' } || numerator == 0L) out.append(grouped(whole, grouping))
                }

                tok === Tok.Comma && grouping && i in wholePlaces.first()..wholePlaces.last() -> Unit
                // The text between the whole number and the fraction joins them, so the formatter leaves the text out when one of the two is not shown.
                i > (wholePlaces.lastOrNull() ?: -1) && wholePlaces.isNotEmpty() && (out.isEmpty() || numerator == 0L) -> Unit
                else -> out.append(literal(tok, magnitude))
            }
        }
        if (numerator != 0L || wholePlaces.isEmpty()) {
            out.append(numerator).append('/').append(denominator)
        }
        for (i in denEnd until toks.size) out.append(literal(toks[i], magnitude))
        return out.toString()
    }

    private fun grouped(whole: Long, grouping: Boolean): String {
        val digits = whole.toString()
        if (!grouping) return digits
        val out = StringBuilder()
        for ((i, digit) in digits.withIndex()) {
            if (i > 0 && (digits.length - i) % 3 == 0) out.append(groupingSeparator)
            out.append(digit)
        }
        return out.toString()
    }

    private fun isDate(section: String): Boolean {
        val stripped = section.replace(QUOTED_TEXT, "").replace(ESCAPED_CHAR, "").replace(BRACKETS, "x")
        return stripped.any { it in "ymdhsYMDHS" } || ELAPSED.containsMatchIn(section)
    }

    /** The date and time of [seconds] since day 0 of the workbook's date system. */
    private fun toDateTime(seconds: BigDecimal): LocalDateTime {
        val parts = seconds.divideAndRemainder(SECONDS_PER_DAY)
        val days = parts[0].toLong()
        val base = when {
            date1904 -> LocalDateTime.of(1904, 1, 1, 0, 0)
            days >= 61 -> LocalDateTime.of(1899, 12, 30, 0, 0)
            else -> LocalDateTime.of(1899, 12, 31, 0, 0)
        }
        return base.plusDays(days).plusNanos(parts[1].movePointRight(9).toLong())
    }

    private fun date(value: Double, dateSection: Section): String {
        val section = dateSection.text
        val names = dateSection.names
        val elapsed = section.contains("[h", ignoreCase = true) || section.contains("[m", ignoreCase = true) || section.contains("[s", ignoreCase = true)
        // Excel fills the cell with # for a date before day 0 or after 31 December 9999.
        if (value < 0 || (!elapsed && value >= MAX_DATE_SERIAL)) return "#".repeat(8)
        val lower = section.lowercase()
        val ampm = lower.contains("am/pm") || lower.contains("a/p")
        val out = StringBuilder()
        var i = 0
        val tokens = ArrayList<String>()
        // Tokenise so that "m" can be read as minutes after h or before s.
        while (i < section.length) {
            val c = section[i]
            when {
                c == '"' -> {
                    val end = section.indexOf('"', i + 1).let { if (it < 0) section.length else it }
                    tokens.add("L" + section.substring(i + 1, end)); i = end + 1
                }
                c == '\\' && i + 1 < section.length -> { tokens.add("L" + section[i + 1]); i += 2 }
                c == '[' -> {
                    val end = section.indexOf(']', i).let { if (it < 0) section.length - 1 else it }
                    tokens.add("E" + section.substring(i + 1, end).lowercase()); i = end + 1
                }
                section.regionMatches(i, "AM/PM", 0, 5, ignoreCase = true) -> { tokens.add("AMPM"); i += 5 }
                section.regionMatches(i, "A/P", 0, 3, ignoreCase = true) -> { tokens.add("AP"); i += 3 }
                c.lowercaseChar() in "ymdhs" -> {
                    var j = i
                    while (j < section.length && section[j].lowercaseChar() == c.lowercaseChar()) j++
                    tokens.add("T" + section.substring(i, j).lowercase()); i = j
                }
                c == '.' && i + 1 < section.length && section[i + 1] == '0' -> {
                    var j = i + 1
                    while (j < section.length && section[j] == '0') j++
                    tokens.add("F" + (j - i - 1)); i = j
                }
                c == '_' || c == '*' -> i += 2
                else -> { tokens.add("L$c"); i++ }
            }
        }
        // Excel rounds a time to the smallest unit of seconds that the format shows (whole seconds
        // if the format has no decimals), and then truncates the larger units: 23:59:59.6 rounds
        // to 24:00:00, so it shows as 0:00:00 with "h:mm:ss".
        val secondDecimals = tokens.filter { it.startsWith("F") }.maxOfOrNull { it.substring(1).toInt() } ?: 0
        val seconds = BigDecimal(value.toString()).multiply(SECONDS_PER_DAY).setScale(secondDecimals.coerceAtMost(9), RoundingMode.HALF_UP)
        val dt = toDateTime(seconds)
        val totalSeconds = seconds.setScale(0, RoundingMode.FLOOR).toBigInteger()
        val amPm = dateSection.amPm
        for ((k, t) in tokens.withIndex()) {
            when {
                t.startsWith("L") -> out.append(t.substring(1))
                t == "AMPM" -> out.append(amPm[if (dt.hour < 12) 0 else 1])
                // Excel shows A and P for "A/P" in every region, because in other regions the AM and PM markers can start with the same letter.
                t == "AP" -> out.append(if (dt.hour < 12) "A" else "P")
                t.startsWith("E") -> {
                    val e = t.substring(1)
                    when {
                        e.startsWith("h") -> out.append(totalSeconds.divide(BigInteger.valueOf(3600)).toString().padStart(e.length, '0'))
                        e.startsWith("m") -> out.append(totalSeconds.divide(BigInteger.valueOf(60)).toString().padStart(e.length, '0'))
                        e.startsWith("s") -> out.append(totalSeconds.toString().padStart(e.length, '0'))
                    }
                }
                t.startsWith("F") -> {
                    val n = t.substring(1).toInt()
                    out.append(decimalSeparator).append(dt.nano.toString().padStart(9, '0').take(n).padEnd(n, '0'))
                }
                t.startsWith("T") -> {
                    val tok = t.substring(1)
                    val prevIsHour = tokens.subList(0, k).lastOrNull { it.startsWith("T") || it.startsWith("E") }?.let { it.startsWith("Th") || it.startsWith("Eh") } == true
                    val nextIsSecond = tokens.subList(k + 1, tokens.size).firstOrNull { it.startsWith("T") }?.startsWith("Ts") == true
                    when (tok[0]) {
                        'y' -> out.append(if (tok.length <= 2) pad2(dt.year % 100) else dt.year.toString())
                        'm' -> if (tok.length <= 2 && (prevIsHour || nextIsSecond)) {
                            out.append(if (tok.length == 2) pad2(dt.minute) else dt.minute.toString())
                        } else when (tok.length) {
                            1 -> out.append(dt.monthValue)
                            2 -> out.append(pad2(dt.monthValue))
                            3 -> out.append(dt.month.getDisplayName(TextStyle.SHORT, names))
                            5 -> out.append(dt.month.getDisplayName(TextStyle.SHORT, names).first())
                            else -> out.append(dt.month.getDisplayName(TextStyle.FULL, names))
                        }
                        'd' -> when (tok.length) {
                            1 -> out.append(dt.dayOfMonth)
                            2 -> out.append(pad2(dt.dayOfMonth))
                            3 -> out.append(dt.dayOfWeek.getDisplayName(TextStyle.SHORT, names))
                            else -> out.append(dt.dayOfWeek.getDisplayName(TextStyle.FULL, names))
                        }
                        'h' -> {
                            val h = if (ampm) (dt.hour % 12).let { if (it == 0) 12 else it } else dt.hour
                            out.append(if (tok.length >= 2) pad2(h) else h.toString())
                        }
                        's' -> out.append(if (tok.length >= 2) pad2(dt.second) else dt.second.toString())
                    }
                }
            }
        }
        return out.toString()
    }

    companion object {
        /**
         * The General text of [value] that [fits] its column, as Excel shows it: with fewer
         * decimals, and in scientific notation when the whole part does not fit or when the
         * rounded value would be 0. Null when no text fits; the cell then shows ####.
         */
        fun generalToFit(value: Double, fits: (String) -> Boolean): String? {
            if (value.isNaN() || value.isInfinite()) return null
            val a = abs(value)
            var plain: String? = null
            if (a in 1e-9..<1e11) {
                val intDigits = if (a < 1) 1 else floor(log10(a)).toInt() + 1
                for (decimals in (10 - intDigits).coerceIn(0, 10) downTo 0) {
                    val text = BigDecimal(value).setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
                    if (BigDecimal(text).signum() == 0) break
                    if (fits(text)) {
                        plain = text
                        break
                    }
                }
            }
            var scientific: String? = null
            for (digits in 5 downTo 0) {
                val s = String.format(Locale.US, "%.${digits}E", value)
                val exp = s.substringAfter('E').toInt()
                val text = "${s.substringBefore('E')}E${if (exp < 0) "-" else "+"}${String.format(Locale.US, "%02d", abs(exp))}"
                if (fits(text)) {
                    scientific = text
                    break
                }
            }
            // The text that keeps more significant digits wins; plain notation on a tie.
            if (plain == null || scientific == null) return plain ?: scientific
            return if (significantDigits(scientific.substringBefore('E')) > significantDigits(plain)) scientific else plain
        }

        private fun significantDigits(text: String): Int = text.filter { it.isDigit() }.trimStart('0').length

        /**
         * The fraction closest to [x], from 0 to 1, whose denominator is at most [maxDen], as
         * numerator and denominator. On a tie, the smaller denominator is used. The closest fraction
         * is a convergent or a semiconvergent of the continued fraction of [x], so the search takes
         * a few steps for each digit of [maxDen] and not one step for each denominator.
         */
        fun closestFraction(x: Double, maxDen: Long): LongArray {
            var bestNumerator = Math.round(x)
            var bestDenominator = 1L
            var bestError = abs(x - bestNumerator)
            fun consider(numerator: Long, denominator: Long) {
                if (denominator !in 1..maxDen) return
                val error = abs(x - numerator.toDouble() / denominator)
                if (error < bestError - FRACTION_TOLERANCE || (abs(error - bestError) <= FRACTION_TOLERANCE && denominator < bestDenominator)) {
                    bestNumerator = numerator
                    bestDenominator = denominator
                    bestError = error
                }
            }
            var h0 = 0L
            var h1 = 1L
            var k0 = 1L
            var k1 = 0L
            var rest = x
            repeat(MAX_CONTINUED_FRACTION_TERMS) {
                val term = floor(rest).toLong()
                val k2 = term * k1 + k0
                if (k2 > maxDen) {
                    // The largest semiconvergent whose denominator still fits.
                    if (k1 > 0) {
                        val t = (maxDen - k0) / k1
                        consider(t * h1 + h0, t * k1 + k0)
                    }
                    return longArrayOf(bestNumerator, bestDenominator)
                }
                val h2 = term * h1 + h0
                consider(h2, k2)
                h0 = h1
                h1 = h2
                k0 = k1
                k1 = k2
                val fractional = rest - term
                if (fractional < FRACTION_TOLERANCE) return longArrayOf(bestNumerator, bestDenominator)
                rest = 1 / fractional
            }
            return longArrayOf(bestNumerator, bestDenominator)
        }

        /** Returns the value for [key], or computes and stores it. The map is cleared when it holds [MAX_CACHED_CODES] entries, because a hostile file can use any number of codes. */
        private inline fun <V> HashMap<String, V>.boundedGetOrPut(key: String, compute: () -> V): V {
            get(key)?.let { return it }
            if (size >= MAX_CACHED_CODES) clear()
            return compute().also { put(key, it) }
        }

        private const val MAX_CACHED_CODES = 1_000

        /** A locale id in a code, such as `[$-407]` or `[$€-407]`, in hexadecimal. */
        private val LOCALE_ID = Regex("\\[\\$[^\\]\\-]*-([0-9A-Fa-f]{1,8})]")

        /** The system long date and time of Windows: `[$-F800]`, `[$-F400]` and the newer `[$-x-sysdate]` and `[$-x-systime]`. */
        private val SYSTEM_FORMAT = Regex("\\[\\$[^\\]\\-]*-(F800|F400|x-sysdate|x-systime)]", RegexOption.IGNORE_CASE)
        private const val GENERAL = "General"
        private const val MAX_FRACTION_VALUE = 1e15
        private val ELAPSED = Regex("\\[(h+|m+|s+)]", RegexOption.IGNORE_CASE)
        private const val MAX_DENOMINATOR_DIGITS = 4
        private const val MAX_CONTINUED_FRACTION_TERMS = 64
        private const val FRACTION_TOLERANCE = 1e-12
        private val QUOTED_TEXT = Regex("\"[^\"]*\"")
        private val ESCAPED_CHAR = Regex("\\\\.")
        private val BRACKETS = Regex("\\[[^\\]]*\\]")

        private const val KIND_GENERAL = 0
        private const val KIND_DATE = 1
        private const val KIND_NUMBER = 2
        private const val MAX_CODE_CHARS = 255
        private val QUOTED = Regex("\"[^\"]*\"|\\\\.")
        private val SECONDS_PER_DAY = BigDecimal(86_400)
        private val EXCEL_PRECISION = MathContext(15, RoundingMode.HALF_UP)

        /** The serial number of 1 January 10000, the first date Excel cannot show. */
        private const val MAX_DATE_SERIAL = 2_958_466.0

        private fun pad2(n: Int): String = if (n < 10) "0$n" else n.toString()

        private val CONDITION = Regex("\\[(>=|<=|<>|>|<|=)(-?[0-9.]+)\\]")
        private val COLOR = Regex("\\[(Black|Blue|Cyan|Green|Magenta|Red|White|Yellow|Color\\s*\\d+)\\]", RegexOption.IGNORE_CASE)
        private val COLORS = mapOf(
            "black" to 0xFF000000.toInt(), "blue" to 0xFF0000FF.toInt(), "cyan" to 0xFF00FFFF.toInt(),
            "green" to 0xFF00FF00.toInt(), "magenta" to 0xFFFF00FF.toInt(), "red" to 0xFFFF0000.toInt(),
            "white" to 0xFFFFFFFF.toInt(), "yellow" to 0xFFFFFF00.toInt(),
        )

        val BUILTIN = mapOf(
            0 to "General", 1 to "0", 2 to "0.00", 3 to "#,##0", 4 to "#,##0.00",
            5 to "\"$\"#,##0_);(\"$\"#,##0)", 6 to "\"$\"#,##0_);[Red](\"$\"#,##0)",
            7 to "\"$\"#,##0.00_);(\"$\"#,##0.00)", 8 to "\"$\"#,##0.00_);[Red](\"$\"#,##0.00)",
            9 to "0%", 10 to "0.00%", 11 to "0.00E+00", 12 to "# ?/?", 13 to "# ??/??",
            14 to "m/d/yyyy", 15 to "d-mmm-yy", 16 to "d-mmm", 17 to "mmm-yy", 18 to "h:mm AM/PM",
            19 to "h:mm:ss AM/PM", 20 to "h:mm", 21 to "h:mm:ss", 22 to "m/d/yyyy h:mm",
            37 to "#,##0_);(#,##0)", 38 to "#,##0_);[Red](#,##0)", 39 to "#,##0.00_);(#,##0.00)",
            40 to "#,##0.00_);[Red](#,##0.00)",
            41 to "_(* #,##0_);_(* \\(#,##0\\);_(* \"-\"_);_(@_)",
            42 to "_(\"$\"* #,##0_);_(\"$\"* \\(#,##0\\);_(\"$\"* \"-\"_);_(@_)",
            43 to "_(* #,##0.00_);_(* \\(#,##0.00\\);_(* \"-\"??_);_(@_)",
            44 to "_(\"$\"* #,##0.00_);_(\"$\"* \\(#,##0.00\\);_(\"$\"* \"-\"??_);_(@_)",
            45 to "mm:ss", 46 to "[h]:mm:ss", 47 to "mm:ss.0",
            48 to "##0.0E+0", 49 to "@",
        )

        private fun splitSections(code: String): List<String> {
            val out = ArrayList<String>()
            val sb = StringBuilder()
            var inQuote = false
            var i = 0
            while (i < code.length) {
                val c = code[i]
                when {
                    c == '"' -> { inQuote = !inQuote; sb.append(c) }
                    c == '\\' && i + 1 < code.length -> { sb.append(c).append(code[i + 1]); i++ }
                    c == ';' && !inQuote -> { out.add(sb.toString()); sb.clear() }
                    else -> sb.append(c)
                }
                i++
            }
            out.add(sb.toString())
            return out
        }
    }
}
