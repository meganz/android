package mega.privacy.android.feature.pdfviewer.search

/**
 * The text of one page and the UTF-16 offset in it of each PDFium character index. They differ
 * because PDFium counts characters that it leaves out of the text: control characters, and
 * characters outside the BMP, which its text API cannot return.
 *
 * The `textLengthBefore` argument of the queries is the length of the text of the characters
 * before a character index, as PDFium extracts it. It is read only when [text] does not have one
 * code point per character, and it must read the text page that is open now, because a search
 * closes the text pages.
 *
 * @param text The text of all characters of the page, as PDFium extracts it
 * @param charCount The number of PDFium characters of the page
 */
internal class PdfPageText(
    val text: String,
    val charCount: Int,
) {
    private val codePointOffsets: IntArray? =
        if (text.codePointCount(0, text.length) == charCount) codePointOffsets(text, charCount) else null
    private val readOffsets = mutableMapOf<Int, Int>()

    /**
     * The characters of the word around [charIndex], or only [charIndex] when it is not in a word
     * or has no text. Null when [charIndex] is not a character of the page.
     */
    fun wordRange(charIndex: Int, textLengthBefore: (charIndex: Int) -> Int): IntRange? {
        if (charIndex !in 0 until charCount) return null
        val offset = offsetOf(charIndex, textLengthBefore)
        if (offset >= text.length) return charIndex..charIndex
        val word = wordRangeIn(text, offset)
        val first = charIndexAt(word.first, textLengthBefore)
        val last = charIndexAt(word.last, textLengthBefore)
        return minOf(first, charIndex)..maxOf(last, charIndex)
    }

    /** The text of the characters from [start] until [endExclusive], never half of a surrogate pair. */
    fun substring(start: Int, endExclusive: Int, textLengthBefore: (charIndex: Int) -> Int): String {
        val from = offsetOf(start, textLengthBefore).let { if (isInsidePair(it)) it - 1 else it }
        val to = offsetOf(endExclusive, textLengthBefore).let { if (isInsidePair(it)) it + 1 else it }
        return if (to > from) text.substring(from, to) else ""
    }

    private fun offsetOf(charIndex: Int, textLengthBefore: (charIndex: Int) -> Int): Int {
        val index = charIndex.coerceIn(0, charCount)
        val offset = codePointOffsets?.get(index)
            ?: readOffsets.getOrPut(index) { if (index == 0) 0 else textLengthBefore(index) }
        return offset.coerceIn(0, text.length)
    }

    /** The last character whose text starts at or before [offset]. */
    private fun charIndexAt(offset: Int, textLengthBefore: (charIndex: Int) -> Int): Int {
        var low = 0
        var high = charCount - 1
        while (low < high) {
            val middle = (low + high + 1) ushr 1
            if (offsetOf(middle, textLengthBefore) <= offset) low = middle else high = middle - 1
        }
        return low
    }

    private fun isInsidePair(offset: Int) = offset in 1 until text.length &&
            text[offset].isLowSurrogate() && text[offset - 1].isHighSurrogate()
}

private fun codePointOffsets(text: String, charCount: Int): IntArray {
    val offsets = IntArray(charCount + 1)
    var offset = 0
    for (charIndex in 0 until charCount) {
        offsets[charIndex] = offset
        offset += Character.charCount(text.codePointAt(offset))
    }
    offsets[charCount] = offset
    return offsets
}
