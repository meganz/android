package mega.privacy.android.feature.pdfviewer.search

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class PdfPageTextTest {

    /** PDFium-like read: the length of the text of the characters before an index. */
    private fun lengths(vararg lengthBefore: Int): (Int) -> Int = { charIndex ->
        lengthBefore[charIndex]
    }

    private val notRead: (Int) -> Int = { error("not read") }

    // 13 code points for 13 characters: a text with a character outside the BMP.
    private val astral = PdfPageText("hello $EMOJI world", 13)

    // a, b, a control character, a space, c, d and a control character: PDFium keeps the control
    // characters in its count but not in the text.
    private val dropped = PdfPageText("ab cd", 7)
    private val droppedLengths = lengths(0, 1, 2, 2, 3, 4, 5, 5)

    @Test
    fun `test that wordRange maps the word to characters when the text holds a character outside the BMP`() {
        assertThat(astral.wordRange(10, notRead)).isEqualTo(8..12)
    }

    @Test
    fun `test that substring returns the whole pair of a character outside the BMP`() {
        assertThat(astral.substring(6, 7, notRead)).isEqualTo(EMOJI)
        assertThat(astral.substring(8, 13, notRead)).isEqualTo("world")
    }

    @Test
    fun `test that wordRange reads no offsets when the code points match the characters`() {
        assertThat(astral.wordRange(2, notRead)).isEqualTo(0..4)
    }

    @Test
    fun `test that wordRange maps the word to characters when PDFium leaves characters out of the text`() {
        assertThat(dropped.wordRange(4, droppedLengths)).isEqualTo(4..5)
        assertThat(dropped.wordRange(1, droppedLengths)).isEqualTo(0..1)
    }

    @Test
    fun `test that substring skips characters that PDFium leaves out of the text`() {
        assertThat(dropped.substring(4, 7, droppedLengths)).isEqualTo("cd")
        assertThat(dropped.substring(0, 7, droppedLengths)).isEqualTo("ab cd")
    }

    @Test
    fun `test that wordRange maps the word to characters when the text holds more values than characters`() {
        // The first character is a ligature that PDFium extracts as three letters.
        val ligature = PdfPageText("ffixy", 3)
        val ligatureLengths = lengths(0, 3, 4, 5)

        assertThat(ligature.wordRange(1, ligatureLengths)).isEqualTo(0..2)
        assertThat(ligature.substring(0, 1, ligatureLengths)).isEqualTo("ffi")
    }

    @Test
    fun `test that substring never splits a surrogate pair when a read offset falls inside it`() {
        val text = PdfPageText("a${EMOJI}b", 4)

        assertThat(text.substring(1, 2, lengths(0, 1, 2, 3, 4))).isEqualTo(EMOJI)
    }

    @Test
    fun `test that substring never reads past the text when a read offset is past it`() {
        val text = PdfPageText("abc", 4)

        assertThat(text.substring(2, 4, lengths(0, 1, 2, 3, 9))).isEqualTo("c")
    }

    @Test
    fun `test that wordRange returns null for an index outside the characters`() {
        assertThat(astral.wordRange(13, notRead)).isNull()
        assertThat(astral.wordRange(-1, notRead)).isNull()
    }

    @Test
    fun `test that wordRange returns the single character for a character past the text`() {
        val text = PdfPageText("ab", 3)

        assertThat(text.wordRange(2, lengths(0, 1, 2, 2))).isEqualTo(2..2)
    }

    private companion object {
        // One character outside the BMP: two UTF-16 values.
        const val EMOJI = "\uD83D\uDE00"
    }
}
