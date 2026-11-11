package mega.privacy.android.feature.texteditor.components.rtf

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class RtfLexerTest {

    private class Recorder : RtfTokenSink {
        val tokens = ArrayList<String>()
        override fun groupStart() { tokens += "{" }
        override fun groupEnd() { tokens += "}" }
        override fun controlWord(name: String, parameter: Int, hasParameter: Boolean) {
            tokens += if (hasParameter) "\\$name$parameter" else "\\$name"
        }
        override fun controlSymbol(symbol: Char) { tokens += "sym:$symbol" }
        override fun hexByte(value: Int) { tokens += "hex:$value" }
        override fun text(source: String, start: Int, end: Int) { tokens += "'${source.substring(start, end)}'" }
        override fun binary() { tokens += "bin" }
    }

    private fun lex(vararg lines: String): List<String> {
        val lexer = RtfLexer()
        val recorder = Recorder()
        lines.forEach { lexer.lex(it, recorder) }
        return recorder.tokens
    }

    @Test
    fun `test that lex reads groups, control words and text`() {
        assertThat(lex("{\\rtf1\\ansi Hello}"))
            .containsExactly("{", "\\rtf1", "\\ansi", "'Hello'", "}").inOrder()
    }

    @Test
    fun `test that lex takes one space after a control word as its delimiter`() {
        assertThat(lex("\\b Hello")).containsExactly("\\b", "'Hello'").inOrder()
        assertThat(lex("\\b  Hello")).containsExactly("\\b", "' Hello'").inOrder()
        assertThat(lex("\\b{Hello}")).containsExactly("\\b", "{", "'Hello'", "}").inOrder()
        assertThat(lex("\\b\\i")).containsExactly("\\b", "\\i").inOrder()
    }

    @Test
    fun `test that lex reads a negative parameter`() {
        assertThat(lex("\\fi-360 a")).containsExactly("\\fi-360", "'a'").inOrder()
    }

    @Test
    fun `test that lex reads a hyphen that no digit follows as text`() {
        assertThat(lex("\\b-a")).containsExactly("\\b", "'-a'").inOrder()
    }

    @Test
    fun `test that lex reads a hex escape as one byte`() {
        assertThat(lex("caf\\'e9s")).containsExactly("'caf'", "hex:233", "'s'").inOrder()
    }

    @Test
    fun `test that lex drops a hex escape without two hex digits`() {
        assertThat(lex("a\\'zb")).containsExactly("'a'", "'zb'").inOrder()
        assertThat(lex("a\\'4zb")).containsExactly("'a'", "'zb'").inOrder()
        assertThat(lex("a\\'")).containsExactly("'a'").inOrder()
    }

    @Test
    fun `test that lex reads control symbols`() {
        assertThat(lex("\\{\\}\\\\\\~\\*"))
            .containsExactly("sym:{", "sym:}", "sym:\\", "sym:~", "sym:*").inOrder()
    }

    @Test
    fun `test that lex reads a backslash at the end of a line as a paragraph end`() {
        assertThat(lex("One\\", "Two")).containsExactly("'One'", "\\par", "'Two'").inOrder()
    }

    @Test
    fun `test that lex drops a backslash at the end of the input`() {
        assertThat(lex("One\\")).containsExactly("'One'").inOrder()
    }

    @Test
    fun `test that lex ignores a carriage return at the end of a line`() {
        assertThat(lex("One\\par\r", "Two\r")).containsExactly("'One'", "\\par", "'Two'").inOrder()
    }

    @Test
    fun `test that lex reads a carriage return inside a line as a line break`() {
        assertThat(lex("One\\\rTwo\\b\rThree\r"))
            .containsExactly("'One'", "\\par", "'Two'", "\\b", "'Three'").inOrder()
    }

    @Test
    fun `test that lex reports an overlong control word as unknown`() {
        val word = "a".repeat(40)

        assertThat(lex("\\$word text")).containsExactly("\\?", "'text'").inOrder()
    }

    @Test
    fun `test that lex reports a control word with an overlong parameter as unknown`() {
        assertThat(lex("\\li123456789012345 text")).containsExactly("\\?", "'text'").inOrder()
    }

    @Test
    fun `test that lex skips the data of a binary block`() {
        assertThat(lex("a\\bin3 xyzb")).containsExactly("'a'", "bin", "'b'").inOrder()
    }

    @Test
    fun `test that lex skips the data of a binary block across lines`() {
        assertThat(lex("a\\bin7 xy", "zw", "qb")).containsExactly("'a'", "bin", "'b'").inOrder()
    }

    @Test
    fun `test that lex skips to the end of the input when a binary block is longer than the input`() {
        assertThat(lex("a\\bin99999999 xy", "zw")).containsExactly("'a'", "bin").inOrder()
    }

    @Test
    fun `test that lex skips nothing for a binary block with a negative length`() {
        assertThat(lex("a\\bin-1 b")).containsExactly("'a'", "bin", "'b'").inOrder()
    }
}
