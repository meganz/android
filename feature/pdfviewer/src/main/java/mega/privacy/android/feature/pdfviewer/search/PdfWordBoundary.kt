package mega.privacy.android.feature.pdfviewer.search

import java.text.BreakIterator

/**
 * Returns the word around [index] in [text], or only [index] when that position is not in a word.
 *
 * [index] is coerced into [text]. Returns an empty range for empty [text].
 */
internal fun wordRangeIn(text: String, index: Int): IntRange {
    if (text.isEmpty()) return IntRange.EMPTY
    val position = index.coerceIn(0, text.lastIndex)
    val iterator = BreakIterator.getWordInstance().apply { setText(text) }
    val end = iterator.following(position)
    val start = iterator.previous()
    return if (Character.isLetterOrDigit(text.codePointAt(start))) {
        start until end
    } else {
        position..position
    }
}

/**
 * Returns [text] as PDFium extracted it, cleaned for the clipboard.
 *
 * Line breaks become `\n` and null characters and byte order marks are removed. A soft hyphen
 * before a line break is removed with the line break, so that the hyphenated word is joined.
 */
internal fun normalisePdfText(text: String): String =
    text.filterNot { it in REMOVED_CHARACTERS }
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace(SOFT_HYPHEN_LINE_BREAK, "")

private const val REMOVED_CHARACTERS = "\u0000\uFEFF\uFFFE"
private const val SOFT_HYPHEN_LINE_BREAK = "\u00AD\n"
