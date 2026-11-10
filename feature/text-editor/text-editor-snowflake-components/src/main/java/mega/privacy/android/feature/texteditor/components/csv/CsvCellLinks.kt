package mega.privacy.android.feature.texteditor.components.csv

import androidx.core.util.PatternsCompat

/**
 * A web or email link in a cell value.
 *
 * @property start the index of the first character of the link in the value
 * @property end the index after the last character of the link in the value
 * @property url the address to open: a web address with its scheme, "https://" when the value
 *   has none, or "mailto:" and the email address
 */
internal data class CellLink(val start: Int, val end: Int, val url: String)

/**
 * The web and email links in [text], found with the [PatternsCompat] patterns that Linkify uses,
 * so that the table links the same text as other Android apps. An address without a scheme must
 * end with a known top-level domain, so that a file name such as "report.csv" is not a link. Both kinds of address hold a dot,
 * so text without one is not searched.
 *
 * The domain of an email address is also a web address, so the email address takes the text.
 * Punctuation at the end of a web address, as in "see mega.io.", ends the sentence and not the
 * address, so it is not part of the link. A closing parenthesis stays when the address opens
 * one, as in "https://en.wikipedia.org/wiki/CSV_(file_format)".
 */
internal fun findCellLinks(text: String): List<CellLink> {
    if ('.' !in text) return emptyList()
    val emails = EmailRegex.findAll(text)
        .map { CellLink(it.range.first, it.range.last + 1, "mailto:${it.value}") }
        .toList()
    val webs = WebUrlRegex.findAll(text).mapNotNull { match ->
        val start = match.range.first
        // As in Linkify: the text after an "@" is the domain of an email address.
        if (start > 0 && text[start - 1] == '@') return@mapNotNull null
        val address = trimTrailingPunctuation(match.value)
        val end = start + address.length
        if (address.isEmpty() || emails.any { start < it.end && end > it.start }) return@mapNotNull null
        CellLink(start, end, if (SchemePattern.containsMatchIn(address)) address else "https://$address")
    }
    return (emails + webs).sortedBy { it.start }
}

private fun trimTrailingPunctuation(address: String): String {
    var end = address.length
    while (end > 0) {
        val trim = when (address[end - 1]) {
            in TrailingPunctuation -> true
            ')' -> address.take(end).count { it == '(' } < address.take(end).count { it == ')' }
            else -> false
        }
        if (!trim) break
        end--
    }
    return address.take(end)
}

/** Compiled once, because a cell is searched each time its row is composed. */
private val EmailRegex = PatternsCompat.AUTOLINK_EMAIL_ADDRESS.toRegex()
private val WebUrlRegex = PatternsCompat.AUTOLINK_WEB_URL.toRegex()

private val SchemePattern = Regex("^[a-z][a-z0-9+.-]*://", RegexOption.IGNORE_CASE)

private const val TrailingPunctuation = ".,;:!?]}'\""
