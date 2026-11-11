package mega.privacy.android.feature.texteditor.components.rtf

/** Receives the tokens of an RTF text from [RtfLexer], in file order. */
internal interface RtfTokenSink {
    fun groupStart()
    fun groupEnd()

    /**
     * @param name the letters of the control word, or [RtfLexer.UNKNOWN_WORD] when the word is
     *   longer than the format allows
     * @param parameter the number after the word; 0 when [hasParameter] is false
     */
    fun controlWord(name: String, parameter: Int, hasParameter: Boolean)

    /** A backslash followed by [symbol], which is not a letter and not an apostrophe. */
    fun controlSymbol(symbol: Char)

    /** A `\'hh` escape: one byte in the code page in force. */
    fun hexByte(value: Int)

    /** The characters of [source] from [start] (inclusive) to [end] (exclusive) are text. */
    fun text(source: String, start: Int, end: Int)

    /** A `\bin` block was skipped. */
    fun binary()
}

/**
 * Splits RTF text into tokens, one line at a time.
 *
 * No token spans a line, so the lexer needs no buffer: a line break ends a control word and
 * is otherwise not part of the document. A carriage return or a line feed inside a line (a
 * file whose lines end with a lone carriage return) is read as a line break too. Two cases
 * do span a line, and the lexer keeps them as state between lines:
 * - A backslash at the end of a line is a paragraph end (`\par`). macOS TextEdit ends every
 *   paragraph this way. It is reported when the next line arrives, so that a backslash at the
 *   end of the input is dropped.
 * - `\binN` is followed by N bytes of raw data. The lexer reads decoded text, so it skips N
 *   characters instead, and a line break counts as one character. The skipped length is
 *   approximate because one decoded character is not always one byte.
 *
 * The lexer never fails: a malformed escape is dropped.
 */
internal class RtfLexer {
    private var paragraphEndPending = false
    private var binaryRemaining = 0L

    /** Reads [line], which has no terminator; a trailing `\r` is ignored. */
    fun lex(line: String, sink: RtfTokenSink) {
        var end = line.length
        if (end > 0 && line[end - 1] == '\r') end--
        var index = 0
        if (binaryRemaining > 0) {
            val skipped = minOf(binaryRemaining, end.toLong()).toInt()
            index = skipped
            binaryRemaining -= skipped
            if (binaryRemaining > 0) {
                binaryRemaining--
                return
            }
        }
        if (paragraphEndPending) {
            paragraphEndPending = false
            sink.controlWord(PARAGRAPH_END, 0, false)
        }
        while (index < end) {
            when (line[index]) {
                '{' -> {
                    sink.groupStart()
                    index++
                }

                '}' -> {
                    sink.groupEnd()
                    index++
                }

                '\\' -> index = lexEscape(line, index, end, sink)
                '\r', '\n' -> index++
                else -> {
                    val start = index
                    while (index < end && !isSpecial(line[index])) index++
                    sink.text(line, start, index)
                }
            }
        }
    }

    /** Reads the escape that starts with the backslash at [start]. Returns the next index. */
    private fun lexEscape(line: String, start: Int, end: Int, sink: RtfTokenSink): Int {
        val next = start + 1
        if (next == end) {
            paragraphEndPending = true
            return end
        }
        val symbol = line[next]
        return when {
            isLetter(symbol) -> lexControlWord(line, next, end, sink)
            symbol == '\'' -> lexHexByte(line, next + 1, end, sink)
            symbol == '\r' || symbol == '\n' -> {
                sink.controlWord(PARAGRAPH_END, 0, false)
                next + 1
            }
            else -> {
                sink.controlSymbol(symbol)
                next + 1
            }
        }
    }

    private fun lexControlWord(line: String, start: Int, end: Int, sink: RtfTokenSink): Int {
        var index = start
        while (index < end && isLetter(line[index])) index++
        val nameEnd = index
        var negative = false
        if (index + 1 < end && line[index] == '-' && isDigit(line[index + 1])) {
            negative = true
            index++
        }
        val digitsStart = index
        var value = 0L
        while (index < end && isDigit(line[index])) {
            if (index - digitsStart < MAX_PARAMETER_DIGITS) value = value * 10 + (line[index] - '0')
            index++
        }
        val digits = index - digitsStart
        if (index < end && line[index] == ' ') index++

        if (nameEnd - start > MAX_WORD_LETTERS || digits > MAX_PARAMETER_DIGITS) {
            sink.controlWord(UNKNOWN_WORD, 0, false)
            return index
        }
        val name = line.substring(start, nameEnd)
        if (name == BINARY) {
            if (!negative && value > 0) {
                val skipped = minOf(value, (end - index).toLong()).toInt()
                binaryRemaining = value - skipped
                if (binaryRemaining > 0) binaryRemaining--
                index += skipped
            }
            sink.binary()
            return index
        }
        val signed = if (negative) -value else value
        sink.controlWord(
            name = name,
            parameter = signed.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt(),
            hasParameter = digits > 0,
        )
        return index
    }

    /** Reads the two hex digits at [start]. An escape without two hex digits is dropped. */
    private fun lexHexByte(line: String, start: Int, end: Int, sink: RtfTokenSink): Int {
        val high = if (start < end) hexValue(line[start]) else -1
        if (high < 0) return start
        val low = if (start + 1 < end) hexValue(line[start + 1]) else -1
        if (low < 0) return start + 1
        sink.hexByte(high * 16 + low)
        return start + 2
    }

    private fun isSpecial(char: Char) =
        char == '{' || char == '}' || char == '\\' || char == '\r' || char == '\n'

    private fun isLetter(char: Char) = char in 'a'..'z' || char in 'A'..'Z'

    private fun isDigit(char: Char) = char in '0'..'9'

    private fun hexValue(char: Char): Int = when (char) {
        in '0'..'9' -> char - '0'
        in 'a'..'f' -> char - 'a' + 10
        in 'A'..'F' -> char - 'A' + 10
        else -> -1
    }

    companion object {
        /** Name reported for a control word that is too long to be a real one. */
        const val UNKNOWN_WORD = "?"
        const val PARAGRAPH_END = "par"
        private const val BINARY = "bin"
        private const val MAX_WORD_LETTERS = 32
        private const val MAX_PARAMETER_DIGITS = 10
    }
}
